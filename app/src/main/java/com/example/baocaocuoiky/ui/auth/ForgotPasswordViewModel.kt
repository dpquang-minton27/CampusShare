package com.example.baocaocuoiky.ui.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.UserRepository

data class ForgotPasswordUiState(
    val isOtpStep: Boolean = false,
    val maskedEmail: String = ""
)

sealed class ForgotPasswordEvent {
    data class ValidationError(val field: String, val message: String) : ForgotPasswordEvent()
    data class OtpSent(val demoOtp: String) : ForgotPasswordEvent()
    object OtpInvalid : ForgotPasswordEvent()
    object PasswordResetSuccess : ForgotPasswordEvent()
    data class Error(val message: String) : ForgotPasswordEvent()
}

class ForgotPasswordViewModel(
    private val userRepository: UserRepository = UserRepository(),
    private val otpGenerator: () -> String = { (100000..999999).random().toString() }
) : ViewModel() {

    private val _uiState = MutableLiveData(ForgotPasswordUiState())
    val uiState: LiveData<ForgotPasswordUiState> = _uiState

    private val _event = MutableLiveData<ForgotPasswordEvent?>()
    val event: LiveData<ForgotPasswordEvent?> = _event

    private var targetUserId: String = ""
    private var pendingNewPassword: String = ""
    private var activeOtp: String = ""

    fun requestPasswordReset(
        studentIdOrEmail: String,
        newPassword: String,
        confirmPassword: String
    ) {
        val cleanInput = studentIdOrEmail.trim()
        if (cleanInput.isEmpty()) {
            _event.value = ForgotPasswordEvent.ValidationError(
                "studentIdOrEmail",
                "Vui lòng nhập MSSV hoặc Email UTE"
            )
            return
        }
        if (newPassword.length < 6) {
            _event.value = ForgotPasswordEvent.ValidationError(
                "newPassword",
                "Mật khẩu mới phải từ 6 ký tự trở lên"
            )
            return
        }
        if (newPassword != confirmPassword) {
            _event.value = ForgotPasswordEvent.ValidationError(
                "confirmPassword",
                "Mật khẩu xác nhận không khớp"
            )
            return
        }

        val user = userRepository.findUserByStudentIdOrEmail(cleanInput)
        if (user == null) {
            _event.value = ForgotPasswordEvent.ValidationError(
                "studentIdOrEmail",
                "Không tìm thấy tài khoản sinh viên UTE này"
            )
            return
        }

        targetUserId = user.userId
        pendingNewPassword = newPassword
        activeOtp = otpGenerator()
        _uiState.value = ForgotPasswordUiState(
            isOtpStep = true,
            maskedEmail = maskEmail(user.email)
        )
        _event.value = ForgotPasswordEvent.OtpSent(activeOtp)
    }

    fun resendOtp() {
        if (targetUserId.isBlank() || _uiState.value?.isOtpStep != true) return
        activeOtp = otpGenerator()
        _event.value = ForgotPasswordEvent.OtpSent(activeOtp)
    }

    fun verifyOtpAndReset(enteredOtp: String) {
        if (enteredOtp.length < 6) return
        if (activeOtp.isBlank() || enteredOtp != activeOtp) {
            _event.value = ForgotPasswordEvent.OtpInvalid
            return
        }

        val updated = userRepository.updatePassword(targetUserId, pendingNewPassword)
        if (updated) {
            activeOtp = ""
            pendingNewPassword = ""
            _event.value = ForgotPasswordEvent.PasswordResetSuccess
        } else {
            _event.value = ForgotPasswordEvent.Error("Không thể đổi mật khẩu. Vui lòng thử lại.")
        }
    }

    fun backToStep1() {
        activeOtp = ""
        _uiState.value = ForgotPasswordUiState(isOtpStep = false, maskedEmail = "")
    }

    fun clearEvent() {
        _event.value = null
    }

    private fun maskEmail(email: String): String {
        val parts = email.split("@")
        if (parts.size != 2) return email
        val prefix = parts[0]
        val visible = if (prefix.length > 7) prefix.take(7) else prefix.take(3)
        return "$visible******@${parts[1]}"
    }
}
