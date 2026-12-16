package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.Locale

enum class MilestoneCardType {
    STEPS,
    STREAK,
    NUTRITION
}

object ShareCardGenerator {

    fun generateAndShareMilestoneCard(
        context: Context,
        cardType: MilestoneCardType,
        userName: String,
        primaryValue: String,
        primaryLabel: String,
        secondaryStatA: Pair<String, String>,
        secondaryStatB: Pair<String, String>,
        progressRatio: Float,
        streakDays: Int
    ): Boolean {
        return try {
            val width = 1080
            val height = 1350
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            drawCardBackground(canvas, width, height, cardType)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#C4B5FD")
                textSize = 38f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                letterSpacing = 0.12f
            }
            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 62f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#94A3B8")
                textSize = 32f
            }

            canvas.drawText("NEXORA V2.0 MILESTONE", 84f, 128f, titlePaint)
            canvas.drawText("NEXORA", 84f, 200f, brandPaint)
            canvas.drawText("${userName.ifBlank { "Achiever" }} • ${LocalDate.now()}", 84f, 250f, subPaint)

            // Center progress ring
            val cx = width / 2f
            val cy = 540f
            val radius = 210f
            val ringRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)

            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 34f
                color = Color.parseColor("#2A2245")
            }
            canvas.drawArc(ringRect, 0f, 360f, false, trackPaint)

            val accentStart = when (cardType) {
                MilestoneCardType.STEPS -> Color.parseColor("#8B5CF6")
                MilestoneCardType.STREAK -> Color.parseColor("#F59E0B")
                MilestoneCardType.NUTRITION -> Color.parseColor("#10B981")
            }
            val accentEnd = when (cardType) {
                MilestoneCardType.STEPS -> Color.parseColor("#38BDF8")
                MilestoneCardType.STREAK -> Color.parseColor("#EF4444")
                MilestoneCardType.NUTRITION -> Color.parseColor("#A78BFA")
            }

            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 34f
                strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(
                    ringRect.left, ringRect.top, ringRect.right, ringRect.bottom,
                    accentStart, accentEnd, Shader.TileMode.CLAMP
                )
            }
            canvas.drawArc(ringRect, -90f, 360f * progressRatio.coerceIn(0.05f, 1f), false, arcPaint)

            val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 86f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val heroLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#C4B5FD")
                textSize = 32f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(primaryValue, cx, cy + 20f, heroPaint)
            canvas.drawText(primaryLabel.uppercase(Locale.US), cx, cy + 72f, heroLabelPaint)

            // Secondary stat cards
            drawStatTile(canvas, 84f, 840f, 430f, 200f, secondaryStatA.first, secondaryStatA.second, accentStart)
            drawStatTile(canvas, 566f, 840f, 430f, 200f, secondaryStatB.first, secondaryStatB.second, accentEnd)

            // Streak badge footer
            drawStatTile(
                canvas,
                84f,
                1080f,
                912f,
                140f,
                "ACTIVE DISCIPLINE STREAK",
                "$streakDays Days Unbroken",
                Color.parseColor("#F59E0B")
            )

            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 26f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Tracked live with NEXORA • Discipline, Health & Nutrition OS", cx, 1290f, footerPaint)

            val shareDir = File(context.cacheDir, "shares").apply { mkdirs() }
            val imageFile = File(shareDir, "nexora_milestone_${System.currentTimeMillis()}.png")
            FileOutputStream(imageFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                imageFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "My NEXORA milestone: $primaryValue ($primaryLabel) — $streakDays day streak!"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(
                Intent.createChooser(shareIntent, "Share NEXORA Milestone Card").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun drawCardBackground(canvas: Canvas, width: Int, height: Int, cardType: MilestoneCardType) {
        val topColor = Color.parseColor("#0B0B16")
        val bottomColor = when (cardType) {
            MilestoneCardType.STEPS -> Color.parseColor("#1D1148")
            MilestoneCardType.STREAK -> Color.parseColor("#2B132D")
            MilestoneCardType.NUTRITION -> Color.parseColor("#0E2925")
        }
        val bgPaint = Paint().apply {
            shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), topColor, bottomColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.parseColor("#4C1D95")
        }
        canvas.drawRoundRect(RectF(28f, 28f, width - 28f, height - 28f), 48f, 48f, borderPaint)
    }

    private fun drawStatTile(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        label: String,
        value: String,
        accentColor: Int
    ) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18182C")
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = accentColor
        }
        val rect = RectF(x, y, x + w, y + h)
        canvas.drawRoundRect(rect, 30f, 30f, fillPaint)
        canvas.drawRoundRect(rect, 30f, 30f, strokePaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(label, x + 32f, y + 62f, labelPaint)
        canvas.drawText(value, x + 32f, y + 126f, valPaint)
    }
}
