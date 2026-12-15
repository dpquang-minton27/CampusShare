package com.example.baocaocuoiky.ui.profile

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.repository.SessionRepository

class ProfileViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionRepository: SessionRepository = SessionRepository(application)

    private val _currentUser = MutableLiveData<User?>()
    val currentUser: LiveData<User?> = _currentUser

    private val _avatarUri = MutableLiveData<Uri?>()
    val avatarUri: LiveData<Uri?> = _avatarUri

    private val _avatarError = MutableLiveData<String?>()
    val avatarError: LiveData<String?> = _avatarError

    val syncVersion: LiveData<Long> = sessionRepository.syncVersion

    fun loadCurrentUser() {
        val user = sessionRepository.getCurrentUser()
        _currentUser.value = user
        _avatarUri.value = user?.let {
            sessionRepository.getAvatarUri(it.userId)
                ?: it.avatarUrl.takeIf { url -> url.isNotBlank() }?.let { url -> Uri.parse(url) }
        }
    }

    fun updateAvatar(uri: Uri): Boolean {
        val user = sessionRepository.getCurrentUser() ?: return false
        if (!sessionRepository.grantAvatarRead(uri)) {
            return false
        }
        sessionRepository.updateProfileConfirmed(user, pendingAvatarUri = uri) { ok, error ->
            if (ok) {
                val confirmed = sessionRepository.getCurrentUser()
                _currentUser.postValue(confirmed)
                _avatarUri.postValue(confirmed?.let { sessionRepository.getAvatarUri(it.userId) })
            } else {
                _avatarError.postValue(error ?: "Không cập nhật được ảnh đại diện")
            }
        }
        return true
    }

    fun logout() {
        sessionRepository.clearSession()
        _currentUser.value = null
        _avatarUri.value = null
    }
}
