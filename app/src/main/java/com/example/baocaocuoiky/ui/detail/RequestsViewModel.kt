package com.example.baocaocuoiky.ui.detail

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.RequestRepository
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.data.model.ExchangeRequest
import com.example.baocaocuoiky.data.model.User

class RequestsViewModel(
    private val requestRepository: RequestRepository = RequestRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {
    
    private val _sentRequests = MutableLiveData<List<ExchangeRequest>>()
    val sentRequests: LiveData<List<ExchangeRequest>> = _sentRequests
    
    private val _receivedRequests = MutableLiveData<List<ExchangeRequest>>()
    val receivedRequests: LiveData<List<ExchangeRequest>> = _receivedRequests
    
    private val _updatedUser = MutableLiveData<User?>()
    val updatedUser: LiveData<User?> = _updatedUser
    
    fun loadRequests(userId: String, isReceivedTab: Boolean) {
        if (isReceivedTab) {
            _receivedRequests.value = requestRepository.getRequestsByOwner(userId)
        } else {
            _sentRequests.value = requestRepository.getRequestsByRequester(userId)
        }
    }
    
    fun acceptRequest(requestId: String, userId: String) {
        val success = requestRepository.acceptRequest(requestId)
        if (success) {
            // Load updated user with new green points
            _updatedUser.value = userRepository.getUserById(userId)
            loadRequests(userId, isReceivedTab = true)
        }
    }
    
    fun rejectRequest(requestId: String, userId: String) {
        requestRepository.rejectRequest(requestId)
        loadRequests(userId, isReceivedTab = true)
    }
    
    fun cancelRequest(requestId: String, userId: String) {
        requestRepository.cancelRequest(requestId)
        loadRequests(userId, isReceivedTab = false)
    }
}
