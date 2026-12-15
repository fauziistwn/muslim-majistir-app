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

    private lateinit var prayerFragment: Fragment
    private lateinit var calendarFragment: Fragment
    private lateinit var compassFragment: Fragment
    private lateinit var mapFragment: Fragment
    private var activeFragment: Fragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        SettingsDialogHelper.applySavedSettings(this)
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState == null) {
            prayerFragment = PrayerFragment()
            calendarFragment = CalendarFragment()
            compassFragment = CompassFragment()
            mapFragment = MapBackgroundFragment()

            supportFragmentManager.beginTransaction()
                .add(R.id.fragment_container, mapFragment, "map").hide(mapFragment)
                .add(R.id.fragment_container, compassFragment, "compass").hide(compassFragment)
                .add(R.id.fragment_container, calendarFragment, "calendar").hide(calendarFragment)
                .add(R.id.fragment_container, prayerFragment, "prayer")
                .commit()

            activeFragment = prayerFragment
        } else {
            prayerFragment = supportFragmentManager.findFragmentByTag("prayer") ?: PrayerFragment()
            calendarFragment = supportFragmentManager.findFragmentByTag("calendar") ?: CalendarFragment()
            compassFragment = supportFragmentManager.findFragmentByTag("compass") ?: CompassFragment()
            mapFragment = supportFragmentManager.findFragmentByTag("map") ?: MapBackgroundFragment()
            activeFragment = listOf(prayerFragment, calendarFragment, compassFragment, mapFragment)
                .firstOrNull { !it.isHidden } ?: prayerFragment
        }

        binding.bottomNavigation.setOnItemSelectedListener { item ->
            val target = when (item.itemId) {
                R.id.navigation_prayer -> prayerFragment
                R.id.navigation_calendar -> calendarFragment
                R.id.navigation_compass -> compassFragment
                R.id.navigation_map -> mapFragment
                else -> return@setOnItemSelectedListener false
            }
            switchFragment(target)
            true
        }
    }

    private fun switchFragment(target: Fragment) {
        if (target == activeFragment) return
        val tx = supportFragmentManager.beginTransaction()
        activeFragment?.let { tx.hide(it) }
        tx.show(target).commit()
        activeFragment = target
    }
}