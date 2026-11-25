package com.example.momentrip.activity

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.momentrip.R
import com.example.momentrip.application.MyApplication
import com.example.momentrip.model.Schedule
import com.example.momentrip.model.TimeLineItem
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.naver.maps.geometry.LatLng
import com.naver.maps.geometry.LatLngBounds
import com.naver.maps.map.CameraUpdate
import com.naver.maps.map.MapFragment
import com.naver.maps.map.NaverMap
import com.naver.maps.map.overlay.Marker
import com.naver.maps.map.overlay.OverlayImage
import com.naver.maps.map.overlay.PolylineOverlay
import android.graphics.Color

class ScheduleActivity : AppCompatActivity() {

    // 네이버 지도 관련
    private var naverMap: NaverMap? = null
    private val markers = mutableListOf<Marker>()
    private val routeLine = PolylineOverlay().apply {
        color = Color.parseColor("#0066FF")
        width = 12
        capType = PolylineOverlay.LineCap.Round
        joinType = PolylineOverlay.LineJoin.Round
    }

    private val db = FirebaseFirestore.getInstance()
    private val userId = MyApplication.auth.currentUser?.uid ?: "test_user_01"
    private var scheduleId: String = ""

    // 기존의 하드코딩 리스트 대신 빈 리스트로 시작하고, TimeLineItem 타입을 사용합니다.
    private val timeLineList = mutableListOf<TimeLineItem>()

    private lateinit var adapter: TimeLineAdapter
    private lateinit var itemTouchHelper: ItemTouchHelper

    private lateinit var layoutEmpty: View
    private lateinit var recyclerView: RecyclerView
    private lateinit var tvScheduleTitle: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_schedule)
        tvScheduleTitle = findViewById(R.id.et_schedule_title)

        val toolbar = findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbar)
        toolbar.setNavigationOnClickListener {
            finish() // 이전 화면(HomeFragment)으로 복귀
        }

        recyclerView = findViewById(R.id.rv_schedule_list)
        layoutEmpty = findViewById(R.id.layout_empty_timeline)
        val btnAddPlace = findViewById<Button>(R.id.btn_go_add_schedule)

        btnAddPlace.setOnClickListener {
            toast("여행지 검색 화면으로 이동")
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("TARGET_FRAGMENT", "SEARCH")
                putExtra("TARGET_SCHEDULE_ID", scheduleId) // 어느 일정에 넣을지 전달
            }
            startActivity(intent)
            finish()
        }

        // 1. 전달받은 scheduleId 확인
        scheduleId = intent.getStringExtra("scheduleId") ?: ""
        if (scheduleId.isEmpty()) {
            toast("일정 정보를 불러올 수 없습니다.")
            finish()
            return
        }

        val btnAddSchedule = findViewById<Button>(R.id.btn_add_schedule)
        btnAddSchedule.setOnClickListener {
            toast("여행지 검색 화면으로 이동")
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("TARGET_FRAGMENT", "SEARCH")
                putExtra("TARGET_SCHEDULE_ID", scheduleId) // 어느 일정에 넣을지 전달
            }
            startActivity(intent)
            finish()
        }

        val recyclerView = findViewById<RecyclerView>(R.id.rv_schedule_list)
        recyclerView.layoutManager = LinearLayoutManager(this)

        // 2. 어댑터 초기화 (TimeLineAdapter로 변경)
        adapter = TimeLineAdapter(
            items = timeLineList,
            onEditClick = { position -> showEditTitleDialog(position) },
        onItemClick = { position -> openDetail(position) },
        onStartDrag = { viewHolder -> itemTouchHelper.startDrag(viewHolder) },
        onListChanged = { saveTimeLineToFirestore() }
        )
        recyclerView.adapter = adapter

        val revealWidth = TimeLineAdapter.revealWidth(this)

        // 3. 드래그 앤 드롭 및 스와이프 리스너 등록
        itemTouchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN,
        ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun isLongPressDragEnabled(): Boolean = false

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                adapter.moveItem(
                    viewHolder.bindingAdapterPosition,
                target.bindingAdapterPosition
                )
                return true
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION) return
                if (direction == ItemTouchHelper.LEFT) {
                    adapter.openItem(position)
                } else {
                    adapter.closeOpened()
                }
            }

            override fun getSwipeThreshold(viewHolder: RecyclerView.ViewHolder): Float {
                return (revealWidth * 0.6f) / viewHolder.itemView.width.coerceAtLeast(1)
            }

            override fun onChildDraw(
                c: Canvas,
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder,
            dX: Float,
            dY: Float,
            actionState: Int,
            isCurrentlyActive: Boolean
            ) {
            if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE) {
                val holder = viewHolder as TimeLineAdapter.ScheduleViewHolder
                val base = if (adapter.isOpened(holder.bindingAdapterPosition)) -revealWidth else 0f
                holder.foreground.translationX = (base + dX).coerceIn(-revealWidth, 0f)
            } else {
                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
            }
        }

            override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
                super.onSelectedChanged(viewHolder, actionState)
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) {
                    adapter.closeOpened(fromDrag = true)
                    viewHolder?.itemView?.alpha = 0.85f
                }
            }

            override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(recyclerView, viewHolder)
                viewHolder.itemView.alpha = 1f
                (viewHolder as? TimeLineAdapter.ScheduleViewHolder)?.let { holder ->
                    holder.foreground.translationX =
                        if (adapter.isOpened(holder.bindingAdapterPosition)) -revealWidth else 0f
                }
                recyclerView.post {
                    adapter.renumber()
                    saveTimeLineToFirestore() // 드래그 완료 후 최종 순서 DB 반영
                }
            }
        })
        itemTouchHelper.attachToRecyclerView(recyclerView)

        // 4. 네이버 지도 준비 (준비되면 현재 타임라인으로 마커/선 그리기)
        val mapFragment = supportFragmentManager.findFragmentById(R.id.map_fragment) as MapFragment
        mapFragment.getMapAsync { map ->
            naverMap = map
            // 바텀시트(peekHeight 350dp)에 가려지지 않도록 지도 하단 여백 지정
            val sheetPx = (350 * resources.displayMetrics.density).toInt()
            map.setContentPadding(0, 0, 0, sheetPx)
            renderRouteOnMap()
        }

        // 5. Firestore에서 해당 일정의 timeLine 불러오기
        loadScheduleData()
        //injectDummyTimeLine()
    }

    /**
     * 타임라인 순서(order)대로 지도에 번호 마커를 찍고, 경로 선으로 잇는다.
     * 위도/경도가 0인(좌표 없는) 항목은 건너뛴다.
     */
    private fun renderRouteOnMap() {
        val map = naverMap ?: return

        // 기존 마커/선 제거
        markers.forEach { it.map = null }
        markers.clear()
        routeLine.map = null

        val points = timeLineList
            .sortedBy { it.order }
            .filter { it.latitude != 0.0 || it.longitude != 0.0 }

        if (points.isEmpty()) return

        val coords = points.map { LatLng(it.latitude, it.longitude) }

        // 1) 마커: 파란 핀 머리에 순번 숫자, 핀 아래에 장소 이름
        points.forEachIndexed { index, item ->
            val pinView = layoutInflater.inflate(R.layout.view_marker_number, null)
            pinView.findViewById<TextView>(R.id.tv_marker_number).text = item.order.toString()

            markers += Marker().apply {
                position = coords[index]
                icon = OverlayImage.fromView(pinView)
                captionText = item.title
                this.map = map
            }
        }

        // 2) 선 (좌표 2개 이상일 때만)
        if (coords.size >= 2) {
            routeLine.coords = coords
            routeLine.map = map
        }

        // 3) 카메라: 모든 지점이 보이도록
        val update = if (coords.size == 1) {
            CameraUpdate.scrollAndZoomTo(coords[0], 15.0)
        } else {
            val padding = (48 * resources.displayMetrics.density).toInt()
            CameraUpdate.fitBounds(LatLngBounds.from(coords), padding)
        }
        map.moveCamera(update)
    }

    /* private fun injectDummyTimeLine() {
        val dummyItems = listOf(
            TimeLineItem(
                order = 1,
                title = "광안리 해수욕장",
                subLocation = "부산 수영구 광안해변로 219",
                latitude = 35.1531696,
                longitude = 129.118666
            ),
            TimeLineItem(
                order = 2,
                title = "밀락더마켓",
                subLocation = "부산 수영구 민락수변로17번길 56",
                latitude = 35.15421,
                longitude = 129.1245
            ),
            TimeLineItem(
                order = 3,
                title = "해운대 블루라인파크",
                subLocation = "부산 해운대구 달맞이길62번길 13",
                latitude = 35.1587,
                longitude = 129.1724
            )
        )

        db.collection("users")
            .document(userId)
            .collection("schedule")
            .document(scheduleId)
            .update(
                mapOf(
                    "timeLine" to dummyItems,
                    "updateTime" to Timestamp.now()
                )
            )
            .addOnSuccessListener {
                toast("더미 데이터가 성공적으로 주입되었습니다!")
                loadScheduleData() // 다시 불러와서 즉시 화면 갱신
            }
    } */

    private fun updateEmptyView() {
        if (timeLineList.isEmpty()) {
            recyclerView.visibility = View.GONE
            layoutEmpty.visibility = View.VISIBLE
        } else {
            recyclerView.visibility = View.VISIBLE
            layoutEmpty.visibility = View.GONE
        }
    }

    private fun loadScheduleData() {
        db.collection("users")
            .document(userId)
            .collection("schedule")
            .document(scheduleId)
            .get()
            .addOnSuccessListener { documentSnapshot ->
                val schedule = documentSnapshot.toObject(Schedule::class.java)

                schedule?.let {
                    if (it.name.isNotEmpty()) {
                        tvScheduleTitle.text = it.name
                    }
                }

                schedule?.timeLine?.let { items ->
                    timeLineList.clear()
                    timeLineList.addAll(items.sortedBy { it.order })
                    adapter.notifyDataSetChanged()
                }
                updateEmptyView()
                renderRouteOnMap()
            }
            .addOnFailureListener {
                toast("타임라인 목록 로드 실패")
                updateEmptyView()
            }
    }

    // 타임라인 내용이 바뀌었을 때 Firestore에 다시 업데이트하는 함수
    private fun saveTimeLineToFirestore() {
        // 순서 변경·삭제·제목 수정 후 지도도 함께 갱신
        renderRouteOnMap()
        db.collection("users")
            .document(userId)
            .collection("schedule")
            .document(scheduleId)
            .update(
                mapOf(
                    "timeLine" to timeLineList,
        "updateTime" to Timestamp.now()
        )
        )
    }

    private fun openDetail(position: Int) {
        val item = timeLineList[position]
        toast("${item.title} 상세 화면으로 이동 ")
    }

    private fun showEditTitleDialog(position: Int) {
        val current = timeLineList[position]

        val editText = EditText(this).apply {
            setText(current.title)
            setSelection(text.length)
            inputType = InputType.TYPE_CLASS_TEXT
            isSingleLine = true
        }

        val container = FrameLayout(this).apply {
            val horizontal = (20 * resources.displayMetrics.density).toInt()
            val top = (8 * resources.displayMetrics.density).toInt()
            setPadding(horizontal, top, horizontal, 0)
            addView(
                editText,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
            )
            )
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("제목 수정")
        .setView(container)
        .setPositiveButton("확인") { _, _ ->
            val newTitle = editText.text.toString().trim()
            if (newTitle.isEmpty()) {
                toast("제목을 입력해 주세요")
            } else {
                adapter.updateTitle(position, newTitle)
                saveTimeLineToFirestore() // 수정한 제목 즉시 DB 저장
            }
        }
            .setNegativeButton("취소", null)
        .create()

        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dialog.show()
        editText.requestFocus()
    }
    private fun toast(message: String, long: Boolean = false) {
        Toast.makeText(this, message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
    }
}


class TimeLineAdapter(
    private val items: MutableList<TimeLineItem>,
    private val onItemClick: (Int) -> Unit,
    private val onEditClick: (Int) -> Unit,
    private val onStartDrag: (RecyclerView.ViewHolder) -> Unit,
    private val onListChanged: () -> Unit
) : RecyclerView.Adapter<TimeLineAdapter.ScheduleViewHolder>() {

    companion object {
        fun revealWidth(context: Context): Float = 60f * context.resources.displayMetrics.density
    }

    private var openedPosition = RecyclerView.NO_POSITION

    class ScheduleViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val foreground: View = view.findViewById(R.id.card_foreground)
        val tvOrder: TextView = view.findViewById(R.id.tv_item_order)
        val tvTitle: TextView = view.findViewById(R.id.tv_item_title)
        val tvDesc: TextView = view.findViewById(R.id.tv_item_desc)
        val btnEditItem: ImageView = view.findViewById(R.id.btn_edit_item)
        val ivDragHandle: ImageView = view.findViewById(R.id.iv_drag_handle)
        val btnDeleteItem: TextView = view.findViewById(R.id.btn_delete_item)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ScheduleViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_schedule_card, parent, false)
        return ScheduleViewHolder(view)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onBindViewHolder(holder: ScheduleViewHolder, position: Int) {
        val item = items[position]
        holder.tvOrder.text = item.order.toString()
        holder.tvTitle.text = item.title
        holder.tvDesc.text = item.subLocation

        holder.foreground.translationX =
            if (isOpened(position)) -revealWidth(holder.itemView.context) else 0f

        holder.foreground.setOnClickListener {
            val adapterPosition = holder.bindingAdapterPosition
            if (adapterPosition != RecyclerView.NO_POSITION) {
                if (isOpened(adapterPosition)) closeOpened() else onItemClick(adapterPosition)
            }
        }

        holder.btnEditItem.setOnClickListener {
            val adapterPosition = holder.bindingAdapterPosition
            if (adapterPosition != RecyclerView.NO_POSITION) {
                onEditClick(adapterPosition)
            }
        }

        holder.btnDeleteItem.setOnClickListener {
            val adapterPosition = holder.bindingAdapterPosition
            if (adapterPosition != RecyclerView.NO_POSITION && isOpened(adapterPosition)) {
                removeAt(adapterPosition)
            }
        }

        holder.ivDragHandle.setOnTouchListener { view, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                view.parent?.requestDisallowInterceptTouchEvent(true)
                onStartDrag(holder)
            }
            false
        }
    }

    override fun getItemCount(): Int = items.size

    fun updateTitle(position: Int, newTitle: String) {
        items[position] = items[position].copy(title = newTitle)
        notifyItemChanged(position)
    }

    fun moveItem(from: Int, to: Int) {
        if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) return
        val moved = items.removeAt(from)
        items.add(to, moved)
        notifyItemMoved(from, to)
    }

    fun renumber() {
        var changed = false
        items.forEachIndexed { index, item ->
            if (item.order != index + 1) {
                items[index] = item.copy(order = index + 1)
                changed = true
            }
        }
        if (changed) notifyItemRangeChanged(0, items.size, "renumber")
    }

    fun openItem(position: Int) {
        val previous = openedPosition
        openedPosition = position
        if (previous != RecyclerView.NO_POSITION && previous != position && previous < items.size) {
            notifyItemChanged(previous, "reveal")
        }
        notifyItemChanged(position)
    }

    fun closeOpened(fromDrag: Boolean = false) {
        val previous = openedPosition
        if (previous == RecyclerView.NO_POSITION) return
        openedPosition = RecyclerView.NO_POSITION
        if (previous < items.size) {
            if (fromDrag) notifyItemChanged(previous, "reveal") else notifyItemChanged(previous)
        }
    }

    fun isOpened(position: Int): Boolean =
    position != RecyclerView.NO_POSITION && position == openedPosition

    fun removeAt(position: Int) {
        if (position !in items.indices) return
        items.removeAt(position)
        openedPosition = RecyclerView.NO_POSITION
        notifyItemRemoved(position)
        renumber()
        onListChanged() // 삭제 후 DB 업데이트 반영
    }

}