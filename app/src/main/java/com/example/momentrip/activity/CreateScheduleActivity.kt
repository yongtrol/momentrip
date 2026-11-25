package com.example.momentrip.activity

import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.momentrip.application.MyApplication
import com.example.momentrip.databinding.ActivityCreateScheduleBinding
import com.example.momentrip.model.Schedule
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale


class CreateScheduleActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCreateScheduleBinding
    private val db = FirebaseFirestore.getInstance()
    private val userId = MyApplication.auth.currentUser?.uid ?: "test_user_01"

    // Firestore에 전달할 Date/Timestamp 보관 변수
    private var startDate: Timestamp? = null
    private var endDate: Timestamp? = null

    private val dateFormatter = SimpleDateFormat("yyyy.MM.dd", Locale.KOREA)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreateScheduleBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 툴바 뒤로가기
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }

        binding.etStartDate.setOnClickListener {
            showDatePicker(isStart = true)
        }
        binding.etEndDate.setOnClickListener {
            showDatePicker(isStart = false)
        }

        binding.btnCreateSchedule.setOnClickListener {
            saveScheduleToFirestore()
        }

        // TODO: etStartDate, etEndDate 클릭 시 DatePickerDialog 표시
        // TODO: btnCreateSchedule 클릭 시 Firestore 저장 후 ActivitySchedule로 이동
    }

    private fun showDatePicker(isStart: Boolean) {
        val calendar = Calendar.getInstance()

        // 이미 선택된 날짜가 있다면 해당 날짜를 기본값으로 세팅
        val targetDate = if (isStart) startDate else endDate
        targetDate?.let { calendar.time = it.toDate() }

        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH)
        val day = calendar.get(Calendar.DAY_OF_MONTH)

        DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
            val selectedCalendar = Calendar.getInstance().apply {
                set(selectedYear, selectedMonth, selectedDay, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (isStart) {
                startDate = Timestamp(selectedCalendar.time)
                binding.etStartDate.setText(dateFormatter.format(startDate!!.toDate()))
            } else {
                endDate = Timestamp(selectedCalendar.time)
                binding.etEndDate.setText(dateFormatter.format(endDate!!.toDate()))
            }
        }, year, month, day).show()
    }

    private fun saveScheduleToFirestore() {
        val title = binding.etScheduleTitle.text.toString().trim()
        val location = binding.etScheduleLocation.text.toString().trim()

        // 유효성 검사
        if (title.isEmpty()) {
            toast("일정 제목을 입력해주세요.")
            binding.etScheduleTitle.requestFocus()
            return
        }

        if (location.isEmpty()) {
            toast("장소를 입력해주세요.")
            binding.etScheduleLocation.requestFocus()
            return
        }

        if (startDate == null || endDate == null) {
            toast("일정 기간을 모두 선택해주세요.")
            return
        }

        if (endDate!! < startDate!!) {
            toast("종료 날짜는 시작 날짜보다 빠를 수 없습니다.")
            return
        }

        // Firestore 저장 진행
        binding.btnCreateSchedule.isEnabled = false

        // 계정별 서브컬렉션 경로: users/{userId}/schedule
        val scheduleRef = db.collection("users").document(userId).collection("schedule").document()
        val newScheduleId = scheduleRef.id

        val newSchedule = Schedule(
            id = newScheduleId,
            name = title,
            location = location,
            timeLine = emptyList(),
            updateTime = Timestamp.now(),
            sTime = startDate!!,
            eTime = endDate!!
        )

        scheduleRef.set(newSchedule)
            .addOnSuccessListener {
                toast("일정이 등록되었습니다.")

                // 상세/수정 화면(ActivitySchedule)으로 이동
                // val intent = Intent(this, ScheduleActivity::class.java).apply {
                //     putExtra("scheduleId", newScheduleId)
                // }
                // startActivity(intent)

                finish()
            }
            .addOnFailureListener { e ->
                binding.btnCreateSchedule.isEnabled = true
                toast("저장에 실패했습니다: ${e.message}")
            }
    }

    private fun toast(message: String, long: Boolean = false) {
        Toast.makeText(this, message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
    }
}