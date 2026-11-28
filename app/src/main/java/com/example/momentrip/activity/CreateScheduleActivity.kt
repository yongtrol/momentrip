package com.example.momentrip.activity

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.momentrip.R
import com.example.momentrip.application.MyApplication
import com.example.momentrip.databinding.ActivityCreateScheduleBinding
import com.example.momentrip.model.Schedule
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class CreateScheduleActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCreateScheduleBinding
    private val db = FirebaseFirestore.getInstance()

    // 저장 시점의 최신 로그인 사용자 UID를 안전하게 조회
    private val userId: String
        get() = MyApplication.auth.currentUser?.uid ?: "test_user_01"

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

        binding.etDateRange.setOnClickListener {
            showDateRangePicker()
        }

        binding.btnCreateSchedule.setOnClickListener {
            saveScheduleToFirestore()
        }
    }

    private fun showDateRangePicker() {
        val builder = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText("여행 기간 선택")
            .setTheme(R.style.CustomMaterialCalendarTheme)

        if (startDate != null && endDate != null) {
            builder.setSelection(
                androidx.core.util.Pair(startDate!!.toDate().time, endDate!!.toDate().time)
            )
        }

        val dateRangePicker = builder.build()

        dateRangePicker.addOnPositiveButtonClickListener { selection ->
            val first = selection?.first ?: return@addOnPositiveButtonClickListener
            val second = selection.second ?: return@addOnPositiveButtonClickListener

            val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))

            utcCal.time = java.util.Date(first)
            val startCal = Calendar.getInstance().apply {
                set(utcCal.get(Calendar.YEAR), utcCal.get(Calendar.MONTH), utcCal.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }

            // 종료일은 당일치기나 마지막 날 낮 시간대에도 진행 중으로 판별되도록 23:59:59로 설정
            utcCal.time = java.util.Date(second)
            val endCal = Calendar.getInstance().apply {
                set(utcCal.get(Calendar.YEAR), utcCal.get(Calendar.MONTH), utcCal.get(Calendar.DAY_OF_MONTH), 23, 59, 59)
                set(Calendar.MILLISECOND, 999)
            }

            startDate = Timestamp(startCal.time)
            endDate = Timestamp(endCal.time)

            val startStr = dateFormatter.format(startCal.time)
            val endStr = dateFormatter.format(endCal.time)

            binding.etDateRange.setText(
                if (startStr == endStr) "$startStr (당일치기)" else "$startStr ~ $endStr"
            )
        }

        dateRangePicker.show(supportFragmentManager, "DATE_RANGE_PICKER")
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

                val isFromAddDialog = intent.getBooleanExtra("FROM_ADD_DIALOG", false)
                if (!isFromAddDialog) {
                    // 일반 경로(홈 등)에서 새 일정을 만든 경우 -> 바로 ScheduleActivity로 이동
                    val intent = Intent(this, ScheduleActivity::class.java).apply {
                        putExtra("scheduleId", newScheduleId)
                    }
                    startActivity(intent)
                }

                // AddScheduleDialog에서 넘어온 경우 -> ScheduleActivity를 띄우지 않고 직전 다이얼로그 화면으로 복귀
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