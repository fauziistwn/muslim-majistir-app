package com.example.muslimmajistir.ui.calendar

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.muslimmajistir.R
import com.example.muslimmajistir.data.model.CalendarDay
import com.example.muslimmajistir.databinding.ItemCalendarDayBinding

class CalendarDayAdapter(
    private val days: List<CalendarDay>,
    private val onDayClick: (CalendarDay) -> Unit
) : RecyclerView.Adapter<CalendarDayAdapter.CalendarDayViewHolder>() {

    inner class CalendarDayViewHolder(val binding: ItemCalendarDayBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CalendarDayViewHolder {
        val binding = ItemCalendarDayBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return CalendarDayViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CalendarDayViewHolder, position: Int) {
        val day = days[position]
        val binding = holder.binding
        val context = holder.itemView.context

        if (day.hijriDay == null) {
            // Sel kosong sebelum tanggal 1
            binding.cellContainer.visibility = View.INVISIBLE
            return
        }

        binding.cellContainer.visibility = View.VISIBLE
        binding.tvHijriDay.text = day.hijriDay.toString()
        binding.tvGregorianDay.text = day.gregorianDay?.toString() ?: ""

        when {
            day.isToday -> {
                // Hari Ini (Hijau Emerald)
                binding.cellContainer.setBackgroundResource(R.drawable.bg_location_pill)
                binding.cellContainer.backgroundTintList =
                    ContextCompat.getColorStateList(context, R.color.primary_container_light)
                binding.tvHijriDay.setTextColor(
                    ContextCompat.getColor(context, R.color.on_primary_container_light)
                )
                binding.tvGregorianDay.setTextColor(
                    ContextCompat.getColor(context, R.color.primary_forest_dark)
                )
                binding.dotEvent.visibility = View.GONE
            }
            day.isEvent -> {
                // Hari Besar (Emas Secondary)
                binding.cellContainer.setBackgroundResource(R.drawable.bg_location_pill)
                binding.cellContainer.backgroundTintList =
                    ContextCompat.getColorStateList(context, R.color.secondary_container_light)
                binding.tvHijriDay.setTextColor(
                    ContextCompat.getColor(context, R.color.on_secondary_container_light)
                )
                binding.tvGregorianDay.setTextColor(
                    ContextCompat.getColor(context, R.color.secondary_gold_dark)
                )
                binding.dotEvent.visibility = View.VISIBLE
            }
            else -> {
                // Hari Standar
                binding.cellContainer.background = null
                binding.tvHijriDay.setTextColor(
                    ContextCompat.getColor(context, R.color.text_primary_light)
                )
                binding.tvGregorianDay.setTextColor(
                    ContextCompat.getColor(context, R.color.text_secondary_light)
                )
                binding.dotEvent.visibility = View.GONE
            }
        }

        holder.itemView.setOnClickListener {
            onDayClick(day)
        }
    }

    override fun getItemCount(): Int = days.size
}