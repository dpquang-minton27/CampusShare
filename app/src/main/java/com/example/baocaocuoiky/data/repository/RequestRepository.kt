package com.example.baocaocuoiky.data.repository

import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.model.ExchangeRequest
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.User

class RequestRepository {
    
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
    
    fun sendRequest(post: Post, requester: User, message: String): ExchangeRequest? {
        return AppDataStore.sendRequest(post, requester, message)
    }
    
    fun cancelRequest(requestId: String, actingUserId: String? = null): Boolean {
        return AppDataStore.cancelRequest(requestId, actingUserId)
    }
    
    fun rejectRequest(requestId: String, reason: String, actingUserId: String? = null): Boolean {
        return AppDataStore.rejectRequest(requestId, reason, actingUserId)
    }
    
    fun acceptRequest(postId: String, requestId: String, actingUserId: String? = null): Boolean {
        return AppDataStore.acceptRequest(postId, requestId, actingUserId)
    }
    
    fun getRequestsByPostId(postId: String): List<ExchangeRequest> {
        return AppDataStore.requests.filter { it.postId == postId }
    }
}
