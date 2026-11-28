package com.ofand04.virtualandroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ofand04.virtualandroid.model.NetworkPlan
import com.ofand04.virtualandroid.model.NetworkPlanner
import com.ofand04.virtualandroid.model.NetworkPolicy
import com.ofand04.virtualandroid.model.ProxyProtocol
import com.ofand04.virtualandroid.net.ProxyTestResult

@Composable
fun NetworkScreen(controller: AppController) {
    val env = controller.selected
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (env == null) {
            EmptyState("No environment selected", "Create an environment on the Dashboard first.")
            return@Column
        }
        EnvironmentSelector(controller)
        val p = env.profile

        SectionCard("Network policy") {
            Text("There is no automatic fallback: if the chosen policy cannot be met, the guest loads nothing.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(p.networkPolicy == NetworkPolicy.PROXY_ONLY, { controller.savePolicy(p.id, NetworkPolicy.PROXY_ONLY) }, label = { Text("Proxy only") })
                FilterChip(p.networkPolicy == NetworkPolicy.DIRECT, { controller.savePolicy(p.id, NetworkPolicy.DIRECT) }, label = { Text("Direct") })
                FilterChip(p.networkPolicy == NetworkPolicy.BLOCKED, { controller.savePolicy(p.id, NetworkPolicy.BLOCKED) }, label = { Text("Blocked") })
            }
            if (p.networkPolicy == NetworkPolicy.DIRECT) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(p.directAcknowledged, { controller.setDirectAcknowledged(p.id, it) })
                    Text("I understand sites will see my real IP address", modifier = Modifier.weight(1f))
                }
            }
            val plan = NetworkPlanner.resolve(p.networkPolicy, p.proxy, env.record?.proxyOverrideSupported ?: true)
            when (plan) {
                is NetworkPlan.Blocked -> Badge("Blocked", BadgeKind.BAD)
                NetworkPlan.Direct -> Badge("Direct — real IP visible", BadgeKind.WARN)
                is NetworkPlan.ViaProxy -> Badge("Will use proxy ${plan.host}:${plan.port}", BadgeKind.GOOD)
            }
            if (plan is NetworkPlan.Blocked) Text(plan.reason, style = MaterialTheme.typography.bodySmall)
            val live = env.record
            Text(
                if (env.state == com.ofand04.virtualandroid.model.EnvironmentState.RUNNING && live != null)
                    "Live guest status: ${routeText(live.route)}"
                else "Live guest status: environment is not running.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Routing covers the guest browser only. It is not a device-wide VPN and cannot route other apps. " +
                    "DNS and WebRTC leaks are not independently verified.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        var enabled by remember(p.id, p.proxy.enabled) { mutableStateOf(p.proxy.enabled) }
        var protocol by remember(p.id, p.proxy.protocol) { mutableStateOf(p.proxy.protocol) }
        var host by remember(p.id, p.proxy.host) { mutableStateOf(p.proxy.host) }
        var port by remember(p.id, p.proxy.port) { mutableStateOf(if (p.proxy.port == 0) "" else p.proxy.port.toString()) }
        var user by remember(p.id, p.proxy.username) { mutableStateOf(p.proxy.username) }
        var pass by remember(p.id) { mutableStateOf("") }
        var clear by remember(p.id) { mutableStateOf(false) }
        var error by remember(p.id) { mutableStateOf<String?>(null) }
        var saved by remember(p.id) { mutableStateOf(false) }

        SectionCard("Proxy") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Switch(enabled, { enabled = it; saved = false })
                Text(if (enabled) "Proxy enabled" else "Proxy disabled")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(protocol == ProxyProtocol.SOCKS5, { protocol = ProxyProtocol.SOCKS5; saved = false }, label = { Text("SOCKS5") })
                FilterChip(protocol == ProxyProtocol.HTTP_CONNECT, { protocol = ProxyProtocol.HTTP_CONNECT; saved = false }, label = { Text("HTTP") })
            }
            OutlinedTextField(host, { host = it; saved = false }, label = { Text("Host") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(port, { port = it.filter(Char::isDigit).take(5); saved = false }, label = { Text("Port") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(user, { user = it; saved = false }, label = { Text("Username (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                pass, { pass = it; saved = false },
                label = { Text(if (p.proxy.password.isNotEmpty()) "Password (stored — leave blank to keep)" else "Password (optional)") },
                singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(clear, { clear = it; saved = false })
                Text("Remove stored credentials")
            }
            if (protocol == ProxyProtocol.SOCKS5 && (user.isNotEmpty() || pass.isNotEmpty())) {
                Text("Android WebView cannot authenticate to SOCKS5. Guests will be blocked; use an HTTP proxy for credentials.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (saved) Text("Saved. Restart the environment to apply.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    error = controller.saveProxy(p.id, enabled, protocol, host, port, user, pass, clear)
                    saved = error == null
                    if (saved) { pass = ""; clear = false }
                }) { Text("Save proxy") }
                OutlinedButton(onClick = { controller.testProxy(p.id) }, enabled = controller.proxyTests[p.id] != ProxyUiState.Testing) { Text("Test connection") }
            }
            when (val t = controller.proxyTests[p.id]) {
                ProxyUiState.Testing -> CircularProgressIndicator(strokeWidth = 2.dp)
                is ProxyUiState.Done -> when (val r = t.result) {
                    is ProxyTestResult.Success -> Text("Works: ${r.detail} (${r.latencyMs} ms). This tests the saved settings from the app, not live guest traffic.", style = MaterialTheme.typography.bodySmall)
                    is ProxyTestResult.Failure -> Text("Failed: ${r.reason}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                null -> Text("The test performs a real handshake with the saved proxy settings.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
