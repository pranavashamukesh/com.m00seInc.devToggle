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
import android.app.PendingIntent

class ScreenOffService : Service() {

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // Context null-safety guard
            if (context == null) return

            when (intent?.action) {
                "android.net.wifi.WIFI_AP_STATE_CHANGED" -> {
                    val state = intent.getIntExtra("wifi_state", 11)
                    isHotspotActive = (state == 13 || state == 12)
                    // Zero SharedPreferences overhead here now!
                }

                Intent.ACTION_SCREEN_OFF -> {
                    val prefs = context.getSharedPreferences("devToggle_prefs", Context.MODE_PRIVATE)

                    // Scope individual reads strictly to their execution branches
                    if (prefs.getBoolean("screen_off_toggle", false)) {
                        ensureDeveloperSettingsEnabled()
                    }
                    if (prefs.getBoolean("location_screen_off_toggle", false)) {
                        handleLocationScreenOff(prefs)
                    }
                    if (prefs.getBoolean("low_power_data_saver_toggle", false)) {
                        updateLowPowerDataSaver(enable = false)
                    }
                }

                Intent.ACTION_USER_PRESENT -> {
                    val prefs = context.getSharedPreferences("devToggle_prefs", Context.MODE_PRIVATE)

                    if (prefs.getBoolean("low_power_data_saver_toggle", false)) {
                        updateLowPowerDataSaver(enable = true)
                    }
                }
            }
        }
    }

    private val CHANNEL_ID = "devtoggle_automation_channel"
    private val NOTIFICATION_ID = 101
    private var isHotspotActive = false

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

        // THE FIX: Build an intent targeting your Main UI Activity window
        val uiIntent = Intent(this, MainActivity::class.java).apply {
            // Clears any messy backstack instances so the app launches cleanly from scratch
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        // Wrap it in a secure, immutable pending token matching API 31+ sandboxing rules
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            uiIntent,
            PendingIntent.FLAG_IMMUTABLE
        )

        // Build a silent, minimalist notification
        val notificationBuilder = Notification.Builder(this, CHANNEL_ID)
            //.setContentTitle("devToggle Active")
            .setContentText("ACTIVE - v1.1.2 \\ STABLE")
            .setSmallIcon(R.drawable.ic_stat_dev_toggle)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            notificationBuilder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }

        val notification = notificationBuilder.build()

        // Elevate process status to completely bypass Doze/Process freezing limits
        startForeground(NOTIFICATION_ID, notification)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction("android.net.wifi.WIFI_AP_STATE_CHANGED")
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

    private var screenLockCounter = 0

    private fun handleLocationScreenOff(prefs: android.content.SharedPreferences) {
        try {
            val currentMode = Settings.Secure.getInt(contentResolver, "location_mode", 0)

            if (currentMode != 0) {
                screenLockCounter++

                // Dynamically fetch threshold from Settings.Global (defaults to 30 if unset)
                val targetThreshold = Settings.Global.getInt(
                    contentResolver,
                    "devtoggle_location_disable_counter",
                    30
                )

                if (screenLockCounter >= targetThreshold) {
                    Settings.Secure.putInt(contentResolver, "location_mode", 0)

                    val currentWifiScan = Settings.Global.getInt(contentResolver, "wifi_scan_always_enabled", 0)
                    if (currentWifiScan != 0) {
                        Settings.Global.putInt(contentResolver, "wifi_scan_always_enabled", 0)
                    }

                    screenLockCounter = 0
                }
            } else {
                screenLockCounter = 0

                val currentWifiScan = Settings.Global.getInt(contentResolver, "wifi_scan_always_enabled", 0)
                if (currentWifiScan != 0) {
                    Settings.Global.putInt(contentResolver, "wifi_scan_always_enabled", 0)
                }
            }
        } catch (_: Exception) {}
    }

    private fun updateLowPowerDataSaver(enable: Boolean) {
        if (enable && isHotspotActive) return

        try {
            val targetValue = enable.toString()
            val currentConstants = Settings.Global.getString(contentResolver, "battery_saver_constants")
            if (!isDataSaverParameterSet(currentConstants, targetValue)) {
                val updatedConstants = updateConstantString(currentConstants, "enable_datasaver", targetValue)
                Settings.Global.putString(contentResolver, "battery_saver_constants", updatedConstants)
            }
        } catch (_: Exception) {}
    }

    private fun isDataSaverParameterSet(constants: String?, expectedValue: String): Boolean {
        if (constants.isNullOrEmpty()) return false
        return constants.split(",").any { it.trim() == "enable_datasaver=$expectedValue" }
    }

    private fun updateConstantString(original: String?, key: String, value: String): String {
        if (original.isNullOrEmpty()) return "$key=$value"
        val pairs = original.split(",").map { it.trim() }.toMutableList()
        var found = false

        for (i in pairs.indices) {
            val parts = pairs[i].split("=")
            if (parts.size == 2 && parts[0] == key) {
                pairs[i] = "$key=$value"
                found = true
                break
            }
        }
        if (!found) {
            pairs.add("$key=$value")
        }
        return pairs.filter { it.isNotEmpty() }.joinToString(",")
    }
}