package com.example.ai

import android.util.Log
import com.example.model.Medicine
import com.example.model.MedicineForm
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class MedicineTriageDecision(
    val id: String,
    val name: String,
    val currentForm: MedicineForm,
    val suggestedForm: MedicineForm,
    val urgencyScore: Int,
    val needsImmediateAction: Boolean,
    val isRefillRisk: Boolean,
    val reason: String
) {
    val hasCategoryUpdate: Boolean
        get() = suggestedForm != currentForm
}

data class VaultTriageResult(
    val summary: String,
    val decisions: List<MedicineTriageDecision>,
    val modelUsed: String
) {
    val scoresById: Map<String, Int>
        get() = decisions.associate { it.id to it.urgencyScore }

    val pendingCategoryUpdates: List<MedicineTriageDecision>
        get() = decisions.filter { it.hasCategoryUpdate }
}

class MedicineDecisionAi {
    private val validFormNames = MedicineForm.entries.map { it.name }

    private val triageSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(
                description = "One concise sentence summarizing overall vault urgency and categories."
            ),
            "items" to Schema.array(
                description = "Triage decision for every input medicine, sorted by urgencyScore descending.",
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string(description = "Exact id from the input medicine."),
                        "suggestedCategory" to Schema.enumeration(
                            values = validFormNames,
                            description = "Best matching form category for this medicine."
                        ),
                        "urgencyScore" to Schema.integer(
                            description = "Priority score from 1 (low) to 100 (critical/expired/out of stock)."
                        ),
                        "needsImmediateAction" to Schema.boolean(
                            description = "True if expired, expiring soon, or needs immediate review."
                        ),
                        "isRefillRisk" to Schema.boolean(
                            description = "True if stock is low or likely to run out soon."
                        ),
                        "reason" to Schema.string(
                            description = "Crisp 1-line rationale (under 14 words)."
                        )
                    )
                )
            )
        )
    )

    private val systemPrompt = content {
        text(
            "You are a fast, calibrated medicine vault triage engine for AuraMed. " +
                "For each medicine provided, sort, score, and make strict structured decisions:\n" +
                "1. Assign the single best suggestedCategory from: ${validFormNames.joinToString(", ")}. " +
                "Infer from name, usage, dosage, and notes (e.g. syrup/suspension/solution -> LIQUID, " +
                "eye/ear/nasal drops -> DROPS, ointment/gel/lotion/cream -> CREAM, syringe/pen/insulin vial -> INJECTION, " +
                "softgel/capsule -> CAPSULE, pill/tablet -> TABLET, anything else -> OTHER).\n" +
                "2. Compute urgencyScore (1 to 100): expired items should be 85-100; expiring within alertDaysPrior " +
                "should be 60-89; low/zero stock should boost score; safe well-stocked items should be 5-45.\n" +
                "3. Set needsImmediateAction and isRefillRisk as strict yes/no booleans.\n" +
                "4. Provide a crisp reason under 14 words. Return every input medicine id exactly once."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = triageSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel, PRIMARY_MODEL_NAME) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel, FALLBACK_MODEL_NAME) }
    }

    suspend fun sortScoreAndDecide(
        medicines: List<Medicine>,
        alertDaysPrior: Int
    ): VaultTriageResult {
        require(medicines.isNotEmpty()) { "Add at least one medicine before running AI sorting." }

        val medsById = medicines.associateBy { it.id }
        val payloadArray = JSONArray()
        medicines.forEach { med ->
            payloadArray.put(
                JSONObject().apply {
                    put("id", med.id)
                    put("name", med.name)
                    put("usage", med.usage)
                    put("dosage", med.dosage)
                    put("currentCategory", med.formEnum.name)
                    put("daysUntilExpiry", med.daysUntilExpiry())
                    put("expiryDate", med.formattedExpiryDate())
                    put("quantityLeft", med.tabletsLeft)
                    if (med.notes.isNotBlank()) put("notes", med.notes)
                }
            )
        }

        val promptText =
            "alertDaysPrior=$alertDaysPrior\n" +
                "Analyze, categorize, score, and sort these ${medicines.size} medicines:\n" +
                payloadArray.toString()

        val (rawJson, modelName) = runWithFallback { model, name ->
            val buffer = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString() to name
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try again.")
        }

        val root = runCatching { JSONObject(rawJson) }.getOrElse {
            throw IllegalStateException("Could not parse AI sorting results. Please try again.")
        }
        val summary = root.optString("summary", "Vault triage complete.")
        val itemsJson = root.optJSONArray("items") ?: JSONArray()

        val parsed = buildList {
            for (i in 0 until itemsJson.length()) {
                val obj = itemsJson.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val med = medsById[id] ?: continue
                val suggestedRaw = obj.optString("suggestedCategory", med.formEnum.name)
                val suggestedForm = MedicineForm.entries.firstOrNull {
                    it.name.equals(suggestedRaw, ignoreCase = true)
                } ?: med.formEnum
                val urgencyScore = obj.optInt("urgencyScore", 50).coerceIn(1, 100)
                val needsAction = obj.optBoolean("needsImmediateAction", false)
                val refillRisk = obj.optBoolean("isRefillRisk", false)
                val reason = obj.optString("reason", "Reviewed by AuraMed AI.").trim()
                add(
                    MedicineTriageDecision(
                        id = id,
                        name = med.name,
                        currentForm = med.formEnum,
                        suggestedForm = suggestedForm,
                        urgencyScore = urgencyScore,
                        needsImmediateAction = needsAction,
                        isRefillRisk = refillRisk,
                        reason = reason
                    )
                )
            }
        }.sortedByDescending { it.urgencyScore }

        return VaultTriageResult(
            summary = summary,
            decisions = parsed,
            modelUsed = modelName
        )
    }

    private companion object {
        const val TAG = "MedicineDecisionAi"
        const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
        const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
