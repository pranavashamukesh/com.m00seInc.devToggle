package com.m00seInc.devToggle

import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class DeveloperTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        val currentState = getCurrentSettingsState()
        val newState = if (currentState == 1) 0 else 1

        try {
            Settings.Global.putInt(contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, newState)
        } catch (_: SecurityException) {
            // Handled when WRITE_SECURE_SETTINGS is missing before ADB grant
        }
        updateTileState()
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val state = getCurrentSettingsState()

        tile.state = if (state == 1) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    private fun getCurrentSettingsState(): Int {
        return try {
            Settings.Global.getInt(contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0)
        } catch (_: Exception) {
            0
        }
    }
}