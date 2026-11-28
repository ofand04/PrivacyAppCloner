package com.ofand04.virtualandroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ofand04.virtualandroid.runtime.GateSeverity
import com.ofand04.virtualandroid.model.EnvironmentState
import com.ofand04.virtualandroid.model.LocationPolicy
import com.ofand04.virtualandroid.model.NetworkPlan
import com.ofand04.virtualandroid.model.NetworkPlanner
import com.ofand04.virtualandroid.model.NetworkPolicy

@Composable
fun DashboardScreen(controller: AppController, onOpenSettings: (Destination) -> Unit) {
    var showCreate by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<EnvironmentView?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

    when (controller.phase) {
        LoadPhase.LOADING -> {
            Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Text("Opening encrypted storage…", modifier = Modifier.padding(top = 12.dp))
            }
            return
        }
        LoadPhase.STORAGE_ERROR -> {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionCard("Storage unavailable") {
                    Text(controller.storageError ?: "Unknown storage error.", color = MaterialTheme.colorScheme.error)
                    Button(onClick = { controller.load() }) { Text("Try again") }
                    OutlinedButton(onClick = { confirmReset = true }) { Text("Reset storage…") }
                }
            }
        }
        LoadPhase.READY -> Unit
    }

    if (controller.phase == LoadPhase.READY) {
        val running = controller.environments.count { it.state == EnvironmentState.RUNNING }
        LazyColumn(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionCard("Overview") {
                    KeyValue("Environments", controller.environments.size.toString())
                    KeyValue("Running", "$running of 4 slots")
                    KeyValue("Isolation", "Separate process and WebView data per environment (same app, same Android user)")
                    var font by remember { mutableFloatStateOf(controller.currentFontScale) }
                    var size by remember { mutableFloatStateOf(controller.currentUiScale) }
                    Text("Text size ${(font * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = font, onValueChange = { font = it }, onValueChangeFinished = { controller.setFontScale(font) },
                        valueRange = UiPrefs.MIN..UiPrefs.MAX
                    )
                    Text("Interface size ${(size * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = size, onValueChange = { size = it }, onValueChangeFinished = { controller.setUiScale(size) },
                        valueRange = UiPrefs.MIN..UiPrefs.MAX
                    )
                    Button(onClick = { showCreate = true }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("  New environment")
                    }
                }
            }
            controller.message?.let { msg ->
                item {
                    SectionCard("Notice") {
                        Text(msg)
                        TextButton(onClick = { controller.message = null }) { Text("Dismiss") }
                    }
                }
            }
            if (controller.environments.isEmpty()) {
                item {
                    EmptyState(
                        "No environments yet",
                        "Create one to get an isolated guest browser with its own identity, network policy and location."
                    )
                }
            }
            items(controller.environments, key = { it.profile.id }) { env ->
                EnvironmentCard(controller, env, onOpenSettings, onDelete = { toDelete = env })
            }
            item {
                Text(
                    "Author: ofand04",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)
                )
            }
        }
    }

    GateDialog(controller)

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("New environment") },
            text = {
                OutlinedTextField(
                    value = name, onValueChange = { name = it; error = null }, singleLine = true,
                    label = { Text("Name") }, isError = error != null,
                    supportingText = { error?.let { Text(it) } }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val e = controller.create(name)
                    if (e == null) showCreate = false else error = e
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }

    toDelete?.let { env ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete ${env.profile.name}?") },
            text = { Text("This stops the environment and permanently deletes its settings, saved credentials, cookies and site data.") },
            confirmButton = {
                TextButton(onClick = { controller.delete(env.profile.id); toDelete = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } }
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset storage?") },
            text = { Text("All environments, their credentials and site data will be permanently deleted.") },
            confirmButton = { TextButton(onClick = { controller.resetStorage(); confirmReset = false }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun EnvironmentCard(
    controller: AppController,
    env: EnvironmentView,
    onOpenSettings: (Destination) -> Unit,
    onDelete: () -> Unit
) {
    val p = env.profile
    val busyLabel = controller.busy[p.id]
    val plan = NetworkPlanner.resolve(p.networkPolicy, p.proxy, env.record?.proxyOverrideSupported ?: true)
    SectionCard(p.name) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            when (env.state) {
                EnvironmentState.RUNNING -> Badge("Running", BadgeKind.GOOD)
                EnvironmentState.STARTING -> Badge("Starting", BadgeKind.WARN)
                EnvironmentState.ERROR -> Badge("Error", BadgeKind.BAD)
                EnvironmentState.STOPPED -> Badge("Stopped", BadgeKind.NEUTRAL)
            }
            if (busyLabel != null) {
                CircularProgressIndicator(modifier = Modifier.padding(2.dp), strokeWidth = 2.dp)
                Text(busyLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
        KeyValue("Virtual device", "${com.ofand04.virtualandroid.model.GuestDefaults.model(p.model)} · Android ${com.ofand04.virtualandroid.model.GuestDefaults.release(p.androidRelease)}")
        KeyValue(
            "Network",
            when (plan) {
                is NetworkPlan.Blocked -> "Blocked — ${plan.reason}"
                NetworkPlan.Direct -> "Direct (real IP visible)"
                is NetworkPlan.ViaProxy -> "Via proxy ${plan.host}:${plan.port}"
            }
        )
        KeyValue(
            "Location",
            when (p.locationPolicy) {
                LocationPolicy.FIXED_VIRTUAL -> "Virtual ${"%.4f".format(java.util.Locale.ROOT, p.latitude ?: 0.0)}, ${"%.4f".format(java.util.Locale.ROOT, p.longitude ?: 0.0)}"
                LocationPolicy.BLOCKED -> "Denied to guest"
                LocationPolicy.UNAVAILABLE -> "Unavailable to guest"
            }
        )
        if (env.state == EnvironmentState.RUNNING) {
            env.record?.let { KeyValue("Verified route", routeText(it.route)) }
            env.resources?.uptimeMs?.let { KeyValue("Uptime", formatDuration(it)) }
            env.resources?.memoryKb?.let { KeyValue("Guest memory (PSS)", "${it / 1024} MB") }
        }
        env.resources?.let { KeyValue("Guest data on disk", formatBytes(it.storageBytes)) }
        p.lastError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (p.networkPolicy == NetworkPolicy.PROXY_ONLY && plan is NetworkPlan.Blocked && env.state != EnvironmentState.RUNNING) {
            Text("Configure the proxy in Network before starting, or choose another policy.", style = MaterialTheme.typography.bodySmall)
        }
        val running = env.state == EnvironmentState.RUNNING || env.state == EnvironmentState.STARTING
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!running) {
                Button(onClick = { controller.requestStart(p.id) }, enabled = busyLabel == null) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null); Text(" Start")
                }
            } else {
                OutlinedButton(onClick = { controller.stop(p.id) }, enabled = busyLabel == null) {
                    Icon(Icons.Default.Stop, contentDescription = null); Text(" Stop")
                }
                OutlinedButton(onClick = { controller.restart(p.id) }, enabled = busyLabel == null) {
                    Icon(Icons.Default.Refresh, contentDescription = null); Text(" Restart")
                }
            }
            OutlinedButton(onClick = onDelete, enabled = busyLabel == null) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { controller.selectedId = p.id; onOpenSettings(Destination.IDENTITY) }) { Text("Identity") }
            TextButton(onClick = { controller.selectedId = p.id; onOpenSettings(Destination.NETWORK) }) { Text("Network") }
            TextButton(onClick = { controller.selectedId = p.id; onOpenSettings(Destination.LOCATION) }) { Text("Location") }
        }
        if (running) Text("Setting changes apply the next time this environment starts.", style = MaterialTheme.typography.bodySmall)
    }
}

fun routeText(route: com.ofand04.virtualandroid.runtime.GuestRoute): String = when (route) {
    com.ofand04.virtualandroid.runtime.GuestRoute.PENDING -> "Pending"
    com.ofand04.virtualandroid.runtime.GuestRoute.BLOCKED -> "Blocked — no traffic"
    com.ofand04.virtualandroid.runtime.GuestRoute.DIRECT -> "Direct (not proxied)"
    com.ofand04.virtualandroid.runtime.GuestRoute.PROXY -> "Guest browser traffic is routed through the proxy"
}

@Composable
private fun GateDialog(controller: AppController) {
    when (val g = controller.gate) {
        null -> Unit
        is GateUi.Checking -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Privacy checks") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                    Text("Checking ${g.envName} before it starts…")
                }
            },
            confirmButton = {}
        )
        is GateUi.Result -> AlertDialog(
            onDismissRequest = { controller.dismissGate() },
            title = { Text(if (g.result.blocked) "Start blocked" else "Review before starting") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(g.result.checks) { c ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(c.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                when (c.severity) {
                                    GateSeverity.PASS -> Badge("Pass", BadgeKind.GOOD)
                                    GateSeverity.WARN -> Badge("Review", BadgeKind.WARN)
                                    GateSeverity.BLOCK -> Badge("Blocked", BadgeKind.BAD)
                                }
                            }
                            Text(c.detail, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                if (g.result.blocked) TextButton(onClick = { controller.dismissGate() }) { Text("Close") }
                else TextButton(onClick = { controller.confirmGate() }) { Text("Start anyway") }
            },
            dismissButton = {
                if (!g.result.blocked) TextButton(onClick = { controller.dismissGate() }) { Text("Cancel") }
            }
        )
    }
}
