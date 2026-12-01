package com.fjvc.productify

import android.content.SharedPreferences
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.activityViewModels
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat

class SettingsFragment : PreferenceFragmentCompat(), SharedPreferences.OnSharedPreferenceChangeListener {

    private val historyViewModel: HistoryViewModel by activityViewModels()

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.preferences, rootKey)

        val clearHistoryPreference: Preference? = findPreference("pref_clear_history")
        clearHistoryPreference?.setOnPreferenceClickListener {
            showClearHistoryConfirmationDialog()
            true
        }
    }

    override fun onResume() {
        super.onResume()
        preferenceScreen.sharedPreferences?.registerOnSharedPreferenceChangeListener(this)
    }

    override fun onPause() {
        super.onPause()
        preferenceScreen.sharedPreferences?.unregisterOnSharedPreferenceChangeListener(this)
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences, key: String?) {
        if (key == "pref_theme_selection") {
            val themePreference = sharedPreferences.getString(key, "system_default")
            ThemeManager.applyTheme(themePreference)
        }
    }

    private fun showClearHistoryConfirmationDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.clear_history_dialog_title)
            .setMessage(R.string.clear_history_dialog_message)
            .setPositiveButton(R.string.delete) { _, _ ->
                historyViewModel.clearHistory()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}