package com.example.baocaocuoiky.ui.detail

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.baocaocuoiky.data.model.ContactInfo
import com.example.baocaocuoiky.data.model.ExchangeRequest
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.repository.RequestRepository
import com.example.baocaocuoiky.data.repository.SessionRepository
import com.example.baocaocuoiky.data.repository.UserRepository

sealed class RequestActionResult {
    data class AcceptSuccess(val greenPoints: Int) : RequestActionResult()
    object RejectSuccess : RequestActionResult()
    object CancelSuccess : RequestActionResult()
    data class Failure(val message: String) : RequestActionResult()
}

class RequestsViewModel(application: Application) : AndroidViewModel(application) {

    private val requestRepository: RequestRepository = RequestRepository()
    private val userRepository: UserRepository = UserRepository()
    private val sessionRepository: SessionRepository = SessionRepository(application)

    private val _sentRequests = MutableLiveData<List<ExchangeRequest>>()
    val sentRequests: LiveData<List<ExchangeRequest>> = _sentRequests

    private val _receivedRequests = MutableLiveData<List<ExchangeRequest>>()
    val receivedRequests: LiveData<List<ExchangeRequest>> = _receivedRequests

    private val _updatedUser = MutableLiveData<User?>()
    val updatedUser: LiveData<User?> = _updatedUser

    private val _actionResult = MutableLiveData<RequestActionResult?>()
    val actionResult: LiveData<RequestActionResult?> = _actionResult

    val syncVersion: LiveData<Long> = requestRepository.syncVersion

    fun getCurrentUserId(): String? = sessionRepository.getCurrentUser()?.userId

    fun loadRequests(isReceivedTab: Boolean) {
        val uid = getCurrentUserId() ?: return
        if (isReceivedTab) {
            _receivedRequests.value = requestRepository.getRequestsByOwner(uid)
        } else {
            _sentRequests.value = requestRepository.getRequestsByRequester(uid)
        }
    }

    fun acceptRequest(postId: String, requestId: String) {
        val uid = getCurrentUserId()
        if (uid == null) {
            _actionResult.value = RequestActionResult.Failure("Vui lòng đăng nhập lại.")
            return
        }
        val ok = requestRepository.acceptRequest(postId, requestId, actingUserId = uid)
        if (ok) {
            val latest = sessionRepository.syncCurrentUserFromStore()
                ?: userRepository.getUserById(uid)
            _updatedUser.value = latest
            _actionResult.value = RequestActionResult.AcceptSuccess(latest?.greenPoints ?: 0)
        } else {
            _actionResult.value = RequestActionResult.Failure(
                "Không thể chấp nhận yêu cầu này (bài đăng đã hoàn tất hoặc không hợp lệ)."
            )
        }
        loadRequests(isReceivedTab = true)
    }

    fun rejectRequest(requestId: String, reason: String) {
        val uid = getCurrentUserId()
        if (uid == null) {
            _actionResult.value = RequestActionResult.Failure("Vui lòng đăng nhập lại.")
            return
        }
        val ok = requestRepository.rejectRequest(requestId, reason, actingUserId = uid)
        _actionResult.value = if (ok) {
            RequestActionResult.RejectSuccess
        } else {
            RequestActionResult.Failure("Không thể từ chối yêu cầu này.")
        }
        loadRequests(isReceivedTab = true)
    }

    fun cancelRequest(requestId: String) {
        val uid = getCurrentUserId()
        if (uid == null) {
            _actionResult.value = RequestActionResult.Failure("Vui lòng đăng nhập lại.")
            return
        }
        val ok = requestRepository.cancelRequest(requestId, actingUserId = uid)
        _actionResult.value = if (ok) {
            RequestActionResult.CancelSuccess
        } else {
            RequestActionResult.Failure("Không thể hủy yêu cầu này.")
        }
        loadRequests(isReceivedTab = false)
    }

    fun getAuthorizedContact(requestId: String): ContactInfo? {
        val uid = getCurrentUserId() ?: return null
        return requestRepository.getAuthorizedContact(requestId, actingUserId = uid)
    }

    fun clearActionResult() {
        _actionResult.value = null
    }
}
