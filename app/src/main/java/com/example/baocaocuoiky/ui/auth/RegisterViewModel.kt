package com.example.baocaocuoiky.ui.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.data.model.User

sealed class RegisterResult {
    object Success : RegisterResult()
    data class CreatedNeedsVerification(val message: String) : RegisterResult()
    data class Error(val field: String, val message: String) : RegisterResult()
}

class RegisterViewModel(
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {
    
    private val _registerResult = MutableLiveData<RegisterResult>()
    val registerResult: LiveData<RegisterResult> = _registerResult
    private val _isLoading = MutableLiveData(false)

    val isLoading: LiveData<Boolean> = _isLoading
    fun register(
        fullName: String,
        studentId: String,
        email: String,
        phone: String,
        password: String,
        confirmPassword: String
    ) {
        if (_isLoading.value == true) {
            return
        }
        // Validation
        if (fullName.trim().isEmpty()) {
            _registerResult.value = RegisterResult.Error("fullName", "Vui lòng nhập họ và tên")
            return
        }
        if (!Regex("[0-9]{8,15}").matches(studentId.trim())) {
            _registerResult.value = RegisterResult.Error("studentId", "MSSV phải gồm 8–15 chữ số")
            return
        }
        
        val emailLower = email.trim().lowercase()
        if (!emailLower.endsWith("@sv.ute.udn.vn")) {
            _registerResult.value = RegisterResult.Error("email", "Vui lòng dùng email sinh viên (@sv.ute.udn.vn)")
            return
        }
        // An all-digit campus email must identify the same student ID. Email
        // aliases need a university-backed identity check (not available here).
        val numericEmail = Regex("^([0-9]{8,15})@sv[.]ute[.]udn[.]vn$").matchEntire(emailLower)
        if (numericEmail != null && numericEmail.groupValues[1] != studentId.trim()) {
            _registerResult.value = RegisterResult.Error("studentId", "MSSV phải trùng phần số trong email sinh viên")
            return
        }

        if (!userRepository.isFirebaseAuthEnabled()) {

            if (
                userRepository.findUserByStudentIdOrEmail(
                    emailLower
                ) != null ||
                userRepository.findUserByStudentIdOrEmail(
                    studentId.trim()
                ) != null
            ) {
                _registerResult.value =
                    RegisterResult.Error(
                        "email",
                        "Tài khoản hoặc MSSV đã được đăng ký"
                    )

                return
            }
        }

        
        if (!Regex("^0[0-9]{9}$").matches(phone.trim())) {
            _registerResult.value = RegisterResult.Error("phone", "Số điện thoại phải gồm 10 chữ số và bắt đầu bằng 0")
            return
        }
        if (password.length < 6) {
            _registerResult.value = RegisterResult.Error("password", "Mật khẩu phải từ 6 ký tự trở lên")
            return
        }
        if (password != confirmPassword) {
            _registerResult.value = RegisterResult.Error("confirmPassword", "Mật khẩu xác nhận không khớp")
            return
        }
        
        // Create user
        val prefix = if (studentId.length >= 2) studentId.take(2) else "24"
        val newUser = User(
            userId = if (userRepository.isFirebaseAuthEnabled()) {
                ""
            } else {
                "u_${java.util.UUID.randomUUID()}"
            },
            fullName = fullName.trim(),
            studentId = studentId.trim(),
            className = "${prefix}KTPM01",
            email = emailLower,
            phone = phone.trim(),
            zaloPhone = phone.trim(),
            greenPoints = 50,
            role = "STUDENT"
        )


        _isLoading.value = true

        userRepository.registerWithFirebase(
            newUser,
            password
        ) { success, error ->

            _isLoading.postValue(false)

            if (success) {
                _registerResult.postValue(
                    if (error.isNullOrBlank()) RegisterResult.Success
                    else RegisterResult.CreatedNeedsVerification(error)
                )
            } else {
                _registerResult.postValue(
                    RegisterResult.Error(
                        "email",
                        error ?: "Không thể đăng ký tài khoản"
                    )
                )
            }
        }

    }
}
