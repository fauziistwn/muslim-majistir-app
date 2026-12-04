package com.example.muslimmajistir.ui.calendar

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.muslimmajistir.data.model.IslamicEvent
import com.example.muslimmajistir.databinding.ItemIslamicEventBinding

class IslamicEventAdapter(
    private val events: List<IslamicEvent>
) : RecyclerView.Adapter<IslamicEventAdapter.EventViewHolder>() {

    inner class EventViewHolder(val binding: ItemIslamicEventBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EventViewHolder {
        val binding = ItemIslamicEventBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return EventViewHolder(binding)
    }

    override fun onBindViewHolder(holder: EventViewHolder, position: Int) {
        val event = events[position]
        val binding = holder.binding

        binding.tvEventHijriDay.text = event.dayNumber
        binding.tvEventHijriMonth.text = event.monthShort
        binding.tvEventTitle.text = event.title
        binding.tvEventGregorian.text = event.dateGregorianStr
        binding.tvEventBadge.text = event.badgeCategory
    }

    override fun getItemCount(): Int = events.size
}