package com.example.baocaocuoiky.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import com.example.baocaocuoiky.data.model.RequestStatus
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.RequestRepository
import com.example.baocaocuoiky.data.repository.SessionRepository

data class MyPostRow(
    val post: Post,
    val totalRequests: Int,
    val pendingRequests: Int,
    val winnerName: String?
)

data class MyPostsState(
    val activePosts: List<MyPostRow>,
    val pendingPosts: List<MyPostRow>,
    val completedPosts: List<MyPostRow>,
    val hiddenPosts: List<MyPostRow> = emptyList()
)

class MyPostsViewModel(application: Application) : AndroidViewModel(application) {

    private val postRepository: PostRepository = PostRepository()
    private val requestRepository: RequestRepository = RequestRepository()
    private val sessionRepository: SessionRepository = SessionRepository(application)

    private val _postsState = MutableLiveData<MyPostsState>()
    val postsState: LiveData<MyPostsState> = _postsState

    fun loadMyPosts() {
        val userId = sessionRepository.getCurrentUser()?.userId ?: return
        val myPosts = postRepository.getPostsByOwner(userId)
        val requestsByPost = requestRepository.getAllRequests().groupBy { it.postId }

        val rows = myPosts.map { post ->
            val postRequests = requestsByPost[post.postId].orEmpty()
            MyPostRow(
                post = post,
                totalRequests = postRequests.size,
                pendingRequests = postRequests.count { it.requestStatus == RequestStatus.PENDING },
                winnerName = postRequests
                    .firstOrNull { it.requestStatus == RequestStatus.ACCEPTED }
                    ?.requesterName
            )
        }

        val active = rows.filter { it.post.postStatus == PostStatus.AVAILABLE }
        val pending = rows.filter { it.post.postStatus == PostStatus.PENDING }
        val completed = rows.filter {
            it.post.postStatus == PostStatus.TAKEN || it.post.postStatus == PostStatus.EXCHANGED
        }
        val hidden = rows.filter { it.post.postStatus == PostStatus.HIDDEN }

        _postsState.value = MyPostsState(active, pending, completed, hidden)
    }

    val syncVersion: LiveData<Long> = postRepository.syncVersion

    /** Avoid claiming success until Firestore confirms the soft-delete transaction. */
    fun deletePostConfirmed(postId: String, onComplete: (Boolean, String?) -> Unit) {
        val uid = sessionRepository.getCurrentUser()?.userId
        if (uid == null) {
            onComplete(false, "Vui lòng đăng nhập lại")
            return
        }
        postRepository.deletePostConfirmed(postId, uid) { ok, warning ->
            if (ok) loadMyPosts()
            onComplete(ok, warning)
        }
    }

    fun setHiddenConfirmed(postId: String, hide: Boolean,
                           onComplete: (Boolean, String?) -> Unit) {
        val uid = sessionRepository.getCurrentUser()?.userId
        if (uid == null) {
            onComplete(false, "Vui lòng đăng nhập lại")
            return
        }
        postRepository.setPostHiddenConfirmed(postId, uid, hide) { ok, error ->
            if (ok) loadMyPosts()
            onComplete(ok, error)
        }
    }

    fun hidePost(postId: String): Boolean {
        val userId = sessionRepository.getCurrentUser()?.userId ?: return false
        val hidden = postRepository.hidePost(postId, actingUserId = userId)
        if (hidden) {
            loadMyPosts()
        }
        return hidden
    }

    fun restorePost(postId: String): Boolean {
        val userId = sessionRepository.getCurrentUser()?.userId ?: return false
        val restored = postRepository.restorePost(postId, actingUserId = userId)
        if (restored) {
            loadMyPosts()
        }
        return restored
    }
}
