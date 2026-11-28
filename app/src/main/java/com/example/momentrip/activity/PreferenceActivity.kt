package com.example.momentrip.activity

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.momentrip.R
import com.google.android.material.button.MaterialButton
import android.content.res.ColorStateList
import android.graphics.Color
import androidx.core.content.ContextCompat
import com.example.momentrip.repository.CategoryRepository
import com.example.momentrip.repository.RegionRepository
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore

class PreferenceActivity : AppCompatActivity() {

    // 추가: Firestore 데이터베이스 접근용 변수 선언
    private val db = FirebaseFirestore.getInstance()
    val currentUser = com.example.momentrip.application.MyApplication.auth.currentUser
    val userId = currentUser?.uid ?: "test_user_01"

    private var checkedBg: Int = 0
    private var defaultBg: Int = 0
    private var checkedText: Int = 0
    private var defaultText: Int = 0

    private var isFirstTime = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_preference)

        checkedBg = ContextCompat.getColor(this, R.color.blue_700)
        defaultBg = ContextCompat.getColor(this, R.color.gray_50)
        checkedText = ContextCompat.getColor(this, R.color.white)
        defaultText = ContextCompat.getColor(this, R.color.black)

        // 6개 사각형 버튼 및 하단 저장 버튼 연결
        val btnFood = findViewById<MaterialButton>(R.id.btnFood)
        val btnFestival = findViewById<MaterialButton>(R.id.btnFestival)
        val btnHistoric = findViewById<MaterialButton>(R.id.btnHistoric)
        val btnCheap = findViewById<MaterialButton>(R.id.btnCheap)
        val btnNature = findViewById<MaterialButton>(R.id.btnNature)
        val btnActivity = findViewById<MaterialButton>(R.id.btnActivity)

        val preferenceButtons =
            listOf(btnFood, btnFestival, btnHistoric, btnCheap, btnNature, btnActivity)
        val btnSavePreference = findViewById<Button>(R.id.btnSavePreference)
        // 선택된 취향 태그 저장용 리스트
        val selectedTags = mutableListOf<String>()

        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        val bgColors = ColorStateList(states, intArrayOf(checkedBg, defaultBg))
        val textColors = ColorStateList(states, intArrayOf(checkedText, defaultText))
        val strokeColors = ColorStateList(
            states,
            intArrayOf(checkedBg, ContextCompat.getColor(this, R.color.gray_300))
        )
        val strokeWidthPx = (1 * resources.displayMetrics.density).toInt()

        val btnBack = findViewById<android.widget.ImageButton>(R.id.btnBack)
        btnBack.setOnClickListener {
            finish()
        }

        // 7개 버튼 각각을 누르면 선택/해제 토글되도록 설정
        preferenceButtons.forEach { button ->
            button.backgroundTintList = bgColors
            button.setTextColor(textColors)
            button.strokeColor = strokeColors
            button.strokeWidth = strokeWidthPx

            button.addOnCheckedChangeListener { btn, isChecked ->
                val tag = btn.text.toString()
                if (isChecked) {
                    // 선택 시 : 색상 변경(Selector 자동 반영) 및 태그 리스트 추가
                    selectedTags.add(tag)
                } else {
                    // 해제 시 : 태그 리스트에서 제거
                    selectedTags.remove(tag)
                }
            }
        }

        // 선호 지역 칩 (RegionRepository의 지역 목록, 여러 개 선택 가능)
        val gridRegions = findViewById<android.widget.GridLayout>(R.id.gridRegions)
        val marginPx = (4 * resources.displayMetrics.density).toInt()

        val regionChips = RegionRepository.REGIONS.map { region ->
            createRegionChip(region).also { chip ->
                val params = android.widget.GridLayout.LayoutParams().apply {
                    width = 0
                    height = android.widget.GridLayout.LayoutParams.WRAP_CONTENT
                    columnSpec = android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f)
                    setMargins(marginPx, marginPx, marginPx, marginPx)
                }
                chip.layoutParams = params
                chip.textAlignment = android.view.View.TEXT_ALIGNMENT_CENTER
                gridRegions.addView(chip)
            }
        }

        // 기존 데이터가 있는지 확인.
        db.collection("users").document(userId).get()
            .addOnSuccessListener { document ->
                // 기존 선호 지역 복원
                val savedRegions = (document.get("regions") as? List<String> ?: emptyList())
                    .flatMap { if (it == "충청") listOf("충북", "충남") else listOf(it) }
                regionChips.forEach { chip ->
                    chip.isChecked = savedRegions.contains(chip.text.toString())
                }

                if (document.exists() && document.contains("preferences")) {
                    isFirstTime = false
                    btnSavePreference.text = "취향 수정하기"

                    // 기존 선택 태그들 체크 상태 복원
                    // 예전 이름(#자연 #힐링, #가성비 등)으로 저장된 값도 현재 버튼 이름으로 맞춰 복원
                    val savedTags = (document.get("preferences") as? List<String> ?: emptyList())
                        .map { CategoryRepository.normalize(it) }
                    preferenceButtons.forEach { button ->
                        if (savedTags.contains(button.text.toString())) {
                            button.isChecked = true
                        }
                    }
                } else {
                    isFirstTime = true
                    btnSavePreference.text = "취향 저장하기"
                }
            }

        // 저장 버튼 클릭 시 토스트로 출력
        // 전체 초기화: 취향 버튼과 선호 지역 선택을 모두 해제 (저장은 '저장' 버튼을 눌러야 반영)
        findViewById<Button>(R.id.btnResetPreference).setOnClickListener {
            preferenceButtons.forEach { it.isChecked = false } // 체크 해제 리스너가 selectedTags에서도 제거
            regionChips.forEach { it.isChecked = false }
            toast("선택을 모두 해제했어요. 저장해야 반영돼요.")
        }

        // 아무것도 고르지 않아도 저장 가능 (취향/지역 모두 선택 사항)
        btnSavePreference.setOnClickListener {
            run {
                // Firestore에 저장할 데이터 Map 생성
                // 선호 지역: 카테고리(preferences)와 섞이지 않도록 별도 필드(regions)에 저장
                val selectedRegions = regionChips.filter { it.isChecked }.map { it.text.toString() }

                val userPreferenceData = hashMapOf(
                    "preferences" to selectedTags,
                    "regions" to selectedRegions,
                    "updatedAt" to Timestamp.now()
                )

                // Firestore의 'users' 컬렉션에 저장
                db.collection("users").document(userId)
                    .set(userPreferenceData, com.google.firebase.firestore.SetOptions.merge())
                    .addOnSuccessListener {
                        if (isFirstTime) {
                            // 최초 등록: 메인(홈) 화면으로 진입
                            toast("취향이 성공적으로 저장되었습니다!")
                            val intent = Intent(this, HomeActivity::class.java)
                            startActivity(intent)
                            finish()
                        } else {
                            // 정보가 이미 있던 경우(갱신): FavoriteFragment로 복귀
                            toast("취향이 수정되었습니다!")
                            // FavoriteFragment에서 열었던 경우 finish()로 복귀 가능
                            finish()
                        }
                    }
                    .addOnFailureListener { e ->
                        toast("저장 실패: ${e.message}")
                    }

            }
        }

    }

    /** 선호 지역 선택 칩: 선택하면 파란 배경 + 흰 글씨 */
    private fun createRegionChip(region: String): Chip {
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        val strokeColors = ColorStateList(
            states,
            intArrayOf(checkedBg, ContextCompat.getColor(this, R.color.gray_300))
        )

        return Chip(this).apply {
            text = region
            isCheckable = true
            isCheckedIconVisible = false
            chipBackgroundColor = ColorStateList(states, intArrayOf(checkedBg, defaultBg))
            setTextColor(ColorStateList(states, intArrayOf(checkedText, defaultText)))
            chipStrokeColor = strokeColors
            chipStrokeWidth = 1 * resources.displayMetrics.density
            setEnsureMinTouchTargetSize(false)
            chipMinHeight = 34 * resources.displayMetrics.density
        }
    }

    private fun toast(message: String, long: Boolean = false) {
        Toast.makeText(this, message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
    }
}