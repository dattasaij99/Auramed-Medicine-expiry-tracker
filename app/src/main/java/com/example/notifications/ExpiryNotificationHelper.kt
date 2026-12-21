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
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.ExpiryStatus
import com.example.model.Medicine
import com.example.model.RefillCalculator
import com.example.model.RefillInfo
import java.util.Calendar

object ExpiryNotificationHelper {
    const val CHANNEL_ID = "auramed_expiry_alerts"
    const val REFILL_CHANNEL_ID = "auramed_refill_alerts"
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
    private const val KEY_PERMISSION_PROMPTED = "notification_permission_prompted"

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
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PERMISSION_PROMPTED, true)
            .apply()
    }

    /**
     * Caches current expiry & 5-day refill status and automatically sends high-priority
     * push notifications whenever urgent items appear, change, or cross into a new day.
     * Signatures are ONLY marked sent after the notification actually succeeds, so alerts
     * immediately fire once permission is granted.
     */
    fun cacheSummaryAndNotifyIfChanged(
        context: Context,
        medicines: List<Medicine>,
        alertDaysPrior: Int,
        enabled: Boolean,
        forceNotifyIfDue: Boolean = false
    ) {
        val expired = medicines.filter { it.expiryStatus(alertDaysPrior) == ExpiryStatus.EXPIRED }
        val expiring = medicines.filter { it.expiryStatus(alertDaysPrior) == ExpiryStatus.EXPIRING_SOON }
        val urgentNames = (expired + expiring).take(3).joinToString(", ") { it.name }

        val lowRefillEntries = medicines.mapNotNull { med ->
            if (med.expiryStatus(alertDaysPrior) == ExpiryStatus.EXPIRED) return@mapNotNull null
            val info = RefillCalculator.calculate(med) ?: return@mapNotNull null
            if (info.needsRefill) med to info else null
        }
        val refillNames = lowRefillEntries.take(3).joinToString(", ") { (med, _) -> med.name }

        val todayKey = Medicine.todayUtcMidnightMillis()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val expirySignature =
            "${expired.size}:${expiring.size}:${expired.map { it.id }.sorted().joinToString(",")}:${expiring.map { it.id }.sorted().joinToString(",")}"
        val prevExpirySignature = prefs.getString(KEY_LAST_SIGNATURE, "") ?: ""
        val lastExpiryDay = prefs.getLong(KEY_LAST_EXPIRY_DAY, 0L)

        val refillSignature = lowRefillEntries
            .sortedBy { (med, _) -> med.id }
            .joinToString("|") { (med, _) -> "${med.id}:${med.tabletsLeft}" }
        val prevRefillSignature = prefs.getString(KEY_REFILL_SIGNATURE, "") ?: ""
        val lastRefillDay = prefs.getLong(KEY_LAST_REFILL_DAY, 0L)

        val editor = prefs.edit()
            .putInt(KEY_EXPIRED_COUNT, expired.size)
            .putInt(KEY_EXPIRING_COUNT, expiring.size)
            .putString(KEY_URGENT_NAMES, urgentNames)
            .putInt(KEY_REFILL_COUNT, lowRefillEntries.size)
            .putString(KEY_REFILL_NAMES, refillNames)
            .putBoolean(KEY_ENABLED, enabled)

        if (!enabled) {
            editor.putString(KEY_LAST_SIGNATURE, expirySignature)
                .putString(KEY_REFILL_SIGNATURE, refillSignature)
                .apply()
            cancelAutomaticChecks(context)
            return
        }

        // Clear stored signatures when inventory becomes completely clear so future alerts always fire
        if (expired.isEmpty() && expiring.isEmpty()) {
            editor.putString(KEY_LAST_SIGNATURE, "")
        }
        if (lowRefillEntries.isEmpty()) {
            editor.putString(KEY_REFILL_SIGNATURE, "")
        }
        editor.apply()

        // Always keep background checks scheduled automatically
        scheduleAutomaticChecks(context)

        val shouldPostExpiry = (expired.isNotEmpty() || expiring.isNotEmpty()) &&
            (forceNotifyIfDue || expirySignature != prevExpirySignature || lastExpiryDay != todayKey)
        if (shouldPostExpiry) {
            val posted = postSummaryNotification(context, expired.size, expiring.size, urgentNames)
            if (posted) {
                prefs.edit()
                    .putString(KEY_LAST_SIGNATURE, expirySignature)
                    .putLong(KEY_LAST_EXPIRY_DAY, todayKey)
                    .apply()
            }
        }

        val shouldPostRefill = lowRefillEntries.isNotEmpty() &&
            (forceNotifyIfDue || refillSignature != prevRefillSignature || lastRefillDay != todayKey)
        if (shouldPostRefill) {
            val posted = postRefillSummaryNotification(context, lowRefillEntries.size, refillNames)
            if (posted) {
                prefs.edit()
                    .putString(KEY_REFILL_SIGNATURE, refillSignature)
                    .putLong(KEY_LAST_REFILL_DAY, todayKey)
                    .apply()
            }
        }
    }

    fun rescheduleFromCache(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_ENABLED, true)) {
            scheduleAutomaticChecks(context)
            postCachedSummaryNotification(context)
        }
    }

    fun postCachedSummaryNotification(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_ENABLED, true)
        if (!enabled) return false

        val expiredCount = prefs.getInt(KEY_EXPIRED_COUNT, 0)
        val expiringCount = prefs.getInt(KEY_EXPIRING_COUNT, 0)
        val urgentNames = prefs.getString(KEY_URGENT_NAMES, "") ?: ""
        val refillCount = prefs.getInt(KEY_REFILL_COUNT, 0)
        val refillNames = prefs.getString(KEY_REFILL_NAMES, "") ?: ""

        var posted = false
        if (expiredCount > 0 || expiringCount > 0) {
            posted = postSummaryNotification(context, expiredCount, expiringCount, urgentNames) || posted
        }
        if (refillCount > 0) {
            posted = postRefillSummaryNotification(context, refillCount, refillNames) || posted
        }
        return posted
    }

    fun postImmediateCheckNotification(
        context: Context,
        medicines: List<Medicine>,
        alertDaysPrior: Int
    ): Boolean {
        val expired = medicines.filter { it.expiryStatus(alertDaysPrior) == ExpiryStatus.EXPIRED }
        val expiring = medicines.filter { it.expiryStatus(alertDaysPrior) == ExpiryStatus.EXPIRING_SOON }
        val urgentNames = (expired + expiring).take(3).joinToString(", ") { it.name }

        val lowRefill = medicines.mapNotNull { med ->
            if (med.expiryStatus(alertDaysPrior) == ExpiryStatus.EXPIRED) return@mapNotNull null
            val info = RefillCalculator.calculate(med) ?: return@mapNotNull null
            if (info.needsRefill) med else null
        }
        val refillNames = lowRefill.take(3).joinToString(", ") { it.name }

        var sent = false
        if (expired.isNotEmpty() || expiring.isNotEmpty()) {
            sent = postSummaryNotification(context, expired.size, expiring.size, urgentNames) || sent
        }
        if (lowRefill.isNotEmpty()) {
            sent = postRefillSummaryNotification(context, lowRefill.size, refillNames) || sent
        }
        if (!sent) {
            sent = postSingleNotification(
                context = context,
                channelId = CHANNEL_ID,
                notificationId = SUMMARY_NOTIFICATION_ID,
                title = "Auramed Vault All Clear",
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
            "Open Auramed to check medicines running low on supply."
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
            "Review $urgentNames in your Auramed vault."
        } else {
            "Open Auramed to review your expiring medicines."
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
            .setSmallIcon(R.mipmap.ic_launcher)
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
     * Schedules both a daily 9:00 AM alert check and a 6-hour periodic check so
     * expiry and low-refill notifications arrive automatically without opening the app.
     */
    fun scheduleAutomaticChecks(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val dailyIntent = PendingIntent.getBroadcast(
            context,
            DAILY_ALARM_REQUEST_CODE,
            Intent(context, ExpiryAlertReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val morningCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            morningCal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            dailyIntent
        )

        val periodicIntent = PendingIntent.getBroadcast(
            context,
            PERIODIC_ALARM_REQUEST_CODE,
            Intent(context, ExpiryAlertReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val sixHoursMillis = 6L * 60L * 60L * 1000L
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + sixHoursMillis,
            sixHoursMillis,
            periodicIntent
        )
    }

    fun cancelAutomaticChecks(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        listOf(DAILY_ALARM_REQUEST_CODE, PERIODIC_ALARM_REQUEST_CODE).forEach { requestCode ->
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                Intent(context, ExpiryAlertReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
        }
    }

    fun clearCacheOnSignOut(context: Context) {
        cancelAutomaticChecks(context)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        NotificationManagerCompat.from(context).cancelAll()
    }
}
