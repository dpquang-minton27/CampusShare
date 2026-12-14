package com.example.baocaocuoiky.ui.auth

import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.baocaocuoiky.databinding.ActivityRegisterBinding

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private val viewModel: RegisterViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val statusBarInsets = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            view.setPadding(0, statusBarInsets.top, 0, 0)
            insets
        }
        viewModel.isLoading.observe(this) { loading ->

            binding.btnRegister.isEnabled = !loading

            binding.btnRegister.text =
                if (loading) {
                    "Đang đăng ký..."
                } else {
                    "Đăng ký"
                }
        }
        viewModel.registerResult.observe(this) { result ->
            when (result) {
                is RegisterResult.Success -> {
                    Toast.makeText(this, "Đăng ký thành công! Vui lòng đăng nhập.", Toast.LENGTH_LONG).show()
                    finish()
                }
                is RegisterResult.Error -> {
                    when (result.field) {
                        "fullName" -> binding.edtFullName.error = result.message
                        "studentId" -> binding.edtStudentId.error = result.message
                        "email" -> binding.edtEmail.error = result.message
                        "phone" -> binding.edtPhone.error = result.message
                        "password" -> binding.edtPassword.error = result.message
                        "confirmPassword" -> binding.edtConfirmPassword.error = result.message
                    }
                }
            }
        }

        binding.btnRegister.setOnClickListener {
            handleRegister()
        }

        binding.tvLoginNow.setOnClickListener {
            finish()
        }
    }

    private fun handleRegister() {
        viewModel.register(
            fullName = binding.edtFullName.text.toString(),
            studentId = binding.edtStudentId.text.toString(),
            email = binding.edtEmail.text.toString(),
            phone = binding.edtPhone.text.toString(),
            password = binding.edtPassword.text.toString(),
            confirmPassword = binding.edtConfirmPassword.text.toString()
        )
    }
}
