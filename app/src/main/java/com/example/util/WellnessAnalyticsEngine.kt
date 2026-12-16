package com.example.util

import com.example.data.model.DailyWellnessLog
import com.example.data.model.HabitItem
import com.example.data.model.LoggedMealItem
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

data class DailyWellnessPoint(
    val date: String,
    val dayLabel: String,
    val sleepHours: Float,
    val waterMl: Int,
    val moodScore: Int, // 1=Tired, 2=Neutral/Calm, 3=Happy, 4=Energetic
    val moodEmoji: String,
    val habitsCompleted: Int,
    val caloriesConsumed: Int,
    val steps: Int
)

data class AnalyticsInsight(
    val title: String,
    val detail: String,
    val impactBadge: String,
    val isPositive: Boolean
)

data class WellnessAnalyticsSummary(
    val points: List<DailyWellnessPoint>,
    val avgSleepHours: Float,
    val avgWaterMl: Int,
    val avgCalories: Int,
    val avgMoodScore: Float,
    val bestWeekdayLabel: String,
    val insights: List<AnalyticsInsight>
)

object WellnessAnalyticsEngine {

    fun moodLabelToScore(label: String): Int {
        return when (label.trim().lowercase()) {
            "energetic" -> 4
            "happy" -> 3
            "calm" -> 3
            "tired", "stressed", "low" -> 1
            else -> 2
        }
    }

    fun analyzeLast7Days(
        wellnessLogs: List<DailyWellnessLog>,
        habits: List<HabitItem>,
        meals: List<LoggedMealItem>,
        weeklyStepHistory: List<Pair<String, Int>> = emptyList(),
        todayDate: LocalDate = LocalDate.now()
    ): WellnessAnalyticsSummary {
        val logByDate = wellnessLogs.associateBy { it.date }
        val mealsByDate = meals.groupBy { it.date }
        val stepByDayShort = weeklyStepHistory.toMap()

        val points = (6 downTo 0).map { daysAgo ->
            val d = todayDate.minusDays(daysAgo.toLong())
            val dStr = d.toString()
            val shortDay = d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
            val log = logByDate[dStr]

            val habitsDoneThatDay = habits.count { it.completedDates.contains(dStr) }
            val dayMealCals = mealsByDate[dStr]?.sumOf { it.calories } ?: (log?.caloriesConsumed ?: 0)
            val stepsForDay = log?.stepsCount?.takeIf { it > 0 }
                ?: stepByDayShort[d.dayOfWeek.name.take(3)]
                ?: 0

            DailyWellnessPoint(
                date = dStr,
                dayLabel = shortDay,
                sleepHours = log?.sleepHours ?: 0f,
                waterMl = log?.waterMl ?: 0,
                moodScore = if (log != null) moodLabelToScore(log.moodLabel) else 0,
                moodEmoji = log?.moodEmoji?.ifBlank { "➖" } ?: "➖",
                habitsCompleted = habitsDoneThatDay,
                caloriesConsumed = dayMealCals,
                steps = stepsForDay
            )
        }

        val sleepSamples = points.filter { it.sleepHours > 0f }
        val waterSamples = points.filter { it.waterMl > 0 }
        val calorieSamples = points.filter { it.caloriesConsumed > 0 }
        val moodSamples = points.filter { it.moodScore > 0 }

        val avgSleep = if (sleepSamples.isNotEmpty()) {
            ((sleepSamples.map { it.sleepHours }.average() * 10.0).roundToInt() / 10.0).toFloat()
        } else 0f
        val avgWater = if (waterSamples.isNotEmpty()) waterSamples.map { it.waterMl }.average().roundToInt() else 0
        val avgCals = if (calorieSamples.isNotEmpty()) calorieSamples.map { it.caloriesConsumed }.average().roundToInt() else 0
        val avgMood = if (moodSamples.isNotEmpty()) {
            ((moodSamples.map { it.moodScore }.average() * 10.0).roundToInt() / 10.0).toFloat()
        } else 0f

        val bestDay = points.maxByOrNull { it.habitsCompleted * 100 + it.steps / 500 }?.dayLabel ?: "--"
        val insights = mutableListOf<AnalyticsInsight>()

        // 1. Sleep >= 7h vs < 7h habit completion correlation
        val goodSleepDays = sleepSamples.filter { it.sleepHours >= 7f }
        val shortSleepDays = sleepSamples.filter { it.sleepHours < 7f }
        if (goodSleepDays.isNotEmpty() && shortSleepDays.isNotEmpty()) {
            val goodAvgHabits = goodSleepDays.map { it.habitsCompleted }.average()
            val shortAvgHabits = shortSleepDays.map { it.habitsCompleted }.average()
            val diffPct = if (shortAvgHabits > 0.0) {
                (((goodAvgHabits - shortAvgHabits) / shortAvgHabits) * 100.0).roundToInt()
            } else if (goodAvgHabits > 0.0) 100 else 0
            insights.add(
                AnalyticsInsight(
                    title = "Sleep -> Habit Consistency",
                    detail = "On days with 7h+ sleep, you complete ${String.format(Locale.US, "%.1f", goodAvgHabits)} habits/day vs ${String.format(Locale.US, "%.1f", shortAvgHabits)} on shorter nights.",
                    impactBadge = if (diffPct >= 0) "+$diffPct% boost" else "$diffPct% dip",
                    isPositive = diffPct >= 0
                )
            )
        }

        // 2. Hydration >= 2000ml vs Mood correlation
        val hydratedDays = points.filter { it.waterMl >= 2000 && it.moodScore > 0 }
        val dryDays = points.filter { it.waterMl in 1..1999 && it.moodScore > 0 }
        if (hydratedDays.isNotEmpty() && dryDays.isNotEmpty()) {
            val highMoodRateHydrated = (hydratedDays.count { it.moodScore >= 3 } * 100f / hydratedDays.size).roundToInt()
            val highMoodRateDry = (dryDays.count { it.moodScore >= 3 } * 100f / dryDays.size).roundToInt()
            insights.add(
                AnalyticsInsight(
                    title = "Hydration -> Mood Energy",
                    detail = "Positive/energetic mood occurred on $highMoodRateHydrated% of days >= 2L water vs $highMoodRateDry% below 2L.",
                    impactBadge = "${highMoodRateHydrated - highMoodRateDry}% delta",
                    isPositive = highMoodRateHydrated >= highMoodRateDry
                )
            )
        }

        // 3. Peak Performance Weekday insight
        val activeHabitDays = points.filter { it.habitsCompleted > 0 || it.steps >= 3000 }
        if (activeHabitDays.isNotEmpty()) {
            val peakDay = activeHabitDays.maxByOrNull { it.habitsCompleted * 1000 + it.steps }
            if (peakDay != null) {
                insights.add(
                    AnalyticsInsight(
                        title = "Peak Discipline Window",
                        detail = "${peakDay.dayLabel} was your strongest day this week (${peakDay.habitsCompleted} habits, ${peakDay.steps} steps).",
                        impactBadge = peakDay.dayLabel,
                        isPositive = true
                    )
                )
            }
        }

        if (insights.isEmpty()) {
            insights.add(
                AnalyticsInsight(
                    title = "Building Baseline Data",
                    detail = "Log sleep, hydration & mood in Advanced Hub across 3+ days to unlock personalized sleep-habit & mood-water pattern insights.",
                    impactBadge = "${sleepSamples.size}/3 days logged",
                    isPositive = true
                )
            )
        }

        return WellnessAnalyticsSummary(
            points = points,
            avgSleepHours = avgSleep,
            avgWaterMl = avgWater,
            avgCalories = avgCals,
            avgMoodScore = avgMood,
            bestWeekdayLabel = bestDay,
            insights = insights
        )
    }
}
