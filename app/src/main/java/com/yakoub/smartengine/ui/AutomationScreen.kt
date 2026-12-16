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
import androidx.compose.ui.unit.dp
import com.yakoub.smartengine.automation.AutomationRunner
import com.yakoub.smartengine.automation.AutomationTask
import com.yakoub.smartengine.automation.RunStatus
import com.yakoub.smartengine.browser.BrowserEngine
import com.yakoub.smartengine.tasks.TaskRepository
import com.yakoub.smartengine.ui.theme.Coral
import com.yakoub.smartengine.ui.theme.Lime
import com.yakoub.smartengine.ui.theme.Muted
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun AutomationScreen(engine: BrowserEngine, repository: TaskRepository, runner: AutomationRunner, preferredTask: AutomationTask?, onTaskSelected: (AutomationTask?) -> Unit) {
    val scope = rememberCoroutineScope()
    val state by runner.state.collectAsState()
    val browser by engine.state.collectAsState()
    var tasks by remember { mutableStateOf<List<AutomationTask>>(emptyList()) }
    var menu by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(repository) { tasks = repository.all() }
    LaunchedEffect(tasks, preferredTask) {
        if (preferredTask == null && tasks.isNotEmpty()) onTaskSelected(tasks.first())
    }
    val currentTask = preferredTask?.let { picked -> tasks.firstOrNull { it.id == picked.id } ?: picked }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        SectionTitle("Automation", "Deterministic, inspectable workflows")
        Spacer(Modifier.height(14.dp))
        SurfaceCard(Modifier.fillMaxWidth()) {
            Eyebrow("Active page")
            Spacer(Modifier.height(6.dp))
            Text(browser.title.ifBlank { "No page title" }, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(browser.url.ifBlank { "Open the Browser tab first" }, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            Spacer(Modifier.height(13.dp))
            Box {
                OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth(), enabled = tasks.isNotEmpty()) {
                    Text(currentTask?.name ?: "Choose a saved workflow", modifier = Modifier.weight(1f), maxLines = 1)
                    Icon(Icons.Default.ExpandMore, null)
                }
                DropdownMenu(menu, { menu = false }) {
                    tasks.forEach { task -> DropdownMenuItem(text = { Text(task.name) }, onClick = { onTaskSelected(task); menu = false }) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { currentTask?.let { selected -> job = scope.launch { runner.run(selected) } } },
                    enabled = currentTask != null && state.status !in setOf(RunStatus.RUNNING, RunStatus.PAUSED), modifier = Modifier.weight(1f)
                ) { Icon(Icons.Default.PlayArrow, null); Text("Start") }
                OutlinedButton(onClick = runner::pause, enabled = state.status == RunStatus.RUNNING, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Pause, null); Text("Pause") }
                OutlinedButton(onClick = runner::resume, enabled = state.status == RunStatus.PAUSED, modifier = Modifier.weight(1f)) { Icon(Icons.Default.PlayArrow, null); Text("Resume") }
                IconButton(onClick = { scope.launch { runner.stop(); job?.cancel() } }, enabled = state.status in setOf(RunStatus.RUNNING, RunStatus.PAUSED)) { Icon(Icons.Default.StopCircle, "Stop", tint = MaterialTheme.colorScheme.error) }
            }
        }
        Spacer(Modifier.height(12.dp))
        SurfaceCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Eyebrow("Run status")
                    Text(state.status.name, style = MaterialTheme.typography.titleMedium, color = when (state.status) { RunStatus.FAILED -> Coral; RunStatus.SUCCEEDED -> Lime; else -> MaterialTheme.colorScheme.onSurface })
                }
                Text("${state.currentStep} / ${state.totalSteps}", color = Muted)
            }
            if (state.totalSteps > 0) LinearProgressIndicator(progress = { state.currentStep.toFloat() / state.totalSteps }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
        }
        Spacer(Modifier.height(14.dp))
        SectionTitle("Execution timeline", "Each action, outcome and retry")
        Spacer(Modifier.height(8.dp))
        if (state.logs.isEmpty()) Text("Run a workflow to see the step-by-step timeline.", color = Muted, style = MaterialTheme.typography.bodySmall)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
            items(state.logs.reversed(), key = { it.id }) { log ->
                SurfaceCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (log.success == true) Icons.Default.CheckCircle else Icons.Default.ErrorOutline, null, tint = if (log.success == true) Lime else Coral)
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) { Text(log.message, style = MaterialTheme.typography.bodyMedium); Text(log.kind.name, color = Muted, style = MaterialTheme.typography.labelSmall) }
                        Text(java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(log.timestamp)), color = Muted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
