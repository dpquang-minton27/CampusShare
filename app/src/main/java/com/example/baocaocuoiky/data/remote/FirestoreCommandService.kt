package com.example.baocaocuoiky.data.remote

import android.util.Log
import com.example.baocaocuoiky.data.model.Post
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
        if (post.postId.isBlank() || post.postStatus !in listOf(PostStatus.AVAILABLE, PostStatus.PENDING)) {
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
        onComplete: (Boolean, String?) -> Unit
    ) {
        val cleanMessage = message.trim()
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

    private fun reconcileOwnerRequests(
        db: FirebaseFirestore,
        postId: String,
        acceptedRequestId: String,
        ownerUid: String
    ) {
        db.collection("requests")
            .whereEqualTo("ownerId", ownerUid)
            .whereEqualTo("postId", postId)
            .whereEqualTo("requestStatus", RequestStatus.PENDING)
            .get()
            .addOnSuccessListener { snapshot ->
                val losers = snapshot.documents.filter { it.id != acceptedRequestId }
                if (losers.isEmpty()) return@addOnSuccessListener
                val batch = db.batch()
                val now = System.currentTimeMillis()
                losers.forEach { doc ->
                    batch.update(doc.reference, mapOf(
                        "requestStatus" to RequestStatus.REJECTED,
                        "rejectReason" to "Chủ bài đã chọn người nhận khác",
                        "updatedAt" to now
                    ))
                }
                batch.commit().addOnFailureListener {
                    Log.w(TAG, "Hòa giải Request thất bại; cần cho phép thử lại", it)
                }
            }
            .addOnFailureListener { Log.w(TAG, "Không truy vấn được Request chờ", it) }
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
