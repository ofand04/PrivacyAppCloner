package com.ofand04.virtualandroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ofand04.virtualandroid.security.LogLevel
import java.text.DateFormat
import java.util.Date

private data class Capability(val name: String, val status: String, val kind: BadgeKind, val note: String)

private val CAPABILITIES = listOf(
    Capability("Environment lifecycle", "Available", BadgeKind.GOOD, "Start, stop, restart, delete, crash recovery, per-environment data."),
    Capability("Virtual device identity", "Limited", BadgeKind.WARN, "User-Agent and language in the guest browser only."),
    Capability("Proxy routing", "Limited", BadgeKind.WARN, "Guest browser only, via WebView proxy override. HTTP or unauthenticated SOCKS5."),
    Capability("Virtual GPS", "Limited", BadgeKind.WARN, "Answers the guest browser's geolocation API only."),
    Capability("Other apps inside guests", "Unavailable", BadgeKind.NEUTRAL, "Running third-party APKs needs an app-virtualization engine, which is not implemented."),
    Capability("Guest-only root", "Unavailable", BadgeKind.NEUTRAL, "No guest runs code that could hold root. The app never uses host root."),
    Capability("Virtual SIM", "Unavailable", BadgeKind.NEUTRAL, "An app cannot expose a SIM to guests or register on a carrier network."),
    Capability("IMEI / IMSI / serial / attestation spoofing", "Unavailable", BadgeKind.NEUTRAL, "Not possible for an ordinary app; the app does not pretend otherwise.")
)

@Composable
fun SecurityScreen(controller: AppController) {
    val context = LocalContext.current
    val permissions = remember { runCatching { com.ofand04.virtualandroid.security.HostPermissions.requested(context) }.getOrDefault(emptyList()) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard("Isolation guarantees") {
            Text("Each environment runs in its own Android process with its own WebView cookies and site data, and receives only its own settings from the host.", style = MaterialTheme.typography.bodyMedium)
            Text("It is NOT a separate kernel, hypervisor or Android user. All guests share this app's Linux user, so a compromised guest process is not hardware-isolated from app data. Treat guests as untrusted web content.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            Text("Guest windows deny the file chooser, camera, microphone and native location, navigate to https only, and never get a JavaScript bridge.", style = MaterialTheme.typography.bodySmall)
        }
        SectionCard("Permissions this app requests") {
            if (permissions.isEmpty()) Text("None.") else permissions.forEach {
                val short = it.substringAfterLast('.')
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(short, modifier = Modifier.weight(1f))
                    Badge(if (short == "INTERNET") "Needed" else "Review", if (short == "INTERNET") BadgeKind.GOOD else BadgeKind.WARN)
                }
                if (short == "INTERNET") Text("Used by the proxy test and the guest browser. Granted automatically by Android.", style = MaterialTheme.typography.bodySmall)
            }
            Text("No location, contacts, storage, phone-state or camera permissions are requested.", style = MaterialTheme.typography.bodySmall)
        }
        SectionCard("Feature status") {
            CAPABILITIES.forEach { c ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, modifier = Modifier.weight(1f))
                        Badge(c.status, c.kind)
                    }
                    Text(c.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val rec = controller.environments.mapNotNull { it.record }.maxByOrNull { it.epochMs }
            Text(
                if (rec == null) "WebView feature support is detected inside a guest when it starts."
                else "Last guest reported: proxy override ${if (rec.proxyOverrideSupported) "supported" else "NOT supported"}; location injection ${if (rec.docStartScriptSupported) "supported" else "NOT supported"}.",
                style = MaterialTheme.typography.bodySmall
            )
        }
        SectionCard("Security events") {
            @Suppress("UNUSED_EXPRESSION") controller.logTick
            val events = controller.securityLog.snapshot().take(50)
            if (events.isEmpty()) Text("No events yet.", style = MaterialTheme.typography.bodySmall)
            val fmt = remember { DateFormat.getTimeInstance(DateFormat.MEDIUM) }
            events.forEach {
                Text(
                    "${fmt.format(Date(it.epochMs))}  ${if (it.level == LogLevel.INFO) "" else it.level.name + ": "}${it.message}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text("Events live in memory only, never contain credentials, and are not written to logcat.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { controller.clearLog() }) { Text("Clear log") }
        }
    }
}
