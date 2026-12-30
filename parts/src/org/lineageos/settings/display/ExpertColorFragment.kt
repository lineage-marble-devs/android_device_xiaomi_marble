/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.display

import android.os.Bundle
import android.provider.Settings
import androidx.preference.Preference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.android.settingslib.widget.SliderPreference
import org.lineageos.settings.R

class ExpertColorFragment :
    SettingsBasePreferenceFragment(), Preference.OnPreferenceChangeListener {

    private lateinit var sliders: Map<String, SliderPreference>

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.expert_color, rootKey)

        sliders = DEFAULTS.keys.associateWith { findPreference<SliderPreference>(it)!! }
        sliders.values.forEach { it.onPreferenceChangeListener = this }

        findPreference<Preference>(KEY_RESET)!!.setOnPreferenceClickListener {
            sliders.forEach { (key, slider) -> slider.value = DEFAULTS.getValue(key) }
            apply(DEFAULTS)
            true
        }
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
        // The slider still has its old value here.
        apply(sliders.mapValues { it.value.value } + (preference.key to newValue as Int))
        return true
    }

    private fun apply(values: Map<String, Int>) {
        val transform =
            if (values == DEFAULTS) {
                null
            } else {
                ColorTransform.compute(
                    red = values.getValue(KEY_RED) / 255f,
                    green = values.getValue(KEY_GREEN) / 255f,
                    blue = values.getValue(KEY_BLUE) / 255f,
                    hue = values.getValue(KEY_HUE).toFloat(),
                    saturation = 1 + values.getValue(KEY_SATURATION) / 100f,
                )
            }
        Settings.Secure.putString(
            requireContext().contentResolver,
            SETTING,
            transform?.joinToString(","),
        )
    }

    private companion object {
        // Keep in sync with ColorTransformService
        const val SETTING = "expert_color_transform"

        const val KEY_RED = "expert_color_red"
        const val KEY_GREEN = "expert_color_green"
        const val KEY_BLUE = "expert_color_blue"
        const val KEY_HUE = "expert_color_hue"
        const val KEY_SATURATION = "expert_color_saturation"
        const val KEY_RESET = "expert_color_reset"

        val DEFAULTS =
            mapOf(
                KEY_RED to 255,
                KEY_GREEN to 255,
                KEY_BLUE to 255,
                KEY_HUE to 0,
                KEY_SATURATION to 0,
            )
    }
}
