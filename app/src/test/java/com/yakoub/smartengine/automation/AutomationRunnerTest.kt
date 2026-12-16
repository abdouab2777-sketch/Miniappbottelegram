package com.yakoub.smartengine.automation

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationRunnerTest {
    private class FakeDriver : AutomationDriver {
        var calls = 0
        var failuresRemaining = 0
        var slowCalls = 0
        var slowFirstCall = false
        var page = "ready"
        override suspend fun perform(step: AutomationStep): StepResult {
            calls++
            if (slowFirstCall && slowCalls++ == 0) delay(600)
            if (failuresRemaining-- > 0) throw AutomationException("temporary")
            return StepResult(true, "${step.type} ok")
        }
        override suspend fun pageText() = page
    }

    @Test fun executesStepsSequentiallyAndRecordsSuccess() = runTest {
        val driver = FakeDriver()
        val runner = AutomationRunner(driver)
        runner.run(AutomationTask(name = "sequence", steps = listOf(AutomationStep(type = ActionType.INSPECT), AutomationStep(type = ActionType.CLICK, selector = "#go"))))
        assertEquals(2, driver.calls)
        assertEquals(RunStatus.SUCCEEDED, runner.state.value.status)
        assertEquals(2, runner.state.value.logs.count { it.kind == LogKind.STEP })
    }

    @Test fun retriesTransientFailureWithinConfiguredBudget() = runTest {
        val driver = FakeDriver().apply { failuresRemaining = 2 }
        val runner = AutomationRunner(driver)
        runner.run(AutomationTask(name = "retry", steps = listOf(AutomationStep(type = ActionType.CLICK, retries = 2))))
        assertEquals(3, driver.calls)
        assertEquals(RunStatus.SUCCEEDED, runner.state.value.status)
    }

    @Test fun conditionSkipsStepWhenTextIsAbsent() = runTest {
        val driver = FakeDriver()
        driver.page = "page ready"
        val runner = AutomationRunner(driver)
        runner.run(AutomationTask(name = "conditional", steps = listOf(AutomationStep(type = ActionType.CLICK, conditionText = "checkout"))))
        assertEquals(0, driver.calls)
        assertEquals(RunStatus.SUCCEEDED, runner.state.value.status)
        assertTrue(runner.state.value.logs.first().message.contains("Skipped"))
    }

    @Test fun exhaustingRetriesSetsFailedState() = runTest {
        val driver = FakeDriver().apply { failuresRemaining = 10 }
        val runner = AutomationRunner(driver)
        runner.run(AutomationTask(name = "fail", steps = listOf(AutomationStep(type = ActionType.CLICK, retries = 1))))
        assertEquals(2, driver.calls)
        assertEquals(RunStatus.FAILED, runner.state.value.status)
    }

    @Test fun stepTimeoutIsRetriedInsteadOfStoppingTheWholeWorkflow() = runTest {
        val driver = FakeDriver().apply { slowFirstCall = true }
        val runner = AutomationRunner(driver)
        runner.run(AutomationTask(name = "timeout retry", steps = listOf(AutomationStep(type = ActionType.CLICK, timeoutMs = 250, retries = 1))))
        assertEquals(2, driver.calls)
        assertEquals(RunStatus.SUCCEEDED, runner.state.value.status)
    }
}
