package com.example.baocaocuoiky.data.remote

import android.util.Log
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.model.PostStatus
import com.example.baocaocuoiky.data.model.PostType
import com.example.baocaocuoiky.data.model.RequestStatus
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue

/**
 * Ghi các giao dịch quan trọng và trả kết quả SAU KHI Firestore commit.
 * Không sửa AppDataStore trước khi máy chủ xác nhận.
 * Quy tắc tương ứng: docs/firebase/firestore.rules (bộ vá P0).
 */
object FirestoreCommandService {
    private const val TAG = "FirestoreCommand"

    private fun validCaller(uid: String): Boolean =
        FirebaseSyncManager.isFirebaseActive &&
            FirebaseAuthService.getCurrentUid() == uid &&
            FirebaseAuth.getInstance().currentUser?.isEmailVerified == true

    fun createPostAndAward(
        post: Post,
        actingUid: String,
        onComplete: (points: Int?, error: String?) -> Unit
    ) {
        if (!validCaller(actingUid) || post.ownerId != actingUid) {
            onComplete(null, "Phiên Firebase không hợp lệ hoặc email chưa xác minh")
            return
        }
        if (post.postId.isBlank() || post.postStatus != PostStatus.PENDING) {
            onComplete(null, "Bài đăng không hợp lệ")
            return
        }
        val db = FirebaseFirestore.getInstance()
        val postRef = db.collection("posts").document(post.postId)
        val userRef = db.collection("users").document(actingUid)
        val pubRef = db.collection("publicProfiles").document(actingUid)
        val eventRef = db.collection("green_point_transactions")
            .document("CREATE_POST_${post.postId}")

        db.runTransaction { tx ->
            // Không GET Post/Event chưa tồn tại: Rules không mở quyền đọc tràn lan.
            // Rules yêu cầu event CREATE_POST và Post được tạo trong cùng transaction.
            val userDoc = tx.get(userRef)
            val publicDoc = tx.get(pubRef)
            check(userDoc.exists() && userDoc.getBoolean("isLocked") != true) {
                "Tài khoản không tồn tại hoặc đã bị khóa"
            }
            val nextPoints = ((userDoc.getLong("greenPoints") ?: 50L) + 10L).toInt()
            val now = System.currentTimeMillis()
            tx.set(postRef, postToMap(post, now))
            tx.update(userRef, mapOf(
                "greenPoints" to nextPoints,
                "lastRewardEventId" to eventRef.id,
                "updatedAt" to now
            ))
            if (publicDoc.exists()) {
                tx.update(pubRef, mapOf("greenPoints" to nextPoints, "updatedAt" to now))
            }
            tx.set(eventRef, mapOf(
                "transactionId" to eventRef.id,
                "userId" to actingUid,
                "postId" to post.postId,
                "points" to 10,
                "reason" to "CREATE_POST",
                "createdAt" to now
            ))
            nextPoints
        }.addOnSuccessListener { points -> onComplete(points, null) }
            .addOnFailureListener { error ->
                Log.w(TAG, "Create post failed", error)
                onComplete(null, error.message ?: "Không tạo được bài trên Firestore")
            }
    }

    fun sendRequest(
        postId: String,
        actingUid: String,
        message: String,
        contactConsent: Boolean,
        onComplete: (Boolean, String?) -> Unit
    ) {
        val cleanMessage = message.trim()
        if (!contactConsent) {
            onComplete(false, "Bạn cần đồng ý chia sẻ liên hệ khi được chọn")
            return
        }
        if (!validCaller(actingUid) || postId.isBlank() || cleanMessage.length !in 1..200) {
            onComplete(false, "Phiên không hợp lệ hoặc nội dung yêu cầu phải dài 1–200 ký tự")
            return
        }
        val db = FirebaseFirestore.getInstance()
        val postRef = db.collection("posts").document(postId)
        val userRef = db.collection("users").document(actingUid)
        val requestId = "req_${postId}_${actingUid}"
        val reqRef = db.collection("requests").document(requestId)
        db.runTransaction { tx ->
            val postDoc = tx.get(postRef)
            val userDoc = tx.get(userRef)
            check(postDoc.exists() && postDoc.getString("postStatus") == PostStatus.AVAILABLE) {
                "Bài đăng không còn nhận yêu cầu"
            }
            check(userDoc.exists() && userDoc.getBoolean("isLocked") != true) {
                "Tài khoản không hợp lệ"
            }
            val ownerId = postDoc.getString("ownerId") ?: error("Thiếu UID chủ bài")
            check(ownerId != actingUid) { "Không được tự yêu cầu bài của mình" }
            val now = System.currentTimeMillis()
            tx.set(reqRef, mapOf(
                "requestId" to requestId,
                "postId" to postId,
                "postTitle" to (postDoc.getString("title") ?: ""),
                "postImageUrl" to (postDoc.getString("imageUrl") ?: ""),
                "pickupLocation" to (postDoc.getString("pickupLocation") ?: ""),
                "ownerId" to ownerId,
                "ownerName" to (postDoc.getString("ownerName") ?: ""),
                "requesterId" to actingUid,
                "requesterName" to (userDoc.getString("fullName") ?: ""),
                "requesterStudentId" to (userDoc.getString("studentId") ?: ""),
                "requesterClass" to (userDoc.getString("className") ?: ""),
                "message" to cleanMessage,
                "contactShareConsent" to true,
                "requestStatus" to RequestStatus.PENDING,
                "rejectReason" to "",
                "createdAt" to now,
                "updatedAt" to now
            ))
            tx.update(postRef, mapOf(
                "requestCount" to FieldValue.increment(1),
                "updatedAt" to now
            ))
            Unit
        }.addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { error ->
                Log.w(TAG, "Send request failed", error)
                onComplete(false, error.message ?: "Không gửi được yêu cầu trên Firestore")
            }
    }

    fun acceptRequest(
        postId: String,
        requestId: String,
        actingUid: String,
        onComplete: (points: Int?, error: String?) -> Unit
    ) {
        if (!validCaller(actingUid)) {
            onComplete(null, "Phiên Firebase không hợp lệ hoặc email chưa xác minh")
            return
        }
        if (postId.isBlank() || requestId.isBlank()) {
            onComplete(null, "Thiếu mã bài đăng hoặc yêu cầu")
            return
        }
        val db = FirebaseFirestore.getInstance()
        val postRef = db.collection("posts").document(postId)
        val reqRef = db.collection("requests").document(requestId)
        val userRef = db.collection("users").document(actingUid)
        val pubRef = db.collection("publicProfiles").document(actingUid)
        val eventRef = db.collection("green_point_transactions")
            .document("ACCEPT_REQUEST_$postId")
        val shareRef = db.collection("contactShares").document(requestId)

        db.runTransaction { tx ->
            val postDoc = tx.get(postRef)
            val reqDoc = tx.get(reqRef)
            val userDoc = tx.get(userRef)
            val pubDoc = tx.get(pubRef)
            // Không GET event/contactShares khi chúng có thể chưa tồn tại.
            check(postDoc.exists() && reqDoc.exists()) { "Không tìm thấy bài hoặc yêu cầu" }
            check(userDoc.exists() && userDoc.getBoolean("isLocked") != true) { "Tài khoản bị khóa" }
            check(postDoc.getString("ownerId") == actingUid) { "Không phải chủ bài đăng" }
            check(postDoc.getString("postStatus") == PostStatus.AVAILABLE) {
                "Bài đăng không còn sẵn sàng"
            }
            check(postDoc.getString("acceptedRequestId").isNullOrBlank()) {
                "Bài đã có người được chọn"
            }
            check(reqDoc.getString("postId") == postId && reqDoc.getString("ownerId") == actingUid) {
                "Yêu cầu không thuộc bài đăng này"
            }
            check(reqDoc.getString("requestStatus") == RequestStatus.PENDING) {
                "Yêu cầu không còn chờ duyệt"
            }
            check(reqDoc.getString("requesterId") != actingUid) { "Không thể tự nhận bài của mình" }
            // Nếu Event hoặc ContactShare đã tồn tại, Rules chặn .set() ghi đè.

            val status = when (postDoc.getString("postType")) {
                PostType.GIVE_AWAY -> PostStatus.TAKEN
                PostType.EXCHANGE -> PostStatus.EXCHANGED
                else -> error("Loại bài đăng không hợp lệ")
            }
            val nextPoints = ((userDoc.getLong("greenPoints") ?: 50L) + 20L).toInt()
            val now = System.currentTimeMillis()
            val requesterId = reqDoc.getString("requesterId") ?: error("Thiếu requesterId")
            tx.update(postRef, mapOf(
                "postStatus" to status,
                "acceptedRequestId" to requestId,
                "updatedAt" to now
            ))
            tx.update(reqRef, mapOf("requestStatus" to RequestStatus.ACCEPTED, "updatedAt" to now))
            tx.update(userRef, mapOf(
                "greenPoints" to nextPoints,
                "lastRewardEventId" to eventRef.id,
                "updatedAt" to now
            ))
            if (pubDoc.exists()) {
                tx.update(pubRef, mapOf("greenPoints" to nextPoints, "updatedAt" to now))
            }
            // Không phỏng đoán SĐT người nhận: người nhận tự bổ sung sau khi được duyệt.
            tx.set(shareRef, mapOf(
                "requestId" to requestId,
                "postId" to postId,
                "ownerId" to actingUid,
                "requesterId" to requesterId,
                "ownerName" to (userDoc.getString("fullName") ?: ""),
                "ownerPhone" to (userDoc.getString("phone") ?: ""),
                "ownerZalo" to (userDoc.getString("zaloPhone") ?: ""),
                "requesterName" to (reqDoc.getString("requesterName") ?: ""),
                "requesterPhone" to "",
                "requesterZalo" to "",
                "pickupLocation" to (postDoc.getString("pickupLocation") ?: ""),
                "updatedAt" to now
            ))
            tx.set(eventRef, mapOf(
                "transactionId" to eventRef.id,
                "userId" to actingUid,
                "postId" to postId,
                "points" to 20,
                "reason" to "ACCEPT_REQUEST",
                "createdAt" to now
            ))
            nextPoints
        }.addOnSuccessListener { points ->
            // Reconciliation có thể chạy lại; không dùng kết quả này làm điều kiện thành công ACCEPT.
            reconcileOwnerRequests(db, postId, requestId, actingUid)
            onComplete(points, null)
        }.addOnFailureListener { error ->
            Log.w(TAG, "Accept request failed", error)
            onComplete(null, error.message ?: "Không duyệt được yêu cầu trên Firestore")
        }
    }

    /** Người được ACCEPTED công bố số liên hệ của chính mình cho giao dịch đó. */
    fun publishRequesterContact(
        requestId: String,
        requesterUid: String,
        phone: String,
        zalo: String
    ) {
        if (!validCaller(requesterUid) || phone.isBlank()) return
        FirebaseFirestore.getInstance()
            .collection("contactShares")
            .document(requestId)
            .update(mapOf(
                "requesterPhone" to phone.trim(),
                "requesterZalo" to zalo.trim(),
                "updatedAt" to System.currentTimeMillis()
            ))
            .addOnFailureListener {
                Log.w(TAG, "Chưa thể công bố liên hệ người nhận; thử lại khi đồng bộ", it)
            }
    }

    /** Re-run after reconnect/relaunch so losing requests do not remain PENDING indefinitely. */
    fun retryReconcileAcceptedPost(postId: String, winnerId: String, ownerUid: String,
                                   onComplete: (Boolean) -> Unit) {
        if (!validCaller(ownerUid)) {
            onComplete(false)
            return
        }
        reconcileOwnerRequests(FirebaseFirestore.getInstance(), postId, winnerId, ownerUid, onComplete)
    }

    private fun reconcileOwnerRequests(
        db: FirebaseFirestore,
        postId: String,
        acceptedRequestId: String,
        ownerUid: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        db.collection("requests")
            .whereEqualTo("ownerId", ownerUid)
            .whereEqualTo("postId", postId)
            .whereEqualTo("requestStatus", RequestStatus.PENDING)
            .get()
            .addOnSuccessListener { snapshot ->
                val losers = snapshot.documents.filter { it.id != acceptedRequestId }
                if (losers.isEmpty()) {
                    onComplete(true)
                    return@addOnSuccessListener
                }
                fun commitChunk(start: Int) {
                    if (start >= losers.size) {
                        onComplete(true)
                        return
                    }
                    val batch = db.batch()
                    val now = System.currentTimeMillis()
                    losers.drop(start).take(400).forEach { doc ->
                        batch.update(doc.reference, mapOf(
                            "requestStatus" to RequestStatus.REJECTED,
                            "rejectReason" to "Chủ bài đã chọn người nhận khác",
                            "updatedAt" to now
                        ))
                    }
                    batch.commit()
                        .addOnSuccessListener { commitChunk(start + 400) }
                        .addOnFailureListener {
                            Log.w(TAG, "Hòa giải Request thất bại; sẽ thử lại", it)
                            onComplete(false)
                        }
                }
                commitChunk(0)
            }
            .addOnFailureListener {
                Log.w(TAG, "Không truy vấn được Request chờ", it)
                onComplete(false)
            }
    }


    /** A DELETE is a tombstone update, never a physical Firestore document removal. */
    fun softDeletePost(postId: String, actingUid: String,
                       onComplete: (Boolean, String?) -> Unit) {
        if (!validCaller(actingUid) || postId.isBlank()) {
            onComplete(false, "Phiên đăng nhập không hợp lệ")
            return
        }
        val db = FirebaseFirestore.getInstance()
        val ref = db.collection("posts").document(postId)
        db.runTransaction { tx ->
            val current = tx.get(ref)
            check(current.exists() && current.getString("ownerId") == actingUid) {
                "Bài đăng không tồn tại hoặc không thuộc tài khoản"
            }
            check(current.getString("postStatus") in listOf(
                PostStatus.AVAILABLE, PostStatus.PENDING, PostStatus.HIDDEN
            ) && current.getString("acceptedRequestId").isNullOrBlank()) {
                "Bài đăng đã hoàn tất hoặc đã xóa"
            }
            tx.update(ref, mapOf(
                "postStatus" to PostStatus.DELETED,
                "updatedAt" to System.currentTimeMillis()
            ))
            Unit
        }.addOnSuccessListener {
            // The tombstone is committed; reconcile outstanding requests separately.
            rejectPendingForDeletedPost(db, postId, actingUid) { reconciled ->
                onComplete(true, if (reconciled) null else
                    "Đã xóa bài; một số yêu cầu chờ chưa được cập nhật")
            }
        }.addOnFailureListener { error ->
            Log.w(TAG, "Soft-delete post failed", error)
            onComplete(false, error.message ?: "Không thể xóa bài đăng")
        }
    }

    /** Safe to retry after process death or a previously failed cleanup batch. */
    fun retryReconcileDeletedPost(postId: String, ownerUid: String,
                                  onComplete: (Boolean) -> Unit) {
        if (!validCaller(ownerUid)) { onComplete(false); return }
        rejectPendingForDeletedPost(FirebaseFirestore.getInstance(), postId, ownerUid, onComplete)
    }

    private fun rejectPendingForDeletedPost(db: FirebaseFirestore, postId: String,
                                            ownerUid: String, onComplete: (Boolean) -> Unit) {
        db.collection("requests")
            .whereEqualTo("ownerId", ownerUid)
            .whereEqualTo("postId", postId)
            .whereEqualTo("requestStatus", RequestStatus.PENDING)
            .get()
            .addOnSuccessListener { snapshot ->
                val pending = snapshot.documents
                fun commitChunk(start: Int) {
                    if (start >= pending.size) {
                        onComplete(true)
                        return
                    }
                    val batch = db.batch()
                    val now = System.currentTimeMillis()
                    pending.drop(start).take(400).forEach { doc ->
                        batch.update(doc.reference, mapOf(
                            "requestStatus" to RequestStatus.REJECTED,
                            "rejectReason" to "Bài đăng đã bị tác giả xóa",
                            "updatedAt" to now
                        ))
                    }
                    batch.commit()
                        .addOnSuccessListener { commitChunk(start + 400) }
                        .addOnFailureListener { error ->
                            Log.w(TAG, "Soft-delete request cleanup failed", error)
                            onComplete(false)
                        }
                }
                commitChunk(0)
            }
            .addOnFailureListener { error ->
                Log.w(TAG, "Soft-delete request lookup failed", error)
                onComplete(false)
            }
    }

    /** Server-confirmed content edit; never overwrite counters, winner or visibility fields. */
    fun updatePostContent(post: Post, actingUid: String, onComplete: (Boolean, String?) -> Unit) {
        if (!validCaller(actingUid) || post.ownerId != actingUid) {
            onComplete(false, "Phiên không hợp lệ hoặc không phải chủ bài")
            return
        }
        if (post.title.trim().length !in 3..150 || post.description.trim().length !in 5..3000 ||
            post.conditionPercent !in 0..100 || post.imageUrls.size > 3 ||
            post.imageUrls.any { !it.startsWith("https://", ignoreCase = true) } ||
            (post.imageUrl.isNotBlank() && !post.imageUrl.startsWith("https://", ignoreCase = true))) {
            onComplete(false, "Nội dung hoặc URL ảnh không hợp lệ")
            return
        }
        val db = FirebaseFirestore.getInstance()
        val ref = db.collection("posts").document(post.postId)
        db.runTransaction { tx ->
            val current = tx.get(ref)
            check(current.exists() && current.getString("ownerId") == actingUid) {
                "Bài đăng không tồn tại hoặc không thuộc tài khoản"
            }
            val status = current.getString("postStatus")
            check(status == PostStatus.PENDING || status == PostStatus.AVAILABLE ||
                (status == PostStatus.HIDDEN && current.getString("hiddenBy") == "OWNER")) {
                "Bài đăng này không thể sửa"
            }
            val changes = mutableMapOf<String, Any>(
                "title" to post.title.trim(),
                "description" to post.description.trim(),
                "categoryId" to post.categoryId,
                "categoryName" to post.categoryName,
                "conditionPercent" to post.conditionPercent,
                "pickupLocation" to post.pickupLocation.trim(),
                "imageUrl" to post.imageUrl,
                "imageUrls" to post.imageUrls,
                "postType" to post.postType,
                "exchangeNote" to post.exchangeNote,
                "updatedAt" to System.currentTimeMillis()
            )
            if (status == PostStatus.AVAILABLE) changes["postStatus"] = PostStatus.PENDING
            if (status == PostStatus.HIDDEN) changes["hiddenFromStatus"] = PostStatus.PENDING
            tx.update(ref, changes)
            Unit
        }.addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { onComplete(false, it.message ?: "Không cập nhật được bài đăng") }
    }

    /** Hiding/restoring is a state transition, not a full post replacement. */
    fun setPostHidden(postId: String, actingUid: String, hide: Boolean,
                      onComplete: (Boolean, String?) -> Unit) {
        if (!validCaller(actingUid)) {
            onComplete(false, "Phiên Firebase không hợp lệ")
            return
        }
        val ref = FirebaseFirestore.getInstance().collection("posts").document(postId)
        FirebaseFirestore.getInstance().runTransaction { tx ->
            val doc = tx.get(ref)
            check(doc.exists() && doc.getString("ownerId") == actingUid) { "Không phải chủ bài" }
            val status = doc.getString("postStatus")
            val now = System.currentTimeMillis()
            if (hide) {
                check(status in listOf(PostStatus.AVAILABLE, PostStatus.PENDING)) {
                    "Chỉ ẩn bài đang hoạt động hoặc chờ duyệt"
                }
                tx.update(ref, mapOf("postStatus" to PostStatus.HIDDEN,
                    "hiddenBy" to "OWNER", "hiddenFromStatus" to status, "updatedAt" to now))
            } else {
                check(status == PostStatus.HIDDEN && doc.getString("hiddenBy") == "OWNER") {
                    "Không thể khôi phục bài đã bị Admin ẩn"
                }
                val restore = doc.getString("hiddenFromStatus")
                check(restore in listOf(PostStatus.AVAILABLE, PostStatus.PENDING)) { "Trạng thái cũ không hợp lệ" }
                tx.update(ref, mapOf("postStatus" to restore,
                    "hiddenBy" to null, "hiddenFromStatus" to null, "updatedAt" to now))
            }
            Unit
        }.addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { onComplete(false, it.message ?: "Không đổi được trạng thái bài") }
    }

    fun cancelRequestConfirmed(requestId: String, actingUid: String,
                               onComplete: (Boolean, String?) -> Unit) {
        if (!validCaller(actingUid)) {
            onComplete(false, "Phiên Firebase không hợp lệ")
            return
        }
        FirebaseFirestore.getInstance().collection("requests").document(requestId)
            .update(mapOf("requestStatus" to RequestStatus.CANCELLED,
                          "updatedAt" to System.currentTimeMillis()))
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { onComplete(false, it.message ?: "Không thể hủy yêu cầu") }
    }

    fun rejectRequestConfirmed(requestId: String, actingUid: String, reason: String,
                               onComplete: (Boolean, String?) -> Unit) {
        if (!validCaller(actingUid) || reason.trim().isBlank()) {
            onComplete(false, "Phiên không hợp lệ hoặc thiếu lý do từ chối")
            return
        }
        FirebaseFirestore.getInstance().collection("requests").document(requestId)
            .update(mapOf("requestStatus" to RequestStatus.REJECTED,
                          "rejectReason" to reason.trim().take(300),
                          "updatedAt" to System.currentTimeMillis()))
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { onComplete(false, it.message ?: "Không thể từ chối yêu cầu") }
    }

    /** Update both private and public profile using one atomic write batch. */
    fun updateProfileConfirmed(user: User, actingUid: String,
                               onComplete: (Boolean, String?) -> Unit) {
        if (!validCaller(actingUid) || user.userId != actingUid) {
            onComplete(false, "Phiên không hợp lệ hoặc UID không khớp")
            return
        }
        if (user.fullName.trim().length !in 2..80 || user.className.isBlank()) {
            onComplete(false, "Dữ liệu hồ sơ không hợp lệ")
            return
        }
        val db = FirebaseFirestore.getInstance()
        val now = System.currentTimeMillis()
        val batch = db.batch()
        batch.update(db.collection("users").document(actingUid), mapOf(
            "fullName" to user.fullName.trim(), "className" to user.className.trim(),
            "phone" to user.phone.trim(), "zaloPhone" to user.zaloPhone.trim(),
            "avatarUrl" to user.avatarUrl, "updatedAt" to now))
        batch.update(db.collection("publicProfiles").document(actingUid), mapOf(
            "fullName" to user.fullName.trim(), "className" to user.className.trim(),
            "avatarUrl" to user.avatarUrl, "updatedAt" to now))
        batch.commit().addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { onComplete(false, it.message ?: "Không lưu được hồ sơ") }
    }

    private fun postToMap(post: Post, now: Long): Map<String, Any?> = mapOf(
        "postId" to post.postId,
        "ownerId" to post.ownerId,
        "ownerName" to post.ownerName,
        "ownerClass" to post.ownerClass,
        "categoryId" to post.categoryId,
        "categoryName" to post.categoryName,
        "title" to post.title,
        "description" to post.description,
        "conditionPercent" to post.conditionPercent,
        "pickupLocation" to post.pickupLocation,
        "imageUrl" to post.imageUrl,
        "imageUrls" to post.imageUrls,
        "postType" to post.postType,
        "postStatus" to post.postStatus,
        "exchangeNote" to post.exchangeNote,
        "requestCount" to 0,
        "createdAt" to post.createdAt,
        "hiddenBy" to null,
        "hiddenFromStatus" to null,
        "acceptedRequestId" to null,
        "updatedAt" to now
    )
}
