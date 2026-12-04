package com.example.baocaocuoiky.ui.profile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.data.local.SessionManager
import com.example.baocaocuoiky.data.model.User

sealed class UpdateProfileResult {
    object Success : UpdateProfileResult()
    data class ValidationError(val field: String, val message: String) : UpdateProfileResult()
}

class EditProfileViewModel(
    application: Application,
    private val userRepository: UserRepository = UserRepository()
) : AndroidViewModel(application) {
    
    private val _currentUser = MutableLiveData<User?>()
    val currentUser: LiveData<User?> = _currentUser
    
    private val _updateResult = MutableLiveData<UpdateProfileResult>()
    val updateResult: LiveData<UpdateProfileResult> = _updateResult
    
    fun loadCurrentUser() {
        _currentUser.value = SessionManager.getCurrentUser(getApplication())
    }
    
    fun updateProfile(
        name: String,
        className: String,
        contact: String
    ) {
        // Validation
        if (name.trim().length !in 2..80) {
            _updateResult.value = UpdateProfileResult.ValidationError(
                "fullName", 
                "Họ tên phải từ 2 đến 80 ký tự"
            )
            return
        }
        if (className.trim().isBlank()) {
            _updateResult.value = UpdateProfileResult.ValidationError(
                "className", 
                "Vui lòng nhập Lớp / Khoa"
            )
            return
        }
        if (contact.isNotEmpty() && !Regex("^0[0-9]{9}$").matches(contact)) {
            _updateResult.value = UpdateProfileResult.ValidationError(
                "contact", 
                "Số điện thoại gồm 10 chữ số và bắt đầu bằng 0"
            )
            return
        }
        
        val current = _currentUser.value ?: return
        val updated = current.copy(
            fullName = name.trim(),
            className = className.trim(),
            phone = contact.trim(),
            zaloPhone = contact.trim()
        )
        
        userRepository.updateUser(updated)
        SessionManager.saveUser(getApplication(), updated)
        
        _updateResult.value = UpdateProfileResult.Success
    }
}
