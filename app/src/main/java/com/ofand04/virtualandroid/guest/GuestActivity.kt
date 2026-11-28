package com.ofand04.virtualandroid.guest

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.ofand04.virtualandroid.model.LocationPolicy
import com.ofand04.virtualandroid.model.NetworkPlan
import com.ofand04.virtualandroid.model.NetworkPlanner
import com.ofand04.virtualandroid.runtime.GeolocationScript
import com.ofand04.virtualandroid.runtime.GuestPhase
import com.ofand04.virtualandroid.runtime.GuestRoute
import com.ofand04.virtualandroid.runtime.SessionFiles
import com.ofand04.virtualandroid.runtime.SessionRecord
import com.ofand04.virtualandroid.runtime.TimeZoneScript
import com.ofand04.virtualandroid.runtime.UrlSanitizer
import com.ofand04.virtualandroid.runtime.UserAgentBuilder
import com.ofand04.virtualandroid.ui.AppTheme
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException

/**
 * A guest window. Each subclass runs in its own Android process (":guestN") with its own WebView data directory,
 * so cookies and storage are separated per environment. This is process-level separation inside one app UID,
 * not a separate OS, kernel or hypervisor.
 *
 * Fail-closed rules: nothing loads until the network plan is applied; only https is navigable; file chooser,
 * camera, microphone and native geolocation are denied; the host vault is never opened here.
 */
abstract class GuestActivity : ComponentActivity() {
    protected abstract val slot: Int

    private var config: GuestLaunchConfig? = null
    private var envDir: File? = null
    private var webView: WebView? = null
    private val handler = Handler(Looper.getMainLooper())

    private var route = GuestRoute.PENDING
    private var proxySupported = false
    private var docScriptSupported = false
    private var locationApplied = false
    private var exiting = false
    private var proxyAuthAttempts = 0
    private var guestUserAgent: String? = null
    private var timeZoneScript: String? = null
    private var plan: NetworkPlan = NetworkPlan.Blocked("Starting")

    private var networkReady by mutableStateOf(false)
    private var routeLabel by mutableStateOf("Applying network policy…")
    private var statusMessage by mutableStateOf<String?>(null)
    private var pageProgress by mutableIntStateOf(0)
    private var canGoBack by mutableStateOf(false)
    private var canGoForward by mutableStateOf(false)

    private val heartbeat = object : Runnable {
        override fun run() {
            val dir = envDir
            if (dir != null && SessionFiles.stopRequested(dir)) {
                exitGuest()
                return
            }
            writeRecord(GuestPhase.RUNNING)
            handler.postDelayed(this, SessionRecord.HEARTBEAT_INTERVAL_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val cfg = GuestLaunchConfig.fromIntent(intent)
        if (cfg == null) {
            exitGuest()
            return
        }
        config = cfg
        val dir = File(File(filesDir, "environments"), cfg.envId)
        dir.mkdirs()
        envDir = dir

        try {
            // Must run before any WebView API so this process uses a data directory private to this environment.
            WebView.setDataDirectorySuffix("env_" + cfg.envId)
        } catch (e: IllegalStateException) {
            exitGuest()
            return
        }

        proxySupported = WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)
        docScriptSupported = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        guestUserAgent = UserAgentBuilder.build(WebSettings.getDefaultUserAgent(this), cfg.androidRelease, cfg.deviceModel)
        locationApplied = docScriptSupported && cfg.locationPolicy == LocationPolicy.FIXED_VIRTUAL
        timeZoneScript = try {
            assets.open("guest/timezone.js").bufferedReader().use { TimeZoneScript.build(it.readText(), cfg.timeZoneId) }
        } catch (e: IOException) {
            null
        }
        if (cfg.timeZoneId.isNotEmpty() && (timeZoneScript == null || !docScriptSupported)) {
            statusMessage = "The virtual time zone cannot be applied on this device, so the device time zone is visible."
        }

        plan = if (guestUserAgent == null) {
            NetworkPlan.Blocked("A virtual user agent could not be built, so the guest refuses to expose the host device identity.")
        } else {
            NetworkPlanner.resolve(cfg.networkPolicy, cfg.proxy, proxySupported)
        }
        applyNetworkPlan(plan)

        setContent {
            AppTheme(fontScale = cfg.uiFontScale, uiScale = cfg.uiScale) {
                GuestScreen(cfg)
            }
        }
        heartbeat.run()
    }

    private fun applyNetworkPlan(p: NetworkPlan) {
        when (p) {
            is NetworkPlan.Blocked -> {
                route = GuestRoute.BLOCKED
                networkReady = false
                routeLabel = "Blocked"
                statusMessage = p.reason
            }
            NetworkPlan.Direct -> {
                route = GuestRoute.DIRECT
                networkReady = true
                routeLabel = "Direct — your real IP address is visible to sites"
            }
            is NetworkPlan.ViaProxy -> {
                try {
                    val proxyConfig = ProxyConfig.Builder().addProxyRule(p.url).build()
                    ProxyController.getInstance().setProxyOverride(proxyConfig, ContextCompat.getMainExecutor(this)) {
                        route = GuestRoute.PROXY
                        networkReady = true
                        routeLabel = "Via proxy ${p.host}:${p.port} (override active)"
                        writeRecord(GuestPhase.RUNNING)
                    }
                    routeLabel = "Applying proxy…"
                } catch (e: IllegalArgumentException) {
                    route = GuestRoute.BLOCKED
                    networkReady = false
                    routeLabel = "Blocked"
                    statusMessage = "The proxy rule was rejected by WebView, so traffic is blocked."
                }
            }
        }
        writeRecord(GuestPhase.RUNNING)
    }

    private fun writeRecord(phase: GuestPhase) {
        val cfg = config ?: return
        val dir = envDir ?: return
        try {
            SessionFiles.write(
                dir,
                SessionRecord(
                    envId = cfg.envId, slot = slot, epochMs = System.currentTimeMillis(), pid = Process.myPid(),
                    phase = phase, route = route, proxyOverrideSupported = proxySupported,
                    docStartScriptSupported = docScriptSupported, locationApplied = locationApplied
                )
            )
        } catch (e: IOException) {
            // The host will treat a missing heartbeat as a stopped or crashed guest.
        }
    }

    private fun exitGuest() {
        if (exiting) return
        exiting = true
        finishAndRemoveTask()
    }

    @SuppressLint("SetJavaScriptEnabled") // Required for real sites. No JavaScript bridge objects are ever exposed.
    private fun createWebView(ctx: android.content.Context, cfg: GuestLaunchConfig): WebView {
        val view = WebView(ctx)
        val s = view.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.allowFileAccess = false
        s.allowContentAccess = false
        s.setGeolocationEnabled(false)
        s.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        s.setSupportMultipleWindows(false)
        s.javaScriptCanOpenWindowsAutomatically = false
        s.mediaPlaybackRequiresUserGesture = true
        s.safeBrowsingEnabled = true
        s.textZoom = cfg.textZoomPercent
        s.userAgentString = guestUserAgent
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, false)

        if (docScriptSupported) {
            WebViewCompat.addDocumentStartJavaScript(
                view,
                GeolocationScript.build(cfg.locationPolicy, cfg.latitude, cfg.longitude, cfg.languageTag),
                setOf("*")
            )
        }

        if (docScriptSupported) {
            timeZoneScript?.let { WebViewCompat.addDocumentStartJavaScript(view, it, setOf("*")) }
        }

        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean =
                !isAllowedNavigation(request.url)

            override fun shouldInterceptRequest(v: WebView, request: WebResourceRequest): WebResourceResponse? =
                if (networkReady) null
                else WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(ByteArray(0)))

            override fun onPageStarted(v: WebView, url: String?, favicon: Bitmap?) {
                proxyAuthAttempts = 0
                canGoBack = v.canGoBack()
                canGoForward = v.canGoForward()
            }

            override fun onPageFinished(v: WebView, url: String?) {
                canGoBack = v.canGoBack()
                canGoForward = v.canGoForward()
            }

            override fun onReceivedHttpAuthRequest(v: WebView, handler: HttpAuthHandler, host: String?, realm: String?) {
                val p = plan
                val isProxyChallenge = p is NetworkPlan.ViaProxy && p.username.isNotEmpty() &&
                    host != null && host.equals(p.host, ignoreCase = true)
                if (isProxyChallenge && p is NetworkPlan.ViaProxy && proxyAuthAttempts < 2) {
                    proxyAuthAttempts++
                    handler.proceed(p.username, p.password)
                } else {
                    handler.cancel()
                }
            }
        }

        view.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(v: WebView, newProgress: Int) {
                pageProgress = newProgress
            }

            override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: android.webkit.GeolocationPermissions.Callback?) {
                callback?.invoke(origin, false, false)
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                request?.deny()
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                filePathCallback?.onReceiveValue(null)
                return true
            }
        }
        return view
    }

    private fun isAllowedNavigation(uri: Uri): Boolean =
        networkReady && uri.scheme == "https" && !uri.host.isNullOrEmpty()

    private fun navigate(input: String, languageTag: String) {
        val url = UrlSanitizer.normalize(input)
        if (url == null) {
            statusMessage = "Enter a valid https:// address."
            return
        }
        statusMessage = null
        webView?.loadUrl(url, mapOf("Accept-Language" to languageTag))
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @androidx.compose.runtime.Composable
    private fun GuestScreen(cfg: GuestLaunchConfig) {
        var address by remember { mutableStateOf("") }
        BackHandler {
            val v = webView
            if (v != null && v.canGoBack()) v.goBack() else exitGuest()
        }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(cfg.envName.ifBlank { "Guest" })
                            Text(routeLabel, style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    actions = {
                        IconButton(onClick = { exitGuest() }) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop environment")
                        }
                    }
                )
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                if (pageProgress in 1..99) {
                    LinearProgressIndicator(progress = { pageProgress / 100f }, modifier = Modifier.fillMaxWidth())
                }
                statusMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp))
                }
                if (networkReady) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(onClick = { webView?.goBack() }, enabled = canGoBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        IconButton(onClick = { webView?.goForward() }, enabled = canGoForward) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
                        }
                        IconButton(onClick = { webView?.reload() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reload")
                        }
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            singleLine = true,
                            label = { Text("https:// address") },
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { navigate(address, cfg.languageTag) }) { Text("Go") }
                    }
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        val widthLimit = if (cfg.viewportWidthDp > 0) Modifier.widthIn(max = cfg.viewportWidthDp.dp) else Modifier
                        AndroidView(
                            factory = { ctx -> createWebView(ctx, cfg).also { webView = it } },
                            modifier = widthLimit.fillMaxSize()
                        )
                    }
                } else {
                    Text(
                        "No page can be loaded: the network policy for this environment is not satisfied. " +
                            "Change it in Network settings, then restart the environment.",
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        val finishing = isFinishing
        webView?.let { v ->
            (v.parent as? ViewGroup)?.removeView(v)
            v.destroy()
        }
        webView = null
        if (finishing) {
            try {
                CookieManager.getInstance().flush()
            } catch (e: RuntimeException) {
                // WebView was never initialised in this process.
            }
            writeRecord(GuestPhase.STOPPED)
        }
        super.onDestroy()
        // The slot process is single-use: ending it guarantees no WebView state or proxy override leaks into the next environment.
        if (finishing) Process.killProcess(Process.myPid())
    }
}
