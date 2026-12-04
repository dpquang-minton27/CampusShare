package com.example.baocaocuoiky.ui.detail

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.RequestRepository
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.ExchangeRequest

class PostRequestsViewModel(
    private val postRepository: PostRepository = PostRepository(),
    private val requestRepository: RequestRepository = RequestRepository()
) : ViewModel() {
    
    private val _post = MutableLiveData<Post?>()
    val post: LiveData<Post?> = _post
    
    private val _requests = MutableLiveData<List<ExchangeRequest>>()
    val requests: LiveData<List<ExchangeRequest>> = _requests
    
    fun loadPost(postId: String) {
        _post.value = postRepository.getPostById(postId)
        _requests.value = requestRepository.getRequestsByPostId(postId)
            .sortedByDescending { it.createdAt }
    }
    
    fun acceptRequest(postId: String, requestId: String) {
        requestRepository.acceptRequest(postId, requestId)
        // Reload to get updated data
        _post.value = postRepository.getPostById(postId)
        _requests.value = requestRepository.getRequestsByPostId(postId)
            .sortedByDescending { it.createdAt }
    }
    
    fun rejectRequest(requestId: String, reason: String) {
        requestRepository.rejectRequest(requestId, reason)
        // Reload
        _post.value?.let { 
            _requests.value = requestRepository.getRequestsByPostId(it.postId)
                .sortedByDescending { req -> req.createdAt }
        }
    }
}
