/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.sound

import android.os.Bundle
import androidx.preference.ListPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.android.settingslib.widget.SliderPreference
import org.lineageos.settings.R

class DolbyEqualizerFragment : SettingsBasePreferenceFragment() {

    private lateinit var output: DolbyOutput
    private lateinit var preset: ListPreference
    private lateinit var sliders: List<SliderPreference>

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.dolby_equalizer, rootKey)
        output = DolbyOutput.valueOf(requireActivity().intent.getStringExtra(EXTRA_OUTPUT)!!)

        preset = findPreference(KEY_PRESET)!!
        preset.dialogTitle = getString(R.string.dolby_preset)
        preset.entries = EqualizerPreset.entries.map { getString(it.title) }.toTypedArray()
        preset.entryValues = EqualizerPreset.entries.map { it.name }.toTypedArray()
        preset.setOnPreferenceChangeListener { _, value ->
            save(EqualizerPreset.valueOf(value as String).gains)
            true
        }

        sliders =
            DolbySettings.FREQUENCIES.mapIndexed { band, frequency ->
                SliderPreference(requireContext()).apply {
                    key = "band_$band"
                    title =
                        if (frequency < 1000) {
                            getString(R.string.dolby_frequency_hz, frequency)
                        } else {
                            getString(R.string.dolby_frequency_khz, frequency / 1000)
                        }
                    isPersistent = false
                    min = -DolbySettings.MAX_GAIN
                    max = DolbySettings.MAX_GAIN
                    setShowSliderValue(true)
                    setOnPreferenceChangeListener { _, value ->
                        // The slider still has its old value here.
                        val gains = sliders.map { it.value }.toIntArray()
                        gains[band] = value as Int
                        save(gains)
                        true
                    }
                }
            }
        sliders.forEach(preferenceScreen::addPreference)
        show(output.load(requireContext()).gains)
    }

    override fun onStart() {
        super.onStart()
        requireActivity().title = getString(R.string.dolby_equalizer_title, getString(output.title))
    }

    private fun save(gains: IntArray) {
        val settings = output.load(requireContext())
        gains.copyInto(settings.gains)
        output.save(requireContext(), settings)
        show(gains)
    }

    private fun show(gains: IntArray) {
        sliders.forEachIndexed { band, slider -> slider.value = gains[band] }
        val current = EqualizerPreset.of(gains)
        preset.value = current?.name
        preset.setSummary(current?.title ?: R.string.dolby_preset_custom)
    }

    companion object {
        /** Name of the [DolbyOutput] to show. */
        const val EXTRA_OUTPUT = "output"

        private const val KEY_PRESET = "preset"
    }
}
