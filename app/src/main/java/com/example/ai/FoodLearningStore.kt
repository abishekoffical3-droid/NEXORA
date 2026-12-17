package com.example.ai

import android.content.Context
import com.example.data.model.LoggedMealItem
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Continuous learning & duplicate protection store for NEXORA Food AI Scanner.
 * Learns when users correct portion weights or macros for any detected food,
 * automatically improving accuracy on repeat scans without external APIs.
 */
class FoodLearningStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "nexora_food_learning_prefs",
        Context.MODE_PRIVATE
    )

    private fun normalizeKey(name: String): String =
        name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")

    fun recordUserCorrection(originalName: String, correctedItem: DetectedFoodItem) {
        val keys = setOf(normalizeKey(originalName), normalizeKey(correctedItem.name))
            .filter { it.isNotBlank() }
        if (keys.isEmpty()) return

        val grams = correctedItem.estimatedGrams.coerceAtLeast(1f)
        val factorTo100 = 100f / grams
        val payload = JSONObject().apply {
            put("preferredName", correctedItem.name.trim())
            put("preferredGrams", grams.toDouble())
            put("kcalPer100g", (correctedItem.caloriesKcal * factorTo100).toDouble())
            put("pPer100g", (correctedItem.proteinGrams * factorTo100).toDouble())
            put("cPer100g", (correctedItem.carbsGrams * factorTo100).toDouble())
            put("fPer100g", (correctedItem.fatGrams * factorTo100).toDouble())
            put("prepState", correctedItem.preparationState.name)
            put("updatedAt", System.currentTimeMillis())
        }.toString()

        prefs.edit().apply {
            keys.forEach { k -> putString("item_$k", payload) }
        }.apply()
    }

    fun applyLearnedCorrections(
        analysis: FoodNutritionAnalysis,
        goalProfile: NutritionGoalProfile = NutritionGoalProfile.BALANCED
    ): FoodNutritionAnalysis {
        if (!analysis.foodDetected || analysis.items.isEmpty()) return analysis

        var anyApplied = false
        val updatedItems = analysis.items.map { item ->
            val rawJson = prefs.getString("item_${normalizeKey(item.name)}", null)
            if (rawJson.isNullOrBlank()) {
                item
            } else {
                try {
                    val obj = JSONObject(rawJson)
                    val prefGrams = obj.optDouble("preferredGrams", item.estimatedGrams.toDouble()).toFloat().coerceAtLeast(1f)
                    val ratio = prefGrams / 100f
                    val kcal = (obj.optDouble("kcalPer100g", 0.0) * ratio).roundToInt()
                    val p = FoodNutritionCalculator.round1((obj.optDouble("pPer100g", 0.0) * ratio).toFloat())
                    val c = FoodNutritionCalculator.round1((obj.optDouble("cPer100g", 0.0) * ratio).toFloat())
                    val f = FoodNutritionCalculator.round1((obj.optDouble("fPer100g", 0.0) * ratio).toFloat())
                    val prefState = PreparationState.fromString(obj.optString("prepState", item.preparationState.name))
                    if (kcal > 0) {
                        anyApplied = true
                        item.copy(
                            name = obj.optString("preferredName", item.name).ifBlank { item.name },
                            estimatedGrams = FoodNutritionCalculator.round1(prefGrams),
                            caloriesKcal = kcal,
                            proteinGrams = p,
                            carbsGrams = c,
                            fatGrams = f,
                            preparationState = prefState,
                            preparationMethod = prefState.label,
                            referenceSource = "Learned User Accuracy"
                        )
                    } else item
                } catch (_: Exception) {
                    item
                }
            }
        }

        return if (anyApplied) {
            FoodNutritionCalculator.recalculateMealAnalysis(analysis, updatedItems, goalProfile)
                .copy(autoCorrectionApplied = true)
        } else {
            analysis
        }
    }

    /**
     * Checks whether an identical or near-identical meal was already logged today within ~3 hours,
     * so the user can merge or avoid accidental double logging.
     */
    fun findPotentialDuplicateMeal(
        candidate: FoodNutritionAnalysis,
        loggedMeals: List<LoggedMealItem>
    ): LoggedMealItem? {
        val today = LocalDate.now().toString()
        val nowMs = System.currentTimeMillis()
        val threeHoursMs = 3L * 60L * 60L * 1000L
        val candidateKey = normalizeKey(candidate.foodName)

        return loggedMeals.firstOrNull { meal ->
            if (meal.date != today) return@firstOrNull false
            val mealMs = meal.createdAt?.toDate()?.time ?: 0L
            val recentEnough = mealMs == 0L || (nowMs - mealMs) <= threeHoursMs
            if (!recentEnough) return@firstOrNull false

            val existingKey = normalizeKey(meal.foodName)
            val nameSimilar = existingKey == candidateKey ||
                (candidateKey.length >= 4 && existingKey.contains(candidateKey)) ||
                (existingKey.length >= 4 && candidateKey.contains(existingKey))
            val kcalClose = abs(meal.calories - candidate.calories) <= (candidate.calories * 0.25f).coerceAtLeast(60f)
            nameSimilar && kcalClose
        }
    }
}
