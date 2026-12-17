package com.example

import android.app.Application
import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp

/**
 * Custom Application entry point ensuring safe Firebase initialization and
 * non-fatal crash telemetry recording across debug and R8 release builds.
 */
class NexoraApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        installCrashRecorder()
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Deferred/failed FirebaseApp initialization in Application", t)
        }
    }

    private fun installCrashRecorder() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val trace = Log.getStackTraceString(throwable).take(2500)
                getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LAST_CRASH, "${throwable::class.java.simpleName}: ${throwable.message}\n$trace")
                    .putLong(KEY_LAST_CRASH_MS, System.currentTimeMillis())
                    .commit()
            } catch (_: Throwable) {
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        private const val TAG = "NexoraApplication"
        const val CRASH_PREFS = "nexora_crash_guard"
        const val KEY_LAST_CRASH = "last_crash_trace"
        const val KEY_LAST_CRASH_MS = "last_crash_ms"
    }
}
