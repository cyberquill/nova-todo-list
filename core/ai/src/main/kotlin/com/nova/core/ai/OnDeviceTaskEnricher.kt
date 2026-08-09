package com.nova.core.ai

import com.nova.core.model.AiAvailability
import com.nova.core.model.AiProviderId
import com.nova.core.model.EnrichRequest
import com.nova.core.model.TaskSuggestion
import javax.inject.Inject
import javax.inject.Singleton

/**
 * §6.4 — On-device (Gemini Nano via AICore / ML Kit GenAI).
 *
 * The spec flags this integration point as unverified: "the on-device generative API
 * surface (package name, availability/feature-download API, and whether it accepts a
 * JSON response schema) has been moving." Rather than guess at an API that may not match
 * the artifact actually available at build time, this implementation conservatively
 * reports [AiAvailability.UNAVAILABLE] so [AiProviderResolver] always has a safe cloud
 * fallback (§6.2 rule 4). Wire in `com.google.ai.edge.aicore` (or ML Kit GenAI) here once
 * the current SDK surface has been confirmed against up-to-date docs; the four-state
 * [AiAvailability] model and the tolerant-parsing contract ([parseTaskSuggestionJson])
 * are already in place to support it.
 */
@Singleton
class OnDeviceTaskEnricher @Inject constructor() : TaskEnricher {

    override val id: AiProviderId = AiProviderId.ON_DEVICE

    override suspend fun availability(): AiAvailability = AiAvailability.UNAVAILABLE

    override suspend fun enrich(request: EnrichRequest): Result<TaskSuggestion> =
        Result.failure(UnsupportedOperationException("On-device provider is unavailable on this build"))
}
