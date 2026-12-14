package com.example.baocaocuoiky.data.remote

import android.net.Uri
import android.util.Log
import com.google.firebase.storage.FirebaseStorage

/**
 * Kho lưu trữ ảnh dùng chung qua Firebase Storage (Phương án B).
 * Đẩy ảnh local (content:// / file://) lên Cloud Storage để máy khác tải được qua HTTPS URL.
 */
object FirebaseStorageService {

    private const val TAG = "FirebaseStorageService"

    fun uploadPostImages(
        postId: String,
        rawUris: List<String>,
        onComplete: (List<String>) -> Unit
    ) {
        if (!FirebaseSyncManager.isFirebaseActive || rawUris.isEmpty()) {
            onComplete(rawUris)
            return
        }
        val storage = try {
            FirebaseStorage.getInstance()
        } catch (e: Throwable) {
            Log.w(TAG, "FirebaseStorage chưa sẵn sàng: ${e.message}")
            onComplete(rawUris)
            return
        }

        val resolved = MutableList(rawUris.size) { rawUris[it] }
        var remaining = rawUris.size
        var finished = false

        fun markDone() {
            remaining -= 1
            if (remaining <= 0 && !finished) {
                finished = true
                onComplete(resolved.toList())
            }
        }

        rawUris.forEachIndexed { index, uriStr ->
            if (uriStr.startsWith("http://") || uriStr.startsWith("https://")) {
                markDone()
                return@forEachIndexed
            }
            val parsedUri = runCatching { Uri.parse(uriStr) }.getOrNull()
            if (parsedUri == null) {
                markDone()
                return@forEachIndexed
            }
            val ref = storage.reference.child("posts/$postId/img_$index.jpg")
            ref.putFile(parsedUri)
                .continueWithTask { task ->
                    if (!task.isSuccessful) {
                        throw task.exception ?: IllegalStateException("Upload thất bại")
                    }
                    ref.downloadUrl
                }
                .addOnSuccessListener { downloadUri ->
                    resolved[index] = downloadUri.toString()
                    markDone()
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "Upload ảnh $index lỗi, giữ nguyên URI local: ${e.message}")
                    markDone()
                }
        }
    }

    fun uploadAvatar(userId: String, avatarUri: Uri, onComplete: (String?) -> Unit) {
        if (!FirebaseSyncManager.isFirebaseActive) {
            onComplete(null)
            return
        }
        try {
            val ref = FirebaseStorage.getInstance().reference.child("avatars/$userId.jpg")
            ref.putFile(avatarUri)
                .continueWithTask { task ->
                    if (!task.isSuccessful) {
                        throw task.exception ?: IllegalStateException("Upload avatar thất bại")
                    }
                    ref.downloadUrl
                }
                .addOnSuccessListener { downloadUri -> onComplete(downloadUri.toString()) }
                .addOnFailureListener { e ->
                    Log.w(TAG, "Upload avatar lỗi: ${e.message}")
                    onComplete(null)
                }
        } catch (e: Throwable) {
            onComplete(null)
        }
    }
}
