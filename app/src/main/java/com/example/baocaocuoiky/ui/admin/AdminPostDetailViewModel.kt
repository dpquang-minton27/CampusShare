package com.example.baocaocuoiky.ui.admin

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.UserRepository

data class PostWithOwner(
    val post: Post,
    val owner: User?
)

class AdminPostDetailViewModel(
    private val postRepository: PostRepository = PostRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {

    private val _postWithOwner = MutableLiveData<PostWithOwner?>()
    val postWithOwner: LiveData<PostWithOwner?> = _postWithOwner

    fun loadPost(postId: String) {
        val post = postRepository.getPostById(postId)
        val owner = post?.let { userRepository.getUserById(it.ownerId) }
        _postWithOwner.value = if (post != null) PostWithOwner(post, owner) else null
    }

    fun approvePost(postId: String) {
        postRepository.adminApprovePost(postId)
    }

    fun deletePost(postId: String) {
        postRepository.adminDeletePost(postId)
    }
}
