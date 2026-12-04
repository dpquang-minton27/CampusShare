package com.example.baocaocuoiky.ui.admin

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import com.example.baocaocuoiky.data.model.User

data class AdminStats(
    val totalPosts: Int,
    val pendingPosts: Int,
    val totalStudents: Int,
    val completedPosts: Int
)

class AdminViewModel(
    private val postRepository: PostRepository = PostRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {
    
    private val _posts = MutableLiveData<List<Post>>()
    val posts: LiveData<List<Post>> = _posts
    
    private val _users = MutableLiveData<List<User>>()
    val users: LiveData<List<User>> = _users
    
    private val _stats = MutableLiveData<AdminStats>()
    val stats: LiveData<AdminStats> = _stats
    
    fun loadPosts() {
        _posts.value = postRepository.getAllPosts()
        updateStats()
    }
    
    fun loadUsers() {
        val allUsers = userRepository.getAllUsers().filter { it.role != "ADMIN" }
        _users.value = allUsers
        updateStats()
    }
    
    fun filterPosts(subFilter: Int, query: String) {
        val allPosts = postRepository.getAllPosts()
        val filtered = when (subFilter) {
            0 -> allPosts.filter { it.postStatus == PostStatus.PENDING }
            1 -> allPosts
            else -> allPosts.filter { it.postStatus == PostStatus.AVAILABLE }
        }
        
        val searched = if (query.isBlank()) {
            filtered
        } else {
            filtered.filter {
                it.title.lowercase().contains(query.lowercase()) ||
                    it.ownerName.lowercase().contains(query.lowercase())
            }
        }
        
        _posts.value = searched
    }
    
    fun filterUsers(subFilter: Int, query: String) {
        val allUsers = userRepository.getAllUsers().filter { it.role != "ADMIN" }
        val filtered = when (subFilter) {
            0 -> allUsers
            1 -> allUsers.filter { !it.isLocked }
            else -> allUsers.filter { it.isLocked }
        }
        
        val searched = if (query.isBlank()) {
            filtered
        } else {
            filtered.filter {
                it.fullName.lowercase().contains(query.lowercase()) ||
                    it.studentId.lowercase().contains(query.lowercase()) ||
                    it.className.lowercase().contains(query.lowercase())
            }
        }
        
        _users.value = searched
    }
    
    fun approvePost(postId: String) {
        postRepository.adminApprovePost(postId)
        loadPosts()
    }
    
    fun deletePost(postId: String) {
        postRepository.deletePost(postId)
        loadPosts()
    }
    
    fun toggleLockUser(userId: String): Boolean {
        val user = userRepository.getUserById(userId) ?: return false
        val updated = user.copy(isLocked = !user.isLocked)
        userRepository.updateUser(updated)
        loadUsers()
        return updated.isLocked
    }
    
    private fun updateStats() {
        val allPosts = postRepository.getAllPosts()
        val students = userRepository.getAllUsers().filter { it.role != "ADMIN" }
        
        _stats.value = AdminStats(
            totalPosts = allPosts.size,
            pendingPosts = allPosts.count { it.postStatus == PostStatus.PENDING },
            totalStudents = students.size,
            completedPosts = allPosts.count { 
                it.postStatus == PostStatus.TAKEN || it.postStatus == PostStatus.EXCHANGED 
            }
        )
    }
}
