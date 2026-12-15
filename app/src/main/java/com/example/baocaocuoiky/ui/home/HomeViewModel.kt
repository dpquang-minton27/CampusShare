package com.example.baocaocuoiky.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import java.text.Normalizer
import java.util.Locale

class HomeViewModel(
    private val postRepository: PostRepository = PostRepository()
) : ViewModel() {
    
    private val _posts = MutableLiveData<List<Post>>()
    val posts: LiveData<List<Post>> = _posts
    
    private val _selectedCategoryId = MutableLiveData<String?>(null)
    val selectedCategoryId: LiveData<String?> = _selectedCategoryId
    
    private val _searchQuery = MutableLiveData<String>("")
    val searchQuery: LiveData<String> = _searchQuery

    val syncVersion: LiveData<Long> = postRepository.syncVersion
    
    fun selectCategory(categoryId: String?) {
        _selectedCategoryId.value = categoryId
        loadPosts()
    }
    
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        loadPosts()
    }
    
    fun loadPosts() {
        val categoryFilter = postRepository.normalizeCategoryId(_selectedCategoryId.value)
        val query = normalizeText(_searchQuery.value.orEmpty())
        
        val filtered = postRepository.getAllPosts()
            .filter { it.postStatus == PostStatus.AVAILABLE }
            .filter {
                categoryFilter == null ||
                    postRepository.normalizeCategoryId(it.categoryId) == categoryFilter
            }
            .filter {
                query.isEmpty() ||
                    normalizeText(it.title).contains(query) ||
                    normalizeText(it.description).contains(query)
            }
            .sortedByDescending { it.createdAt }
        
        _posts.value = filtered
    }
    
    private fun normalizeText(input: String): String {
        return Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
            .lowercase(Locale.ROOT)
    }
}
