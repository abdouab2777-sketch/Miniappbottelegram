package com.yakoub.smartengine.ai

import com.yakoub.smartengine.automation.AutomationStep

/** Optional planning adapter. Core browser operation is deterministic and works without an AI key. */
interface AiProvider {
    val displayName: String
    suspend fun proposeWorkflow(goal: String, sanitizedPageSnapshot: String): List<AutomationStep>
}

class AiNotConfiguredException : IllegalStateException("No AI provider is configured. Deterministic browser and task tools remain available.")
