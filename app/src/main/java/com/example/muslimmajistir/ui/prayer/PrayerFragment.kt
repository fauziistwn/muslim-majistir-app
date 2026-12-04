package com.example.muslimmajistir.ui.prayer

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.muslimmajistir.data.model.NotificationMode
import com.example.muslimmajistir.data.model.PrayerItem
import com.example.muslimmajistir.databinding.FragmentPrayerBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class PrayerFragment : Fragment() {

    private var _binding: FragmentPrayerBinding? = null
    private val binding get() = _binding!!

    private var totalSeconds = 1 * 3600 + 24 * 60 + 15
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var countdownRunnable: Runnable
    private lateinit var adapter: PrayerAdapter
    private lateinit var prayerList: List<PrayerItem>

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPrayerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        startLiveCountdown()
    }

    private fun setupRecyclerView() {
        prayerList = listOf(
            PrayerItem("1", "Fajr", "Dawn", "04:38", android.R.drawable.ic_menu_today, isActive = false, notificationMode = NotificationMode.NOTIFICATION),
            PrayerItem("2", "Dhuhr", "Midday", "11:56", android.R.drawable.ic_menu_day, isActive = false, notificationMode = NotificationMode.NOTIFICATION),
            PrayerItem("3", "Asr", "Afternoon", "15:08", android.R.drawable.ic_menu_day, isActive = false, notificationMode = NotificationMode.SILENT),
            PrayerItem("4", "Maghrib", "Sunset • Upcoming", "17:58", android.R.drawable.ic_menu_agenda, isActive = true, notificationMode = NotificationMode.ALARM),
            PrayerItem("5", "Isha", "Night", "19:07", android.R.drawable.ic_menu_recent_history, isActive = false, notificationMode = NotificationMode.OFF)
        )

        adapter = PrayerAdapter(prayerList) { item, position ->
            showNotificationDialog(item, position)
        }

        binding.rvPrayerTimes.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@PrayerFragment.adapter
        }
    }

    private fun showNotificationDialog(item: PrayerItem, position: Int) {
        val modes = NotificationMode.values()
        val options = modes.map { it.title }.toTypedArray()
        val checkedItem = modes.indexOf(item.notificationMode)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Atur Notifikasi ${item.name}")
            .setSingleChoiceItems(options, checkedItem) { dialog, which ->
                val selectedMode = modes[which]
                item.notificationMode = selectedMode
                adapter.notifyItemChanged(position)
                Toast.makeText(
                    requireContext(),
                    "Notifikasi ${item.name}: ${selectedMode.title}",
                    Toast.LENGTH_SHORT
                ).show()
                dialog.dismiss()
            }
            .setNegativeButton("Batal") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun startLiveCountdown() {
        countdownRunnable = object : Runnable {
            override fun run() {
                if (totalSeconds > 0) {
                    totalSeconds--
                    val hours = totalSeconds / 3600
                    val minutes = (totalSeconds % 3600) / 60
                    val seconds = totalSeconds % 60

                    _binding?.tvHeroCountdown?.text = String.format(
                        "Maghrib in %02d:%02d:%02d", hours, minutes, seconds
                    )
                    handler.postDelayed(this, 1000)
                }
            }
        }
        handler.post(countdownRunnable)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        handler.removeCallbacks(countdownRunnable)
        _binding = null
    }
}