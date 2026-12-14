package com.example.baocaocuoiky.data.remote

import android.content.Context
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.local.CategoryItem
import com.example.baocaocuoiky.data.model.ExchangeRequest
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import com.example.baocaocuoiky.data.model.RequestStatus
import com.example.baocaocuoiky.data.model.User
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions

/**
 * Phương án B: Đồng bộ dữ liệu nhiều thiết bị qua Cloud Firestore (kèm Offline Persistence).
 *
 * - Khi dự án có file `app/google-services.json`, lớp này tự động kết nối Firestore, bật cache
 *   bền vững trên máy, đồng bộ realtime các collection (`users`, `categories`, `posts`, `requests`,
 *   `favorites`) và chạy transaction cho nghiệp vụ tạo bài / chấp nhận yêu cầu.
 * - Khi chưa gắn `google-services.json` (hoặc chạy JVM unit test), hệ thống tự động chạy an toàn
 *   trên AppDataStore mà không gây crash.
 */
object FirebaseSyncManager {

    private const val TAG = "FirebaseSyncManager"

    const val COL_USERS = "users"
    const val COL_CATEGORIES = "categories"
    const val COL_POSTS = "posts"
    const val COL_REQUESTS = "requests"
    const val COL_FAVORITES = "favorites"
    const val COL_GREEN_POINTS = "green_point_transactions"

    @Volatile
    var isFirebaseActive: Boolean = false
        private set

    private var firestore: FirebaseFirestore? = null
    private val listeners = mutableListOf<ListenerRegistration>()

    private val _syncVersion = MutableLiveData(0L)
    val syncVersion: LiveData<Long> = _syncVersion

    fun init(context: Context) {
        try {
            val existing = FirebaseApp.getApps(context)
            val app = if (existing.isNotEmpty()) {
                existing.first()
            } else {
                FirebaseApp.initializeApp(context)
            }
            if (app == null) {
                isFirebaseActive = false
                Log.i(TAG, "Firebase chưa được cấu hình (chưa có google-services.json). Chạy chế độ local.")
                return
            }

            val db = FirebaseFirestore.getInstance(app)
            val settings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                .build()
            db.firestoreSettings = settings

            firestore = db
            isFirebaseActive = true
            seedIfEmpty(db)
            attachRealtimeListeners(db)
            Log.i(TAG, "Cloud Firestore đã sẵn sàng (Offline Persistence + Realtime Sync).")
        } catch (e: Throwable) {
            isFirebaseActive = false
            firestore = null
            Log.w(TAG, "Không thể khởi tạo Firebase, chuyển sang chế độ local: ${e.message}")
        }
    }

    private fun bumpSyncVersion() {
        val next = (_syncVersion.value ?: 0L) + 1L
        _syncVersion.postValue(next)
    }

    private fun seedIfEmpty(db: FirebaseFirestore) {
        db.collection(COL_CATEGORIES).limit(1).get()
            .addOnSuccessListener { snapshot ->
                if (!snapshot.isEmpty) return@addOnSuccessListener
                val batch = db.batch()
                AppDataStore.categories.forEach { cat ->
                    batch.set(
                        db.collection(COL_CATEGORIES).document(cat.id),
                        mapOf(
                            "categoryId" to cat.id,
                            "name" to cat.name,
                            "description" to cat.description,
                            "isActive" to true
                        ),
                        SetOptions.merge()
                    )
                }
                AppDataStore.registeredAccounts.forEach { (user, _) ->
                    batch.set(
                        db.collection(COL_USERS).document(user.userId),
                        userToMap(user),
                        SetOptions.merge()
                    )
                }
                AppDataStore.posts.forEach { post ->
                    batch.set(
                        db.collection(COL_POSTS).document(post.postId),
                        postToMap(post),
                        SetOptions.merge()
                    )
                }
                AppDataStore.requests.forEach { req ->
                    batch.set(
                        db.collection(COL_REQUESTS).document(req.requestId),
                        requestToMap(req),
                        SetOptions.merge()
                    )
                }
                batch.commit()
                    .addOnSuccessListener { Log.i(TAG, "Đã nạp dữ liệu mẫu ban đầu lên Cloud Firestore.") }
                    .addOnFailureListener { e -> Log.w(TAG, "Seed Firestore thất bại: ${e.message}") }
            }
    }

    private fun attachRealtimeListeners(db: FirebaseFirestore) {
        listeners.forEach { it.remove() }
        listeners.clear()

        listeners += db.collection(COL_CATEGORIES)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null || snap.isEmpty) return@addSnapshotListener
                val remoteCategories = snap.documents.mapNotNull { doc ->
                    val id = doc.getString("categoryId") ?: doc.id
                    val name = doc.getString("name") ?: return@mapNotNull null
                    val desc = doc.getString("description").orEmpty()
                    CategoryItem(id = id, name = name, description = desc)
                }
                if (remoteCategories.isNotEmpty()) {
                    AppDataStore.replaceCategoriesFromRemote(remoteCategories)
                    bumpSyncVersion()
                }
            }

        listeners += db.collection(COL_USERS)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null || snap.isEmpty) return@addSnapshotListener
                val remoteUsers = snap.documents.mapNotNull { doc ->
                    val userId = doc.getString("userId") ?: doc.id
                    val email = doc.getString("email") ?: return@mapNotNull null
                    User(
                        userId = userId,
                        fullName = doc.getString("fullName").orEmpty(),
                        studentId = doc.getString("studentId").orEmpty(),
                        className = doc.getString("className").orEmpty(),
                        email = email,
                        phone = doc.getString("phone").orEmpty(),
                        zaloPhone = doc.getString("zaloPhone").orEmpty(),
                        avatarUrl = doc.getString("avatarUrl").orEmpty(),
                        greenPoints = (doc.getLong("greenPoints") ?: 50L).toInt(),
                        role = doc.getString("role") ?: "STUDENT",
                        isLocked = doc.getBoolean("isLocked") ?: false
                    )
                }
                if (remoteUsers.isNotEmpty()) {
                    AppDataStore.mergeUsersFromRemote(remoteUsers)
                    bumpSyncVersion()
                }
            }

        listeners += db.collection(COL_POSTS)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                if (snap.isEmpty && AppDataStore.posts.isNotEmpty()) return@addSnapshotListener
                val remotePosts = snap.documents.mapNotNull { doc ->
                    val postId = doc.getString("postId") ?: doc.id
                    val title = doc.getString("title") ?: return@mapNotNull null
                    val rawImages = (doc.get("imageUrls") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.filter { it.isNotBlank() }
                        .orEmpty()
                    val cover = doc.getString("imageUrl").orEmpty().ifBlank { rawImages.firstOrNull().orEmpty() }
                    Post(
                        postId = postId,
                        ownerId = doc.getString("ownerId").orEmpty(),
                        ownerName = doc.getString("ownerName").orEmpty(),
                        ownerClass = doc.getString("ownerClass").orEmpty(),
                        ownerPhone = doc.getString("ownerPhone").orEmpty(),
                        categoryId = doc.getString("categoryId") ?: "books",
                        categoryName = doc.getString("categoryName").orEmpty(),
                        title = title,
                        description = doc.getString("description").orEmpty(),
                        conditionPercent = (doc.getLong("conditionPercent") ?: 90L).toInt(),
                        pickupLocation = doc.getString("pickupLocation").orEmpty(),
                        imageUrl = cover,
                        postType = doc.getString("postType").orEmpty(),
                        postStatus = doc.getString("postStatus") ?: PostStatus.AVAILABLE,
                        exchangeNote = doc.getString("exchangeNote").orEmpty(),
                        requestCount = (doc.getLong("requestCount") ?: 0L).toInt(),
                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                        imageUrls = if (rawImages.isNotEmpty()) rawImages else listOfNotNull(cover.ifBlank { null }),
                        hiddenBy = doc.getString("hiddenBy"),
                        hiddenFromStatus = doc.getString("hiddenFromStatus")
                    )
                }
                AppDataStore.replacePostsFromRemote(remotePosts)
                bumpSyncVersion()
            }

        listeners += db.collection(COL_REQUESTS)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val remoteRequests = snap.documents.mapNotNull { doc ->
                    val reqId = doc.getString("requestId") ?: doc.id
                    val postId = doc.getString("postId") ?: return@mapNotNull null
                    ExchangeRequest(
                        requestId = reqId,
                        postId = postId,
                        postTitle = doc.getString("postTitle").orEmpty(),
                        postImageUrl = doc.getString("postImageUrl").orEmpty(),
                        pickupLocation = doc.getString("pickupLocation").orEmpty(),
                        ownerId = doc.getString("ownerId").orEmpty(),
                        ownerName = doc.getString("ownerName").orEmpty(),
                        ownerPhone = doc.getString("ownerPhone").orEmpty(),
                        requesterId = doc.getString("requesterId").orEmpty(),
                        requesterName = doc.getString("requesterName").orEmpty(),
                        requesterStudentId = doc.getString("requesterStudentId").orEmpty(),
                        requesterClass = doc.getString("requesterClass").orEmpty(),
                        requesterPhone = doc.getString("requesterPhone").orEmpty(),
                        message = doc.getString("message").orEmpty(),
                        requestStatus = doc.getString("requestStatus") ?: RequestStatus.PENDING,
                        rejectReason = doc.getString("rejectReason").orEmpty(),
                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                    )
                }
                AppDataStore.replaceRequestsFromRemote(remoteRequests)
                bumpSyncVersion()
            }

        listeners += db.collection(COL_FAVORITES)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val remoteFavs = mutableMapOf<String, MutableSet<String>>()
                snap.documents.forEach { doc ->
                    val userId = doc.getString("userId") ?: doc.id
                    val ids = (doc.get("postIds") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.toMutableSet()
                        ?: mutableSetOf()
                    remoteFavs[userId] = ids
                }
                AppDataStore.replaceFavoritesFromRemote(remoteFavs)
                bumpSyncVersion()
            }
    }

    fun syncUser(user: User) {
        val db = firestore ?: return
        db.collection(COL_USERS).document(user.userId)
            .set(userToMap(user), SetOptions.merge())
            .addOnFailureListener { e -> Log.w(TAG, "syncUser lỗi: ${e.message}") }
    }

    fun syncPost(post: Post) {
        val db = firestore ?: return
        db.collection(COL_POSTS).document(post.postId)
            .set(postToMap(post), SetOptions.merge())
            .addOnFailureListener { e -> Log.w(TAG, "syncPost lỗi: ${e.message}") }
    }

    fun syncDeletePost(postId: String) {
        val db = firestore ?: return
        db.collection(COL_POSTS).document(postId)
            .delete()
            .addOnFailureListener { e -> Log.w(TAG, "syncDeletePost lỗi: ${e.message}") }
    }

    fun syncRequest(request: ExchangeRequest) {
        val db = firestore ?: return
        db.collection(COL_REQUESTS).document(request.requestId)
            .set(requestToMap(request), SetOptions.merge())
            .addOnFailureListener { e -> Log.w(TAG, "syncRequest lỗi: ${e.message}") }
    }

    fun syncFavorites(userId: String, postIds: Set<String>) {
        val db = firestore ?: return
        db.collection(COL_FAVORITES).document(userId)
            .set(
                mapOf(
                    "userId" to userId,
                    "postIds" to postIds.toList(),
                    "updatedAt" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            )
            .addOnFailureListener { e -> Log.w(TAG, "syncFavorites lỗi: ${e.message}") }
    }

    /**
     * Transaction tạo bài đăng + cộng điểm Sống Xanh (+10) trên Cloud Firestore.
     * Dùng event_key = "CREATE_POST:{postId}" để chống cộng điểm trùng.
     */
    fun syncCreatePostTransaction(post: Post, actingUserId: String, rewardPoints: Int) {
        val db = firestore ?: return
        val postRef = db.collection(COL_POSTS).document(post.postId)
        val userRef = db.collection(COL_USERS).document(actingUserId)
        val txRef = db.collection(COL_GREEN_POINTS).document("CREATE_POST_${post.postId}")

        db.runTransaction { transaction ->
            val existingTx = transaction.get(txRef)
            val userSnap = transaction.get(userRef)
            transaction.set(postRef, postToMap(post))
            if (!existingTx.exists() && userSnap.exists()) {
                val currentPoints = (userSnap.getLong("greenPoints") ?: 50L).toInt()
                transaction.update(userRef, "greenPoints", currentPoints + rewardPoints)
                transaction.set(
                    txRef,
                    mapOf(
                        "transactionId" to txRef.id,
                        "userId" to actingUserId,
                        "postId" to post.postId,
                        "points" to rewardPoints,
                        "reason" to "CREATE_POST",
                        "createdAt" to System.currentTimeMillis()
                    )
                )
            }
        }.addOnFailureListener { e -> Log.w(TAG, "syncCreatePostTransaction lỗi: ${e.message}") }
    }

    /**
     * Transaction chấp nhận 1 người nhận duy nhất trên Cloud Firestore:
     * cập nhật trạng thái bài đăng + ACCEPTED người thắng + cộng +20 điểm Sống Xanh
     * + từ chối các yêu cầu đang chờ khác của cùng bài đăng.
     */
    fun syncAcceptRequestTransaction(
        post: Post,
        acceptedRequestId: String,
        rejectedRequestIds: List<String>,
        rewardPoints: Int = 20
    ) {
        val db = firestore ?: return
        val postRef = db.collection(COL_POSTS).document(post.postId)
        val winnerRef = db.collection(COL_REQUESTS).document(acceptedRequestId)
        val ownerRef = db.collection(COL_USERS).document(post.ownerId)
        val txRef = db.collection(COL_GREEN_POINTS).document("ACCEPT_REQUEST_${post.postId}")

        db.runTransaction { transaction ->
            val postSnap = transaction.get(postRef)
            val txSnap = transaction.get(txRef)
            val ownerSnap = transaction.get(ownerRef)

            if (postSnap.exists()) {
                transaction.update(postRef, "postStatus", post.postStatus)
            } else {
                transaction.set(postRef, postToMap(post))
            }
            transaction.update(winnerRef, "requestStatus", RequestStatus.ACCEPTED)
            rejectedRequestIds.forEach { otherId ->
                val otherRef = db.collection(COL_REQUESTS).document(otherId)
                transaction.update(
                    otherRef,
                    mapOf(
                        "requestStatus" to RequestStatus.REJECTED,
                        "rejectReason" to "Chủ bài đăng đã chọn trao cho sinh viên khác"
                    )
                )
            }
            if (!txSnap.exists() && ownerSnap.exists()) {
                val currentPoints = (ownerSnap.getLong("greenPoints") ?: 50L).toInt()
                transaction.update(ownerRef, "greenPoints", currentPoints + rewardPoints)
                transaction.set(
                    txRef,
                    mapOf(
                        "transactionId" to txRef.id,
                        "userId" to post.ownerId,
                        "postId" to post.postId,
                        "points" to rewardPoints,
                        "reason" to "ACCEPT_REQUEST",
                        "createdAt" to System.currentTimeMillis()
                    )
                )
            }
        }.addOnFailureListener { e -> Log.w(TAG, "syncAcceptRequestTransaction lỗi: ${e.message}") }
    }

    /** Không bao giờ đẩy mật khẩu dạng văn bản thô lên Cloud Firestore. */
    private fun userToMap(user: User): Map<String, Any> = mapOf(
        "userId" to user.userId,
        "fullName" to user.fullName,
        "studentId" to user.studentId,
        "className" to user.className,
        "email" to user.email,
        "phone" to user.phone,
        "zaloPhone" to user.zaloPhone,
        "avatarUrl" to user.avatarUrl,
        "greenPoints" to user.greenPoints,
        "role" to user.role,
        "isLocked" to user.isLocked,
        "updatedAt" to System.currentTimeMillis()
    )

    private fun postToMap(post: Post): Map<String, Any?> = mapOf(
        "postId" to post.postId,
        "ownerId" to post.ownerId,
        "ownerName" to post.ownerName,
        "ownerClass" to post.ownerClass,
        "ownerPhone" to post.ownerPhone,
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
        "requestCount" to post.requestCount,
        "createdAt" to post.createdAt,
        "hiddenBy" to post.hiddenBy,
        "hiddenFromStatus" to post.hiddenFromStatus,
        "updatedAt" to System.currentTimeMillis()
    )

    private fun requestToMap(req: ExchangeRequest): Map<String, Any> = mapOf(
        "requestId" to req.requestId,
        "postId" to req.postId,
        "postTitle" to req.postTitle,
        "postImageUrl" to req.postImageUrl,
        "pickupLocation" to req.pickupLocation,
        "ownerId" to req.ownerId,
        "ownerName" to req.ownerName,
        "ownerPhone" to req.ownerPhone,
        "requesterId" to req.requesterId,
        "requesterName" to req.requesterName,
        "requesterStudentId" to req.requesterStudentId,
        "requesterClass" to req.requesterClass,
        "requesterPhone" to req.requesterPhone,
        "message" to req.message,
        "requestStatus" to req.requestStatus,
        "rejectReason" to req.rejectReason,
        "createdAt" to req.createdAt,
        "updatedAt" to System.currentTimeMillis()
    )
}
