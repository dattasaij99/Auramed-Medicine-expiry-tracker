package com.example

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.model.Medicine
import com.example.model.MedicineForm
import com.example.notifications.ExpiryAlertReceiver
import com.example.notifications.ExpiryNotificationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExpiryAlertBackgroundTest {

    @Test
    fun `serialize and deserialize medicines preserves alert fields`() {
        val day0 = Medicine.todayUtcMidnightMillis()
        val original = listOf(
            Medicine(
                id = "med-1",
                name = "Amoxicillin",
                dosage = "1 tablet twice daily",
                expiryDateMillis = day0 + 10L * Medicine.MILLIS_PER_DAY,
                tabletsLeft = 20L,
                form = MedicineForm.CAPSULE.name
            ),
            Medicine(
                id = "med-2",
                name = "Vitamin D3",
                dosage = "1 tablet daily",
                expiryDateMillis = day0 + 40L * Medicine.MILLIS_PER_DAY,
                tabletsLeft = 15L,
                form = MedicineForm.TABLET.name
            )
        )

        val json = ExpiryNotificationHelper.serializeMedicines(original)
        val restored = ExpiryNotificationHelper.deserializeMedicines(json)

        assertEquals(2, restored.size)
        assertEquals("med-1", restored[0].id)
        assertEquals("Amoxicillin", restored[0].name)
        assertEquals("1 tablet twice daily", restored[0].dosage)
        assertEquals(day0 + 10L * Medicine.MILLIS_PER_DAY, restored[0].expiryDateMillis)
        assertEquals(20L, restored[0].tabletsLeft)
        assertEquals(MedicineForm.CAPSULE, restored[0].formEnum)
        assertEquals("med-2", restored[1].id)
        assertEquals(MedicineForm.TABLET, restored[1].formEnum)
    }

    @Test
    fun `medicine transitions from safe to expiring soon to expired on future days`() {
        val day0 = Medicine.todayUtcMidnightMillis()
        val med = Medicine(
            id = "exp-1",
            name = "Ibuprofen",
            dosage = "1 tablet daily",
            expiryDateMillis = day0 + 10L * Medicine.MILLIS_PER_DAY,
            tabletsLeft = 30L,
            form = MedicineForm.TABLET.name
        )

        val onDay0 = ExpiryNotificationHelper.evaluateMedicinesForDay(
            medicines = listOf(med),
            alertDaysPrior = 7,
            todayKey = day0,
            snapshotSavedDay = day0
        )
        assertEquals(0, onDay0.expiredCount)
        assertEquals(0, onDay0.expiringCount)

        val onDay5 = ExpiryNotificationHelper.evaluateMedicinesForDay(
            medicines = listOf(med),
            alertDaysPrior = 7,
            todayKey = day0 + 5L * Medicine.MILLIS_PER_DAY,
            snapshotSavedDay = day0
        )
        assertEquals(0, onDay5.expiredCount)
        assertEquals(1, onDay5.expiringCount)
        assertTrue(onDay5.urgentNames.contains("Ibuprofen"))

        val onDay11 = ExpiryNotificationHelper.evaluateMedicinesForDay(
            medicines = listOf(med),
            alertDaysPrior = 7,
            todayKey = day0 + 11L * Medicine.MILLIS_PER_DAY,
            snapshotSavedDay = day0
        )
        assertEquals(1, onDay11.expiredCount)
        assertEquals(0, onDay11.expiringCount)
        assertTrue(onDay11.urgentNames.contains("Ibuprofen"))
    }

    @Test
    fun `projected consumption flags low supply below five days after elapsed days`() {
        val day0 = Medicine.todayUtcMidnightMillis()
        val med = Medicine(
            id = "refill-1",
            name = "Metformin",
            dosage = "1 tablet twice daily",
            expiryDateMillis = day0 + 60L * Medicine.MILLIS_PER_DAY,
            tabletsLeft = 12L,
            form = MedicineForm.TABLET.name
        )

        // Day 0: 12 tablets at 2/day = 6 days supply (safe)
        val onDay0 = ExpiryNotificationHelper.evaluateMedicinesForDay(
            medicines = listOf(med),
            alertDaysPrior = 7,
            todayKey = day0,
            snapshotSavedDay = day0
        )
        assertEquals(0, onDay0.refillCount)

        // Day 2: 12 - (2 * 2) = 8 tablets at 2/day = 4 days supply (< 5d threshold)
        val onDay2 = ExpiryNotificationHelper.evaluateMedicinesForDay(
            medicines = listOf(med),
            alertDaysPrior = 7,
            todayKey = day0 + 2L * Medicine.MILLIS_PER_DAY,
            snapshotSavedDay = day0
        )
        assertEquals(1, onDay2.refillCount)
        assertEquals("Metformin", onDay2.refillNames)
        assertEquals("refill-1:8", onDay2.refillSignature)
    }

    @Test
    fun `background receiver re-arms alarms and posts urgent notification when permission granted`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val day0 = Medicine.todayUtcMidnightMillis()
        val expiringMed = Medicine(
            id = "bg-1",
            name = "Cetirizine",
            dosage = "1 tablet daily",
            expiryDateMillis = day0 + 2L * Medicine.MILLIS_PER_DAY,
            tabletsLeft = 20L,
            form = MedicineForm.TABLET.name
        )

        ExpiryNotificationHelper.cacheSummaryAndNotifyIfChanged(
            context = app,
            medicines = listOf(expiringMed),
            alertDaysPrior = 7,
            enabled = true,
            forceNotifyIfDue = false
        )

        val notificationManager =
            app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        // Clear previously posted notifications and simulate a morning alarm firing while closed
        notificationManager.cancelAll()
        assertEquals(0, shadowOf(notificationManager).allNotifications.size)

        val scheduledBefore = shadowOf(alarmManager).scheduledAlarms.size
        assertTrue("Expected daily and periodic alarms to be scheduled", scheduledBefore >= 2)

        val receiver = ExpiryAlertReceiver()
        receiver.onReceive(
            app,
            Intent(ExpiryNotificationHelper.ACTION_DAILY_CHECK)
        )

        assertTrue(
            "Expected background daily trigger to post notification",
            shadowOf(notificationManager).allNotifications.isNotEmpty()
        )
        assertTrue(
            "Expected Doze-safe alarms to stay scheduled after trigger",
            shadowOf(alarmManager).scheduledAlarms.size >= 2
        )
    }
}
