package com.example.model

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.floor

data class RefillInfo(
    val dailyRate: Double,
    val tabletsLeft: Long,
    val daysOfSupply: Double,
    val needsRefill: Boolean,
    val isOutOfStock: Boolean,
    val estimatedRunOutDateMillis: Long,
    val unitLabel: String
) {
    fun formattedDailyRate(): String {
        val df = DecimalFormat("0.##")
        return "${df.format(dailyRate)} / day"
    }

    fun formattedDaysSupply(): String {
        return when {
            isOutOfStock -> "Out of stock (0d)"
            daysOfSupply < 1.0 -> "< 1 day supply"
            else -> {
                val whole = floor(daysOfSupply).toLong()
                val hasHalf = abs(daysOfSupply - whole - 0.5) < 0.15
                when {
                    hasHalf -> "${whole}.5 days supply"
                    whole == 1L -> "1 day supply"
                    else -> "$whole days supply"
                }
            }
        }
    }

    fun shortDaysLabel(): String {
        return when {
            isOutOfStock -> "0d left"
            daysOfSupply < 1.0 -> "<1d supply"
            else -> "${floor(daysOfSupply).toLong()}d supply"
        }
    }

    fun formattedRunOutDate(): String {
        val formatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return formatter.format(Date(estimatedRunOutDateMillis))
    }

    companion object {
        const val LOW_SUPPLY_THRESHOLD_DAYS = 5.0
    }
}

object RefillCalculator {

    private val strengthUnitRegex = Regex(
        """\b\d+(?:\.\d+)?\s*(?:mg|mcg|g|ml|mL|iu|IU|%)\b"""
    )

    private val wordNumbers = mapOf(
        "half" to 0.5,
        "a half" to 0.5,
        "one" to 1.0,
        "a" to 1.0,
        "an" to 1.0,
        "two" to 2.0,
        "three" to 3.0,
        "four" to 4.0,
        "five" to 5.0,
        "six" to 6.0,
        "seven" to 7.0,
        "eight" to 8.0
    )

    private val unitKeywords =
        "(?:tablets?|tabs?|capsules?|caps?|pills?|softgels?|lozenges?|chews?|chewables?|doses?|drops?|puffs?|sprays?|injections?|units?|sachets?|scoops?|tsp|tbsp)"

    fun calculate(
        medicine: Medicine,
        nowMillis: Long = Medicine.todayUtcMidnightMillis()
    ): RefillInfo? = calculateFromRaw(
        dosage = medicine.dosage,
        tabletsLeft = medicine.tabletsLeft,
        unitLabel = medicine.formEnum.unitLabel,
        nowMillis = nowMillis
    )

    fun calculateFromRaw(
        dosage: String,
        tabletsLeft: Long,
        unitLabel: String = "tablets",
        nowMillis: Long = Medicine.todayUtcMidnightMillis()
    ): RefillInfo? {
        val rate = parseDailyConsumptionRate(dosage) ?: return null
        if (rate <= 0.0) return null
        val safeTablets = tabletsLeft.coerceAtLeast(0L)
        val daysSupply = safeTablets.toDouble() / rate
        val isOut = safeTablets == 0L
        val needsRefill = daysSupply < RefillInfo.LOW_SUPPLY_THRESHOLD_DAYS
        val runOutMillis = nowMillis + (floor(daysSupply).toLong() * Medicine.MILLIS_PER_DAY)

        return RefillInfo(
            dailyRate = rate,
            tabletsLeft = safeTablets,
            daysOfSupply = daysSupply,
            needsRefill = needsRefill,
            isOutOfStock = isOut,
            estimatedRunOutDateMillis = runOutMillis,
            unitLabel = unitLabel
        )
    }

    /**
     * Parses common prescription dosage instructions into a daily consumption rate (units/day).
     * Returns null for PRN / "as needed" or unparseable free-text instructions.
     */
    fun parseDailyConsumptionRate(rawDosage: String): Double? {
        val trimmed = rawDosage.trim()
        if (trimmed.isEmpty()) return null

        // Strip strengths like "500mg" or "20 mg" so they are never mistaken for tablet counts.
        val cleaned = trimmed
            .lowercase(Locale.US)
            .replace(strengthUnitRegex, " ")
            .replace("½", "0.5")
            .replace("¼", "0.25")
            .replace("¾", "0.75")
            .replace(Regex("""\s+"""), " ")
            .trim()

        // Skip PRN / "as needed" only instructions without scheduled frequency
        if (cleaned.contains("as needed") || Regex("""\bprn\b""").containsMatchIn(cleaned)) {
            if (!cleaned.contains("daily") && !cleaned.contains("every day")) {
                return null
            }
        }

        // 1. Check split prescription shorthand like "1-0-1", "1-1-1", "1-1-1-1", "0.5-0-0.5"
        val dashPattern = Regex("""^\s*(\d+(?:\.\d+)?)\s*-\s*(\d+(?:\.\d+)?)\s*-\s*(\d+(?:\.\d+)?)(?:\s*-\s*(\d+(?:\.\d+)?))?\s*(?:$unitKeywords)?\s*$""")
        dashPattern.find(cleaned)?.let { match ->
            val sum = match.groupValues.drop(1).filter { it.isNotBlank() }.sumOf { it.toDoubleOrNull() ?: 0.0 }
            if (sum > 0.0) return sum
        }

        // 2. Check explicit multi-slot phrases like "1 in the morning and 2 at night"
        if (cleaned.contains("morning") && (cleaned.contains("night") || cleaned.contains("evening") || cleaned.contains("bedtime"))) {
            val morningCount = Regex("""(\d+(?:\.\d+)?|\d+/\d+|half|one|two|three|four)\s*(?:$unitKeywords\s*)?(?:in\s+the\s+|every\s+|each\s+)?morning""")
                .find(cleaned)?.groupValues?.get(1)?.let(::parseAmount)
            val noonCount = Regex("""(\d+(?:\.\d+)?|\d+/\d+|half|one|two|three|four)\s*(?:$unitKeywords\s*)?(?:in\s+the\s+|at\s+)?(?:afternoon|noon|lunch)""")
                .find(cleaned)?.groupValues?.get(1)?.let(::parseAmount) ?: 0.0
            val nightCount = Regex("""(\d+(?:\.\d+)?|\d+/\d+|half|one|two|three|four)\s*(?:$unitKeywords\s*)?(?:in\s+the\s+|at\s+|every\s+|each\s+)?(?:night|evening|bedtime)""")
                .find(cleaned)?.groupValues?.get(1)?.let(::parseAmount)
            if (morningCount != null && nightCount != null) {
                return morningCount + noonCount + nightCount
            }
        }

        // 3. Extract dose amount per intake (defaults to 1.0 when frequency is explicitly stated)
        val doseAmount = extractDosePerIntake(cleaned)

        // 4. Extract frequency per day
        val frequencyPerDay = extractFrequencyPerDay(cleaned) ?: return null

        val total = doseAmount * frequencyPerDay
        return total.takeIf { it in 0.05..100.0 }
    }

    private fun extractDosePerIntake(text: String): Double {
        // Explicit numeric or fraction before unit keyword: e.g. "2 tablets", "0.5 tab", "1/2 pill"
        Regex("""\b(\d+(?:\.\d+)?|\d+/\d+)\s+$unitKeywords\b""").find(text)?.let { m ->
            parseAmount(m.groupValues[1])?.let { return it }
        }
        // "half a tablet", "two capsules"
        Regex("""\b(half\s+a|half|one|two|three|four|five|six)\s+$unitKeywords\b""").find(text)?.let { m ->
            val key = m.groupValues[1].replace(Regex("""\s+"""), " ")
            if (key == "half a") return 0.5
            wordNumbers[key]?.let { return it }
        }
        // "take 2 ..." at start
        Regex("""^(?:take|use|consume|give)?\s*(\d+(?:\.\d+)?|\d+/\d+)\b""").find(text)?.let { m ->
            val nextSlice = text.substring(m.range.last + 1).trimStart()
            val isFrequencyToken = nextSlice.startsWith("times") ||
                nextSlice.startsWith("x") ||
                nextSlice.startsWith("days") ||
                nextSlice.startsWith("hours") ||
                nextSlice.startsWith("per") ||
                nextSlice.startsWith("/")
            if (!isFrequencyToken) {
                parseAmount(m.groupValues[1])?.let { return it }
            }
        }
        // Word number after "take": "take two daily"
        Regex("""^(?:take|use)\s+(half|one|two|three|four|five|six)\b""").find(text)?.let { m ->
            wordNumbers[m.groupValues[1]]?.let { return it }
        }
        return 1.0
    }

    private fun extractFrequencyPerDay(text: String): Double? {
        // Every N hours / qNh
        Regex("""\b(?:every|q)\s*(\d+)\s*(?:hours?|hrs?|h)\b""").find(text)?.let { m ->
            val hours = m.groupValues[1].toDoubleOrNull()
            if (hours != null && hours in 1.0..168.0) return 24.0 / hours
        }

        // Every N days / qNd
        Regex("""\bevery\s+(\d+)\s*days?\b""").find(text)?.let { m ->
            val days = m.groupValues[1].toDoubleOrNull()
            if (days != null && days >= 1.0) return 1.0 / days
        }

        // Alternate / every other day
        if (text.contains("every other day") ||
            text.contains("alternate day") ||
            Regex("""\bqod\b""").containsMatchIn(text)
        ) {
            return 0.5
        }

        // N times per week / weekly
        Regex("""\b(\d+|once|twice|three|four|five|six)\s*(?:times?|x)?\s*(?:a|per|each)?\s*week(?:ly)?\b""").find(text)?.let { m ->
            val count = parseCountWord(m.groupValues[1])
            if (count != null && count > 0.0) return count / 7.0
        }
        if (text.contains("weekly") || text.contains("once a week") || text.contains("every week")) {
            return 1.0 / 7.0
        }

        // Medical shorthand
        if (Regex("""\bqid\b""").containsMatchIn(text)) return 4.0
        if (Regex("""\btid\b""").containsMatchIn(text)) return 3.0
        if (Regex("""\bbid\b""").containsMatchIn(text)) return 2.0
        if (Regex("""\b(?:qd|od|qhs|qam|qpm)\b""").containsMatchIn(text)) return 1.0

        // Explicit N times daily / per day / Nx daily / N/day
        Regex("""\b(\d+|once|twice|thrice|one|two|three|four|five|six)\s*(?:times?|x)\s*(?:a\s+day|per\s+day|daily|every\s+day|each\s+day)?\b""")
            .find(text)?.let { m ->
                val count = parseCountWord(m.groupValues[1])
                if (count != null && count > 0.0) return count
            }

        Regex("""\b(\d+(?:\.\d+)?)\s*(?:/|per)\s*day\b""").find(text)?.let { m ->
            val count = m.groupValues[1].toDoubleOrNull()
            if (count != null && count > 0.0) return count
        }

        // Textual daily phrases
        if (text.contains("four times")) return 4.0
        if (text.contains("three times") || text.contains("thrice")) return 3.0
        if (text.contains("twice") || (text.contains("morning") && (text.contains("night") || text.contains("evening") || text.contains("bedtime")))) return 2.0
        if (text.contains("once") ||
            text.contains("daily") ||
            text.contains("every day") ||
            text.contains("each day") ||
            text.contains("a day") ||
            text.contains("per day") ||
            text.contains("nightly") ||
            text.contains("every night") ||
            text.contains("at bedtime") ||
            text.contains("every morning") ||
            text.contains("each morning") ||
            text.contains("every evening") ||
            text.contains("after dinner") ||
            text.contains("after lunch") ||
            text.contains("after breakfast")
        ) {
            return 1.0
        }

        return null
    }

    private fun parseAmount(token: String): Double? {
        val clean = token.trim().lowercase(Locale.US)
        if (clean.contains("/")) {
            val parts = clean.split("/")
            if (parts.size == 2) {
                val num = parts[0].toDoubleOrNull()
                val den = parts[1].toDoubleOrNull()
                if (num != null && den != null && den > 0.0) return num / den
            }
        }
        return clean.toDoubleOrNull() ?: wordNumbers[clean]
    }

    private fun parseCountWord(token: String): Double? = when (token.lowercase(Locale.US)) {
        "once", "one" -> 1.0
        "twice", "two" -> 2.0
        "thrice", "three" -> 3.0
        "four" -> 4.0
        "five" -> 5.0
        "six" -> 6.0
        else -> token.toDoubleOrNull()
    }
}
