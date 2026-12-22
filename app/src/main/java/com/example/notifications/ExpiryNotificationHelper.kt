package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.example.MainActivity
import com.example.R
import com.example.model.ExpiryStatus
import com.example.model.Medicine
import com.example.model.MedicineForm
import com.example.model.RefillCalculator
import com.example.model.RefillInfo
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import kotlin.math.floor

data class EvaluatedAlertSnapshot(
    val expiredCount: Int,
    val expiringCount: Int,
    val urgentNames: String,
    val expirySignature: String,
    val refillCount: Int,
    val refillNames: String,
    val refillSignature: String
)

object ExpiryNotificationHelper {
    private const val TAG = "ExpiryAlerts"
    const val CHANNEL_ID = "auramed_expiry_alerts"
    const val REFILL_CHANNEL_ID = "auramed_refill_alerts"
    const val ACTION_DAILY_CHECK = "com.example.notifications.ACTION_DAILY_CHECK"
    const val ACTION_PERIODIC_CHECK = "com.example.notifications.ACTION_PERIODIC_CHECK"

    private const val SUMMARY_NOTIFICATION_ID = 1001
    private const val REFILL_NOTIFICATION_ID = 1002
    private const val DAILY_ALARM_REQUEST_CODE = 2001
    private const val PERIODIC_ALARM_REQUEST_CODE = 2002
    private const val PREFS_NAME = "auramed_alert_cache"

    private const val KEY_EXPIRED_COUNT = "expired_count"
    private const val KEY_EXPIRING_COUNT = "expiring_count"
    private const val KEY_URGENT_NAMES = "urgent_names"
    private const val KEY_LAST_SIGNATURE = "last_signature"
    private const val KEY_LAST_EXPIRY_DAY = "last_expiry_day"

    private const val KEY_REFILL_COUNT = "refill_count"
    private const val KEY_REFILL_NAMES = "refill_names"
    private const val KEY_REFILL_SIGNATURE = "refill_signature"
    private const val KEY_LAST_REFILL_DAY = "last_refill_day"

    private const val KEY_ENABLED = "alerts_enabled"
    private const val KEY_ALERT_DAYS_PRIOR = "alert_days_prior"
    private const val KEY_MEDICINES_SNAPSHOT_JSON = "medicines_snapshot_json"
    private const val KEY_SNAPSHOT_SAVED_DAY = "snapshot_saved_day"
    private const val KEY_PERMISSION_PROMPTED = "notification_permission_prompted"

    private const val SIX_HOURS_MILLIS = 6L * 60L * 60L * 1000L

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val expiryChannel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                enableLights(true)
                enableVibration(true)
                setShowBadge(true)
            }
            manager.createNotificationChannel(expiryChannel)

            val refillChannel = NotificationChannel(
                REFILL_CHANNEL_ID,
                context.getString(R.string.refill_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.refill_channel_desc)
                enableLights(true)
                enableVibration(true)
                setShowBadge(true)
            }
            manager.createNotificationChannel(refillChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun shouldAutoPromptPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (hasNotificationPermission(context)) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getBoolean(KEY_PERMISSION_PROMPTED, false)
    }

    fun markPermissionPrompted(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_PERMISSION_PROMPTED, true)
        }
    }

    /**
     * Evaluates expiry and estimated low-refill status for a given UTC midnight day
     * so background receivers compute accurate alerts even days after the app was closed.
     */
    fun evaluateMedicinesForDay(
        medicines: List<Medicine>,
        alertDaysPrior: Int,
        todayKey: Long = Medicine.todayUtcMidnightMillis(),
        snapshotSavedDay: Long = todayKey
    ): EvaluatedAlertSnapshot {
        val elapsedDays = ((todayKey - snapshotSavedDay) / Medicine.MILLIS_PER_DAY).coerceAtLeast(0L)

        val expired = medicines.filter {
            it.expiryStatus(alertDaysPrior, nowMillis = todayKey) == ExpiryStatus.EXPIRED
        }
        val expiring = medicines.filter {
            it.expiryStatus(alertDaysPrior, nowMillis = todayKey) == ExpiryStatus.EXPIRING_SOON
        }
        val urgentNames = (expired + expiring).take(3).joinToString(", ") { it.name }
        val expirySignature =
            "${expired.size}:${expiring.size}:${expired.map { it.id }.sorted().joinToString(",")}:${expiring.map { it.id }.sorted().joinToString(",")}"

        val lowRefillEntries = medicines.mapNotNull { med ->
            if (med.expiryStatus(alertDaysPrior, nowMillis = todayKey) == ExpiryStatus.EXPIRED) {
                return@mapNotNull null
            }
            val baseInfo = RefillCalculator.calculate(med, nowMillis = todayKey) ?: return@mapNotNull null
            val estimatedLeft = if (elapsedDays > 0L) {
                (med.tabletsLeft - floor(elapsedDays * baseInfo.dailyRate).toLong()).coerceAtLeast(0L)
            } else {
                med.tabletsLeft
            }
            val projectedInfo = RefillCalculator.calculateFromRaw(
                dosage = med.dosage,
                tabletsLeft = estimatedLeft,
                unitLabel = med.formEnum.unitLabel,
                nowMillis = todayKey
            ) ?: return@mapNotNull null
            if (projectedInfo.needsRefill) med to estimatedLeft else null
        }
        val refillNames = lowRefillEntries.take(3).joinToString(", ") { (med, _) -> med.name }
        val refillSignature = lowRefillEntries
            .sortedBy { (med, _) -> med.id }
            .joinToString("|") { (med, left) -> "${med.id}:$left" }

        return EvaluatedAlertSnapshot(
            expiredCount = expired.size,
            expiringCount = expiring.size,
            urgentNames = urgentNames,
            expirySignature = expirySignature,
            refillCount = lowRefillEntries.size,
            refillNames = refillNames,
            refillSignature = refillSignature
        )
    }

    /**
     * Persists a lightweight JSON snapshot of the user's medicines, schedules Doze-safe
     * background alarms, and immediately posts notifications when urgent items appear or change.
     */
    fun cacheSummaryAndNotifyIfChanged(
        context: Context,
        medicines: List<Medicine>,
        alertDaysPrior: Int,
        enabled: Boolean,
        forceNotifyIfDue: Boolean = false
    ) {
        val todayKey = Medicine.todayUtcMidnightMillis()
        val snapshotJson = serializeMedicines(medicines)
        val evaluation = evaluateMedicinesForDay(
            medicines = medicines,
            alertDaysPrior = alertDaysPrior,
            todayKey = todayKey,
            snapshotSavedDay = todayKey
        )

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prevExpirySignature = prefs.getString(KEY_LAST_SIGNATURE, "") ?: ""
        val lastExpiryDay = prefs.getLong(KEY_LAST_EXPIRY_DAY, 0L)
        val prevRefillSignature = prefs.getString(KEY_REFILL_SIGNATURE, "") ?: ""
        val lastRefillDay = prefs.getLong(KEY_LAST_REFILL_DAY, 0L)

        prefs.edit {
            putString(KEY_MEDICINES_SNAPSHOT_JSON, snapshotJson)
            putLong(KEY_SNAPSHOT_SAVED_DAY, todayKey)
            putInt(KEY_ALERT_DAYS_PRIOR, alertDaysPrior)
            putInt(KEY_EXPIRED_COUNT, evaluation.expiredCount)
            putInt(KEY_EXPIRING_COUNT, evaluation.expiringCount)
            putString(KEY_URGENT_NAMES, evaluation.urgentNames)
            putInt(KEY_REFILL_COUNT, evaluation.refillCount)
            putString(KEY_REFILL_NAMES, evaluation.refillNames)
            putBoolean(KEY_ENABLED, enabled)
            if (!enabled) {
                putString(KEY_LAST_SIGNATURE, evaluation.expirySignature)
                putString(KEY_REFILL_SIGNATURE, evaluation.refillSignature)
            } else {
                if (evaluation.expiredCount == 0 && evaluation.expiringCount == 0) {
                    putString(KEY_LAST_SIGNATURE, "")
                }
                if (evaluation.refillCount == 0) {
                    putString(KEY_REFILL_SIGNATURE, "")
                }
            }
        }

        if (!enabled) {
            cancelAutomaticChecks(context)
            return
        }

        // Always keep Doze-safe one-shot alarms armed whenever vault state updates
        scheduleAutomaticChecks(context)

        dispatchDueNotifications(
            context = context,
            evaluation = evaluation,
            todayKey = todayKey,
            prevExpirySignature = prevExpirySignature,
            lastExpiryDay = lastExpiryDay,
            prevRefillSignature = prevRefillSignature,
            lastRefillDay = lastRefillDay,
            forceNotify = forceNotifyIfDue
        )
    }

    /**
     * Called by ExpiryAlertReceiver while the app is closed.
     * Re-evaluates the saved medicine snapshot against TODAY's live date, posts due alerts,
     * and chains the next Doze-safe wake-up alarm.
     */
    fun runBackgroundAlertCheck(context: Context, isDailyMorningTrigger: Boolean): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ENABLED, true)) {
            cancelAutomaticChecks(context)
            return false
        }

        createNotificationChannel(context)
        // Chain next Doze-safe alarm immediately so checks keep running while the app stays closed
        scheduleAutomaticChecks(context)

        val todayKey = Medicine.todayUtcMidnightMillis()
        val alertDaysPrior = prefs.getInt(KEY_ALERT_DAYS_PRIOR, Medicine.DEFAULT_ALERT_DAYS_PRIOR)
        val savedDay = prefs.getLong(KEY_SNAPSHOT_SAVED_DAY, todayKey)
        val rawJson = prefs.getString(KEY_MEDICINES_SNAPSHOT_JSON, null)

        val evaluation = if (!rawJson.isNullOrBlank()) {
            val cachedMedicines = deserializeMedicines(rawJson)
            evaluateMedicinesForDay(
                medicines = cachedMedicines,
                alertDaysPrior = alertDaysPrior,
                todayKey = todayKey,
                snapshotSavedDay = savedDay
            ).also { eval ->
                prefs.edit {
                    putInt(KEY_EXPIRED_COUNT, eval.expiredCount)
                    putInt(KEY_EXPIRING_COUNT, eval.expiringCount)
                    putString(KEY_URGENT_NAMES, eval.urgentNames)
                    putInt(KEY_REFILL_COUNT, eval.refillCount)
                    putString(KEY_REFILL_NAMES, eval.refillNames)
                }
            }
        } else {
            // Fallback for older cached installs before snapshot JSON was added
            EvaluatedAlertSnapshot(
                expiredCount = prefs.getInt(KEY_EXPIRED_COUNT, 0),
                expiringCount = prefs.getInt(KEY_EXPIRING_COUNT, 0),
                urgentNames = prefs.getString(KEY_URGENT_NAMES, "") ?: "",
                expirySignature = prefs.getString(KEY_LAST_SIGNATURE, "") ?: "",
                refillCount = prefs.getInt(KEY_REFILL_COUNT, 0),
                refillNames = prefs.getString(KEY_REFILL_NAMES, "") ?: "",
                refillSignature = prefs.getString(KEY_REFILL_SIGNATURE, "") ?: ""
            )
        }

        return dispatchDueNotifications(
            context = context,
            evaluation = evaluation,
            todayKey = todayKey,
            prevExpirySignature = prefs.getString(KEY_LAST_SIGNATURE, "") ?: "",
            lastExpiryDay = prefs.getLong(KEY_LAST_EXPIRY_DAY, 0L),
            prevRefillSignature = prefs.getString(KEY_REFILL_SIGNATURE, "") ?: "",
            lastRefillDay = prefs.getLong(KEY_LAST_REFILL_DAY, 0L),
            forceNotify = isDailyMorningTrigger
        )
    }

    private fun dispatchDueNotifications(
        context: Context,
        evaluation: EvaluatedAlertSnapshot,
        todayKey: Long,
        prevExpirySignature: String,
        lastExpiryDay: Long,
        prevRefillSignature: String,
        lastRefillDay: Long,
        forceNotify: Boolean
    ): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        var postedAny = false

        val shouldPostExpiry = (evaluation.expiredCount > 0 || evaluation.expiringCount > 0) &&
            (forceNotify || evaluation.expirySignature != prevExpirySignature || lastExpiryDay != todayKey)
        if (shouldPostExpiry) {
            val posted = postSummaryNotification(
                context = context,
                expiredCount = evaluation.expiredCount,
                expiringCount = evaluation.expiringCount,
                urgentNames = evaluation.urgentNames
            )
            if (posted) {
                postedAny = true
                prefs.edit {
                    putString(KEY_LAST_SIGNATURE, evaluation.expirySignature)
                    putLong(KEY_LAST_EXPIRY_DAY, todayKey)
                }
            }
        }

        val shouldPostRefill = evaluation.refillCount > 0 &&
            (forceNotify || evaluation.refillSignature != prevRefillSignature || lastRefillDay != todayKey)
        if (shouldPostRefill) {
            val posted = postRefillSummaryNotification(
                context = context,
                refillCount = evaluation.refillCount,
                refillNames = evaluation.refillNames
            )
            if (posted) {
                postedAny = true
                prefs.edit {
                    putString(KEY_REFILL_SIGNATURE, evaluation.refillSignature)
                    putLong(KEY_LAST_REFILL_DAY, todayKey)
                }
            }
        }

        return postedAny
    }

    fun rescheduleFromCache(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_ENABLED, true)) {
            scheduleAutomaticChecks(context)
            runBackgroundAlertCheck(context, isDailyMorningTrigger = false)
        }
    }

    fun postImmediateCheckNotification(
        context: Context,
        medicines: List<Medicine>,
        alertDaysPrior: Int
    ): Boolean {
        val evaluation = evaluateMedicinesForDay(medicines, alertDaysPrior)
        var sent = false
        if (evaluation.expiredCount > 0 || evaluation.expiringCount > 0) {
            sent = postSummaryNotification(
                context,
                evaluation.expiredCount,
                evaluation.expiringCount,
                evaluation.urgentNames
            ) || sent
        }
        if (evaluation.refillCount > 0) {
            sent = postRefillSummaryNotification(
                context,
                evaluation.refillCount,
                evaluation.refillNames
            ) || sent
        }
        if (!sent) {
            sent = postSingleNotification(
                context = context,
                channelId = CHANNEL_ID,
                notificationId = SUMMARY_NOTIFICATION_ID,
                title = "AuraMed Vault All Clear",
                body = "No medicines expired, expiring within $alertDaysPrior days, or below a 5-day supply."
            )
        }
        return sent
    }

    fun postMedicineReminder(context: Context, medicine: Medicine, alertDaysPrior: Int): Boolean {
        val days = medicine.daysUntilExpiry()
        val status = medicine.expiryStatus(alertDaysPrior)
        val title = when (status) {
            ExpiryStatus.EXPIRED -> "${medicine.name} has expired"
            ExpiryStatus.EXPIRING_SOON -> "${medicine.name} expires in ${days}d"
            ExpiryStatus.SAFE -> "${medicine.name} reminder"
        }
        val body = when (status) {
            ExpiryStatus.EXPIRED -> "Expired on ${medicine.formattedExpiryDate()}. Please replace safely."
            ExpiryStatus.EXPIRING_SOON -> "Expiry: ${medicine.formattedExpiryDate()} • ${medicine.tabletsLeft} ${medicine.formEnum.unitLabel} remaining."
            ExpiryStatus.SAFE -> "Valid until ${medicine.formattedExpiryDate()} • ${medicine.tabletsLeft} ${medicine.formEnum.unitLabel} left."
        }
        return postSingleNotification(
            context = context,
            channelId = CHANNEL_ID,
            notificationId = SUMMARY_NOTIFICATION_ID,
            title = title,
            body = body
        )
    }

    fun postRefillReminder(
        context: Context,
        medicine: Medicine,
        refillInfo: RefillInfo
    ): Boolean {
        val title = if (refillInfo.isOutOfStock) {
            "Refill needed: ${medicine.name} is empty"
        } else {
            "Refill soon: ${medicine.name} (${refillInfo.shortDaysLabel()})"
        }
        val body = if (refillInfo.isOutOfStock) {
            "0 ${medicine.formEnum.unitLabel} left at ${refillInfo.formattedDailyRate()}. Order a refill right away."
        } else {
            "${medicine.tabletsLeft} ${medicine.formEnum.unitLabel} left (${refillInfo.formattedDailyRate()}) — runs out around ${refillInfo.formattedRunOutDate()}."
        }
        return postSingleNotification(
            context = context,
            channelId = REFILL_CHANNEL_ID,
            notificationId = REFILL_NOTIFICATION_ID,
            title = title,
            body = body
        )
    }

    private fun postRefillSummaryNotification(
        context: Context,
        refillCount: Int,
        refillNames: String
    ): Boolean {
        val title = if (refillCount == 1) {
            "1 medicine below 5-day supply"
        } else {
            "$refillCount medicines below 5-day supply"
        }
        val body = if (refillNames.isNotBlank()) {
            "Time to refill $refillNames before you run out."
        } else {
            "Open AuraMed to check medicines running low on supply."
        }
        return postSingleNotification(
            context = context,
            channelId = REFILL_CHANNEL_ID,
            notificationId = REFILL_NOTIFICATION_ID,
            title = title,
            body = body
        )
    }

    private fun postSummaryNotification(
        context: Context,
        expiredCount: Int,
        expiringCount: Int,
        urgentNames: String
    ): Boolean {
        val title = when {
            expiredCount > 0 && expiringCount > 0 ->
                "$expiredCount expired & $expiringCount expiring soon"
            expiredCount > 0 ->
                "$expiredCount medicine${if (expiredCount == 1) "" else "s"} expired"
            else ->
                "$expiringCount medicine${if (expiringCount == 1) "" else "s"} expiring soon"
        }
        val body = if (urgentNames.isNotBlank()) {
            "Review $urgentNames in your AuraMed vault."
        } else {
            "Open AuraMed to review your expiring medicines."
        }
        return postSingleNotification(
            context = context,
            channelId = CHANNEL_ID,
            notificationId = SUMMARY_NOTIFICATION_ID,
            title = title,
            body = body
        )
    }

    private fun postSingleNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        createNotificationChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_med)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    /**
     * Uses Doze-safe setAndAllowWhileIdle alarms (daily 9:00 AM + 6-hour periodic check)
     * instead of setInexactRepeating, which Android defers indefinitely when the app is closed.
     * Each trigger re-arms the next occurrence inside ExpiryAlertReceiver.
     */
    fun scheduleAutomaticChecks(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val dailyIntent = PendingIntent.getBroadcast(
            context,
            DAILY_ALARM_REQUEST_CODE,
            Intent(context, ExpiryAlertReceiver::class.java).apply {
                action = ACTION_DAILY_CHECK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val morningCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 60_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        val periodicIntent = PendingIntent.getBroadcast(
            context,
            PERIODIC_ALARM_REQUEST_CODE,
            Intent(context, ExpiryAlertReceiver::class.java).apply {
                action = ACTION_PERIODIC_CHECK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nextPeriodicTrigger = System.currentTimeMillis() + SIX_HOURS_MILLIS

        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                morningCal.timeInMillis,
                dailyIntent
            )
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                nextPeriodicTrigger,
                periodicIntent
            )
        } catch (e: SecurityException) {
            Log.w(TAG, "Background alarm scheduling restricted by device policy", e)
        }
    }

    fun cancelAutomaticChecks(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val specs = listOf(
            DAILY_ALARM_REQUEST_CODE to ACTION_DAILY_CHECK,
            PERIODIC_ALARM_REQUEST_CODE to ACTION_PERIODIC_CHECK
        )
        specs.forEach { (requestCode, action) ->
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                Intent(context, ExpiryAlertReceiver::class.java).apply {
                    this.action = action
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
        }
    }

    fun clearCacheOnSignOut(context: Context) {
        cancelAutomaticChecks(context)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { clear() }
        NotificationManagerCompat.from(context).cancelAll()
    }

    internal fun serializeMedicines(medicines: List<Medicine>): String {
        val array = JSONArray()
        medicines.forEach { med ->
            array.put(
                JSONObject().apply {
                    put("id", med.id)
                    put("name", med.name)
                    put("dosage", med.dosage)
                    put("expiryDateMillis", med.expiryDateMillis)
                    put("tabletsLeft", med.tabletsLeft)
                    put("form", med.formEnum.name)
                }
            )
        }
        return array.toString()
    }

    internal fun deserializeMedicines(rawJson: String): List<Medicine> = runCatching {
        val array = JSONArray(rawJson)
        buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                add(
                    Medicine(
                        id = obj.optString("id"),
                        name = obj.optString("name"),
                        dosage = obj.optString("dosage"),
                        expiryDateMillis = obj.optLong("expiryDateMillis", 0L),
                        tabletsLeft = obj.optLong("tabletsLeft", 0L),
                        form = obj.optString("form", MedicineForm.TABLET.name)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}
