package com.example.baocaocuoiky.data.remote

import com.example.baocaocuoiky.BuildConfig
import android.net.Uri
import android.util.Log
import com.google.firebase.storage.FirebaseStorage

/**
 * Kho lưu trữ ảnh dùng chung qua Firebase Storage (Phương án B).
 * - FB-05: Đường dẫn luôn gắn UID chủ sở hữu (`posts/{ownerUid}/{postId}/...`, `avatars/{uid}/avatar.jpg`)
 *   khớp chặt với `docs/firebase/storage.rules`.
 * - FB-13: Khi upload thất bại trong chế độ Firebase, KHÔNG bao giờ trả về URI local (`content://`/`file://`)
 *   để lưu lên Firestore. Trả lỗi rõ ràng để UI báo người dùng.
 */
object FirebaseStorageService {

    private const val TAG = "FirebaseStorageService"

    fun isRemoteUrl(uriStr: String): Boolean {
        val trimmed = uriStr.trim()
        return trimmed.startsWith("https://", ignoreCase = true)
    }

    fun uploadPostImages(
        ownerUid: String,
        postId: String,
        rawUris: List<String>,
        onComplete: (List<String>, String?) -> Unit
    ) {
        if (BuildConfig.CAMPUSSHARE_BACKEND != "firebase") {
            onComplete(rawUris, null)
            return
        }
        if (!FirebaseSyncManager.isFirebaseActive) {
            onComplete(emptyList(), "Firebase chưa kết nối; không sử dụng ảnh local như ảnh cloud")
            return
        }
        if (rawUris.isEmpty()) {
            onComplete(emptyList(), null)
            return
        }
        if (rawUris.size > 3) {
            onComplete(emptyList(), "Mỗi bài đăng chỉ được chọn tối đa 3 ảnh")
            return
        }
        val activeUid = FirebaseAuthService.getCurrentUid()
        if (activeUid.isNullOrBlank() || activeUid != ownerUid) {
            onComplete(emptyList(), "Phiên đăng nhập Firebase không hợp lệ để tải ảnh.")
            return
        }
        val storage = try {
            FirebaseStorage.getInstance()
        } catch (e: Throwable) {
            Log.w(TAG, "FirebaseStorage chưa sẵn sàng: ${e.message}")
            onComplete(emptyList(), "Firebase Storage chưa sẵn sàng. Vui lòng thử lại.")
            return
        }

        val resolved = arrayOfNulls<String>(rawUris.size)
        var remaining = rawUris.size
        var failedCount = 0
        var firstError: String? = null
        var finished = false

        fun markDone() {
            synchronized(this) {
                remaining -= 1
                if (remaining <= 0 && !finished) {
                    finished = true
                    if (failedCount > 0) {
                        // Keep already-committed remote media; remove only this attempt's uploads.
                        cleanupPostImages(ownerUid, postId,
                            resolved.filterNotNull().filterNot { it in rawUris })
                        onComplete(
                            emptyList(),
                            "Tải lên $failedCount ảnh thất bại (${firstError ?: "lỗi kết nối"}). " +
                                "Vui lòng kiểm tra mạng hoặc xóa ảnh lỗi và thử lại."
                        )
                    } else {
                        val safeRemoteUrls = resolved.filterNotNull().filter { isRemoteUrl(it) }
                        onComplete(safeRemoteUrls, null)
                    }
                }
            }
        }

        rawUris.forEachIndexed { index, uriStr ->
            if (isRemoteUrl(uriStr)) {
                resolved[index] = uriStr
                markDone()
                return@forEachIndexed
            }
            val parsedUri = runCatching { Uri.parse(uriStr) }.getOrNull()
            if (parsedUri == null || parsedUri.scheme !in listOf("content", "file")) {
                synchronized(this) {
                    failedCount += 1
                    if (firstError == null) firstError = "URI ảnh không hợp lệ"
                }
                markDone()
                return@forEachIndexed
            }
            // Never overwrite a previously committed image before the Post update succeeds.
            val token = java.util.UUID.randomUUID().toString().replace("-", "")
            val ref = storage.reference.child("posts/$activeUid/$postId/img_${token}_$index.jpg")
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
                    Log.w(TAG, "Upload ảnh $index lỗi: ${e.message}")
                    synchronized(this) {
                        failedCount += 1
                        if (firstError == null) firstError = e.message
                    }
                    markDone()
                }
        }
    }

    /** Delete only files owned by this user and located below this post prefix. */
    fun cleanupPostImages(ownerUid: String, postId: String, urls: List<String>) {
        if (BuildConfig.CAMPUSSHARE_BACKEND != "firebase" ||
            FirebaseAuthService.getCurrentUid() != ownerUid) return
        val storage = runCatching { FirebaseStorage.getInstance() }.getOrNull() ?: return
        val prefix = "posts/$ownerUid/$postId/"
        urls.distinct().filter(::isRemoteUrl).forEach { url ->
            runCatching { storage.getReferenceFromUrl(url) }.getOrNull()
                ?.takeIf { it.path.removePrefix("/").startsWith(prefix) }
                ?.delete()?.addOnFailureListener { e ->
                    Log.w(TAG, "Dọn ảnh tạm thất bại: ${e.message}")
                }
        }
    }

    fun uploadAvatar(userId: String, avatarUri: Uri, onComplete: (String?) -> Unit) {
        if (!FirebaseSyncManager.isFirebaseActive) {
            onComplete(null)
            return
        }
        val activeUid = FirebaseAuthService.getCurrentUid()
        if (activeUid.isNullOrBlank() || activeUid != userId) {
            onComplete(null)
            return
        }
        try {
            val token = java.util.UUID.randomUUID().toString().replace("-", "")
            val ref = FirebaseStorage.getInstance().reference.child("avatars/$activeUid/avatar_$token.jpg")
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
