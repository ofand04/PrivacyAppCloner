package com.ofand04.virtualandroid.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.ofand04.virtualandroid.model.LocationPolicy
import java.util.Locale

private data class Preset(val name: String, val lat: Double, val lon: Double)

private val ZONE_PRESETS = listOf(
    "UTC", "Europe/London", "Europe/Berlin",
    "America/New_York", "America/Los_Angeles", "Asia/Tokyo",
    "Asia/Kolkata", "Australia/Sydney", "America/Sao_Paulo"
)

private val PRESETS = listOf(
    Preset("London", 51.5074, -0.1278),
    Preset("New York", 40.7128, -74.0060),
    Preset("Tokyo", 35.6762, 139.6503),
    Preset("Sydney", -33.8688, 151.2093),
    Preset("São Paulo", -23.5505, -46.6333),
    Preset("Nairobi", -1.2921, 36.8219)
)

@Composable
fun LocationScreen(controller: AppController) {
    val env = controller.selected
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (env == null) {
            EmptyState("No environment selected", "Create an environment on the Dashboard first.")
            return@Column
        }
        EnvironmentSelector(controller)
        val p = env.profile
        var policy by remember(p.id, p.locationPolicy) { mutableStateOf(p.locationPolicy) }
        var lat by remember(p.id, p.latitude) { mutableStateOf(p.latitude?.let { String.format(Locale.ROOT, "%.6f", it) } ?: "") }
        var lon by remember(p.id, p.longitude) { mutableStateOf(p.longitude?.let { String.format(Locale.ROOT, "%.6f", it) } ?: "") }
        var error by remember(p.id) { mutableStateOf<String?>(null) }
        var saved by remember(p.id) { mutableStateOf(false) }

        SectionCard("Virtual GPS") {
            Text(
                "Applies only inside this environment's guest browser, through its geolocation API. " +
                    "The phone's GPS hardware and real location are never read or changed.",
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(policy == LocationPolicy.FIXED_VIRTUAL, { policy = LocationPolicy.FIXED_VIRTUAL; saved = false }, label = { Text("Virtual") })
                FilterChip(policy == LocationPolicy.BLOCKED, { policy = LocationPolicy.BLOCKED; saved = false }, label = { Text("Denied") })
                FilterChip(policy == LocationPolicy.UNAVAILABLE, { policy = LocationPolicy.UNAVAILABLE; saved = false }, label = { Text("Unavailable") })
            }
            if (policy == LocationPolicy.FIXED_VIRTUAL) {
                OutlinedTextField(lat, { lat = it; saved = false }, label = { Text("Latitude (-90 to 90)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(lon, { lon = it; saved = false }, label = { Text("Longitude (-180 to 180)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Tap the map to pick a point, or choose a city:", style = MaterialTheme.typography.bodySmall)
                val parsedLat = lat.toDoubleOrNull()
                val parsedLon = lon.toDoubleOrNull()
                val gridColor = MaterialTheme.colorScheme.outline
                val markerColor = MaterialTheme.colorScheme.primary
                val bg = MaterialTheme.colorScheme.surface
                Canvas(
                    Modifier.fillMaxWidth().aspectRatio(2f).pointerInput(Unit) {
                        detectTapGestures { tap ->
                            val la = 90.0 - (tap.y / size.height) * 180.0
                            val lo = (tap.x / size.width) * 360.0 - 180.0
                            lat = String.format(Locale.ROOT, "%.6f", la.coerceIn(-90.0, 90.0))
                            lon = String.format(Locale.ROOT, "%.6f", lo.coerceIn(-180.0, 180.0))
                            saved = false
                        }
                    }
                ) {
                    drawRect(bg)
                    for (i in 0..12) {
                        val x = size.width * i / 12f
                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = if (i == 6) 2f else 1f)
                    }
                    for (i in 0..6) {
                        val y = size.height * i / 6f
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = if (i == 3) 2f else 1f)
                    }
                    if (parsedLat != null && parsedLon != null && parsedLat in -90.0..90.0 && parsedLon in -180.0..180.0) {
                        val cx = ((parsedLon + 180.0) / 360.0 * size.width).toFloat()
                        val cy = ((90.0 - parsedLat) / 180.0 * size.height).toFloat()
                        drawCircle(markerColor, radius = 10f, center = Offset(cx, cy))
                        drawLine(markerColor, Offset(cx - 22f, cy), Offset(cx + 22f, cy), strokeWidth = 3f)
                        drawLine(markerColor, Offset(cx, cy - 22f), Offset(cx, cy + 22f), strokeWidth = 3f)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PRESETS.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { c ->
                                    FilterChip(false, {
                                        lat = String.format(Locale.ROOT, "%.6f", c.lat)
                                        lon = String.format(Locale.ROOT, "%.6f", c.lon)
                                        saved = false
                                    }, label = { Text(c.name) })
                                }
                            }
                        }
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (saved) Text("Saved. Restart the environment to apply.", style = MaterialTheme.typography.bodySmall)
            Button(onClick = {
                error = controller.saveLocation(p.id, policy, lat, lon)
                saved = error == null
            }) { Text("Save location") }
            if (env.record?.locationApplied == false && env.state == com.ofand04.virtualandroid.model.EnvironmentState.RUNNING && policy == LocationPolicy.FIXED_VIRTUAL) {
                Text("This device's WebView cannot inject the virtual position; the guest sees location as denied.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Text(
                "Time zone is not changed, so a virtual location can still disagree with the device time zone.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        var zone by remember(p.id, p.timeZoneId) { mutableStateOf(p.timeZoneId) }
        var zoneError by remember(p.id) { mutableStateOf<String?>(null) }
        var zoneSaved by remember(p.id) { mutableStateOf(false) }
        SectionCard("Virtual time zone") {
            Text(
                "Changes the time zone that the guest's date and time APIs report. The device clock and UTC time are not " +
                    "changed. Setters, the multi-argument Date constructor and offset-less date strings still use the device zone.",
                style = MaterialTheme.typography.bodySmall
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ZONE_PRESETS.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { id ->
                            FilterChip(zone == id, { zone = id; zoneSaved = false }, label = { Text(id.substringAfter('/').replace('_', ' ')) })
                        }
                    }
                }
            }
            OutlinedTextField(zone, { zone = it; zoneSaved = false }, label = { Text("Zone id (empty = device time zone)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            zoneError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (zoneSaved) Text("Saved. Restart the environment to apply.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { zoneError = controller.saveTimeZone(p.id, zone); zoneSaved = zoneError == null }) { Text("Save time zone") }
                OutlinedButton(onClick = { zone = ""; zoneError = controller.saveTimeZone(p.id, ""); zoneSaved = zoneError == null }) { Text("Use device zone") }
            }
        }
    }
}
