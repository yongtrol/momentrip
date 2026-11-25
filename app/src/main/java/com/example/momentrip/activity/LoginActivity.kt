package com.example.momentrip.activity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.tasks.OnCompleteListener
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseUser

import com.example.momentrip.application.MyApplication.Companion.auth
import com.example.momentrip.databinding.ActivityLoginBinding
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import kotlin.jvm.java


// 로그인 화면 액티비티
class LoginActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 여러 버튼들에 대한 클릭이벤트 처리기 등록을 위해 함수 호출
        setClickListeners()
        // 처음 화면을 보여줌 : 하나의 액티비티에서 로긴한 상태, 로그아웃한 상태, 회원가입화면을 관리
        showInitialScreen()
    }

    // 여러 버튼들에 대한 클릭이벤트 처리기 등록
    private fun setClickListeners() {
        binding.buttonGoSignup.setOnClickListener { showSignupScreen() } // 회원가입화면으로 이동
        binding.buttonBackLogin.setOnClickListener { showLoginScreen() } // 회원가입화면에서 로그인화면으로 이동
        binding.buttonSignup.setOnClickListener { createEmailAccount() } // 회원가입처리
        binding.buttonLogin.setOnClickListener { loginWithEmail() } // 로그인처리
    }

    // 처음 화면을 보여줌
    private fun showInitialScreen() {
        // 현재 로그인한 상태인지 체크하기 위해 인증객체(auth)로 부터 현재 사용자를 얻어옴
        val user = auth.currentUser
        // user가 null이면 사용자 인증(로그인)이 안된상태
        if (user == null) {
            showLoginScreen() // 로그인 화면으로
            return
        }

        // 로그인 인증 절차를 거친 사용자에 대해 이메일 인증이 완료되었는지 체크
        // 이메일 인증이 완료된 경우에만 메인화면(홈 화면)으로 이동
       if(user.isEmailVerified) {
           showHomeScreen(user)
       } else {
           showLoginScreen()
           auth.signOut()
       }
    }

    // 회원가입 : 계정을 만드는 요청 처리
    private fun createEmailAccount() {
        val email = binding.editSignupEmail.text.toString().trim()
        val password = binding.editSignupPassword.text.toString()
        val passwordConfirm = binding.editSignupPasswordConfirm.text.toString()

        // 입력한 내용의 유효성 검사
        if (!validateSignup(email, password, passwordConfirm)) return

        // 계정을 만드는 절차가 진행되므로 모든 버튼들의 상태를 비활성 상태로 전환
        setButtonsEnabled(false)
        //  firebase에 계정 생성을 요청
        val task : Task<AuthResult> = auth.createUserWithEmailAndPassword(email,password)
        task.addOnCompleteListener(object:OnCompleteListener<AuthResult> {
            override fun onComplete(p0: Task<AuthResult>) {
                if(!p0.isSuccessful) {
                    toast("회원 가입 실패!")
                    setButtonsEnabled(true)
                    return
                }

                val user = auth.currentUser
                if(user == null) {
                    toast("사용자 정보 가져오기 실패!")
                    setButtonsEnabled(true)
                    auth.signOut()
                    return
                }

                user.sendEmailVerification().addOnCompleteListener {
                    if(!it.isSuccessful) {
                        showError(it.exception)
                        auth.signOut()
                        setButtonsEnabled(true)
                        return@addOnCompleteListener
                    }

                    setButtonsEnabled(true)
                    auth.signOut()
                    binding.editLoginEmail.setText(email)
                    binding.editLoginPassword.text.clear()
                    showLoginScreen()
                    toast("회원가입 완료. 인증 메일을 확인해주세요.")

                }
            }
        })
    }

    // 이메일/비번으로 로그인 요청
    private fun loginWithEmail() {
        val email = binding.editLoginEmail.text.toString().trim()
        val password = binding.editLoginPassword.text.toString()

        // 입력한 내용의 유효성 검사
        if (email.isBlank()) {
            toast("이메일을 입력하세요.")
            return
        }
        if (password.isBlank()) {
            toast("비밀번호를 입력하세요.")
            return
        }

        setButtonsEnabled(false)

        // firebase에 회원가입 요청
        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener { task ->
            if(!task.isSuccessful) {
                setButtonsEnabled(true)
                val exception = task.exception

                when (exception) {
                    is FirebaseAuthInvalidCredentialsException -> {
                        when (exception.errorCode) {
                            "ERROR_WRONG_PASSWORD" -> toast("비밀번호가 일치하지 않습니다.")
                            "ERROR_INVALID_EMAIL"-> toast("잘못된 이메일 형식입니다.")
                            else -> toast("가입되지 않은 이메일 계정입니다. 회원가입을 진행해 주세요.")

                        }
                    }
                    is FirebaseAuthInvalidUserException -> {
                        // 해당 이메일로 가입된 계정이 없거나 삭제/비활성화된 경우
                        toast("가입되지 않은 이메일 계정이거나, 계정이 삭제/비활성화되었습니다.")
                    }
                    else -> {
                        // 네트워크 오류 또는 기타 예외 처리
                        showError(exception)
                    }
                }

                return@addOnCompleteListener
            }

            val user = auth.currentUser
            if(user == null) {
                toast("사용자 정보를 가져오지 못했습니다.")
                setButtonsEnabled(true)
                auth.signOut()
                return@addOnCompleteListener
            }

            if(user.isEmailVerified)
                showHomeScreen(user)
            else {
                auth.signOut()
                toast("이메일 인증을 진행해주세요.")
                setButtonsEnabled(true)
            }
        }
    }

    private fun logout() {
        auth.signOut()
        showLoginScreen()
        toast("로그아웃되었습니다.")
    }

    // 로그인 화면(처음화면) 보여주기
    private fun showLoginScreen() {
        binding.layoutLogin.visibility = View.VISIBLE
        binding.layoutSignup.visibility = View.GONE
        setButtonsEnabled(true)
    }

    // 회원 가입화면 보여주기
    private fun showSignupScreen() {
        binding.layoutLogin.visibility = View.GONE
        binding.layoutSignup.visibility = View.VISIBLE
        setButtonsEnabled(true)
    }

    // 취향 등록 여부에 따라 취향 등록 화면 또는 홈화면(메인화면)으로 이동
    private fun showHomeScreen(user: FirebaseUser) {
        val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
        // 현재 로그인된 유저의 UID로 취향 등록 여부 확인
        db.collection("users").document(user.uid)
            .get()
            .addOnSuccessListener { document ->
                // 취향을 한 번이라도 저장했으면 홈으로 (아무것도 고르지 않고 저장한 경우 포함)
                if (document.exists() && document.contains("preferences")) {
                    // 이미 취향을 저장한 사용자(최초 로그인이 아님)는 바로 메인으로
                    // (HomeActivity 안내 화면은 최초 취향 저장 직후에만 보여줌)
                    startActivity(Intent(this, MainActivity::class.java))
                } else {
                    startActivity(Intent(this, PreferenceActivity::class.java))
                }
                finish()
            }
            .addOnFailureListener {
                startActivity(Intent(this, PreferenceActivity::class.java))
                finish()
            }
    }

    // 회원가입화면에서 입력한 값들의 유효성 검사
    private fun validateSignup(email: String, password: String, confirm: String): Boolean {
        if (email.isBlank()) {
            toast("이메일을 입력하세요.")
            return false
        }
        if (password.length < 6) {
            toast("비밀번호는 6자 이상이어야 합니다.")
            return false
        }
        if (password != confirm) {
            toast("비밀번호가 일치하지 않습니다.")
            return false
        }
        return true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        showInitialScreen()
    }

    // 버튼들의 활성화 / 비활성화 설정 : 매개변수의 값에 따라 true이면 활성화
    private fun setButtonsEnabled(enabled: Boolean) {
        binding.buttonLogin.isEnabled = enabled
        binding.buttonGoSignup.isEnabled = enabled
        binding.buttonSignup.isEnabled = enabled
        binding.buttonBackLogin.isEnabled = enabled
    }

    // 오류 상황에서 토스트를 띄우고 Log로 남김
    private fun showError(error: Exception?) {
        Log.e("FirebaseAuthExample", "Authentication error", error)
        toast(error?.localizedMessage ?: "인증 처리 중 오류가 발생했습니다.", true)
    }
    // 토스트 띄워줌
    private fun toast(message: String, long: Boolean = false) {
        Toast.makeText(this, message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
    }
}

