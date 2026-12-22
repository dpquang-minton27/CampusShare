package com.example.baocaocuoiky.ui.detail

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.baocaocuoiky.data.model.ContactInfo
import com.example.baocaocuoiky.data.model.ExchangeRequest
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.RequestRepository
import com.example.baocaocuoiky.data.repository.SessionRepository
import com.example.baocaocuoiky.data.remote.FirebaseAuthService
import com.example.baocaocuoiky.data.remote.FirebaseSyncManager
import com.example.baocaocuoiky.BuildConfig

data class PostDetailUiState(
    val post: Post,
    val currentUser: User,
    val isOwner: Boolean,
    val isFavorite: Boolean,
    val myRequest: ExchangeRequest?,
    val canSendRequest: Boolean
)

class PostDetailViewModel(application: Application) : AndroidViewModel(application) {

    private val postRepository: PostRepository = PostRepository()
    private val requestRepository: RequestRepository = RequestRepository()
    private val sessionRepository: SessionRepository = SessionRepository(application)

    val syncVersion: LiveData<Long> = postRepository.syncVersion
    private val _uiState = MutableLiveData<PostDetailUiState?>()
    val uiState: LiveData<PostDetailUiState?> = _uiState
    private val _isLoadingPost = MutableLiveData(false)
    val isLoadingPost: LiveData<Boolean> = _isLoadingPost
    private val _loadError = MutableLiveData<String?>()
    val loadError: LiveData<String?> = _loadError

    fun loadPost(postId: String) {
        val currentUser = sessionRepository.getCurrentUser()
        val loadedPost = postRepository.getPostById(postId)
        if (currentUser != null && loadedPost == null &&
            BuildConfig.CAMPUSSHARE_BACKEND == "firebase") {
            val error = FirebaseSyncManager.postsLoadError
            if (error != null) {
                _isLoadingPost.value = false
                _loadError.value = error
                return
            }
            if (!FirebaseSyncManager.postsReady) {
                _isLoadingPost.value = true
                return
            }
        }
        _isLoadingPost.value = false
        if (currentUser == null || loadedPost == null) {
            _uiState.value = null
            return
        }

        val isOwner = loadedPost.ownerId == currentUser.userId
        val isFav = postRepository.isFavorite(currentUser.userId, postId)
        val myRequest = requestRepository.getRequestsByRequester(currentUser.userId)
            .firstOrNull { it.postId == postId }
        val canSend = !isOwner && myRequest == null && loadedPost.postStatus == PostStatus.AVAILABLE

        _uiState.value = PostDetailUiState(
            post = loadedPost,
            currentUser = currentUser,
            isOwner = isOwner,
            isFavorite = isFav,
            myRequest = myRequest,
            canSendRequest = canSend
        )
    }

    private var favoriteWriteInProgress = false

    fun toggleFavoriteConfirmed(postId: String, onComplete: (Boolean?, String?) -> Unit) {
        if (favoriteWriteInProgress) { onComplete(null, "Đang lưu yêu thích"); return }
        val uid = sessionRepository.getCurrentUser()?.userId
        if (uid == null) { onComplete(null, "Vui lòng đăng nhập lại"); return }
        val target = !(_uiState.value?.isFavorite ?: postRepository.isFavorite(uid, postId))
        favoriteWriteInProgress = true
        postRepository.setFavoriteConfirmed(uid, postId, target) { ok, error ->
            favoriteWriteInProgress = false
            if (ok) _uiState.postValue(_uiState.value?.copy(isFavorite = target))
            onComplete(if (ok) target else null, error)
        }
    }

    fun sendRequest(postId: String, message: String): Boolean {
        if (FirebaseAuthService.isAvailable()) return false
        val currentUser = sessionRepository.getCurrentUser() ?: return false
        val request = requestRepository.sendRequest(postId, currentUser.userId, message)
        loadPost(postId)
        return request != null
    }

    fun sendRequestConfirmed(
        postId: String,
        message: String,
        contactConsent: Boolean,
        onComplete: (Boolean, String?) -> Unit
    ) {
        val currentUser = sessionRepository.getCurrentUser()
        if (currentUser == null) {
            onComplete(false, "Vui lòng đăng nhập lại")
            return
        }
        requestRepository.sendRequestConfirmed(postId, currentUser.userId, message, contactConsent) { sent, error ->
            if (sent) loadPost(postId)
            onComplete(sent, error)
        }
    }

    fun getAuthorizedContact(requestId: String): ContactInfo? {
        val currentUser = sessionRepository.getCurrentUser() ?: return null
        return requestRepository.getAuthorizedContact(requestId, actingUserId = currentUser.userId)
    }

    fun cancelRequestConfirmed(postId: String, requestId: String,
                               onComplete: (Boolean, String?) -> Unit) {
        val uid = sessionRepository.getCurrentUser()?.userId
        if (uid == null) {
            onComplete(false, "Vui lòng đăng nhập lại")
            return
        }
        requestRepository.cancelRequestConfirmed(requestId, uid) { ok, error ->
            if (ok) loadPost(postId)
            onComplete(ok, error)
        }
    }

    fun cancelRequest(postId: String, requestId: String): Boolean {
        val currentUser = sessionRepository.getCurrentUser() ?: return false
        val cancelled = requestRepository.cancelRequest(requestId, actingUserId = currentUser.userId)
        loadPost(postId)
        return cancelled
    }
}
