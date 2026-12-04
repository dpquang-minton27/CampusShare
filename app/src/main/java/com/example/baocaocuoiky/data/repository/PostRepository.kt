package com.example.baocaocuoiky.data.repository

import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus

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
    
    fun updatePost(post: Post): Boolean {
        val index = AppDataStore.posts.indexOfFirst { it.postId == post.postId }
        return if (index != -1) {
            AppDataStore.posts[index] = post
            true
        } else false
    }
    
    fun deletePost(postId: String) {
        AppDataStore.adminDeletePost(postId)
    }
    
    fun toggleFavorite(postId: String): Boolean {
        return AppDataStore.toggleFavorite(postId)
    }
    
    fun isFavorite(postId: String): Boolean {
        return AppDataStore.favoritePostIds.contains(postId)
    }
    
    fun getFavoritePosts(): List<Post> {
        return AppDataStore.posts.filter { 
            AppDataStore.favoritePostIds.contains(it.postId) 
        }
    }
    
    fun adminToggleHidePost(postId: String): Post? {
        return AppDataStore.adminToggleHidePost(postId)
    }
    
    fun adminApprovePost(postId: String) {
        AppDataStore.adminApprovePost(postId)
    }
    
    fun getAllCategories(): List<com.example.baocaocuoiky.data.local.CategoryItem> {
        return AppDataStore.categories.toList()
    }
}
