package com.example.util

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.annotation.RequiresApi
import com.example.R
import java.util.Locale

@RequiresApi(Build.VERSION_CODES.N)
class NexoraStepTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileUi()
    }

    override fun onClick() {
        super.onClick()
        val tracker = StepTracker.getInstance(this)
        val running = tracker.stepStats.value.isBackgroundServiceRunning
        if (running) {
            StepCounterService.stop(this)
            GpsRunTracker.getInstance(this).stopGpsRun()
        } else {
            StepCounterService.start(this)
            if (GpsRunTracker.getInstance(this).hasLocationPermission()) {
                GpsRunTracker.getInstance(this).startGpsRun(tracker.stepStats.value.stepsToday)
            }
        }
        syncTileUi(!running)
    }

    private fun syncTileUi(overrideActive: Boolean? = null) {
        val tile = qsTile ?: return
        val stats = StepTracker.getInstance(this).stepStats.value
        val active = overrideActive ?: (stats.isBackgroundServiceRunning || stats.isTracking)
        val formattedSteps = String.format(Locale.US, "%,d", stats.stepsToday)

        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Steps $formattedSteps"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (active) {
                String.format(Locale.US, "%.2f km • Live", stats.distanceKm)
            } else {
                "Tap to Start Run"
            }
        }
        tile.contentDescription = "NEXORA Step Counter $formattedSteps steps"
        tile.updateTile()
    }

    companion object {
        fun requestTileUpdate(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                runCatching {
                    requestListeningState(context, ComponentName(context, NexoraStepTileService::class.java))
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.N)
class NexoraFocusTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileUi()
    }

    override fun onClick() {
        super.onClick()
        FocusTimerCoordinator.toggle(this, 25)
        syncTileUi()
    }

    private fun syncTileUi() {
        val tile = qsTile ?: return
        val focusState = FocusTimerCoordinator.state.value
        tile.state = if (focusState.isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (focusState.isRunning) "Focus ${focusState.formattedRemaining}" else "NEXORA Focus"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (focusState.isRunning) "Tap to Stop" else "Start 25m Timer"
        }
        tile.contentDescription = "NEXORA Focus Timer"
        tile.updateTile()
    }

    companion object {
        fun requestTileUpdate(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                runCatching {
                    requestListeningState(context, ComponentName(context, NexoraFocusTileService::class.java))
                }
            }
        }
    }
}

object QuickSettingsTilePrompter {
    fun requestAddStepTile(context: Context) {
        requestAddTile(context, NexoraStepTileService::class.java, "NEXORA Steps")
    }

    fun requestAddFocusTile(context: Context) {
        requestAddTile(context, NexoraFocusTileService::class.java, "NEXORA Focus")
    }

    private fun requestAddTile(context: Context, serviceClass: Class<*>, label: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sbm = context.getSystemService(StatusBarManager::class.java)
            if (sbm != null) {
                sbm.requestAddTileService(
                    ComponentName(context, serviceClass),
                    label,
                    Icon.createWithResource(context, R.drawable.ic_nexora_logo),
                    context.mainExecutor
                ) { resultCode ->
                    val msg = when (resultCode) {
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "$label added to Quick Settings!"
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "$label is already in your Quick Settings."
                        else -> "Swipe down Quick Settings -> Edit -> Drag '$label' to add."
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
                return
            }
        }
        Toast.makeText(
            context,
            "Swipe down from top Quick Settings -> Tap Edit (pencil) -> Add '$label'",
            Toast.LENGTH_LONG
        ).show()
    }
}
