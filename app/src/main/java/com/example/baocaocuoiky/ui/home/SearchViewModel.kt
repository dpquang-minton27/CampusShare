package com.example.baocaocuoiky.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import java.text.Normalizer
import java.util.Locale

class SearchViewModel(
    private val postRepository: PostRepository = PostRepository()
) : ViewModel() {
    
    private val _posts = MutableLiveData<List<Post>>()
    val posts: LiveData<List<Post>> = _posts
    
    private var keyword: String = ""
    private var selectedCategory: String? = null
    private var showCompleted: Boolean = false
    
    fun search(keyword: String, categoryId: String?, includeCompleted: Boolean) {
        this.keyword = keyword
        this.selectedCategory = categoryId
        this.showCompleted = includeCompleted
        
        val cleanQuery = normalizeText(keyword)
        val results = postRepository.getAllPosts()
            .filter { post ->
                if (showCompleted) {
                    true
                } else {
                    post.postStatus == PostStatus.AVAILABLE
                }
            }
            .filter { post ->
                selectedCategory == null || post.categoryId == selectedCategory
            }
            .filter { post ->
                cleanQuery.isEmpty() ||
                    normalizeText(post.title).contains(cleanQuery) ||
                    normalizeText(post.description).contains(cleanQuery)
            }
            .sortedByDescending { it.createdAt }
        
        _posts.value = results
    }
    
    private fun normalizeText(input: String): String {
        return Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
            .lowercase(Locale.ROOT)
    }
}
