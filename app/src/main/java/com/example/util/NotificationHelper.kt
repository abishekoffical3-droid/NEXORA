package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {

    const val CHANNEL_REMINDERS = "nexora_reminders"
    const val CHANNEL_FOCUS = "nexora_focus"
    const val CHANNEL_MOTIVATION = "nexora_motivation"
    const val CHANNEL_ALARMS = "nexora_alarms"
    const val CHANNEL_MISSED_TASKS = "nexora_missed_tasks"
    const val CHANNEL_UPDATES = "nexora_updates"

    private const val BRAND_COLOR_VIOLET = 0xFF7C3AED.toInt()

    @Volatile
    private var cachedLargeLogoBitmap: Bitmap? = null

    fun getBrandLargeIcon(context: Context): Bitmap? {
        cachedLargeLogoBitmap?.let { if (!it.isRecycled) return it }
        return runCatching {
            val raw = BitmapFactory.decodeResource(context.resources, R.drawable.ic_nexora_logo_pro)
                ?: return@runCatching null
            val scaled = Bitmap.createScaledBitmap(raw, 192, 192, true)
            if (scaled != raw) raw.recycle()
            cachedLargeLogoBitmap = scaled
            scaled
        }.getOrNull()
    }

    fun initNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val alarmChannel = NotificationChannel(
                CHANNEL_ALARMS,
                "Task & Habit Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "High priority alarms and wake alerts for tasks and habits"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500)
                lightColor = BRAND_COLOR_VIOLET
            }

            val missedTasksChannel = NotificationChannel(
                CHANNEL_MISSED_TASKS,
                "Missed & Overdue Tasks",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for scheduled tasks that were missed or overdue"
                enableVibration(true)
                lightColor = BRAND_COLOR_VIOLET
            }

            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                "Reminders & Habits",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Task deadlines and habit check-in reminders"
                lightColor = BRAND_COLOR_VIOLET
            }

            val focusChannel = NotificationChannel(
                CHANNEL_FOCUS,
                "Focus Sessions",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Focus timer and interval completion alerts"
                lightColor = BRAND_COLOR_VIOLET
            }

            val motivationChannel = NotificationChannel(
                CHANNEL_MOTIVATION,
                "Daily Motivation",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Evening inspiration and streak reflection"
            }

            val updatesChannel = NotificationChannel(
                CHANNEL_UPDATES,
                "App Updates & Releases",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Instant alerts when a new NEXORA release is ready"
                enableVibration(true)
                lightColor = BRAND_COLOR_VIOLET
            }

            notificationManager.createNotificationChannels(
                listOf(
                    alarmChannel,
                    missedTasksChannel,
                    reminderChannel,
                    focusChannel,
                    motivationChannel,
                    updatesChannel
                )
            )
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showNotification(
        context: Context,
        notificationId: Int,
        channelId: String,
        title: String,
        message: String
    ) {
        if (!hasNotificationPermission(context)) return

        val defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_nexora_logo)
            .setLargeIcon(getBrandLargeIcon(context))
            .setColor(BRAND_COLOR_VIOLET)
            .setColorized(channelId == CHANNEL_UPDATES || channelId == CHANNEL_FOCUS)
            .setSubText("NEXORA")
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(message)
                    .setSummaryText("NEXORA Wellness & Productivity")
            )
            .setSound(defaultSound)
            .setContentIntent(contentPending)
            .setPriority(
                if (channelId == CHANNEL_ALARMS || channelId == CHANNEL_FOCUS || channelId == CHANNEL_MISSED_TASKS || channelId == CHANNEL_UPDATES) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .setAutoCancel(true)

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun showUpdateNotification(
        context: Context,
        title: String,
        message: String,
        downloadUrl: String
    ) {
        if (!hasNotificationPermission(context)) return
        val safeUrl = if (downloadUrl.startsWith("https://")) {
            downloadUrl
        } else {
            GitHubReleaseUpdateChecker.RELEASES_FALLBACK_URL
        }
        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            9042,
            viewIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val builder = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_nexora_logo)
            .setLargeIcon(getBrandLargeIcon(context))
            .setColor(BRAND_COLOR_VIOLET)
            .setColorized(true)
            .setSubText("NEXORA Update Ready")
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(message)
                    .setSummaryText("Tap to download latest NEXORA APK")
            )
            .setSound(defaultSound)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .addAction(R.drawable.ic_nexora_logo, "Update Now", pendingIntent)
            .setAutoCancel(true)

        try {
            NotificationManagerCompat.from(context).notify(9042, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }
}
