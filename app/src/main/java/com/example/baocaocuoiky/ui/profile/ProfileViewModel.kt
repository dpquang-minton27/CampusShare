package com.example.baocaocuoiky.ui.profile

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.local.SessionManager
import com.example.baocaocuoiky.data.model.User

class ProfileViewModel : ViewModel() {
    
    private val _currentUser = MutableLiveData<User?>()
    val currentUser: LiveData<User?> = _currentUser
    
    fun loadCurrentUser(context: Context) {
        _currentUser.value = SessionManager.getCurrentUser(context)
    }
    
    fun logout(context: Context) {
        SessionManager.clearSession(context)
        _currentUser.value = null
    }
}
