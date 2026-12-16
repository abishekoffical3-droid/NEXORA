package com.example.ui.screens.food

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LoggedMealItem
import com.example.data.repository.NexoraPreferences
import com.example.data.repository.NutritionTargetCalculator
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import com.example.ui.theme.NexoraSuccessGreen
import com.example.ui.theme.NexoraWarningAmber
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun DailyCalorieBudgetCard(
    loggedMeals: List<LoggedMealItem>,
    preferences: NexoraPreferences,
    stepsCaloriesBurned: Int,
    onOpenTargetsDialog: () -> Unit,
    onOpenMealHistory: () -> Unit
) {
    val strings = LocalAppStrings.current
    val todayStr = remember { LocalDate.now().toString() }
    val todaysMeals = remember(loggedMeals, todayStr) {
        loggedMeals.filter { it.date == todayStr }
    }
    val consumedKcal = todaysMeals.sumOf { it.calories }
    val consumedProtein = todaysMeals.sumOf { it.proteinGrams.toDouble() }.roundToInt()
    val consumedCarbs = todaysMeals.sumOf { it.carbsGrams.toDouble() }.roundToInt()
    val consumedFat = todaysMeals.sumOf { it.fatsGrams.toDouble() }.roundToInt()

    val targetKcal = preferences.dailyCalorieTarget.coerceAtLeast(1000)
    val netBalance = consumedKcal - stepsCaloriesBurned
    val progress = (consumedKcal.toFloat() / targetKcal.toFloat()).coerceIn(0f, 1f)
    val overBudget = consumedKcal > targetKcal

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_calorie_budget_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.dailyCalorieBudgetTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$consumedKcal / $targetKcal kcal • Burned $stepsCaloriesBurned kcal • Net $netBalance kcal",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onOpenMealHistory,
                        modifier = Modifier.size(36.dp).testTag("open_meal_history_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = strings.mealHistoryTitle,
                            tint = NexoraPurpleHighlight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenTargetsDialog,
                        modifier = Modifier.size(36.dp).testTag("edit_nutrition_targets_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = strings.editGoalsLabel,
                            tint = NexoraPurpleHighlight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (overBudget) NexoraWarningAmber else NexoraSuccessGreen,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BudgetMacroChip(
                    label = "Protein",
                    value = "${consumedProtein}/${preferences.dailyProteinTargetGrams}g",
                    color = NexoraSuccessGreen,
                    modifier = Modifier.weight(1f)
                )
                BudgetMacroChip(
                    label = "Carbs",
                    value = "${consumedCarbs}/${preferences.dailyCarbsTargetGrams}g",
                    color = NexoraWarningAmber,
                    modifier = Modifier.weight(1f)
                )
                BudgetMacroChip(
                    label = "Fat",
                    value = "${consumedFat}/${preferences.dailyFatTargetGrams}g",
                    color = NexoraPurpleHighlight,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BudgetMacroChip(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, color.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
            .padding(vertical = 6.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, fontSize = 10.sp, color = color, fontWeight = FontWeight.Bold)
        Text(text = value, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun MealHistoryDialog(
    meals: List<LoggedMealItem>,
    onDeleteMeal: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val today = remember { LocalDate.now().toString() }
    val todayKcal = meals.filter { it.date == today }.sumOf { it.calories }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(strings.mealHistoryTitle, fontWeight = FontWeight.Bold)
                Text(
                    text = "Today: $todayKcal kcal • Total logged: ${meals.size} meals",
                    fontSize = 12.sp,
                    color = NexoraPurpleHighlight
                )
            }
        },
        text = {
            if (meals.isEmpty()) {
                Text(
                    text = "No meals logged yet. Scan a plate, scan a barcode, or log a manual USDA meal to track your daily calorie budget.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(meals, key = { it.id }) { meal ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = meal.foodName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${meal.date} • ${meal.source} • ${meal.calories} kcal",
                                    fontSize = 11.sp,
                                    color = NexoraPurpleHighlight,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "P: ${meal.proteinGrams.roundToInt()}g  C: ${meal.carbsGrams.roundToInt()}g  F: ${meal.fatsGrams.roundToInt()}g  Fib: ${meal.fiberGrams.roundToInt()}g",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onDeleteMeal(meal.id) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete meal",
                                    tint = NexoraErrorRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun NutritionTargetsDialog(
    preferences: NexoraPreferences,
    onSave: (calories: Int, protein: Int, carbs: Int, fat: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var calInput by remember { mutableStateOf(preferences.dailyCalorieTarget.toString()) }
    var protInput by remember { mutableStateOf(preferences.dailyProteinTargetGrams.toString()) }
    var carbsInput by remember { mutableStateOf(preferences.dailyCarbsTargetGrams.toString()) }
    var fatInput by remember { mutableStateOf(preferences.dailyFatTargetGrams.toString()) }

    var showCalculator by remember { mutableStateOf(false) }
    var weightInput by remember { mutableStateOf("68") }
    var heightInput by remember { mutableStateOf("170") }
    var ageInput by remember { mutableStateOf("24") }
    var isMale by remember { mutableStateOf(true) }
    var goalOffset by remember { mutableIntStateOf(0) } // -350 cut, 0 maintain, +300 gain

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Daily Calorie & Macro Targets", fontWeight = FontWeight.Bold)
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedButton(
                        onClick = { showCalculator = !showCalculator },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (showCalculator) "Hide BMR/TDEE Calculator" else "Auto-Calculate via BMR / TDEE", fontSize = 12.sp)
                    }
                }

                if (showCalculator) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = weightInput,
                                    onValueChange = { weightInput = it.filter { c -> c.isDigit() || c == '.' } },
                                    label = { Text("Weight (kg)", fontSize = 11.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = heightInput,
                                    onValueChange = { heightInput = it.filter { c -> c.isDigit() || c == '.' } },
                                    label = { Text("Height (cm)", fontSize = 11.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = ageInput,
                                    onValueChange = { ageInput = it.filter { c -> c.isDigit() } },
                                    label = { Text("Age", fontSize = 11.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(0.8f)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(true to "Male", false to "Female").forEach { (m, label) ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isMale == m) NexoraPurplePrimary else MaterialTheme.colorScheme.surface)
                                            .clickable { isMale = m }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(label, fontSize = 11.sp, color = if (isMale == m) Color.White else MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(-350 to "Fat Loss", 0 to "Maintain", 300 to "Muscle Gain").forEach { (offset, label) ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (goalOffset == offset) NexoraPurplePrimary else MaterialTheme.colorScheme.surface)
                                            .clickable { goalOffset = offset }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(label, fontSize = 10.sp, color = if (goalOffset == offset) Color.White else MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val rec = NutritionTargetCalculator.computeRecommendedMacros(
                                        weightKg = weightInput.toFloatOrNull() ?: 68f,
                                        heightCm = heightInput.toFloatOrNull() ?: 170f,
                                        age = ageInput.toIntOrNull() ?: 24,
                                        isMale = isMale,
                                        goalOffsetKcal = goalOffset
                                    )
                                    calInput = rec.caloriesKcal.toString()
                                    protInput = rec.proteinGrams.toString()
                                    carbsInput = rec.carbsGrams.toString()
                                    fatInput = rec.fatGrams.toString()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Apply Recommended Targets", fontSize = 12.sp, color = Color.White)
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = calInput,
                        onValueChange = { calInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Daily Calories (kcal)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = protInput,
                            onValueChange = { protInput = it.filter { c -> c.isDigit() } },
                            label = { Text("Protein (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = carbsInput,
                            onValueChange = { carbsInput = it.filter { c -> c.isDigit() } },
                            label = { Text("Carbs (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = fatInput,
                            onValueChange = { fatInput = it.filter { c -> c.isDigit() } },
                            label = { Text("Fat (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        calInput.toIntOrNull() ?: 2200,
                        protInput.toIntOrNull() ?: 120,
                        carbsInput.toIntOrNull() ?: 250,
                        fatInput.toIntOrNull() ?: 70
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary)
            ) {
                Text("Save Targets", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ManualBarcodeLookupDialog(
    onLookup: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.QrCode2, contentDescription = null, tint = NexoraPurpleHighlight)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Enter Product Barcode", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Type the EAN-13, EAN-8, or UPC number printed under the barcode to pull verified OpenFoodFacts nutrition.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Barcode Digits (e.g. 5449000000996)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manual_barcode_input")
                )
            }
        },
        confirmButton = {
            Button(
                enabled = code.length >= 6,
                onClick = { onLookup(code) },
                colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary)
            ) {
                Text("Lookup Nutrition", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
