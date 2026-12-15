package com.example.baocaocuoiky.ui.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.repository.SessionRepository
import com.example.baocaocuoiky.data.repository.SessionRestoreResult
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.data.remote.FirebaseAuthService

sealed class LoginResult {
    data class Success(val user: User) : LoginResult()
    data class Error(val message: String) : LoginResult()
    data class AccountLocked(val userName: String) : LoginResult()
}

class LoginViewModel(application: Application) : AndroidViewModel(application) {

    private val userRepository: UserRepository = UserRepository()
    private val sessionRepository: SessionRepository = SessionRepository(application)

    private val _loginResult = MutableLiveData<LoginResult>()
    val loginResult: LiveData<LoginResult> = _loginResult

    private val _restoredUser = MutableLiveData<User?>()
    val restoredUser: LiveData<User?> = _restoredUser

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    fun checkExistingSession(): User? {
        return when (val result = sessionRepository.restoreSession()) {
            is SessionRestoreResult.Active -> {
                _restoredUser.value = result.user
                result.user
            }
            is SessionRestoreResult.Locked -> {
                _loginResult.value = LoginResult.AccountLocked(result.userName)
                null
            }
            SessionRestoreResult.None -> null
        }
    }


    fun checkExistingSessionAsync() {

        _isLoading.value = true

        sessionRepository.restoreSessionAsync { result ->

            _isLoading.postValue(false)

            when (result) {

                is SessionRestoreResult.Active -> {

                    _restoredUser.postValue(result.user)

                    _loginResult.postValue(
                        LoginResult.Success(result.user)
                    )
                }

                is SessionRestoreResult.Locked -> {

                    _loginResult.postValue(
                        LoginResult.AccountLocked(
                            result.userName
                        )
                    )
                }

                SessionRestoreResult.None -> {

                    _restoredUser.postValue(null)
                }
            }
        }
    }

    fun login(email: String, password: String) {
        if (_isLoading.value == true) {
            return
        }
        if (email.isBlank()) {
            _loginResult.value = LoginResult.Error("Vui lòng nhập email!")
            return
        }
        if (password.isBlank()) {
            _loginResult.value = LoginResult.Error("Vui lòng nhập mật khẩu!")
            return
        }

        _isLoading.value = true

        userRepository.loginWithFirebase(email.trim(), password) { user ->
            _isLoading.postValue(false)
            if (user != null) {
                if (userRepository.isFirebaseAuthEnabled()
                    && !FirebaseAuthService.isCurrentEmailVerified()) {

                    FirebaseAuthService.sendEmailVerification { sent, error ->

                        FirebaseAuthService.signOut()

                        val message = if (sent) {
                            "Email chưa được xác minh. " +
                                    "Đã gửi liên kết xác minh đến ${email.trim()}. " +
                                    "Vui lòng kiểm tra hộp thư và đăng nhập lại."
                        } else {
                            "Email chưa được xác minh và chưa gửi được thư. " +
                                    "${error ?: "Vui lòng thử lại."}"
                        }

                        _loginResult.postValue(LoginResult.Error(message))
                    }

                    return@loginWithFirebase
                }
                if (user.isLocked) {
                    _loginResult.postValue(LoginResult.AccountLocked(user.fullName))
                } else {
                    val restored = sessionRepository.saveLoggedInUser(user)
                    _loginResult.postValue(LoginResult.Success(restored))
                }
            } else {
                _loginResult.postValue(LoginResult.Error("Không thể đăng nhập. Vui lòng kiểm tra tài khoản, " +
                        "hồ sơ Firebase và kết nối mạng."))
            }
        }
    }
}
