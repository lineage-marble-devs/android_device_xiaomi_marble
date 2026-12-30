/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.display

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class PaperModeTileService : TileService() {

    override fun onStartListening() = updateState()

    override fun onClick() {
        PaperMode.setEnabled(this, !PaperMode.isEnabled(this))
        updateState()
    }

    private fun updateState() {
        val tile = qsTile ?: return
        tile.state = if (PaperMode.isEnabled(this)) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
