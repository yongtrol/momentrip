package com.example.momentrip.activity

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.example.momentrip.R
import com.example.momentrip.application.MyApplication.Companion.auth
import com.example.momentrip.databinding.ActivityMainBinding
import com.example.momentrip.fragment.FavoriteFragment
import com.example.momentrip.fragment.HomeFragment
import com.example.momentrip.fragment.SearchFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)


        // 앱 시작 시 기본 화면 설정 (예: 홈 프래그먼트)
        if (savedInstanceState == null) {
            replaceFragment(HomeFragment())
            binding.bottomNavigation.selectedItemId = R.id.nav_home
        }

        binding.mainLogo.setOnClickListener {
            // 이미 홈 탭이 선택되어 있지 않은 경우에만 변경 (불필요한 중복 갱신 방지)
            if (binding.bottomNavigation.selectedItemId != R.id.nav_home) {
                binding.bottomNavigation.selectedItemId = R.id.nav_home
            }
        }

        // 하단 바 탭 클릭 이벤트 처리
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_favorite -> {
                    replaceFragment(FavoriteFragment()) // 👈 취향 탭 클릭 시 연결
                    true
                }
                R.id.nav_home -> {
                    replaceFragment(HomeFragment())
                    true
                }
                R.id.nav_search -> {
                    replaceFragment(SearchFragment())
                    true
                }
                else -> false
            }
        }
        handleNavigation(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent) // 새로운 인텐트로 교체
        handleNavigation(intent)
    }

    private fun handleNavigation(intent: Intent?) {
        val target = intent?.getStringExtra("TARGET_FRAGMENT")
        val scheduleId = intent?.getStringExtra("TARGET_SCHEDULE_ID")

        if (target == "SEARCH") {
            binding.bottomNavigation.selectedItemId = R.id.nav_search
            intent.removeExtra("TARGET_FRAGMENT")
        }
    }

    // 프래그먼트 교체 함수
    private fun replaceFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .commit()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.option_menu, menu)
        return super.onCreateOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when(item.itemId) {
            R.id.menu_logout -> {
                // 실수로 누르는 경우를 막기 위해 한 번 더 확인
                androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("로그아웃")
                    .setMessage("로그아웃할까요?")
                    .setPositiveButton("로그아웃") { _, _ ->
                        auth.signOut()
                        Toast.makeText(baseContext, "로그아웃되었습니다.", Toast.LENGTH_LONG).show()

                        val intent = Intent(this, SplashActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                        startActivity(intent)
                        finish()
                    }
                    .setNegativeButton("취소", null)
                    .show()
                return true
            }
        }
        return super.onOptionsItemSelected(item)
    }
}
