/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.display

import android.database.ContentObserver
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.widget.MainSwitchPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.android.settingslib.widget.SliderPreference
import org.lineageos.settings.R

class PaperModeFragment : SettingsBasePreferenceFragment() {

    private lateinit var enabled: MainSwitchPreference

    // The tile can change it while the settings are open.
    private val observer =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = updateEnabled()
        }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.paper_mode, rootKey)

        enabled = findPreference(PaperMode.ENABLED)!!
        enabled.setOnPreferenceChangeListener { _, value ->
            PaperMode.setEnabled(requireContext(), value as Boolean)
            true
        }

        val resolver = requireContext().contentResolver
        findPreference<SwitchPreferenceCompat>(PaperMode.PALE_COLORS)!!.apply {
            isChecked = Settings.Secure.getInt(resolver, key, 1) != 0
            setOnPreferenceChangeListener { _, value ->
                Settings.Secure.putInt(resolver, key, if (value as Boolean) 1 else 0)
            }
        }
        findPreference<SliderPreference>(PaperMode.TEXTURE)!!.apply {
            value = Settings.Secure.getInt(resolver, key, 0)
            setOnPreferenceChangeListener { _, value ->
                Settings.Secure.putInt(resolver, key, value as Int)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        requireContext()
            .contentResolver
            .registerContentObserver(
                Settings.Secure.getUriFor(PaperMode.ENABLED),
                false, /* notifyForDescendants */
                observer,
            )
        updateEnabled()
    }

    override fun onStop() {
        requireContext().contentResolver.unregisterContentObserver(observer)
        super.onStop()
    }

    private fun updateEnabled() {
        enabled.isChecked = PaperMode.isEnabled(requireContext())
    }
}
