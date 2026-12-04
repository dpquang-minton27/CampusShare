package com.example.baocaocuoiky.ui.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.data.model.User

sealed class ForgotPasswordResult {
    data class UserFound(val user: User) : ForgotPasswordResult()
    object UserNotFound : ForgotPasswordResult()
    object OtpValid : ForgotPasswordResult()
    object OtpInvalid : ForgotPasswordResult()
    object PasswordResetSuccess : ForgotPasswordResult()
    data class Error(val message: String) : ForgotPasswordResult()
}

class ForgotPasswordViewModel(
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {
    
    private val _result = MutableLiveData<ForgotPasswordResult>()
    val result: LiveData<ForgotPasswordResult> = _result
    
    fun findUser(studentIdOrEmail: String) {
        if (studentIdOrEmail.isBlank()) {
            _result.value = ForgotPasswordResult.Error("Vui lòng nhập MSSV hoặc Email")
            return
        }
        
        val user = userRepository.findUserByStudentIdOrEmail(studentIdOrEmail)
        if (user != null) {
            _result.value = ForgotPasswordResult.UserFound(user)
        } else {
            _result.value = ForgotPasswordResult.UserNotFound
        }
    }
    
    fun verifyOtp(enteredOtp: String, generatedOtp: String): Boolean {
        val isValid = enteredOtp == generatedOtp
        _result.value = if (isValid) ForgotPasswordResult.OtpValid else ForgotPasswordResult.OtpInvalid
        return isValid
    }
    
    fun resetPassword(userId: String, newPassword: String) {
        if (newPassword.length < 6) {
            _result.value = ForgotPasswordResult.Error("Mật khẩu phải từ 6 ký tự")
            return
        }
        
        val success = userRepository.updatePassword(userId, newPassword)
        if (success) {
            _result.value = ForgotPasswordResult.PasswordResetSuccess
        } else {
            _result.value = ForgotPasswordResult.Error("Không thể đổi mật khẩu")
        }
    }
}
