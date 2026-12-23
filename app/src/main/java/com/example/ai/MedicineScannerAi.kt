package com.example.ai

import android.graphics.Bitmap
import android.util.Log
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
import java.util.Calendar
import java.util.TimeZone

enum class ExtractionConfidence {
    HIGH, MEDIUM, LOW, MISSING;

    companion object {
        fun fromRaw(raw: String?): ExtractionConfidence =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MISSING
    }
}

/**
 * Structured extraction result returned by Gemini multimodal image understanding.
 * Intentionally contains NO dosage field: dosage must always be entered manually by the user.
 */
data class ScannedMedicineData(
    val medicineName: String?,
    val nameConfidence: ExtractionConfidence,
    val totalQuantity: Long?,
    val expiryDateMillis: Long?,
    val expiryRawText: String?,
    val batchNumber: String?,
    val manufacturer: String?,
    val usageHint: String?,
    val suggestedForm: MedicineForm?,
    val uncertainFields: List<String>,
    val extractionNotes: String?,
    val modelUsed: String
)

class MedicineScannerAi(
    private val primaryModelName: String = DEFAULT_PRIMARY_MODEL,
    private val fallbackModelName: String = DEFAULT_FALLBACK_MODEL
) {
    private val validFormNames = MedicineForm.entries.map { it.name }

    private val scanSchema = Schema.obj(
        properties = mapOf(
            "medicineName" to Schema.string(
                description = "Exact printed brand or generic medicine name visible on packaging. Null if unreadable or uncertain.",
                nullable = true
            ),
            "nameConfidence" to Schema.enumeration(
                values = listOf("HIGH", "MEDIUM", "LOW", "MISSING"),
                description = "Confidence in medicineName reading."
            ),
            "totalQuantity" to Schema.integer(
                description = "Number of tablets/capsules/units. On the FRONT of a blister strip, count the remaining intact/un-popped tablets clearly visible. If the pack is sealed or a box/bottle, use the clearly printed pack count (e.g. 10, 15, 30, 100). Null if you cannot count or read it reliably.",
                nullable = true
            ),
            "expiryYear" to Schema.integer(
                description = "4-digit EXPIRY year ONLY (never manufacturing date MFG/MFD). Null if unreadable.",
                nullable = true
            ),
            "expiryMonth" to Schema.integer(
                description = "Expiry month 1..12 ONLY (never manufacturing date). Null if unreadable.",
                nullable = true
            ),
            "expiryDay" to Schema.integer(
                description = "Expiry day 1..31 if printed. Null if only month/year is printed or unreadable.",
                nullable = true
            ),
            "expiryRawText" to Schema.string(
                description = "Exact printed expiry label text (e.g. 'EXP 08/2027'). Null if not visible.",
                nullable = true
            ),
            "batchNumber" to Schema.string(
                description = "Printed batch/lot number (B.No, Batch, Lot). Null if not visible.",
                nullable = true
            ),
            "manufacturer" to Schema.string(
                description = "Printed manufacturer/marketed-by company name. Null if not visible.",
                nullable = true
            ),
            "usageHint" to Schema.string(
                description = "Short medicine usage/purpose (what it is used for) if printed on the back/packaging OR clearly identifiable from the exact verified active ingredient/medicine name printed on the back. If not printed and inferred from the name, add 'usageHint' to uncertainFields. Null if medicine name is unreadable or uncertain.",
                nullable = true
            ),
            "suggestedForm" to Schema.enumeration(
                values = validFormNames,
                description = "Form printed or visually clear on packaging.",
                nullable = true
            ),
            "uncertainFields" to Schema.array(
                items = Schema.string(),
                description = "List of field names that were blurry, partially hidden, inferred (e.g. usageHint), visually estimated (e.g. totalQuantity), or uncertain."
            ),
            "notes" to Schema.string(
                description = "Brief note explaining how totalQuantity was determined (e.g. 'Counted 7 intact tablets visible on front strip; please verify') or any hard-to-read text. Do NOT include dosage.",
                nullable = true
            )
        ),
        optionalProperties = listOf(
            "medicineName",
            "totalQuantity",
            "expiryYear",
            "expiryMonth",
            "expiryDay",
            "expiryRawText",
            "batchNumber",
            "manufacturer",
            "usageHint",
            "suggestedForm",
            "notes"
        )
    )

    private val systemPrompt = content {
        text(
            "You are a careful, conservative medical packaging analyser for AuraMed. " +
                "Inspect all provided images (front and/or back of a tablet sheet or medicine packaging) together.\n" +
                "STRICT RULES:\n" +
                "1. FRONT IMAGE (tablet count): Carefully count how many intact, un-popped tablets/capsules are visibly present in the blister strip. Ignore empty/torn pockets. If it is a sealed carton/bottle where individual tablets are hidden, use the clearly printed pack count instead. Always note in 'notes' how you determined totalQuantity (e.g., counted intact pockets vs printed pack count), and add 'totalQuantity' to uncertainFields if any pocket is cut off, occluded, or ambiguous.\n" +
                "2. BACK IMAGE (name, usage, expiry): Carefully read the printed medicine name, expiry date, batch number, and manufacturer from the back of the tablet sheet. For usageHint, extract the indication/purpose if printed on the sheet; if not printed directly on the visible text but the medicine name/active ingredient is read with HIGH confidence, provide a very brief neutral purpose (e.g. 'Pain & fever relief') AND always add 'usageHint' to uncertainFields so the user verifies it.\n" +
                "3. NEVER invent, guess, or assume any unreadable text. If blurry, cut off, or absent, return null and list the field in uncertainFields.\n" +
                "4. NEVER confuse manufacturing date (MFG, MFD, DOM, Mfg. Date) with expiry date (EXP, Exp. Date, Use Before, Best Before).\n" +
                "5. NEVER include, recommend, prescribe, or suggest patient dosage instructions (how often or how many to take) anywhere in any field, including notes, usageHint, or medicineName.\n" +
                "6. Keep strength like '500 mg' out of dosage recommendations; it may stay inside medicineName only if it is part of the printed product title."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = primaryModelName,
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = fallbackModelName,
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
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel, primaryModelName) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary scanner model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary scanner model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel, fallbackModelName) }
    }

    suspend fun analysePackaging(
        frontBitmap: Bitmap?,
        backBitmap: Bitmap?
    ): ScannedMedicineData {
        require(frontBitmap != null || backBitmap != null) {
            "Capture or upload at least one image before analysing."
        }

        val promptContent = content {
            text(
                "Analyse the medicine tablet sheet/packaging image(s). " +
                    "From the FRONT image, carefully count the remaining visible intact tablets/capsules (or read the printed pack count if sealed). " +
                    "From the BACK image, read the medicine name, usage/purpose, expiry date, batch number, and manufacturer if visible. " +
                    "Leave unclear fields null, mark estimated/inferred fields in uncertainFields, and NEVER extract or suggest dosage."
            )
            if (frontBitmap != null) {
                text("Image 1: FRONT side of tablet sheet/packaging (focus on counting visible intact tablets/capsules and any front label).")
                image(frontBitmap)
            }
            if (backBitmap != null) {
                text("Image 2: BACK side of tablet sheet/packaging (focus on medicine name, usage/purpose, expiry date, batch number, and manufacturer).")
                image(backBitmap)
            }
        }

        val (rawJson, modelName) = runWithFallback { model, name ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString() to name
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty scan result. Please try again with clearer lighting.")
        }

        val root = runCatching { JSONObject(rawJson) }.getOrElse {
            throw IllegalStateException("Could not read scan output cleanly. Please retake the photo and try again.")
        }

        val nameConfidence = ExtractionConfidence.fromRaw(root.optString("nameConfidence", "MISSING"))
        val rawName = root.optCleanString("medicineName")
        val medicineName = if (nameConfidence == ExtractionConfidence.MISSING) null else rawName

        val totalQuantity = if (root.has("totalQuantity") && !root.isNull("totalQuantity")) {
            root.optLong("totalQuantity", -1L).takeIf { it in 1L..100_000L }
        } else null

        val expiryMillis = parseExpiryToUtcMillis(
            year = root.optNullableInt("expiryYear"),
            month = root.optNullableInt("expiryMonth"),
            day = root.optNullableInt("expiryDay")
        )
        val expiryRawText = root.optCleanString("expiryRawText")
        val batchNumber = root.optCleanString("batchNumber")
        val manufacturer = root.optCleanString("manufacturer")
        val usageHint = root.optCleanString("usageHint")

        val formRaw = root.optCleanString("suggestedForm")
        val suggestedForm = formRaw?.let { raw ->
            MedicineForm.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        }

        val uncertainArray = root.optJSONArray("uncertainFields") ?: JSONArray()
        val uncertainFields = buildList {
            for (i in 0 until uncertainArray.length()) {
                val entry = uncertainArray.optString(i).trim()
                if (entry.isNotEmpty()) add(entry)
            }
        }

        return ScannedMedicineData(
            medicineName = medicineName,
            nameConfidence = nameConfidence,
            totalQuantity = totalQuantity,
            expiryDateMillis = expiryMillis,
            expiryRawText = expiryRawText,
            batchNumber = batchNumber,
            manufacturer = manufacturer,
            usageHint = usageHint,
            suggestedForm = suggestedForm,
            uncertainFields = uncertainFields,
            extractionNotes = root.optCleanString("notes"),
            modelUsed = modelName
        )
    }

    private fun JSONObject.optCleanString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val value = optString(key, "").trim()
        return value.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }

    private fun JSONObject.optNullableInt(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        val value = optInt(key, -1)
        return value.takeIf { it > 0 }
    }

    private fun parseExpiryToUtcMillis(year: Int?, month: Int?, day: Int?): Long? {
        if (year == null || month == null) return null
        // Keep strictly before Medicine.MAX_EXPIRY_MILLIS (2100-01-01 UTC) so Firestore rules accept it.
        if (year !in 2000..2099 || month !in 1..12) return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            val resolvedDay = if (day != null && day in 1..maxDay) day else maxDay
            set(Calendar.DAY_OF_MONTH, resolvedDay)
        }
        return cal.timeInMillis
    }

    companion object {
        private const val TAG = "MedicineScannerAi"
        const val DEFAULT_PRIMARY_MODEL = "gemini-4-hydrogen"
        const val DEFAULT_FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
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
