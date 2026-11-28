package com.example.momentrip.adapter

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.momentrip.R
import com.example.momentrip.databinding.ItemScheduleBinding
import com.example.momentrip.model.Schedule
import com.example.momentrip.model.ScheduleStatus
import java.text.SimpleDateFormat
import java.util.Locale

class ScheduleAdapter(
    private var scheduleList: List<Schedule>,
    private val onEditClick: ((Schedule) -> Unit)? = null,
    private val onDeleteClick: ((Schedule) -> Unit)? = null,
    private val onItemClick: (Schedule) -> Unit
) : RecyclerView.Adapter<ScheduleAdapter.ScheduleViewHolder>() {

    private val dateFormatter = SimpleDateFormat("yyyy.MM.dd", Locale.KOREA)

    inner class ScheduleViewHolder(val binding: ItemScheduleBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(schedule: Schedule) {
            binding.tvItemTitle.text = schedule.name
            binding.tvItemLocation.text = "\uD83D\uDCCD" + schedule.location

            val startStr = schedule.sTime?.let { dateFormatter.format(it.toDate()) } ?: ""
            val endStr = schedule.eTime?.let { dateFormatter.format(it.toDate()) } ?: ""
            val ddayStr = ScheduleStatus.badgeText(schedule)

            binding.tvItemDate.text = if (startStr.isNotEmpty() && endStr.isNotEmpty()) {
                "$startStr ~ $endStr"
            } else {
                startStr
            }

            binding.tvItemDday.text = ddayStr

            val isPast = ScheduleStatus.of(schedule) == ScheduleStatus.PAST
            val context = binding.root.context

            if (isPast) {
                val grayText = ContextCompat.getColor(context, R.color.gray_500)
                binding.tvItemTitle.setTextColor(grayText)
                binding.tvItemLocation.setTextColor(grayText)
                binding.tvItemDate.setTextColor(grayText)

                binding.tvItemDday.setTextColor(ContextCompat.getColor(context, R.color.gray_700))
                binding.tvItemDday.backgroundTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(context, R.color.gray_200))
            } else {
                binding.tvItemTitle.setTextColor(ContextCompat.getColor(context, R.color.gray_900))
                binding.tvItemLocation.setTextColor(ContextCompat.getColor(context, R.color.gray_600))
                binding.tvItemDate.setTextColor(ContextCompat.getColor(context, R.color.gray_600))

                binding.tvItemDday.setTextColor(ContextCompat.getColor(context, R.color.blue_700))
                binding.tvItemDday.backgroundTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(context, R.color.blue_50))
            }

            binding.root.setOnClickListener {
                onItemClick(schedule)
            }

            binding.btnItemEdit.visibility =
                if (onEditClick != null) View.VISIBLE else View.GONE
            binding.btnItemEdit.setOnClickListener {
                onEditClick?.invoke(schedule)
            }

            binding.btnItemDelete.visibility =
                if (onDeleteClick != null) View.VISIBLE else View.GONE
            binding.btnItemDelete.setOnClickListener {
                onDeleteClick?.invoke(schedule)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ScheduleViewHolder {
        val binding = ItemScheduleBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ScheduleViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ScheduleViewHolder, position: Int) {
        holder.bind(scheduleList[position])
    }

    override fun getItemCount(): Int = scheduleList.size

    fun updateList(newList: List<Schedule>) {
        this.scheduleList = newList
        notifyDataSetChanged()
    }
}