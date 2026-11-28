package com.example.momentrip.dialog

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.DialogFragment
import com.example.momentrip.R
import com.example.momentrip.activity.CreateScheduleActivity
import com.example.momentrip.activity.ScheduleActivity
import com.example.momentrip.application.MyApplication
import com.example.momentrip.model.Schedule
import com.example.momentrip.model.TimeLineItem
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

class AddScheduleDialog : DialogFragment() {

    private val db = FirebaseFirestore.getInstance()
    private val userId = MyApplication.auth.currentUser?.uid ?: "test_user_01"

    private val scheduleList = mutableListOf<Schedule>()
    private var selectedIndex = -1
    private var btnSelectSchedule: Button? = null

    companion object {
        fun newInstance(
            placeTitle: String,
            address: String = "",
            latitude: Double = 0.0,
            longitude: Double = 0.0
        ): AddScheduleDialog {
            return AddScheduleDialog().apply {
                arguments = Bundle().apply {
                    putString("PLACE_TITLE", placeTitle)
                    putString("PLACE_ADDRESS", address)
                    putDouble("PLACE_LAT", latitude)
                    putDouble("PLACE_LNG", longitude)
                }
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.dialog_add_schedule, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val placeTitle = arguments?.getString("PLACE_TITLE") ?: "여행지"
        val placeAddress = arguments?.getString("PLACE_ADDRESS") ?: ""
        val latitude = arguments?.getDouble("PLACE_LAT") ?: 0.0
        val longitude = arguments?.getDouble("PLACE_LNG") ?: 0.0

        val tvTitle = view.findViewById<TextView>(R.id.tvDialogPlaceTitle)
        btnSelectSchedule = view.findViewById(R.id.btnPickDate)
        val etMemo = view.findViewById<EditText>(R.id.etMemo)
        val btnCancel = view.findViewById<Button>(R.id.btnCancel)
        val btnSave = view.findViewById<Button>(R.id.btnSave)

        tvTitle.text = placeTitle
        etMemo.hint = "일정에 표시할 이름 (비워두면 기본 장소명)"

        // 1. 일정 선택 버튼 클릭: [기존 일정 목록 + "+ 새 일정 만들기"]
        btnSelectSchedule?.setOnClickListener {
            val options = ArrayList<String>()
            scheduleList.forEach { schedule ->
                val count = schedule.timeLine.size
                val title = schedule.name.ifEmpty { "제목 없는 일정" }
                options.add("$title (${count}개 장소)")
            }
            options.add("+ 새 일정 만들기")

            AlertDialog.Builder(requireContext())
                .setTitle("어느 일정에 추가할까요?")
                .setItems(options.toTypedArray()) { _, which ->
                    if (which < scheduleList.size) {
                        // 기존 일정 선택
                        selectedIndex = which
                        btnSelectSchedule?.text = scheduleList[which].name.ifEmpty { "제목 없는 일정" }
                    } else {
                        // "+ 새 일정 만들기" 선택 -> CreateScheduleActivity로 이동 후 복귀
                        val intent = Intent(requireContext(), CreateScheduleActivity::class.java).apply {
                            putExtra("FROM_ADD_DIALOG", true)
                        }
                        startActivity(intent)
                    }
                }
                .setNegativeButton("취소", null)
                .show()
        }

        btnCancel.setOnClickListener { dismiss() }

        // 2. 저장 버튼 클릭: 선택한 기존 일정에 장소 추가 후 ScheduleActivity로 이동
        btnSave.setOnClickListener {
            if (selectedIndex !in scheduleList.indices) {
                Toast.makeText(requireContext(), "추가할 여행 일정을 선택해주세요", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val targetSchedule = scheduleList[selectedIndex]
            val customTitle = etMemo.text.toString().trim()
            val finalTitle = customTitle.ifEmpty { placeTitle }

            // 중복 추가 방지 (같은 일정 안에 동일 장소명 또는 동일 좌표가 이미 있는 경우)
            val isDuplicate = targetSchedule.timeLine.any { existing ->
                existing.title == finalTitle ||
                        (latitude != 0.0 && longitude != 0.0 &&
                                existing.latitude == latitude && existing.longitude == longitude)
            }
            if (isDuplicate) {
                Toast.makeText(requireContext(), "이미 '${targetSchedule.name}' 일정에 포함된 장소입니다.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnSave.isEnabled = false

            val updatedTimeLine = targetSchedule.timeLine.toMutableList()
            updatedTimeLine.add(
                TimeLineItem(
                    order = updatedTimeLine.size + 1,
                    title = finalTitle,
                    placeName = placeTitle,
                    subLocation = placeAddress,
                    latitude = latitude,
                    longitude = longitude
                )
            )

            db.collection("users").document(userId)
                .collection("schedule").document(targetSchedule.id)
                .update(
                    mapOf(
                        "timeLine" to updatedTimeLine,
                        "updateTime" to Timestamp.now()
                    )
                )
                .addOnSuccessListener {
                    if (!isAdded) return@addOnSuccessListener
                    Toast.makeText(requireContext(), "'${targetSchedule.name}'에 추가되었습니다", Toast.LENGTH_SHORT).show()
                    openScheduleActivity(targetSchedule.id)
                }
                .addOnFailureListener { e ->
                    if (!isAdded) return@addOnFailureListener
                    btnSave.isEnabled = true
                    Toast.makeText(requireContext(), "저장 실패: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }
    }

    private fun openScheduleActivity(targetScheduleId: String) {
        val ctx = context ?: return
        val intent = Intent(ctx, ScheduleActivity::class.java).apply {
            putExtra("scheduleId", targetScheduleId)
        }
        startActivity(intent)
        dismiss()
    }

    override fun onResume() {
        super.onResume()
        loadSchedulesFromFirestore()
    }

    private fun loadSchedulesFromFirestore() {
        btnSelectSchedule?.text = "일정을 불러오는 중..."
        btnSelectSchedule?.isEnabled = false

        db.collection("users").document(userId)
            .collection("schedule")
            .orderBy("updateTime", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { snapshot ->
                if (!isAdded) return@addOnSuccessListener

                scheduleList.clear()
                for (doc in snapshot.documents) {
                    val item = doc.toObject(Schedule::class.java)?.copy(id = doc.id)
                    if (item != null) scheduleList.add(item)
                }

                btnSelectSchedule?.isEnabled = true
                if (scheduleList.isNotEmpty()) {
                    selectedIndex = 0
                    btnSelectSchedule?.text = scheduleList[0].name.ifEmpty { "제목 없는 일정" }
                } else {
                    selectedIndex = -1
                    btnSelectSchedule?.text = "추가할 여행 일정 선택"
                }
            }
            .addOnFailureListener {
                if (!isAdded) return@addOnFailureListener
                btnSelectSchedule?.isEnabled = true
                btnSelectSchedule?.text = "+ 새 일정 만들기"
            }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            val width = (resources.displayMetrics.widthPixels * 0.90).toInt()
            setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }
}