package com.example.baocaocuoiky.ui.profile

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.repository.SessionRepository

sealed class UpdateProfileResult {
    object Success : UpdateProfileResult()
    data class ValidationError(val field: String, val message: String) : UpdateProfileResult()
    data class SessionExpired(val message: String) : UpdateProfileResult()
    data class Failure(val message: String) : UpdateProfileResult()
}

class EditProfileViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionRepository: SessionRepository = SessionRepository(application)

    private val _currentUser = MutableLiveData<User?>()
    val currentUser: LiveData<User?> = _currentUser

    private val _avatarUri = MutableLiveData<Uri?>()
    val avatarUri: LiveData<Uri?> = _avatarUri

    private val _updateResult = MutableLiveData<UpdateProfileResult>()
    val updateResult: LiveData<UpdateProfileResult> = _updateResult

    private val _isSaving = MutableLiveData(false)
    val isSaving: LiveData<Boolean> = _isSaving
    private var saveInFlight = false

    private var pendingAvatarUri: Uri? = null

    fun loadCurrentUser() {
        val user = sessionRepository.getCurrentUser()
        _currentUser.value = user
        if (pendingAvatarUri == null) {
            _avatarUri.value = user?.let { sessionRepository.getAvatarUri(it.userId) }
        }
    }

    fun selectAvatar(uri: Uri): Boolean {
        if (!sessionRepository.grantAvatarRead(uri)) {
            return false
        }
        pendingAvatarUri = uri
        _avatarUri.value = uri
        return true
    }

    fun updateProfile(
        name: String,
        className: String,
        contact: String
    ) {
        if (saveInFlight) return
        val trimmedName = name.trim()
        val trimmedClass = className.trim()
        val trimmedContact = contact.trim()

        if (trimmedName.length !in 2..80) {
            _updateResult.value = UpdateProfileResult.ValidationError(
                "fullName",
                "Họ tên phải từ 2 đến 80 ký tự"
            )
            return
        }
        if (trimmedClass.isBlank()) {
            _updateResult.value = UpdateProfileResult.ValidationError(
                "className",
                "Vui lòng nhập Lớp / Khoa"
            )
            return
        }
        if (trimmedContact.isNotEmpty() && !Regex("^0[0-9]{9}$").matches(trimmedContact)) {
            _updateResult.value = UpdateProfileResult.ValidationError(
                "contact",
                "Số điện thoại gồm 10 chữ số và bắt đầu bằng 0"
            )
            return
        }

        // Student ID and email must remain immutable as shown in Figma.
        // Never fall back to cached _currentUser when session is invalid or account was locked.
        val latest = sessionRepository.getCurrentUser()
        if (latest == null) {
            _currentUser.value = null
            _updateResult.value = UpdateProfileResult.SessionExpired(
                "Phiên đăng nhập không hợp lệ hoặc tài khoản đã bị khóa. Vui lòng đăng nhập lại."
            )
            return
        }
        val updated = latest.copy(
            fullName = trimmedName,
            className = trimmedClass,
            phone = trimmedContact,
            zaloPhone = trimmedContact
        )

        saveInFlight = true
        _isSaving.value = true
        sessionRepository.updateProfileConfirmed(updated, pendingAvatarUri) { ok, error ->
            saveInFlight = false
            _isSaving.value = false
            if (ok) {
                _currentUser.postValue(updated)
                pendingAvatarUri = null
                _updateResult.postValue(UpdateProfileResult.Success)
            } else {
                _updateResult.postValue(UpdateProfileResult.Failure(
                    error ?: "Không lưu được hồ sơ trên Firebase"))
            }
        }
    }
}
