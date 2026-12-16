package com.example.ui.screens.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DailyWellnessLog
import com.example.data.model.HabitItem
import com.example.data.model.LoggedMealItem
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.NexoraCardBackground
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import com.example.ui.theme.NexoraSuccessGreen
import com.example.ui.theme.NexoraTextSecondary
import com.example.ui.theme.NexoraTextWhite
import com.example.ui.theme.NexoraWarningAmber
import com.example.util.WellnessAnalyticsEngine
import java.util.Locale

@Composable
fun WellnessAnalyticsSection(
    wellnessLogs: List<DailyWellnessLog>,
    habits: List<HabitItem>,
    meals: List<LoggedMealItem>,
    weeklyStepHistory: List<Pair<String, Int>>
) {
    val strings = LocalAppStrings.current
    val summary = remember(wellnessLogs, habits, meals, weeklyStepHistory) {
        WellnessAnalyticsEngine.analyzeLast7Days(
            wellnessLogs = wellnessLogs,
            habits = habits,
            meals = meals,
            weeklyStepHistory = weeklyStepHistory
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = strings.wellnessAnalyticsTitle.uppercase(Locale.US),
            color = NexoraTextWhite,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )

        // 7-Day Averages Row
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wellness_analytics_card")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.NightlightRound,
                            contentDescription = null,
                            tint = Color(0xFFA5B4FC),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "7-Day Sleep, Mood & Habit Trend",
                            color = NexoraTextWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "Peak: ${summary.bestWeekdayLabel}",
                        color = NexoraSuccessGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // 3 summary metric chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryMiniTile(
                        label = "Avg Sleep",
                        value = if (summary.avgSleepHours > 0f) "${summary.avgSleepHours}h" else "--",
                        accent = Color(0xFFA5B4FC),
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMiniTile(
                        label = "Avg Water",
                        value = if (summary.avgWaterMl > 0) "${summary.avgWaterMl} ml" else "--",
                        accent = Color(0xFF38BDF8),
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMiniTile(
                        label = "Avg Intake",
                        value = if (summary.avgCalories > 0) "${summary.avgCalories} kcal" else "--",
                        accent = NexoraWarningAmber,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Multi-series Compose Canvas chart: bars = Sleep Hours, line = Habit check-ins
                val maxHabits = (summary.points.maxOfOrNull { it.habitsCompleted } ?: 1).coerceAtLeast(1)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                ) {
                    val count = summary.points.size.coerceAtLeast(1)
                    val slotW = size.width / count
                    val barW = (slotW * 0.42f).coerceAtLeast(12f)
                    val chartH = size.height - 12f
                    val linePath = Path()

                    summary.points.forEachIndexed { idx, pt ->
                        val cx = idx * slotW + slotW / 2f
                        val sleepFrac = (pt.sleepHours / 10f).coerceIn(0f, 1f)
                        val barH = chartH * sleepFrac
                        if (barH > 0f) {
                            drawRoundRect(
                                color = Color(0xFF6366F1).copy(alpha = 0.55f),
                                topLeft = Offset(cx - barW / 2f, chartH - barH),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(8f, 8f)
                            )
                        }

                        val habitY = chartH - (chartH * (pt.habitsCompleted.toFloat() / maxHabits.toFloat()).coerceIn(0f, 1f))
                        if (idx == 0) {
                            linePath.moveTo(cx, habitY)
                        } else {
                            linePath.lineTo(cx, habitY)
                        }
                    }

                    drawPath(
                        path = linePath,
                        color = Color(0xFF10B981),
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )

                    summary.points.forEachIndexed { idx, pt ->
                        val cx = idx * slotW + slotW / 2f
                        val habitY = chartH - (chartH * (pt.habitsCompleted.toFloat() / maxHabits.toFloat()).coerceIn(0f, 1f))
                        drawCircle(
                            color = Color(0xFF10B981),
                            radius = 7f,
                            center = Offset(cx, habitY)
                        )
                    }
                }

                // Day labels + Mood emojis
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    summary.points.forEach { pt ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(pt.moodEmoji, fontSize = 13.sp)
                            Text(pt.dayLabel, fontSize = 10.sp, color = NexoraTextSecondary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Legend
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = Color(0xFF6366F1), label = "Sleep Hours")
                    LegendDot(color = NexoraSuccessGreen, label = "Habits Done")
                    Text("• Mood Row Below", fontSize = 10.sp, color = NexoraTextSecondary)
                }
            }
        }

        // Pattern Insights cards
        summary.insights.forEach { insight ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (insight.isPositive) NexoraPurpleHighlight.copy(alpha = 0.35f) else NexoraWarningAmber.copy(alpha = 0.4f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(NexoraPurplePrimary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Insights,
                                contentDescription = null,
                                tint = NexoraPurpleHighlight,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = insight.title,
                                color = NexoraTextWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = insight.detail,
                                color = NexoraTextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (insight.isPositive) NexoraSuccessGreen.copy(alpha = 0.16f)
                                else NexoraWarningAmber.copy(alpha = 0.16f)
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = insight.impactBadge,
                            color = if (insight.isPositive) NexoraSuccessGreen else NexoraWarningAmber,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMiniTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(NexoraCardBackground)
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, fontSize = 10.sp, color = NexoraTextSecondary)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, fontSize = 13.sp, color = accent, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, fontSize = 10.sp, color = NexoraTextSecondary)
    }
}
