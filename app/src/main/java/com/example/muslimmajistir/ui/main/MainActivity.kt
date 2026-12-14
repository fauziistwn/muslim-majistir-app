package com.example.muslimmajistir.ui.main

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.example.muslimmajistir.R
import com.example.muslimmajistir.databinding.ActivityMainBinding
import com.example.muslimmajistir.ui.calendar.CalendarFragment
import com.example.muslimmajistir.ui.compass.CompassFragment
import com.example.muslimmajistir.ui.map.MapBackgroundFragment
import com.example.muslimmajistir.ui.prayer.PrayerFragment
import com.example.muslimmajistir.utils.SettingsDialogHelper

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        SettingsDialogHelper.applySavedSettings(this)
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Halaman default saat aplikasi dibuka: Jadwal Sholat
        if (savedInstanceState == null) {
            loadFragment(PrayerFragment())
        }

        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.navigation_prayer -> {
                    loadFragment(PrayerFragment())
                    true
                }
                R.id.navigation_calendar -> {
                    loadFragment(CalendarFragment())
                    true
                }
                R.id.navigation_compass -> {
                    loadFragment(CompassFragment())
                    true
                }
                R.id.navigation_map -> {
                    loadFragment(MapBackgroundFragment())
                    true
                }
                else -> false
            }
        }
    }

    private fun loadFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .commit()
    }
}