package com.example.baocaocuoiky.ui.detail

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.model.ExchangeRequest
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.RequestRepository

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

    fun loadPost(postId: String, currentUserId: String) {
        val loadedPost = postRepository.getPostById(postId)
        _post.value = loadedPost
        
        if (loadedPost != null) {
            _isFavorite.value = postRepository.isFavorite(postId)
            _myRequest.value = requestRepository.getRequestsByRequester(currentUserId)
                .firstOrNull { it.postId == postId }
        }
    }

    fun toggleFavorite(postId: String) {
        val newFavoriteState = postRepository.toggleFavorite(postId)
        _isFavorite.value = newFavoriteState
    }

    fun sendRequest(post: Post, requester: User, message: String): ExchangeRequest? {
        val request = requestRepository.sendRequest(post, requester, message)
        if (request != null) {
            _myRequest.value = request
        }
        return request
    }

    fun cancelRequest(requestId: String) {
        requestRepository.cancelRequest(requestId)
        _myRequest.value = null
    }
}
