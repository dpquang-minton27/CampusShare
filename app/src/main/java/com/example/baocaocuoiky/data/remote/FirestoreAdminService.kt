package com.example.baocaocuoiky.data.remote

import android.util.Log
import com.example.baocaocuoiky.data.model.PostStatus
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Confirmed administrative commands. Never mutate the local cache before the server commits.
 * Firebase Security Rules still enforce ADMIN authorization; UI checks are not security rules.
 * This file is intentionally separate from legacy FirebaseSyncManager write helpers.
 */
object FirestoreAdminService {
    private const val TAG = "FirestoreAdminService"

    private fun validCaller(uid: String): Boolean =
        uid.isNotBlank() && FirebaseSyncManager.isFirebaseActive &&
            FirebaseAuthService.getCurrentUid() == uid &&
            FirebaseAuthService.isCurrentEmailVerified()

    fun approvePost(postId: String, adminUid: String, onComplete: (Boolean, String?) -> Unit) {
        if (!validCaller(adminUid) || postId.isBlank()) {
            onComplete(false, "Phiên Admin Firebase không hợp lệ")
            return
        }
        val db = FirebaseFirestore.getInstance()
        val adminRef = db.collection("users").document(adminUid)
        val postRef = db.collection("posts").document(postId)
        db.runTransaction { tx ->
            val admin = tx.get(adminRef)
            val post = tx.get(postRef)
            check(admin.exists() && admin.getString("role") == "ADMIN" &&
                admin.getBoolean("isLocked") == false) { "Không có quyền Admin" }
            check(post.exists() && post.getString("postStatus") == PostStatus.PENDING) {
                "Chỉ được duyệt bài đang chờ duyệt"
            }
            tx.update(postRef, mapOf(
                "postStatus" to PostStatus.AVAILABLE,
                "updatedAt" to System.currentTimeMillis()
            ))
            Unit
        }.addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e ->
                Log.w(TAG, "approvePost failed", e)
                onComplete(false, e.message ?: "Máy chủ từ chối duyệt bài")
            }
    }

    /** Admin moderation means soft-hide, NOT physical delete. Completed posts are immutable. */
    fun hidePost(postId: String, adminUid: String, onComplete: (Boolean, String?) -> Unit) {
        if (!validCaller(adminUid) || postId.isBlank()) {
            onComplete(false, "Phiên Admin Firebase không hợp lệ")
            return
        }
        val db = FirebaseFirestore.getInstance()
        val adminRef = db.collection("users").document(adminUid)
        val postRef = db.collection("posts").document(postId)
        db.runTransaction { tx ->
            val admin = tx.get(adminRef)
            val post = tx.get(postRef)
            check(admin.exists() && admin.getString("role") == "ADMIN" &&
                admin.getBoolean("isLocked") == false) { "Không có quyền Admin" }
            check(post.exists()) { "Không tìm thấy bài đăng" }
            val status = post.getString("postStatus")
            check(status == PostStatus.AVAILABLE || status == PostStatus.PENDING) {
                "Bài đăng không ở trạng thái có thể gỡ"
            }
            tx.update(postRef, mapOf(
                "postStatus" to PostStatus.HIDDEN,
                "hiddenBy" to "ADMIN",
                "hiddenFromStatus" to status,
                "updatedAt" to System.currentTimeMillis()
            ))
            Unit
        }.addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e ->
                Log.w(TAG, "hidePost failed", e)
                onComplete(false, e.message ?: "Máy chủ từ chối gỡ bài")
            }
    }

    fun toggleLockUser(targetUid: String, adminUid: String,
                       onComplete: (Boolean?, String?) -> Unit) {
        if (!validCaller(adminUid) || targetUid.isBlank() || targetUid == adminUid) {
            onComplete(null, "Phiên Admin không hợp lệ hoặc người dùng đích không hợp lệ")
            return
        }
        val db = FirebaseFirestore.getInstance()
        val adminRef = db.collection("users").document(adminUid)
        val userRef = db.collection("users").document(targetUid)
        db.runTransaction { tx ->
            val admin = tx.get(adminRef)
            val user = tx.get(userRef)
            check(admin.exists() && admin.getString("role") == "ADMIN" &&
                admin.getBoolean("isLocked") == false) { "Không có quyền Admin" }
            check(user.exists() && user.getString("role") == "STUDENT") {
                "Chỉ có thể khóa/mở khóa tài khoản sinh viên tồn tại"
            }
            val lockedNow = !(user.getBoolean("isLocked") ?: false)
            tx.update(userRef, mapOf(
                "isLocked" to lockedNow,
                "updatedAt" to System.currentTimeMillis()
            ))
            lockedNow
        }.addOnSuccessListener { lockedNow -> onComplete(lockedNow, null) }
            .addOnFailureListener { e ->
                Log.w(TAG, "toggleLockUser failed", e)
                onComplete(null, e.message ?: "Máy chủ từ chối thay đổi trạng thái tài khoản")
            }
    }
}
