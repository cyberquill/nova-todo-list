package com.nova.core.ai

import com.nova.core.datastore.UserPreferencesRepository
import com.nova.core.model.AiAvailability
import com.nova.core.model.AiProviderId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

/** §6.2 — selection rules 1-5. */
@Singleton
class AiProviderResolverImpl @Inject constructor(
    private val preferences: UserPreferencesRepository,
    private val onDeviceEnricher: OnDeviceTaskEnricher,
    private val cloudEnricher: CloudTaskEnricher,
) : AiProviderResolver {

    override val activeProvider: Flow<ActiveAiProvider> = preferences.preferences
        .combine(availabilityFlow()) { prefs, availabilities ->
            resolve(prefs.aiMasterEnabled, prefs.aiPreferredProvider, availabilities)
        }
        .distinctUntilChanged()

    private fun availabilityFlow(): Flow<Pair<AiAvailability, AiAvailability>> = flow {
        emit(onDeviceEnricher.availability() to cloudEnricher.availability())
    }

    private fun resolve(
        masterEnabled: Boolean,
        preferred: AiProviderId,
        availabilities: Pair<AiAvailability, AiAvailability>,
    ): ActiveAiProvider {
        val (onDeviceAvailability, cloudAvailability) = availabilities

        if (!masterEnabled) {
            return ActiveAiProvider(
                providerId = null,
                availability = AiAvailability.UNAVAILABLE,
                statusMessage = "Smart details is turned off.",
                onDeviceAvailability = onDeviceAvailability,
            )
        }

        return when {
            preferred == AiProviderId.ON_DEVICE && onDeviceAvailability == AiAvailability.AVAILABLE ->
                ActiveAiProvider(
                    AiProviderId.ON_DEVICE,
                    onDeviceAvailability,
                    "Runs offline. Nothing leaves your phone.",
                    onDeviceAvailability,
                )

            preferred == AiProviderId.ON_DEVICE && onDeviceAvailability == AiAvailability.DOWNLOADABLE ->
                ActiveAiProvider(
                    AiProviderId.CLOUD,
                    cloudAvailability,
                    "Downloading on-device model… using Cloud meanwhile.",
                    onDeviceAvailability,
                )

            preferred == AiProviderId.ON_DEVICE && onDeviceAvailability == AiAvailability.DOWNLOADING ->
                ActiveAiProvider(
                    AiProviderId.CLOUD,
                    cloudAvailability,
                    "Preparing on-device model.",
                    onDeviceAvailability,
                )

            preferred == AiProviderId.ON_DEVICE && onDeviceAvailability == AiAvailability.UNAVAILABLE ->
                ActiveAiProvider(
                    AiProviderId.CLOUD,
                    cloudAvailability,
                    "On-device AI isn't supported on this device. Cloud is being used instead.",
                    onDeviceAvailability,
                )

            preferred == AiProviderId.CLOUD && cloudAvailability == AiAvailability.AVAILABLE ->
                ActiveAiProvider(
                    AiProviderId.CLOUD,
                    cloudAvailability,
                    "Uses Google's free Gemini tier. Task titles are sent to Google and may be used to improve their products.",
                    onDeviceAvailability,
                )

            else -> ActiveAiProvider(
                null,
                AiAvailability.UNAVAILABLE,
                "AI suggestions are unavailable right now.",
                onDeviceAvailability,
            )
        }
    }

    override suspend fun resolveEnricher(): TaskEnricher? {
        val prefs = preferences.preferences.first()
        if (!prefs.aiMasterEnabled) {
            AiLog.d { "resolve: master toggle is OFF -> no enricher" }
            return null
        }
        val resolved = when (prefs.aiPreferredProvider) {
            AiProviderId.ON_DEVICE -> if (onDeviceEnricher.availability() == AiAvailability.AVAILABLE) {
                onDeviceEnricher
            } else {
                cloudEnricher.takeIf { cloudEnricher.availability() == AiAvailability.AVAILABLE }
            }
            AiProviderId.CLOUD -> cloudEnricher.takeIf { cloudEnricher.availability() == AiAvailability.AVAILABLE }
        }
        AiLog.d {
            "resolve: preferred=${prefs.aiPreferredProvider}, " +
                "onDevice=${onDeviceEnricher.availability()} -> active=${resolved?.id ?: "NONE"}"
        }
        return resolved
    }

    override suspend fun requestOnDeviceDownload() {
        // No-op until a concrete on-device SDK is wired into OnDeviceTaskEnricher (see its kdoc).
    }
}
