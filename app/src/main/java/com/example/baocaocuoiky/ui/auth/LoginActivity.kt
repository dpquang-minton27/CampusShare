package com.example.baocaocuoiky.ui.auth

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.example.baocaocuoiky.MainActivity
import com.example.baocaocuoiky.R
import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.local.ProfileLocalStore
import com.example.baocaocuoiky.data.local.SessionManager
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.databinding.ActivityLoginBinding
import com.example.baocaocuoiky.ui.admin.AdminDashboardActivity

class LoginActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLoginBinding
    private var isPasswordVisible = false
    private val viewModel: LoginViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val savedUser = SessionManager.getCurrentUser(this)
        if (savedUser != null) {
            val restored = ProfileLocalStore.applySaved(this, savedUser)
            AppDataStore.updateUser(restored)
            SessionManager.saveUser(this, restored)
            routeByRole(restored)
            return
        }
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Observe login result
        viewModel.loginResult.observe(this) { result ->
            when (result) {
                is LoginResult.Success -> {
                    val restored = ProfileLocalStore.applySaved(this, result.user)
                    AppDataStore.updateUser(restored)
                    SessionManager.saveUser(this, restored)
                    Toast.makeText(this, "Xin chào ${restored.fullName}!", Toast.LENGTH_SHORT).show()
                    routeByRole(restored)
                }
                is LoginResult.AccountLocked -> {
                    Toast.makeText(this, "Tài khoản của bạn đã bị Admin tạm khóa!", Toast.LENGTH_LONG).show()
                }
                is LoginResult.Error -> {
                    Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
                }
            }
        }

        viewModel.isLoading.observe(this) { isLoading ->
            binding.btnLogin.isEnabled = !isLoading
        }

        // Xử lý nút show/hide mật khẩu
        binding.btnTogglePassword.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            if (isPasswordVisible) {
                binding.edtPassword.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                binding.btnTogglePassword.setImageResource(R.drawable.login_ic_eye_off)
            } else {
                binding.edtPassword.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                binding.btnTogglePassword.setImageResource(R.drawable.login_ic_eye)
            }
            binding.edtPassword.setSelection(binding.edtPassword.text.length)
        }
        // Xử lý nút đăng nhập
        binding.btnLogin.setOnClickListener {
            val email = binding.edtEmail.text.toString()
            val password = binding.edtPassword.text.toString()
            viewModel.login(email, password)
        }
        binding.tvGoRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
        binding.tvForgotPassword.setOnClickListener {
            startActivity(Intent(this, ForgotPasswordActivity::class.java))
        }
    }

    private fun routeByRole(user: User) {
        val target = if (user.role == "ADMIN") AdminDashboardActivity::class.java
            else MainActivity::class.java
        startActivity(Intent(this, target).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }
}
