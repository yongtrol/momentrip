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
import com.example.momentrip.repository.RegionRepository
import com.google.android.material.bottomsheet.BottomSheetDialog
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

    private val preferenceToSearchChipMap = mapOf(
        "#자연 #힐링" to "자연/힐링",
        "#식도락" to "식도락",
        "#가성비" to "가성비",
        "#축제 #행사" to "축제/행사",
        "#액티비티" to "액티비티",
        "#역사 #문화재" to "역사/문화재"
    )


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

    private fun initRecyclerView() {
        touristAdapter = TouristAdapter(
            onItemClick = { place ->
                context?.let {ctx ->
                toast("${place.title} 선택됨")
                // TODO: 장소 상세 화면으로 이동하거나, ScheduleActivity로 돌려보내기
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
                selectedRegions.addAll(document.get("regions") as? List<String> ?: emptyList())

                if (document.exists() && document.contains("preferences")) {
                    val rawTags = document.get("preferences") as? List<String> ?: emptyList()

                    // Firestore에 저장된 텍스트를 SearchFragment 칩 이름으로 변환
                    val mappedTags = rawTags.mapNotNull { tag ->
                        preferenceToSearchChipMap[tag] ?: tag // 맵에 정의되어 있으면 변환된 값, 없으면 원래 값 유지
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

        val contentTypeIds = getContentTypeIdsFromSelection(selectedCategories)

        searchJob?.cancel()
        searchJob = lifecycleScope.launch {
            try {
                Log.d("SearchFragment", "API 요청 시작 -> 키워드: '$keyword', contentTypeId: $contentTypeIds")

                val combinedList = mutableListOf<PlaceItem>()

                // 카테고리 × 선호 지역 조합마다 병렬 호출
                //  - 카테고리가 없으면('전체') contentTypeId = null 한 번
                //  - 선호 지역이 없으면 areaCode = null(전국) 한 번
                val typeIds: List<String?> = contentTypeIds.ifEmpty { listOf(null) }
                val areaCodes: List<String?> = selectedRegions
                    .mapNotNull { RegionRepository.areaCodeOf(it) }
                    .distinct()
                    .ifEmpty { listOf(null) }
                val requests = typeIds.flatMap { typeId -> areaCodes.map { area -> typeId to area } }

                val results = kotlinx.coroutines.coroutineScope {
                    val deferredList = requests.map { (typeId, area) ->
                        async(kotlinx.coroutines.Dispatchers.IO) {
                            try {
                                val response = if (keyword.isNotEmpty()) {
                                    RetrofitClient.tourApiService.searchPlaces(
                                        serviceKey = serviceKey,
                                        keyword = keyword,
                                        contentTypeId = typeId,
                                        areaCode = area
                                    )
                                } else {
                                    RetrofitClient.tourApiService.getAreaBasedPlaces(
                                        serviceKey = serviceKey,
                                        contentTypeId = typeId,
                                        areaCode = area
                                    )
                                }

                                if (response.isSuccessful) {
                                    response.body()?.response?.body?.items?.itemList ?: emptyList()
                                } else {
                                    Log.e("SearchFragment", "호출 실패(카테고리 $typeId, 지역 $area): HTTP ${response.code()}")
                                    emptyList()
                                }
                            } catch (e: Exception) {
                                Log.e("SearchFragment", "호출 실패(카테고리 $typeId, 지역 $area)", e)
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
                    toast("검색 결과가 없습니다.")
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
     * UI 칩 한글 텍스트를 TourAPI의 contentTypeId 규격 코드로 변환
     */
    private fun getContentTypeIdsFromSelection(categories: Set<String>): List<String> {
        if (categories.isNullOrEmpty() || categories.contains("전체")) {
            return emptyList()
        }

        return categories.mapNotNull { category ->
            when (category) {
                "자연/힐링", "역사/문화재" -> "12" // 관광지
                "가성비" -> "14"               // 문화시설
                "축제/행사" -> "15"            // 축제/공연
                "액티비티" -> "28"             // 레포츠
                "식도락" -> "39"              // 음식점
                else -> null
            }
        }.distinct()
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

            // '해당 필터로 검색' 클릭 시 실제 적용
            sheetBinding.btnSetFilters.setOnClickListener {
                selectedCategories.clear()
                selectedCategories.addAll(tempCategories)

                // 상단 메인 칩 UI도 동일하게 갱신
                updateChipButtonsUI(chipButtons, selectedCategories)
                fetchPlaces()
                bottomSheetDialog.dismiss()
            }

            bottomSheetDialog.show()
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