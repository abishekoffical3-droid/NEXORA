package com.example.ui.screens.food

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.DetectedFoodItem
import com.example.ai.FoodNutritionAnalysis
import com.example.ai.FoodSafetyAndDietEngine
import com.example.ai.NutritionGoalProfile
import com.example.data.model.LoggedMealItem
import com.example.data.repository.NexoraPreferences
import com.example.ui.components.GlassCard
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraNeonPurpleGlow
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import com.example.ui.theme.NexoraSuccessGreen
import com.example.ui.theme.NexoraWarningAmber
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoodNutritionDashboardCards(
    food: FoodNutritionAnalysis,
    loggedMeals: List<LoggedMealItem> = emptyList(),
    preferences: NexoraPreferences = NexoraPreferences(),
    selectedGoalProfile: NutritionGoalProfile = NutritionGoalProfile.BALANCED,
    onSelectGoalProfile: (NutritionGoalProfile) -> Unit = {},
    onEditItem: (DetectedFoodItem) -> Unit,
    onDeleteItem: (String) -> Unit,
    onOpenAddItem: () -> Unit,
    onLogMeal: () -> Unit
) {
    var selectedMood by remember { mutableStateOf("Focused / Energetic") }
    val nutrientGaps = remember(loggedMeals, food, preferences) {
        FoodSafetyAndDietEngine.computeDailyNutrientGaps(loggedMeals, food, preferences)
    }
    val moodSuggestion = remember(selectedMood) {
        FoodSafetyAndDietEngine.suggestForMood(selectedMood)
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1. No Food Detected Honest Card
        if (!food.foodDetected || food.items.isEmpty()) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = NexoraWarningAmber.copy(alpha = 0.5f)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "No food detected",
                            tint = NexoraWarningAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "No Recognizable Food Verified",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = food.noFoodReason
                            ?: "No clear food ingredients were visible. Improve lighting, center the bowl/plate, or add items manually.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    food.imageQuality?.advisory?.let { adv ->
                        Text(
                            text = "Lighting note: $adv",
                            color = NexoraWarningAmber,
                            fontSize = 12.sp
                        )
                    }
                    Button(
                        onClick = onOpenAddItem,
                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Food Items Manually (USDA / Nepal DB)", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
            return
        }

        // 2. Custom Goal Profile Switcher (Dynamically adjusts Health Score & Grade A/B/C/D)
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "PERSONAL NUTRITION GOAL",
                    color = NexoraPurpleHighlight,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NutritionGoalProfile.entries.forEach { goal ->
                        val active = goal == selectedGoalProfile
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (active) NexoraPurplePrimary else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    1.dp,
                                    if (active) NexoraPurpleHighlight else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectGoalProfile(goal) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = goal.label,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // 3. Hero Totals, Food Grade (A/B/C/D) & Confidence Header Card
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = food.foodName,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${food.portionSize} • ${food.scanSourceMode}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val gradeColor = when (food.foodGrade) {
                            "A" -> NexoraSuccessGreen
                            "B" -> NexoraPurpleHighlight
                            "C" -> NexoraWarningAmber
                            else -> NexoraErrorRed
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(gradeColor.copy(alpha = 0.2f))
                                .border(1.dp, gradeColor, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Grade ${food.foodGrade}",
                                color = gradeColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(NexoraNeonPurpleGlow.copy(alpha = 0.2f))
                                .border(1.dp, NexoraNeonPurpleGlow, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${food.calories} kcal",
                                color = NexoraPurpleHighlight,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val confPct = food.confidencePct
                    val confColor = when {
                        confPct >= 80 -> NexoraSuccessGreen
                        confPct >= 60 -> NexoraWarningAmber
                        else -> NexoraErrorRed
                    }
                    StatusPill(text = "$confPct% Sure", color = confColor)

                    val novaColor = when (food.novaGroup) {
                        1 -> NexoraSuccessGreen
                        2, 3 -> NexoraWarningAmber
                        else -> NexoraErrorRed
                    }
                    val novaLabel = when (food.novaGroup) {
                        1 -> "NOVA 1 Whole Food"
                        2 -> "NOVA 2 Culinary"
                        3 -> "NOVA 3 Processed"
                        else -> "NOVA 4 Ultra-Processed"
                    }
                    StatusPill(text = novaLabel, color = novaColor)

                    StatusPill(text = "Score ${food.healthScore}/100", color = NexoraPurpleHighlight)

                    if (food.freshnessEstimate.isNotBlank()) {
                        StatusPill(text = food.freshnessEstimate, color = Color(0xFF38BDF8))
                    }

                    if (food.autoCorrectionApplied) {
                        StatusPill(text = "AI Auto-Corrected", color = NexoraSuccessGreen)
                    }

                    food.atwaterValidation?.let { av ->
                        StatusPill(
                            text = if (av.wasReconciled) "Atwater Reconciled" else "4-4-9 Verified",
                            color = if (av.isWithinTolerance || av.wasReconciled) NexoraSuccessGreen else NexoraWarningAmber
                        )
                    }
                }

                if (food.portionConfidenceNote.isNotBlank()) {
                    Text(
                        text = "Portion AI: ${food.portionConfidenceNote}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }

                // Red Allergen Warning Banner
                if (food.allergens.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NexoraErrorRed.copy(alpha = 0.14f))
                            .border(1.dp, NexoraErrorRed.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Allergen alert",
                                tint = NexoraErrorRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ALLERGEN ALERT: Contains ${food.allergens.joinToString(", ")}",
                                color = NexoraErrorRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (food.uncertainItemsSummary.isNotEmpty() || food.imageQuality?.advisory != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NexoraWarningAmber.copy(alpha = 0.12f))
                            .border(1.dp, NexoraWarningAmber.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = NexoraWarningAmber,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Portion & Visual Uncertainty Notes",
                                    color = NexoraWarningAmber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            food.imageQuality?.advisory?.let { adv ->
                                Text(text = "• $adv", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                            }
                            food.uncertainItemsSummary.take(4).forEach { note ->
                                Text(text = "• $note", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }

        // 4. Safety, Additive Danger Meter & Diet Compatibility Card
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = NexoraPurpleHighlight,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SAFETY, ADDITIVES & DIET COMPATIBILITY",
                        color = NexoraPurpleHighlight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                if (food.dietCompatibility.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        food.dietCompatibility.forEach { (diet, ok) ->
                            StatusPill(
                                text = if (ok) "✓ $diet" else "✕ $diet",
                                color = if (ok) NexoraSuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (food.additives.isEmpty()) {
                    Text(
                        text = "Additive Danger Meter: Clean (No high-risk synthetic preservatives or artificial dyes flagged)",
                        color = NexoraSuccessGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                } else {
                    Text(
                        text = "Additive Danger Meter (${food.additives.size} flagged):",
                        color = NexoraWarningAmber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    food.additives.forEach { add ->
                        val riskColor = when (add.riskLevel) {
                            "HIGH" -> NexoraErrorRed
                            "MEDIUM" -> NexoraWarningAmber
                            else -> Color(0xFF38BDF8)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(riskColor.copy(alpha = 0.1f))
                                .border(1.dp, riskColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(8.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "[${add.riskLevel} RISK] ${add.code} — ${add.name}",
                                    color = riskColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (add.note.isNotBlank()) {
                                    Text(
                                        text = add.note,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }

                if (food.ingredientsSummary.isNotBlank()) {
                    Text(
                        text = "Ingredients / OCR: ${food.ingredientsSummary}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            }
        }

        // 5. Macro Summary + Sugar Differentiation (Added vs Natural) + Donut Chart
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "MACRONUTRIENT & SUGAR BREAKDOWN",
                    color = NexoraPurpleHighlight,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )

                MacroCalorieDonutChart(
                    totalCalories = food.calories,
                    proteinGrams = food.proteinGrams,
                    carbsGrams = food.carbsGrams,
                    fatGrams = food.fatsGrams
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NutrientMiniCard("PROTEIN", "${food.proteinGrams}g", NexoraSuccessGreen, Modifier.weight(1f))
                    NutrientMiniCard("CARBS", "${food.carbsGrams}g", NexoraWarningAmber, Modifier.weight(1f))
                    NutrientMiniCard("TOTAL FAT", "${food.fatsGrams}g", NexoraPurpleHighlight, Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NutrientMiniCard("FIBER", "${food.fiberGrams}g", Color(0xFF38BDF8), Modifier.weight(1f))
                    NutrientMiniCard("ADDED SUGAR", "${food.addedSugarGrams}g", NexoraErrorRed, Modifier.weight(1f))
                    NutrientMiniCard("NATURAL SUG", "${food.naturalSugarGrams}g", NexoraSuccessGreen, Modifier.weight(1f))
                }

                food.atwaterValidation?.let { av ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = NexoraSuccessGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = av.note,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 6. Daily Nutrient Gap Detector & Mood-Based Smart Food Advisor
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = null,
                        tint = NexoraPurpleHighlight,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "DAILY NUTRIENT GAPS & MOOD COACH",
                        color = NexoraPurpleHighlight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                nutrientGaps.forEach { gap ->
                    val gapColor = when (gap.severity) {
                        "ALERT" -> NexoraErrorRed
                        "WARNING" -> NexoraWarningAmber
                        else -> NexoraSuccessGreen
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(gapColor.copy(alpha = 0.1f))
                            .border(1.dp, gapColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(text = gap.title, color = gapColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(text = gap.detail, color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp)
                        }
                    }
                }

                Text(
                    text = "How are you feeling right now? Tap for healthy Nepali-smart food picks:",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Focused / Energetic", "Low Mood", "Stressed", "Tired", "Craving Sweets").forEach { mood ->
                        val active = mood == selectedMood
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) NexoraPurplePrimary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { selectedMood = mood }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mood,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = moodSuggestion.headline,
                            color = NexoraPurpleHighlight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Best Picks: ${moodSuggestion.foods.joinToString(" • ")}",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 11.sp
                        )
                        Text(
                            text = moodSuggestion.whyItWorks,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        // 7. Per-Item Calorie Contribution Chart & Editable Detected Food Items
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DETECTED INGREDIENTS (${food.items.size})",
                            color = NexoraPurpleHighlight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Tap edit to auto-correct portions (AI learns for next scan)",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }

                    Button(
                        onClick = onOpenAddItem,
                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("add_food_item_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add food item", modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                PerItemCalorieBarChart(items = food.items)

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    food.items.forEach { item ->
                        DetectedFoodItemRow(
                            item = item,
                            canDelete = food.items.size > 1,
                            onEdit = { onEditItem(item) },
                            onDelete = { onDeleteItem(item.id) }
                        )
                    }
                }
            }
        }

        // 8. Vitamins, Minerals, Summary & Log Action
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (food.vitamins.isNotEmpty() || food.minerals.isNotEmpty()) {
                    Text(
                        text = "KEY VITAMINS & MINERALS",
                        color = NexoraPurpleHighlight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        (food.vitamins + food.minerals).forEach { nutrient ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = nutrient,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                if (food.summary.isNotBlank() || food.rickyTip.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(NexoraPurplePrimary.copy(alpha = 0.12f))
                            .border(1.dp, NexoraPurplePrimary.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = NexoraPurpleHighlight,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "NUTRITION INSIGHT",
                                    color = NexoraPurpleHighlight,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (food.summary.isNotBlank()) {
                                Text(
                                    text = food.summary,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp
                                )
                            }
                            if (food.rickyTip.isNotBlank()) {
                                Text(
                                    text = food.rickyTip,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onLogMeal,
                    colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("log_meal_button")
                ) {
                    Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Log Meal to NEXORA", color = Color.White, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "Nutrition estimates follow USDA FoodData Central, ICMR-NIN & Atwater formulas for informational wellness tracking only.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetectedFoodItemRow(
    item: DetectedFoodItem,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val confPct = (item.confidence * 100f).roundToInt()
    val borderColor = if (item.isUncertain || item.isWeightUncertain) {
        NexoraWarningAmber.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outline
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${item.estimatedGrams.roundToInt()}g (${item.servingDescription}) • ${item.preparationMethod.ifBlank { item.preparationState.label }}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${item.caloriesKcal} kcal",
                    color = NexoraPurpleHighlight,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_food_item_${item.name}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit ${item.name}",
                        tint = NexoraPurpleHighlight,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remove ${item.name}",
                            tint = NexoraErrorRed.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            StatusPill(text = item.category.displayName, color = NexoraPurpleHighlight)
            StatusPill(
                text = if (item.isUserEdited) "Edited" else "$confPct% Sure",
                color = when {
                    item.isUserEdited || confPct >= 80 -> NexoraSuccessGreen
                    confPct >= 60 -> NexoraWarningAmber
                    else -> NexoraErrorRed
                }
            )
            if (item.isWeightUncertain && item.weightRangeGrams.isNotBlank()) {
                StatusPill(text = "Weight ~${item.weightRangeGrams}", color = NexoraWarningAmber)
            } else if (item.isUncertain) {
                StatusPill(text = "Uncertain ID", color = NexoraWarningAmber)
            }
        }

        Text(
            text = "P: ${item.proteinGrams}g  •  C: ${item.carbsGrams}g  •  F: ${item.fatGrams}g  •  Fib: ${item.fiberGrams}g  •  Sug: ${item.sugarGrams}g  •  SatF: ${item.saturatedFatGrams}g",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun NutrientMiniCard(
    label: String,
    amount: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = label, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = amount, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    color: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
