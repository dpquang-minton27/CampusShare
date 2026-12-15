package com.example.baocaocuoiky.data.remote

import com.example.baocaocuoiky.BuildConfig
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
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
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
    const val COL_STUDENT_IDS = "studentIds"
    const val COL_PUBLIC_PROFILES = "publicProfiles"
    const val COL_CATEGORIES = "categories"
    const val COL_POSTS = "posts"
    const val COL_REQUESTS = "requests"
    const val COL_CONTACT_SHARES = "contactShares"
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
    @Volatile var postsReady: Boolean = false
        private set
    @Volatile var postsLoadError: String? = null
        private set
    private var publicPostsInitialized = false
    private var ownedPostsInitialized = false
    private var publicPostsCache: List<Post> = emptyList()
    private var ownedPostsCache: List<Post> = emptyList()
    private var ownedRequestsCache: List<ExchangeRequest> = emptyList()
    private var sentRequestsCache: List<ExchangeRequest> = emptyList()
    private var ownedContactsCache: Map<String, Map<String, String>> = emptyMap()
    private var receivedContactsCache: Map<String, Map<String, String>> = emptyMap()
    private val reconciliationInFlight = mutableSetOf<String>()
    private val reconciliationDone = mutableSetOf<String>()

    private val _syncVersion = MutableLiveData(0L)
    val syncVersion: LiveData<Long> = _syncVersion

    fun init(context: Context) {
        if (BuildConfig.CAMPUSSHARE_BACKEND != "firebase") {
            isFirebaseActive = false
            Log.i(TAG, "Backend LOCAL được chọn tường minh")
            return
        }
        // Do not show sample accounts/posts when a Firebase configuration is broken.
        AppDataStore.clearFirebaseCache()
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
        publicPostsCache = emptyList()
        ownedPostsCache = emptyList()
        ownedRequestsCache = emptyList()
        sentRequestsCache = emptyList()
        ownedContactsCache = emptyMap()
        receivedContactsCache = emptyMap()
        activeListenersForAdmin = null
        postsReady = false
        postsLoadError = null
        publicPostsInitialized = false
        ownedPostsInitialized = false
        reconciliationInFlight.clear()
        reconciliationDone.clear()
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
        val publicProfileRef = db.collection(COL_PUBLIC_PROFILES)
            .document(uid)
        if (!Regex("[0-9]{8,15}").matches(user.studentId)) {
            onComplete(false, "MSSV phải gồm 8–15 chữ số")
            return
        }
        val studentIdRef = db.collection(COL_STUDENT_IDS).document(user.studentId)

        // Không cần đọc users/{uid} chưa tồn tại. Ghi atomically ba hồ sơ
        // và để Firestore Rules kiểm tra quyền tạo + studentId duy nhất.
        // Điều này cũng tránh bị chặn bởi Rules cũ không cho đọc hồ sơ mới.
        val batch = db.batch()
        batch.set(userRef, userToMap(user))
        batch.set(publicProfileRef, publicProfileToMap(user))
        batch.set(studentIdRef, mapOf(
            "studentId" to user.studentId,
            "userId" to uid,
            "createdAt" to System.currentTimeMillis()
        ))

        batch.commit().addOnSuccessListener {

            if (FirebaseAuthService.getCurrentUid() == uid) {
                AppDataStore.cacheRemoteUser(user)
            }

            onComplete(true, null)

        }.addOnFailureListener { e ->

            Log.e(TAG, "Không thể tạo hồ sơ User", e)

            val message = if (
                e is FirebaseFirestoreException &&
                e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
            ) {
                "Firestore từ chối tạo hồ sơ. Hãy kiểm tra Security Rules đã triển khai " +
                    "và studentIds/${user.studentId} có bị giữ bởi UID cũ hay không. " +
                    "Chỉ quản trị viên mới được dọn bản ghi đăng ký thử nghiệm."
            } else {
                e.message ?: "Không thể tạo hồ sơ Firestore"
            }
            onComplete(false, message)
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
                } else if (isAdmin) {
                    seedDefaultCategoriesIfEmpty(db)
                }
            }

        // FB-01: Chỉ Admin đọc toàn bộ `users`; sinh viên đọc `users/{uid}` của chính mình + `publicProfiles`
        if (isAdmin) {
            listeners += db.collection(COL_USERS)
                .addSnapshotListener { snap, err ->
                    if (err != null || snap == null || snap.isEmpty) return@addSnapshotListener
                    val remoteUsers = snap.documents.mapNotNull { documentToUser(it) }
                    AppDataStore.mergeUsersFromRemote(remoteUsers)
                    bumpSyncVersion()
                }
        } else {
            listeners += db.collection(COL_USERS)
                .document(uid)
                .addSnapshotListener { doc, err ->
                    if (err != null || doc == null || !doc.exists()) return@addSnapshotListener
                    val selfUser = documentToUser(doc) ?: return@addSnapshotListener
                    AppDataStore.cacheRemoteUser(selfUser)
                    // Profile may acquire a phone after the request was accepted.
                    publishMergedRequests()
                    bumpSyncVersion()
                }
            listeners += db.collection(COL_PUBLIC_PROFILES)
                .addSnapshotListener { snap, err ->
                    if (err != null || snap == null) return@addSnapshotListener
                    val profiles = snap.documents.mapNotNull { doc ->
                        val pid = doc.getString("userId") ?: doc.id
                        if (pid == uid) return@mapNotNull null
                        User(
                            userId = pid,
                            fullName = doc.getString("fullName").orEmpty(),
                            className = doc.getString("className").orEmpty(),
                            avatarUrl = doc.getString("avatarUrl").orEmpty(),
                            greenPoints = (doc.getLong("greenPoints") ?: 50L).toInt(),
                            role = "STUDENT"
                        )
                    }
                    if (profiles.isNotEmpty()) {
                        AppDataStore.mergePublicProfilesFromRemote(profiles)
                        bumpSyncVersion()
                    }
                }
        }

        // FB-14: Chỉ Admin đọc toàn bộ `posts`; sinh viên tách query bài công khai + bài của chính mình
        if (isAdmin) {
            listeners += db.collection(COL_POSTS)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        postsLoadError = err.message ?: "Không tải được bài đăng quản trị"
                        bumpSyncVersion()
                        return@addSnapshotListener
                    }
                    if (snap == null) return@addSnapshotListener
                    val remotePosts = snap.documents.mapNotNull { documentToPost(it) }
                    AppDataStore.replacePostsFromRemote(remotePosts)
                    postsReady = true
                    postsLoadError = null
                    bumpSyncVersion()
                }
        } else {
            listeners += db.collection(COL_POSTS)
                .whereIn("postStatus", listOf(PostStatus.AVAILABLE, PostStatus.TAKEN, PostStatus.EXCHANGED))
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "Public posts listener lỗi", err)
                        postsLoadError = err.message ?: "Không tải được bài công khai"
                        bumpSyncVersion()
                        return@addSnapshotListener
                    }
                    if (snap == null) return@addSnapshotListener
                    publicPostsInitialized = true
                    publicPostsCache = snap.documents.mapNotNull { documentToPost(it) }
                    publishMergedPosts()
                }

            listeners += db.collection(COL_POSTS)
                .whereEqualTo("ownerId", uid)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "Owned posts listener lỗi", err)
                        postsLoadError = err.message ?: "Không tải được bài của tôi"
                        bumpSyncVersion()
                        return@addSnapshotListener
                    }
                    if (snap == null) return@addSnapshotListener
                    ownedPostsInitialized = true
                    ownedPostsCache = snap.documents.mapNotNull { documentToPost(it) }
                    publishMergedPosts()
                }
        }

        // FB-09: Lắng nghe contactShares chỉ cho các giao dịch ACCEPTED liên quan đến UID hiện tại
        listeners += db.collection(COL_CONTACT_SHARES)
            .whereEqualTo("ownerId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                ownedContactsCache = snap.documents.associate { it.id to extractContactShare(it) }
                publishMergedContacts()
            }
        listeners += db.collection(COL_CONTACT_SHARES)
            .whereEqualTo("requesterId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                receivedContactsCache = snap.documents.associate { it.id to extractContactShare(it) }
                publishMergedContacts()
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

    private fun documentToPost(doc: DocumentSnapshot): Post? {
        val postId = doc.getString("postId") ?: doc.id
        val title = doc.getString("title") ?: return null
        val rawImages = (doc.get("imageUrls") as? List<*>)
            ?.mapNotNull { it as? String }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val cover = doc.getString("imageUrl").orEmpty().ifBlank { rawImages.firstOrNull().orEmpty() }
        return Post(
            postId = postId,
            ownerId = doc.getString("ownerId").orEmpty(),
            ownerName = doc.getString("ownerName").orEmpty(),
            ownerClass = doc.getString("ownerClass").orEmpty(),
            ownerPhone = "", // FB-09: Không đọc SĐT công khai từ bài đăng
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
            hiddenFromStatus = doc.getString("hiddenFromStatus"),
            acceptedRequestId = doc.getString("acceptedRequestId")
        )
    }

    private fun extractContactShare(doc: DocumentSnapshot): Map<String, String> = mapOf(
        "ownerId" to doc.getString("ownerId").orEmpty(),
        "requesterId" to doc.getString("requesterId").orEmpty(),
        "ownerName" to doc.getString("ownerName").orEmpty(),
        "ownerPhone" to doc.getString("ownerPhone").orEmpty(),
        "ownerZalo" to doc.getString("ownerZalo").orEmpty(),
        "requesterName" to doc.getString("requesterName").orEmpty(),
        "requesterPhone" to doc.getString("requesterPhone").orEmpty(),
        "requesterZalo" to doc.getString("requesterZalo").orEmpty(),
        "pickupLocation" to doc.getString("pickupLocation").orEmpty()
    )

    private fun publishMergedPosts() {
        if (publicPostsInitialized && ownedPostsInitialized) {
            postsReady = true
            postsLoadError = null
        }
        val merged = (publicPostsCache + ownedPostsCache)
            .associateBy { it.postId }
            .values
            .sortedByDescending { it.createdAt }
        AppDataStore.replacePostsFromRemote(merged)
        bumpSyncVersion()
        // Resume non-atomic loser reconciliation after app restart or reconnect.
        val uid = FirebaseAuthService.getCurrentUid()
        if (uid != null) {
            merged.filter {
                it.ownerId == uid && it.postStatus in listOf(PostStatus.TAKEN, PostStatus.EXCHANGED)
                    && !it.acceptedRequestId.isNullOrBlank()
            }.forEach { post ->
                val key = "ACCEPTED:" + post.postId
                if (key !in reconciliationInFlight && key !in reconciliationDone) {
                    reconciliationInFlight.add(key)
                    FirestoreCommandService.retryReconcileAcceptedPost(
                        post.postId, requireNotNull(post.acceptedRequestId), uid
                    ) { ok ->
                        reconciliationInFlight.remove(key)
                        if (ok) reconciliationDone.add(key)
                    }
                }
            }
            // A delete commits the tombstone first. Cleanup may have failed on a prior run.
            merged.filter { it.ownerId == uid && it.postStatus == PostStatus.DELETED }
                .forEach { post ->
                    val key = "DELETED:" + post.postId
                    if (key !in reconciliationInFlight && key !in reconciliationDone) {
                        reconciliationInFlight.add(key)
                        FirestoreCommandService.retryReconcileDeletedPost(post.postId, uid) { ok ->
                            reconciliationInFlight.remove(key)
                            if (ok) reconciliationDone.add(key)
                        }
                    }
                }
        }
    }

    private fun publishMergedContacts() {
        val merged = ownedContactsCache + receivedContactsCache
        AppDataStore.replaceContactSharesFromRemote(merged)
        bumpSyncVersion()
    }

    private fun seedDefaultCategoriesIfEmpty(db: FirebaseFirestore) {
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
        batch.commit()
            .addOnSuccessListener { Log.i(TAG, "Đã seed 4 danh mục mặc định lên Firestore.") }
            .addOnFailureListener { e -> Log.w(TAG, "Seed danh mục thất bại: ${e.message}") }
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
            contactShareConsent = doc.getBoolean("contactShareConsent") == true,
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
        // Người nhận tự công bố SĐT/Zalo của CHÍNH mình sau khi được ACCEPTED.
        val uid = FirebaseAuthService.getCurrentUid()
        if (!uid.isNullOrBlank()) {
            val me = AppDataStore.registeredAccounts.firstOrNull {
                it.first.userId == uid
            }?.first
            if (me != null && me.phone.isNotBlank()) {
                merged.filter { it.requesterId == uid
                    && it.requestStatus == RequestStatus.ACCEPTED && it.contactShareConsent }
                    .forEach { req ->
                        val shared = receivedContactsCache[req.requestId]
                        if (shared?.get("requesterPhone") != me.phone
                            || shared?.get("requesterZalo") != me.zaloPhone) {
                            FirestoreCommandService.publishRequesterContact(
                                req.requestId, uid, me.phone, me.zaloPhone
                            )
                        }
                    }
            }
        }
    }

    /**
     * FB-02: Sinh viên chỉ cập nhật các trường hồ sơ cho phép (khớp firestore.rules affectedKeys),
     * đồng thời đồng bộ publicProfiles/{uid} không chứa email/SĐT.
     */
    fun syncUser(user: User) {
        val db = firestore ?: return
        val allowedProfileUpdate = mapOf(
            "fullName" to user.fullName,
            "className" to user.className,
            "phone" to user.phone,
            "zaloPhone" to user.zaloPhone,
            "avatarUrl" to user.avatarUrl,
            "updatedAt" to System.currentTimeMillis()
        )
        db.collection(COL_USERS).document(user.userId)
            .update(allowedProfileUpdate)
            .addOnFailureListener { e -> Log.w(TAG, "syncUser lỗi: ${e.message}") }
        db.collection(COL_PUBLIC_PROFILES).document(user.userId)
            .set(publicProfileToMap(user), SetOptions.merge())
            .addOnFailureListener { e -> Log.w(TAG, "syncPublicProfile lỗi: ${e.message}") }
    }

    /** Admin khóa/mở khóa tài khoản sinh viên trên Firestore. */
    fun syncAdminLockUser(userId: String, isLocked: Boolean) {
        val db = firestore ?: return
        db.collection(COL_USERS).document(userId)
            .update(
                mapOf(
                    "isLocked" to isLocked,
                    "updatedAt" to System.currentTimeMillis()
                )
            )
            .addOnFailureListener { e -> Log.w(TAG, "syncAdminLockUser lỗi: ${e.message}") }
    }

    fun syncPost(post: Post) {
        val db = firestore ?: return
        db.collection(COL_POSTS).document(post.postId)
            .set(postToMap(post), SetOptions.merge())
            .addOnFailureListener { e -> Log.w(TAG, "syncPost lỗi: ${e.message}") }
    }

    /**
     * FB-12: Xóa bài đăng đồng thời dọn các yêu cầu liên quan và gỡ khỏi danh sách yêu thích của chủ bài.
     */
    fun syncDeletePost(postId: String, ownerId: String? = null) {
        val db = firestore ?: return
        db.collection(COL_POSTS).document(postId)
            .delete()
            .addOnFailureListener { e -> Log.w(TAG, "syncDeletePost lỗi: ${e.message}") }

        db.collection(COL_REQUESTS)
            .whereEqualTo("postId", postId)
            .get()
            .addOnSuccessListener { snap ->
                if (snap.isEmpty) return@addOnSuccessListener
                val batch = db.batch()
                snap.documents.forEach { batch.delete(it.reference) }
                batch.commit()
                    .addOnFailureListener { e -> Log.w(TAG, "Dọn requests khi xóa bài lỗi: ${e.message}") }
            }

        val uid = ownerId ?: FirebaseAuthService.getCurrentUid()
        if (!uid.isNullOrBlank()) {
            removeFavoriteRemote(uid, postId)
        }
    }

    /**
     * FB-10: Transaction gửi yêu cầu với ID xác định (`req_{postId}_{requesterUid}`),
     * kiểm tra bài còn AVAILABLE trên server và tăng `requestCount` nguyên tử.
     */
    fun syncSendRequestTransaction(request: ExchangeRequest) {
        val db = firestore ?: return
        val postRef = db.collection(COL_POSTS).document(request.postId)
        val reqRef = db.collection(COL_REQUESTS).document(request.requestId)

        db.runTransaction { transaction ->
            val postSnap = transaction.get(postRef)
            val existingReq = transaction.get(reqRef)

            check(postSnap.exists()) { "Bài đăng không tồn tại trên máy chủ" }
            check(postSnap.getString("postStatus") == PostStatus.AVAILABLE) {
                "Bài đăng không còn khả dụng"
            }
            check(postSnap.getString("ownerId") != request.requesterId) {
                "Không thể tự gửi yêu cầu cho bài của chính mình"
            }
            check(!existingReq.exists()) { "Yêu cầu đã tồn tại" }

            transaction.set(reqRef, requestToMap(request))
            transaction.update(
                postRef,
                mapOf(
                    "requestCount" to FieldValue.increment(1),
                    "updatedAt" to System.currentTimeMillis()
                )
            )
            Unit
        }.addOnFailureListener { e -> Log.w(TAG, "syncSendRequestTransaction lỗi: ${e.message}") }
    }

    fun syncRequest(request: ExchangeRequest) {
        val db = firestore ?: return
        val updates = mutableMapOf<String, Any>(
            "requestStatus" to request.requestStatus,
            "updatedAt" to System.currentTimeMillis()
        )
        if (request.requestStatus == RequestStatus.REJECTED) {
            updates["rejectReason"] = request.rejectReason
        }
        db.collection(COL_REQUESTS).document(request.requestId)
            .update(updates)
            .addOnFailureListener { e -> Log.w(TAG, "syncRequest lỗi: ${e.message}") }
    }

    /** FB-11: Dùng arrayUnion/arrayRemove để tránh mất dữ liệu khi 2 thiết bị cùng sửa Favorites. */
    fun addFavoriteRemote(userId: String, postId: String) {
        val db = firestore ?: return
        db.collection(COL_FAVORITES).document(userId)
            .set(
                mapOf(
                    "userId" to userId,
                    "postIds" to FieldValue.arrayUnion(postId),
                    "updatedAt" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            )
            .addOnFailureListener { e -> Log.w(TAG, "addFavoriteRemote lỗi: ${e.message}") }
    }

    fun removeFavoriteRemote(userId: String, postId: String) {
        val db = firestore ?: return
        db.collection(COL_FAVORITES).document(userId)
            .set(
                mapOf(
                    "userId" to userId,
                    "postIds" to FieldValue.arrayRemove(postId),
                    "updatedAt" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            )
            .addOnFailureListener { e -> Log.w(TAG, "removeFavoriteRemote lỗi: ${e.message}") }
    }

    fun updateFavoriteConfirmed(userId: String, postId: String, add: Boolean,
                                onComplete: (Boolean, String?) -> Unit) {
        if (FirebaseAuthService.getCurrentUid() != userId || firestore == null) {
            onComplete(false, "Phiên Firebase không hợp lệ")
            return
        }
        val operation = if (add) FieldValue.arrayUnion(postId) else FieldValue.arrayRemove(postId)
        firestore!!.collection(COL_FAVORITES).document(userId)
            .set(mapOf("userId" to userId, "postIds" to operation,
                "updatedAt" to System.currentTimeMillis()), SetOptions.merge())
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { onComplete(false, it.message ?: "Không đồng bộ được yêu thích") }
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
     * Dùng event_key = "CREATE_POST_{postId}" để chống cộng điểm trùng.
     */
    fun syncCreatePostTransaction(post: Post, actingUserId: String, rewardPoints: Int) {
        val db = firestore ?: return
        val postRef = db.collection(COL_POSTS).document(post.postId)
        val userRef = db.collection(COL_USERS).document(actingUserId)
        val txRef = db.collection(COL_GREEN_POINTS).document("CREATE_POST_${post.postId}")

        db.runTransaction { transaction ->
            val existingTx = transaction.get(txRef)
            val userSnap = transaction.get(userRef)
            val now = System.currentTimeMillis()
            transaction.set(postRef, postToMap(post))
            if (!existingTx.exists() && userSnap.exists()) {
                val currentPoints = (userSnap.getLong("greenPoints") ?: 50L).toInt()
                transaction.update(
                    userRef,
                    mapOf(
                        "greenPoints" to (currentPoints + rewardPoints),
                        "updatedAt" to now
                    )
                )
                transaction.set(
                    txRef,
                    mapOf(
                        "transactionId" to txRef.id,
                        "userId" to actingUserId,
                        "postId" to post.postId,
                        "points" to rewardPoints,
                        "reason" to "CREATE_POST",
                        "createdAt" to now
                    )
                )
            }
            Unit
        }.addOnFailureListener { e -> Log.w(TAG, "syncCreatePostTransaction lỗi: ${e.message}") }
    }

    /**
     * FB-06 & FB-09: Transaction chấp nhận 1 người nhận duy nhất trên Cloud Firestore:
     * 1) Đọc và kiểm tra trạng thái thực trên máy chủ (post AVAILABLE, chưa có acceptedRequestId,
     *    request PENDING và thuộc đúng bài đăng, chủ bài khớp UID đang đăng nhập).
     * 2) Ghi nguyên tử: cập nhật Post (TAKEN/EXCHANGED + acceptedRequestId), Request thắng (ACCEPTED),
     *    tạo `contactShares/{requestId}` cho riêng 2 bên, và cộng +20 điểm Sống Xanh chống trùng.
     * 3) Sau khi commit, hòa giải an toàn mọi yêu cầu PENDING khác trên máy chủ.
     */
    fun syncAcceptRequestTransaction(
        post: Post,
        acceptedRequest: ExchangeRequest,
        owner: User?,
        requester: User?,
        rewardPoints: Int = 20
    ) {
        val db = firestore ?: return
        val actingUid = FirebaseAuthService.getCurrentUid() ?: post.ownerId
        val postRef = db.collection(COL_POSTS).document(post.postId)
        val winnerRef = db.collection(COL_REQUESTS).document(acceptedRequest.requestId)
        val ownerRef = db.collection(COL_USERS).document(post.ownerId)
        val contactRef = db.collection(COL_CONTACT_SHARES).document(acceptedRequest.requestId)
        val txRef = db.collection(COL_GREEN_POINTS).document("ACCEPT_REQUEST_${post.postId}")

        db.runTransaction { transaction ->
            val postSnap = transaction.get(postRef)
            val winnerSnap = transaction.get(winnerRef)
            val txSnap = transaction.get(txRef)
            val ownerSnap = transaction.get(ownerRef)

            // Xác minh toàn bộ bất biến nghiệp vụ từ trạng thái máy chủ
            check(postSnap.exists()) { "Bài đăng không tồn tại" }
            check(postSnap.getString("ownerId") == actingUid) { "Không phải chủ bài đăng" }
            check(postSnap.getString("postStatus") == PostStatus.AVAILABLE) {
                "Bài đăng đã hoàn tất hoặc bị ẩn"
            }
            check(postSnap.getString("acceptedRequestId").isNullOrBlank()) {
                "Bài đăng đã có người nhận được duyệt"
            }
            check(winnerSnap.exists()) { "Yêu cầu không tồn tại" }
            check(winnerSnap.getString("postId") == post.postId) { "Yêu cầu không thuộc bài đăng này" }
            check(winnerSnap.getString("requestStatus") == RequestStatus.PENDING) {
                "Yêu cầu không còn ở trạng thái chờ duyệt"
            }
            check(winnerSnap.getString("requesterId") != actingUid) {
                "Không thể tự duyệt yêu cầu của chính mình"
            }

            val now = System.currentTimeMillis()
            transaction.update(
                postRef,
                mapOf(
                    "postStatus" to post.postStatus,
                    "acceptedRequestId" to acceptedRequest.requestId,
                    "updatedAt" to now
                )
            )
            transaction.update(
                winnerRef,
                mapOf(
                    "requestStatus" to RequestStatus.ACCEPTED,
                    "updatedAt" to now
                )
            )
            // FB-09: Chỉ chia sẻ thông tin liên hệ trong contactShares/{requestId} sau khi ACCEPTED
            transaction.set(
                contactRef,
                mapOf(
                    "requestId" to acceptedRequest.requestId,
                    "postId" to post.postId,
                    "ownerId" to post.ownerId,
                    "requesterId" to acceptedRequest.requesterId,
                    "ownerName" to (owner?.fullName?.ifBlank { post.ownerName } ?: post.ownerName),
                    "ownerPhone" to (owner?.phone?.ifBlank { post.ownerPhone } ?: post.ownerPhone),
                    "ownerZalo" to (owner?.zaloPhone?.ifBlank { owner.phone } ?: post.ownerPhone),
                    "requesterName" to (requester?.fullName?.ifBlank { acceptedRequest.requesterName } ?: acceptedRequest.requesterName),
                    "requesterPhone" to (requester?.phone?.ifBlank { acceptedRequest.requesterPhone } ?: acceptedRequest.requesterPhone),
                    "requesterZalo" to (requester?.zaloPhone?.ifBlank { requester.phone } ?: acceptedRequest.requesterPhone),
                    "pickupLocation" to post.pickupLocation,
                    "updatedAt" to now
                )
            )
            if (!txSnap.exists() && ownerSnap.exists()) {
                val currentPoints = (ownerSnap.getLong("greenPoints") ?: 50L).toInt()
                transaction.update(
                    ownerRef,
                    mapOf(
                        "greenPoints" to (currentPoints + rewardPoints),
                        "updatedAt" to now
                    )
                )
                transaction.set(
                    txRef,
                    mapOf(
                        "transactionId" to txRef.id,
                        "userId" to post.ownerId,
                        "postId" to post.postId,
                        "points" to rewardPoints,
                        "reason" to "ACCEPT_REQUEST",
                        "createdAt" to now
                    )
                )
            }
            Unit
        }.addOnSuccessListener {
            reconcileCompetingPendingRequests(db, post.postId, acceptedRequest.requestId)
        }.addOnFailureListener { e ->
            Log.w(TAG, "syncAcceptRequestTransaction lỗi: ${e.message}")
        }
    }

    /** Hòa giải an toàn mọi yêu cầu PENDING còn lại của bài đăng trên máy chủ (có thể chạy lại an toàn). */
    private fun reconcileCompetingPendingRequests(
        db: FirebaseFirestore,
        postId: String,
        acceptedRequestId: String
    ) {
        db.collection(COL_REQUESTS)
            .whereEqualTo("ownerId", FirebaseAuthService.getCurrentUid() ?: return)
            .whereEqualTo("postId", postId)
            .whereEqualTo("requestStatus", RequestStatus.PENDING)
            .get()
            .addOnSuccessListener { snap ->
                val toReject = snap.documents.filter { it.id != acceptedRequestId }
                if (toReject.isEmpty()) return@addOnSuccessListener
                val batch = db.batch()
                val now = System.currentTimeMillis()
                toReject.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "requestStatus" to RequestStatus.REJECTED,
                            "rejectReason" to "Chủ bài đăng đã chọn trao cho sinh viên khác",
                            "updatedAt" to now
                        )
                    )
                }
                batch.commit()
                    .addOnFailureListener { e -> Log.w(TAG, "Hòa giải yêu cầu còn lại lỗi: ${e.message}") }
            }
    }

    private fun publicProfileToMap(user: User): Map<String, Any> = mapOf(
        "userId" to user.userId,
        "fullName" to user.fullName,
        "className" to user.className,
        "avatarUrl" to user.avatarUrl,
        "greenPoints" to user.greenPoints,
        "updatedAt" to System.currentTimeMillis()
    )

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

    /** FB-09: Không lưu ownerPhone vào tài liệu posts công khai trên Firestore. */
    private fun postToMap(post: Post): Map<String, Any?> = mapOf(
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
        "requestCount" to post.requestCount,
        "createdAt" to post.createdAt,
        "hiddenBy" to post.hiddenBy,
        "hiddenFromStatus" to post.hiddenFromStatus,
        "acceptedRequestId" to post.acceptedRequestId,
        "updatedAt" to System.currentTimeMillis()
    )

    /** FB-09: Không sao chép ownerPhone/requesterPhone vào requests trên Firestore; chỉ chia sẻ qua contactShares khi ACCEPTED. */
    private fun requestToMap(req: ExchangeRequest): Map<String, Any> = mapOf(
        "requestId" to req.requestId,
        "postId" to req.postId,
        "postTitle" to req.postTitle,
        "postImageUrl" to req.postImageUrl,
        "pickupLocation" to req.pickupLocation,
        "ownerId" to req.ownerId,
        "ownerName" to req.ownerName,
        "requesterId" to req.requesterId,
        "requesterName" to req.requesterName,
        "requesterStudentId" to req.requesterStudentId,
        "requesterClass" to req.requesterClass,
        "message" to req.message,
        "requestStatus" to req.requestStatus,
        "rejectReason" to req.rejectReason,
        "createdAt" to req.createdAt,
        "updatedAt" to System.currentTimeMillis()
    )
}
