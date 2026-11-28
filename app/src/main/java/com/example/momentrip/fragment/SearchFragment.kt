package com.example.momentrip.fragment

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.momentrip.BuildConfig
import com.example.momentrip.R
import com.example.momentrip.adapter.TouristAdapter
import com.example.momentrip.application.MyApplication
import com.example.momentrip.databinding.FragmentSearchBinding
import com.example.momentrip.databinding.PopupFilterMenuBinding
import com.example.momentrip.model.PlaceItem
import com.example.momentrip.network.RetrofitClient
import com.example.momentrip.repository.CategoryRepository
import com.example.momentrip.repository.RegionRepository
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


class SearchFragment : Fragment() {
    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!

    private lateinit var touristAdapter: TouristAdapter

    private lateinit var chipButtons: List<Button>
    private val selectedCategories = mutableSetOf<String>()
    private var searchJob: Job? = null
    // 취향에서 고른 선호 지역 (Firestore users/{uid}.regions). 비어 있으면 전국
    private val selectedRegions = mutableListOf<String>()

    private val db = FirebaseFirestore.getInstance()
    private val userId = MyApplication.auth.currentUser?.uid ?: "test_user_01"

    // TourAPI 인증키: local.properties의 TOUR_API_KEY (코드/Git에 키를 직접 쓰지 않음)
    private val serviceKey = BuildConfig.TOUR_API_KEY



    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initRecyclerView()
        initChipGroup()
        initFilterBottomSheet()
        initSearchBox()

        loadUserPreferences()
    }

    /** 적용 중인 지역 줄: 누르면 필터 시트, ✕는 전국으로 */

    private fun updateActiveRegionBar() {
        if (_binding == null) return
        val ctx = context ?: return

        binding.chipGroupActiveRegions.removeAllViews()

        if (selectedRegions.isEmpty()) {
            binding.layoutActiveRegion.visibility = View.GONE
            return
        }

        binding.layoutActiveRegion.visibility = View.VISIBLE

        selectedRegions.forEach { region ->
            val chip = Chip(ctx).apply {
                text = "📍 $region"
                isCloseIconVisible = true
                isCheckable = false
                setEnsureMinTouchTargetSize(false)
                chipMinHeight = 30 * resources.displayMetrics.density
                textSize = 12f
                setTextColor(ContextCompat.getColor(ctx, R.color.blue_700))
                chipBackgroundColor = android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(ctx, R.color.blue_50)
                )
                chipStrokeColor = android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(ctx, R.color.blue_100)
                )
                chipStrokeWidth = 1.5f * resources.displayMetrics.density
                closeIconTint = android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(ctx, R.color.blue_700)
                )

                // 칩 본체를 누르면 필터 시트 열기
                setOnClickListener {
                    binding.btnFilter.performClick()
                }

                // 오른쪽 X 아이콘을 누르면 해당 지역만 제거 후 즉시 재검색
                setOnCloseIconClickListener {
                    selectedRegions.remove(region)
                    fetchPlaces()
                }
            }
            binding.chipGroupActiveRegions.addView(chip)
        }
    }

    private fun initRecyclerView() {
        touristAdapter = TouristAdapter(
            onItemClick = { place ->
                context?.let { ctx ->
                    val intent = android.content.Intent(ctx, com.example.momentrip.activity.DetailActivity::class.java).apply {
                        putExtra("contentId", place.contentId)
                        putExtra("title", place.title)
                        putExtra("address", place.address)
                        putExtra("imageUrl", place.imageUrl)
                        putExtra("mapX", place.mapX)
                        putExtra("mapY", place.mapY)
                    }
                    startActivity(intent)
                }
            }
        )
        binding.rvPlaceList.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = touristAdapter
            setHasFixedSize(true)
        }
    }

    /**
     * Firestore에서 사용자의 취향 목록을 가져와 초기 필터 세팅
     */
    private fun loadUserPreferences() {
        db.collection("users").document(userId).get()
            .addOnSuccessListener { document ->
                if (!isAdded || _binding == null) return@addOnSuccessListener
                selectedCategories.clear()

                // 선호 지역 (취향 화면에서 저장)
                selectedRegions.clear()
                val rawRegions = document.get("regions") as? List<String> ?: emptyList()
                selectedRegions.addAll(
                    rawRegions.flatMap { if (it == "충청") listOf("충북", "충남") else listOf(it) }
                )

                if (document.exists() && document.contains("preferences")) {
                    val rawTags = document.get("preferences") as? List<String> ?: emptyList()

                    // Firestore에 저장된 텍스트를 SearchFragment 칩 이름으로 변환
                    val mappedTags = rawTags.mapNotNull { tag ->
                        CategoryRepository.normalize(tag) // 예전 이름(#자연 #힐링, #가성비 등)도 현재 칩 이름으로 변환
                    }.distinct()

                    if (mappedTags.isNotEmpty()) {
                        selectedCategories.addAll(mappedTags)
                    } else {
                        selectedCategories.add("전체")
                    }
                } else {
                    selectedCategories.add("전체")
                }

                // 칩 버튼 UI 갱신 (저장된 취향에 불 들어오거나 '전체'에 불 들어옴)
                updateChipButtonsUI(chipButtons, selectedCategories)
                // 설정된 필터 조건으로 TourAPI 첫 데이터 요청
                fetchPlaces()
            }
            .addOnFailureListener {e ->
                if (!isAdded || _binding == null) return@addOnFailureListener
                Log.e("SearchFragment", "Firestore 취향 로드 실패", e)

                // 통신 실패 시에도 안전하게 '전체' 활성화 후 로드
                selectedCategories.clear()
                selectedCategories.add("전체")
                updateChipButtonsUI(chipButtons, selectedCategories)
                fetchPlaces()
            }
    }

    private fun initSearchBox() {
        // 1. 글자 입력 감지 (엔터를 안 쳐도 입력 후 0.4초 뒤 자동 검색)
        binding.etSearchKeyword.addTextChangedListener { text ->
            searchJob?.cancel() // 사용자가 타이핑 중이면 이전 대기 중이던 검색 취소
            searchJob = lifecycleScope.launch {
                delay(400L) // 0.4초 동안 추가 입력이 없으면 실행 (디바운스)
                fetchPlaces()
            }
        }

        // 2. 키보드에서 엔터/돋보기를 직접 눌렀을 때 즉시 검색 + 키보드 내리기
        binding.etSearchKeyword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                fetchPlaces()
                hideKeyboard()
                true
            } else {
                false
            }
        }
    }

    /**
     * 현재 검색어 및 선택된 필터에 맞춰 TourAPI 데이터 요청
     */
    private fun fetchPlaces() {
        if (_binding == null) return
        val keyword = binding.etSearchKeyword.text.toString().trim()

        if (selectedCategories.isEmpty()) {
            selectedCategories.add("전체")
            updateChipButtonsUI(chipButtons, selectedCategories)
        }

        // 지역 필터가 켜져 있으면 칩 줄 아래에 표시
        updateActiveRegionBar()

        val categoryQueries = getCategoryQueries(selectedCategories)

        searchJob?.cancel()
        searchJob = lifecycleScope.launch {
            try {
                Log.d("SearchFragment", "API 요청 시작 -> 키워드: '$keyword', 카테고리: $categoryQueries, 지역: $selectedRegions")

                val combinedList = mutableListOf<PlaceItem>()

                // 카테고리 × 선호 지역 조합마다 병렬 호출
                //  - 카테고리가 없으면('전체') 조건 없이 한 번
                //  - 선호 지역이 없으면 areaCode = null(전국) 한 번
                val keywords = if (keyword.isNotEmpty()) {
                    listOf(keyword, keyword.uppercase(), keyword.lowercase()).distinct()
                } else {
                    listOf("")
                }

                val queries: List<CategoryRepository.Query?> = categoryQueries.ifEmpty { listOf(null) }
                val areaCodes: List<String?> = selectedRegions
                    .mapNotNull { RegionRepository.areaCodeOf(it) }
                    .distinct()
                    .ifEmpty { listOf(null) }
                val requests = keywords.flatMap { keyword ->
                    queries.flatMap { q ->
                        areaCodes.map { area -> Triple(keyword, q, area) }
                    }
                }

                val results = kotlinx.coroutines.coroutineScope {
                    val deferredList = requests.map { (keyword, q, area) ->
                        async(kotlinx.coroutines.Dispatchers.IO) {
                            try {
                                val response = if (keyword.isNotEmpty()) {
                                    RetrofitClient.tourApiService.searchPlaces(
                                        serviceKey = serviceKey,
                                        keyword = keyword,
                                        contentTypeId = q?.contentTypeId,
                                        areaCode = area,
                                        lclsSystm1 = q?.lclsSystm1
                                    )
                                } else {
                                    RetrofitClient.tourApiService.getAreaBasedPlaces(
                                        serviceKey = serviceKey,
                                        contentTypeId = q?.contentTypeId,
                                        areaCode = area,
                                        lclsSystm1 = q?.lclsSystm1
                                    )
                                }

                                if (response.isSuccessful) {
                                    response.body()?.response?.body?.items?.itemList ?: emptyList()
                                } else {
                                    Log.e("SearchFragment", "호출 실패(카테고리 $q, 지역 $area): HTTP ${response.code()}")
                                    emptyList()
                                }
                            } catch (e: Exception) {
                                Log.e("SearchFragment", "호출 실패(카테고리 $q, 지역 $area)", e)
                                emptyList()
                            }
                        }
                    }

                    // Collection<Deferred<T>>에 바로 awaitAll() 호출 가능
                    deferredList.awaitAll()
                }
                combinedList.addAll(results.flatten())

                if (!isAdded || _binding == null) return@launch

                // 중복 항목 제거 (contentId 기준)
                // 선호 지역이 있으면 주소로 한 번 더 걸러서, 배지와 같은 지역만 표시
                val distinctList = combinedList
                    .distinctBy { it.contentId }
                    .filter { selectedRegions.isEmpty() || RegionRepository.regionOf(it.address) in selectedRegions }
                    .sortedBy { it.title ?: "" }

                Log.d("SearchFragment", "최종 바인딩 데이터 개수: ${distinctList.size}")
                touristAdapter.submitList(distinctList)

                if (distinctList.isEmpty()) {
                    // 지역 필터 때문에 결과가 없을 수 있음을 알려줌
                    if (selectedRegions.isNotEmpty()) {
                        toast("${selectedRegions.joinToString("·")}에서는 결과가 없어요. 지역을 넓혀 볼까요?", long = true)
                    } else {
                        toast("검색 결과가 없습니다.")
                    }
                }

            } catch (ce: kotlinx.coroutines.CancellationException) {
                Log.w("SearchFragment", "이전 요청이 취소되었습니다.")
                throw ce
            } catch (e: Exception) {
                Log.e("SearchFragment", "데이터 처리 중 에러 발생", e)
                if (isAdded) {
                    toast("네트워크 상태를 확인해 주세요.")
                }
            }
        }
    }

    /**
     * UI 칩 이름 -> TourAPI 조회 조건(contentTypeId / 신분류 lclsSystm1)
     * '전체'면 빈 목록(조건 없이 조회)
     */
    private fun getCategoryQueries(categories: Set<String>): List<CategoryRepository.Query> {
        if (categories.isEmpty() || categories.contains("전체")) return emptyList()
        return categories.mapNotNull { CategoryRepository.queryOf(it) }.distinct()
    }

    private fun initChipGroup() {
        chipButtons = listOf(
            binding.chipAll,
            binding.chipNature,
            binding.chipFood,
            binding.chipBudget,
            binding.chipFestival,
            binding.chipActivity,
            binding.chipHistory
        )

        // 가로 스크롤 칩 클릭 이벤트
        chipButtons.forEach { chip ->
            chip.setOnClickListener {
                toggleCategory(chip.text.toString(), selectedCategories)
                updateChipButtonsUI(chipButtons, selectedCategories)
                fetchPlaces()
            }
        }
    }

    private fun initFilterBottomSheet() {
        binding.btnFilter.setOnClickListener {
            val ctx = context ?: return@setOnClickListener
            val bottomSheetDialog = BottomSheetDialog(requireContext())
            val sheetBinding = PopupFilterMenuBinding.inflate(layoutInflater)
            bottomSheetDialog.setContentView(sheetBinding.root)

            // 바텀 시트 내부에서 조작할 임시 Set (현재 선택된 상태 복사)
            val tempCategories = selectedCategories.toMutableSet()

            val filterButtons = listOf(
                sheetBinding.menuFilterAll,
                sheetBinding.menuFilterNature,
                sheetBinding.menuFilterFood,
                sheetBinding.menuFilterBudget,
                sheetBinding.menuFilterFestival,
                sheetBinding.menuFilterActivity,
                sheetBinding.menuFilterHistory
            )

            // 바텀 시트 열릴 때 초기 상태 반영
            updateChipButtonsUI(filterButtons, tempCategories)

            // 바텀 시트 버튼 클릭 시 토글
            filterButtons.forEach { btn ->
                btn.setOnClickListener {
                    toggleCategory(btn.text.toString(), tempCategories)
                    updateChipButtonsUI(filterButtons, tempCategories)
                }
            }

            // 지역 필터 칩 (현재 적용 중인 지역을 체크된 상태로 표시)
            val marginPx = (4 * resources.displayMetrics.density).toInt()
            val regionChips = RegionRepository.REGIONS.map { region ->
                createRegionFilterChip(ctx, region).also { chip ->
                    chip.isChecked = selectedRegions.contains(region)
                    val params = android.widget.GridLayout.LayoutParams().apply {
                        width = 0
                        height = android.widget.GridLayout.LayoutParams.WRAP_CONTENT
                        columnSpec = android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f)
                        setMargins(marginPx, marginPx, marginPx, marginPx)
                    }
                    chip.layoutParams = params
                    chip.textAlignment = View.TEXT_ALIGNMENT_CENTER
                    sheetBinding.filterRegionGroup.addView(chip)
                }
            }

            // '해당 필터로 검색' 클릭 시 실제 적용
            sheetBinding.btnSetFilters.setOnClickListener {
                selectedCategories.clear()
                selectedCategories.addAll(tempCategories)

                // 지역: 이번 검색에만 적용 (취향의 선호 지역 저장값은 바꾸지 않음)
                selectedRegions.clear()
                selectedRegions.addAll(regionChips.filter { it.isChecked }.map { it.text.toString() })

                // 상단 메인 칩 UI도 동일하게 갱신
                updateChipButtonsUI(chipButtons, selectedCategories)
                fetchPlaces()
                bottomSheetDialog.dismiss()
            }

            bottomSheetDialog.show()
        }
    }

    /** 필터 바텀시트의 지역 칩: 카테고리 버튼(bg_chip_default/selected)과 비슷한 색 */
    private fun createRegionFilterChip(ctx: android.content.Context, region: String): Chip {
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        val bg = android.content.res.ColorStateList(states, intArrayOf(
            ContextCompat.getColor(ctx, R.color.blue_100), ContextCompat.getColor(ctx, R.color.blue_50)))
        val stroke = android.content.res.ColorStateList(states, intArrayOf(
            ContextCompat.getColor(ctx, R.color.blue_700), ContextCompat.getColor(ctx, R.color.blue_100)))

        return Chip(ctx).apply {
            text = region
            isCheckable = true
            isCheckedIconVisible = false
            chipBackgroundColor = bg
            chipStrokeColor = stroke
            chipStrokeWidth = 2 * resources.displayMetrics.density
            setEnsureMinTouchTargetSize(false)
            chipMinHeight = 34 * resources.displayMetrics.density
            setTextColor(android.graphics.Color.parseColor("#1E293B"))
        }
    }

    //'전체' 선택 시: 다른 모든 것 해제 후 '전체'만 선택
    // 다른 항목 선택 시: '전체'는 해제, 이미 선택된 항목은 토글(추가/삭제)
    // 아무것도 선택되지 않은 빈 상태가 되면 다시 '전체'를 기본값으로 지정
    private fun toggleCategory(category: String, targetSet: MutableSet<String>) {
        if (category == "전체") {
            targetSet.clear()
            targetSet.add("전체")
        } else {
            targetSet.remove("전체")
            if (targetSet.contains(category)) {
                targetSet.remove(category)
            } else {
                targetSet.add(category)
            }

            // 모든 항목을 해제한 경우 다시 '전체'로 복구
            if (targetSet.isEmpty()) {
                targetSet.add("전체")
            }
        }
    }

    // 전달된 버튼 리스트의 배경 및 isSelected 상태를 Set에 맞춰 일괄 갱신
    private fun updateChipButtonsUI(buttons: List<Button>, activeCategories: Set<String>) {
        val ctx = context ?: return
        val selectedBg = ContextCompat.getDrawable(requireContext(), R.drawable.bg_chip_selected)
        val defaultBg = ContextCompat.getDrawable(requireContext(), R.drawable.bg_chip_default)

        buttons.forEach { button ->
            val isSelected = activeCategories.contains(button.text.toString())
            button.isSelected = isSelected
            button.background = if (isSelected) selectedBg else defaultBg
        }
    }

    private fun hideKeyboard() {
        val imm = requireContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
        imm?.hideSoftInputFromWindow(binding.etSearchKeyword.windowToken, 0)
        binding.etSearchKeyword.clearFocus()
    }

    private fun toast(message: String, long: Boolean = false) {
        context?.let { ctx ->
            Toast.makeText(
                requireContext(),
                message,
                if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onDestroyView() {
        searchJob?.cancel()
        super.onDestroyView()
        _binding = null
    }
}