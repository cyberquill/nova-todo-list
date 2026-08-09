package com.nova.core.ai

import com.nova.core.model.AiAvailability
import com.nova.core.model.AiProviderId
import com.nova.core.model.EnrichRequest
import com.nova.core.model.Priority
import com.nova.core.model.RecurrenceSuggestion
import com.nova.core.model.ReminderStyle
import com.nova.core.model.ReminderSuggestion
import com.nova.core.model.RecurrenceFrequency
import com.nova.core.model.Effort
import com.nova.core.model.TaskSuggestion
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

/**
 * §6.4 — Cloud (Firebase AI Logic). Backend: Gemini Developer API (free tier), Flash-Lite
 * class model. `responseMimeType = "application/json"` + [Schema] guarantee the shape;
 * `enrich()` still runs it through [parseTaskSuggestionJson] defensively.
 *
 * Requires Firebase App Check (Play Integrity) to be initialised at app startup — see
 * `:app`'s `NovaApplication`. Do not ship without it (spec §6.4).
 */
@Singleton
class CloudTaskEnricher @Inject constructor() : TaskEnricher {

    override val id: AiProviderId = AiProviderId.CLOUD

    private val model by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = taskSuggestionSchema
            },
        )
    }

    override suspend fun availability(): AiAvailability = AiAvailability.AVAILABLE

    override suspend fun enrich(request: EnrichRequest): Result<TaskSuggestion> {
        val startedAt = System.currentTimeMillis()
        AiLog.d { "cloud: calling $MODEL_NAME for \"${request.title}\"" }

        return runCatching {
            val response = model.generateContent(buildPrompt(request))
            val text = response.text ?: error("Empty response")
            AiLog.d { "cloud: raw response in ${System.currentTimeMillis() - startedAt}ms -> $text" }
            parseTaskSuggestionJson(text) ?: error("Unparseable response: $text")
        }.onFailure { throwable ->
            // The user never sees this (§7.2), so logging it is the only way to tell a genuine
            // "no suggestion" apart from an auth failure, a quota block or no network at all.
            AiLog.w(throwable) {
                "cloud: enrich failed after ${System.currentTimeMillis() - startedAt}ms " +
                    "(${throwable::class.simpleName}: ${throwable.message})"
            }
        }
    }

    companion object {
        const val MODEL_NAME = "gemini-flash-lite-latest"

        val taskSuggestionSchema: Schema = Schema.obj(
            mapOf(
                "listName" to Schema.string(nullable = true),
                "priority" to Schema.enumeration(listOf("LOW", "MEDIUM", "HIGH"), nullable = true),
                "effort" to Schema.enumeration(listOf("XS", "S", "M", "L", "XL"), nullable = true),
                "estimatedDurationMinutes" to Schema.integer(nullable = true),
                "dueAtLocal" to Schema.string(nullable = true),
                "dueHasTime" to Schema.boolean(),
                "reminder" to Schema.obj(
                    mapOf(
                        "triggerAtLocal" to Schema.string(),
                        "style" to Schema.enumeration(listOf("NOTIFICATION", "ALARM")),
                        "recurrence" to Schema.obj(
                            mapOf(
                                "frequency" to Schema.enumeration(listOf("DAILY", "WEEKLY", "MONTHLY")),
                                "interval" to Schema.integer(),
                                "daysOfWeek" to Schema.array(Schema.string()),
                            ),
                            nullable = true,
                        ),
                    ),
                    nullable = true,
                ),
                "tags" to Schema.array(Schema.string()),
                "confidence" to Schema.double(),
            ),
        )
    }
}

/**
 * The model defaults to `null` for anything it isn't explicitly asked to reason about, which
 * produced suggestions carrying only a due date. The prompt therefore has to (a) define what
 * each field *means* in Nova's vocabulary — effort is complexity, duration is wall-clock, and
 * they are independent (§4.1) — and (b) say plainly that a considered estimate beats a null.
 *
 * Everything here is still subject to client-side post-validation (§6.3); the prompt is a
 * quality lever, never a trust boundary.
 */
private fun buildPrompt(request: EnrichRequest): String = buildString {
    appendLine("You extract structured task properties from a short task title in a to-do app.")
    appendLine()
    appendLine("Context:")
    appendLine("- Current local date and time: ${request.nowIso}")
    appendLine("- Time zone: ${request.timeZoneId}")
    appendLine("- The user's lists: ${request.availableLists.joinToString(", ").ifBlank { "(none)" }}")
    appendLine("- Existing tags: ${request.availableTags.joinToString(", ").ifBlank { "(none)" }}")
    appendLine()
    appendLine("Field meanings:")
    appendLine("- priority: LOW, MEDIUM or HIGH. Judge urgency and consequence of not doing it.")
    appendLine("- effort: XS, S, M, L, XL. Complexity and mental load, NOT how long it takes.")
    appendLine("  XS is trivial and mechanical, M needs real focus, XL is a large involved piece of work.")
    appendLine("- estimatedDurationMinutes: realistic wall-clock minutes, 1-2880. Independent of effort.")
    appendLine("  A long boring wait is low effort but high duration; a hard decision is the opposite.")
    appendLine("- dueAtLocal: ISO-8601 local datetime. Resolve relative dates like \"tomorrow\" or")
    appendLine("  \"before Friday\" against the current local date above.")
    appendLine("- dueHasTime: true only when a specific time of day is stated or clearly implied.")
    appendLine("  Use false for a whole-day deadline so the app does not invent a time.")
    appendLine("- reminder: only when the user actually asks to be reminded, woken or alerted.")
    appendLine("  Use ALARM only for wake-up or genuinely unmissable events; otherwise NOTIFICATION.")
    appendLine("- listName: must match one of the user's lists EXACTLY, or be null. Never invent a list.")
    appendLine("- tags: up to 4 short lowercase topic tags. Prefer reusing an existing tag above.")
    appendLine("- confidence: 0-1, your confidence in this extraction as a whole.")
    appendLine()
    appendLine("Rules:")
    appendLine("- Estimate priority, effort and estimatedDurationMinutes for every task. A sensible")
    appendLine("  estimate is far more useful than null; only use null when the title is too vague")
    appendLine("  to guess at all.")
    appendLine("- Use null for dueAtLocal and reminder when the title implies no deadline. Do not")
    appendLine("  invent deadlines that the user did not ask for.")
    if (request.lockedFields.isNotEmpty()) {
        appendLine("- The user already set these fields themselves; return null for them and do not")
        appendLine("  waste effort on them: ${request.lockedFields.joinToString(", ")}")
    }
    appendLine("- Never rewrite or return the title or notes. They belong to the user.")
    appendLine()
    appendLine("Task title: \"${request.title}\"")
    appendLine("Respond with a single JSON object matching the provided schema. No prose.")
}

/** Tolerant parser — strips code fences / leading prose, matching the on-device contract too. */
fun parseTaskSuggestionJson(rawText: String): TaskSuggestion? {
    // Slice from the first '{' to the last '}' *inclusive*, which strips code fences and any
    // leading/trailing prose without needing to understand either.
    val start = rawText.indexOf('{')
    val end = rawText.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    val jsonText = rawText.substring(start, end + 1)

    return runCatching {
        val obj = Json.parseToJsonElement(jsonText).jsonObject
        TaskSuggestion(
            listName = obj["listName"]?.jsonPrimitive?.contentOrNull,
            priority = obj["priority"]?.jsonPrimitive?.contentOrNull?.let { runCatching { Priority.valueOf(it) }.getOrNull() },
            effort = obj["effort"]?.jsonPrimitive?.contentOrNull?.let { runCatching { Effort.valueOf(it) }.getOrNull() },
            estimatedDurationMinutes = obj["estimatedDurationMinutes"]?.jsonPrimitive?.intOrNull,
            dueAtLocalIso = obj["dueAtLocal"]?.jsonPrimitive?.contentOrNull,
            dueHasTime = obj["dueHasTime"]?.jsonPrimitive?.booleanOrNull ?: false,
            reminder = obj["reminder"]?.takeIf { it != JsonPrimitive("null") }?.let { it as? JsonObject }?.let(::parseReminder),
            tags = obj["tags"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty().take(4),
            confidence = (obj["confidence"]?.jsonPrimitive?.floatOrNull ?: obj["confidence"]?.jsonPrimitive?.doubleOrNull?.toFloat()) ?: 0f,
        )
    }.getOrNull()
}

private fun parseReminder(obj: JsonObject): ReminderSuggestion? {
    val triggerAt = obj["triggerAtLocal"]?.jsonPrimitive?.contentOrNull ?: return null
    val style = obj["style"]?.jsonPrimitive?.contentOrNull?.let { runCatching { ReminderStyle.valueOf(it) }.getOrNull() } ?: return null
    val recurrence = (obj["recurrence"] as? JsonObject)?.let { r ->
        val frequency = r["frequency"]?.jsonPrimitive?.contentOrNull?.let { runCatching { RecurrenceFrequency.valueOf(it) }.getOrNull() }
        frequency?.let {
            RecurrenceSuggestion(
                frequency = it,
                interval = r["interval"]?.jsonPrimitive?.intOrNull ?: 1,
                daysOfWeek = r["daysOfWeek"]?.jsonArray?.mapNotNull { d -> d.jsonPrimitive.contentOrNull }.orEmpty(),
            )
        }
    }
    return ReminderSuggestion(triggerAtLocalIso = triggerAt, style = style, recurrence = recurrence)
}
