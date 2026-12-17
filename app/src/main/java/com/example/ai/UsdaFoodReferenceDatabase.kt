package com.example.ai

import kotlin.math.roundToInt

/**
 * Verified per-100g food composition reference derived from USDA FoodData Central & ICMR-NIN tables.
 * Used for:
 * 1. Cross-validating AI vision macro density against real-world cooked vs raw composition.
 * 2. Empowering users to add or correct missing ingredients in grams with verified nutrition math.
 */
data class UsdaFoodReferenceEntry(
    val id: String,
    val displayName: String,
    val aliases: List<String>,
    val category: FoodCategory,
    val preparationState: PreparationState,
    val kcalPer100g: Float,
    val proteinPer100g: Float,
    val carbsPer100g: Float,
    val fatPer100g: Float,
    val fiberPer100g: Float,
    val sugarPer100g: Float,
    val satFatPer100g: Float,
    val defaultServingGrams: Float,
    val defaultServingLabel: String
)

object UsdaFoodReferenceDatabase {

    val entries: List<UsdaFoodReferenceEntry> = listOf(
        // Grains & Starches (Cooked vs Raw explicitly distinguished)
        UsdaFoodReferenceEntry(
            id = "white_rice_cooked",
            displayName = "White Rice (Cooked)",
            aliases = listOf("white rice", "steamed rice", "basmati rice", "jasmine rice", "bhat", "chawal"),
            category = FoodCategory.GRAIN,
            preparationState = PreparationState.COOKED,
            kcalPer100g = 130f, proteinPer100g = 2.7f, carbsPer100g = 28.2f, fatPer100g = 0.3f,
            fiberPer100g = 0.4f, sugarPer100g = 0.1f, satFatPer100g = 0.1f,
            defaultServingGrams = 160f, defaultServingLabel = "~1 cup cooked"
        ),
        UsdaFoodReferenceEntry(
            id = "brown_rice_cooked",
            displayName = "Brown Rice (Cooked)",
            aliases = listOf("brown rice", "whole grain rice"),
            category = FoodCategory.GRAIN,
            preparationState = PreparationState.COOKED,
            kcalPer100g = 112f, proteinPer100g = 2.6f, carbsPer100g = 23.5f, fatPer100g = 0.9f,
            fiberPer100g = 1.8f, sugarPer100g = 0.4f, satFatPer100g = 0.2f,
            defaultServingGrams = 160f, defaultServingLabel = "~1 cup cooked"
        ),
        UsdaFoodReferenceEntry(
            id = "quinoa_cooked",
            displayName = "Quinoa (Cooked)",
            aliases = listOf("quinoa", "grain bowl quinoa"),
            category = FoodCategory.GRAIN,
            preparationState = PreparationState.COOKED,
            kcalPer100g = 120f, proteinPer100g = 4.4f, carbsPer100g = 21.3f, fatPer100g = 1.9f,
            fiberPer100g = 2.8f, sugarPer100g = 0.9f, satFatPer100g = 0.2f,
            defaultServingGrams = 150f, defaultServingLabel = "~3/4 cup cooked"
        ),
        UsdaFoodReferenceEntry(
            id = "sweet_potato_baked",
            displayName = "Sweet Potato (Baked/Cooked)",
            aliases = listOf("sweet potato", "roasted sweet potato", "yam", "shakarkand"),
            category = FoodCategory.GRAIN,
            preparationState = PreparationState.BAKED,
            kcalPer100g = 90f, proteinPer100g = 2.0f, carbsPer100g = 20.7f, fatPer100g = 0.2f,
            fiberPer100g = 3.3f, sugarPer100g = 6.5f, satFatPer100g = 0.0f,
            defaultServingGrams = 130f, defaultServingLabel = "1 medium sweet potato"
        ),
        UsdaFoodReferenceEntry(
            id = "whole_wheat_bread",
            displayName = "Whole Wheat Bread",
            aliases = listOf("whole wheat bread", "brown bread", "toast", "bread slice"),
            category = FoodCategory.GRAIN,
            preparationState = PreparationState.BAKED,
            kcalPer100g = 247f, proteinPer100g = 13.0f, carbsPer100g = 41.0f, fatPer100g = 3.4f,
            fiberPer100g = 6.8f, sugarPer100g = 4.3f, satFatPer100g = 0.7f,
            defaultServingGrams = 60f, defaultServingLabel = "2 slices"
        ),
        UsdaFoodReferenceEntry(
            id = "white_bread",
            displayName = "White Bread / Toast",
            aliases = listOf("white bread", "sourdough", "sandwich bread"),
            category = FoodCategory.GRAIN,
            preparationState = PreparationState.BAKED,
            kcalPer100g = 265f, proteinPer100g = 9.0f, carbsPer100g = 49.0f, fatPer100g = 3.2f,
            fiberPer100g = 2.7f, sugarPer100g = 5.0f, satFatPer100g = 0.7f,
            defaultServingGrams = 60f, defaultServingLabel = "2 slices"
        ),
        UsdaFoodReferenceEntry(
            id = "roti_chapati",
            displayName = "Whole Wheat Roti / Chapati",
            aliases = listOf("roti", "chapati", "phulka", "whole wheat flatbread"),
            category = FoodCategory.GRAIN,
            preparationState = PreparationState.COOKED,
            kcalPer100g = 297f, proteinPer100g = 9.8f, carbsPer100g = 55.8f, fatPer100g = 3.7f,
            fiberPer100g = 9.0f, sugarPer100g = 1.5f, satFatPer100g = 0.6f,
            defaultServingGrams = 40f, defaultServingLabel = "1 medium roti"
        ),
        UsdaFoodReferenceEntry(
            id = "oats_cooked",
            displayName = "Oatmeal (Cooked in Water)",
            aliases = listOf("oats", "oatmeal", "porridge"),
            category = FoodCategory.GRAIN,
            preparationState = PreparationState.COOKED,
            kcalPer100g = 71f, proteinPer100g = 2.5f, carbsPer100g = 12.0f, fatPer100g = 1.5f,
            fiberPer100g = 1.7f, sugarPer100g = 0.3f, satFatPer100g = 0.3f,
            defaultServingGrams = 200f, defaultServingLabel = "1 bowl"
        ),

        // Legumes, Dal & Soy
        UsdaFoodReferenceEntry(
            id = "dal_lentils_cooked",
            displayName = "Dal / Cooked Lentils",
            aliases = listOf("dal", "lentils", "yellow dal", "moong dal", "masoor dal", "toor dal", "daal"),
            category = FoodCategory.TOFU_LEGUME,
            preparationState = PreparationState.COOKED,
            kcalPer100g = 116f, proteinPer100g = 9.0f, carbsPer100g = 20.1f, fatPer100g = 0.4f,
            fiberPer100g = 7.9f, sugarPer100g = 1.8f, satFatPer100g = 0.1f,
            defaultServingGrams = 180f, defaultServingLabel = "1 medium bowl"
        ),
        UsdaFoodReferenceEntry(
            id = "tofu_firm",
            displayName = "Firm Tofu",
            aliases = listOf("tofu", "pan-seared tofu", "grilled tofu", "bean curd"),
            category = FoodCategory.TOFU_LEGUME,
            preparationState = PreparationState.COOKED,
            kcalPer100g = 144f, proteinPer100g = 15.8f, carbsPer100g = 3.9f, fatPer100g = 8.7f,
            fiberPer100g = 2.3f, sugarPer100g = 0.7f, satFatPer100g = 1.3f,
            defaultServingGrams = 120f, defaultServingLabel = "~1/2 block"
        ),
        UsdaFoodReferenceEntry(
            id = "chickpeas_cooked",
            displayName = "Chickpeas (Cooked)",
            aliases = listOf("chickpeas", "garbanzo", "chana"),
            category = FoodCategory.TOFU_LEGUME,
            preparationState = PreparationState.COOKED,
            kcalPer100g = 164f, proteinPer100g = 8.9f, carbsPer100g = 27.4f, fatPer100g = 2.6f,
            fiberPer100g = 7.6f, sugarPer100g = 4.8f, satFatPer100g = 0.3f,
            defaultServingGrams = 100f, defaultServingLabel = "~2/3 cup"
        ),
        UsdaFoodReferenceEntry(
            id = "black_beans_cooked",
            displayName = "Black Beans (Cooked)",
            aliases = listOf("black beans", "rajma", "kidney beans"),
            category = FoodCategory.TOFU_LEGUME,
            preparationState = PreparationState.COOKED,
            kcalPer100g = 132f, proteinPer100g = 8.9f, carbsPer100g = 23.7f, fatPer100g = 0.5f,
            fiberPer100g = 8.7f, sugarPer100g = 0.3f, satFatPer100g = 0.1f,
            defaultServingGrams = 100f, defaultServingLabel = "~1/2 cup"
        ),

        // Meat, Fish, Eggs & Dairy
        UsdaFoodReferenceEntry(
            id = "chicken_breast_grilled",
            displayName = "Chicken Breast (Grilled/Cooked)",
            aliases = listOf("chicken breast", "grilled chicken", "chicken", "roasted chicken"),
            category = FoodCategory.MEAT_POULTRY_FISH,
            preparationState = PreparationState.GRILLED,
            kcalPer100g = 165f, proteinPer100g = 31.0f, carbsPer100g = 0.0f, fatPer100g = 3.6f,
            fiberPer100g = 0.0f, sugarPer100g = 0.0f, satFatPer100g = 1.0f,
            defaultServingGrams = 140f, defaultServingLabel = "1 medium breast"
        ),
        UsdaFoodReferenceEntry(
            id = "salmon_cooked",
            displayName = "Salmon Fillet (Cooked)",
            aliases = listOf("salmon", "baked salmon", "grilled salmon"),
            category = FoodCategory.MEAT_POULTRY_FISH,
            preparationState = PreparationState.BAKED,
            kcalPer100g = 206f, proteinPer100g = 22.1f, carbsPer100g = 0.0f, fatPer100g = 12.4f,
            fiberPer100g = 0.0f, sugarPer100g = 0.0f, satFatPer100g = 2.5f,
            defaultServingGrams = 140f, defaultServingLabel = "1 fillet"
        ),
        UsdaFoodReferenceEntry(
            id = "egg_boiled",
            displayName = "Whole Egg (Boiled/Poached)",
            aliases = listOf("boiled egg", "egg", "eggs", "poached egg"),
            category = FoodCategory.EGG,
            preparationState = PreparationState.BOILED,
            kcalPer100g = 155f, proteinPer100g = 12.6f, carbsPer100g = 1.1f, fatPer100g = 10.6f,
            fiberPer100g = 0.0f, sugarPer100g = 1.1f, satFatPer100g = 3.3f,
            defaultServingGrams = 100f, defaultServingLabel = "2 large eggs"
        ),
        UsdaFoodReferenceEntry(
            id = "egg_fried_scrambled",
            displayName = "Fried / Scrambled Egg",
            aliases = listOf("fried egg", "scrambled egg", "omelette", "omelet"),
            category = FoodCategory.EGG,
            preparationState = PreparationState.FRIED,
            kcalPer100g = 196f, proteinPer100g = 13.6f, carbsPer100g = 1.6f, fatPer100g = 14.8f,
            fiberPer100g = 0.0f, sugarPer100g = 1.4f, satFatPer100g = 4.3f,
            defaultServingGrams = 100f, defaultServingLabel = "2 large eggs"
        ),
        UsdaFoodReferenceEntry(
            id = "paneer_cooked",
            displayName = "Paneer (Cottage Cheese)",
            aliases = listOf("paneer", "cottage cheese"),
            category = FoodCategory.DAIRY,
            preparationState = PreparationState.COOKED,
            kcalPer100g = 265f, proteinPer100g = 18.3f, carbsPer100g = 1.2f, fatPer100g = 20.8f,
            fiberPer100g = 0.0f, sugarPer100g = 1.2f, satFatPer100g = 13.2f,
            defaultServingGrams = 80f, defaultServingLabel = "~1/2 cup cubes"
        ),
        UsdaFoodReferenceEntry(
            id = "greek_yogurt_plain",
            displayName = "Plain Greek Yogurt",
            aliases = listOf("greek yogurt", "yogurt", "curd", "dahi"),
            category = FoodCategory.DAIRY,
            preparationState = PreparationState.RAW,
            kcalPer100g = 73f, proteinPer100g = 10.0f, carbsPer100g = 3.6f, fatPer100g = 1.9f,
            fiberPer100g = 0.0f, sugarPer100g = 3.6f, satFatPer100g = 1.2f,
            defaultServingGrams = 150f, defaultServingLabel = "1 small cup"
        ),

        // Vegetables (Cooked vs Raw)
        UsdaFoodReferenceEntry(
            id = "broccoli_cooked",
            displayName = "Broccoli (Steamed/Cooked)",
            aliases = listOf("broccoli", "steamed broccoli", "roasted broccoli"),
            category = FoodCategory.VEGETABLE,
            preparationState = PreparationState.STEAMED,
            kcalPer100g = 35f, proteinPer100g = 2.4f, carbsPer100g = 7.2f, fatPer100g = 0.4f,
            fiberPer100g = 3.3f, sugarPer100g = 1.4f, satFatPer100g = 0.1f,
            defaultServingGrams = 90f, defaultServingLabel = "~1 cup florets"
        ),
        UsdaFoodReferenceEntry(
            id = "mixed_veg_cooked",
            displayName = "Mixed Stir-Fry / Curry Vegetables",
            aliases = listOf("mixed vegetables", "sabzi", "tarkari", "stir fry vegetables", "vegetables"),
            category = FoodCategory.VEGETABLE,
            preparationState = PreparationState.COOKED,
            kcalPer100g = 72f, proteinPer100g = 2.6f, carbsPer100g = 10.5f, fatPer100g = 2.5f,
            fiberPer100g = 3.2f, sugarPer100g = 4.1f, satFatPer100g = 0.4f,
            defaultServingGrams = 120f, defaultServingLabel = "~1 cup"
        ),
        UsdaFoodReferenceEntry(
            id = "mixed_salad_greens",
            displayName = "Mixed Salad Greens (Raw)",
            aliases = listOf("salad", "lettuce", "mixed greens", "spinach", "arugula", "kale"),
            category = FoodCategory.VEGETABLE,
            preparationState = PreparationState.RAW,
            kcalPer100g = 18f, proteinPer100g = 1.5f, carbsPer100g = 3.3f, fatPer100g = 0.2f,
            fiberPer100g = 1.8f, sugarPer100g = 1.0f, satFatPer100g = 0.0f,
            defaultServingGrams = 80f, defaultServingLabel = "~2 cups raw"
        ),
        UsdaFoodReferenceEntry(
            id = "tomato_raw",
            displayName = "Fresh Tomato (Raw)",
            aliases = listOf("tomato", "cherry tomatoes", "tomatoes"),
            category = FoodCategory.VEGETABLE,
            preparationState = PreparationState.RAW,
            kcalPer100g = 18f, proteinPer100g = 0.9f, carbsPer100g = 3.9f, fatPer100g = 0.2f,
            fiberPer100g = 1.2f, sugarPer100g = 2.6f, satFatPer100g = 0.0f,
            defaultServingGrams = 75f, defaultServingLabel = "1 small tomato"
        ),
        UsdaFoodReferenceEntry(
            id = "cucumber_raw",
            displayName = "Cucumber (Raw)",
            aliases = listOf("cucumber", "sliced cucumber"),
            category = FoodCategory.VEGETABLE,
            preparationState = PreparationState.RAW,
            kcalPer100g = 15f, proteinPer100g = 0.7f, carbsPer100g = 3.6f, fatPer100g = 0.1f,
            fiberPer100g = 0.5f, sugarPer100g = 1.7f, satFatPer100g = 0.0f,
            defaultServingGrams = 60f, defaultServingLabel = "~1/2 cup sliced"
        ),

        // Fruits
        UsdaFoodReferenceEntry(
            id = "avocado_raw",
            displayName = "Avocado (Raw)",
            aliases = listOf("avocado", "sliced avocado", "guacamole"),
            category = FoodCategory.FRUIT,
            preparationState = PreparationState.RAW,
            kcalPer100g = 160f, proteinPer100g = 2.0f, carbsPer100g = 8.5f, fatPer100g = 14.7f,
            fiberPer100g = 6.7f, sugarPer100g = 0.7f, satFatPer100g = 2.1f,
            defaultServingGrams = 75f, defaultServingLabel = "1/2 medium avocado"
        ),
        UsdaFoodReferenceEntry(
            id = "banana_raw",
            displayName = "Banana (Raw)",
            aliases = listOf("banana", "sliced banana"),
            category = FoodCategory.FRUIT,
            preparationState = PreparationState.RAW,
            kcalPer100g = 89f, proteinPer100g = 1.1f, carbsPer100g = 22.8f, fatPer100g = 0.3f,
            fiberPer100g = 2.6f, sugarPer100g = 12.2f, satFatPer100g = 0.1f,
            defaultServingGrams = 118f, defaultServingLabel = "1 medium banana"
        ),
        UsdaFoodReferenceEntry(
            id = "apple_raw",
            displayName = "Apple (Raw)",
            aliases = listOf("apple", "sliced apple"),
            category = FoodCategory.FRUIT,
            preparationState = PreparationState.RAW,
            kcalPer100g = 52f, proteinPer100g = 0.3f, carbsPer100g = 13.8f, fatPer100g = 0.2f,
            fiberPer100g = 2.4f, sugarPer100g = 10.4f, satFatPer100g = 0.0f,
            defaultServingGrams = 150f, defaultServingLabel = "1 medium apple"
        ),
        UsdaFoodReferenceEntry(
            id = "mixed_berries_raw",
            displayName = "Mixed Berries (Raw)",
            aliases = listOf("berries", "blueberries", "strawberries", "raspberries"),
            category = FoodCategory.FRUIT,
            preparationState = PreparationState.RAW,
            kcalPer100g = 48f, proteinPer100g = 0.8f, carbsPer100g = 11.2f, fatPer100g = 0.3f,
            fiberPer100g = 3.0f, sugarPer100g = 7.4f, satFatPer100g = 0.0f,
            defaultServingGrams = 100f, defaultServingLabel = "~2/3 cup"
        ),

        // Oils, Butter & Dressings
        UsdaFoodReferenceEntry(
            id = "olive_oil",
            displayName = "Olive / Cooking Oil",
            aliases = listOf("olive oil", "oil", "cooking oil", "vegetable oil"),
            category = FoodCategory.SAUCE_OIL,
            preparationState = PreparationState.RAW,
            kcalPer100g = 884f, proteinPer100g = 0.0f, carbsPer100g = 0.0f, fatPer100g = 100.0f,
            fiberPer100g = 0.0f, sugarPer100g = 0.0f, satFatPer100g = 13.8f,
            defaultServingGrams = 10f, defaultServingLabel = "~2 tsp"
        ),
        UsdaFoodReferenceEntry(
            id = "vinaigrette_dressing",
            displayName = "Salad Vinaigrette Dressing",
            aliases = listOf("vinaigrette", "salad dressing", "dressing", "tahini dressing"),
            category = FoodCategory.SAUCE_OIL,
            preparationState = PreparationState.RAW,
            kcalPer100g = 320f, proteinPer100g = 0.5f, carbsPer100g = 8.0f, fatPer100g = 32.0f,
            fiberPer100g = 0.2f, sugarPer100g = 5.0f, satFatPer100g = 4.5f,
            defaultServingGrams = 20f, defaultServingLabel = "~1.5 tbsp"
        ),
        UsdaFoodReferenceEntry(
            id = "ghee_butter",
            displayName = "Butter / Ghee",
            aliases = listOf("ghee", "butter", "clarified butter"),
            category = FoodCategory.SAUCE_OIL,
            preparationState = PreparationState.COOKED,
            kcalPer100g = 876f, proteinPer100g = 0.3f, carbsPer100g = 0.0f, fatPer100g = 99.0f,
            fiberPer100g = 0.0f, sugarPer100g = 0.0f, satFatPer100g = 61.9f,
            defaultServingGrams = 10f, defaultServingLabel = "~2 tsp"
        ),

        // Nepali Cultural & Packaged Staples (Nepal DB Sync)
        UsdaFoodReferenceEntry(
            id = "nepali_dal_bhat_tarkari",
            displayName = "Nepali Dal Bhat & Tarkari Set",
            aliases = listOf("dal bhat", "daal bhaat", "thali", "nepali thali", "bhat tarkari"),
            category = FoodCategory.MIXED_DISH,
            preparationState = PreparationState.COOKED,
            kcalPer100g = 128f, proteinPer100g = 4.5f, carbsPer100g = 23.0f, fatPer100g = 1.9f,
            fiberPer100g = 3.1f, sugarPer100g = 1.4f, satFatPer100g = 0.4f,
            defaultServingGrams = 420f, defaultServingLabel = "1 standard thali"
        ),
        UsdaFoodReferenceEntry(
            id = "chicken_steam_momo",
            displayName = "Chicken Steam Momo (Nepali Dumplings)",
            aliases = listOf("momo", "steam momo", "chicken momo", "veg momo", "dumplings"),
            category = FoodCategory.MIXED_DISH,
            preparationState = PreparationState.STEAMED,
            kcalPer100g = 185f, proteinPer100g = 11.2f, carbsPer100g = 22.4f, fatPer100g = 5.4f,
            fiberPer100g = 1.4f, sugarPer100g = 1.2f, satFatPer100g = 1.5f,
            defaultServingGrams = 220f, defaultServingLabel = "1 plate (10 pcs)"
        ),
        UsdaFoodReferenceEntry(
            id = "sel_roti",
            displayName = "Sel Roti (Nepali Rice Ring)",
            aliases = listOf("sel roti", "selroti"),
            category = FoodCategory.GRAIN,
            preparationState = PreparationState.FRIED,
            kcalPer100g = 345f, proteinPer100g = 4.2f, carbsPer100g = 52.0f, fatPer100g = 13.5f,
            fiberPer100g = 1.1f, sugarPer100g = 16.0f, satFatPer100g = 5.2f,
            defaultServingGrams = 70f, defaultServingLabel = "1 medium ring"
        ),
        UsdaFoodReferenceEntry(
            id = "chiura_beaten_rice",
            displayName = "Chiura (Beaten / Flattened Rice)",
            aliases = listOf("chiura", "chura", "poha", "beaten rice", "baji"),
            category = FoodCategory.GRAIN,
            preparationState = PreparationState.RAW,
            kcalPer100g = 346f, proteinPer100g = 6.6f, carbsPer100g = 77.3f, fatPer100g = 1.2f,
            fiberPer100g = 2.1f, sugarPer100g = 0.5f, satFatPer100g = 0.3f,
            defaultServingGrams = 80f, defaultServingLabel = "1 medium katori"
        ),
        UsdaFoodReferenceEntry(
            id = "gundruk_sadeko",
            displayName = "Gundruk Sadeko (Fermented Greens)",
            aliases = listOf("gundruk", "sadeko", "gundruk ko jhol"),
            category = FoodCategory.VEGETABLE,
            preparationState = PreparationState.RAW,
            kcalPer100g = 68f, proteinPer100g = 5.8f, carbsPer100g = 7.4f, fatPer100g = 1.8f,
            fiberPer100g = 4.9f, sugarPer100g = 0.9f, satFatPer100g = 0.2f,
            defaultServingGrams = 80f, defaultServingLabel = "1 small bowl"
        ),
        UsdaFoodReferenceEntry(
            id = "sukuti_dried_meat",
            displayName = "Sukuti (Nepali Spiced Dried Meat)",
            aliases = listOf("sukuti", "buff sukuti", "chicken sukuti", "jerky"),
            category = FoodCategory.MEAT_POULTRY_FISH,
            preparationState = PreparationState.ROASTED,
            kcalPer100g = 295f, proteinPer100g = 46.0f, carbsPer100g = 3.2f, fatPer100g = 10.5f,
            fiberPer100g = 0.4f, sugarPer100g = 0.8f, satFatPer100g = 3.4f,
            defaultServingGrams = 65f, defaultServingLabel = "1 small plate"
        ),
        UsdaFoodReferenceEntry(
            id = "nepali_chiya_milk_tea",
            displayName = "Nepali Milk Tea (Chiya with Sugar)",
            aliases = listOf("chiya", "milk tea", "masala tea", "chai", "tea"),
            category = FoodCategory.DAIRY,
            preparationState = PreparationState.BOILED,
            kcalPer100g = 52f, proteinPer100g = 1.6f, carbsPer100g = 7.8f, fatPer100g = 1.6f,
            fiberPer100g = 0.0f, sugarPer100g = 7.4f, satFatPer100g = 1.0f,
            defaultServingGrams = 150f, defaultServingLabel = "1 cup (150ml)"
        ),
        UsdaFoodReferenceEntry(
            id = "wai_wai_noodles",
            displayName = "Wai Wai / Instant Noodles (Dry/Prepared)",
            aliases = listOf("wai wai", "waiwai", "current noodles", "rara", "instant noodles", "chowmein"),
            category = FoodCategory.GRAIN,
            preparationState = PreparationState.FRIED,
            kcalPer100g = 445f, proteinPer100g = 9.2f, carbsPer100g = 59.5f, fatPer100g = 18.8f,
            fiberPer100g = 2.4f, sugarPer100g = 2.8f, satFatPer100g = 8.9f,
            defaultServingGrams = 75f, defaultServingLabel = "1 packet (75g)"
        )
    )

    private data class OfflineBarcodeProduct(
        val barcodePrefixes: List<String>,
        val productName: String,
        val brand: String,
        val servingGrams: Float,
        val servingLabel: String,
        val kcal: Int,
        val protein: Float,
        val carbs: Float,
        val fat: Float,
        val fiber: Float,
        val sugar: Float,
        val satFat: Float,
        val category: FoodCategory,
        val novaGroup: Int,
        val ingredientsText: String
    )

    private val offlineNepaliCatalog = listOf(
        OfflineBarcodeProduct(
            barcodePrefixes = listOf("8901719110016", "890600953", "978000000001"),
            productName = "Wai Wai Quick / Classic Instant Noodles",
            brand = "CG Foods Nepal",
            servingGrams = 75f,
            servingLabel = "1 pack (75g)",
            kcal = 334, protein = 6.9f, carbs = 44.6f, fat = 14.1f,
            fiber = 1.8f, sugar = 2.1f, satFat = 6.7f,
            category = FoodCategory.GRAIN,
            novaGroup = 4,
            ingredientsText = "Refined wheat flour (Maida), Palm oil, Iodized salt, Onion powder, Flavor enhancer E621 (MSG), Artificial seasoning, TBHQ E319"
        ),
        OfflineBarcodeProduct(
            barcodePrefixes = listOf("8901491101837", "8901491"),
            productName = "Current Hot & Spicy Noodles / Snacks",
            brand = "Yashoda Foods Nepal",
            servingGrams = 100f,
            servingLabel = "1 pack (100g)",
            kcal = 460, protein = 9.0f, carbs = 60.0f, fat = 20.5f,
            fiber = 2.5f, sugar = 3.0f, satFat = 9.2f,
            category = FoodCategory.GRAIN,
            novaGroup = 4,
            ingredientsText = "Wheat flour, Refined palm oil, Chili spice blend, Flavor enhancer E621, Sodium benzoate E211, Artificial color E110"
        ),
        OfflineBarcodeProduct(
            barcodePrefixes = listOf("8901725113", "8901725"),
            productName = "DDC Standard Pasteurized Milk",
            brand = "Dairy Development Corporation Nepal",
            servingGrams = 250f,
            servingLabel = "1 glass (250ml)",
            kcal = 152, protein = 8.0f, carbs = 11.8f, fat = 8.0f,
            fiber = 0f, sugar = 11.8f, satFat = 5.0f,
            category = FoodCategory.DAIRY,
            novaGroup = 1,
            ingredientsText = "Fresh pasteurized cow & buffalo milk, natural milk lactose"
        ),
        OfflineBarcodeProduct(
            barcodePrefixes = listOf("890105885", "8901058"),
            productName = "Nestle / Everyday Dairy & Beverage",
            brand = "Nestle",
            servingGrams = 30f,
            servingLabel = "1 sachet (30g)",
            kcal = 142, protein = 4.8f, carbs = 18.0f, fat = 5.5f,
            fiber = 0f, sugar = 14.5f, satFat = 3.4f,
            category = FoodCategory.DAIRY,
            novaGroup = 3,
            ingredientsText = "Milk solids, Sugar, Corn syrup solids, Emulsifier E322 (Soy Lecithin)"
        )
    )

    fun findOfflineBarcode(barcode: String): FoodNutritionAnalysis? {
        val clean = barcode.trim().filter { it.isDigit() }
        if (clean.isBlank()) return null
        val match = offlineNepaliCatalog.firstOrNull { entry ->
            entry.barcodePrefixes.any { prefix -> clean == prefix || clean.startsWith(prefix) }
        } ?: return null

        val item = DetectedFoodItem(
            name = "${match.brand} — ${match.productName}",
            category = match.category,
            preparationState = PreparationState.COOKED,
            preparationMethod = "Offline Nepal DB • Barcode $clean",
            estimatedGrams = match.servingGrams,
            servingDescription = match.servingLabel,
            isWeightUncertain = false,
            confidence = 0.96f,
            isUncertain = false,
            caloriesKcal = match.kcal,
            proteinGrams = match.protein,
            carbsGrams = match.carbs,
            fatGrams = match.fat,
            fiberGrams = match.fiber,
            sugarGrams = match.sugar,
            saturatedFatGrams = match.satFat,
            referenceSource = "NEXORA Offline Nepal Product DB"
        )

        return FoodNutritionCalculator.buildMealFromItems(
            mealName = "${match.brand} — ${match.productName}",
            rawItems = listOf(item),
            vitamins = listOf("Offline DB Verified"),
            minerals = listOf("Serving: ${match.servingLabel}"),
            healthScore = if (match.novaGroup >= 4) 44 else 82,
            summary = "Loaded instantaneously from NEXORA Offline Nepal Product Database ($clean).",
            rickyTip = if (match.novaGroup >= 4) {
                "Ultra-processed snack detected (NOVA 4). Balance with fresh vegetables, egg, or extra water."
            } else {
                "Clean whole/minimally processed staple."
            },
            scanSourceMode = "Offline Barcode DB",
            detectedBarcode = clean,
            ingredientsSummary = match.ingredientsText,
            novaGroupHint = match.novaGroup
        )
    }

    fun createItemFromReference(entry: UsdaFoodReferenceEntry, grams: Float = entry.defaultServingGrams): DetectedFoodItem {
        val factor = grams.coerceAtLeast(1f) / 100f
        val protein = FoodNutritionCalculator.round1(entry.proteinPer100g * factor)
        val carbs = FoodNutritionCalculator.round1(entry.carbsPer100g * factor)
        val fat = FoodNutritionCalculator.round1(entry.fatPer100g * factor)
        val fiber = FoodNutritionCalculator.round1(entry.fiberPer100g * factor)
        val sugar = FoodNutritionCalculator.round1(entry.sugarPer100g * factor)
        val satFat = FoodNutritionCalculator.round1(entry.satFatPer100g * factor)
        val kcal = (entry.kcalPer100g * factor).roundToInt()

        return FoodNutritionCalculator.sanitizeAndValidateItem(
            DetectedFoodItem(
                name = entry.displayName,
                category = entry.category,
                preparationState = entry.preparationState,
                preparationMethod = entry.preparationState.label,
                estimatedGrams = FoodNutritionCalculator.round1(grams),
                servingDescription = entry.defaultServingLabel,
                isWeightUncertain = false,
                confidence = 1.0f,
                isUncertain = false,
                caloriesKcal = kcal,
                proteinGrams = protein,
                carbsGrams = carbs,
                fatGrams = fat,
                fiberGrams = fiber,
                sugarGrams = sugar,
                saturatedFatGrams = satFat,
                referenceSource = "USDA + Nepal Food DB",
                isUserEdited = true
            )
        ).first
    }

    fun search(query: String): List<UsdaFoodReferenceEntry> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return entries
        return entries.filter { entry ->
            entry.displayName.lowercase().contains(q) ||
                entry.aliases.any { it.contains(q) } ||
                entry.category.displayName.lowercase().contains(q)
        }
    }

    fun findBestMatch(name: String, prepState: PreparationState = PreparationState.UNKNOWN): UsdaFoodReferenceEntry? {
        val q = name.trim().lowercase()
        if (q.isBlank()) return null

        val exactOrAliasMatches = entries.filter { entry ->
            entry.displayName.lowercase() == q ||
                entry.aliases.any { alias -> q.contains(alias) || alias.contains(q) }
        }
        if (exactOrAliasMatches.isEmpty()) return null

        return exactOrAliasMatches.firstOrNull { it.preparationState == prepState }
            ?: exactOrAliasMatches.first()
    }
}
