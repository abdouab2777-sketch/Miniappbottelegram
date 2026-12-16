package com.yakoub.smartengine.browser

import android.content.Context
import android.net.Uri
import android.util.Log
import android.view.ViewGroup
import com.yakoub.smartengine.automation.AutomationDriver
import com.yakoub.smartengine.automation.AutomationException
import com.yakoub.smartengine.automation.AutomationStep
import com.yakoub.smartengine.automation.ActionType
import com.yakoub.smartengine.automation.StepResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebExtension
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue

private const val TAG = "YakoubBrowser"
private const val EXTENSION_ID = "automation@yakoob.smartengine"

/** Small boundary around GeckoView: UI and task code never touch Gecko internals. */
data class BrowserState(
    val url: String = "",
    val title: String = "YAKOUB SMART ENGINE",
    val progress: Int = 0,
    val loading: Boolean = false,
    val error: String? = null,
    val extensionReady: Boolean = false
)

data class NetworkEvent(val host: String, val method: String, val resourceType: String, val timestamp: Long)
data class PageErrorEvent(val message: String, val timestamp: Long = System.currentTimeMillis())
data class HistoryEntry(val title: String, val url: String, val visitedAt: Long)

class BrowserEngine(context: Context) : AutomationDriver {
    private val appContext = context.applicationContext
    private val runtime: GeckoRuntime = GeckoRuntime.create(appContext)
    private val mutableState = MutableStateFlow(BrowserState())
    val state: StateFlow<BrowserState> = mutableState.asStateFlow()
    private val mutableNetwork = MutableSharedFlow<NetworkEvent>(extraBufferCapacity = 80)
    val networkEvents = mutableNetwork.asSharedFlow()
    private val mutablePageErrors = MutableSharedFlow<PageErrorEvent>(extraBufferCapacity = 30)
    val pageErrors = mutablePageErrors.asSharedFlow()
    private val mutableHistory = MutableStateFlow<List<HistoryEntry>>(emptyList())
    val history: StateFlow<List<HistoryEntry>> = mutableHistory.asStateFlow()
    private val pendingCommands = ConcurrentLinkedQueue<JSONObject>()
    private val pendingResults = ConcurrentHashMap<String, CompletableDeferred<JSONObject>>()
    @Volatile private var extension: WebExtension? = null
    @Volatile private var activeSession: GeckoSession? = null

    init {
        runtime.webExtensionController.ensureBuiltIn(
            "resource://android/assets/automation/", EXTENSION_ID
        ).accept({ installed ->
            extension = installed
            mutableState.value = mutableState.value.copy(extensionReady = true)
            Log.i(TAG, "Built-in automation bridge installed")
        }, { error ->
            Log.e(TAG, "Unable to install the built-in automation bridge", error)
            mutableState.value = mutableState.value.copy(error = "Automation extension failed to install")
        })
    }

    suspend fun createView(context: Context): GeckoView {
        state.first { it.extensionReady || it.error != null }
        check(mutableState.value.extensionReady) { "Automation extension unavailable" }
        val restoreUrl = mutableState.value.url
        val privateMode = appContext.getSharedPreferences("browser-settings", Context.MODE_PRIVATE).getBoolean("private_mode", false)
        val session = GeckoSession(GeckoSessionSettings.Builder().usePrivateMode(privateMode).build())
        activeSession?.close()
        activeSession = session
        session.open(runtime)
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                val cleanUrl = safeDisplayUrl(url)
                mutableState.value = mutableState.value.copy(url = cleanUrl, progress = 4, loading = true, error = null)
                recordHistory(cleanUrl, mutableState.value.title)
            }
            override fun onProgressChange(session: GeckoSession, progress: Int) {
                mutableState.value = mutableState.value.copy(progress = progress.coerceIn(0, 100))
            }
            override fun onPageStop(session: GeckoSession, success: Boolean) {
                mutableState.value = mutableState.value.copy(loading = false, progress = 100, error = if (success) null else "Page load failed")
            }
            override fun onSessionStateChange(session: GeckoSession, sessionState: GeckoSession.SessionState) = Unit
        }
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String) {
                val safeTitle = title.take(120)
                mutableState.value = mutableState.value.copy(title = safeTitle)
                mutableHistory.value = mutableHistory.value.toMutableList().also { items -> if (items.isNotEmpty()) items[0] = items[0].copy(title = safeTitle) }
            }
        }
        val delegate = object : WebExtension.MessageDelegate {
            override fun onMessage(nativeApp: String, message: Any, sender: WebExtension.MessageSender): GeckoResult<Any>? {
                val json = message as? JSONObject ?: return GeckoResult.fromValue(JSONObject().put("ok", false))
                return when (json.optString("type")) {
                    "poll" -> {
                        if (sender.session !== session) return GeckoResult.fromValue(JSONObject().put("type", "idle"))
                        val command = pendingCommands.poll()
                        GeckoResult.fromValue(if (command == null) JSONObject().put("type", "idle") else JSONObject().put("type", "execute").put("command", command))
                    }
                    "result" -> {
                        if (sender.session === session) {
                            val id = json.optString("requestId")
                            pendingResults.remove(id)?.complete(json)
                        }
                        GeckoResult.fromValue(JSONObject().put("ok", true))
                    }
                    "network" -> {
                        if (sender.session != null) return GeckoResult.fromValue(JSONObject().put("ok", false))
                        // The extension sends the origin only. No headers, bodies, paths or query strings are retained.
                        val uri = runCatching { Uri.parse(json.optString("url").take(512)) }.getOrNull()
                        val host = uri?.host?.take(120) ?: "unknown"
                        mutableNetwork.tryEmit(NetworkEvent(host, json.optString("method").take(12), json.optString("resourceType").take(24), json.optLong("timestamp", System.currentTimeMillis())))
                        GeckoResult.fromValue(JSONObject().put("ok", true))
                    }
                    "jsError" -> {
                        if (sender.session === session) mutablePageErrors.tryEmit(PageErrorEvent("Page JavaScript error"))
                        GeckoResult.fromValue(JSONObject().put("ok", true))
                    }
                    else -> GeckoResult.fromValue(JSONObject().put("ok", false))
                }
            }
        }
        extension!!.setMessageDelegate(delegate, "browser")
        session.webExtensionController.setMessageDelegate(extension!!, delegate, "browser")
        val view = GeckoView(context).apply { layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT); setSession(session) }
        if (restoreUrl.isNotBlank()) session.loadUri(restoreUrl)
        return view
    }

    fun navigate(input: String) {
        val cleaned = input.trim().take(2_000)
        if (cleaned.isEmpty()) return
        val target = when {
            cleaned.startsWith("https://", true) || cleaned.startsWith("http://", true) -> cleaned
            cleaned.equals("about:blank", ignoreCase = true) -> "about:blank"
            cleaned.contains(' ') || !cleaned.contains('.') -> "https://html.duckduckgo.com/html/?q=${Uri.encode(cleaned)}"
            else -> "https://$cleaned"
        }
        val scheme = Uri.parse(target).scheme?.lowercase()
        if (scheme !in setOf("http", "https", "about")) {
            mutableState.value = mutableState.value.copy(error = "Only web pages and about: URLs are allowed")
            return
        }
        activeSession?.loadUri(target)
    }

    private fun recordHistory(url: String, title: String) {
        if (appContext.getSharedPreferences("browser-settings", Context.MODE_PRIVATE).getBoolean("private_mode", false)) return
        val originOnly = runCatching { Uri.parse(url).let { "${it.scheme}://${it.host}" } }.getOrDefault(url).take(180)
        if (!originOnly.startsWith("http")) return
        mutableHistory.value = (listOf(HistoryEntry(title.ifBlank { originOnly }, originOnly, System.currentTimeMillis())) + mutableHistory.value.filterNot { it.url == originOnly }).take(100)
    }

    fun clearHistory() { mutableHistory.value = emptyList() }

    fun goBack() { activeSession?.goBack() }
    fun goForward() { activeSession?.goForward() }
    fun reload() { activeSession?.reload() }

    override suspend fun perform(step: AutomationStep): StepResult {
        val command = JSONObject().apply {
            put("requestId", UUID.randomUUID().toString())
            put("action", step.type.name.lowercase())
            put("selector", step.selector.take(1_000))
            put("value", step.value.take(4_000))
            put("timeoutMs", step.timeoutMs.coerceIn(250, 120_000))
        }
        if (step.type == ActionType.NAVIGATE) {
            navigate(step.value)
            return StepResult(true, "Navigation requested")
        }
        if (step.type == ActionType.RELOAD) {
            reload()
            return StepResult(true, "Reload requested")
        }
        val result = try {
            command.put("requestId", UUID.randomUUID().toString())
            request(command, step.timeoutMs.coerceIn(250, 120_000))
        } catch (_: TimeoutCancellationException) {
            throw AutomationException("Timed out waiting for the page to answer")
        }
        val ok = result.optBoolean("ok", false)
        val summary = result.optString("message", if (ok) "${step.type} completed" else "${step.type} failed")
        if (!ok) throw AutomationException(summary)
        val data = result.opt("data")?.let { value -> when (value) { JSONObject.NULL -> null; is JSONObject, is org.json.JSONArray -> value.toString(); else -> value.toString() } }
        return StepResult(true, summary, data)
    }

    override suspend fun pageText(): String = perform(
        AutomationStep(type = ActionType.PAGE_TEXT, selector = "", timeoutMs = 5_000)
    ).data.orEmpty()

    suspend fun inspectPage(): String = perform(AutomationStep(type = ActionType.INSPECT, timeoutMs = 8_000)).data.orEmpty()

    private suspend fun request(command: JSONObject, timeoutMs: Long): JSONObject {
        check(activeSession != null) { "Open a browser tab first" }
        val id = command.getString("requestId")
        val result = CompletableDeferred<JSONObject>()
        pendingResults[id] = result
        pendingCommands.offer(command)
        try {
            return withTimeout(timeoutMs + 1_000) { result.await() }
        } finally {
            pendingResults.remove(id)
        }
    }

    fun dispose() {
        activeSession?.close()
        activeSession = null
        pendingCommands.clear()
        pendingResults.values.forEach { it.cancel() }
        pendingResults.clear()
        runtime.shutdown()
    }

    private fun safeDisplayUrl(raw: String): String = runCatching {
        val parsed = java.net.URI(raw)
        java.net.URI(parsed.scheme, parsed.host, parsed.path, null, null).toASCIIString().take(2_000)
    }.getOrDefault("")
}
