package com.example.baocaocuoiky.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import com.example.baocaocuoiky.data.model.PostType
import com.example.baocaocuoiky.data.model.User
import java.util.UUID

sealed class CreatePostResult {
    data class Success(val greenPoints: Int) : CreatePostResult()
    data class ValidationError(val field: String, val message: String) : CreatePostResult()
}

class CreatePostViewModel(
    private val postRepository: PostRepository = PostRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {
    
    private val _createResult = MutableLiveData<CreatePostResult>()
    val createResult: LiveData<CreatePostResult> = _createResult
    
    private val _editingPost = MutableLiveData<Post?>()
    val editingPost: LiveData<Post?> = _editingPost
    
    fun loadPost(postId: String?) {
        if (postId != null) {
            _editingPost.value = postRepository.getPostById(postId)
        }
    }
    
    fun createOrUpdatePost(
        currentUser: User,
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
        // Validation
        if (title.trim().length < 3) {
            _createResult.value = CreatePostResult.ValidationError("title", "Tên món đồ phải từ 3 ký tự!")
            return
        }
        if (location.trim().isBlank()) {
            _createResult.value = CreatePostResult.ValidationError("location", "Nhập địa điểm giao nhận!")
            return
        }
        if (description.trim().length < 5) {
            _createResult.value = CreatePostResult.ValidationError("description", "Mô tả tối thiểu 5 ký tự!")
            return
        }
        if (postType == PostType.EXCHANGE && exchangeNote.trim().isBlank()) {
            _createResult.value = CreatePostResult.ValidationError("exchangeNote", "Hãy nhập món đồ bạn muốn đổi!")
            return
        }
        
        val finalImages = imageUrls.take(3).ifEmpty { 
            listOf("https://images.unsplash.com/photo-1516979187457-637abb4f9353?w=600") 
        }
        val coverImage = finalImages.first()
        
        if (editingPostId == null) {
            // Create new post
            val newPost = Post(
                postId = "p_${UUID.randomUUID().toString().take(6)}",
                ownerId = currentUser.userId,
                ownerName = currentUser.fullName,
                ownerClass = currentUser.className,
                ownerPhone = currentUser.phone,
                categoryId = categoryId,
                categoryName = categoryName,
                title = title.trim(),
                description = description.trim(),
                conditionPercent = conditionValue,
                pickupLocation = location.trim(),
                imageUrl = coverImage,
                imageUrls = finalImages,
                postType = postType,
                postStatus = PostStatus.AVAILABLE,
                exchangeNote = exchangeNote.trim()
            )
            postRepository.createPost(newPost)
            
            // Cộng điểm
            val updatedUser = currentUser.copy(greenPoints = currentUser.greenPoints + 10)
            userRepository.updateUser(updatedUser)
            
            _createResult.value = CreatePostResult.Success(updatedUser.greenPoints)
        } else {
            // Update existing post
            val existing = postRepository.getPostById(editingPostId)
            if (existing != null) {
                val updated = existing.copy(
                    categoryId = categoryId,
                    categoryName = categoryName,
                    title = title.trim(),
                    description = description.trim(),
                    conditionPercent = conditionValue,
                    pickupLocation = location.trim(),
                    imageUrl = coverImage,
                    imageUrls = finalImages,
                    postType = postType,
                    exchangeNote = exchangeNote.trim()
                )
                postRepository.updatePost(updated)
                _createResult.value = CreatePostResult.Success(currentUser.greenPoints)
            }
        }
    }
}
