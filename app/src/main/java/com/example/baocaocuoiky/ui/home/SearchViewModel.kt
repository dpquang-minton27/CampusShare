package com.example.baocaocuoiky.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import com.example.baocaocuoiky.data.repository.PostRepository
import java.text.Normalizer
import java.util.Locale

data class SearchFilters(
    val keyword: String = "",
    val categoryId: String? = null,
    val postType: String? = null,
    val minCondition: Int = 0,
    val completedOnly: Boolean = false
) {
    val activeFilterCount: Int
        get() = (if (categoryId != null) 1 else 0) +
            (if (postType != null) 1 else 0) +
            (if (minCondition > 0) 1 else 0) +
            (if (completedOnly) 1 else 0)
}

data class SearchUiState(
    val filters: SearchFilters = SearchFilters(),
    val posts: List<Post> = emptyList()
)

class SearchViewModel(
    private val postRepository: PostRepository = PostRepository()
) : ViewModel() {

    private val _uiState = MutableLiveData(
        SearchUiState(
            filters = SearchFilters(),
            posts = filterPosts(SearchFilters())
        )
    )
    val uiState: LiveData<SearchUiState> = _uiState

    val syncVersion: LiveData<Long> = postRepository.syncVersion

    fun currentFilters(): SearchFilters = _uiState.value?.filters ?: SearchFilters()

    fun updateFilters(transform: (SearchFilters) -> SearchFilters) {
        val next = transform(currentFilters())
        applySearch(next)
    }

    fun search(filters: SearchFilters) {
        applySearch(filters)
    }

    fun refresh() {
        applySearch(currentFilters())
    }

    private fun applySearch(filters: SearchFilters) {
        val clampedCondition = filters.minCondition.coerceIn(0, 100)
        val normalizedFilters = filters.copy(minCondition = clampedCondition)
        val results = filterPosts(normalizedFilters)

        _uiState.value = SearchUiState(
            filters = normalizedFilters,
            posts = results
        )
    }

    internal fun filterPosts(filters: SearchFilters): List<Post> {
        val cleanQuery = normalizeText(filters.keyword)
        val targetCategory = postRepository.normalizeCategoryId(filters.categoryId)
        val clampedCondition = filters.minCondition.coerceIn(0, 100)

        return postRepository.getAllPosts()
            .filter { post ->
                if (filters.completedOnly) {
                    post.postStatus == PostStatus.TAKEN || post.postStatus == PostStatus.EXCHANGED
                } else {
                    post.postStatus == PostStatus.AVAILABLE
                }
            }
            .filter { post ->
                targetCategory == null ||
                    postRepository.normalizeCategoryId(post.categoryId) == targetCategory
            }
            .filter { post ->
                filters.postType == null || post.postType == filters.postType
            }
            .filter { post ->
                post.conditionPercent >= clampedCondition
            }
            .filter { post ->
                cleanQuery.isEmpty() ||
                    normalizeText(post.title).contains(cleanQuery) ||
                    normalizeText(post.description).contains(cleanQuery)
            }
            .sortedByDescending { it.createdAt }
    }

    private fun normalizeText(input: String): String {
        return Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
            .lowercase(Locale.ROOT)
    }
}
