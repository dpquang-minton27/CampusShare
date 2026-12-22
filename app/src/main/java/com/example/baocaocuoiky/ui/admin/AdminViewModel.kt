package com.example.baocaocuoiky.ui.admin

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.SessionRepository
import com.example.baocaocuoiky.data.repository.UserRepository

data class AdminStats(
    val totalPosts: Int,
    val pendingPosts: Int,
    val totalStudents: Int,
    val completedPosts: Int
)

data class AdminPostRow(
    val post: Post,
    val ownerStudentId: String?
)

class AdminViewModel(application: Application) : AndroidViewModel(application) {

    private val postRepository: PostRepository = PostRepository()
    private val userRepository: UserRepository = UserRepository()
    private val sessionRepository: SessionRepository = SessionRepository(application)

    private val _posts = MutableLiveData<List<AdminPostRow>>()
    val posts: LiveData<List<AdminPostRow>> = _posts

    private val _users = MutableLiveData<List<User>>()
    val users: LiveData<List<User>> = _users

    private val _stats = MutableLiveData<AdminStats>()
    val stats: LiveData<AdminStats> = _stats

    val syncVersion: LiveData<Long> = postRepository.syncVersion

    fun loadPosts() {
        _posts.value = mapToRows(postRepository.getAllPosts())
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

        val rows = mapToRows(filtered)
        val cleanQuery = query.trim().lowercase()
        val searched = if (cleanQuery.isBlank()) {
            rows
        } else {
            rows.filter { row ->
                row.post.title.lowercase().contains(cleanQuery) ||
                    row.post.ownerName.lowercase().contains(cleanQuery) ||
                    row.ownerStudentId.orEmpty().lowercase().contains(cleanQuery)
            }
        }

        _posts.value = searched
        updateStats()
    }

    fun filterUsers(subFilter: Int, query: String) {
        val allUsers = userRepository.getAllUsers().filter { it.role != "ADMIN" }
        val filtered = when (subFilter) {
            0 -> allUsers
            1 -> allUsers.filter { !it.isLocked }
            else -> allUsers.filter { it.isLocked }
        }

        val cleanQuery = query.trim().lowercase()
        val searched = if (cleanQuery.isBlank()) {
            filtered
        } else {
            filtered.filter {
                it.fullName.lowercase().contains(cleanQuery) ||
                    it.studentId.lowercase().contains(cleanQuery) ||
                    it.className.lowercase().contains(cleanQuery)
            }
        }

        _users.value = searched
        updateStats()
    }

    fun approvePost(postId: String): Boolean {
        val adminId = sessionRepository.getCurrentUser()?.userId ?: return false
        val ok = postRepository.adminApprovePost(postId, actingAdminId = adminId)
        if (ok) loadPosts()
        return ok
    }

    fun deletePost(postId: String): Boolean {
        val adminId = sessionRepository.getCurrentUser()?.userId ?: return false
        val ok = postRepository.adminDeletePost(postId, actingAdminId = adminId)
        if (ok) loadPosts()
        return ok
    }

    fun toggleLockUser(userId: String): Boolean? {
        val adminId = sessionRepository.getCurrentUser()?.userId ?: return null
        val lockedNow = userRepository.toggleLockUser(userId, actingAdminId = adminId)
        if (lockedNow != null) loadUsers()
        return lockedNow
    }

    fun approvePostConfirmed(postId: String, onComplete: (Boolean, String?) -> Unit) {
        val uid = sessionRepository.getCurrentUser()?.userId
        if (uid == null) { onComplete(false, "Phiên Admin đã hết hạn"); return }
        postRepository.adminApprovePostConfirmed(postId, uid) { ok, error ->
            if (ok) loadPosts()
            onComplete(ok, error)
        }
    }

    fun hidePostConfirmed(postId: String, onComplete: (Boolean, String?) -> Unit) {
        val uid = sessionRepository.getCurrentUser()?.userId
        if (uid == null) { onComplete(false, "Phiên Admin đã hết hạn"); return }
        postRepository.adminHidePostConfirmed(postId, uid) { ok, error ->
            if (ok) loadPosts()
            onComplete(ok, error)
        }
    }

    fun toggleLockUserConfirmed(userId: String, onComplete: (Boolean?, String?) -> Unit) {
        val uid = sessionRepository.getCurrentUser()?.userId
        if (uid == null) { onComplete(null, "Phiên Admin đã hết hạn"); return }
        userRepository.toggleLockUserConfirmed(userId, uid) { lockedNow, error ->
            if (lockedNow != null) loadUsers()
            onComplete(lockedNow, error)
        }
    }

    fun logout() {
        sessionRepository.clearSession()
    }

    private fun mapToRows(posts: List<Post>): List<AdminPostRow> {
        val usersById = userRepository.getAllUsers().associateBy { it.userId }
        return posts.map { post ->
            AdminPostRow(
                post = post,
                ownerStudentId = usersById[post.ownerId]?.studentId
            )
        }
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
