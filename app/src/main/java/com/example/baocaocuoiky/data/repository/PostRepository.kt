package com.example.baocaocuoiky.data.repository

import androidx.lifecycle.LiveData
import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.local.LocalMediaStore
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus

class PostRepository {

    val syncVersion: LiveData<Long> = AppDataStore.changeVersion

    fun getAllPosts(): List<Post> = AppDataStore.posts.toList()

    fun getPostById(postId: String): Post? = AppDataStore.posts.firstOrNull { it.postId == postId }

    fun getPostsByStatus(status: String): List<Post> = AppDataStore.posts.filter { it.postStatus == status }

    fun getPostsByOwner(ownerId: String): List<Post> = AppDataStore.posts.filter { it.ownerId == ownerId }

    fun createPost(post: Post) {
        AppDataStore.posts.add(0, post)
        AppDataStore.persist()
    }

    fun createPostAndAwardPoints(post: Post, actingUserId: String): Int? =
        AppDataStore.createPostAndAwardPoints(post, actingUserId)

    fun updatePost(post: Post, actingUserId: String): Boolean {
        if (actingUserId.isBlank() || AppDataStore.isUserLocked(actingUserId)) return false
        val index = AppDataStore.posts.indexOfFirst { it.postId == post.postId }
        if (index == -1) return false
        val oldPost = AppDataStore.posts[index]
        if (oldPost.ownerId != actingUserId) return false
        if (oldPost.postStatus == PostStatus.TAKEN || oldPost.postStatus == PostStatus.EXCHANGED) return false

        val normalizedCategoryId = AppDataStore.normalizeCategoryId(post.categoryId) ?: oldPost.categoryId
        val categoryItem = AppDataStore.categories.firstOrNull { it.id == normalizedCategoryId }
        val cleanImages = post.imageUrls.filter { it.isNotBlank() }.take(3)
        val coverImage = post.imageUrl.ifBlank { cleanImages.firstOrNull() ?: oldPost.imageUrl }
        val updated = oldPost.copy(
            title = post.title.trim(),
            description = post.description.trim(),
            categoryId = normalizedCategoryId,
            categoryName = post.categoryName.ifBlank { categoryItem?.name ?: oldPost.categoryName },
            conditionPercent = post.conditionPercent.coerceIn(0, 100),
            pickupLocation = post.pickupLocation.trim(),
            imageUrl = coverImage,
            imageUrls = if (cleanImages.isNotEmpty()) cleanImages else listOfNotNull(coverImage.ifBlank { null }),
            postType = post.postType,
            exchangeNote = post.exchangeNote.trim()
        )
        AppDataStore.posts[index] = updated
        AppDataStore.persist()
        return true
    }

    fun uploadPostImages(
        postId: String,
        rawUris: List<String>,
        onComplete: (Result<List<String>>) -> Unit
    ) {
        LocalMediaStore.persistPostImages(postId, rawUris, onComplete)
    }

    fun deletePost(postId: String, actingUserId: String): Boolean =
        AppDataStore.deletePostByOwner(postId, actingUserId)

    fun hidePost(postId: String, actingUserId: String): Boolean =
        AppDataStore.hidePostByOwner(postId, actingUserId)

    fun restorePost(postId: String, actingUserId: String): Boolean =
        AppDataStore.restorePostByOwner(postId, actingUserId)

    fun toggleFavorite(userId: String, postId: String): Boolean =
        AppDataStore.toggleFavorite(userId, postId)

    fun addFavorite(userId: String, postId: String) = AppDataStore.addFavorite(userId, postId)

    fun removeFavorite(userId: String, postId: String) = AppDataStore.removeFavorite(userId, postId)

    fun isFavorite(userId: String, postId: String): Boolean = AppDataStore.isFavorite(userId, postId)

    fun getFavoritePosts(userId: String): List<Post> {
        val favIds = AppDataStore.getFavoritePostIds(userId)
        return AppDataStore.posts.filter { favIds.contains(it.postId) }
    }

    fun normalizeCategoryId(categoryId: String?): String? = AppDataStore.normalizeCategoryId(categoryId)

    fun adminToggleHidePost(postId: String, actingAdminId: String): Post? =
        AppDataStore.adminToggleHidePost(postId, actingAdminId)

    fun adminApprovePost(postId: String, actingAdminId: String): Boolean =
        AppDataStore.adminApprovePost(postId, actingAdminId)

    fun adminDeletePost(postId: String, actingAdminId: String): Boolean =
        AppDataStore.adminDeletePost(postId, actingAdminId)

    fun getAllCategories(): List<com.example.baocaocuoiky.data.local.CategoryItem> =
        AppDataStore.categories.toList()
}
