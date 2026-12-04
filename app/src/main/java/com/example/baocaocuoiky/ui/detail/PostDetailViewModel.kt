package com.example.baocaocuoiky.ui.detail

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.RequestRepository
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.model.ExchangeRequest

sealed class SendRequestResult {
    object Success : SendRequestResult()
    object Failed : SendRequestResult()
}

class PostDetailViewModel(
    private val postRepository: PostRepository = PostRepository(),
    private val requestRepository: RequestRepository = RequestRepository()
) : ViewModel() {
    
    private val _post = MutableLiveData<Post?>()
    val post: LiveData<Post?> = _post
    
    private val _isFavorite = MutableLiveData<Boolean>()
    val isFavorite: LiveData<Boolean> = _isFavorite
    
    private val _myRequest = MutableLiveData<ExchangeRequest?>()
    val myRequest: LiveData<ExchangeRequest?> = _myRequest
    
    private val _sendRequestResult = MutableLiveData<SendRequestResult>()
    val sendRequestResult: LiveData<SendRequestResult> = _sendRequestResult
    
    fun loadPost(postId: String, currentUserId: String) {
        val post = postRepository.getPostById(postId)
        _post.value = post
        _isFavorite.value = postRepository.isFavorite(postId)
        
        // Load user's request if exists
        _myRequest.value = requestRepository.getAllRequests()
            .firstOrNull { it.postId == postId && it.requesterId == currentUserId }
    }
    
    fun toggleFavorite(postId: String) {
        val newState = postRepository.toggleFavorite(postId)
        _isFavorite.value = newState
    }
    
    fun sendRequest(post: Post, currentUser: User, message: String) {
        val request = requestRepository.sendRequest(post, currentUser, message)
        if (request != null) {
            _sendRequestResult.value = SendRequestResult.Success
            _myRequest.value = request
            // Reload post to update request count
            _post.value = postRepository.getPostById(post.postId)
        } else {
            _sendRequestResult.value = SendRequestResult.Failed
        }
    }
    
    fun cancelRequest(requestId: String, postId: String, currentUserId: String) {
        requestRepository.cancelRequest(requestId)
        loadPost(postId, currentUserId)
    }
}
