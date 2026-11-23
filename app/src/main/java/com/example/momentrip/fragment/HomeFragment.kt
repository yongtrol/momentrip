package com.example.momentrip.fragment

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.momentrip.activity.CreateScheduleActivity
import com.example.momentrip.activity.ScheduleActivity
import com.example.momentrip.adapter.ScheduleAdapter
import com.example.momentrip.application.MyApplication
import com.example.momentrip.databinding.FragmentHomeBinding
import com.example.momentrip.model.Schedule
import com.google.firebase.firestore.FirebaseFirestore

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val db = FirebaseFirestore.getInstance()
    private val userId = MyApplication.auth.currentUser?.uid ?: "test_user_01"

    private lateinit var scheduleAdapter: ScheduleAdapter
    private val scheduleList = mutableListOf<Schedule>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initRecyclerView()
        loadSchedules()

        // 일정 만들기 버튼 클릭 리스너 등록
        binding.ScCreate.setOnClickListener {
            createNewSchedule()
        }
    }

    private fun loadSchedules() {
        // users -> {userId} -> schedule 컬렉션 감시 (최근 업데이트순 정렬)
        db.collection("users")
            .document(userId)
            .collection("schedule")
            .orderBy("updateTime", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    toast("일정을 불러오는 데 실패했습니다: ${error.message}")
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    // Firestore의 문서들을 Schedule 객체 리스트로 변환
                    val items = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(Schedule::class.java)
                    }

                    // 리스트 갱신 및 어댑터 알림
                    scheduleList.clear()
                    scheduleList.addAll(items)
                    scheduleAdapter.updateList(scheduleList)
                }
            }
    }

    private fun initRecyclerView() {
        scheduleAdapter = ScheduleAdapter(scheduleList) { selectedSchedule ->
            val intent = Intent(requireContext(), ScheduleActivity::class.java).apply {
            putExtra("scheduleId", selectedSchedule.id)
            }
            startActivity(intent)
            toast("${selectedSchedule.name}로 이동")
        }


        binding.rvScheduleList.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = scheduleAdapter
        }
    }

    private fun createNewSchedule() {
        val intent = Intent(requireContext(), CreateScheduleActivity::class.java)
        startActivity(intent)
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun toast(message: String, long: Boolean = false) {

        Toast.makeText(requireContext(), message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()

    }
}