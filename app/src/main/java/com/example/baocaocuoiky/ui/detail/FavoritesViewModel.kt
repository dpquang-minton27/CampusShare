package com.example.baocaocuoiky.ui.detail

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.model.Post

class FavoritesViewModel(
    private val postRepository: PostRepository = PostRepository()
) : ViewModel() {
    
    private val _favoritePosts = MutableLiveData<List<Post>>()
    val favoritePosts: LiveData<List<Post>> = _favoritePosts
    
    fun loadFavorites() {
        val posts = postRepository.getFavoritePosts()
        _favoritePosts.value = posts
    }
    
    fun removeFavorite(postId: String) {
        postRepository.toggleFavorite(postId)
        loadFavorites()
    }
}
