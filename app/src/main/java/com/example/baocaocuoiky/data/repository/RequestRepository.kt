package com.example.baocaocuoiky.data.repository

import com.example.baocaocuoiky.BuildConfig
import androidx.lifecycle.LiveData
import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.model.ContactInfo
import com.example.baocaocuoiky.data.model.ExchangeRequest
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.remote.FirebaseSyncManager
import com.example.baocaocuoiky.data.remote.FirestoreCommandService
import com.example.baocaocuoiky.data.remote.FirebaseAuthService

class RequestRepository {

    val syncVersion: LiveData<Long>
        get() = FirebaseSyncManager.syncVersion
    
    fun getAllRequests(): List<ExchangeRequest> {
        return AppDataStore.requests.toList()
    }
    
    fun getRequestsByRequester(requesterId: String): List<ExchangeRequest> {
        return AppDataStore.requests.filter { it.requesterId == requesterId }
    }
    
    fun getRequestsByOwner(ownerId: String): List<ExchangeRequest> {
        return AppDataStore.requests.filter { it.ownerId == ownerId }
    }
    
    fun getRequestsByPost(postId: String): List<ExchangeRequest> {
        return AppDataStore.requests.filter { it.postId == postId }
    }
    
    fun sendRequest(postId: String, actingUserId: String, message: String): ExchangeRequest? {
        return AppDataStore.sendRequestById(postId, actingUserId, message)
    }

    /** Gửi Request và tăng requestCount trong cùng transaction Firestore. */
    fun sendRequestConfirmed(
        postId: String,
        actingUserId: String,
        message: String,
        contactConsent: Boolean,
        onComplete: (Boolean, String?) -> Unit
    ) {
        if (!contactConsent) {
            onComplete(false, "Vui lòng xác nhận đồng ý chia sẻ liên hệ khi được chọn")
            return
        }
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) {
            FirestoreCommandService.sendRequest(postId, actingUserId, message, contactConsent, onComplete)
        } else {
            val request = sendRequest(postId, actingUserId, message)
            onComplete(request != null, if (request == null) "Không tạo được Request demo" else null)
        }
    }

    fun sendRequest(post: Post, requester: User, message: String): ExchangeRequest? {
        return AppDataStore.sendRequestById(post.postId, requester.userId, message)
    }

    fun getAuthorizedContact(requestId: String, actingUserId: String): ContactInfo? {
        return AppDataStore.getAuthorizedContact(requestId, actingUserId)
    }
    
    fun cancelRequest(requestId: String, actingUserId: String): Boolean {
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) return false
        return AppDataStore.cancelRequest(requestId, actingUserId)
    }
    
    fun rejectRequest(requestId: String, reason: String, actingUserId: String): Boolean {
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) return false
        return AppDataStore.rejectRequest(requestId, reason, actingUserId)
    }
    
    fun cancelRequestConfirmed(requestId: String, actingUserId: String,
                               onComplete: (Boolean, String?) -> Unit) {
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) {
            FirestoreCommandService.cancelRequestConfirmed(requestId, actingUserId, onComplete)
        } else {
            val ok = cancelRequest(requestId, actingUserId)
            onComplete(ok, if (ok) null else "Không hủy được yêu cầu demo")
        }
    }

    fun rejectRequestConfirmed(requestId: String, reason: String, actingUserId: String,
                               onComplete: (Boolean, String?) -> Unit) {
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) {
            FirestoreCommandService.rejectRequestConfirmed(requestId, actingUserId, reason, onComplete)
        } else {
            val ok = rejectRequest(requestId, reason, actingUserId)
            onComplete(ok, if (ok) null else "Không từ chối được yêu cầu demo")
        }
    }

    fun acceptRequest(postId: String, requestId: String, actingUserId: String): Boolean {
        return AppDataStore.acceptRequest(postId, requestId, actingUserId)
    }

    /** Chỉ callback success sau khi transaction Firestore thành công. */
    fun acceptRequestConfirmed(
        postId: String,
        requestId: String,
        actingUserId: String,
        onComplete: (Int?, String?) -> Unit
    ) {
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) {
            FirestoreCommandService.acceptRequest(postId, requestId, actingUserId, onComplete)
        } else {
            val ok = acceptRequest(postId, requestId, actingUserId)
            val points = if (ok) AppDataStore.registeredAccounts
                .firstOrNull { it.first.userId == actingUserId }?.first?.greenPoints else null
            onComplete(points, if (ok) null else "Không thể duyệt yêu cầu demo")
        }
    }
    
    fun getRequestsByPostId(postId: String): List<ExchangeRequest> {
        return AppDataStore.requests.filter { it.postId == postId }
    }
}
