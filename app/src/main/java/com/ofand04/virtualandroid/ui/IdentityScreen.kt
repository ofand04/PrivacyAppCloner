package com.ofand04.virtualandroid.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ofand04.virtualandroid.model.IdentityKind
import com.ofand04.virtualandroid.model.IdentityReport
import com.ofand04.virtualandroid.model.NetworkPlanner
import com.ofand04.virtualandroid.model.ViewportPreset

@Composable
fun IdentityScreen(controller: AppController) {
    val env = controller.selected
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (env == null) {
            EmptyState("No environment selected", "Create an environment on the Dashboard first.")
            return@Column
        }
        EnvironmentSelector(controller)
        val p = env.profile
        var model by remember(p.id, p.model) { mutableStateOf(p.model) }
        var release by remember(p.id, p.androidRelease) { mutableStateOf(p.androidRelease) }
        var language by remember(p.id, p.languageTag) { mutableStateOf(p.languageTag) }
        var error by remember(p.id) { mutableStateOf<String?>(null) }
        var saved by remember(p.id) { mutableStateOf(false) }

        SectionCard("Virtual device identity") {
            Text(
                "These values are what the guest browser reports. They do not change the phone itself.",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedTextField(model, { model = it; saved = false }, label = { Text("Device model") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(release, { release = it; saved = false }, label = { Text("Android release") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(language, { language = it; saved = false }, label = { Text("Language tag") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (saved) Text("Saved. Restart the environment to apply.", style = MaterialTheme.typography.bodySmall)
            Button(onClick = {
                error = controller.saveIdentity(p.id, model, release, language)
                saved = error == null
            }) { Text("Save identity") }
        }

        var zoom by remember(p.id, p.textZoomPercent) { mutableFloatStateOf(p.textZoomPercent.toFloat()) }
        var viewport by remember(p.id, p.viewport) { mutableStateOf(p.viewport) }
        var displayError by remember(p.id) { mutableStateOf<String?>(null) }
        var displaySaved by remember(p.id) { mutableStateOf(false) }
        SectionCard("Guest display") {
            Text("Text size and window width used inside this environment's browser.", style = MaterialTheme.typography.bodySmall)
            Text("Text size ${zoom.toInt()}%", style = MaterialTheme.typography.bodyMedium)
            Slider(value = zoom, onValueChange = { zoom = it; displaySaved = false }, valueRange = 50f..200f, steps = 29)
            Text("Window width", style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ViewportPreset.entries.forEach { v ->
                    FilterChip(viewport == v, { viewport = v; displaySaved = false }, label = { Text(if (v.widthDp == 0) v.label else "${v.label} ${v.widthDp}dp") })
                }
            }
            displayError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (displaySaved) Text("Saved. Restart the environment to apply.", style = MaterialTheme.typography.bodySmall)
            Button(onClick = {
                displayError = controller.saveDisplay(p.id, zoom.toInt(), viewport)
                displaySaved = displayError == null
            }) { Text("Save display") }
        }

        val plan = NetworkPlanner.resolve(p.networkPolicy, p.proxy, env.record?.proxyOverrideSupported ?: true)
        SectionCard("What the guest sees") {
            IdentityReport.build(p, plan).forEach { row ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(row.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        when (row.kind) {
                            IdentityKind.VIRTUAL -> Badge("Virtual", BadgeKind.GOOD)
                            IdentityKind.GENUINE -> Badge("Genuine (host)", BadgeKind.WARN)
                            IdentityKind.UNAVAILABLE -> Badge("Unavailable", BadgeKind.NEUTRAL)
                        }
                    }
                    Text(row.value, style = MaterialTheme.typography.bodyMedium)
                    Text(row.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
