package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

private val Context.dataStore by preferencesDataStore(name = "nexora_preferences")

data class NexoraPreferences(
    val dailyMotivationReminder: Boolean = true,
    val taskReminders: Boolean = true,
    val habitReminders: Boolean = true,
    val focusNotifications: Boolean = true,
    val aiPersonalizationAllowed: Boolean = true,
    val reduceAnimations: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true,
    val themeMode: String = "DARK",
    val wakeTime: String = "07:00",
    val sleepTime: String = "23:00",
    val dailyFocusTargetMinutes: Int = 60,
    val onboardingCompleted: Boolean = false,
    // v2.0 Features: Language, Morning Briefing, & Calorie/Macro Targets
    val appLanguage: String = "en", // "en", "ne", "ne_rom"
    val morningBriefingEnabled: Boolean = true,
    val dailyCalorieTarget: Int = 2200,
    val dailyProteinTargetGrams: Int = 120,
    val dailyCarbsTargetGrams: Int = 250,
    val dailyFatTargetGrams: Int = 70
)

data class MacroBudgetTargets(
    val caloriesKcal: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatGrams: Int,
    val fiberGrams: Int
)

object NutritionTargetCalculator {
    /**
     * Mifflin-St Jeor BMR * activity factor + goal adjustment (loss/maintain/gain).
     */
    fun computeRecommendedMacros(
        weightKg: Float,
        heightCm: Float,
        age: Int,
        isMale: Boolean,
        activityMultiplier: Float = 1.45f,
        goalOffsetKcal: Int = 0
    ): MacroBudgetTargets {
        val safeWeight = weightKg.coerceIn(30f, 250f)
        val safeHeight = heightCm.coerceIn(110f, 230f)
        val safeAge = age.coerceIn(13, 100)
        val safeMult = activityMultiplier.coerceIn(1.2f, 2.0f)

        val genderOffset = if (isMale) 5f else -161f
        val bmr = (10f * safeWeight) + (6.25f * safeHeight) - (5f * safeAge) + genderOffset
        val tdee = (bmr * safeMult).roundToInt()
        val calories = (tdee + goalOffsetKcal).coerceIn(1200, 5000)

        // Balanced high-protein athletic split: Protein ~1.6-1.8g/kg, Fat ~27% kcal, Carbs remainder
        val protein = (safeWeight * 1.7f).roundToInt().coerceIn(50, 260)
        val fat = ((calories * 0.27f) / 9f).roundToInt().coerceIn(35, 160)
        val usedKcal = (protein * 4) + (fat * 9)
        val carbs = ((calories - usedKcal).coerceAtLeast(200) / 4f).roundToInt()
        val fiber = ((calories / 1000f) * 14f).roundToInt().coerceIn(20, 55)

        return MacroBudgetTargets(
            caloriesKcal = calories,
            proteinGrams = protein,
            carbsGrams = carbs,
            fatGrams = fat,
            fiberGrams = fiber
        )
    }
}

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DAILY_MOTIVATION = booleanPreferencesKey("daily_motivation")
        val TASK_REMINDERS = booleanPreferencesKey("task_reminders")
        val HABIT_REMINDERS = booleanPreferencesKey("habit_reminders")
        val FOCUS_NOTIFICATIONS = booleanPreferencesKey("focus_notifications")
        val AI_PERSONALIZATION = booleanPreferencesKey("ai_personalization")
        val REDUCE_ANIMATIONS = booleanPreferencesKey("reduce_animations")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val WAKE_TIME = stringPreferencesKey("wake_time")
        val SLEEP_TIME = stringPreferencesKey("sleep_time")
        val FOCUS_TARGET = intPreferencesKey("focus_target")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val MORNING_BRIEFING = booleanPreferencesKey("morning_briefing_enabled")
        val DAILY_CALORIE_TARGET = intPreferencesKey("daily_calorie_target")
        val DAILY_PROTEIN_TARGET = intPreferencesKey("daily_protein_target")
        val DAILY_CARBS_TARGET = intPreferencesKey("daily_carbs_target")
        val DAILY_FAT_TARGET = intPreferencesKey("daily_fat_target")
    }

    val preferencesFlow: Flow<NexoraPreferences> = context.dataStore.data.map { prefs ->
        NexoraPreferences(
            dailyMotivationReminder = prefs[Keys.DAILY_MOTIVATION] ?: true,
            taskReminders = prefs[Keys.TASK_REMINDERS] ?: true,
            habitReminders = prefs[Keys.HABIT_REMINDERS] ?: true,
            focusNotifications = prefs[Keys.FOCUS_NOTIFICATIONS] ?: true,
            aiPersonalizationAllowed = prefs[Keys.AI_PERSONALIZATION] ?: true,
            reduceAnimations = prefs[Keys.REDUCE_ANIMATIONS] ?: false,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            themeMode = prefs[Keys.THEME_MODE] ?: "DARK",
            wakeTime = prefs[Keys.WAKE_TIME] ?: "07:00",
            sleepTime = prefs[Keys.SLEEP_TIME] ?: "23:00",
            dailyFocusTargetMinutes = prefs[Keys.FOCUS_TARGET] ?: 60,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            appLanguage = prefs[Keys.APP_LANGUAGE] ?: "en",
            morningBriefingEnabled = prefs[Keys.MORNING_BRIEFING] ?: true,
            dailyCalorieTarget = prefs[Keys.DAILY_CALORIE_TARGET] ?: 2200,
            dailyProteinTargetGrams = prefs[Keys.DAILY_PROTEIN_TARGET] ?: 120,
            dailyCarbsTargetGrams = prefs[Keys.DAILY_CARBS_TARGET] ?: 250,
            dailyFatTargetGrams = prefs[Keys.DAILY_FAT_TARGET] ?: 70
        )
    }

    suspend fun setDailyMotivation(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DAILY_MOTIVATION] = enabled }
    }

    suspend fun setTaskReminders(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TASK_REMINDERS] = enabled }
    }

    suspend fun setHabitReminders(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HABIT_REMINDERS] = enabled }
    }

    suspend fun setFocusNotifications(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FOCUS_NOTIFICATIONS] = enabled }
    }

    suspend fun setAiPersonalization(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AI_PERSONALIZATION] = enabled }
    }

    suspend fun setReduceAnimations(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REDUCE_ANIMATIONS] = enabled }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setAppLanguage(languageCode: String) {
        val safeCode = when (languageCode) {
            "ne", "ne_rom" -> languageCode
            else -> "en"
        }
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = safeCode }
    }

    suspend fun setMorningBriefingEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MORNING_BRIEFING] = enabled }
    }

    suspend fun updateNutritionTargets(calories: Int, protein: Int, carbs: Int, fat: Int) {
        context.dataStore.edit {
            it[Keys.DAILY_CALORIE_TARGET] = calories.coerceIn(1000, 6000)
            it[Keys.DAILY_PROTEIN_TARGET] = protein.coerceIn(30, 350)
            it[Keys.DAILY_CARBS_TARGET] = carbs.coerceIn(40, 700)
            it[Keys.DAILY_FAT_TARGET] = fat.coerceIn(20, 250)
        }
    }

    suspend fun updateSchedule(wake: String, sleep: String, focusTarget: Int) {
        context.dataStore.edit {
            it[Keys.WAKE_TIME] = wake
            it[Keys.SLEEP_TIME] = sleep
            it[Keys.FOCUS_TARGET] = focusTarget
        }
    }
}
