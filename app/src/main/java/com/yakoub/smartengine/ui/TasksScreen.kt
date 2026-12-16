package com.yakoub.smartengine.ui

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.yakoub.smartengine.automation.ActionType
import com.yakoub.smartengine.automation.AutomationStep
import com.yakoub.smartengine.automation.AutomationTask
import com.yakoub.smartengine.tasks.TaskRepository
import com.yakoub.smartengine.ui.theme.Muted
import kotlinx.coroutines.launch

@Composable
fun TasksScreen(repository: TaskRepository, onRun: (AutomationTask) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tasks by remember { mutableStateOf<List<AutomationTask>>(emptyList()) }
    var createDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<AutomationTask?>(null) }
    var importDialog by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(repository) { tasks = repository.all() }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        SectionTitle("Task library", "Private workflows saved on this device", action = {
            IconButton(onClick = { importDialog = true }) { Icon(Icons.Default.FileOpen, "Import") }
            IconButton(onClick = { scope.launch { runCatching { repository.exportJson() }.onSuccess { json ->
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "application/json"; putExtra(Intent.EXTRA_TEXT, json) }, "Export tasks"))
            } } }) { Icon(Icons.Default.IosShare, "Export") }
        })
        Spacer(Modifier.height(14.dp))
        Button(onClick = { createDialog = true }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(15.dp)) {
            Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Create workflow")
        }
        Spacer(Modifier.height(14.dp))
        if (tasks.isEmpty()) SurfaceCard(Modifier.fillMaxWidth()) {
            Icon(Icons.Default.AccountTree, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp)); Text("Your task library is empty", style = MaterialTheme.typography.titleMedium)
            Text("Create a task, choose steps, and run it against the page currently open in the browser.", color = Muted, style = MaterialTheme.typography.bodySmall)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                items(tasks, key = { it.id }) { task ->
                    SurfaceCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Bolt, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(task.name, style = MaterialTheme.typography.titleMedium)
                                Text("${task.steps.count { it.enabled }} steps · ${if (task.enabled) "Enabled" else "Disabled"}", color = Muted, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { scope.launch { repository.setEnabled(task, !task.enabled); tasks = repository.all() } }) {
                                Icon(if (task.enabled) Icons.Default.ToggleOn else Icons.Default.ToggleOff, "Toggle task", tint = if (task.enabled) MaterialTheme.colorScheme.primary else Muted)
                            }
                        }
                        if (task.description.isNotBlank()) Text(task.description, color = Muted, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(9.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = { onRun(task) }, enabled = task.enabled && task.steps.isNotEmpty(), modifier = Modifier.weight(1f)) { Icon(Icons.Default.PlayArrow, null); Text("Run now") }
                            IconButton(onClick = { editingTask = task }) { Icon(Icons.Default.Edit, "Edit workflow") }
                            IconButton(onClick = { scope.launch { repository.duplicate(task); tasks = repository.all(); notice = "Workflow copied" } }) { Icon(Icons.Default.ContentCopy, "Duplicate") }
                            IconButton(onClick = { scope.launch { repository.delete(task.id); tasks = repository.all() } }) { Icon(Icons.Default.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        notice?.let { Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(8.dp)) }
    }
    if (createDialog || editingTask != null) CreateTaskDialog(
        existing = editingTask,
        onDismiss = { createDialog = false; editingTask = null },
        onSave = { task -> scope.launch { repository.save(task); tasks = repository.all(); createDialog = false; editingTask = null } }
    )
    if (importDialog) ImportTasksDialog(
        onDismiss = { importDialog = false },
        onImport = { json -> scope.launch { runCatching { repository.importJson(json) }.onSuccess { count -> tasks = repository.all(); notice = "Imported $count task(s)" }.onFailure { notice = "Could not import JSON: ${it.message}" }; importDialog = false } }
    )
}

@Composable
private fun CreateTaskDialog(existing: AutomationTask?, onDismiss: () -> Unit, onSave: (AutomationTask) -> Unit) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }
    var steps by remember(existing) { mutableStateOf(existing?.steps ?: listOf(AutomationStep(type = ActionType.INSPECT))) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New workflow") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 540.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(name, { name = it.take(60) }, label = { Text("Workflow name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description, { description = it.take(160) }, label = { Text("What does it do? (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Steps", style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = { steps = steps + AutomationStep(type = ActionType.CLICK) }) { Icon(Icons.Default.Add, null); Text("Add") }
                }
                steps.forEachIndexed { index, step ->
                    StepEditorRow(step, onChange = { next -> steps = steps.toMutableList().also { it[index] = next } }, onMove = { delta ->
                        val target = index + delta
                        if (target in steps.indices) steps = steps.toMutableList().also { list -> val current = list[index]; list[index] = list[target]; list[target] = current }
                    }, onDelete = { if (steps.size > 1) steps = steps.filterIndexed { i, _ -> i != index } })
                }
            }
        },
        confirmButton = { Button(onClick = { if (name.isNotBlank()) onSave(AutomationTask(id = existing?.id ?: java.util.UUID.randomUUID().toString(), name = name.trim(), description = description.trim(), enabled = existing?.enabled ?: true, steps = steps)) }, enabled = name.isNotBlank()) { Text("Save task") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun StepEditorRow(step: AutomationStep, onChange: (AutomationStep) -> Unit, onMove: (Int) -> Unit, onDelete: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    SurfaceCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { expanded = true }) { Text(step.type.name.replace('_', ' ')); Icon(Icons.Default.ArrowDropDown, null) }
            DropdownMenu(expanded, { expanded = false }) {
                ActionType.entries.forEach { type -> DropdownMenuItem(text = { Text(type.name.replace('_', ' ')) }, onClick = { onChange(step.copy(type = type)); expanded = false }) }
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { onMove(-1) }) { Icon(Icons.Default.KeyboardArrowUp, "Move up") }
            IconButton(onClick = { onMove(1) }) { Icon(Icons.Default.KeyboardArrowDown, "Move down") }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Close, "Remove step") }
            Switch(checked = step.enabled, onCheckedChange = { onChange(step.copy(enabled = it)) })
        }
        if (step.type !in setOf(ActionType.INSPECT, ActionType.PAGE_TEXT, ActionType.RELOAD)) {
            OutlinedTextField(step.selector, { onChange(step.copy(selector = it)) }, label = { Text("CSS selector or XPath") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        if (step.type in setOf(ActionType.TYPE, ActionType.SELECT, ActionType.ASSERT_TEXT, ActionType.NAVIGATE)) {
            OutlinedTextField(step.value, { onChange(step.copy(value = it)) }, label = { Text(if (step.type == ActionType.NAVIGATE) "URL" else "Text / value") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        OutlinedTextField(step.conditionText, { onChange(step.copy(conditionText = it.take(120))) }, label = { Text("Optional: run only when page contains text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Retries", style = MaterialTheme.typography.labelMedium)
            Slider(value = step.retries.toFloat(), onValueChange = { onChange(step.copy(retries = it.toInt())) }, valueRange = 0f..3f, steps = 2, modifier = Modifier.weight(1f))
            Text(step.retries.toString())
        }
    }
}
