package com.example.baocaocuoiky.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import com.example.baocaocuoiky.data.model.PostType
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.SessionRepository
import java.util.UUID

sealed class CreatePostResult {
    data class Success(val greenPoints: Int) : CreatePostResult()
    data class ValidationError(val field: String, val message: String) : CreatePostResult()
    data class Error(val message: String) : CreatePostResult()
}

class CreatePostViewModel(application: Application) : AndroidViewModel(application) {

    private val postRepository: PostRepository = PostRepository()
    private val sessionRepository: SessionRepository = SessionRepository(application)

    private val _createResult = MutableLiveData<CreatePostResult>()
    val createResult: LiveData<CreatePostResult> = _createResult
    private val _isSubmitting = MutableLiveData(false)
    val isSubmitting: LiveData<Boolean> = _isSubmitting
    private var inFlight = false
    private var draftPostId: String? = null

    private val _editingPost = MutableLiveData<Post?>()
    val editingPost: LiveData<Post?> = _editingPost

    fun loadPost(postId: String?) {
        if (postId != null) {
            _editingPost.value = postRepository.getPostById(postId)
        }
    }

    fun createOrUpdatePost(
        editingPostId: String?,
        title: String,
        location: String,
        description: String,
        categoryId: String,
        categoryName: String,
        postType: String,
        exchangeNote: String,
        conditionValue: Int,
        imageUrls: List<String>
    ) {
        if (inFlight) return
        val currentUser = sessionRepository.getCurrentUser()
        if (currentUser == null) {
            _createResult.value = CreatePostResult.Error("Vui lòng đăng nhập để đăng tin.")
            return
        }

        val validation = PostInputValidator.validate(
            title,
            description,
            currentUser.phone
        )

        if (validation != null) {
            _createResult.value = CreatePostResult.ValidationError(
                validation.first,
                validation.second
            )
            return
        }

        if (location.trim().isBlank()) {
            _createResult.value = CreatePostResult.ValidationError(
                "location",
                "Nhập địa điểm giao nhận!"
            )
            return
        }
        if (postType == PostType.EXCHANGE && exchangeNote.trim().isBlank()) {
            _createResult.value = CreatePostResult.ValidationError("exchangeNote", "Hãy nhập món đồ bạn muốn đổi!")
            return
        }

        val normalizedCategory = postRepository.normalizeCategoryId(categoryId) ?: "books"
        val finalImages = imageUrls.take(3).ifEmpty {
            listOf("https://images.unsplash.com/photo-1516979187457-637abb4f9353?w=600")
        }
        val targetPostId = editingPostId ?: (draftPostId ?: "p_${UUID.randomUUID()}".also {
            draftPostId = it
        })
        inFlight = true
        _isSubmitting.value = true
        fun finishSubmission(result: CreatePostResult) {
            inFlight = false
            _isSubmitting.postValue(false)
            if (result is CreatePostResult.Success && editingPostId == null) draftPostId = null
            _createResult.postValue(result)
        }

        // Nếu Firebase Storage đang hoạt động, tải ảnh lên Cloud Storage trước; không lưu URI local nếu upload lỗi
        postRepository.uploadPostImages(currentUser.userId, targetPostId, finalImages) { uploadedImages, uploadError ->
            if (uploadError != null) {
                finishSubmission(CreatePostResult.Error(uploadError))
                return@uploadPostImages
            }
            val coverImage = uploadedImages.firstOrNull() ?: finalImages.first()
            if (editingPostId == null) {
                val newPost = Post(
                    postId = targetPostId,
                    ownerId = currentUser.userId,
                    ownerName = currentUser.fullName,
                    ownerClass = currentUser.className,
                    ownerPhone = currentUser.phone.trim(),
                    categoryId = normalizedCategory,
                    categoryName = categoryName,
                    title = title.trim(),
                    description = description.trim(),
                    conditionPercent = conditionValue,
                    pickupLocation = location.trim(),
                    imageUrl = coverImage,
                    imageUrls = uploadedImages,
                    postType = postType,
                    postStatus = PostStatus.PENDING,
                    exchangeNote = exchangeNote.trim()
                )
                postRepository.createPostAndAwardPointsConfirmed(
                    newPost,
                    currentUser.userId
                ) { newPoints, error ->
                    if (newPoints != null) {
                        finishSubmission(CreatePostResult.Success(newPoints))
                    } else {
                        postRepository.cleanupNewUploadImages(currentUser.userId, targetPostId,
                            uploadedImages.filterNot { it in finalImages })
                        finishSubmission(CreatePostResult.Error(
                            error ?: "Không thể tạo bài trên Firestore. Vui lòng thử lại."
                        ))
                    }
                }
            } else {
                val existing = postRepository.getPostById(editingPostId)
                if (existing == null) {
                    postRepository.cleanupNewUploadImages(currentUser.userId, targetPostId,
                        uploadedImages.filterNot { it in finalImages })
                    finishSubmission(CreatePostResult.Error("Không tìm thấy bài đăng để cập nhật."))
                    return@uploadPostImages
                }
                val updated = existing.copy(
                    categoryId = normalizedCategory,
                    categoryName = categoryName,
                    title = title.trim(),
                    description = description.trim(),
                    conditionPercent = conditionValue,
                    pickupLocation = location.trim(),
                    imageUrl = coverImage,
                    imageUrls = uploadedImages,
                    postType = postType,
                    exchangeNote = exchangeNote.trim()
                )
                postRepository.updatePostConfirmed(updated, currentUser.userId) { saved, error ->
                    if (saved) {
                        // Prior request snapshots can still reference old post images.
                        // Keep old Storage objects until a reference-aware cleanup exists.
                        finishSubmission(CreatePostResult.Success(currentUser.greenPoints))
                    } else {
                        postRepository.cleanupNewUploadImages(currentUser.userId, targetPostId,
                            uploadedImages.filterNot { it in finalImages })
                        finishSubmission(CreatePostResult.Error(
                            error ?: "Không thể cập nhật bài đăng trên Firestore."
                        ))
                    }
                }
            }
        }
    }
}
