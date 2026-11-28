package com.ofand04.virtualandroid.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.ofand04.virtualandroid.apps.AppsController

enum class Destination(val label: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Default.Dashboard),
    APPS("Apps", Icons.Default.Apps),
    IDENTITY("Identity", Icons.Default.Badge),
    NETWORK("Network", Icons.Default.Public),
    LOCATION("Region", Icons.Default.LocationOn),
    SECURITY("Security", Icons.Default.Security)
}

@Composable
fun AppRoot(controller: AppController, apps: AppsController) {
    var current by rememberSaveable { mutableStateOf(Destination.DASHBOARD) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        Surface(Modifier.fillMaxSize()) {
            Scaffold(
                bottomBar = {
                    if (!wide) {
                        NavigationBar {
                            Destination.entries.forEach { d ->
                                NavigationBarItem(
                                    selected = d == current, onClick = { current = d },
                                    icon = { Icon(d.icon, contentDescription = d.label) },
                                    label = { Text(d.label) }
                                )
                            }
                        }
                    }
                }
            ) { padding ->
                Row(Modifier.fillMaxSize().padding(padding)) {
                    if (wide) {
                        NavigationRail {
                            Destination.entries.forEach { d ->
                                NavigationRailItem(
                                    selected = d == current, onClick = { current = d },
                                    icon = { Icon(d.icon, contentDescription = d.label) },
                                    label = { Text(d.label) }
                                )
                            }
                        }
                    }
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        Box(Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                            when (current) {
                                Destination.DASHBOARD -> DashboardScreen(controller) { current = it }
                                Destination.APPS -> AppsScreen(apps)
                                Destination.IDENTITY -> IdentityScreen(controller)
                                Destination.NETWORK -> NetworkScreen(controller)
                                Destination.LOCATION -> LocationScreen(controller)
                                Destination.SECURITY -> SecurityScreen(controller)
                            }
                        }
                    }
                }
            }
        }
    }
}
