package com.example.baocaocuoiky.ui.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.data.model.User

sealed class LoginResult {
    data class Success(val user: User) : LoginResult()
    data class Error(val message: String) : LoginResult()
    data class AccountLocked(val userName: String) : LoginResult()
}

class LoginViewModel(
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {
    
    private val _loginResult = MutableLiveData<LoginResult>()
    val loginResult: LiveData<LoginResult> = _loginResult
    
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading
    
    fun login(email: String, password: String) {
        // Validation
        if (email.isBlank()) {
            _loginResult.value = LoginResult.Error("Vui lòng nhập email!")
            return
        }
        if (password.isBlank()) {
            _loginResult.value = LoginResult.Error("Vui lòng nhập mật khẩu!")
            return
        }
        
        _isLoading.value = true
        
        // Thực hiện login
        val user = userRepository.login(email.trim(), password)
        
        _isLoading.value = false
        
        if (user != null) {
            if (user.isLocked) {
                _loginResult.value = LoginResult.AccountLocked(user.fullName)
            } else {
                _loginResult.value = LoginResult.Success(user)
            }
        } else {
            _loginResult.value = LoginResult.Error("Email hoặc mật khẩu chưa đúng!")
        }
    }
}
