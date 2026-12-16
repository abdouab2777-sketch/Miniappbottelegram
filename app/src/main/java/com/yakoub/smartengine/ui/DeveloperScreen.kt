package com.yakoub.smartengine.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.yakoub.smartengine.automation.AutomationRunner
import com.yakoub.smartengine.browser.BrowserEngine
import com.yakoub.smartengine.browser.NetworkEvent
import com.yakoub.smartengine.ui.theme.Coral
import com.yakoub.smartengine.ui.theme.Lime
import com.yakoub.smartengine.ui.theme.Muted
import kotlinx.coroutines.launch
import org.json.JSONObject

private enum class DevPanel { ELEMENTS, NETWORK, CONSOLE, TIMELINE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeveloperScreen(engine: BrowserEngine, runner: AutomationRunner) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var panel by remember { mutableStateOf(DevPanel.ELEMENTS) }
    var snapshot by remember { mutableStateOf<JSONObject?>(null) }
    var inspectError by remember { mutableStateOf<String?>(null) }
    var network by remember { mutableStateOf<List<NetworkEvent>>(emptyList()) }
    var pageErrors by remember { mutableStateOf<List<String>>(emptyList()) }
    val runnerState by runner.state.collectAsState()
    val browser by engine.state.collectAsState()

    LaunchedEffect(engine) {
        launch { engine.networkEvents.collect { network = (listOf(it) + network).take(120) } }
        launch { engine.pageErrors.collect { pageErrors = (listOf("${it.message} · ${java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(it.timestamp))}") + pageErrors).take(80) } }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SectionTitle("Developer mode", "Page diagnostics · local to this device")
        Spacer(Modifier.height(8.dp))
        SurfaceCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.BugReport, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(browser.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    Text(browser.url.ifBlank { "No active page" }, style = MaterialTheme.typography.labelSmall, color = Muted, maxLines = 1)
                }
                IconButton(onClick = { scope.launch { runCatching { JSONObject(engine.inspectPage()) }.onSuccess { snapshot = it; inspectError = null }.onFailure { inspectError = it.message } } }) { Icon(Icons.Default.Refresh, "Capture DOM snapshot") }
            }
            Text("Network events use GeckoView's WebExtension webRequest metadata (no headers/bodies).", style = MaterialTheme.typography.labelSmall, color = Muted)
        }
        Spacer(Modifier.height(9.dp))
        ScrollableTabRow(selectedTabIndex = panel.ordinal, edgePadding = 0.dp, containerColor = MaterialTheme.colorScheme.background) {
            DevPanel.entries.forEach { item -> Tab(selected = panel == item, onClick = { panel = item }, text = { Text(item.name.lowercase().replaceFirstChar(Char::uppercase)) }) }
        }
        Spacer(Modifier.height(8.dp))
        when (panel) {
            DevPanel.ELEMENTS -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { scope.launch { runCatching { JSONObject(engine.inspectPage()) }.onSuccess { snapshot = it; inspectError = null }.onFailure { inspectError = it.message } } }) { Icon(Icons.Default.CenterFocusStrong, null); Text("Inspect page") }
                    OutlinedButton(onClick = {
                        val text = snapshot?.toString(2) ?: "No snapshot yet"
                        context.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "application/json"; putExtra(android.content.Intent.EXTRA_TEXT, text) }, "Share sanitized DOM snapshot"))
                    }, enabled = snapshot != null) { Icon(Icons.Default.Share, null); Text("Export snapshot") }
                }
                inspectError?.let { Text(it, color = Coral, style = MaterialTheme.typography.bodySmall) }
                val elements = snapshot?.optJSONArray("elements")
                if (elements == null) Text("Capture a snapshot to list interactive elements.", color = Muted)
                else LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                    items((0 until elements.length()).take(200).map { elements.getJSONObject(it) }.toList(), key = { it.optString("index") }) { element ->
                        SurfaceCard(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (element.optBoolean("visible")) Icons.Default.TouchApp else Icons.Default.VisibilityOff, null, tint = if (element.optBoolean("visible")) Lime else Muted)
                                Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("${element.optString("tag").uppercase()} · ${element.optString("name")}", style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                    Text(element.optString("selector"), style = MaterialTheme.typography.labelSmall, color = Muted, maxLines = 2)
                                }
                                if (!element.optBoolean("enabled")) Text("DISABLED", color = Coral, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            DevPanel.NETWORK -> {
                Text("${network.size} recent requests · host-only metadata", color = Muted, style = MaterialTheme.typography.bodySmall)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                    items(network, key = { "${it.timestamp}-${it.host}-${it.resourceType}" }) { event ->
                        SurfaceCard(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.SwapHoriz, null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) { Text(event.host, style = MaterialTheme.typography.bodyMedium); Text("${event.method} · ${event.resourceType}", color = Muted, style = MaterialTheme.typography.labelSmall) }
                                Text(java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(event.timestamp)), color = Muted, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            DevPanel.CONSOLE -> {
                Text("Page script failures are summarized; error text and stack traces are not retained.", color = Muted, style = MaterialTheme.typography.bodySmall)
                if (pageErrors.isEmpty()) Text("No JavaScript errors observed in this session.", color = Muted)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) { items(pageErrors) { item -> SurfaceCard(Modifier.fillMaxWidth()) { Text(item, color = Coral) } } }
            }
            DevPanel.TIMELINE -> {
                if (runnerState.logs.isEmpty()) Text("No automation execution yet.", color = Muted)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                    items(runnerState.logs.reversed(), key = { it.id }) { item -> SurfaceCard(Modifier.fillMaxWidth()) { Text(item.message); Text(item.kind.name, color = Muted, style = MaterialTheme.typography.labelSmall) } }
                }
            }
        }
    }
}
