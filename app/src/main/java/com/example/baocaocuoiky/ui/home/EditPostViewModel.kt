package com.example.baocaocuoiky.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostType
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.SessionRepository
import com.example.baocaocuoiky.data.remote.FirebaseSyncManager
import com.example.baocaocuoiky.BuildConfig

sealed class EditPostLoadState {
    object Loading : EditPostLoadState()
    data class Loaded(val post: Post) : EditPostLoadState()
    object NotFound : EditPostLoadState()
    object Unauthorized : EditPostLoadState()
}

sealed class EditPostSaveResult {
    object Success : EditPostSaveResult()
    data class ValidationError(val field: String, val message: String) : EditPostSaveResult()
    data class Failure(val message: String) : EditPostSaveResult()
}

class EditPostViewModel(application: Application) : AndroidViewModel(application) {

    private val postRepository: PostRepository = PostRepository()
    private val sessionRepository: SessionRepository = SessionRepository(application)
    val syncVersion: LiveData<Long> = postRepository.syncVersion

    private val _loadState = MutableLiveData<EditPostLoadState>()
    val loadState: LiveData<EditPostLoadState> = _loadState

    private val _saveResult = MutableLiveData<EditPostSaveResult>()
    val saveResult: LiveData<EditPostSaveResult> = _saveResult

    private val _isSaving = MutableLiveData(false)
    val isSaving: LiveData<Boolean> = _isSaving
    private var saveInFlight = false

    fun loadPost(postId: String) {
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase" &&
            !FirebaseSyncManager.postsReady && FirebaseSyncManager.postsLoadError == null) {
            _loadState.value = EditPostLoadState.Loading
            return
        }
        val loaded = postRepository.getPostById(postId)
        if (loaded == null) {
            _loadState.value = EditPostLoadState.NotFound
            return
        }
        val uid = sessionRepository.getCurrentUser()?.userId
        if (uid == null || loaded.ownerId != uid) {
            _loadState.value = EditPostLoadState.Unauthorized
            return
        }
        _loadState.value = EditPostLoadState.Loaded(loaded)
    }

    fun updatePost(
        postId: String,
        title: String,
        description: String,
        location: String,
        categoryId: String,
        conditionPercent: Int,
        postType: String,
        exchangeNote: String,
        imageUrl: String
    ) {
        if (saveInFlight) return
        val uid = sessionRepository.getCurrentUser()?.userId
        if (uid == null) {
            _saveResult.value = EditPostSaveResult.Failure("Vui lòng đăng nhập lại")
            return
        }

        val cleanTitle = title.trim()
        val cleanDesc = description.trim()
        val cleanLocation = location.trim()
        val cleanExchangeNote = if (postType == PostType.EXCHANGE) exchangeNote.trim() else ""

        if (cleanTitle.length < 3) {
            _saveResult.value = EditPostSaveResult.ValidationError("title", "Tiêu đề tối thiểu 3 ký tự")
            return
        }
        if (cleanDesc.length < 5) {
            _saveResult.value = EditPostSaveResult.ValidationError("description", "Mô tả tối thiểu 5 ký tự")
            return
        }
        if (cleanLocation.isBlank()) {
            _saveResult.value = EditPostSaveResult.ValidationError("location", "Vui lòng nhập địa điểm")
            return
        }
        if (postType == PostType.EXCHANGE && cleanExchangeNote.isBlank()) {
            _saveResult.value = EditPostSaveResult.ValidationError("exchangeNote", "Nhập món đồ muốn trao đổi")
            return
        }

        val oldPost = postRepository.getPostById(postId)
        if (oldPost == null) {
            _saveResult.value = EditPostSaveResult.Failure("Không tìm thấy bài đăng")
            return
        }
        if (oldPost.ownerId != uid) {
            _saveResult.value = EditPostSaveResult.Failure("Không có quyền chỉnh sửa bài đăng này")
            return
        }

        val normalizedCategory = postRepository.normalizeCategoryId(categoryId) ?: oldPost.categoryId
        val categoryName = postRepository.getAllCategories()
            .firstOrNull { it.id == normalizedCategory }
            ?.name ?: oldPost.categoryName

        val cleanImageUrl = imageUrl.trim()
        val updatedImages = if (cleanImageUrl.isNotBlank()) {
            val remaining = oldPost.imageUrls.filter {
                it.isNotBlank() && it != oldPost.imageUrl && it != cleanImageUrl
            }
            (listOf(cleanImageUrl) + remaining).take(3)
        } else {
            oldPost.imageUrls
        }

        val updatedPost = oldPost.copy(
            title = cleanTitle,
            description = cleanDesc,
            categoryId = normalizedCategory,
            categoryName = categoryName,
            pickupLocation = cleanLocation,
            conditionPercent = conditionPercent.coerceIn(0, 100),
            postType = postType,
            exchangeNote = cleanExchangeNote,
            imageUrl = cleanImageUrl,
            imageUrls = updatedImages
        )

        saveInFlight = true
        _isSaving.value = true
        fun finishSave(result: EditPostSaveResult) {
            saveInFlight = false
            _isSaving.value = false
            _saveResult.value = result
        }

        // Storage upload must finish before Firestore receives the new image URLs.
        postRepository.uploadPostImages(uid, postId, updatedImages) { urls, uploadError ->
            if (uploadError != null) {
                finishSave(EditPostSaveResult.Failure(uploadError))
                return@uploadPostImages
            }
            val finalPost = updatedPost.copy(
                imageUrls = urls,
                imageUrl = urls.firstOrNull().orEmpty()
            )
            postRepository.updatePostConfirmed(finalPost, uid) { success, error ->
                if (success) {
                    // Existing requests keep postImageUrl snapshots. Never delete
                    // previously published images without a reference-aware cleanup.
                    finishSave(EditPostSaveResult.Success)
                } else {
                    postRepository.cleanupNewUploadImages(uid, postId,
                        urls.filterNot { it in updatedImages })
                    finishSave(EditPostSaveResult.Failure(error ?: "Không lưu được bài đăng"))
                }
            }
        }
    }
}
