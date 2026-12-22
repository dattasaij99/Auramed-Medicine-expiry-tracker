package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil

enum class MedicineForm(val label: String, val unitLabel: String) {
    TABLET("Tablet", "tablets"),
    CAPSULE("Capsule", "capsules"),
    LIQUID("Liquid", "mL / doses"),
    DROPS("Drops", "drops / vials"),
    INJECTION("Injection", "doses"),
    CREAM("Cream", "tubes / apps"),
    OTHER("Other", "units");

    companion object {
        fun fromRaw(raw: String): MedicineForm =
            entries.firstOrNull { it.name == raw } ?: TABLET
    }
}

enum class ExpiryStatus {
    EXPIRED,
    EXPIRING_SOON,
    SAFE
}

@Keep
@IgnoreExtraProperties
data class Medicine(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val usage: String = "",
    val dosage: String = "",
    val expiryDateMillis: Long = 0L,
    val tabletsLeft: Long = 0L,
    val form: String = MedicineForm.TABLET.name,
    val notes: String = "",
    val batchNumber: String = "",
    val manufacturer: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val formEnum: MedicineForm
        get() = MedicineForm.fromRaw(form)

    fun daysUntilExpiry(nowMillis: Long = todayUtcMidnightMillis()): Long {
        val diff = expiryDateMillis - nowMillis
        return ceil(diff.toDouble() / MILLIS_PER_DAY.toDouble()).toLong()
    }

    fun expiryStatus(
        alertDaysPrior: Int = DEFAULT_ALERT_DAYS_PRIOR,
        nowMillis: Long = todayUtcMidnightMillis()
    ): ExpiryStatus {
        val days = daysUntilExpiry(nowMillis)
        return when {
            days < 0L -> ExpiryStatus.EXPIRED
            days <= alertDaysPrior.toLong() -> ExpiryStatus.EXPIRING_SOON
            else -> ExpiryStatus.SAFE
        }
    }

    fun formattedExpiryDate(): String {
        if (expiryDateMillis <= 0L) return "Not set"
        val formatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return formatter.format(Date(expiryDateMillis))
    }

    companion object {
        const val MILLIS_PER_DAY = 86_400_000L
        const val DEFAULT_ALERT_DAYS_PRIOR = 30
        const val MAX_EXPIRY_MILLIS = 4_102_444_800_000L // 2100-01-01 UTC
        const val MAX_NAME_LENGTH = 120
        const val MAX_USAGE_LENGTH = 500
        const val MAX_DOSAGE_LENGTH = 300
        const val MAX_NOTES_LENGTH = 500
        const val MAX_BATCH_LENGTH = 120
        const val MAX_MANUFACTURER_LENGTH = 160
        const val MAX_TABLETS_LEFT = 100_000L

        fun todayUtcMidnightMillis(): Long {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                val local = Calendar.getInstance()
                clear()
                set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
            }
            return cal.timeInMillis
        }

        fun formatEpochUtc(epochMillis: Long): String {
            val formatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            return formatter.format(Date(epochMillis))
        }
    }
}
