package com.yakoub.smartengine.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.yakoub.smartengine.browser.BrowserEngine
import com.yakoub.smartengine.ui.theme.Lime
import com.yakoub.smartengine.ui.theme.Muted
import com.yakoub.smartengine.ui.theme.PanelRaised

@Composable
fun HomeScreen(engine: BrowserEngine, onOpen: (Destination) -> Unit, onSettings: () -> Unit, onHistory: () -> Unit) {
    val browser by engine.state.collectAsState()
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 10.dp)) {
        Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(PanelRaised, MaterialTheme.colorScheme.surface)), RoundedCornerShape(28.dp)).padding(22.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                StatusPill(if (browser.extensionReady) "ENGINE ONLINE" else "STARTING ENGINE", if (browser.extensionReady) Lime else MaterialTheme.colorScheme.secondary)
                Icon(Icons.Default.AutoAwesome, null, tint = Lime)
            }
            Spacer(Modifier.height(20.dp))
            Text("The web,\non your terms.", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(8.dp))
            Text("A Gecko-powered browser with a transparent, user-controlled automation toolkit.", style = MaterialTheme.typography.bodyMedium, color = Muted)
            Spacer(Modifier.height(22.dp))
            Button(onClick = { onOpen(Destination.Browser) }, enabled = browser.extensionReady, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Default.Public, null); Spacer(Modifier.width(9.dp)); Text("Open browser")
            }
        }
        Spacer(Modifier.height(22.dp))
        SectionTitle("Workspace", "Choose a tool to continue")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickAction(Modifier.weight(1f), "Automation", "Build a workflow", Icons.Default.PlayCircle, onClick = { onOpen(Destination.Automation) })
            QuickAction(Modifier.weight(1f), "Tasks", "Reusable routines", Icons.Default.AccountTree, onClick = { onOpen(Destination.Tasks) })
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickAction(Modifier.weight(1f), "Developer", "Inspect a page", Icons.Default.Terminal, onClick = { onOpen(Destination.Developer) })
            QuickAction(Modifier.weight(1f), "History", "Recent activity", Icons.Default.History, onClick = onHistory)
        }
        Spacer(Modifier.height(18.dp))
        SurfaceCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Security, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Private by design", style = MaterialTheme.typography.titleSmall)
                    Text("Tasks and browsing data stay on this device. Sensitive fields are excluded from automation.", style = MaterialTheme.typography.bodySmall, color = Muted)
                }
                IconButton(onClick = onSettings) { Icon(Icons.Default.ChevronRight, "Privacy settings") }
            }
        }
        Spacer(Modifier.height(12.dp))
        browser.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun QuickAction(modifier: Modifier, title: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    SurfaceCard(modifier) {
        IconButton(onClick = onClick, modifier = Modifier.size(42.dp).background(PanelRaised, RoundedCornerShape(14.dp))) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(description, style = MaterialTheme.typography.bodySmall, color = Muted)
        Spacer(Modifier.height(3.dp))
        TextButton(onClick = onClick, contentPadding = PaddingValues(0.dp)) { Text("Open", style = MaterialTheme.typography.labelMedium) }
    }
}
