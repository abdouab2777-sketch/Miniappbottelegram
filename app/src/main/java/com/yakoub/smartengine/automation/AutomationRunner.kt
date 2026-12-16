package com.yakoub.smartengine.automation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

interface AutomationDriver {
    suspend fun perform(step: AutomationStep): StepResult
    suspend fun pageText(): String
}

data class RunnerState(
    val status: RunStatus = RunStatus.IDLE,
    val taskId: String? = null,
    val currentStep: Int = 0,
    val totalSteps: Int = 0,
    val logs: List<ExecutionLog> = emptyList()
)

class AutomationRunner(private val driver: AutomationDriver) {
    private val mutableState = MutableStateFlow(RunnerState())
    val state: StateFlow<RunnerState> = mutableState.asStateFlow()
    @Volatile private var activeJob: Job? = null

    fun pause() { if (mutableState.value.status == RunStatus.RUNNING) mutableState.value = mutableState.value.copy(status = RunStatus.PAUSED) }
    fun resume() { if (mutableState.value.status == RunStatus.PAUSED) mutableState.value = mutableState.value.copy(status = RunStatus.RUNNING) }

    suspend fun run(task: AutomationTask) {
        check(mutableState.value.status !in setOf(RunStatus.RUNNING, RunStatus.PAUSED)) { "An automation task is already active." }
        activeJob = currentCoroutineContext()[Job]
        mutableState.value = RunnerState(RunStatus.RUNNING, task.id, 0, task.steps.count { it.enabled })
        val steps = task.steps.filter { it.enabled }
        try {
            steps.forEachIndexed { index, step ->
                waitUntilResumed()
                mutableState.value = mutableState.value.copy(currentStep = index + 1)
                if (step.conditionText.isNotBlank()) {
                    val page = driver.pageText()
                    if (!page.contains(step.conditionText, ignoreCase = true)) {
                        log(task, step, "Skipped: condition not met", true)
                        return@forEachIndexed
                    }
                }
                var lastError: Throwable? = null
                for (attempt in 0..step.retries.coerceIn(0, 4)) {
                    if (attempt > 0) delay(250L * attempt)
                    try {
                        val stepTimeout = step.timeoutMs.coerceIn(250, 120_000)
                        val result = withTimeout(stepTimeout + 250) { driver.perform(step) }
                        if (!result.ok) throw AutomationException(result.summary)
                        log(task, step, result.summary, true)
                        lastError = null
                        break
                    } catch (timeout: TimeoutCancellationException) {
                        lastError = timeout
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (error: Throwable) {
                        lastError = error
                    }
                }
                if (lastError != null) throw AutomationException("${step.type} failed: ${lastError.message}", lastError)
            }
            mutableState.value = mutableState.value.copy(status = RunStatus.SUCCEEDED)
        } catch (cancel: CancellationException) {
            mutableState.value = mutableState.value.copy(status = RunStatus.STOPPED)
            log(task, null, "Execution stopped", false)
            throw cancel
        } catch (error: Throwable) {
            mutableState.value = mutableState.value.copy(status = RunStatus.FAILED)
            log(task, null, error.message ?: "Automation failed", false, LogKind.ERROR)
        } finally {
            activeJob = null
        }
    }

    fun stop() {
        if (mutableState.value.status in setOf(RunStatus.RUNNING, RunStatus.PAUSED)) {
            mutableState.value = mutableState.value.copy(status = RunStatus.STOPPED)
            activeJob?.cancel(CancellationException("Stopped by user"))
        }
    }

    private suspend fun waitUntilResumed() {
        mutableState.first { it.status != RunStatus.PAUSED }
        if (mutableState.value.status == RunStatus.STOPPED) throw CancellationException("Stopped by user")
    }

    private fun log(task: AutomationTask, step: AutomationStep?, message: String, ok: Boolean, kind: LogKind = LogKind.STEP) {
        val entry = ExecutionLog(taskId = task.id, stepId = step?.id, kind = kind, message = message.take(240), success = ok)
        mutableState.value = mutableState.value.copy(logs = (mutableState.value.logs + entry).takeLast(300))
    }
}
