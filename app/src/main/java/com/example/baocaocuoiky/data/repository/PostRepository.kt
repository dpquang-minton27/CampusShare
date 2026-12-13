package com.example.baocaocuoiky.data.repository

import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.model.Post

class PostRepository {
    
    fun getAllPosts(): List<Post> {
        return AppDataStore.posts.toList()
    }
    
    fun getPostById(postId: String): Post? {
        return AppDataStore.posts.firstOrNull { it.postId == postId }
    }
    
    fun getPostsByStatus(status: String): List<Post> {
        return AppDataStore.posts.filter { it.postStatus == status }
    }
    
    fun getPostsByOwner(ownerId: String): List<Post> {
        return AppDataStore.posts.filter { it.ownerId == ownerId }
    }
    
    fun createPost(post: Post) {
        AppDataStore.posts.add(0, post)
    }

    fun createPostAndAwardPoints(post: Post, actingUserId: String): Int? {
        return AppDataStore.createPostAndAwardPoints(post, actingUserId)
    }

    fun updatePost(post: Post, actingUserId: String): Boolean {
        if (actingUserId.isBlank()) return false
        val index = AppDataStore.posts.indexOfFirst { it.postId == post.postId }
        if (index == -1) return false
        val oldPost = AppDataStore.posts[index]
        if (oldPost.ownerId != actingUserId) return false
        val normalizedCategoryId = AppDataStore.normalizeCategoryId(post.categoryId) ?: oldPost.categoryId
        val categoryItem = AppDataStore.categories.firstOrNull { it.id == normalizedCategoryId }
        AppDataStore.posts[index] = post.copy(
            categoryId = normalizedCategoryId,
            categoryName = post.categoryName.ifBlank { categoryItem?.name ?: oldPost.categoryName }
        )
        return true
    }

    fun deletePost(postId: String, actingUserId: String): Boolean {
        if (actingUserId.isBlank()) return false
        val existing = getPostById(postId) ?: return false
        if (existing.ownerId != actingUserId) return false
        AppDataStore.adminDeletePost(postId)
        return true
    }

    fun toggleFavorite(userId: String, postId: String): Boolean {
        return AppDataStore.toggleFavorite(userId, postId)
    }

    fun addFavorite(userId: String, postId: String) {
        AppDataStore.addFavorite(userId, postId)
    }

    fun removeFavorite(userId: String, postId: String) {
        AppDataStore.removeFavorite(userId, postId)
    }

    fun isFavorite(userId: String, postId: String): Boolean {
        return AppDataStore.isFavorite(userId, postId)
    }

    fun getFavoritePosts(userId: String): List<Post> {
        val favIds = AppDataStore.getFavoritePostIds(userId)
        return AppDataStore.posts.filter { favIds.contains(it.postId) }
    }

    fun normalizeCategoryId(categoryId: String?): String? {
        return AppDataStore.normalizeCategoryId(categoryId)
    }
    
    fun adminToggleHidePost(postId: String): Post? {
        return AppDataStore.adminToggleHidePost(postId)
    }
    
    fun adminApprovePost(postId: String) {
        AppDataStore.adminApprovePost(postId)
    }
    
    fun adminDeletePost(postId: String) {
        AppDataStore.adminDeletePost(postId)
    }
    
    fun getAllCategories(): List<com.example.baocaocuoiky.data.local.CategoryItem> {
        return AppDataStore.categories.toList()
    }
}
