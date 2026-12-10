package com.example.muslimmajistir.ui.prayer

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.muslimmajistir.R
import com.example.muslimmajistir.data.model.NotificationMode
import com.example.muslimmajistir.data.model.PrayerItem
import com.example.muslimmajistir.databinding.ItemPrayerTimeBinding

class PrayerAdapter(
    private val items: List<PrayerItem>,
    private val onNotificationClick: (PrayerItem, Int) -> Unit
) : RecyclerView.Adapter<PrayerAdapter.PrayerViewHolder>() {

    inner class PrayerViewHolder(val binding: ItemPrayerTimeBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PrayerViewHolder {
        val binding = ItemPrayerTimeBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return PrayerViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PrayerViewHolder, position: Int) {
        val item = items[position]
        val binding = holder.binding
        val context = holder.itemView.context

        binding.tvPrayerName.text = item.name
        binding.tvPrayerSubtitle.text = item.subtitle
        binding.tvPrayerTime.text = item.time
        binding.imgPrayerIcon.setImageResource(item.iconResId)

        // Ubah warna dan tampilan ikon lonceng sesuai mode aktif
        when (item.notificationMode) {
            NotificationMode.ADZAN -> {
                binding.btnNotification.setImageResource(android.R.drawable.ic_lock_silent_mode_off)
                binding.btnNotification.setColorFilter(
                    ContextCompat.getColor(context, R.color.primary_emerald)
                )
            }
            NotificationMode.NOTIFICATION -> {
                binding.btnNotification.setImageResource(android.R.drawable.ic_popup_reminder)
                binding.btnNotification.setColorFilter(
                    ContextCompat.getColor(context, R.color.primary_emerald)
                )
            }
            NotificationMode.SILENT -> {
                binding.btnNotification.setImageResource(android.R.drawable.ic_popup_reminder)
                binding.btnNotification.setColorFilter(
                    ContextCompat.getColor(context, R.color.secondary_gold)
                )
            }
            NotificationMode.OFF -> {
                binding.btnNotification.setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
                binding.btnNotification.setColorFilter(
                    ContextCompat.getColor(context, R.color.outline_light)
                )
            }
        }

        if (item.isActive) {
            binding.cardPrayerItem.setCardBackgroundColor(
                ContextCompat.getColor(context, R.color.primary_container_light)
            )
            binding.tvPrayerName.setTextColor(
                ContextCompat.getColor(context, R.color.on_primary_container_light)
            )
            binding.tvPrayerSubtitle.setTextColor(
                ContextCompat.getColor(context, R.color.primary_forest_dark)
            )
            binding.tvPrayerTime.setTextColor(
                ContextCompat.getColor(context, R.color.on_primary_container_light)
            )
            binding.dotActive.visibility = View.VISIBLE
        } else {
            binding.cardPrayerItem.setCardBackgroundColor(
                ContextCompat.getColor(context, R.color.surface_light)
            )
            binding.tvPrayerName.setTextColor(
                ContextCompat.getColor(context, R.color.text_primary_light)
            )
            binding.tvPrayerSubtitle.setTextColor(
                ContextCompat.getColor(context, R.color.text_secondary_light)
            )
            binding.tvPrayerTime.setTextColor(
                ContextCompat.getColor(context, R.color.text_primary_light)
            )
            binding.dotActive.visibility = View.GONE
        }

        binding.btnNotification.setOnClickListener {
            onNotificationClick(item, holder.adapterPosition)
        }
    }

    override fun getItemCount(): Int = items.size
}