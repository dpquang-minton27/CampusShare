package com.example.baocaocuoiky.ui.admin

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.SessionRepository
import com.example.baocaocuoiky.data.repository.UserRepository

data class PostWithOwner(
    val post: Post,
    val owner: User?
)

class AdminPostDetailViewModel(application: Application) : AndroidViewModel(application) {

    private val postRepository: PostRepository = PostRepository()
    private val userRepository: UserRepository = UserRepository()
    private val sessionRepository: SessionRepository = SessionRepository(application)

    private val _postWithOwner = MutableLiveData<PostWithOwner?>()
    val postWithOwner: LiveData<PostWithOwner?> = _postWithOwner

    fun loadPost(postId: String) {
        val post = postRepository.getPostById(postId)
        val owner = post?.let { userRepository.getUserById(it.ownerId) }
        _postWithOwner.value = if (post != null) PostWithOwner(post, owner) else null
    }

    fun approvePost(postId: String): Boolean {
        val adminId = sessionRepository.getCurrentUser()?.userId ?: return false
        return postRepository.adminApprovePost(postId, actingAdminId = adminId)
    }

    fun approvePostConfirmed(postId: String, onComplete: (Boolean, String?) -> Unit) {
        val uid = sessionRepository.getCurrentUser()?.userId
        if (uid == null) { onComplete(false, "Phiên Admin đã hết hạn"); return }
        postRepository.adminApprovePostConfirmed(postId, uid) { ok, error ->
            if (ok) loadPost(postId)
            onComplete(ok, error)
        }
    }

    fun hidePostConfirmed(postId: String, onComplete: (Boolean, String?) -> Unit) {
        val uid = sessionRepository.getCurrentUser()?.userId
        if (uid == null) { onComplete(false, "Phiên Admin đã hết hạn"); return }
        postRepository.adminHidePostConfirmed(postId, uid) { ok, error ->
            if (ok) loadPost(postId)
            onComplete(ok, error)
        }
    }

    fun deletePost(postId: String): Boolean {
        val adminId = sessionRepository.getCurrentUser()?.userId ?: return false
        return postRepository.adminDeletePost(postId, actingAdminId = adminId)
    }
}
