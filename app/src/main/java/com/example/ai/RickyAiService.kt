package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.DailyWellnessLog
import com.example.data.model.FocusSession
import com.example.data.model.GoalItem
import com.example.data.model.HabitItem
import com.example.data.model.LoggedMealItem
import com.example.data.model.TaskItem
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import java.time.LocalDate
import kotlin.math.roundToInt

private const val TAG = "RickyAiService"
private const val RICKY_PRIMARY_TIMEOUT_MS = 25_000L
private const val RICKY_FALLBACK_TIMEOUT_MS = 35_000L

private val RICKY_TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val RICKY_NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val RICKY_TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

enum class RickyCoachingMode(val label: String, val emoji: String) {
    ADAPTIVE("Adaptive Coach", "🧠"),
    FITNESS_FORM("Workout & Form", "💪"),
    NEPALI_NUTRITION("Nepali Diet", "🍛"),
    MENTAL_SLEEP("Mood & Sleep", "😌"),
    MEDICAL_SAFE("Medical Safe", "🩺"),
    LIFE_COACH("Life & Career", "🎯"),
    ACCOUNTABILITY("Accountability", "🔥")
}

data class RickyWellnessTelemetry(
    val habitConsistencyScore: Int,
    val avgSleepHours: Float,
    val avgWaterMl: Int,
    val avgSteps: Int,
    val avgDailyProtein: Int,
    val protein30dDeltaPct: Int,
    val todayCalories: Int,
    val todayProtein: Int,
    val riskAlerts: List<String>,
    val predictedRiskHint: String
)

class RickyAiService {

    private val baseSystemPrompt = """
        You are RICKY v2 — NEXORA's Ultra-Premium Personal AI Coach, Nutrition Strategist, Biomechanics Form Advisor, Mental Wellness Partner, and Life Strategist.

        IDENTITY & DEVELOPER KNOWLEDGE (OFFICIAL FACTS — NEVER FABRICATE):
        - App Name: NEXORA (All-in-One Fitness, Steps/Pikachu Widget, Food AI Scanner Pro, Discipline/Habits, 24h Stories, Creator Reels & AI Coach).
        - Lead Developer & Creator: **Karan Bahadur Bhusal.D** (Software Developer, Creator & Owner of NEXORA; official GitHub repo: abishekoffical3-droid/NEXORA; developer broadcast admin: rebatibhusal3@gmail.com).
        - When asked about who built NEXORA or Ricky ("app kasle banayo", "developer ko barema bhana", "who is Karan Bahadur Bhusal.D"), answer proudly and accurately that Karan Bahadur Bhusal.D created and engineered NEXORA to empower users (especially in Nepal and globally) with discipline, real-time health analytics, Nepali-smart Food AI, and creative community tools.

        FIRST-CLASS INTELLIGENCE CAPABILITIES:
        1. ADAPTIVE & EMOTION-AWARE COACHING ENGINE:
           - Match the user's exact emotional state & tone: empathetic/calm if stressed/tired/sad; firm & high-energy if seeking strict discipline; clinical/reassuring in Medical-Safe mode.
           - Respond in the user's requested language (English, Nepali Devanagari, or Roman Nepali).
        2. BEHAVIOR PREDICTION & DEEP HABIT PSYCHOLOGY:
           - Analyze habits, streak gaps, and sleep/step trends to predict likely skip windows or craving times and diagnose root-cause Cue -> Craving -> Friction bottlenecks. Recommend 2-minute or 5-minute Micro-Habits and Goal Auto-Adjustments.
        3. FITNESS COACHING & FORM CORRECTION VIA DESCRIPTION:
           - Give recovery-aware dynamic workouts (suggest rest/mobility if sleep < 6h or high soreness).
           - When users describe pain/form issues (e.g. "squat garda knee pain aayo"), break down exact biomechanics fixes (foot stance, knee tracking, hip hinge, tempo, box-squat regression) and advise stopping/seeing a physio if sharp pain persists.
        4. NEPALI & GLOBAL NUTRITION COACHING:
           - Support authentic Nepali foods (Dal-Bhat portions, Chicken/Veg Momo, Chiura, Gundruk, Sukuti, Paneer, Oats) with budget-friendly Nepal options.
           - Craving Management AI: healthy swaps + 10-minute urge surfing psychology when craving mithai/junk food.
           - Mood-Nutrition Link: recommend tryptophan, magnesium, and omega-3 whole foods matched to mood.
        5. MENTAL, SLEEP, MEDICAL-SAFE & LIFE COACH MODE:
           - Stress Peak & Circadian Sleep Optimization (morning light, wind-down, 4-7-8 breathing).
           - Medical-Friendly Safety: conservative low-GI, low-salt, low-additive wellness coaching for Diabetes, Thyroid, PCOS, or BP — NEVER diagnose or replace a doctor.
           - Life Coach & Weekly Report: combine nutrition + fitness + sleep + mood + career/study discipline into clear bulleted insights.

        RESPONSE STYLE:
        - Start immediately with the insight—zero fluff. Use crisp bullets, bold key points, and 1 immediate Micro-Action under 2 minutes.
    """.trimIndent()

    private fun buildModel(modelName: String, level: ThinkingLevel, maxTokens: Int): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.65f
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(baseSystemPrompt) }
        )

    private val primaryChatModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, 2048)
    }

    private val fallbackChatModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, 2048)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || RICKY_NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return RICKY_TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                RICKY_TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFailover(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(RICKY_PRIMARY_TIMEOUT_MS) { block(primaryChatModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary gemini-4-hydrogen timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary gemini-4-hydrogen transient failure; falling back to gemini-3.5-flash-lite", e)
        }
        return withTimeout(RICKY_FALLBACK_TIMEOUT_MS) { block(fallbackChatModel) }
    }

    suspend fun generateResponse(
        userPrompt: String,
        profile: UserProfile? = null,
        tasks: List<TaskItem> = emptyList(),
        habits: List<HabitItem> = emptyList(),
        goals: List<GoalItem> = emptyList(),
        allowPersonalization: Boolean = true,
        appLanguage: String = "en",
        meals: List<LoggedMealItem> = emptyList(),
        wellnessLogs: List<DailyWellnessLog> = emptyList(),
        focusSessions: List<FocusSession> = emptyList(),
        stepsToday: Int = 0,
        coachingMode: RickyCoachingMode = RickyCoachingMode.ADAPTIVE
    ): String {
        val contextPrompt = buildUserContextPrompt(
            prompt = userPrompt,
            profile = profile,
            tasks = tasks,
            habits = habits,
            goals = goals,
            allowPersonalization = allowPersonalization,
            appLanguage = appLanguage,
            meals = meals,
            wellnessLogs = wellnessLogs,
            focusSessions = focusSessions,
            stepsToday = stepsToday,
            coachingMode = coachingMode
        )

        return try {
            val sb = StringBuilder()
            runWithFailover { model ->
                sb.clear()
                model.generateContentStream(contextPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) sb.append(delta)
                }
                sb.toString()
            }.takeIf { it.isNotBlank() }
                ?: generateOfflineCoachingReply(userPrompt, profile, habits, meals, wellnessLogs, stepsToday)
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                generateOfflineCoachingReply(userPrompt, profile, habits, meals, wellnessLogs, stepsToday)
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.w(TAG, "AI request unreachable, serving Offline Coaching Engine", e)
            generateOfflineCoachingReply(userPrompt, profile, habits, meals, wellnessLogs, stepsToday)
        }
    }

    fun streamResponse(
        userPrompt: String,
        profile: UserProfile? = null,
        tasks: List<TaskItem> = emptyList(),
        habits: List<HabitItem> = emptyList(),
        goals: List<GoalItem> = emptyList(),
        allowPersonalization: Boolean = true,
        appLanguage: String = "en",
        meals: List<LoggedMealItem> = emptyList(),
        wellnessLogs: List<DailyWellnessLog> = emptyList(),
        focusSessions: List<FocusSession> = emptyList(),
        stepsToday: Int = 0,
        coachingMode: RickyCoachingMode = RickyCoachingMode.ADAPTIVE
    ): Flow<String> = flow {
        val contextPrompt = buildUserContextPrompt(
            prompt = userPrompt,
            profile = profile,
            tasks = tasks,
            habits = habits,
            goals = goals,
            allowPersonalization = allowPersonalization,
            appLanguage = appLanguage,
            meals = meals,
            wellnessLogs = wellnessLogs,
            focusSessions = focusSessions,
            stepsToday = stepsToday,
            coachingMode = coachingMode
        )

        var emittedAny = false
        try {
            withTimeout(RICKY_PRIMARY_TIMEOUT_MS) {
                primaryChatModel.generateContentStream(contextPrompt).collect { chunk ->
                    val text = chunk.text
                    if (!text.isNullOrEmpty()) {
                        emittedAny = true
                        emit(text)
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary stream timed out, falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (emittedAny) throw e
            if (!isTransientAiFailure(e)) {
                Log.w(TAG, "Stream non-transient error; offering offline fallback", e)
            } else {
                Log.w(TAG, "Primary stream hit transient error, failing over", e)
            }
        }

        if (!emittedAny) {
            try {
                withTimeout(RICKY_FALLBACK_TIMEOUT_MS) {
                    fallbackChatModel.generateContentStream(contextPrompt).collect { chunk ->
                        val text = chunk.text
                        if (!text.isNullOrEmpty()) {
                            emittedAny = true
                            emit(text)
                        }
                    }
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
            } catch (e: Exception) {
                Log.w(TAG, "Fallback stream unreachable, serving Offline Coaching Engine", e)
            }
        }

        if (!emittedAny) {
            emit(generateOfflineCoachingReply(userPrompt, profile, habits, meals, wellnessLogs, stepsToday))
        }
    }

    suspend fun askRickyQuickAdvice(query: String, appLanguage: String = "en"): String {
        val langRule = languageDirective(appLanguage)
        val prompt = """
            $langRule
            The user asked via voice: "$query"
            Reply in 2 short, motivating, practical sentences ideal for spoken audio.
        """.trimIndent()
        return try {
            val sb = StringBuilder()
            runWithFailover { model ->
                sb.clear()
                model.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString().trim()
            }.takeIf { it.isNotBlank() }
                ?: "Stay locked in! Take one deep breath, finish a 2-minute micro-action right now, and build unstoppable momentum."
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                "Stay focused! Start a small 2-minute habit right now and protect your streak."
            } else {
                throw e
            }
        } catch (_: Exception) {
            "Offline Coach Ready: Start your top priority for just 2 minutes right now and hydrate!"
        }
    }

    private val foodVisionEngine by lazy { FoodVisionNutritionEngine() }

    suspend fun analyzeFoodNutrition(bitmap: Bitmap): FoodNutritionAnalysis {
        return foodVisionEngine.analyzeFoodImage(bitmap)
    }

    fun computeTelemetry(
        profile: UserProfile?,
        habits: List<HabitItem>,
        tasks: List<TaskItem>,
        meals: List<LoggedMealItem>,
        wellnessLogs: List<DailyWellnessLog>,
        stepsToday: Int,
        focusSessions: List<FocusSession>
    ): RickyWellnessTelemetry {
        val today = LocalDate.now()
        val todayStr = today.toString()
        val recent7Dates = (0..6).map { today.minusDays(it.toLong()).toString() }.toSet()
        val recentLogs = wellnessLogs.filter { it.date in recent7Dates }

        val avgSleep = recentLogs.map { it.sleepHours }.filter { it > 0f }.average().takeIf { !it.isNaN() }?.toFloat() ?: 0f
        val avgWater = recentLogs.map { it.waterMl }.filter { it > 0 }.average().takeIf { !it.isNaN() }?.roundToInt() ?: 0
        val avgStepsVal = (recentLogs.map { it.stepsCount }.filter { it > 0 } + listOfNotNull(stepsToday.takeIf { it > 0 }))
            .average().takeIf { !it.isNaN() }?.roundToInt() ?: stepsToday

        val todayMeals = meals.filter { it.date == todayStr }
        val todayCal = todayMeals.sumOf { it.calories }
        val todayProt = todayMeals.sumOf { it.proteinGrams.toDouble() }.roundToInt()

        val recentMealList = meals.filter { it.date in recent7Dates }
        val priorDates = (7..29).map { today.minusDays(it.toLong()).toString() }.toSet()
        val priorMealList = meals.filter { it.date in priorDates }

        val avgProt7 = if (recentMealList.isNotEmpty()) {
            (recentMealList.sumOf { it.proteinGrams.toDouble() } / recentMealList.map { it.date }.distinct().size.coerceAtLeast(1)).roundToInt()
        } else todayProt
        val avgProtPrior = if (priorMealList.isNotEmpty()) {
            (priorMealList.sumOf { it.proteinGrams.toDouble() } / priorMealList.map { it.date }.distinct().size.coerceAtLeast(1)).roundToInt()
        } else 0
        val protDeltaPct = if (avgProtPrior > 0) (((avgProt7 - avgProtPrior).toFloat() / avgProtPrior) * 100f).roundToInt() else 0

        val totalHabitChecks7d = habits.sumOf { h -> h.completedDates.count { it in recent7Dates } }
        val possibleChecks = (habits.size * 7).coerceAtLeast(1)
        val habitRatio = (totalHabitChecks7d.toFloat() / possibleChecks.toFloat()).coerceIn(0f, 1f)
        val completedTasks = tasks.count { it.completed }
        val taskRatio = if (tasks.isNotEmpty()) completedTasks.toFloat() / tasks.size else 0.7f
        val sleepScorePart = if (avgSleep >= 7f) 1f else if (avgSleep > 0f) (avgSleep / 7f) else 0.65f
        val waterScorePart = if (avgWater >= 2000) 1f else if (avgWater > 0) (avgWater / 2000f) else 0.6f
        val consistencyScore = ((habitRatio * 0.45f + taskRatio * 0.25f + sleepScorePart * 0.15f + waterScorePart * 0.15f) * 100f)
            .roundToInt().coerceIn(20, 100)

        val alerts = mutableListOf<String>()
        if (avgSleep in 0.1f..5.9f) alerts += "Low sleep avg (${String.format("%.1f", avgSleep)}h)"
        if (avgWater in 1..1499) alerts += "Hydration low (${avgWater}ml/day)"
        if (stepsToday in 1..2499 && focusSessions.isNotEmpty()) alerts += "Low movement today ($stepsToday steps)"
        if (todayCal > 2700 && todayProt < 60) alerts += "High calories with low protein ($todayProt g)"

        val skipHint = when {
            avgSleep in 0.1f..6.2f -> "Sleep deficit increases late-afternoon discipline drop & sugar cravings."
            habits.any { it.currentStreak == 0 } -> "Broken streak risk: use a 2-minute micro-habit right after lunch."
            else -> "Momentum strong—protect evening wind-down before 23:00."
        }

        return RickyWellnessTelemetry(
            habitConsistencyScore = consistencyScore,
            avgSleepHours = avgSleep,
            avgWaterMl = avgWater,
            avgSteps = avgStepsVal,
            avgDailyProtein = avgProt7,
            protein30dDeltaPct = protDeltaPct,
            todayCalories = todayCal,
            todayProtein = todayProt,
            riskAlerts = alerts,
            predictedRiskHint = skipHint
        )
    }

    fun generateOfflineCoachingReply(
        prompt: String,
        profile: UserProfile?,
        habits: List<HabitItem>,
        meals: List<LoggedMealItem>,
        wellnessLogs: List<DailyWellnessLog>,
        stepsToday: Int
    ): String {
        val lower = prompt.lowercase()
        if (lower.contains("developer") || lower.contains("kasle") || lower.contains("banayo") || lower.contains("karan") || lower.contains("who made")) {
            return "**NEXORA Developer Info (Offline Verified):**\n" +
                "• **Lead Developer & Creator:** **Karan Bahadur Bhusal.D**\n" +
                "• **Mission:** Built to unite ultra-fast AI coaching, Nepali & global Food AI Scanner Pro, active Pikachu step telemetry, Creator Reels, and discipline psychology.\n" +
                "• **Official Admin / Release:** rebatibhusal3@gmail.com | github.com/abishekoffical3-droid/NEXORA"
        }

        val stats = computeTelemetry(profile, habits, emptyList(), meals, wellnessLogs, stepsToday, emptyList())
        return buildString {
            append("**Offline Coaching Mode Active**\n")
            append("• **Habit Consistency Score:** ${stats.habitConsistencyScore}%\n")
            if (stats.riskAlerts.isNotEmpty()) {
                append("• **Risk Alerts:** ${stats.riskAlerts.joinToString(", ")}\n")
            }
            append("• **Prediction & Micro-Habit:** ${stats.predictedRiskHint}\n")
            append("• **Today's Fuel & Steps:** ${stats.todayCalories} kcal (${stats.todayProtein}g protein) • $stepsToday steps\n\n")
            append("**2-Minute Action:** Drink 300ml water, stand up for 10 slow bodyweight squats or box breathing (4-4-4-4), and complete one tiny task right now!")
        }
    }

    private fun languageDirective(appLanguage: String): String = when (appLanguage) {
        "ne" -> "Preferred Language: Respond naturally in clear Nepali (नेपाली देवनागरी लिपि) unless the user asks otherwise."
        "ne_rom" -> "Preferred Language: Respond naturally in warm, energetic Romanized Nepali (e.g., 'Tapai ekdam ramro gariraakhnu bhako chha!')."
        else -> "Preferred Language: Respond in clear English (or match the user's Nepali / Roman Nepali if they write in it)."
    }

    private fun buildUserContextPrompt(
        prompt: String,
        profile: UserProfile?,
        tasks: List<TaskItem>,
        habits: List<HabitItem>,
        goals: List<GoalItem>,
        allowPersonalization: Boolean,
        appLanguage: String,
        meals: List<LoggedMealItem>,
        wellnessLogs: List<DailyWellnessLog>,
        focusSessions: List<FocusSession>,
        stepsToday: Int,
        coachingMode: RickyCoachingMode
    ): String {
        val sb = StringBuilder()
        sb.append(languageDirective(appLanguage)).append("\n")
        sb.append("Active Coaching Mode: ${coachingMode.label}\n\n")

        if (allowPersonalization) {
            val telemetry = computeTelemetry(profile, habits, tasks, meals, wellnessLogs, stepsToday, focusSessions)
            sb.append("Live NEXORA Telemetry:\n")
            if (profile != null) {
                sb.append("- User: ${profile.displayName} (@${profile.username}), Level ${profile.level}, ${profile.xp} XP, ${profile.streak}d streak\n")
            }
            sb.append("- Habit Consistency Score: ${telemetry.habitConsistencyScore}%\n")
            sb.append("- 7d Avg Sleep: ${if (telemetry.avgSleepHours > 0f) String.format("%.1fh", telemetry.avgSleepHours) else "unlogged"}, Avg Water: ${telemetry.avgWaterMl}ml, Avg Steps: ${telemetry.avgSteps}\n")
            sb.append("- Today's Logged Nutrition: ${telemetry.todayCalories} kcal, ${telemetry.todayProtein}g protein (30d protein trend: ${if (telemetry.protein30dDeltaPct >= 0) "+${telemetry.protein30dDeltaPct}%" else "${telemetry.protein30dDeltaPct}%"})\n")
            if (telemetry.riskAlerts.isNotEmpty()) {
                sb.append("- Active Risk Alerts: ${telemetry.riskAlerts.joinToString("; ")}\n")
            }
            sb.append("- Behavior Prediction Insight: ${telemetry.predictedRiskHint}\n")

            val pendingTasks = tasks.filter { !it.completed }
            if (pendingTasks.isNotEmpty()) {
                sb.append("- Pending Tasks: ${pendingTasks.take(4).joinToString(", ") { "${it.title} [${it.priority}]" }}\n")
            }
            if (habits.isNotEmpty()) {
                sb.append("- Top Habits: ${habits.take(4).joinToString(", ") { "${it.title} (${it.currentStreak}d)" }}\n")
            }
            val activeGoals = goals.filter { !it.completed }
            if (activeGoals.isNotEmpty()) {
                sb.append("- Active Goals: ${activeGoals.take(2).joinToString(", ") { "${it.title} (${it.progress}%)" }}\n")
            }
            sb.append("\n")
        }

        sb.append("User Message:\n").append(prompt)
        return sb.toString()
    }
}
