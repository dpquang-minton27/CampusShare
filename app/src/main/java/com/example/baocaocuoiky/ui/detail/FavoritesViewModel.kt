package com.example.baocaocuoiky.ui.detail

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.RequestRepository
import com.example.baocaocuoiky.data.repository.SessionRepository

data class FavoritePostRow(
    val post: Post,
    val isSignedIn: Boolean,
    val isOwnPost: Boolean,
    val alreadyRequested: Boolean,
    val canRequest: Boolean
)

class FavoritesViewModel(application: Application) : AndroidViewModel(application) {

    private val postRepository: PostRepository = PostRepository()
    private val requestRepository: RequestRepository = RequestRepository()
    private val sessionRepository: SessionRepository = SessionRepository(application)

    private val _favoriteRows = MutableLiveData<List<FavoritePostRow>>()
    val favoriteRows: LiveData<List<FavoritePostRow>> = _favoriteRows

    val syncVersion: LiveData<Long> = postRepository.syncVersion
    private val _favoriteError = MutableLiveData<String?>()
    val favoriteError: LiveData<String?> = _favoriteError
    fun clearFavoriteError() { _favoriteError.value = null }

    fun loadFavorites() {
        val viewerId = sessionRepository.getCurrentUser()?.userId
        if (viewerId == null) {
            _favoriteRows.value = emptyList()
            return
        }

        val posts = postRepository.getFavoritePosts(viewerId)
        val requestedPostIds = requestRepository.getRequestsByRequester(viewerId)
            .map { it.postId }
            .toSet()

        _favoriteRows.value = posts.map { post ->
            val available = post.postStatus == PostStatus.AVAILABLE
            val ownPost = post.ownerId == viewerId
            val alreadyRequested = requestedPostIds.contains(post.postId)
            FavoritePostRow(
                post = post,
                isSignedIn = true,
                isOwnPost = ownPost,
                alreadyRequested = alreadyRequested,
                canRequest = available && !ownPost && !alreadyRequested
            )
        }
    }

    fun removeFavorite(postId: String) {
        val viewerId = sessionRepository.getCurrentUser()?.userId ?: return
        postRepository.setFavoriteConfirmed(viewerId, postId, false) { ok, error ->
            if (ok) loadFavorites() else _favoriteError.postValue(error ?: "Không thể bỏ yêu thích")
        }
    }
}
