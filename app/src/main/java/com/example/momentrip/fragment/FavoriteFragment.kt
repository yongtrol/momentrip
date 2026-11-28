package com.example.momentrip.fragment

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.example.momentrip.activity.PreferenceActivity
import com.example.momentrip.databinding.FragmentFavoriteBinding
import com.example.momentrip.repository.CategoryRepository
import com.google.android.material.chip.Chip
import com.google.firebase.firestore.FirebaseFirestore

class FavoriteFragment : Fragment() {

    private var _binding: FragmentFavoriteBinding? = null
    private val binding get() = _binding!!

    private val db = FirebaseFirestore.getInstance()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFavoriteBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // "취향 다시 선택하기" 버튼 클릭 이벤트
        binding.btnResetPreference.setOnClickListener {
            val intent = Intent(requireContext(), PreferenceActivity::class.java)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        // 화면 재진입 시 Firestore 데이터 새로 조회하여 갱신
        loadUserPreferencesFromFirestore()
    }

    private fun loadUserPreferencesFromFirestore() {
        val currentUser = com.example.momentrip.application.MyApplication.auth.currentUser
        val userId = currentUser?.uid ?: "test_user_01"

        db.collection("users").document(userId)
            .get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    @Suppress("UNCHECKED_CAST")
                    val preferences = document.get("preferences") as? List<String> ?: emptyList()
                    @Suppress("UNCHECKED_CAST")
                    val regions = document.get("regions") as? List<String> ?: emptyList()

                    if (_binding == null) return@addOnSuccessListener
                    updatePreferenceChips(preferences)
                    addRegionChips(regions)
                    if (preferences.isEmpty() && regions.isEmpty()) showEmptyPreferenceChip()
                } else if (_binding != null) {
                    binding.chipGroupPreferences.removeAllViews()
                    showEmptyPreferenceChip()
                }
            }
            .addOnFailureListener { exception ->
                Log.e("FavoriteFragment", "Firestore 데이터 로드 실패", exception)
            }
    }

    private fun updatePreferenceChips(preferences: List<String>) {
        binding.chipGroupPreferences.removeAllViews()

        preferences.forEach { prefText ->
            val chip = Chip(requireContext()).apply {
                text = CategoryRepository.normalize(prefText)
                setTextColor(Color.parseColor("#1976D2"))
                setChipBackgroundColorResource(android.R.color.white)

                shapeAppearanceModel = shapeAppearanceModel.toBuilder()
                    .setAllCornerSizes(16 * resources.displayMetrics.density)
                    .build()

                isSingleLine = true
                ellipsize = null

                // setPadding 대신 chipStartPadding / chipEndPadding만 설정해야 위아래 높이 깨짐 방지
                val paddingPx = 10.dpToPx()
                chipStartPadding = paddingPx
                chipEndPadding = paddingPx

                chipStrokeColor = android.content.res.ColorStateList.valueOf(Color.parseColor("#BBDEFB"))
                chipStrokeWidth = 1.dpToPx()
                isClickable = false
                isCheckable = false
            }

            binding.chipGroupPreferences.addView(chip)
        }
    }

    /**
     * 선호 지역 칩: 검색 결과의 지역 배지와 같은 스타일 (반투명 검정 배경 + 흰 글씨)
     * 지역 → 취향 순서로 보이도록 취향 칩들 앞에 끼워 넣음
     */
    private fun addRegionChips(regions: List<String>) {
        regions.forEachIndexed { index, region ->
            val chip = Chip(requireContext()).apply {
                text = "📍 $region"
                setTextColor(Color.WHITE)
                chipBackgroundColor = android.content.res.ColorStateList.valueOf(Color.parseColor("#99000000"))
                shapeAppearanceModel = shapeAppearanceModel.toBuilder()
                    .setAllCornerSizes(16 * resources.displayMetrics.density)
                    .build()
                isSingleLine = true
                ellipsize = null
                chipStrokeWidth = 0f
                isClickable = false
                isCheckable = false
            }
            binding.chipGroupPreferences.addView(chip, index)
        }
    }

    /** 고른 취향/지역이 하나도 없을 때 안내 문구 */
    private fun showEmptyPreferenceChip() {
        val emptyView = android.widget.TextView(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            text = "✨ 아직 고른 취향이 없어요\n아래 버튼을 눌러 나만의 여행 스타일을 골라보세요!"
            setTextColor(Color.parseColor("#1976D2"))
            textSize = 13f
            setLineSpacing(5.dpToPx(), 1.0f)

            val padH = 16.dpToPx().toInt()
            val padV = 14.dpToPx().toInt()
            setPadding(padH, padV, padH, padV)

            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#F0F6FF")) // 연한 하늘색 배경
                cornerRadius = 14.dpToPx()
                setStroke(1.dpToPx().toInt(), Color.parseColor("#BFDBFE")) // 은은한 파란 테두리
            }
        }
        binding.chipGroupPreferences.addView(emptyView)
    }

    private fun Int.dpToPx(): Float {
        return this * resources.displayMetrics.density
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}