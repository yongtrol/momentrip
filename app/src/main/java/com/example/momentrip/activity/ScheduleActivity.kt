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
import com.naver.maps.map.overlay.PathOverlay
import androidx.core.graphics.ColorUtils
import android.graphics.Color
import android.content.ActivityNotFoundException
import android.net.Uri
import android.util.Log
import androidx.lifecycle.lifecycleScope
import com.example.momentrip.BuildConfig
import com.example.momentrip.dialog.EditScheduleDialog
import com.example.momentrip.network.NaverDirectionsClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch

class ScheduleActivity : AppCompatActivity() {

    // 네이버 지도 관련
    private var naverMap: NaverMap? = null
    private val markers = mutableListOf<Marker>()
    // 경로 선: 구간(1→2, 2→3, …)마다 따로 그림
    //  - 색: 진한 에메랄드 → 연한 에메랄드
    //  - 굵기: 앞 구간일수록 굵게(아래), 뒤 구간일수록 얇게(위)
    //    → 동선이 겹친 곳은 색 띠가 여러 겹으로 보임
    //  - 진행 방향 화살표
    private val routePaths = mutableListOf<PathOverlay>()
    private val routeArrow by lazy { OverlayImage.fromResource(R.drawable.ic_route_arrow) }

    // 도로 경로(Directions 5) 구간별 캐시: "출발좌표>도착좌표" -> 도로 좌표 목록
    // 같은 구간은 다시 요청하지 않음 (순서를 바꿔도 새로 생긴 구간만 요청)
    private val roadPathCache = HashMap<String, List<LatLng>>()
    private var routeJob: Job? = null
    private var currentRouteCoords: List<LatLng> = emptyList()

    private val db = FirebaseFirestore.getInstance()
    private val userId = MyApplication.auth.currentUser?.uid ?: "test_user_01"
    private var scheduleId: String = ""

    private var currentSchedule: Schedule? = null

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

        // 제목을 직접 눌러도 일정 정보 수정 다이얼로그 열기
        tvScheduleTitle.setOnClickListener {
            showEditScheduleInfoDialog()
        }

        // 상단 오른쪽 메뉴: 일정 수정 / 일정 삭제
        toolbar.inflateMenu(R.menu.menu_schedule)
        toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_edit_schedule -> {
                    showEditScheduleInfoDialog()
                    true
                }
                R.id.action_delete_schedule -> {
                    confirmDeleteSchedule()
                    true
                }
                else -> false
            }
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

        // 홈의 '최근 본 일정'용: 이 일정을 연 시각 기록 (updateTime은 건드리지 않음)
        db.collection("users").document(userId)
            .collection("schedule").document(scheduleId)
            .update("lastViewedAt", Timestamp.now())

        // 길찾기: 네이버 지도 앱으로 열기
        findViewById<Button>(R.id.btn_navigate).setOnClickListener {
            showNavigateDialog()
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

        // 바텀시트 기본 높이: 화면 높이의 35% (기기마다 비율이 같도록 코드에서 지정)
        val sheetPx = (resources.displayMetrics.heightPixels * 0.35f).toInt()
        com.google.android.material.bottomsheet.BottomSheetBehavior
            .from(findViewById<View>(R.id.bottomSheet))
            .peekHeight = sheetPx

        // 4. 네이버 지도 준비 (준비되면 현재 타임라인으로 마커/선 그리기)
        val mapFragment = supportFragmentManager.findFragmentById(R.id.map_fragment) as MapFragment
        mapFragment.getMapAsync { map ->
            naverMap = map
            // 바텀시트에 가려지지 않도록 지도 하단 여백을 바텀시트 높이만큼 지정
            map.setContentPadding(0, 0, 0, sheetPx)
            renderRouteOnMap()
        }

        // 5. Firestore에서 해당 일정의 timeLine 불러오기
        loadScheduleData()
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
        clearRoute()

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
        //    받아 둔 도로 경로가 있으면 그걸로, 없는 구간은 일단 직선으로 그린 뒤
        //    새 구간만 Directions 5로 요청해서 다시 그림
        currentRouteCoords = coords
        if (coords.size >= 2) {
            drawRoute(coords)
            requestMissingRoadPaths(coords)
        } else {
            routeJob?.cancel()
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

    private fun segmentKey(a: LatLng, b: LatLng) =
        "${a.latitude},${a.longitude}>${b.latitude},${b.longitude}"

    /** 구간별 선 좌표. 캐시에 있는 구간은 도로 경로, 없으면 직선(a → b). */
    private fun buildRouteParts(coords: List<LatLng>): List<List<LatLng>> =
        (0 until coords.size - 1).map { i ->
            val a = coords[i]
            val b = coords[i + 1]
            buildList {
                add(a)
                roadPathCache[segmentKey(a, b)]?.let { addAll(it) }
                add(b)
            }
        }

    /**
     * 구간 색: 첫 구간은 진한 에메랄드 → 마지막 구간은 연한 에메랄드.
     * 선이 겹쳐도 색으로 몇 번째 이동인지 구분 가능.
     */
    private fun segmentColors(count: Int): List<Int> {
        val light = Color.parseColor("#A3E4BC")
        val dark = Color.parseColor("#1B7A43")
        return (0 until count).map { i ->
            val t = if (count <= 1) 0.5f else i.toFloat() / (count - 1)
            ColorUtils.blendARGB(dark, light, t)  // 첫 구간 진함 → 마지막 구간 연함
        }
    }

    /**
     * 구간 굵기(dp): 마지막 구간 6dp에서 앞 구간으로 갈수록 굵게.
     * 구간이 많아도 가장 굵은 선이 18dp를 넘지 않도록 간격을 줄임.
     */
    private fun segmentWidthsDp(count: Int): List<Float> {
        val minW = 6f
        val maxW = 24f
        val step = if (count <= 1) 0f else minOf(3f, (maxW - minW) / (count - 1))
        return (0 until count).map { i -> minW + (count - 1 - i) * step }
    }

    private fun clearRoute() {
        routePaths.forEach { it.map = null }
        routePaths.clear()
    }

    private fun drawRoute(coords: List<LatLng>) {
        val map = naverMap ?: return
        clearRoute()

        val dp = resources.displayMetrics.density
        val parts = buildRouteParts(coords)
        val colors = segmentColors(parts.size)
        val widths = segmentWidthsDp(parts.size)

        parts.forEachIndexed { i, part ->
            if (part.first() == part.last() && part.size == 2) return@forEachIndexed // 같은 위치는 생략
            routePaths += PathOverlay().apply {
                this.coords = part
                color = colors[i]
                outlineColor = Color.WHITE
                width = (widths[i] * dp).toInt()
                outlineWidth = (1.5f * dp).toInt()    // 흰 테두리: 겹친 띠 사이 경계
                patternImage = routeArrow
                patternInterval = (36 * dp).toInt()   // 화살표 간격
                zIndex = i                            // 뒤 구간(얇은 선)이 위에 오도록
                this.map = map
            }
        }
    }

    /** 캐시에 없는 구간만 Directions 5로 요청하고, 받아오면 선을 다시 그림 */
    private fun requestMissingRoadPaths(coords: List<LatLng>) {
        routeJob?.cancel()

        val clientId = BuildConfig.NAVER_MAP_CLIENT_ID
        val clientSecret = BuildConfig.NAVER_MAP_CLIENT_SECRET
        Log.e("KEY_CHECK", "ID=[$clientId], SECRET=[$clientSecret]")
        if (clientId.isBlank() || clientSecret.isBlank()) {
            Log.w("ScheduleActivity", "NAVER_MAP_CLIENT_ID/SECRET이 없어 직선으로 표시합니다.")
            return
        }

        val missing = (0 until coords.size - 1)
            .map { coords[it] to coords[it + 1] }
            .filter { (a, b) -> a != b && !roadPathCache.containsKey(segmentKey(a, b)) }
            .distinctBy { (a, b) -> segmentKey(a, b) }
        if (missing.isEmpty()) return

        routeJob = lifecycleScope.launch {
            val results = missing.map { (a, b) ->
                async { segmentKey(a, b) to fetchRoadPath(clientId, clientSecret, a, b) }
            }.awaitAll()

            var updated = false
            results.forEach { (key, path) ->
                if (path != null) {
                    roadPathCache[key] = path
                    updated = true
                }
            }

            // 요청하는 동안 순서가 또 바뀌었으면 그리지 않음 (새 요청이 처리)
            if (updated && coords == currentRouteCoords && naverMap != null) {
                drawRoute(coords)
            }
        }
    }

    /** 한 구간(a → b)의 자동차 도로 경로. 실패하면 null (직선 유지, 캐시하지 않음) */
    private suspend fun fetchRoadPath(
        clientId: String,
        clientSecret: String,
        a: LatLng,
        b: LatLng
    ): List<LatLng>? {
        return try {
            val response = NaverDirectionsClient.service.getDrivingRoute(
                clientId = clientId,
                clientSecret = clientSecret,
                start = "${a.longitude},${a.latitude}",
                goal = "${b.longitude},${b.latitude}"
            )
            val body = response.body()
            if (!response.isSuccessful || body == null || body.code != 0) {
                Log.e("ScheduleActivity", "경로 요청 실패 HTTP ${response.code()} / code ${body?.code} ${body?.message}")
                return null
            }
            body.route?.values?.firstOrNull()?.firstOrNull()?.path
                ?.filter { it.size >= 2 }
                ?.map { LatLng(it[1], it[0]) } // [경도, 위도] -> LatLng(위도, 경도)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("ScheduleActivity", "경로 요청 중 예외", e)
            null
        }
    }

    // ───────────── 길찾기: 네이버 지도 앱으로 열기 ─────────────

    private fun showNavigateDialog() {
        val points = timeLineList
            .sortedBy { it.order }
            .filter { it.latitude != 0.0 || it.longitude != 0.0 }

        if (points.size < 2) {
            toast("길찾기는 위치가 있는 장소가 2곳 이상 필요해요")
            return
        }

        val modes = arrayOf("자동차 (전체 경로)", "도보 (전체 경로)", "대중교통 (구간 선택)")
        AlertDialog.Builder(this)
            .setTitle("네이버 지도로 길찾기")
            .setItems(modes) { _, which ->
                when (which) {
                    0 -> openNaverMapRoute("car", points)
                    1 -> openNaverMapRoute("walk", points)
                    2 -> showTransitSegmentDialog(points)
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    /** 대중교통은 경유지를 지원하지 않아서 구간(A → B)을 골라서 엶 */
    private fun showTransitSegmentDialog(points: List<TimeLineItem>) {
        if (points.size == 2) {
            openNaverMapRoute("public", points)
            return
        }
        val segments = (0 until points.size - 1).map { points[it] to points[it + 1] }
        val labels = segments.map { (a, b) -> "${a.order}. ${a.title} → ${b.order}. ${b.title}" }
            .toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("대중교통 구간 선택")
            .setItems(labels) { _, which ->
                val (a, b) = segments[which]
                openNaverMapRoute("public", listOf(a, b))
            }
            .setNegativeButton("취소", null)
            .show()
    }

    /**
     * 네이버 지도 앱 URL Scheme으로 길찾기 화면 열기
     * nmap://route/{car|walk|public}?slat=..&slng=..&sname=..&v1lat=..&dlat=..
     * 경유지는 최대 5곳 (대중교통은 경유지 미지원)
     */
    private fun openNaverMapRoute(mode: String, points: List<TimeLineItem>) {
        var route = points
        if (mode != "public" && route.size > 7) {
            toast("경유지는 최대 5곳까지라 앞의 7곳까지만 열어요")
            route = route.take(7)
        }

        fun navName(item: TimeLineItem): String =
            item.placeName.ifBlank { item.title.ifBlank { item.subLocation } }

        val start = route.first()
        val goal = route.last()
        val params = mutableListOf(
            "slat=${start.latitude}", "slng=${start.longitude}", "sname=${Uri.encode(navName(start))}",
            "dlat=${goal.latitude}", "dlng=${goal.longitude}", "dname=${Uri.encode(navName(goal))}"
        )
        if (mode != "public") {
            route.drop(1).dropLast(1).forEachIndexed { i, p ->
                val n = i + 1
                params += "v${n}lat=${p.latitude}"
                params += "v${n}lng=${p.longitude}"
                params += "v${n}name=${Uri.encode(navName(p))}"
            }
        }
        params += "appname=$packageName"

        val url = "nmap://route/$mode?" + params.joinToString("&")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // 네이버 지도 앱이 없으면 설치 화면으로
            toast("네이버 지도 앱이 필요해요")
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.nhn.android.nmap")))
            } catch (e2: ActivityNotFoundException) {
                // Play 스토어가 없는 기기(일부 에뮬레이터)는 웹으로
                startActivity(Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=com.nhn.android.nmap")))
            }
        }
    }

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
                currentSchedule = schedule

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
    /** 일정 삭제: 확인 후 Firestore에서 삭제하고 화면 닫기 */
    private fun confirmDeleteSchedule() {
        if (scheduleId.isEmpty()) return
        val name = tvScheduleTitle.text.toString()
        AlertDialog.Builder(this)
            .setTitle("일정 삭제")
            .setMessage("'$name' 일정을 삭제할까요?\n담아 둔 장소도 함께 삭제되며 되돌릴 수 없어요.")
            .setPositiveButton("삭제") { _, _ ->
                db.collection("users").document(userId)
                    .collection("schedule").document(scheduleId)
                    .delete()
                    .addOnSuccessListener {
                        toast("일정을 삭제했어요")
                        finish()
                    }
                    .addOnFailureListener { e -> toast("삭제 실패: ${e.message}") }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun showEditScheduleInfoDialog() {
        val schedule = currentSchedule ?: run {
            toast("일정 정보를 불러오는 중입니다.")
            return
        }
        EditScheduleDialog(this, supportFragmentManager, userId, schedule) { updated ->
            currentSchedule = updated
            tvScheduleTitle.text = updated.name
        }.show()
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
        val current = items[position]
        // placeName이 비어 있던 옛날 데이터라면, 수정 전 제목(current.title)을 원본 이름으로 보존
        val preservedPlaceName = current.placeName.ifBlank { current.title }
        items[position] = current.copy(
            title = newTitle,
            placeName = preservedPlaceName
        )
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