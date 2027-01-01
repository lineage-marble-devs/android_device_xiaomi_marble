/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.sound

import androidx.annotation.StringRes
import org.lineageos.settings.R

/** Presets of the equalizer, with a gain in dB for each of [DolbySettings.FREQUENCIES]. */
enum class EqualizerPreset(@StringRes val title: Int, vararg val gains: Int) {
    FLAT(R.string.dolby_preset_flat, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    BASS(R.string.dolby_preset_bass, 6, 5, 4, 2, 0, 0, 0, 0, 0, 0),
    VOCAL(R.string.dolby_preset_vocal, -3, -2, -1, 0, 2, 3, 3, 2, 0, -1),
    TREBLE(R.string.dolby_preset_treble, 0, 0, 0, 0, 0, 1, 2, 4, 5, 6),
    LOUDNESS(R.string.dolby_preset_loudness, 5, 4, 2, 0, -1, -1, 0, 2, 4, 5);

    companion object {
        fun of(gains: IntArray) = entries.find { it.gains.contentEquals(gains) }
    }
}
