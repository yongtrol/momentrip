package com.example.momentrip.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.momentrip.databinding.ItemScheduleBinding
import com.example.momentrip.model.Schedule
import com.example.momentrip.model.ScheduleStatus
import java.text.SimpleDateFormat
import java.util.Locale

class ScheduleAdapter(
    private var scheduleList: List<Schedule>,
    private val onDeleteClick: ((Schedule) -> Unit)? = null,  // 휴지통 버튼 (null이면 버튼 숨김)
    private val onItemClick: (Schedule) -> Unit
) : RecyclerView.Adapter<ScheduleAdapter.ScheduleViewHolder>() {

    private val dateFormatter = SimpleDateFormat("yyyy.MM.dd", Locale.KOREA)

    inner class ScheduleViewHolder(val binding: ItemScheduleBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(schedule: Schedule) {
            // item_schedule.xml 내부의 뷰 ID에 맞게 텍스트 바인딩
            // 예시: 제목, 지역, 기간 표시
            binding.tvItemTitle.text = schedule.name
            binding.tvItemLocation.text = "\uD83D\uDCCD"+schedule.location

            val startStr = schedule.sTime?.let { dateFormatter.format(it.toDate()) } ?: ""
            val endStr = schedule.eTime?.let { dateFormatter.format(it.toDate()) } ?: ""
            // D-n / D-Day(당일치기) / 진행 중 / 지난 일정 / 날짜 미정
            val ddayStr = ScheduleStatus.badgeText(schedule)

            binding.tvItemDate.text = if (startStr.isNotEmpty() && endStr.isNotEmpty()) {
                "$startStr ~ $endStr"
            } else {
                startStr
            }

            binding.tvItemDday.text = ddayStr

            binding.root.setOnClickListener {
                onItemClick(schedule)
            }

            binding.btnItemDelete.visibility =
                if (onDeleteClick != null) android.view.View.VISIBLE else android.view.View.GONE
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