package com.example.baocaocuoiky.data.repository

import androidx.lifecycle.LiveData
import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.model.ContactInfo
import com.example.baocaocuoiky.data.model.ExchangeRequest
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.remote.FirebaseSyncManager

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

    fun sendRequest(post: Post, requester: User, message: String): ExchangeRequest? {
        return AppDataStore.sendRequestById(post.postId, requester.userId, message)
    }

    fun getAuthorizedContact(requestId: String, actingUserId: String): ContactInfo? {
        return AppDataStore.getAuthorizedContact(requestId, actingUserId)
    }
    
    fun cancelRequest(requestId: String, actingUserId: String): Boolean {
        return AppDataStore.cancelRequest(requestId, actingUserId)
    }
    
    fun rejectRequest(requestId: String, reason: String, actingUserId: String): Boolean {
        return AppDataStore.rejectRequest(requestId, reason, actingUserId)
    }
    
    fun acceptRequest(postId: String, requestId: String, actingUserId: String): Boolean {
        return AppDataStore.acceptRequest(postId, requestId, actingUserId)
    }
    
    fun getRequestsByPostId(postId: String): List<ExchangeRequest> {
        return AppDataStore.requests.filter { it.postId == postId }
    }
}
