package com.example.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

object MotivationalAlertScheduler {

    private const val MORNING_BRIEFING_REQ = 8001
    private const val EVENING_ALARM_REQ = 8002

    fun scheduleDailyAlerts(
        context: Context,
        wakeTime: String = "07:00",
        morningBriefingEnabled: Boolean = true,
        languageCode: String = "en"
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        // 1. Smart RICKY Morning Briefing on Notification Channel (no full siren loop)
        scheduleMorningBriefing(
            context = context,
            wakeTime = wakeTime,
            enabled = morningBriefingEnabled
        )

        // 2. Evening Check-in at 8:00 PM (20:00)
        val (eveningTitle, eveningMsg) = when (languageCode) {
            "ne" -> "🌙 साँझको समीक्षा र विश्राम" to "आजको मिहिनेत उत्कृष्ट रह्यो! बानी र निद्रा लग गरेर स्ट्रीक सुरक्षित राख्नुहोस्।"
            "ne_rom" -> "🌙 Beluka ko Review & Wind-Down" to "Aaja ko mehnat dami thiyo! Habit attendance ra sleep log garna nabirsinuhola."
            else -> "🌙 Evening Reflection & Wind-Down" to "Great effort today! Mark your habit attendance, hydrate, and log your bedtime recovery."
        }
        scheduleAtHour(
            context = context,
            alarmManager = alarmManager,
            requestCode = EVENING_ALARM_REQ,
            targetHour = 20,
            targetMinute = 0,
            title = eveningTitle,
            message = eveningMsg
        )
    }

    fun scheduleMorningBriefing(
        context: Context,
        wakeTime: String = "07:00",
        enabled: Boolean = true
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, BriefingReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            MORNING_BRIEFING_REQ,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!enabled) {
            try {
                alarmManager.cancel(pendingIntent)
            } catch (_: Exception) {}
            return
        }

        val parts = wakeTime.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 7
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            if (before(Calendar.getInstance())) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        try {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pendingIntent
            )
        } catch (_: Exception) {}
    }

    fun triggerMorningBriefingNow(context: Context) {
        val intent = Intent(context, BriefingReceiver::class.java).apply {
            putExtra("EXTRA_FORCE_PREVIEW", true)
        }
        context.sendBroadcast(intent)
    }

    private fun scheduleAtHour(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        targetHour: Int,
        targetMinute: Int,
        title: String,
        message: String
    ) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("EXTRA_TITLE", title)
            putExtra("EXTRA_NOTE", message)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, targetHour)
            set(Calendar.MINUTE, targetMinute)
            set(Calendar.SECOND, 0)
            if (before(Calendar.getInstance())) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        try {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pendingIntent
            )
        } catch (_: Exception) {}
    }
}
