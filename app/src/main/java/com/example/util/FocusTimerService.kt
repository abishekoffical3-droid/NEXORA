package com.example.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class QuickFocusState(
    val isRunning: Boolean = false,
    val remainingSeconds: Int = 25 * 60,
    val totalSeconds: Int = 25 * 60
) {
    val formattedRemaining: String
        get() {
            val mins = remainingSeconds / 60
            val secs = remainingSeconds % 60
            return String.format("%02d:%02d", mins, secs)
        }
}

object FocusTimerCoordinator {
    private val _state = MutableStateFlow(QuickFocusState())
    val state: StateFlow<QuickFocusState> = _state.asStateFlow()

    internal fun updateState(next: QuickFocusState) {
        _state.value = next
    }

    fun toggle(context: Context, durationMinutes: Int = 25) {
        if (_state.value.isRunning) {
            FocusTimerService.stop(context)
        } else {
            FocusTimerService.start(context, durationMinutes)
        }
    }
}

class FocusTimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var timerJob: Job? = null

    companion object {
        const val CHANNEL_ID = "nexora_focus_timer"
        const val NOTIFICATION_ID = 4082
        const val EXTRA_MINUTES = "extra_minutes"
        const val ACTION_STOP = "com.example.util.STOP_FOCUS_TIMER"

        fun start(context: Context, minutes: Int = 25) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                putExtra(EXTRA_MINUTES, minutes.coerceIn(1, 180))
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, FocusTimerService::class.java))
            } catch (_: Exception) {
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTimerAndSelf()
            return START_NOT_STICKY
        }

        val mins = intent?.getIntExtra(EXTRA_MINUTES, 25) ?: 25
        val totalSecs = mins * 60
        FocusTimerCoordinator.updateState(
            QuickFocusState(isRunning = true, remainingSeconds = totalSecs, totalSeconds = totalSecs)
        )

        val notification = buildNotification(FocusTimerCoordinator.state.value)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            stopTimerAndSelf()
            return START_NOT_STICKY
        }

        timerJob?.cancel()
        timerJob = scope.launch {
            while (FocusTimerCoordinator.state.value.isRunning &&
                FocusTimerCoordinator.state.value.remainingSeconds > 0
            ) {
                delay(1000L)
                val nextRemaining = (FocusTimerCoordinator.state.value.remainingSeconds - 1).coerceAtLeast(0)
                val next = FocusTimerCoordinator.state.value.copy(remainingSeconds = nextRemaining)
                FocusTimerCoordinator.updateState(next)
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, buildNotification(next))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    NexoraFocusTileService.requestTileUpdate(this@FocusTimerService)
                }
            }

            if (FocusTimerCoordinator.state.value.remainingSeconds == 0) {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(
                    NOTIFICATION_ID + 1,
                    NotificationCompat.Builder(this@FocusTimerService, CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_nexora_logo)
                        .setContentTitle("NEXORA Focus Complete!")
                        .setContentText("Awesome discipline — your deep work session finished.")
                        .setAutoCancel(true)
                        .build()
                )
            }
            stopTimerAndSelf()
        }

        return START_NOT_STICKY
    }

    private fun stopTimerAndSelf() {
        timerJob?.cancel()
        FocusTimerCoordinator.updateState(QuickFocusState(isRunning = false, remainingSeconds = 25 * 60, totalSeconds = 25 * 60))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            NexoraFocusTileService.requestTileUpdate(this)
        }
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        timerJob?.cancel()
        FocusTimerCoordinator.updateState(QuickFocusState(isRunning = false, remainingSeconds = 25 * 60, totalSeconds = 25 * 60))
        scope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "NEXORA Focus Timer",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Live countdown started from NEXORA or Quick Settings"
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(state: QuickFocusState): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openPi = PendingIntent.getActivity(this, 21, openIntent, piFlags)

        val stopIntent = Intent(this, FocusTimerService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPi = PendingIntent.getService(this, 22, stopIntent, piFlags)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_nexora_logo)
            .setContentTitle("NEXORA Deep Focus • ${state.formattedRemaining}")
            .setContentText("Stay locked in — timer runs even with screen off")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openPi)
            .addAction(0, "Stop", stopPi)
            .build()
    }
}
