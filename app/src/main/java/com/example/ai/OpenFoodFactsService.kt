package com.example.ai

import androidx.annotation.Keep
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

@Keep
@JsonClass(generateAdapter = true)
data class OpenFoodFactsResponse(
    val status: Int = 0,
    @param:Json(name = "status_verbose") val statusVerbose: String? = null,
    val code: String? = null,
    val product: OpenFoodFactsProduct? = null
)

@Keep
@JsonClass(generateAdapter = true)
data class OpenFoodFactsProduct(
    @param:Json(name = "product_name") val productName: String? = null,
    @param:Json(name = "product_name_en") val productNameEn: String? = null,
    val brands: String? = null,
    @param:Json(name = "serving_size") val servingSize: String? = null,
    @param:Json(name = "serving_quantity") val servingQuantity: Double? = null,
    @param:Json(name = "nutriscore_grade") val nutriScoreGrade: String? = null,
    val categories: String? = null,
    @param:Json(name = "ingredients_text") val ingredientsText: String? = null,
    @param:Json(name = "allergens_tags") val allergensTags: List<String>? = null,
    @param:Json(name = "additives_tags") val additivesTags: List<String>? = null,
    @param:Json(name = "nova_group") val novaGroup: Int? = null,
    val nutriments: OpenFoodFactsNutriments? = null
)

@Keep
@JsonClass(generateAdapter = true)
data class OpenFoodFactsNutriments(
    @param:Json(name = "energy-kcal_100g") val energyKcal100g: Double? = null,
    @param:Json(name = "energy-kcal_serving") val energyKcalServing: Double? = null,
    @param:Json(name = "energy_100g") val energyKj100g: Double? = null,
    @param:Json(name = "proteins_100g") val proteins100g: Double? = null,
    @param:Json(name = "proteins_serving") val proteinsServing: Double? = null,
    @param:Json(name = "carbohydrates_100g") val carbs100g: Double? = null,
    @param:Json(name = "carbohydrates_serving") val carbsServing: Double? = null,
    @param:Json(name = "fat_100g") val fat100g: Double? = null,
    @param:Json(name = "fat_serving") val fatServing: Double? = null,
    @param:Json(name = "fiber_100g") val fiber100g: Double? = null,
    @param:Json(name = "fiber_serving") val fiberServing: Double? = null,
    @param:Json(name = "sugars_100g") val sugars100g: Double? = null,
    @param:Json(name = "sugars_serving") val sugarsServing: Double? = null,
    @param:Json(name = "saturated-fat_100g") val saturatedFat100g: Double? = null,
    @param:Json(name = "saturated-fat_serving") val saturatedFatServing: Double? = null
)

private interface OpenFoodFactsApi {
    @GET("api/v2/product/{barcode}.json")
    suspend fun getProduct(
        @Path("barcode") barcode: String,
        @Query("fields") fields: String =
            "product_name,product_name_en,brands,serving_size,serving_quantity,nutriscore_grade,categories,ingredients_text,allergens_tags,additives_tags,nova_group,nutriments"
    ): OpenFoodFactsResponse
}

sealed class BarcodeLookupResult {
    data class Success(val barcode: String, val analysis: FoodNutritionAnalysis) : BarcodeLookupResult()
    data class NotFound(val barcode: String, val reason: String) : BarcodeLookupResult()
    data class Error(val barcode: String, val message: String) : BarcodeLookupResult()
}

object OpenFoodFactsService {

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "NEXORA-Android/3.0 (https://ab-dev-studio-prov4.vercel.app)")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    private val api: OpenFoodFactsApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://world.openfoodfacts.org/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenFoodFactsApi::class.java)
    }

    suspend fun lookupBarcode(
        rawBarcode: String,
        goalProfile: NutritionGoalProfile = NutritionGoalProfile.BALANCED
    ): BarcodeLookupResult = withContext(Dispatchers.IO) {
        val barcode = rawBarcode.trim().filter { it.isDigit() }
        if (barcode.length < 6) {
            return@withContext BarcodeLookupResult.Error(rawBarcode, "Invalid barcode format. Scan an EAN-13, EAN-8, or UPC barcode.")
        }

        // Instant <10ms offline hit for Nepali & local staples
        val offlinePreset = UsdaFoodReferenceDatabase.findOfflineBarcode(barcode)

        return@withContext try {
            val response = api.getProduct(barcode)
            val product = response.product
            if (response.status != 1 || product == null) {
                if (offlinePreset != null) {
                    val reScored = FoodSafetyAndDietEngine.enrichAnalysis(
                        analysis = offlinePreset,
                        goalProfile = goalProfile,
                        preserveBaseScore = false
                    )
                    BarcodeLookupResult.Success(barcode, reScored)
                } else {
                    BarcodeLookupResult.NotFound(
                        barcode = barcode,
                        reason = "Product ($barcode) not found online or in Nepal Offline DB. Scan its nutrition label/plate with AI Fusion or add manually."
                    )
                }
            } else {
                val analysis = mapProductToAnalysis(product, barcode, goalProfile)
                BarcodeLookupResult.Success(barcode, analysis)
            }
        } catch (e: Exception) {
            if (offlinePreset != null) {
                val reScored = FoodSafetyAndDietEngine.enrichAnalysis(
                    analysis = offlinePreset,
                    goalProfile = goalProfile,
                    preserveBaseScore = false
                )
                BarcodeLookupResult.Success(barcode, reScored)
            } else {
                BarcodeLookupResult.Error(
                    barcode = barcode,
                    message = "Offline / unreachable database for barcode $barcode: ${e.localizedMessage ?: "No internet — try Plate AI or Nepal USDA DB"}"
                )
            }
        }
    }

    fun mapProductToAnalysis(
        product: OpenFoodFactsProduct,
        barcode: String,
        goalProfile: NutritionGoalProfile = NutritionGoalProfile.BALANCED
    ): FoodNutritionAnalysis {
        val nut = product.nutriments
        val baseName = (product.productNameEn?.takeIf { it.isNotBlank() }
            ?: product.productName?.takeIf { it.isNotBlank() }
            ?: "Packaged Product ($barcode)").trim()
        val brand = product.brands?.split(",")?.firstOrNull()?.trim().orEmpty()
        val displayName = if (brand.isNotBlank() && !baseName.contains(brand, ignoreCase = true)) {
            "$brand — $baseName"
        } else {
            baseName
        }

        val parsedServingGrams = parseServingGrams(product.servingQuantity, product.servingSize)
        val useServing = parsedServingGrams > 0f && (
            nut?.energyKcalServing != null ||
                nut?.proteinsServing != null ||
                nut?.carbsServing != null ||
                nut?.fatServing != null
            )

        val grams = if (useServing) parsedServingGrams else 100f
        val factorFrom100g = grams / 100f

        val protein = ((if (useServing) nut?.proteinsServing else null)
            ?: ((nut?.proteins100g ?: 0.0) * factorFrom100g)).toFloat().coerceAtLeast(0f)
        val carbs = ((if (useServing) nut?.carbsServing else null)
            ?: ((nut?.carbs100g ?: 0.0) * factorFrom100g)).toFloat().coerceAtLeast(0f)
        val fat = ((if (useServing) nut?.fatServing else null)
            ?: ((nut?.fat100g ?: 0.0) * factorFrom100g)).toFloat().coerceAtLeast(0f)
        val fiber = ((if (useServing) nut?.fiberServing else null)
            ?: ((nut?.fiber100g ?: 0.0) * factorFrom100g)).toFloat().coerceAtLeast(0f)
        val sugar = ((if (useServing) nut?.sugarsServing else null)
            ?: ((nut?.sugars100g ?: 0.0) * factorFrom100g)).toFloat().coerceAtLeast(0f)
        val satFat = ((if (useServing) nut?.saturatedFatServing else null)
            ?: ((nut?.saturatedFat100g ?: 0.0) * factorFrom100g)).toFloat().coerceAtLeast(0f)

        val rawKcalFromServingOr100g = (if (useServing) nut?.energyKcalServing else null)
            ?: nut?.energyKcal100g?.let { it * factorFrom100g }
            ?: nut?.energyKj100g?.let { (it / 4.184) * factorFrom100g }

        val calories = rawKcalFromServingOr100g?.roundToInt()
            ?: FoodNutritionCalculator.computeAtwaterCalories(protein, carbs, fat)

        val hasNutriScore = !product.nutriScoreGrade.isNullOrBlank()
        val healthScore = when (product.nutriScoreGrade?.trim()?.lowercase()) {
            "a" -> 92
            "b" -> 80
            "c" -> 66
            "d" -> 48
            "e" -> 32
            else -> 70
        }

        val servingLabel = product.servingSize?.takeIf { it.isNotBlank() }
            ?: if (useServing) "${grams.roundToInt()}g serving" else "100g standard reference"

        val item = DetectedFoodItem(
            name = displayName,
            category = inferCategory(product.categories, displayName),
            preparationState = PreparationState.UNKNOWN,
            preparationMethod = "Packaged • Barcode $barcode",
            estimatedGrams = grams,
            servingDescription = servingLabel,
            isWeightUncertain = false,
            confidence = 0.98f,
            isUncertain = false,
            caloriesKcal = calories,
            proteinGrams = protein,
            carbsGrams = carbs,
            fatGrams = fat,
            fiberGrams = fiber,
            sugarGrams = sugar,
            saturatedFatGrams = satFat,
            referenceSource = "OpenFoodFacts ($barcode)"
        )

        val nutriBadge = product.nutriScoreGrade?.takeIf { it.isNotBlank() }?.uppercase()?.let { "Nutri-Score $it" }
        val vitamins = listOfNotNull(nutriBadge, "Barcode Verified")

        val extraTagText = buildString {
            append(product.ingredientsText.orEmpty()).append(" ")
            product.allergensTags?.forEach { append(it.removePrefix("en:")).append(" ") }
            product.additivesTags?.forEach { append(it.removePrefix("en:")).append(" ") }
        }.trim()

        return FoodNutritionCalculator.buildMealFromItems(
            mealName = displayName,
            rawItems = listOf(item),
            vitamins = vitamins,
            minerals = listOf("Serving: $servingLabel"),
            healthScore = healthScore,
            summary = "Loaded verified packaged label nutrition from OpenFoodFacts for barcode $barcode ($servingLabel).",
            rickyTip = if (sugar > 18f) {
                "High sugar alert (${FoodNutritionCalculator.round1(sugar)}g). Pair with protein or water to blunt glucose spikes."
            } else {
                "Tap edit on the item row to scale grams to the exact portion you ate."
            },
            scanSourceMode = "Barcode v2 + Safety Engine",
            detectedBarcode = barcode,
            ingredientsSummary = extraTagText,
            novaGroupHint = product.novaGroup,
            goalProfile = goalProfile,
            preserveScore = hasNutriScore
        )
    }

    private fun parseServingGrams(servingQty: Double?, servingSizeStr: String?): Float {
        if (servingQty != null && servingQty > 0.0) return servingQty.toFloat()
        val match = Regex("(\\d+(?:\\.\\d+)?)\\s*(?:g|ml)", RegexOption.IGNORE_CASE)
            .find(servingSizeStr.orEmpty())
        return match?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 100f
    }

    private fun inferCategory(categories: String?, name: String): FoodCategory {
        val text = "${categories.orEmpty()} $name".lowercase()
        return when {
            text.contains("yogurt") || text.contains("milk") || text.contains("cheese") -> FoodCategory.DAIRY
            text.contains("oat") || text.contains("bread") || text.contains("cereal") || text.contains("rice") -> FoodCategory.GRAIN
            text.contains("nut") || text.contains("almond") || text.contains("peanut") -> FoodCategory.NUT_SEED
            text.contains("tofu") || text.contains("bean") || text.contains("lentil") -> FoodCategory.TOFU_LEGUME
            text.contains("sauce") || text.contains("oil") -> FoodCategory.SAUCE_OIL
            text.contains("fruit") || text.contains("juice") -> FoodCategory.FRUIT
            else -> FoodCategory.OTHER
        }
    }
}
