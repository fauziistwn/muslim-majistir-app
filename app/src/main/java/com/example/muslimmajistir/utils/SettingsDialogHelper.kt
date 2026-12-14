package com.example.muslimmajistir.utils

import android.content.Context
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.example.muslimmajistir.R
import com.example.muslimmajistir.data.preferences.PreferenceManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder

object SettingsDialogHelper {

    fun applySavedSettings(context: Context) {
        val pref = PreferenceManager(context)
        applyTheme(pref.getThemeMode())
        applyLanguage(pref.getLanguage())
    }

    fun applyTheme(themeMode: String) {
        val nightMode = when (themeMode) {
            PreferenceManager.THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            PreferenceManager.THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(nightMode)
    }

    fun applyLanguage(langCode: String) {
        val targetLocales = LocaleListCompat.forLanguageTags(langCode)
        if (AppCompatDelegate.getApplicationLocales() != targetLocales) {
            AppCompatDelegate.setApplicationLocales(targetLocales)
        }
    }

    fun show(context: Context) {
        val pref = PreferenceManager(context)
        val density = context.resources.displayMetrics.density
        val pad = (20 * density).toInt()
        val gap = (12 * density).toInt()

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, gap, pad, 0)
        }

        // --- Bagian 1: Pengaturan Tema ---
        val tvThemeTitle = TextView(context).apply {
            text = context.getString(R.string.settings_theme_title)
            textSize = 14f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        container.addView(tvThemeTitle)

        val rgTheme = RadioGroup(context).apply {
            orientation = RadioGroup.VERTICAL
            setPadding(0, (4 * density).toInt(), 0, gap)
        }

        val themeOptions = listOf(
            PreferenceManager.THEME_SYSTEM to context.getString(R.string.theme_system),
            PreferenceManager.THEME_LIGHT to context.getString(R.string.theme_light),
            PreferenceManager.THEME_DARK to context.getString(R.string.theme_dark)
        )

        val currentTheme = pref.getThemeMode()
        themeOptions.forEachIndexed { index, (key, label) ->
            val rb = RadioButton(context).apply {
                id = 100 + index
                text = label
                tag = key
                isChecked = (key == currentTheme)
            }
            rgTheme.addView(rb)
        }
        container.addView(rgTheme)

        // --- Bagian 2: Pengaturan Bahasa ---
        val tvLangTitle = TextView(context).apply {
            text = context.getString(R.string.settings_language_title)
            textSize = 14f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        container.addView(tvLangTitle)

        val rgLang = RadioGroup(context).apply {
            orientation = RadioGroup.VERTICAL
            setPadding(0, (4 * density).toInt(), 0, 0)
        }

        val langOptions = listOf(
            PreferenceManager.LANG_ID to "Bahasa Indonesia",
            PreferenceManager.LANG_EN to "English"
        )

        val currentLang = pref.getLanguage()
        langOptions.forEachIndexed { index, (key, label) ->
            val rb = RadioButton(context).apply {
                id = 200 + index
                text = label
                tag = key
                isChecked = (key == currentLang)
            }
            rgLang.addView(rb)
        }
        container.addView(rgLang)

        MaterialAlertDialogBuilder(context)
            .setTitle(context.getString(R.string.settings_title))
            .setView(container)
            .setPositiveButton(context.getString(R.string.btn_apply)) { dialog, _ ->
                val selectedThemeBtn = rgTheme.findViewById<RadioButton>(rgTheme.checkedRadioButtonId)
                val selectedLangBtn = rgLang.findViewById<RadioButton>(rgLang.checkedRadioButtonId)

                val newTheme = selectedThemeBtn?.tag as? String ?: PreferenceManager.THEME_SYSTEM
                val newLang = selectedLangBtn?.tag as? String ?: PreferenceManager.LANG_ID

                pref.saveThemeMode(newTheme)
                pref.saveLanguage(newLang)

                applyTheme(newTheme)
                applyLanguage(newLang)
                dialog.dismiss()
            }
            .setNegativeButton(context.getString(R.string.btn_cancel)) { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }
}