package com.example.momentrip.activity

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.momentrip.R
import com.google.android.material.button.MaterialButton
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore

class PreferenceActivity : AppCompatActivity() {

    // 추가: Firestore 데이터베이스 접근용 변수 선언
    private val db = FirebaseFirestore.getInstance()
    val currentUser = com.example.momentrip.application.MyApplication.auth.currentUser
    val userId = currentUser?.uid ?: "test_user_01"

    private var isFirstTime = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_preference)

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

        // 7개 버튼 각각을 누르면 선택/해제 토글되도록 설정
        preferenceButtons.forEach { button ->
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

        // 기존 데이터가 있는지 확인.
        db.collection("users").document(userId).get()
            .addOnSuccessListener { document ->
                if (document.exists() && document.contains("preferences")) {
                    isFirstTime = false
                    btnSavePreference.text = "취향 수정하기"

                    // 기존 선택 태그들 체크 상태 복원
                    val savedTags = document.get("preferences") as? List<String> ?: emptyList()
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
        btnSavePreference.setOnClickListener {
            if (selectedTags.isEmpty()) {
                toast("하나 이상의 취향을 선택해 주세요!")
            } else {
                // Firestore에 저장할 데이터 Map 생성
                val userPreferenceData = hashMapOf(
                    "preferences" to selectedTags,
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

    private fun toast(message: String, long: Boolean = false) {
        Toast.makeText(this, message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
    }
}