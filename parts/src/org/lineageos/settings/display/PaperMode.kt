/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.display

import android.content.Context
import android.provider.Settings

/** The secure settings of the paper mode, also used as preference keys. */
object PaperMode {

    // Keep in sync with PaperModeService and PaperTextureService
    const val ENABLED = "paper_mode_enabled"
    const val PALE_COLORS = "paper_mode_pale_colors"
    const val TEXTURE = "paper_mode_texture"

    fun isEnabled(context: Context) =
        Settings.Secure.getInt(context.contentResolver, ENABLED, 0) != 0

    fun setEnabled(context: Context, enabled: Boolean) {
        Settings.Secure.putInt(context.contentResolver, ENABLED, if (enabled) 1 else 0)
    }
}
