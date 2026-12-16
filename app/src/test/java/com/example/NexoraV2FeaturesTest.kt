package com.example

import com.example.ai.OpenFoodFactsNutriments
import com.example.ai.OpenFoodFactsProduct
import com.example.ai.OpenFoodFactsService
import com.example.data.model.DailyWellnessLog
import com.example.data.model.HabitItem
import com.example.data.model.LoggedMealItem
import com.example.data.repository.NutritionTargetCalculator
import com.example.ui.theme.appStringsFor
import com.example.util.BriefingReceiver
import com.example.util.WellnessAnalyticsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NexoraV2FeaturesTest {

    @Test
    fun nutritionTargetCalculator_computesValidBmrTdeeAndCutMaintainGainTargets() {
        val cut = NutritionTargetCalculator.computeRecommendedMacros(
            weightKg = 72f,
            heightCm = 175f,
            age = 25,
            isMale = true,
            goalOffsetKcal = -350
        )
        val maintain = NutritionTargetCalculator.computeRecommendedMacros(
            weightKg = 72f,
            heightCm = 175f,
            age = 25,
            isMale = true,
            goalOffsetKcal = 0
        )
        val gain = NutritionTargetCalculator.computeRecommendedMacros(
            weightKg = 72f,
            heightCm = 175f,
            age = 25,
            isMale = true,
            goalOffsetKcal = 300
        )

        assertTrue(cut.caloriesKcal < maintain.caloriesKcal)
        assertTrue(maintain.caloriesKcal < gain.caloriesKcal)
        assertTrue(maintain.proteinGrams in 110..140)
        assertTrue(maintain.fatGrams in 45..100)
        assertTrue(maintain.carbsGrams > 100)
        assertTrue(maintain.fiberGrams >= 25)
    }

    @Test
    fun openFoodFactsMapper_usesServingNutritionAndKjFallbackAccurately() {
        val productWithServing = OpenFoodFactsProduct(
            productName = "Rolled Oats",
            brands = "Quaker",
            servingSize = "40g",
            servingQuantity = 40.0,
            nutriScoreGrade = "a",
            categories = "Breakfast cereals, oats",
            nutriments = OpenFoodFactsNutriments(
                energyKcalServing = 150.0,
                proteinsServing = 5.2,
                carbsServing = 27.0,
                fatServing = 2.6,
                fiberServing = 4.0,
                sugarsServing = 0.5,
                saturatedFatServing = 0.5
            )
        )
        val analysis = OpenFoodFactsService.mapProductToAnalysis(productWithServing, "030000010402")
        assertTrue(analysis.foodDetected)
        assertEquals(1, analysis.items.size)
        assertEquals(40f, analysis.totalGrams, 0.2f)
        assertEquals(150, analysis.calories)
        assertEquals(92, analysis.healthScore)
        assertTrue(analysis.vitamins.contains("Nutri-Score A"))

        // 100g fallback using kJ -> kcal (836.8 kJ / 4.184 = 200 kcal)
        val productWithKjOnly = OpenFoodFactsProduct(
            productName = "Plain Greek Yogurt",
            nutriScoreGrade = "b",
            nutriments = OpenFoodFactsNutriments(
                energyKj100g = 836.8,
                proteins100g = 10.0,
                carbs100g = 4.0,
                fat100g = 15.0,
                fiber100g = 0.0,
                sugars100g = 4.0,
                saturatedFat100g = 9.0
            )
        )
        val yogurtAnalysis = OpenFoodFactsService.mapProductToAnalysis(productWithKjOnly, "12345678")
        assertEquals(100f, yogurtAnalysis.totalGrams, 0.2f)
        assertEquals(200, yogurtAnalysis.calories)
        assertEquals(10f, yogurtAnalysis.proteinGrams, 0.2f)
    }

    @Test
    fun wellnessAnalyticsEngine_detectsSleepHabitAndHydrationMoodCorrelations() {
        val today = LocalDate.of(2026, 11, 21)
        val dates = (6 downTo 0).map { today.minusDays(it.toLong()).toString() }

        // First 4 days: good sleep (>=7.5h) + high hydration (>=2500ml) + Energetic mood + all 3 habits done
        // Last 3 days: short sleep (5.0h) + low hydration (1000ml) + Tired mood + 0-1 habit done
        val logs = dates.mapIndexed { idx, d ->
            if (idx < 4) {
                DailyWellnessLog(
                    id = d,
                    date = d,
                    waterMl = 2600,
                    sleepHours = 7.8f,
                    sleepQuality = 95,
                    moodEmoji = "⚡",
                    moodLabel = "Energetic",
                    stepsCount = 9200,
                    caloriesConsumed = 2100
                )
            } else {
                DailyWellnessLog(
                    id = d,
                    date = d,
                    waterMl = 1000,
                    sleepHours = 5.0f,
                    sleepQuality = 55,
                    moodEmoji = "🥱",
                    moodLabel = "Tired",
                    stepsCount = 3500,
                    caloriesConsumed = 2400
                )
            }
        }

        val habits = listOf(
            HabitItem(id = "h1", title = "Read 20m", completedDates = dates.take(4)),
            HabitItem(id = "h2", title = "Run 5k", completedDates = dates.take(4)),
            HabitItem(id = "h3", title = "Meditate", completedDates = dates.take(5))
        )

        val meals = listOf(
            LoggedMealItem(id = "m1", date = dates.last(), foodName = "Dal Bhat", calories = 650)
        )

        val summary = WellnessAnalyticsEngine.analyzeLast7Days(
            wellnessLogs = logs,
            habits = habits,
            meals = meals,
            todayDate = today
        )

        assertEquals(7, summary.points.size)
        assertTrue(summary.avgSleepHours > 6f)
        assertTrue(summary.avgWaterMl in 1700..2100)

        val sleepInsight = summary.insights.find { it.title.contains("Sleep") }
        assertNotNull(sleepInsight)
        assertTrue(sleepInsight!!.isPositive)
        assertTrue(sleepInsight.impactBadge.startsWith("+"))

        val hydrationInsight = summary.insights.find { it.title.contains("Hydration") }
        assertNotNull(hydrationInsight)
        assertEquals("100% delta", hydrationInsight!!.impactBadge)
    }

    @Test
    fun appStringsAndMorningBriefing_supportEnglishNepaliAndRomanNepali() {
        val enStrings = appStringsFor("en")
        val neStrings = appStringsFor("ne")
        val romStrings = appStringsFor("ne_rom")

        assertEquals("Home", enStrings.navHome)
        assertEquals("होम", neStrings.navHome)
        assertEquals("Naya Challenge", romStrings.createChallengeBtn)

        val enBriefing = BriefingReceiver.buildBriefingContent("en", 7.5f, 8000, 2200, 60)
        val neBriefing = BriefingReceiver.buildBriefingContent("ne", 7.5f, 8000, 2200, 60)
        val romBriefing = BriefingReceiver.buildBriefingContent("ne_rom", 7.5f, 8000, 2200, 60)

        assertTrue(enBriefing.first.contains("Morning Briefing"))
        assertTrue(neBriefing.first.contains("बिहानी ब्रिफिङ"))
        assertTrue(neBriefing.second.contains("8000 पाइला"))
        assertTrue(romBriefing.second.contains("8000 steps"))
    }
}
