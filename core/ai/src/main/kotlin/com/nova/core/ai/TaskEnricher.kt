package com.nova.core.ai

import com.nova.core.model.AiAvailability
import com.nova.core.model.AiProviderId
import com.nova.core.model.EnrichRequest
import com.nova.core.model.TaskSuggestion

/** §6.2 — one implementation per [AiProviderId]. */
interface TaskEnricher {
    val id: AiProviderId
    suspend fun availability(): AiAvailability
    suspend fun enrich(request: EnrichRequest): Result<TaskSuggestion>
}
