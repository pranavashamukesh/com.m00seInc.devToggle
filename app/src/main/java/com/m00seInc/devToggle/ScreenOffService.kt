package com.m00seInc.devToggle

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import android.provider.Settings
import android.content.ComponentName
import android.service.quicksettings.TileService
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class ScreenOffService : Service() {

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val prefs = getSharedPreferences("devToggle_prefs", Context.MODE_PRIVATE)

            val isDevToggleEnabled = prefs.getBoolean("screen_off_toggle", false)
            val isLocationToggleEnabled = prefs.getBoolean("location_screen_off_toggle", false)

            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    // Micro-Optimization: Only enter the heavy secure-table execution paths if the feature is explicitly true
                    if (isDevToggleEnabled) {
                        ensureDeveloperSettingsEnabled()
                    }
                    if (isLocationToggleEnabled) {
                        handleLocationScreenOff(prefs)
                    }
                }
                Intent.ACTION_SCREEN_ON -> {
                    // Micro-Optimization: Completely bypass screen-on tracking if location automation is disabled
                    if (isLocationToggleEnabled) {
                        handleLocationScreenOn(prefs)
                    }
                }
            }
        }
    }

    private val CHANNEL_ID = "devtoggle_automation_channel"
    private val NOTIFICATION_ID = 101

    override fun onCreate() {
        super.onCreate()

        // Create low-priority notification channel so it doesn't clutter the status bar
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Automation Service",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Monitors system standby states for optimization"
            setShowBadge(false)
        }

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)

        // Build a silent, minimalist notification
        val notification = Notification.Builder(this, CHANNEL_ID)
            //.setContentTitle("devToggle Active")
            .setContentText("ACTIVE - v1.0.5 \\ STABLE")
            .setSmallIcon(R.drawable.ic_stat_dev_toggle)
            .setCategory(Notification.CATEGORY_SERVICE)
            .build()

        // Elevate process status to completely bypass Doze/Process freezing limits
        startForeground(NOTIFICATION_ID, notification)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenOffReceiver, filter)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterReceiver(screenOffReceiver)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureDeveloperSettingsEnabled() {
        try {
            val currentState = Settings.Global.getInt(contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0)
            if (currentState != 1) {
                Settings.Global.putInt(contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 1)

                // FIX: Refresh the tile cache directly from the background service worker pipeline
                TileService.requestListeningState(
                    this,
                    ComponentName(this, DeveloperTileService::class.java)
                )
            }
        } catch (_: Exception) {}
    }

    private fun handleLocationScreenOff(prefs: android.content.SharedPreferences) {
        try {
            val currentMode = Settings.Secure.getInt(contentResolver, "location_mode", 0)
            if (currentMode != 0) {
                // State cache: Flag that restoration to mode 3 is mandatory on next screen wake
                prefs.edit().putBoolean("should_restore_location", true).apply()
                Settings.Secure.putInt(contentResolver, "location_mode", 0)
                // REFINEMENT: Force background Wi-Fi throttling to cut off instantly
            } else {
                prefs.edit().putBoolean("should_restore_location", false).apply()
            }
            // OPTIMIZATION: Check state to prevent redundant database writes
            val currentWifiScan = Settings.Global.getInt(contentResolver, "wifi_scan_always_enabled", 0)
            if (currentWifiScan != 0) {
                Settings.Global.putInt(contentResolver, "wifi_scan_always_enabled", 0)
            }
        } catch (_: Exception) {}
    }

    private fun handleLocationScreenOn(prefs: android.content.SharedPreferences) {
        try {
            val shouldRestore = prefs.getBoolean("should_restore_location", false)
            if (shouldRestore) {
                Settings.Secure.putInt(contentResolver, "location_mode", 3)
                // Symmetric Optimization: Only write 1 if it's currently 0
                val currentWifiScan = Settings.Global.getInt(contentResolver, "wifi_scan_always_enabled", 0)
                if (currentWifiScan != 1) {
                    Settings.Global.putInt(contentResolver, "wifi_scan_always_enabled", 1)
                }
                // Clear flag instantly to prevent redundant rewrites
                prefs.edit().putBoolean("should_restore_location", false).apply()
            }
        } catch (_: Exception) {}
    }
}