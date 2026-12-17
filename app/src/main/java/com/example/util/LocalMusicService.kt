package com.example.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R

/**
 * Lightweight foreground media playback service for background offline music listening
 * across Android 8+ devices, with notification transport controls, Bluetooth/headset hooks,
 * and automatic pause when headphones disconnect.
 */
class LocalMusicService : Service() {

    private lateinit var controller: LocalMusicPlayerController
    private var mediaSession: MediaSession? = null
    private var noisyReceiverRegistered = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                controller.pause()
            }
        }
    }

    companion object {
        const val CHANNEL_MUSIC_SERVICE = "nexora_local_music"
        const val NOTIFICATION_ID = 4088
        const val ACTION_PLAY_PAUSE = "com.example.util.MUSIC_PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.util.MUSIC_NEXT"
        const val ACTION_PREV = "com.example.util.MUSIC_PREV"
        const val ACTION_STOP = "com.example.util.MUSIC_STOP"

        fun startOrUpdate(context: Context) {
            val intent = Intent(context, LocalMusicService::class.java)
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
                context.stopService(Intent(context, LocalMusicService::class.java))
            } catch (_: Exception) {
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        controller = LocalMusicPlayerController.getInstance(this)
        setupMediaSession()

        controller.onServiceStateSync = { state ->
            updateMediaSessionState(state)
            if (state.currentTrack != null) {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, buildNotification(state))
            }
        }

        if (!noisyReceiverRegistered) {
            try {
                registerReceiver(
                    noisyReceiver,
                    IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
                )
                noisyReceiverRegistered = true
            } catch (_: Exception) {
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> controller.togglePlayPause()
            ACTION_NEXT -> controller.skipNext()
            ACTION_PREV -> controller.skipPrevious()
            ACTION_STOP -> {
                controller.stopAndClear()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val state = controller.playbackState.value
        if (state.currentTrack == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        updateMediaSessionState(state)
        val notification = buildNotification(state)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        if (::controller.isInitialized) {
            controller.onServiceStateSync = null
        }
        if (noisyReceiverRegistered) {
            try {
                unregisterReceiver(noisyReceiver)
            } catch (_: Exception) {
            }
            noisyReceiverRegistered = false
        }
        try {
            mediaSession?.isActive = false
            mediaSession?.release()
        } catch (_: Exception) {
        }
        mediaSession = null
    }

    private fun setupMediaSession() {
        val playerController = this@LocalMusicService.controller
        mediaSession = MediaSession(this, "NexoraLocalMusic").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = playerController.resume()
                override fun onPause() = playerController.pause()
                override fun onSkipToNext() = playerController.skipNext()
                override fun onSkipToPrevious() = playerController.skipPrevious()
                override fun onSeekTo(pos: Long) = playerController.seekTo(pos)
                override fun onStop() = playerController.stopAndClear()
            })
            isActive = true
        }
    }

    private fun updateMediaSessionState(state: LocalMusicPlaybackState) {
        val session = mediaSession ?: return
        val track = state.currentTrack ?: return

        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, track.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, track.artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, state.durationMs.coerceAtLeast(track.durationMs))
                .build()
        )

        val pbState = if (state.isPlaying) {
            PlaybackState.STATE_PLAYING
        } else {
            PlaybackState.STATE_PAUSED
        }

        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_SEEK_TO or
                        PlaybackState.ACTION_STOP
                )
                .setState(pbState, state.currentPositionMs, if (state.isPlaying) 1.0f else 0f)
                .build()
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_MUSIC_SERVICE,
                "Local Music Player",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background playback controls for offline focus & workout music"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(state: LocalMusicPlaybackState): Notification {
        val track = state.currentTrack
        val pendingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            pendingFlags
        )

        val prevPending = PendingIntent.getService(
            this,
            101,
            Intent(this, LocalMusicService::class.java).apply { action = ACTION_PREV },
            pendingFlags
        )

        val playPausePending = PendingIntent.getService(
            this,
            102,
            Intent(this, LocalMusicService::class.java).apply { action = ACTION_PLAY_PAUSE },
            pendingFlags
        )

        val nextPending = PendingIntent.getService(
            this,
            103,
            Intent(this, LocalMusicService::class.java).apply { action = ACTION_NEXT },
            pendingFlags
        )

        val stopPending = PendingIntent.getService(
            this,
            104,
            Intent(this, LocalMusicService::class.java).apply { action = ACTION_STOP },
            pendingFlags
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_MUSIC_SERVICE)
            .setSmallIcon(R.drawable.ic_nexora_logo)
            .setLargeIcon(NotificationHelper.getBrandLargeIcon(this))
            .setColor(0xFF7C3AED.toInt())
            .setSubText("NEXORA Music")
            .setContentTitle(track?.title ?: "NEXORA Audio")
            .setContentText("${track?.artist ?: "Local Track"} • ${track?.moodCategory ?: "FOCUS"}")
            .setOngoing(state.isPlaying)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevPending)
            .addAction(
                if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (state.isPlaying) "Pause" else "Play",
                playPausePending
            )
            .addAction(android.R.drawable.ic_media_next, "Next", nextPending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && mediaSession != null) {
            val frameworkBuilder = Notification.Builder(this, CHANNEL_MUSIC_SERVICE)
                .setSmallIcon(R.drawable.ic_nexora_logo)
                .setLargeIcon(NotificationHelper.getBrandLargeIcon(this))
                .setColor(0xFF7C3AED.toInt())
                .setSubText("NEXORA Music")
                .setContentTitle(track?.title ?: "NEXORA Audio")
                .setContentText("${track?.artist ?: "Local Track"} • ${track?.moodCategory ?: "FOCUS"}")
                .setOngoing(state.isPlaying)
                .setOnlyAlertOnce(true)
                .setContentIntent(openAppIntent)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setStyle(
                    Notification.MediaStyle()
                        .setMediaSession(mediaSession?.sessionToken)
                        .setShowActionsInCompactView(0, 1, 2)
                )
                .addAction(Notification.Action.Builder(android.R.drawable.ic_media_previous, "Previous", prevPending).build())
                .addAction(
                    Notification.Action.Builder(
                        if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                        if (state.isPlaying) "Pause" else "Play",
                        playPausePending
                    ).build()
                )
                .addAction(Notification.Action.Builder(android.R.drawable.ic_media_next, "Next", nextPending).build())
                .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending).build())
            return frameworkBuilder.build()
        }

        return builder.build()
    }
}
