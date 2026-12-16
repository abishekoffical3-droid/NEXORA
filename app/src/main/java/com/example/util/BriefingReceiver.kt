package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.repository.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BriefingReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesRepository(appContext).preferencesFlow.first()
                if (!prefs.morningBriefingEnabled && !intent.getBooleanExtra("EXTRA_FORCE_PREVIEW", false)) {
                    return@launch
                }

                val hubState = AdvancedFeaturesManager(appContext).hubState.value
                val stepStats = StepTracker.getInstance(appContext).stepStats.value
                val (title, body) = buildBriefingContent(
                    languageCode = prefs.appLanguage,
                    sleepHours = hubState.sleepDurationHours,
                    stepGoal = stepStats.dailyGoal,
                    calorieTarget = prefs.dailyCalorieTarget,
                    focusTargetMins = prefs.dailyFocusTargetMinutes
                )

                NotificationHelper.initNotificationChannels(appContext)
                NotificationHelper.showNotification(
                    context = appContext,
                    notificationId = 8055,
                    channelId = NotificationHelper.CHANNEL_REMINDERS,
                    title = title,
                    message = body
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun buildBriefingContent(
            languageCode: String,
            sleepHours: Float,
            stepGoal: Int,
            calorieTarget: Int,
            focusTargetMins: Int
        ): Pair<String, String> = when (languageCode) {
            "ne" -> Pair(
                "🌅 RICKY बिहानी ब्रिफिङ",
                "शुभ प्रभात! अघिल्लो निद्रा: ${sleepHours}h • आजको लक्ष्य: $stepGoal पाइला, $calorieTarget kcal, $focusTargetMins मिनेट फोकस। २ मिनेट गहिरो सास लिएर सुरु गरौँ!"
            )
            "ne_rom" -> Pair(
                "🌅 RICKY Bihani Briefing",
                "Shubha prabhat! Nindra: ${sleepHours}h • Aaja ko target: $stepGoal steps, $calorieTarget kcal ra $focusTargetMins min deep focus. 2-minute rule bata suru garau!"
            )
            else -> Pair(
                "🌅 RICKY Morning Briefing",
                "Rise & shine! Last sleep: ${sleepHours}h • Today's targets: $stepGoal steps, $calorieTarget kcal budget & ${focusTargetMins}m focus. Start with 1 small 2-minute win!"
            )
        }
    }
}
