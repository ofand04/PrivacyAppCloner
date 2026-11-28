package com.ofand04.virtualandroid.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ofand04.virtualandroid.apps.AppGateUi
import com.ofand04.virtualandroid.apps.AppsController
import com.ofand04.virtualandroid.apps.GuestApp
import com.ofand04.virtualandroid.runtime.GateSeverity

@Composable
fun AppsScreen(apps: AppsController) {
    LaunchedEffect(Unit) { apps.refresh() }
    var toRemove by remember { mutableStateOf<GuestApp?>(null) }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) apps.installFromFile(uri)
    }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!apps.available) {
            SectionCard("Apps") {
                Text(apps.unavailableReason ?: "App virtualization is not available.", style = MaterialTheme.typography.bodyMedium)
            }
            return@Column
        }

        SectionCard("Virtual space") {
            Text(
                "Apps added here run inside this app with their own data. They use the device's normal network and cannot use " +
                    "location, camera, microphone, contacts, SMS or storage, because this app holds none of those permissions.",
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { apps.openPicker() }) { Text("Add installed app") }
                OutlinedButton(onClick = { filePicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) }) {
                    Text("Add APK file")
                }
            }
            if (apps.loading) CircularProgressIndicator(strokeWidth = 2.dp)
            apps.message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { apps.message = null }) { Text("Dismiss") }
            }
        }

        if (apps.guestApps.isEmpty() && !apps.loading) {
            EmptyState("No apps yet", "Add an installed app or an APK file to run it in the virtual space.")
        }

        apps.guestApps.forEach { app ->
            val busyLabel = apps.busy[app.packageName]
            SectionCard(app.label) {
                Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (busyLabel != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(strokeWidth = 2.dp)
                        Text(busyLabel, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { apps.requestLaunch(app) }, enabled = busyLabel == null) { Text("Open") }
                    OutlinedButton(onClick = { apps.stop(app) }, enabled = busyLabel == null) { Text("Stop") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { apps.clearData(app) }, enabled = busyLabel == null) { Text("Clear data") }
                    TextButton(onClick = { toRemove = app }, enabled = busyLabel == null) { Text("Remove") }
                }
            }
        }
    }

    if (apps.showPicker) {
        AlertDialog(
            onDismissRequest = { apps.showPicker = false },
            title = { Text("Add installed app") },
            text = {
                if (apps.hostApps.isEmpty()) {
                    Text("No launchable apps were found.")
                } else {
                    LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(apps.hostApps, key = { it.packageName }) { app ->
                            TextButton(onClick = { apps.installFromHost(app) }, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(app.label)
                                    Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { apps.showPicker = false }) { Text("Close") } }
        )
    }

    toRemove?.let { app ->
        AlertDialog(
            onDismissRequest = { toRemove = null },
            title = { Text("Remove ${app.label}?") },
            text = { Text("The app and all of its data inside the virtual space will be deleted. The real app on the device is not touched.") },
            confirmButton = { TextButton(onClick = { apps.remove(app); toRemove = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { toRemove = null }) { Text("Cancel") } }
        )
    }

    when (val g = apps.gate) {
        null -> Unit
        is AppGateUi.Checking -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Launch checks") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                    Text("Checking ${g.label}…")
                }
            },
            confirmButton = {}
        )
        is AppGateUi.Result -> AlertDialog(
            onDismissRequest = { apps.dismissGate() },
            title = { Text(if (g.result.blocked) "Launch blocked" else "Review before opening") },
            text = {
                LazyColumn(Modifier.heightIn(max = 400.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                if (g.result.blocked) TextButton(onClick = { apps.dismissGate() }) { Text("Close") }
                else TextButton(onClick = { apps.confirmLaunch() }) { Text("Open anyway") }
            },
            dismissButton = { if (!g.result.blocked) TextButton(onClick = { apps.dismissGate() }) { Text("Cancel") } }
        )
    }
}
