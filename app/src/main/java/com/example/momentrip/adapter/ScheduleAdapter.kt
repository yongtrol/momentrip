package com.example.momentrip.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.momentrip.databinding.ItemScheduleBinding
import com.example.momentrip.model.Schedule
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ScheduleAdapter(
    private var scheduleList: List<Schedule>,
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
            val ddayStr = schedule.sTime?.let { timestamp ->
                // 1. 오늘 날짜의 자정 기준 세팅
                val todayCal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }

                // 2. 시작 날짜의 자정 기준 세팅
                val targetCal = Calendar.getInstance().apply {
                    time = timestamp.toDate()
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }

                // 3. 밀리초 차이를 일단위로 변환
                val diffMillis = targetCal.timeInMillis - todayCal.timeInMillis
                val diffDays = (diffMillis / (1000 * 60 * 60 * 24)).toInt()

                // 4. 형식 지정
                when {
                    diffDays == 0 -> "D-Day"
                    diffDays > 0 -> "D-$diffDays"
                    else -> "D+${-diffDays}"
                }
            } ?: ""

            binding.tvItemDate.text = if (startStr.isNotEmpty() && endStr.isNotEmpty()) {
                "$startStr ~ $endStr"
            } else {
                startStr
            }

            binding.tvItemDday.text = ddayStr

            binding.root.setOnClickListener {
                onItemClick(schedule)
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