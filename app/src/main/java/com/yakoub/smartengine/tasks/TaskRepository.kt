package com.yakoub.smartengine.tasks

import android.content.Context
import com.yakoub.smartengine.automation.ActionType
import com.yakoub.smartengine.automation.AutomationStep
import com.yakoub.smartengine.automation.AutomationTask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class TaskRepository(context: Context) {
    private val file = File(context.filesDir, "tasks-v1.json")

    suspend fun all(): List<AutomationTask> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyList()
        runCatching { decode(JSONArray(file.readText())) }.getOrDefault(emptyList())
    }

    suspend fun save(task: AutomationTask) = withContext(Dispatchers.IO) {
        val safeTask = task.copy(
            name = task.name.trim().take(80), description = task.description.take(400),
            steps = task.steps.take(100).map { step -> step.copy(
                selector = step.selector.take(1_000), value = step.value.take(4_000),
                timeoutMs = step.timeoutMs.coerceIn(250, 120_000), retries = step.retries.coerceIn(0, 4),
                conditionText = step.conditionText.take(120)
            ) }, updatedAt = System.currentTimeMillis()
        )
        val updated = (allUnsafe().filterNot { it.id == safeTask.id } + safeTask).takeLast(100)
        file.writeText(encode(updated).toString())
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        file.writeText(encode(allUnsafe().filterNot { it.id == id }).toString())
    }

    suspend fun duplicate(task: AutomationTask): AutomationTask {
        val copy = task.copy(id = java.util.UUID.randomUUID().toString(), name = "${task.name} copy", steps = task.steps.map { it.copy(id = java.util.UUID.randomUUID().toString()) })
        save(copy)
        return copy
    }

    suspend fun setEnabled(task: AutomationTask, enabled: Boolean) = save(task.copy(enabled = enabled))

    suspend fun exportJson(): String = withContext(Dispatchers.IO) { encode(allUnsafe()).toString(2) }

    suspend fun importJson(json: String): Int = withContext(Dispatchers.IO) {
        require(json.length <= 250_000) { "Import file is too large" }
        val imported = decode(JSONArray(json)).take(100)
        val merged = allUnsafe().associateBy { it.id }.toMutableMap()
        imported.forEach { task -> merged[task.id] = task.copy(name = task.name.take(80), description = task.description.take(400)) }
        file.writeText(encode(merged.values.toList().takeLast(100)).toString())
        imported.size
    }

    private fun allUnsafe(): List<AutomationTask> = if (file.exists()) runCatching { decode(JSONArray(file.readText())) }.getOrDefault(emptyList()) else emptyList()

    private fun encode(tasks: List<AutomationTask>) = JSONArray().apply {
        tasks.forEach { task ->
            put(JSONObject().apply {
                put("id", task.id); put("name", task.name); put("description", task.description); put("enabled", task.enabled); put("updatedAt", task.updatedAt)
                put("steps", JSONArray().apply { task.steps.forEach { step -> put(JSONObject().apply {
                    put("id", step.id); put("type", step.type.name); put("selector", step.selector); put("value", step.value)
                    put("timeoutMs", step.timeoutMs); put("retries", step.retries); put("enabled", step.enabled); put("conditionText", step.conditionText)
                }) } })
            })
        }
    }

    private fun decode(array: JSONArray): List<AutomationTask> = (0 until minOf(array.length(), 100)).mapNotNull { index ->
        runCatching {
            val item = array.getJSONObject(index)
            val steps = item.optJSONArray("steps") ?: JSONArray()
            AutomationTask(
                id = item.getString("id"), name = item.optString("name", "Untitled task"),
                description = item.optString("description"), enabled = item.optBoolean("enabled", true),
                updatedAt = item.optLong("updatedAt", System.currentTimeMillis()),
                steps = (0 until minOf(steps.length(), 100)).mapNotNull { stepIndex -> runCatching {
                    steps.getJSONObject(stepIndex).let { step -> AutomationStep(
                        id = step.optString("id"), type = ActionType.valueOf(step.getString("type")),
                        selector = step.optString("selector").take(1_000), value = step.optString("value").take(4_000),
                        timeoutMs = step.optLong("timeoutMs", 10_000).coerceIn(250, 120_000), retries = step.optInt("retries", 1).coerceIn(0, 4),
                        enabled = step.optBoolean("enabled", true), conditionText = step.optString("conditionText").take(120)
                    ) }
                }.getOrNull() }
            )
        }.getOrNull()
    }
}
