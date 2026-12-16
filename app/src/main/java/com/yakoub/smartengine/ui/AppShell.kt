package com.yakoub.smartengine.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import com.yakoub.smartengine.automation.AutomationRunner
import com.yakoub.smartengine.automation.AutomationTask
import com.yakoub.smartengine.browser.BrowserEngine
import com.yakoub.smartengine.tasks.TaskRepository
import com.yakoub.smartengine.ui.theme.Ink

enum class Destination(val title: String, val icon: ImageVector) {
    Home("Home", Icons.Default.Dashboard), Browser("Browser", Icons.Default.Public),
    Automation("Run", Icons.Default.PlayCircle), Tasks("Tasks", Icons.Default.AccountTree),
    Developer("Dev tools", Icons.Default.Terminal)
}

@Composable
fun AppShell(engine: BrowserEngine, repository: TaskRepository) {
    val runner = remember(engine) { AutomationRunner(engine) }
    var selected by remember { mutableStateOf(Destination.Home) }
    var taskToRun by remember { mutableStateOf<AutomationTask?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = Ink,
        topBar = { AppTopBar(onSettings = { showSettings = true }, onHistory = { showHistory = true }) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Destination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = selected == destination,
                        onClick = { selected = destination },
                        icon = { Icon(destination.icon, contentDescription = destination.title) },
                        label = { Text(destination.title) },
                        alwaysShowLabel = false
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                showSettings -> SettingsScreen(engine, onBack = { showSettings = false })
                showHistory -> HistoryScreen(engine = engine, onBack = { showHistory = false }, onOpenBrowser = { selected = Destination.Browser; showHistory = false })
                selected == Destination.Home -> HomeScreen(engine, onOpen = { selected = it }, onSettings = { showSettings = true }, onHistory = { showHistory = true })
                selected == Destination.Browser -> BrowserScreen(engine)
                selected == Destination.Tasks -> TasksScreen(repository, onRun = { task -> taskToRun = task; selected = Destination.Automation })
                selected == Destination.Automation -> AutomationScreen(engine, repository, runner, taskToRun, onTaskSelected = { taskToRun = it })
                selected == Destination.Developer -> DeveloperScreen(engine, runner)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppTopBar(onSettings: () -> Unit, onHistory: () -> Unit) {
    CenterAlignedTopAppBar(
        title = {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Y", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Black)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("YAKOOB", style = MaterialTheme.typography.titleSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Black, letterSpacing = 1.3.sp)
                    Text("SMART ENGINE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.8.sp)
                }
            }
        },
        navigationIcon = { IconButton(onClick = onHistory) { Icon(Icons.Default.History, "History") } },
        actions = { IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Settings") } },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Ink)
    )
}
