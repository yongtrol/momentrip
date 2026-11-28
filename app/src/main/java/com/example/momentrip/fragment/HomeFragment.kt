package com.example.momentrip.fragment

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.util.Log
import android.util.Log.e
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.momentrip.R
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.example.momentrip.activity.CreateScheduleActivity
import com.example.momentrip.activity.ScheduleActivity
import com.example.momentrip.adapter.ScheduleAdapter
import com.example.momentrip.application.MyApplication
import com.example.momentrip.databinding.FragmentHomeBinding
import com.example.momentrip.model.Schedule
import com.example.momentrip.model.ScheduleStatus
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import org.checkerframework.checker.units.qual.C
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val db = FirebaseFirestore.getInstance()
    private val userId = MyApplication.auth.currentUser?.uid ?: "test_user_01"

    private var scheduleListener: ListenerRegistration? = null

    private lateinit var scheduleAdapter: ScheduleAdapter
    private val scheduleList = mutableListOf<Schedule>()

    private val dateFormatter = SimpleDateFormat("yyyy.MM.dd", Locale.KOREA)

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

        // 빈 상태 카드 버튼: 일정 만들기 / 검색 탭으로 이동해 여행지 찾기
        binding.btnEmptyCreateSchedule.setOnClickListener {
            createNewSchedule()
        }
        binding.btnEmptyFindPlace.setOnClickListener {
            requireActivity()
                .findViewById<BottomNavigationView>(R.id.bottom_navigation)
                ?.selectedItemId = R.id.nav_search
        }
    }

    private fun loadSchedules() {
        // 중복 구독 방지를 위해 기존 리스너가 있다면 먼저 제거
        scheduleListener?.remove()

        // 현재 로그인된 사용자가 없으면 구독 시작하지 않음
        val currentUid = MyApplication.auth.currentUser?.uid ?: return

        // users -> {userId} -> schedule 컬렉션 감시 (최근 업데이트순 정렬)
        scheduleListener = db.collection("users")
            .document(userId)
            .collection("schedule")
            .orderBy("updateTime", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                // 프래그먼트가 화면에서 분리되었거나 뷰가 이미 파괴되었으면 즉시 중단
                if (!isAdded || _binding == null) return@addSnapshotListener

                if (error != null) {
                    Log.e("HomeFragment", "일정 로드 실패", error)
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

                    bindTopWidgets(items)
                }
            }
    }

    //상단 위젯 데이터 바인딩
    private fun bindTopWidgets(schedules: List<Schedule>) {
        if (!isAdded || _binding == null) return

        // 위젯 1: 곧 다가오는 일정
        //  - 지난 일정(마지막 날짜가 지난 것)과 날짜 미정은 제외
        //  - 진행 중 / 오늘(D-Day) / 다가오는 일정 중 시작일이 가장 빠른 것
        //    (진행 중인 여행은 시작일이 오늘 이전이라 자연스럽게 가장 먼저 나옴)
        val upcomingSchedule = schedules
            .filter { ScheduleStatus.of(it).isActive }
            .minByOrNull { it.sTime!!.seconds }

        binding.cardUpcoming.visibility = if (upcomingSchedule != null) View.VISIBLE else View.GONE
        binding.emptyUpcoming.visibility = if (upcomingSchedule != null) View.GONE else View.VISIBLE

        upcomingSchedule?.let { schedule ->
            binding.scTitle.text = schedule.name
            binding.scLocate.text = "📍 ${schedule.location}"
            binding.scDate.text = formatSchedulePeriod(schedule)
            binding.scDday.text = ScheduleStatus.badgeText(schedule)

            // 연필 아이콘 클릭 -> 일정 정보 수정 다이얼로그
            binding.btnEditUpcoming.setOnClickListener {
                openEditScheduleDialog(schedule)
            }

            // 카드 클릭 시 상세 페이지 이동
            (binding.scDday.parent as? View)?.setOnClickListener {
                openScheduleDetail(schedule)
            }
        }

        // 위젯 2: 최근 본 일정 (지난 일정 포함)
        //  - 일정 화면을 마지막으로 연 시각(lastViewedAt), 본 적이 없으면 수정 시각(updateTime) 기준
        val recentSchedule = schedules.maxByOrNull { (it.lastViewedAt ?: it.updateTime).seconds }

        binding.cardRecent.visibility = if (recentSchedule != null) View.VISIBLE else View.GONE
        binding.emptyRecent.visibility = if (recentSchedule != null) View.GONE else View.VISIBLE

        recentSchedule?.let { schedule ->
            val isPast = ScheduleStatus.of(schedule) == ScheduleStatus.PAST

            binding.RecentScTitle.text = schedule.name
            binding.RecentScLocate.text = "📍 ${schedule.location}"
            binding.RecentScDate.text = formatSchedulePeriod(schedule)
            binding.RecentScDday.text = ScheduleStatus.badgeText(schedule)

            binding.btnEditRecent.setOnClickListener {
                openEditScheduleDialog(schedule)
            }

            val context = requireContext()
            if (isPast) {
                binding.cardRecent.setCardBackgroundColor(ContextCompat.getColor(context, R.color.gray_500))
            }
            else {
                binding.cardRecent.setCardBackgroundColor(android.graphics.Color.parseColor("#2563EB"))
            }

            // 카드 클릭 시 상세 페이지 이동
            (binding.RecentScDday.parent as? View)?.setOnClickListener {
                openScheduleDetail(schedule)
            }
        }
    }

    private fun formatSchedulePeriod(schedule: Schedule): String {
        val startStr = schedule.sTime?.let { dateFormatter.format(it.toDate()) } ?: ""
        val endStr = schedule.eTime?.let { dateFormatter.format(it.toDate()) } ?: ""
        return if (startStr.isNotEmpty() && endStr.isNotEmpty()) {
            "🗓️ $startStr ~ $endStr"
        } else if (startStr.isNotEmpty()) {
            "🗓️ $startStr"
        } else {
            "🗓️ 일정 미정"
        }
    }

    private fun calculateDday(timestamp: Timestamp?): String {
        if (timestamp == null) return "D-Day"

        val todayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val targetCal = Calendar.getInstance().apply {
            time = timestamp.toDate()
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val diffMillis = targetCal.timeInMillis - todayCal.timeInMillis
        val diffDays = (diffMillis / (1000 * 60 * 60 * 24)).toInt()

        return when {
            diffDays == 0 -> "D-Day"
            diffDays > 0 -> "D-$diffDays"
            else -> "D+${-diffDays}"
        }
    }

    private fun openScheduleDetail(schedule: Schedule) {
        val intent = Intent(requireContext(), ScheduleActivity::class.java).apply {
            putExtra("scheduleId", schedule.id)
        }
        startActivity(intent)
        toast("${schedule.name}로 이동")
    }

    private fun openEditScheduleDialog(schedule: Schedule) {
        val ctx = context ?: return
        com.example.momentrip.dialog.EditScheduleDialog(
            context = ctx,
            fragmentManager = parentFragmentManager,
            userId = userId,
            schedule = schedule
        ) {
            // Firestore 실시간 스냅샷 리스너가 자동으로 UI를 갱신하므로 별도 처리 불필요
        }.show()
    }

    private fun initRecyclerView() {
        scheduleAdapter = ScheduleAdapter(
            scheduleList,
            onEditClick = { schedule -> openEditScheduleDialog(schedule) },
            onDeleteClick = { schedule -> confirmDeleteSchedule(schedule) }
        ) { selectedSchedule ->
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

    /** 일정 삭제 (확인 후 Firestore에서 삭제 → 목록은 스냅샷 리스너가 자동 갱신) */
    private fun confirmDeleteSchedule(schedule: Schedule) {
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("일정 삭제")
            .setMessage("'${schedule.name}' 일정을 삭제할까요?\n담아 둔 장소도 함께 삭제되며 되돌릴 수 없어요.")
            .setPositiveButton("삭제") { _, _ ->
                db.collection("users").document(userId)
                    .collection("schedule").document(schedule.id)
                    .delete()
                    .addOnSuccessListener { if (isAdded) toast("일정을 삭제했어요") }
                    .addOnFailureListener { e -> if (isAdded) toast("삭제 실패: ${e.message}") }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun createNewSchedule() {
        val intent = Intent(requireContext(), CreateScheduleActivity::class.java)
        startActivity(intent)
    }


    override fun onDestroyView() {
        // 뷰가 파괴될 때 Firestore 실시간 리스너 반드시 해제
        scheduleListener?.remove()
        scheduleListener = null
        super.onDestroyView()
        _binding = null
    }

    private fun toast(message: String, long: Boolean = false) {
        context?.let { ctx ->
            Toast.makeText(
                ctx,
                message,
                if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
            ).show()
        }
    }
}