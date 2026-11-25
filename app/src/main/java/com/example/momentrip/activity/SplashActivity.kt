package com.example.momentrip.activity

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.example.momentrip.R
import com.example.momentrip.application.MyApplication.Companion.auth
import com.google.firebase.firestore.FirebaseFirestore

class SplashActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        // ⏱️ Handler를 사용하여 2000밀리초(2초) 뒤에 아래 코드 실행
        Handler(Looper.getMainLooper()).postDelayed({
            checkAndNavigate()
        }, 2000)
    }

    private fun checkAndNavigate() {
        val user = auth.currentUser
        if (user == null || !user.isEmailVerified) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        // 로그인 성공 시 uid에 저장된 정보 확인
        val userId = user.uid
        db.collection("users").document(userId)
            .get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    val preferences = document.get("preferences") as? List<String>
                    if (preferences != null && preferences.isNotEmpty()) {
                        // 저장된 취향이 있으면 HomeActivity로 이동
                        startActivity(Intent(this, MainActivity::class.java))
                    } else {
                        // 저장된 취향이 없으면 MainActivity(선택 화면)로 이동
                        startActivity(Intent(this, PreferenceActivity::class.java))
                    }
                } else {
                    // 문서가 없으면 취향 선택 화면으로 이동
                    startActivity(Intent(this, PreferenceActivity::class.java))
                }
                finish() // 스플래시 화면 종료
            }
            .addOnFailureListener {
                // 실패 시 기본적으로 취향 선택 화면으로 이동
                startActivity(Intent(this, PreferenceActivity::class.java))
                finish()
            }
    }
}