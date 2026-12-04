package com.example.baocaocuoiky.ui.profile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.baocaocuoiky.data.local.SessionManager
import com.example.baocaocuoiky.data.model.User

class ProfileViewModel(application: Application) : AndroidViewModel(application) {
    
    private val _currentUser = MutableLiveData<User?>()
    val currentUser: LiveData<User?> = _currentUser
    
    fun loadCurrentUser() {
        _currentUser.value = SessionManager.getCurrentUser(getApplication())
    }
    
    fun logout() {
        SessionManager.clearSession(getApplication())
        _currentUser.value = null
    }
}
