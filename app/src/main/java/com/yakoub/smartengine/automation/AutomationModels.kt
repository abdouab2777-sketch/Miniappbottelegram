package com.yakoub.smartengine.automation

import java.util.UUID

enum class ActionType {
    INSPECT, CLICK, DOUBLE_CLICK, TYPE, SELECT, SCROLL, HOVER, FOCUS,
    WAIT_FOR, WAIT_FOR_HIDDEN, ASSERT_TEXT, PAGE_TEXT, RELOAD, NAVIGATE
}

data class AutomationStep(
    val id: String = UUID.randomUUID().toString(),
    val type: ActionType,
    val selector: String = "",
    val value: String = "",
    val timeoutMs: Long = 10_000,
    val retries: Int = 1,
    val enabled: Boolean = true,
    val conditionText: String = ""
)

data class AutomationTask(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val enabled: Boolean = true,
    val steps: List<AutomationStep> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class RunStatus { IDLE, RUNNING, PAUSED, SUCCEEDED, FAILED, STOPPED }
enum class LogKind { STEP, PAGE, NETWORK, JAVASCRIPT, AUTOMATION, ERROR }

data class ExecutionLog(
    val id: String = UUID.randomUUID().toString(),
    val taskId: String,
    val stepId: String? = null,
    val kind: LogKind,
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val success: Boolean? = null
)

data class StepResult(val ok: Boolean, val summary: String, val data: String? = null)

class AutomationException(message: String, cause: Throwable? = null) : Exception(message, cause)
