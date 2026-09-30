package com.example.momentrip

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.FirebaseFirestore

class HomeActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val tempUserId = "test_user_01"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        val tvSavedPreferences = findViewById<TextView>(R.id.tvSavedPreferences)
        val btnResetPreference = findViewById<Button>(R.id.btnResetPreference)

        //  1) Firestore에서 'test_user_01'의 취향 데이터를 가져와 텍스트 뷰에 표시
        db.collection("users").document(tempUserId)
            .get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    val preferences = document.get("preferences") as? List<String>
                    if (preferences != null && preferences.isNotEmpty()) {
                        // 가져온 리스트를 "식도락 • 가성비 • 자연/힐링" 형태로 이쁘게 연결하여 출력
                        tvSavedPreferences.text = preferences.joinToString(" • ")
                    } else {
                        tvSavedPreferences.text = "선택된 취향이 없습니다."
                    }
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "불러오기 실패: ${e.message}", Toast.LENGTH_SHORT).show()
            }

        //  2) '취향 다시 선택하기' 버튼 누를 때의 동작
        btnResetPreference.setOnClickListener {
            // MainActivity(취향 선택 화면)로 화면 전환
            val intent = Intent(this, MainActivity::class.java)
            intent.putExtra("isEditMode", true)
            startActivity(intent)
            finish() // 현재 HomeActivity는 종료하여 뒤로가기 눌렀을 때 다시 안 나오게 함
        }
    }
}