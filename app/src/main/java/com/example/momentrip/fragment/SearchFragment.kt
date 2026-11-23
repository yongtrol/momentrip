package com.example.momentrip.fragment

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import com.example.momentrip.R
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Toast
import androidx.core.content.ContentProviderCompat.requireContext
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.momentrip.databinding.FragmentSearchBinding
import com.example.momentrip.databinding.PopupFilterMenuBinding
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.firebase.firestore.FirebaseFirestore
import kotlin.toString
import android.util.Log
import android.view.inputmethod.EditorInfo
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.momentrip.BuildConfig
import com.example.momentrip.adapter.TouristAdapter
import com.example.momentrip.model.PlaceItem
import com.example.momentrip.network.RetrofitClient
import com.example.momentrip.repository.FilterRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch


class SearchFragment : Fragment() {
    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!

    private lateinit var chipButtons: List<Button>
    private val selectedCategories = mutableSetOf("전체")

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

        initChipGroup()
        initFilterBottomSheet()
        initPlaceList()
        initSearchBox()

        // 처음 들어왔을 때 '전체' 목록 표시
        loadPlaces()
    }

    private val touristAdapter = TouristAdapter()
    private var loadJob: Job? = null

    private fun initPlaceList() {
        binding.rvPlaceList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvPlaceList.adapter = touristAdapter
    }

    private fun initSearchBox() {
        binding.etSearchKeyword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                loadPlaces()
                true
            } else false
        }
    }

    /**
     * 검색어 + 선택된 카테고리로 TourAPI 조회 후 목록 갱신
     * - 검색어 없음: areaBasedList2 (목록 조회)
     * - 검색어 있음: searchKeyword2 (키워드 검색)
     * - 카테고리가 여러 개면 카테고리별로 요청 후 합침 (API가 contentTypeId를 1개만 받음)
     */
    private fun loadPlaces() {
        val apiKey = BuildConfig.TOUR_API_KEY
        if (apiKey.isBlank()) {
            Log.e("SearchFragment", "TOUR_API_KEY가 없습니다. local.properties에 추가해 주세요.")
            return
        }

        val keyword = binding.etSearchKeyword.text.toString().trim()
        val typeIds: List<String?> = if (selectedCategories.contains("전체")) {
            listOf(null)
        } else {
            selectedCategories.map { FilterRepository.mapPreferenceToContentTypeId(it) }
                .distinct()
        }

        loadJob?.cancel()
        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val results = typeIds.map { typeId ->
                    async {
                        val response = if (keyword.isEmpty()) {
                            RetrofitClient.tourApiService.getAreaBasedPlaces(
                                serviceKey = apiKey,
                                contentTypeId = typeId
                            )
                        } else {
                            RetrofitClient.tourApiService.searchPlaces(
                                serviceKey = apiKey,
                                keyword = keyword,
                                contentTypeId = typeId
                            )
                        }
                        if (!response.isSuccessful) {
                            Log.e("SearchFragment", "API 실패 ${response.code()}: ${response.errorBody()?.string()}")
                        }
                        response.body()?.response?.body?.items?.itemList.orEmpty()
                    }
                }.awaitAll()

                val places: List<PlaceItem> = results.flatten().distinctBy { it.contentId }
                if (_binding == null) return@launch
                touristAdapter.submitList(places)
                if (places.isEmpty()) {
                    Toast.makeText(requireContext(), "검색 결과가 없습니다.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("SearchFragment", "통신 중 예외 발생", e)
                if (_binding != null) {
                    Toast.makeText(requireContext(), "목록을 불러오지 못했습니다.", Toast.LENGTH_SHORT).show()
                }
            }
        }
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

        // 초기 UI 갱신 ('전체' 선택 상태)
        updateChipButtonsUI(chipButtons, selectedCategories)

        // 가로 스크롤 칩 클릭 이벤트
        chipButtons.forEach { chip ->
            chip.setOnClickListener {
                toggleCategory(chip.text.toString(), selectedCategories)
                updateChipButtonsUI(chipButtons, selectedCategories)
                onCategoriesChanged(selectedCategories)
            }
        }
    }

    private fun initFilterBottomSheet() {
        binding.btnFilter.setOnClickListener {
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

                onCategoriesChanged(selectedCategories)
                bottomSheetDialog.dismiss()
            }

            bottomSheetDialog.show()
        }
    }

    /**
     * 카테고리 선택 및 토글 로직
     * - '전체' 선택 시: 다른 모든 것 해제 후 '전체'만 선택
     * - 다른 항목 선택 시: '전체'는 해제, 이미 선택된 항목은 토글(추가/삭제)
     * - 아무것도 선택되지 않은 빈 상태가 되면 다시 '전체'를 기본값으로 지정
     */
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

    /**
     * 전달된 버튼 리스트의 배경 및 isSelected 상태를 Set에 맞춰 일괄 갱신
     */
    private fun updateChipButtonsUI(buttons: List<Button>, activeCategories: Set<String>) {
        val selectedBg = ContextCompat.getDrawable(requireContext(), R.drawable.bg_chip_selected)
        val defaultBg = ContextCompat.getDrawable(requireContext(), R.drawable.bg_chip_default)

        buttons.forEach { button ->
            val isSelected = activeCategories.contains(button.text.toString())
            button.isSelected = isSelected
            button.background = if (isSelected) selectedBg else defaultBg
        }
    }

    private fun onCategoriesChanged(categories: Set<String>) {
        // 카테고리가 바뀌면 TourAPI 다시 조회
        loadPlaces()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}