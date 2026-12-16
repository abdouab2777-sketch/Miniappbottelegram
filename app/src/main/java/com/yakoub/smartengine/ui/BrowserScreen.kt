package com.yakoub.smartengine.ui

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.yakoub.smartengine.browser.BrowserEngine
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoView

@Composable
fun BrowserScreen(engine: BrowserEngine) {
    val context = LocalContext.current
    val state by engine.state.collectAsState()
    var address by remember { mutableStateOf("") }
    var geckoView by remember { mutableStateOf<GeckoView?>(null) }
    var startupError by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(engine) {
        runCatching { engine.createView(context) }
            .onSuccess { view -> geckoView = view; if (engine.state.value.url.isBlank()) engine.navigate("https://example.com") }
            .onFailure { startupError = it.message ?: "Unable to start browser" }
    }
    LaunchedEffect(state.url) { if (state.url.isNotBlank()) address = state.url }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = engine::goBack) { Icon(Icons.Default.ArrowBack, "Back") }
            IconButton(onClick = engine::goForward) { Icon(Icons.Default.ArrowForward, "Forward") }
            OutlinedTextField(
                value = address, onValueChange = { address = it }, singleLine = true,
                placeholder = { Text("Search or enter address") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = { if (state.loading) IconButton(onClick = engine::reload) { Icon(Icons.Default.Close, "Stop loading") } else IconButton(onClick = { engine.navigate(address) }) { Icon(Icons.Default.ArrowCircleRight, "Go") } },
                shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f).focusRequester(focus),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { engine.navigate(address); focus.freeFocus() })
            )
            IconButton(onClick = engine::reload) { Icon(Icons.Default.Refresh, "Reload") }
        }
        if (state.progress in 1..99 && state.loading) LinearProgressIndicator(progress = { state.progress / 100f }, modifier = Modifier.fillMaxWidth())
        startupError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall) }
        if (geckoView == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("Preparing GeckoView browser…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            AndroidView(
                factory = { FrameLayout(it) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                update = { container ->
                    val view = geckoView
                    if (view != null && view.parent !== container) {
                        (view.parent as? ViewGroup)?.removeView(view)
                        container.removeAllViews()
                        container.addView(view, FrameLayout.LayoutParams(-1, -1))
                    }
                }
            )
        }
    }
}
