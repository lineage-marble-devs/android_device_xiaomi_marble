/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.sound

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.widget.MainSwitchPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import org.lineageos.settings.R

class DolbyFragment : SettingsBasePreferenceFragment() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.dolby, rootKey)

        val resolver = requireContext().contentResolver
        findPreference<MainSwitchPreference>(DolbySettings.ENABLED)!!.apply {
            isChecked = Settings.Secure.getInt(resolver, key, 1) != 0
            setOnPreferenceChangeListener { _, value ->
                Settings.Secure.putInt(resolver, key, if (value as Boolean) 1 else 0)
            }
        }

        DolbyOutput.entries.forEach { output ->
            listen(output, KEY_PROFILE) { settings, value ->
                val profile = DolbySettings.Profile.entries[(value as String).toInt()]
                settings.setProfile(profile, output.isHeadphones)
            }
            listen(output, KEY_SURROUND) { settings, value -> settings.surround = value as Boolean }
            listen(output, KEY_DIALOGUE) { settings, value -> settings.dialogue = value as Boolean }
            listen(output, KEY_LEVELER) { settings, value -> settings.leveler = value as Boolean }
            listen(output, KEY_CURVE) { settings, value ->
                settings.curve = DolbySettings.Curve.entries[(value as String).toInt()]
            }
            preference<Preference>(output, KEY_EQUALIZER).intent =
                Intent(requireContext(), DolbyEqualizerActivity::class.java)
                    .putExtra(DolbyEqualizerFragment.EXTRA_OUTPUT, output.name)
        }
    }

    override fun onStart() {
        super.onStart()
        // The equalizer has a screen of its own.
        DolbyOutput.entries.forEach { show(it, it.load(requireContext())) }
    }

    private fun <T : Preference> preference(output: DolbyOutput, key: String): T =
        findPreference("${output.name.lowercase()}_$key")!!

    private fun listen(
        output: DolbyOutput,
        key: String,
        change: (settings: DolbySettings, value: Any) -> Unit,
    ) {
        preference<Preference>(output, key).setOnPreferenceChangeListener { _, value ->
            val settings = output.load(requireContext())
            change(settings, value)
            output.save(requireContext(), settings)
            show(output, settings)
            true
        }
    }

    private fun show(output: DolbyOutput, settings: DolbySettings) {
        preference<ListPreference>(output, KEY_PROFILE).value = settings.profile.ordinal.toString()
        preference<SwitchPreferenceCompat>(output, KEY_SURROUND).isChecked = settings.surround
        preference<SwitchPreferenceCompat>(output, KEY_DIALOGUE).isChecked = settings.dialogue
        preference<SwitchPreferenceCompat>(output, KEY_LEVELER).isChecked = settings.leveler
        preference<ListPreference>(output, KEY_CURVE).value = settings.curve.ordinal.toString()
        preference<Preference>(output, KEY_EQUALIZER)
            .setSummary(EqualizerPreset.of(settings.gains)?.title ?: R.string.dolby_preset_custom)
    }

    private companion object {
        const val KEY_PROFILE = "profile"
        const val KEY_SURROUND = "surround"
        const val KEY_DIALOGUE = "dialogue"
        const val KEY_LEVELER = "leveler"
        const val KEY_CURVE = "curve"
        const val KEY_EQUALIZER = "equalizer"
    }
}
