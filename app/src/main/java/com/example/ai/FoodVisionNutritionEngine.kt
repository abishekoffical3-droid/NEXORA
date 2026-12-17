package com.example.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "FoodVisionEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class FoodVisionNutritionEngine {

    private val foodItemSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Specific ingredient or food item name (English or Nepali), e.g. 'Cooked Basmati Rice', 'Chicken Steam Momo'"),
            "category" to Schema.enumeration(
                values = listOf(
                    "GRAIN", "VEGETABLE", "FRUIT", "MEAT_POULTRY_FISH",
                    "EGG", "TOFU_LEGUME", "DAIRY", "SAUCE_OIL", "NUT_SEED", "MIXED_DISH", "OTHER"
                ),
                description = "Ingredient food category"
            ),
            "preparationState" to Schema.enumeration(
                values = listOf("COOKED", "RAW", "GRILLED", "STEAMED", "BAKED", "ROASTED", "FRIED", "BOILED", "UNKNOWN"),
                description = "Visual cooking or raw state"
            ),
            "preparationMethod" to Schema.string(description = "Concise visual prep method, e.g. 'Steamed', 'Pan-seared in oil', 'Fresh sliced'"),
            "estimatedGrams" to Schema.double(description = "Realistic portion weight in grams based on plate/bowl/utensil/shadow geometry"),
            "servingDescription" to Schema.string(description = "Human serving estimate, e.g. '~1 cup', '1 medium bowl'"),
            "isWeightUncertain" to Schema.boolean(description = "True if depth, bowl depth, or hidden layers make weight hard to judge"),
            "weightRangeGrams" to Schema.string(description = "Plausible range if uncertain, e.g. '120-180g', else empty string"),
            "confidence" to Schema.double(description = "Identification confidence from 0.0 to 1.0"),
            "isUncertain" to Schema.boolean(description = "True if ingredient could be a visually similar alternative"),
            "uncertaintyReason" to Schema.string(description = "Why weight or identity is uncertain, or null", nullable = true),
            "caloriesKcal" to Schema.integer(description = "Calories (kcal) for this exact gram weight using USDA / ICMR-NIN density"),
            "proteinGrams" to Schema.double(description = "Protein in grams for this weight"),
            "carbsGrams" to Schema.double(description = "Total carbohydrates in grams for this weight"),
            "fatGrams" to Schema.double(description = "Total fat in grams for this weight"),
            "fiberGrams" to Schema.double(description = "Dietary fiber in grams for this weight"),
            "sugarGrams" to Schema.double(description = "Total sugars in grams for this weight"),
            "saturatedFatGrams" to Schema.double(description = "Saturated fat in grams for this weight")
        ),
        optionalProperties = listOf("uncertaintyReason")
    )

    private val foodAnalysisSchema = Schema.obj(
        properties = mapOf(
            "foodDetected" to Schema.boolean(description = "True if actual food/drink/menu/label is clearly visible; false for empty/dark/non-food scenes"),
            "noFoodReason" to Schema.string(description = "Explanation if foodDetected is false, else null", nullable = true),
            "mealName" to Schema.string(description = "Concise accurate meal or packaged food title"),
            "healthScore" to Schema.integer(description = "Nutritional balance score from 0 to 100"),
            "novaGroup" to Schema.integer(description = "NOVA food processing level: 1=Whole/Unprocessed, 2=Culinary ingredient, 3=Processed, 4=Ultra-processed"),
            "addedSugarGrams" to Schema.double(description = "Estimated refined/added sugar grams"),
            "naturalSugarGrams" to Schema.double(description = "Estimated natural fruit/lactose sugar grams"),
            "freshnessEstimate" to Schema.string(description = "Freshness & shelf-life estimate (e.g. 'Freshly cooked • Eat within 24h', 'Produce fresh ~4-5 days')"),
            "portionConfidenceNote" to Schema.string(description = "Note on plate size, utensils, or shadows used for portion estimation"),
            "ingredientsSummary" to Schema.string(description = "Read packaging ingredients (English/Nepali OCR) or identified sauces/additives like MSG, palm oil, dyes"),
            "summary" to Schema.string(description = "Brief factual nutritional summary"),
            "rickyTip" to Schema.string(description = "Actionable, practical metabolic or pairing tip"),
            "vitamins" to Schema.array(
                items = Schema.string(),
                description = "3-5 genuinely present vitamins with realistic % DV"
            ),
            "minerals" to Schema.array(
                items = Schema.string(),
                description = "3-5 genuinely present minerals with realistic % DV"
            ),
            "items" to Schema.array(
                items = foodItemSchema,
                description = "Every distinct visible food item, sauce, or cooking oil analyzed separately"
            )
        ),
        optionalProperties = listOf(
            "noFoodReason", "novaGroup", "addedSugarGrams", "naturalSugarGrams",
            "freshnessEstimate", "portionConfidenceNote", "ingredientsSummary"
        )
    )

    private val systemPrompt = """
        You are an expert Computer Vision Engineer, Food Label OCR v2 Specialist, and Clinical Nutrition Scientist using USDA FoodData Central, ICMR-NIN, and Nepal Food Composition tables.
        Output STRICT structured JSON matching the provided schema.

        CORE MULTI-SCAN & CLINICAL INTELLIGENCE:
        1. PORTION-SIZE AI (GEOMETRY & SHADOWS):
           - Use plate diameter, bowl depth, spoon/fork scale, cup rim, and food pile shadows to estimate accurate gram weight.
           - Record scale cues concisely in portionConfidenceNote.
        2. NEPALI & GLOBAL FOOD MASTERY:
           - Accurately differentiate Nepali dishes (Dal Bhat Tarkari, Chicken/Veg Momo, Sel Roti, Chiura, Gundruk, Sukuti, Chiya, Wai Wai / Current instant noodles) AND global meals.
           - Explicitly extract packaging text or curved labels in BOTH English and Nepali/Devanagari when visible into ingredientsSummary (including E-numbers like E621/MSG, E102, E211, TBHQ, palm oil).
        3. SUGAR DIFFERENTIATION, NOVA & FRESHNESS:
           - Differentiate natural sugars (fruit/plain milk lactose) from added sugars (refined syrup/sweets/drinks).
           - Classify NOVA 1 (whole), 2 (culinary oil/butter), 3 (processed/restaurant), 4 (ultra-processed packaged snacks/sodas).
           - For fruits, vegetables, or cooked dishes, predict shelf-life / freshness in freshnessEstimate.
        4. ZERO HALLUCINATION & ATWATER MATH:
           - If NO recognizable food/menu/label is present, set foodDetected=false and items=[].
           - Satisfy Atwater macro energy (Protein*4 + Carbs*4 + Fat*9).
    """.trimIndent()

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        temperature = 0.15f
        responseMimeType = "application/json"
        responseSchema = foodAnalysisSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW),
            systemInstruction = content { text(systemPrompt) }
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content { text(systemPrompt) }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun streamStructuredJson(promptContent: com.google.firebase.ai.type.Content): String {
        suspend fun execute(model: GenerativeModel): String {
            val sb = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                }
            }
            val res = sb.toString().trim()
            if (res.isBlank()) throw IllegalStateException("Vision model returned empty JSON response.")
            return res
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { execute(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary gemini-4-hydrogen timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary gemini-4-hydrogen hit transient failure; failing over to gemini-3.5-flash-lite", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) { execute(fallbackModel) }
    }

    suspend fun analyzeFoodImage(
        rawBitmap: Bitmap,
        fusedBarcode: String? = null,
        extraOcrHint: String? = null,
        goalProfile: NutritionGoalProfile = NutritionGoalProfile.BALANCED,
        learningStore: FoodLearningStore? = null
    ): FoodNutritionAnalysis {
        val (processedBitmap, quality) = prepareImageForVision(rawBitmap)

        val visionPrompt = buildString {
            append("Analyze this food / packaging photo for NEXORA Nutrition Telemetry. ")
            append("User nutrition goal: ${goalProfile.label}. ")
            append("Image lighting: ${quality.lightingLabel} (mean luminance ${quality.meanLuminance.roundToInt()}/255). ")
            if (!fusedBarcode.isNullOrBlank()) {
                append("MULTI-SCAN FUSION: A barcode ($fusedBarcode) was simultaneously detected on this item—fuse label identity, packaging E-numbers, and visual portion! ")
            }
            if (!extraOcrHint.isNullOrBlank()) {
                append("User ingredient/OCR hint: $extraOcrHint. ")
            }
            if (quality.isVeryDark) {
                append("Very dark lighting—only report genuinely visible items and set uncertainty flags honestly. ")
            }
            append("Read any visible English/Nepali nutrition/ingredient labels into ingredientsSummary, compute added vs natural sugars, NOVA 1-4, freshness shelf-life, and exact item macros.")
        }

        val input = content {
            image(processedBitmap)
            text(visionPrompt)
        }

        return try {
            val rawJson = streamStructuredJson(input)
            val parsed = parseStructuredFoodJson(
                rawJson = rawJson,
                imageQuality = quality,
                scanSourceMode = if (!fusedBarcode.isNullOrBlank()) "Multi-Scan Fusion (Photo+Barcode+OCR)" else "Plate AI Vision + OCR",
                detectedBarcode = fusedBarcode,
                goalProfile = goalProfile
            )
            learningStore?.applyLearnedCorrections(parsed, goalProfile) ?: parsed
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Food vision analysis timed out", e)
            throw IllegalStateException("Analysis timed out. Check connection or use Barcode / Offline DB.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Food vision analysis failed", e)
            throw IllegalStateException(e.localizedMessage ?: "Could not complete AI food analysis. Please retry.")
        }
    }

    /**
     * Premium Restaurant Menu Scanner: reads menu photos, extracts healthy/featured dishes,
     * and returns estimated portion macros + healthiest pick guidance.
     */
    suspend fun analyzeRestaurantMenu(
        rawBitmap: Bitmap,
        goalProfile: NutritionGoalProfile = NutritionGoalProfile.BALANCED
    ): FoodNutritionAnalysis {
        val (processedBitmap, quality) = prepareImageForVision(rawBitmap)
        val prompt = """
            RESTAURANT MENU SCANNER MODE:
            Read all dish names & descriptions visible on this restaurant menu photo (English or Nepali).
            Select up to 4 representative or recommended menu dishes for goal '${goalProfile.label}', put each dish as a distinct item in 'items' with realistic standard restaurant serving grams & macros, and explain the best menu choice & hidden oil/sugar warnings in summary & rickyTip.
        """.trimIndent()

        val input = content {
            image(processedBitmap)
            text(prompt)
        }

        return try {
            val rawJson = streamStructuredJson(input)
            parseStructuredFoodJson(
                rawJson = rawJson,
                imageQuality = quality,
                scanSourceMode = "Restaurant Menu AI Scanner",
                goalProfile = goalProfile
            )
        } catch (e: TimeoutCancellationException) {
            throw IllegalStateException("Menu scan timed out. Please retry in clear light.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw IllegalStateException(e.localizedMessage ?: "Could not scan restaurant menu.")
        }
    }

    /**
     * Premium Recipe Analyzer: turns a pasted ingredient list (Nepali or English) into complete per-ingredient macros,
     * allergens, NOVA score, sugar split, and health grade.
     */
    suspend fun analyzeRecipeText(
        recipeText: String,
        goalProfile: NutritionGoalProfile = NutritionGoalProfile.BALANCED
    ): FoodNutritionAnalysis {
        val prompt = """
            RECIPE ANALYZER MODE (Goal: ${goalProfile.label}):
            Break down the following ingredient list / home recipe into individual items with exact estimated gram weights and USDA/ICMR nutrition, total sugar split (addedSugarGrams vs naturalSugarGrams), NOVA processing group, and allergens in ingredientsSummary:

            RECIPE INPUT:
            $recipeText
        """.trimIndent()

        val input = content { text(prompt) }
        return try {
            val rawJson = streamStructuredJson(input)
            parseStructuredFoodJson(
                rawJson = rawJson,
                imageQuality = null,
                scanSourceMode = "AI Recipe Analyzer",
                goalProfile = goalProfile
            )
        } catch (e: TimeoutCancellationException) {
            throw IllegalStateException("Recipe analysis timed out. Please retry.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw IllegalStateException(e.localizedMessage ?: "Could not analyze recipe ingredients.")
        }
    }

    fun parseStructuredFoodJson(
        rawJson: String,
        imageQuality: ImageQualityAssessment? = null,
        scanSourceMode: String = "Plate Fusion",
        detectedBarcode: String? = null,
        goalProfile: NutritionGoalProfile = NutritionGoalProfile.BALANCED
    ): FoodNutritionAnalysis {
        val cleanJson = rawJson
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val obj = JSONObject(cleanJson)
        val foodDetected = obj.optBoolean("foodDetected", true)
        val mealName = obj.optString("mealName", "").trim()
        val noFoodReason = if (obj.isNull("noFoodReason")) null else obj.optString("noFoodReason", "").trim().ifBlank { null }

        val itemsArray = obj.optJSONArray("items")
        if (!foodDetected || itemsArray == null || itemsArray.length() == 0) {
            return FoodNutritionAnalysis(
                foodName = mealName.ifBlank { "No Food Recognized" },
                portionSize = "0g",
                foodDetected = false,
                items = emptyList(),
                imageQuality = imageQuality,
                scanSourceMode = scanSourceMode,
                detectedBarcode = detectedBarcode,
                noFoodReason = noFoodReason
                    ?: "No recognizable food items were found. Center your plate in clear light and try again."
            )
        }

        val parsedItems = mutableListOf<DetectedFoodItem>()
        for (i in 0 until itemsArray.length()) {
            val itemObj = itemsArray.optJSONObject(i) ?: continue
            val name = itemObj.optString("name", "").trim()
            if (name.isBlank()) continue

            val category = FoodCategory.fromString(itemObj.optString("category"))
            val prepState = PreparationState.fromString(itemObj.optString("preparationState"))
            val prepMethod = itemObj.optString("preparationMethod", prepState.label).trim()
            val grams = itemObj.optDouble("estimatedGrams", 0.0).toFloat().coerceAtLeast(1f)
            val servingDesc = itemObj.optString("servingDescription", "").trim()
            val isWeightUncertain = itemObj.optBoolean("isWeightUncertain", false)
            val weightRange = itemObj.optString("weightRangeGrams", "").trim()
            val confidence = itemObj.optDouble("confidence", 0.85).toFloat().coerceIn(0f, 1f)
            val isUncertain = itemObj.optBoolean("isUncertain", confidence < 0.7f)
            val uncertaintyReason = if (itemObj.isNull("uncertaintyReason")) {
                null
            } else {
                itemObj.optString("uncertaintyReason", "").trim().ifBlank { null }
            }

            val calories = itemObj.optInt("caloriesKcal", 0).coerceAtLeast(0)
            val protein = itemObj.optDouble("proteinGrams", 0.0).toFloat().coerceAtLeast(0f)
            val carbs = itemObj.optDouble("carbsGrams", 0.0).toFloat().coerceAtLeast(0f)
            val fat = itemObj.optDouble("fatGrams", 0.0).toFloat().coerceAtLeast(0f)
            var fiber = itemObj.optDouble("fiberGrams", 0.0).toFloat().coerceAtLeast(0f)
            var sugar = itemObj.optDouble("sugarGrams", 0.0).toFloat().coerceAtLeast(0f)
            var satFat = itemObj.optDouble("saturatedFatGrams", 0.0).toFloat().coerceAtLeast(0f)

            val refMatch = UsdaFoodReferenceDatabase.findBestMatch(name, prepState)
            val refLabel = if (refMatch != null) {
                if (fiber == 0f && refMatch.fiberPer100g > 0f && carbs > 0f) {
                    fiber = FoodNutritionCalculator.round1(refMatch.fiberPer100g * (grams / 100f))
                }
                if (sugar == 0f && refMatch.sugarPer100g > 0f && carbs > 0f) {
                    sugar = FoodNutritionCalculator.round1(refMatch.sugarPer100g * (grams / 100f))
                }
                if (satFat == 0f && refMatch.satFatPer100g > 0f && fat > 0f) {
                    satFat = FoodNutritionCalculator.round1(refMatch.satFatPer100g * (grams / 100f))
                }
                "Vision + USDA/Nepal Verified"
            } else {
                "Vision + Atwater Verified"
            }

            parsedItems.add(
                DetectedFoodItem(
                    name = name,
                    category = category,
                    preparationState = prepState,
                    preparationMethod = prepMethod.ifBlank { prepState.label },
                    estimatedGrams = grams,
                    servingDescription = servingDesc.ifBlank { "${grams.roundToInt()}g" },
                    isWeightUncertain = isWeightUncertain,
                    weightRangeGrams = weightRange,
                    confidence = confidence,
                    isUncertain = isUncertain,
                    uncertaintyReason = uncertaintyReason,
                    caloriesKcal = calories,
                    proteinGrams = protein,
                    carbsGrams = carbs,
                    fatGrams = fat,
                    fiberGrams = fiber,
                    sugarGrams = sugar,
                    saturatedFatGrams = satFat,
                    referenceSource = refLabel
                )
            )
        }

        val vitamins = mutableListOf<String>()
        obj.optJSONArray("vitamins")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { vitamins.add(it) }
            }
        }

        val minerals = mutableListOf<String>()
        obj.optJSONArray("minerals")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { minerals.add(it) }
            }
        }

        val healthScore = obj.optInt("healthScore", 75).coerceIn(0, 100)
        val summary = obj.optString("summary", "").trim()
        val rickyTip = obj.optString("rickyTip", "").trim()
        val novaHint = obj.optInt("novaGroup", 0).takeIf { it in 1..4 }
        val addedSugHint = if (obj.has("addedSugarGrams")) obj.optDouble("addedSugarGrams", -1.0).toFloat().takeIf { it >= 0f } else null
        val natSugHint = if (obj.has("naturalSugarGrams")) obj.optDouble("naturalSugarGrams", -1.0).toFloat().takeIf { it >= 0f } else null
        val freshness = obj.optString("freshnessEstimate", "").trim()
        val portionNote = obj.optString("portionConfidenceNote", "").trim()
        val ingredientsText = obj.optString("ingredientsSummary", "").trim()

        return FoodNutritionCalculator.buildMealFromItems(
            mealName = mealName,
            rawItems = parsedItems,
            vitamins = vitamins,
            minerals = minerals,
            healthScore = healthScore,
            summary = summary,
            rickyTip = rickyTip,
            imageQuality = imageQuality,
            scanSourceMode = scanSourceMode,
            detectedBarcode = detectedBarcode,
            freshnessEstimate = freshness,
            portionConfidenceNote = portionNote,
            ingredientsSummary = ingredientsText,
            novaGroupHint = novaHint,
            addedSugarHint = addedSugHint,
            naturalSugarHint = natSugHint,
            goalProfile = goalProfile
        )
    }

    fun prepareImageForVision(rawBitmap: Bitmap): Pair<Bitmap, ImageQualityAssessment> {
        val maxDim = 1280
        val w = rawBitmap.width.coerceAtLeast(1)
        val h = rawBitmap.height.coerceAtLeast(1)
        val scale = if (max(w, h) > maxDim) maxDim.toFloat() / max(w, h).toFloat() else 1f

        val resized = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                rawBitmap,
                (w * scale).roundToInt().coerceAtLeast(1),
                (h * scale).roundToInt().coerceAtLeast(1),
                true
            )
        } else rawBitmap

        val meanLuma = estimateMeanLuminance(resized)
        val isVeryDark = meanLuma < 24f
        val isLowLight = meanLuma < 58f
        val isBright = meanLuma > 228f

        var enhancementApplied = false
        val finalBitmap = if (isLowLight && !isVeryDark) {
            enhancementApplied = true
            applyGentleLowLightBoost(resized)
        } else resized

        val lightingLabel = when {
            isVeryDark -> "Very Dark"
            isLowLight -> "Low Light (Enhanced)"
            isBright -> "High Exposure"
            else -> "Balanced"
        }

        val advisory = when {
            isVeryDark -> "Image is very dark. Enable the flashlight or move to brighter light for higher accuracy."
            isLowLight -> "Dim lighting detected; shadow clarity enhanced automatically, though sauce/oil estimates may carry uncertainty."
            isBright -> "Strong highlights detected; check glossy ingredients and adjust grams if needed."
            else -> null
        }

        val assessment = ImageQualityAssessment(
            lightingLabel = lightingLabel,
            meanLuminance = meanLuma,
            isLowLight = isLowLight,
            isVeryDark = isVeryDark,
            enhancementApplied = enhancementApplied,
            advisory = advisory
        )
        return finalBitmap to assessment
    }

    private fun estimateMeanLuminance(bitmap: Bitmap): Float {
        val stepX = (bitmap.width / 24).coerceAtLeast(1)
        val stepY = (bitmap.height / 24).coerceAtLeast(1)
        var sum = 0.0
        var count = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                sum += (0.299 * r + 0.587 * g + 0.114 * b)
                count++
                x += stepX
            }
            y += stepY
        }
        return if (count > 0) (sum / count).toFloat() else 128f
    }

    private fun applyGentleLowLightBoost(source: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cm = ColorMatrix(
            floatArrayOf(
                1.18f, 0f, 0f, 0f, 22f,
                0f, 1.18f, 0f, 0f, 22f,
                0f, 0f, 1.18f, 0f, 22f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }
}
