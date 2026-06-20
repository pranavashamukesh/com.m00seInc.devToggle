package com.m00seInc.devToggle

import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class LowPowerDataSaverTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        try {
            // THE FIX: Use explicit string literal "battery_saver_constants"
            val currentConstants = Settings.Global.getString(contentResolver, "battery_saver_constants")
            val isActive = isDataSaverParameterTrue(currentConstants)

            tile.state = if (isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.subtitle = if (isActive) "Restricted" else "Standard"
        } catch (_: Exception) {
            tile.state = Tile.STATE_UNAVAILABLE
        }
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        val tile = qsTile ?: return
        try {
            // THE FIX: Use explicit string literal "battery_saver_constants"
            val currentConstants = Settings.Global.getString(contentResolver, "battery_saver_constants")
            val wasActive = isDataSaverParameterTrue(currentConstants)
            val nextState = !wasActive

            val updatedConstants = updateConstantString(currentConstants, "enable_datasaver", nextState.toString())
            // THE FIX: Use explicit string literal "battery_saver_constants"
            Settings.Global.putString(contentResolver, "battery_saver_constants", updatedConstants)

            tile.state = if (nextState) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.subtitle = if (nextState) "Restricted" else "Standard"
        } catch (_: Exception) {
            tile.state = Tile.STATE_UNAVAILABLE
        }
        tile.updateTile()
    }

    private fun isDataSaverParameterTrue(constants: String?): Boolean {
        if (constants.isNullOrEmpty()) return false
        return constants.split(",").any { it.trim() == "enable_datasaver=true" }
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