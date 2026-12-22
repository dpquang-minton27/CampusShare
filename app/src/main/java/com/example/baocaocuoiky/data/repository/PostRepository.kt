package com.example.baocaocuoiky.data.repository

import com.example.baocaocuoiky.data.remote.FirestoreAdminService
import com.example.baocaocuoiky.BuildConfig
import androidx.lifecycle.LiveData
import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import com.example.baocaocuoiky.data.remote.FirebaseStorageService
import com.example.baocaocuoiky.data.remote.FirebaseSyncManager
import com.example.baocaocuoiky.data.remote.FirestoreCommandService
import com.example.baocaocuoiky.data.remote.FirebaseAuthService

class PostRepository {

    val syncVersion: LiveData<Long>
        get() = FirebaseSyncManager.syncVersion
    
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

    /** Khi chạy Firebase, chờ máy chủ commit rồi mới báo thành công. */
    fun createPostAndAwardPointsConfirmed(
        post: Post,
        actingUserId: String,
        onComplete: (Int?, String?) -> Unit
    ) {
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) {
            FirestoreCommandService.createPostAndAward(post, actingUserId, onComplete)
        } else {
            val points = createPostAndAwardPoints(post, actingUserId)
            onComplete(points, if (points == null) "Không tạo được bài demo" else null)
        }
    }

    fun updatePost(post: Post, actingUserId: String): Boolean {
        // Legacy method is for mock mode only. Do not claim a Firebase write succeeded.
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) return false
        if (actingUserId.isBlank() || AppDataStore.isUserLocked(actingUserId)) return false
        val index = AppDataStore.posts.indexOfFirst { it.postId == post.postId }
        if (index == -1) return false
        val oldPost = AppDataStore.posts[index]
        if (oldPost.ownerId != actingUserId) return false
        if (oldPost.postStatus in listOf(PostStatus.TAKEN, PostStatus.EXCHANGED, PostStatus.DELETED) ||
            (oldPost.postStatus == PostStatus.HIDDEN && oldPost.hiddenBy == "ADMIN")) {
            return false
        }
        val normalizedCategoryId = AppDataStore.normalizeCategoryId(post.categoryId) ?: oldPost.categoryId
        val categoryItem = AppDataStore.categories.firstOrNull { it.id == normalizedCategoryId }
        val cleanImages = post.imageUrls.filter { it.isNotBlank() }.take(3)
        val coverImage = post.imageUrl.ifBlank { cleanImages.firstOrNull() ?: oldPost.imageUrl }
        // Chỉ cho phép cập nhật các trường nội dung, bảo vệ ownerId, postStatus, requestCount, createdAt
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
            exchangeNote = post.exchangeNote.trim(),
            // A public post requires fresh moderation after editing its content.
            postStatus = if (oldPost.postStatus == PostStatus.AVAILABLE) PostStatus.PENDING else oldPost.postStatus,
            hiddenFromStatus = if (oldPost.postStatus == PostStatus.HIDDEN) PostStatus.PENDING else oldPost.hiddenFromStatus
        )
        AppDataStore.posts[index] = updated
        FirebaseSyncManager.syncPost(updated)
        return true
    }

    fun updatePostConfirmed(post: Post, actingUserId: String,
                            onComplete: (Boolean, String?) -> Unit) {
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) {
            FirestoreCommandService.updatePostContent(post, actingUserId, onComplete)
        } else {
            val ok = updatePost(post, actingUserId)
            onComplete(ok, if (ok) null else "Không thể cập nhật bài demo")
        }
    }

    fun setPostHiddenConfirmed(postId: String, actingUserId: String, hide: Boolean,
                               onComplete: (Boolean, String?) -> Unit) {
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) {
            FirestoreCommandService.setPostHidden(postId, actingUserId, hide, onComplete)
        } else {
            val ok = if (hide) hidePost(postId, actingUserId) else restorePost(postId, actingUserId)
            onComplete(ok, if (ok) null else "Không thể thay đổi trạng thái bài")
        }
    }

    fun uploadPostImages(
        ownerUid: String,
        postId: String,
        rawUris: List<String>,
        onComplete: (List<String>, String?) -> Unit
    ) {
        FirebaseStorageService.uploadPostImages(ownerUid, postId, rawUris, onComplete)
    }

    fun cleanupNewUploadImages(ownerUid: String, postId: String, urls: List<String>) {
        FirebaseStorageService.cleanupPostImages(ownerUid, postId, urls)
    }

    /** Legacy synchronous API for offline demo only. */
    fun deletePost(postId: String, actingUserId: String): Boolean {
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase") return false
        return AppDataStore.deletePostByOwner(postId, actingUserId)
    }

    /** Confirmed soft delete; Firebase must acknowledge the write before success. */
    fun deletePostConfirmed(postId: String, actingUserId: String,
                            onComplete: (Boolean, String?) -> Unit) {
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase") {
            FirestoreCommandService.softDeletePost(postId, actingUserId, onComplete)
        } else {
            val deleted = AppDataStore.deletePostByOwner(postId, actingUserId)
            onComplete(deleted, if (deleted) null else "Không thể xóa bài này")
        }
    }

    fun hidePost(postId: String, actingUserId: String): Boolean {
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) return false
        return AppDataStore.hidePostByOwner(postId, actingUserId)
    }

    fun restorePost(postId: String, actingUserId: String): Boolean {
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) return false
        return AppDataStore.restorePostByOwner(postId, actingUserId)
    }

    fun toggleFavorite(userId: String, postId: String): Boolean {
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase") return AppDataStore.isFavorite(userId, postId)
        return AppDataStore.toggleFavorite(userId, postId)
    }

    fun setFavoriteConfirmed(userId: String, postId: String, add: Boolean,
                             onComplete: (Boolean, String?) -> Unit) {
        if (postId.isBlank() || userId.isBlank()) {
            onComplete(false, "Thiếu người dùng hoặc bài đăng")
            return
        }
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase") {
            if (FirebaseAuthService.getCurrentUid() != userId ||
                (add && getPostById(postId) == null)) {
                onComplete(false, "Không có quyền hoặc bài đăng không tồn tại")
                return
            }
            FirebaseSyncManager.updateFavoriteConfirmed(userId, postId, add, onComplete)
        } else {
            if (add) AppDataStore.addFavorite(userId, postId)
            else AppDataStore.removeFavorite(userId, postId)
            onComplete(true, null)
        }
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
        return AppDataStore.posts.filter {
            favIds.contains(it.postId) && it.postStatus != PostStatus.DELETED
        }
    }

    fun normalizeCategoryId(categoryId: String?): String? {
        return AppDataStore.normalizeCategoryId(categoryId)
    }
    
    fun adminToggleHidePost(postId: String, actingAdminId: String): Post? {
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase") return null
        return AppDataStore.adminToggleHidePost(postId, actingAdminId)
    }

    fun adminApprovePost(postId: String, actingAdminId: String): Boolean {
        return AppDataStore.adminApprovePost(postId, actingAdminId)
    }

    fun adminDeletePost(postId: String, actingAdminId: String): Boolean {
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) return false
        return AppDataStore.adminDeletePost(postId, actingAdminId)
    }
    
    /** Server-confirmed Admin actions. Never return a local-cache success in Firebase mode. */
    fun adminApprovePostConfirmed(postId: String, adminUid: String,
                                  onComplete: (Boolean, String?) -> Unit) {
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase") {
            FirestoreAdminService.approvePost(postId, adminUid, onComplete)
        } else {
            val ok = adminApprovePost(postId, adminUid)
            onComplete(ok, if (ok) null else "Không thể duyệt bài local")
        }
    }

    /** Moderation = soft hide; physical delete is explicitly unsupported by Firebase rules. */
    fun adminHidePostConfirmed(postId: String, adminUid: String,
                               onComplete: (Boolean, String?) -> Unit) {
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase") {
            FirestoreAdminService.hidePost(postId, adminUid, onComplete)
        } else {
            val existing = getPostById(postId)
            val ok = existing?.postStatus != PostStatus.HIDDEN &&
                AppDataStore.adminToggleHidePost(postId, adminUid)?.postStatus == PostStatus.HIDDEN
            onComplete(ok, if (ok) null else "Không thể gỡ bài local")
        }
    }

    fun getAllCategories(): List<com.example.baocaocuoiky.data.local.CategoryItem> {
        return AppDataStore.categories.toList()
    }
}
