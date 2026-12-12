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
    val completedPosts: List<MyPostRow>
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
                totalRequests = maxOf(postRequests.size, post.requestCount),
                pendingRequests = postRequests.count { it.requestStatus == RequestStatus.PENDING },
                winnerName = postRequests
                    .firstOrNull { it.requestStatus == RequestStatus.ACCEPTED }
                    ?.requesterName
            )
        }

        val active = rows.filter { it.post.postStatus == PostStatus.AVAILABLE }
        val completed = rows.filter {
            it.post.postStatus == PostStatus.TAKEN || it.post.postStatus == PostStatus.EXCHANGED
        }
        val pending = rows.filter {
            it.post.postStatus != PostStatus.AVAILABLE &&
                it.post.postStatus != PostStatus.TAKEN &&
                it.post.postStatus != PostStatus.EXCHANGED
        }

        _postsState.value = MyPostsState(active, pending, completed)
    }

    fun deletePost(postId: String): Boolean {
        val userId = sessionRepository.getCurrentUser()?.userId ?: return false
        val deleted = postRepository.deletePost(postId, actingUserId = userId)
        if (deleted) {
            loadMyPosts()
        }
        return deleted
    }
}
