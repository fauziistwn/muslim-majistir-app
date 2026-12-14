package com.example.muslimmajistir.ui.settings

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.muslimmajistir.R
import com.example.muslimmajistir.data.preferences.PreferenceManager
import com.example.muslimmajistir.databinding.ActivitySettingsBinding
import com.example.muslimmajistir.utils.LocationHelper
import com.example.muslimmajistir.utils.SettingsDialogHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var pref: PreferenceManager
    private lateinit var locationHelper: LocationHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        SettingsDialogHelper.applySavedSettings(this)
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        pref = PreferenceManager(this)
        locationHelper = LocationHelper(this)

        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.rowTheme.setOnClickListener {
            showThemePicker()
        }

        binding.rowLanguage.setOnClickListener {
            showLanguagePicker()
        }

        binding.rowLocation.setOnClickListener {
            handleLocationRowClick()
        }

        refreshSummaries()
    }

    private fun refreshSummaries() {
        binding.tvCurrentTheme.text = when (pref.getThemeMode()) {
            PreferenceManager.THEME_LIGHT -> getString(R.string.theme_light)
            PreferenceManager.THEME_DARK -> getString(R.string.theme_dark)
            else -> getString(R.string.theme_system)
        }

        binding.tvCurrentLanguage.text = when (pref.getLanguage()) {
            PreferenceManager.LANG_EN -> "English"
            else -> "Bahasa Indonesia"
        }

        binding.tvCurrentLocationMode.text = if (locationHelper.isUsingCustomLocation()) {
            val savedName = locationHelper.getSavedLocationName()
            if (!savedName.isNullOrBlank()) {
                "${getString(R.string.pin_selected_location)} ($savedName)"
            } else {
                getString(R.string.pin_selected_location)
            }
        } else {
            getString(R.string.pin_gps_location)
        }
    }

    private fun showThemePicker() {
        val keys = listOf(
            PreferenceManager.THEME_SYSTEM,
            PreferenceManager.THEME_LIGHT,
            PreferenceManager.THEME_DARK
        )
        val labels = arrayOf(
            getString(R.string.theme_system),
            getString(R.string.theme_light),
            getString(R.string.theme_dark)
        )
        val checkedIndex = keys.indexOf(pref.getThemeMode()).coerceAtLeast(0)

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.settings_theme_title))
            .setSingleChoiceItems(labels, checkedIndex) { dialog, which ->
                val selectedTheme = keys[which]
                pref.saveThemeMode(selectedTheme)
                SettingsDialogHelper.applyTheme(selectedTheme)
                refreshSummaries()
                dialog.dismiss()
            }
            .setNegativeButton(getString(R.string.btn_cancel)) { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun showLanguagePicker() {
        val keys = listOf(
            PreferenceManager.LANG_ID,
            PreferenceManager.LANG_EN
        )
        val labels = arrayOf("Bahasa Indonesia", "English")
        val checkedIndex = keys.indexOf(pref.getLanguage()).coerceAtLeast(0)

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.settings_language_title))
            .setSingleChoiceItems(labels, checkedIndex) { dialog, which ->
                val selectedLang = keys[which]
                pref.saveLanguage(selectedLang)
                SettingsDialogHelper.applyLanguage(selectedLang)
                refreshSummaries()
                dialog.dismiss()
            }
            .setNegativeButton(getString(R.string.btn_cancel)) { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun handleLocationRowClick() {
        if (locationHelper.isUsingCustomLocation()) {
            MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.settings_location_title))
                .setMessage(getString(R.string.settings_location_reset_msg))
                .setPositiveButton(getString(R.string.btn_reset)) { _, _ ->
                    locationHelper.clearCustomLocation()
                    refreshSummaries()
                    Toast.makeText(this, getString(R.string.pin_gps_location), Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton(getString(R.string.btn_cancel), null)
                .show()
        } else {
            Toast.makeText(this, getString(R.string.map_hint_move_pin), Toast.LENGTH_SHORT).show()
        }
    }
}