/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.sound

import android.content.Context
import android.provider.Settings
import androidx.annotation.StringRes
import org.lineageos.settings.R

/** An output that has its own Dolby settings. */
enum class DolbyOutput(private val setting: String, @StringRes val title: Int) {
    SPEAKER(DolbySettings.SPEAKER, R.string.dolby_speaker),
    HEADPHONES(DolbySettings.HEADPHONES, R.string.dolby_headphones);

    val isHeadphones
        get() = this == HEADPHONES

    fun load(context: Context): DolbySettings =
        DolbySettings.parse(
            Settings.Secure.getString(context.contentResolver, setting),
            isHeadphones,
        )

    fun save(context: Context, settings: DolbySettings) {
        Settings.Secure.putString(context.contentResolver, setting, settings.toString())
    }
}
