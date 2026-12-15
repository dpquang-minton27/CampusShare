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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source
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
    private var authStateListener: FirebaseAuth.AuthStateListener? = null
    private var activeUid: String? = null
    private var activeListenersForAdmin: Boolean? = null
    private var ownedRequestsCache: List<ExchangeRequest> = emptyList()
    private var sentRequestsCache: List<ExchangeRequest> = emptyList()

    private val _syncVersion = MutableLiveData(0L)
    val syncVersion: LiveData<Long> = _syncVersion

    fun init(context: Context) {
        try {
            val app = FirebaseApp.getApps(context)
                .firstOrNull()
                ?: FirebaseApp.initializeApp(context)

            if (app == null) {
                isFirebaseActive = false

                Log.i(TAG, "Chạy chế độ Local Demo")
                return
            }

            val db = FirebaseFirestore.getInstance(app)

            val settings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder().build()
                )
                .build()

            db.firestoreSettings = settings

            firestore = db
            isFirebaseActive = true

            AppDataStore.clearFirebaseCache()

            val auth = FirebaseAuth.getInstance(app)

            authStateListener?.let {
                auth.removeAuthStateListener(it)
            }

            authStateListener =
                FirebaseAuth.AuthStateListener { firebaseAuth ->

                    val uid = firebaseAuth.currentUser?.uid

                    if (uid != activeUid) {
                        val previousUid = activeUid
                        detachRealtimeListeners()

                        // Chỉ xóa toàn bộ cache khi đăng xuất hoặc đổi sang tài khoản khác;
                        // tránh xóa mất hồ sơ user vừa được loginWithFirebase cache vào AppDataStore.
                        if (uid == null || (previousUid != null && previousUid != uid)) {
                            AppDataStore.clearFirebaseCache()
                        }

                        activeUid = uid
                        activeListenersForAdmin = null

                        if (uid != null) {
                            val cachedUser = AppDataStore.registeredAccounts
                                .firstOrNull { it.first.userId == uid }?.first
                            attachRealtimeListeners(db, uid, cachedUser?.role == "ADMIN")
                        }

                        bumpSyncVersion()
                    }
                }

            auth.addAuthStateListener(
                requireNotNull(authStateListener)
            )

            Log.i(
                TAG,
                "Cloud Firestore đã sẵn sàng"
            )

        } catch (e: Exception) {
            isFirebaseActive = false
            firestore = null

            Log.e(TAG, "Khởi tạo Firestore thất bại", e)
        }
    }

    fun detachRealtimeListeners() {
        listeners.forEach { listener ->
            listener.remove()
        }

        listeners.clear()
        ownedRequestsCache = emptyList()
        sentRequestsCache = emptyList()
        activeListenersForAdmin = null
    }
    private fun bumpSyncVersion() {
        val next = (_syncVersion.value ?: 0L) + 1L
        _syncVersion.postValue(next)
    }


    private fun documentToUser(
        doc: DocumentSnapshot
    ): User? {

        if (!doc.exists()) return null

        val email = doc.getString("email")
            ?: return null

        val storedUid = doc.getString("userId")

        if (storedUid != null && storedUid != doc.id) {
            Log.w(TAG, "User ID không trùng Document ID")
            return null
        }

        return User(
            userId = doc.id,
            fullName = doc.getString("fullName").orEmpty(),
            studentId = doc.getString("studentId").orEmpty(),
            className = doc.getString("className").orEmpty(),
            email = email,
            phone = doc.getString("phone").orEmpty(),
            zaloPhone = doc.getString("zaloPhone").orEmpty(),
            avatarUrl = doc.getString("avatarUrl").orEmpty(),
            greenPoints =
                (doc.getLong("greenPoints") ?: 50L).toInt(),
            role = doc.getString("role") ?: "STUDENT",
            isLocked = doc.getBoolean("isLocked") ?: false
        )
    }


    fun getUserByUid(
        uid: String,
        onResult: (User?) -> Unit
    ) {
        val db = firestore

        if (db == null || uid.isBlank()) {
            onResult(null)
            return
        }

        db.collection(COL_USERS)
            .document(uid)
            .get(Source.DEFAULT)
            .addOnSuccessListener { doc ->

                if (FirebaseAuthService.getCurrentUid() != uid) {
                    onResult(null)
                    return@addOnSuccessListener
                }

                val user = documentToUser(doc)

                if (user != null) {
                    AppDataStore.cacheRemoteUser(user)
                    // Nâng cấp listener nếu user là ADMIN mà trước đó mới gắn listener kiểu STUDENT
                    val wantAdmin = user.role == "ADMIN"
                    if (activeUid == uid && activeListenersForAdmin != wantAdmin) {
                        attachRealtimeListeners(db, uid, wantAdmin)
                    }
                }

                onResult(user)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Không thể tải hồ sơ User", e)
                onResult(null)
            }
    }


    fun createUserProfile(
        user: User,
        onComplete: (Boolean, String?) -> Unit
    ) {
        val db = firestore

        if (db == null) {
            onComplete(false, "Firestore chưa sẵn sàng")
            return
        }

        val uid = FirebaseAuthService.getCurrentUid()

        if (uid == null || user.userId != uid) {
            onComplete(false, "User ID không hợp lệ")
            return
        }

        val userRef = db.collection(COL_USERS)
            .document(uid)

        db.runTransaction { transaction ->

            val existing = transaction.get(userRef)

            check(!existing.exists()) {
                "Hồ sơ đã tồn tại"
            }

            transaction.set(
                userRef,
                userToMap(user)
            )

            Unit

        }.addOnSuccessListener {

            if (FirebaseAuthService.getCurrentUid() == uid) {
                AppDataStore.cacheRemoteUser(user)
            }

            onComplete(true, null)

        }.addOnFailureListener { e ->

            Log.e(TAG, "Không thể tạo hồ sơ User", e)

            onComplete(false, e.message)
        }
    }




    private fun attachRealtimeListeners(
        db: FirebaseFirestore,
        uid: String,
        isAdmin: Boolean
    ) {
        if (FirebaseAuthService.getCurrentUid() != uid) return

        detachRealtimeListeners()
        activeListenersForAdmin = isAdmin

        listeners += db.collection(COL_CATEGORIES)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "Categories listener lỗi", err)
                    return@addSnapshotListener
                }

                if (snap == null) {
                    return@addSnapshotListener
                }
                val remoteCategories = snap.documents.mapNotNull { doc ->
                    val id = doc.getString("categoryId") ?: doc.id
                    val name = doc.getString("name") ?: return@mapNotNull null
                    val desc = doc.getString("description").orEmpty()
                    CategoryItem(id = id, name = name, description = desc)
                }
                // Giữ 4 danh mục mặc định nếu collection categories trên Firestore chưa được seed
                if (remoteCategories.isNotEmpty()) {
                    AppDataStore.replaceCategoriesFromRemote(remoteCategories)
                    bumpSyncVersion()
                }
            }

        listeners += db.collection(COL_USERS)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null || snap.isEmpty) return@addSnapshotListener
                val remoteUsers = snap.documents.mapNotNull {
                    documentToUser(it)
                }
                AppDataStore.mergeUsersFromRemote(remoteUsers)
                bumpSyncVersion()

            }

        listeners += db.collection(COL_POSTS)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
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

        if (isAdmin) {
            listeners += db.collection(COL_REQUESTS)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "Admin requests listener lỗi", err)
                        return@addSnapshotListener
                    }
                    if (snap == null) return@addSnapshotListener
                    val remoteRequests = snap.documents.mapNotNull { documentToRequest(it) }
                    AppDataStore.replaceRequestsFromRemote(remoteRequests)
                    bumpSyncVersion()
                }
        } else {
            // Firestore Rules chỉ cho phép đọc request có ownerId == uid hoặc requesterId == uid.
            // Tách 2 query có điều kiện whereEqualTo để vừa đúng Rules vừa không cần tạo composite index.
            listeners += db.collection(COL_REQUESTS)
                .whereEqualTo("ownerId", uid)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "Owner requests listener lỗi", err)
                        return@addSnapshotListener
                    }
                    if (snap == null) return@addSnapshotListener
                    ownedRequestsCache = snap.documents.mapNotNull { documentToRequest(it) }
                    publishMergedRequests()
                }

            listeners += db.collection(COL_REQUESTS)
                .whereEqualTo("requesterId", uid)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "Requester requests listener lỗi", err)
                        return@addSnapshotListener
                    }
                    if (snap == null) return@addSnapshotListener
                    sentRequestsCache = snap.documents.mapNotNull { documentToRequest(it) }
                    publishMergedRequests()
                }
        }


        listeners += db.collection(COL_FAVORITES)
            .document(uid)
            .addSnapshotListener { snap, err ->

                if (FirebaseAuthService.getCurrentUid() != uid) {
                    return@addSnapshotListener
                }

                if (err != null) {
                    Log.w(TAG, "Favorites listener lỗi", err)
                    return@addSnapshotListener
                }

                if (snap == null) {
                    return@addSnapshotListener
                }

                val ids = (snap.get("postIds") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.toMutableSet()
                    ?: mutableSetOf()

                AppDataStore.replaceFavoritesFromRemote(
                    mapOf(uid to ids)
                )

                bumpSyncVersion()
            }

    }

    private fun documentToRequest(doc: DocumentSnapshot): ExchangeRequest? {
        val reqId = doc.getString("requestId") ?: doc.id
        val postId = doc.getString("postId") ?: return null
        return ExchangeRequest(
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

    private fun publishMergedRequests() {
        val merged = (ownedRequestsCache + sentRequestsCache)
            .associateBy { it.requestId }
            .values
            .sortedByDescending { it.createdAt }
        AppDataStore.replaceRequestsFromRemote(merged)
        bumpSyncVersion()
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
