package com.example.ai

import com.example.data.model.LoggedMealItem
import com.example.data.repository.NexoraPreferences
import java.time.LocalDate
import kotlin.math.roundToInt

data class NutrientGapInsight(
    val title: String,
    val detail: String,
    val severity: String // "OK", "WARNING", "ALERT"
)

data class MoodFoodSuggestion(
    val moodLabel: String,
    val headline: String,
    val foods: List<String>,
    val whyItWorks: String
)

object FoodSafetyAndDietEngine {

    private val allergenKeywords: Map<String, List<String>> = mapOf(
        "Gluten" to listOf(
            "wheat", "gluten", "bread", "roti", "chapati", "paratha", "naan", "maida",
            "noodle", "wai wai", "ramen", "pasta", "momo", "samosa", "biscuit", "barley", "rye", "oats", "sel roti"
        ),
        "Dairy" to listOf(
            "milk", "dairy", "cheese", "paneer", "yogurt", "curd", "dahi", "butter",
            "ghee", "cream", "whey", "casein", "lactose", "lassi", "kheer", "chiya", "ice cream", "malai"
        ),
        "Nuts" to listOf(
            "almond", "peanut", "cashew", "walnut", "pistachio", "hazelnut", "pecan", "macadamia", "badam", "kaju", "nut"
        ),
        "Soy" to listOf(
            "soy", "soya", "tofu", "edamame", "tempeh", "miso", "tamari", "soybean", "bhatmas"
        ),
        "Sesame" to listOf(
            "sesame", "til", "tahini", "sesame oil"
        ),
        "Egg" to listOf(
            "egg", "eggs", "omelette", "omelet", "mayonnaise", "anda"
        ),
        "Fish / Shellfish" to listOf(
            "fish", "salmon", "tuna", "shrimp", "prawn", "crab", "lobster", "machha", "shellfish"
        )
    )

    private data class AdditiveRule(
        val code: String,
        val name: String,
        val riskLevel: String,
        val triggers: List<String>,
        val note: String
    )

    private val additiveRules = listOf(
        AdditiveRule(
            code = "E621",
            name = "Monosodium Glutamate (MSG)",
            riskLevel = "MEDIUM",
            triggers = listOf("e621", "msg", "monosodium glutamate", "flavor enhancer", "yeast extract", "disodium guanylate", "e635", "wai wai", "instant noodle"),
            note = "Can raise sodium load and trigger thirst/sensitivity in some people."
        ),
        AdditiveRule(
            code = "E102 / E110",
            name = "Artificial Food Dyes (Tartrazine / Sunset Yellow)",
            riskLevel = "HIGH",
            triggers = listOf("e102", "e110", "e129", "tartrazine", "allura red", "sunset yellow", "artificial color", "synthetic colour"),
            note = "Linked to sensitivity reactions and hyperactive triggers; avoid frequent intake."
        ),
        AdditiveRule(
            code = "E211",
            name = "Sodium Benzoate Preservative",
            riskLevel = "HIGH",
            triggers = listOf("e211", "sodium benzoate", "potassium sorbate", "e202", "e220", "preservative"),
            note = "Common bottled drink/sauce preservative; limit daily processed drinks."
        ),
        AdditiveRule(
            code = "E951 / E950",
            name = "Artificial Sweeteners (Aspartame / Acesulfame-K)",
            riskLevel = "MEDIUM",
            triggers = listOf("e951", "e950", "e955", "aspartame", "acesulfame", "sucralose", "diet soda"),
            note = "Zero-calorie sweetener; keep moderate for gut microbiome balance."
        ),
        AdditiveRule(
            code = "E319 / E320",
            name = "TBHQ / BHA Antioxidant",
            riskLevel = "HIGH",
            triggers = listOf("tbhq", "e319", "e320", "e321", "bha", "bht", "palm oil", "partially hydrogenated"),
            note = "Used in fried packaged snacks & instant noodles to extend shelf life."
        ),
        AdditiveRule(
            code = "E250",
            name = "Sodium Nitrite",
            riskLevel = "HIGH",
            triggers = listOf("e250", "sodium nitrite", "sausage", "bacon", "salami", "cured meat"),
            note = "Processed meat preservative; minimize weekly cured meat servings."
        ),
        AdditiveRule(
            code = "E471 / E415",
            name = "Emulsifier / Thickener",
            riskLevel = "LOW",
            triggers = listOf("e471", "e415", "xanthan gum", "guar gum", "lecithin", "emulsifier", "e322"),
            note = "Low-risk texture stabilizer used in sauces and packaged foods."
        )
    )

    fun detectAllergens(textCorpus: String): List<String> {
        val lower = textCorpus.lowercase()
        return allergenKeywords.entries.mapNotNull { (allergen, keywords) ->
            if (keywords.any { kw ->
                    Regex("\\b${Regex.escape(kw)}\\b").containsMatchIn(lower) ||
                        (kw.length >= 4 && lower.contains(kw))
                }
            ) allergen else null
        }
    }

    fun detectAdditives(textCorpus: String): List<AdditiveRiskInfo> {
        val lower = textCorpus.lowercase()
        return additiveRules.mapNotNull { rule ->
            val matched = rule.triggers.any { tr ->
                Regex("\\b${Regex.escape(tr)}\\b").containsMatchIn(lower) || lower.contains(tr)
            }
            if (matched) {
                AdditiveRiskInfo(
                    code = rule.code,
                    name = rule.name,
                    riskLevel = rule.riskLevel,
                    note = rule.note
                )
            } else null
        }
    }

    fun classifyNovaGroup(
        analysis: FoodNutritionAnalysis,
        textCorpus: String,
        explicitHint: Int? = null
    ): Int {
        if (explicitHint != null && explicitHint in 1..4) return explicitHint
        val lower = textCorpus.lowercase()
        val additives = detectAdditives(lower)
        val hasUltraKeywords = listOf(
            "instant noodle", "wai wai", "current noodle", "soda", "cola", "chips",
            "energy drink", "biscuit", "cookie", "ice cream", "candy", "chocolate bar",
            "packaged", "sausage", "mayonnaise", "ketchup", "corn syrup", "maltodextrin"
        ).any { lower.contains(it) }

        if (additives.any { it.riskLevel == "HIGH" || it.riskLevel == "MEDIUM" } || hasUltraKeywords || !analysis.detectedBarcode.isNullOrBlank() && analysis.addedSugarGrams > 8f) {
            return 4
        }
        val anyFriedOrProcessed = analysis.items.any {
            it.preparationState == PreparationState.FRIED ||
                it.category == FoodCategory.SAUCE_OIL ||
                it.name.lowercase().let { n -> n.contains("momo") || n.contains("bread") || n.contains("cheese") || n.contains("roti") || n.contains("curry") }
        }
        return when {
            anyFriedOrProcessed -> 3
            analysis.items.all { it.category == FoodCategory.SAUCE_OIL } -> 2
            else -> 1
        }
    }

    fun differentiateSugars(
        analysis: FoodNutritionAnalysis,
        textCorpus: String,
        addedHint: Float? = null,
        naturalHint: Float? = null
    ): Pair<Float, Float> {
        val total = analysis.sugarGrams.coerceAtLeast(0f)
        if (total <= 0f) return 0f to 0f
        if (addedHint != null && naturalHint != null && (addedHint + naturalHint) > 0f) {
            val scale = total / (addedHint + naturalHint)
            return FoodNutritionCalculator.round1((addedHint * scale).coerceIn(0f, total)) to
                FoodNutritionCalculator.round1((naturalHint * scale).coerceIn(0f, total))
        }

        val lower = textCorpus.lowercase()
        val naturalItemsSugar = analysis.items.sumOf { item ->
            when {
                item.category == FoodCategory.FRUIT || item.category == FoodCategory.VEGETABLE -> item.sugarGrams.toDouble()
                item.category == FoodCategory.DAIRY && !item.name.lowercase().let {
                    it.contains("sweet") || it.contains("ice") || it.contains("flavor") || it.contains("tea") || it.contains("chiya") || it.contains("lassi")
                } -> item.sugarGrams.toDouble()
                else -> 0.0
            }
        }.toFloat()

        val addedEstimate = when {
            naturalItemsSugar > 0f -> (total - naturalItemsSugar).coerceAtLeast(0f)
            lower.contains("soda") || lower.contains("candy") || lower.contains("cake") ||
                lower.contains("biscuit") || lower.contains("chiya") || lower.contains("sel roti") ||
                lower.contains("jalebi") || lower.contains("sauce") || lower.contains("ketchup") -> total
            else -> FoodNutritionCalculator.round1(total * 0.25f)
        }.coerceIn(0f, total)
        val naturalEstimate = FoodNutritionCalculator.round1((total - addedEstimate).coerceIn(0f, total))
        return FoodNutritionCalculator.round1(addedEstimate) to naturalEstimate
    }

    fun evaluateDietCompatibility(
        analysis: FoodNutritionAnalysis,
        allergens: List<String>,
        additives: List<AdditiveRiskInfo>,
        novaGroup: Int,
        addedSugar: Float,
        textCorpus: String
    ): Map<String, Boolean> {
        val lower = textCorpus.lowercase()
        val netCarbs = (analysis.carbsGrams - analysis.fiberGrams).coerceAtLeast(0f)
        val hasAnimalProduct = analysis.items.any {
            it.category == FoodCategory.MEAT_POULTRY_FISH ||
                it.category == FoodCategory.EGG ||
                it.category == FoodCategory.DAIRY
        } || allergens.contains("Dairy") || allergens.contains("Egg") || allergens.contains("Fish / Shellfish") ||
            lower.contains("chicken") || lower.contains("mutton") || lower.contains("buff") || lower.contains("meat") || lower.contains("ghee")

        val isHighSodiumProxy = lower.contains("noodle") || lower.contains("wai wai") ||
            lower.contains("sukuti") || lower.contains("pickle") || lower.contains("achar") ||
            lower.contains("chips") || lower.contains("soy sauce") || additives.any { it.code.contains("E621") }

        val isKeto = netCarbs <= 15f && addedSugar <= 3f
        val isVegan = !hasAnimalProduct
        val isDiabeticFriendly = addedSugar <= 5f && analysis.sugarGrams <= 14f &&
            (netCarbs <= 42f || analysis.fiberGrams >= 4f || analysis.proteinGrams >= 15f)
        val isThyroidPcosFriendly = novaGroup <= 3 && addedSugar <= 8f && !allergens.contains("Soy")
        val isLowSaltBpFriendly = !isHighSodiumProxy && novaGroup <= 3 && analysis.saturatedFatGrams <= 10f

        return mapOf(
            "Keto" to isKeto,
            "Vegan" to isVegan,
            "Diabetic" to isDiabeticFriendly,
            "Thyroid/PCOS" to isThyroidPcosFriendly,
            "Low-Salt/BP" to isLowSaltBpFriendly
        )
    }

    fun computeGoalScoreAndGrade(
        baseScore: Int,
        analysis: FoodNutritionAnalysis,
        novaGroup: Int,
        additives: List<AdditiveRiskInfo>,
        addedSugar: Float,
        goalProfile: NutritionGoalProfile,
        preserveBaseScore: Boolean
    ): Pair<Int, String> {
        val score = if (preserveBaseScore) {
            baseScore.coerceIn(0, 100)
        } else {
            var adjusted = baseScore.takeIf { it > 0 } ?: 76
            adjusted -= when (novaGroup) {
                4 -> 18
                3 -> 6
                else -> 0
            }
            adjusted -= additives.count { it.riskLevel == "HIGH" } * 8
            adjusted -= additives.count { it.riskLevel == "MEDIUM" } * 4

            when (goalProfile) {
                NutritionGoalProfile.BALANCED -> {
                    if (analysis.proteinGrams >= 18f) adjusted += 5
                    if (analysis.fiberGrams >= 5f) adjusted += 5
                    if (addedSugar > 15f) adjusted -= 10
                }
                NutritionGoalProfile.WEIGHT_LOSS -> {
                    if (analysis.proteinGrams >= 20f && analysis.calories <= 550) adjusted += 10
                    if (analysis.fiberGrams >= 6f) adjusted += 7
                    if (analysis.calories > 750 || analysis.fatsGrams > 32f) adjusted -= 12
                }
                NutritionGoalProfile.MUSCLE_GAIN -> {
                    if (analysis.proteinGrams >= 25f) adjusted += 14
                    else if (analysis.proteinGrams < 12f) adjusted -= 12
                }
                NutritionGoalProfile.DIABETIC -> {
                    if (addedSugar > 8f) adjusted -= 20
                    if (analysis.sugarGrams > 18f) adjusted -= 10
                    if (analysis.fiberGrams >= 5f) adjusted += 8
                }
                NutritionGoalProfile.THYROID_PCOS -> {
                    if (novaGroup == 1 || novaGroup == 2) adjusted += 8
                    if (addedSugar > 8f) adjusted -= 14
                }
                NutritionGoalProfile.HEART_BP -> {
                    if (analysis.saturatedFatGrams > 10f) adjusted -= 14
                    if (novaGroup >= 4) adjusted -= 12
                    if (analysis.fiberGrams >= 5f) adjusted += 6
                }
            }
            adjusted.coerceIn(15, 98)
        }

        val grade = when {
            score >= 82 -> "A"
            score >= 65 -> "B"
            score >= 45 -> "C"
            else -> "D"
        }
        return score to grade
    }

    fun enrichAnalysis(
        analysis: FoodNutritionAnalysis,
        ingredientsText: String = "",
        novaGroupHint: Int? = null,
        addedSugarHint: Float? = null,
        naturalSugarHint: Float? = null,
        goalProfile: NutritionGoalProfile = NutritionGoalProfile.BALANCED,
        preserveBaseScore: Boolean = false
    ): FoodNutritionAnalysis {
        if (!analysis.foodDetected || analysis.items.isEmpty()) return analysis

        val corpus = buildString {
            append(analysis.foodName).append(" ")
            append(analysis.summary).append(" ")
            append(ingredientsText).append(" ")
            analysis.items.forEach {
                append(it.name).append(" ").append(it.preparationMethod).append(" ")
            }
        }

        val allergens = detectAllergens(corpus)
        val additives = detectAdditives(corpus)
        val (addedSug, natSug) = differentiateSugars(analysis, corpus, addedSugarHint, naturalSugarHint)
        val preNova = analysis.copy(addedSugarGrams = addedSug, naturalSugarGrams = natSug)
        val nova = classifyNovaGroup(preNova, corpus, novaGroupHint)
        val dietMap = evaluateDietCompatibility(preNova, allergens, additives, nova, addedSug, corpus)
        val (score, grade) = computeGoalScoreAndGrade(
            baseScore = analysis.healthScore,
            analysis = preNova,
            novaGroup = nova,
            additives = additives,
            addedSugar = addedSug,
            goalProfile = goalProfile,
            preserveBaseScore = preserveBaseScore
        )

        return preNova.copy(
            allergens = allergens,
            additives = additives,
            novaGroup = nova,
            foodGrade = grade,
            dietCompatibility = dietMap,
            healthScore = score
        )
    }

    fun computeDailyNutrientGaps(
        loggedMeals: List<LoggedMealItem>,
        currentScan: FoodNutritionAnalysis?,
        preferences: NexoraPreferences
    ): List<NutrientGapInsight> {
        val today = LocalDate.now().toString()
        val todayMeals = loggedMeals.filter { it.date == today }
        val eatenCal = todayMeals.sumOf { it.calories } + (currentScan?.calories ?: 0)
        val eatenProtein = todayMeals.sumOf { it.proteinGrams.toDouble() }.toFloat() + (currentScan?.proteinGrams ?: 0f)
        val eatenCarbs = todayMeals.sumOf { it.carbsGrams.toDouble() }.toFloat() + (currentScan?.carbsGrams ?: 0f)
        val eatenFat = todayMeals.sumOf { it.fatsGrams.toDouble() }.toFloat() + (currentScan?.fatsGrams ?: 0f)

        val insights = mutableListOf<NutrientGapInsight>()
        val protRemaining = (preferences.dailyProteinTargetGrams - eatenProtein).roundToInt()
        when {
            protRemaining > 35 -> insights += NutrientGapInsight(
                title = "Aaja Protein ${protRemaining}g baki cha",
                detail = "Target ${preferences.dailyProteinTargetGrams}g pugna chicken, boiled eggs, paneer, or dal thapnus.",
                severity = "WARNING"
            )
            protRemaining <= 0 -> insights += NutrientGapInsight(
                title = "Protein goal achieved!",
                detail = "Total ${eatenProtein.roundToInt()}g protein reaches your ${preferences.dailyProteinTargetGrams}g target.",
                severity = "OK"
            )
        }

        val calRemaining = preferences.dailyCalorieTarget - eatenCal
        when {
            calRemaining < -150 -> insights += NutrientGapInsight(
                title = "Calorie surplus (+${-calRemaining} kcal)",
                detail = "Aaja target bhanda dherai energy bhayo — light soup/salad & evening walk recommend garinchha.",
                severity = "ALERT"
            )
            calRemaining in 1..450 -> insights += NutrientGapInsight(
                title = "Almost full daily budget ($calRemaining kcal left)",
                detail = "Keep your next snack light (cucumber, fruit, or green tea).",
                severity = "OK"
            )
        }

        val sugarToday = (currentScan?.addedSugarGrams ?: 0f)
        if (sugarToday >= 15f) {
            insights += NutrientGapInsight(
                title = "Added sugar high (${sugarToday.roundToInt()}g in this meal)",
                detail = "Pair with fiber/protein and drink 400ml water to steady blood sugar.",
                severity = "ALERT"
            )
        }

        if (eatenFat > preferences.dailyFatTargetGrams * 1.15f) {
            insights += NutrientGapInsight(
                title = "Fat intake elevated (${eatenFat.roundToInt()}g)",
                detail = "Avoid deep-fried snacks for the rest of today.",
                severity = "WARNING"
            )
        }

        if ((currentScan?.fiberGrams ?: 0f) < 3f && eatenCarbs > 120f) {
            insights += NutrientGapInsight(
                title = "Fiber dherai kam cha — gut absorption boost garnus",
                detail = "Add green saag, cucumber salad, or chia/flax seeds to slow glucose spikes.",
                severity = "WARNING"
            )
        }

        if (insights.isEmpty()) {
            insights += NutrientGapInsight(
                title = "Balanced daily trajectory",
                detail = "${eatenCal} / ${preferences.dailyCalorieTarget} kcal • P ${eatenProtein.roundToInt()}g • C ${eatenCarbs.roundToInt()}g • F ${eatenFat.roundToInt()}g",
                severity = "OK"
            )
        }
        return insights
    }

    fun suggestForMood(mood: String): MoodFoodSuggestion = when (mood) {
        "Low Mood" -> MoodFoodSuggestion(
            moodLabel = "Low Mood",
            headline = "Tryptophan & Omega-3 Serotonin Boost",
            foods = listOf("Walnuts + Banana + Plain Dahi", "2 Boiled Eggs on Whole Wheat Toast", "Warm Dal Bhat with Spinach Saag"),
            whyItWorks = "B6 + tryptophan + omega-3 fats naturally support serotonin and steady energy without sugar crashes."
        )
        "Stressed" -> MoodFoodSuggestion(
            moodLabel = "Stressed",
            headline = "Magnesium & L-Theanine Cortisol Calm",
            foods = listOf("Green Tea + Roasted Pumpkin Seeds", "Warm Turmeric Milk (Haldi Doodh)", "Steamed Broccoli, Avocado & Dal Bowl"),
            whyItWorks = "Magnesium & antioxidants relax nervous tension and stabilize cortisol spikes."
        )
        "Tired" -> MoodFoodSuggestion(
            moodLabel = "Tired",
            headline = "Iron + Slow-Release Complex Fuel",
            foods = listOf("Oats with Chia Seeds & Apple", "Black Beans / Rajma + Brown Rice", "Roasted Chana + Lemon Water"),
            whyItWorks = "High-fiber carbs + iron deliver steady ATP energy without post-lunch drowsiness."
        )
        "Craving Sweets" -> MoodFoodSuggestion(
            moodLabel = "Craving Sweets",
            headline = "Sweet Craving Swaps (Zero Sugar Crash)",
            foods = listOf("Dahi + Berries + Cinnamon", "1-2 Dates with Almond Butter", "Apple Slices + Peanut Butter"),
            whyItWorks = "Fiber + healthy fats satisfy sweet taste buds while cutting added sugar by ~80%."
        )
        else -> MoodFoodSuggestion(
            moodLabel = "Focused / Energetic",
            headline = "High-Protein Brain & Muscle Fuel",
            foods = listOf("Grilled Chicken / Paneer Tikka + Quinoa", "Egg White Omelette + Saag", "Greek Yogurt Bowl + Mixed Nuts"),
            whyItWorks = "Clean amino acids & slow carbs keep reaction speed and deep-work focus locked in."
        )
    }
}
