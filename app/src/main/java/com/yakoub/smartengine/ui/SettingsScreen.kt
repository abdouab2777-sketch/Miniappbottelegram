package com.yakoub.smartengine.ui

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.yakoub.smartengine.ui.theme.Muted

@Composable
fun SettingsScreen(engine: com.yakoub.smartengine.browser.BrowserEngine, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("browser-settings", Context.MODE_PRIVATE) }
    var privateMode by remember { mutableStateOf(prefs.getBoolean("private_mode", false)) }
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
            SectionTitle("Settings", "Control local browser behavior")
        }
        Spacer(Modifier.height(12.dp))
        SurfaceCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.VisibilityOff, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Private browsing", style = MaterialTheme.typography.titleMedium)
                    Text("Use an isolated, non-persistent GeckoView session next time the browser opens.", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = privateMode, onCheckedChange = { value -> privateMode = value; prefs.edit().putBoolean("private_mode", value).apply(); if (value) engine.clearHistory() })
            }
            Text("The current tab keeps its existing cookie store until you close it. New browser sessions use this setting.", style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(top = 9.dp))
        }
        Spacer(Modifier.height(12.dp))
        SurfaceCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Security, null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Sensitive data protection", style = MaterialTheme.typography.titleMedium)
                    Text("Password, token and payment fields are never read or filled. Network logs keep host and request metadata only; no headers or bodies.", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        SurfaceCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Psychology, null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("AI providers", style = MaterialTheme.typography.titleMedium)
                    Text("No AI provider is configured. Workflows run locally and deterministically; provider setup can be added without changing the automation driver.", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(engine: com.yakoub.smartengine.browser.BrowserEngine, onBack: () -> Unit, onOpenBrowser: () -> Unit) {
    val history by engine.history.collectAsState()
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
            SectionTitle("Recent history", "Temporary and private-mode aware", action = {
                TextButton(onClick = engine::clearHistory, enabled = history.isNotEmpty()) { Text("Clear") }
            })
        }
        if (history.isEmpty()) {
            SurfaceCard(Modifier.fillMaxWidth()) { Text("No recent pages", style = MaterialTheme.typography.titleMedium); Text("This list is held in memory only and is cleared when the app process ends.", color = Muted, style = MaterialTheme.typography.bodySmall) }
        } else {
            androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(history.size) { index ->
                    val item = history[index]
                    SurfaceCard(Modifier.fillMaxWidth()) {
                        TextButton(onClick = { engine.navigate(item.url); onOpenBrowser() }, contentPadding = PaddingValues(0.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Language, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) { Text(item.title, color = MaterialTheme.colorScheme.onSurface, maxLines = 1); Text(item.url, color = Muted, style = MaterialTheme.typography.labelSmall) }
                                Text(java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(item.visitedAt)), color = Muted, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
