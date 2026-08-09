package com.nova.core.ai

import com.nova.core.model.AiAvailability
import com.nova.core.model.AiProviderId
import kotlinx.coroutines.flow.Flow

data class ActiveAiProvider(
    /** The provider actually doing the work right now, or null when nothing can run. */
    val providerId: AiProviderId?,
    val availability: AiAvailability,
    val statusMessage: String,
    /** Drives the enabled/disabled state of the "On this device" option in Settings (§8.1). */
    val onDeviceAvailability: AiAvailability = AiAvailability.UNAVAILABLE,
    val onDeviceDownloadProgress: Float? = null,
) {
    val isOnDeviceSelectable: Boolean get() = onDeviceAvailability != AiAvailability.UNAVAILABLE
}

/** Picks the active enricher from user preference + live availability (§6.2 selection rules). */
interface AiProviderResolver {
    val activeProvider: Flow<ActiveAiProvider>

    /** Returns null when the master toggle is off or no provider can be resolved. */
    suspend fun resolveEnricher(): TaskEnricher?

    /** Triggers the on-device model download if [AiAvailability.DOWNLOADABLE]; no-op otherwise. */
    suspend fun requestOnDeviceDownload()
}
