package com.example.baocaocuoiky.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.repository.PostRepository

class EditPostViewModel(
    private val postRepository: PostRepository = PostRepository()
) : ViewModel() {

    private val _post = MutableLiveData<Post?>()
    val post: LiveData<Post?> = _post

    private val _updateSuccess = MutableLiveData<Boolean>()
    val updateSuccess: LiveData<Boolean> = _updateSuccess

    fun loadPost(postId: String) {
        _post.value = postRepository.getPostById(postId)
    }

    fun updatePost(
        postId: String,
        title: String,
        description: String,
        category: String,
        imageUrl: String
    ) {
        val success = postRepository.updatePost(postId, title, description, category, imageUrl)
        _updateSuccess.value = success
    }

    fun deletePost(postId: String) {
        postRepository.deletePost(postId)
    }
}
