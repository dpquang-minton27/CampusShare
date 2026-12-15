package com.example.baocaocuoiky.data.local

import com.example.baocaocuoiky.BuildConfig
import com.example.baocaocuoiky.data.model.*
import com.example.baocaocuoiky.data.remote.FirebaseSyncManager
import java.util.UUID
import com.example.baocaocuoiky.data.remote.FirebaseAuthService
// Đặt ngay phía trên dòng: object AppDataStore {
data class CategoryItem(
    val id: String,
    val name: String,
    val description: String,
    var isActive: Boolean = true
)

object AppDataStore {

    val registeredAccounts = mutableListOf(
        Pair(
            User(
                userId = "u1",
                fullName = "Nguyễn Tấn Thắng",
                studentId = "2415141122119",
                className = "126LTTD01",
                email = "2415141122119@sv.ute.udn.vn",
                phone = "0796658054",
                zaloPhone = "0796658054",
                greenPoints = 130,
                role = "STUDENT"
            ),
            "123456"
        ),
        Pair(
            User(
                userId = "admin1",
                fullName = "Cán Bộ Quản Trị CTSV",
                studentId = "ADMIN-UTE",
                className = "Phòng Công tác Sinh viên",
                email = "admin@ute.udn.vn",
                phone = "02363822571",
                zaloPhone = "02363822571",
                greenPoints = 999,
                role = "ADMIN"
            ),
            "admin123"
        ),
        Pair(
            User(
                userId = "u2",
                fullName = "Minh Thư",
                studentId = "2415053122001",
                className = "K25CNTT",
                email = "minhthuk25@sv.ute.udn.vn",
                phone = "0905123456",
                zaloPhone = "0905123456",
                greenPoints = 85,
                role = "STUDENT"
            ),
            "123456"
        ),
        Pair(
            User(
                userId = "u3",
                fullName = "Trần Anh",
                studentId = "2315053122088",
                className = "K24KTPM",
                email = "trananhk24@sv.ute.udn.vn",
                phone = "0796658054",
                zaloPhone = "0796658054",
                greenPoints = 120,
                role = "STUDENT"
            ),
            "123456"
        )
    )

    val posts = mutableListOf(
        Post(
            postId = "p1",
            ownerId = "u2",
            ownerName = "Trần Minh Anh",
            ownerClass = "24KTPM01 - Khoa CNS",
            ownerPhone = "0912345678",
            categoryId = "books",
            categoryName = "Giáo trình",
            title = "Giáo trình Giải tích 1 & Đại số tuyến tính",
            description = "Sách còn mới 90%, không rách trang, có ghi chú công thức ôn thi cuối kỳ. Tặng lại cho bạn khóa dưới.",
            conditionPercent = 90,
            pickupLocation = "Thư viện ĐH SPKT - Tầng 2",
            imageUrl = "https://images.unsplash.com/photo-1544716278-ca5e3f4abd8c?w=600",
            postType = PostType.GIVE_AWAY,
            postStatus = PostStatus.AVAILABLE,
            requestCount = 2
        ),
        Post(
            postId = "p2",
            ownerId = "u3",
            ownerName = "Lê Hoàng Nam",
            ownerClass = "23ĐTVT02 - Khoa Điện",
            ownerPhone = "0935112233",
            categoryId = "tech",
            categoryName = "Thiết bị điện tử",
            title = "Máy tính bỏ túi Casio fx-580VN X",
            description = "Máy chính hãng còn tem, pin mới thay, nút bấm nhạy. Muốn đổi lấy giáo trình Tiếng Anh B1 hoặc tặng bạn cần.",
            conditionPercent = 85,
            pickupLocation = "Sảnh Khu A - ĐH SPKT",
            imageUrl = "https://images.unsplash.com/photo-1587145820266-a5951ee6f620?w=600",
            postType = PostType.EXCHANGE,
            postStatus = PostStatus.AVAILABLE,
            exchangeNote = "Đổi giáo trình Tiếng Anh B1",
            requestCount = 1
        ),
        Post(
            postId = "p3",
            ownerId = "u4",
            ownerName = "Phạm Thảo Vy",
            ownerClass = "24XD01 - Khoa Xây dựng",
            ownerPhone = "0977889900",
            categoryId = "dorm",
            categoryName = "Đồ dùng KTX",
            title = "Quạt tích điện mini để bàn KTX",
            description = "Quạt 3 tốc độ gió, sạc cổng Type-C tiện lợi, chạy êm khi mất điện. Tặng bạn sinh viên ở KTX.",
            conditionPercent = 95,
            pickupLocation = "Cổng Ký túc xá UTE",
            imageUrl = "https://images.unsplash.com/photo-1618941716939-553df3c6c278?w=600",
            postType = PostType.GIVE_AWAY,
            postStatus = PostStatus.AVAILABLE,
            requestCount = 0
        ),
        Post(
            postId = "p4",
            ownerId = "u1",
            ownerName = "Nguyễn Tấn Thắng",
            ownerClass = "126LTTD01",
            ownerPhone = "0796658054",
            categoryId = "tech",
            categoryName = "Thiết bị điện tử",
            title = "Chuột không dây Logitech M185",
            description = "Chuột dùng bền, đầy đủ đầu thu USB. Mình nâng cấp chuột mới nên tặng lại cho bạn sinh viên năm nhất.",
            conditionPercent = 80,
            pickupLocation = "Căng tin trường",
            imageUrl = "https://images.unsplash.com/photo-1527864550417-7fd91fc51a46?w=600",
            postType = PostType.GIVE_AWAY,
            postStatus = PostStatus.AVAILABLE,
            requestCount = 1
        ),
        Post(
            postId = "p_demo_1",
            ownerId = "u2",
            ownerName = "Minh Thư",
            ownerClass = "K25CNTT",
            ownerPhone = "0905123456",
            categoryId = "dorm",
            categoryName = "Đồ dùng KTX",
            title = "Quạt tích điện mini",
            description = "Quạt mini 3 tốc độ, sạc USB Type-C, dùng khi mất điện rất tiện. Tặng bạn ở KTX.",
            conditionPercent = 90,
            pickupLocation = "Cổng KTX UTE",
            imageUrl = "https://images.unsplash.com/photo-1618941716939-553df3c6c278?w=600",
            postType = PostType.GIVE_AWAY,
            postStatus = PostStatus.AVAILABLE,
            requestCount = 1
        ),
        Post(
            postId = "p_demo_2",
            ownerId = "u3",
            ownerName = "Trần Anh",
            ownerClass = "K24KTPM",
            ownerPhone = "0796658054",
            categoryId = "books",
            categoryName = "Giáo trình",
            title = "Sách Giải Tích 1",
            description = "Giáo trình Giải Tích 1 năm nhất, có ghi chú đầy đủ. Đã trao cho sinh viên.",
            conditionPercent = 85,
            pickupLocation = "Thư viện trường",
            imageUrl = "https://images.unsplash.com/photo-1544716278-ca5e3f4abd8c?w=600",
            postType = PostType.GIVE_AWAY,
            postStatus = PostStatus.TAKEN,
            requestCount = 1
        ),
        Post(
            postId = "p_demo_3",
            ownerId = "u2",
            ownerName = "Minh Thư",
            ownerClass = "K25CNTT",
            ownerPhone = "0905123456",
            categoryId = "tech",
            categoryName = "Thiết bị điện tử",
            title = "Máy tính Casio fx-570",
            description = "Máy tính bỏ túi Casio fx-570VN Plus, còn mới, tặng sinh viên năm nhất.",
            conditionPercent = 95,
            pickupLocation = "Căng tin trường",
            imageUrl = "https://images.unsplash.com/photo-1587145820266-a5951ee6f620?w=600",
            postType = PostType.GIVE_AWAY,
            postStatus = PostStatus.AVAILABLE,
            requestCount = 1
        )
    )

    private val favoritesByUser = mutableMapOf(
        "u1" to mutableSetOf("p1")
    )

    // Có sẵn 1 yêu cầu từ sinh viên khác gửi đến bài p4 của u1 để test tab "Nhận được"
    val requests = mutableListOf(
        ExchangeRequest(
            requestId = "req_demo_1",
            postId = "p4",
            postTitle = "Chuột không dây Logitech M185",
            postImageUrl = "https://images.unsplash.com/photo-1527864550417-7fd91fc51a46?w=600",
            pickupLocation = "Căng tin trường",
            ownerId = "u1",
            ownerName = "Nguyễn Tấn Thắng",
            ownerPhone = "0796658054",
            requesterId = "u2",
            requesterName = "Trần Minh Anh",
            requesterStudentId = "2415053122108",
            requesterClass = "24KTPM01",
            requesterPhone = "0912345678",
            message = "Em chào anh Thắng, em năm nhất chưa có chuột học thực hành ạ. Em có thể nhận ở căng tin vào 11h30 trưa nay được không ạ?",
            requestStatus = RequestStatus.PENDING,
            createdAt = System.currentTimeMillis() - 45 * 60 * 1000L
        ),
        // 3 yêu cầu u1 đã gửi (PENDING, ACCEPTED, REJECTED)
        ExchangeRequest(
            requestId = "req_sent_1",
            postId = "p_demo_1",
            postTitle = "Quạt tích điện mini",
            postImageUrl = "https://images.unsplash.com/photo-1618941716939-553df3c6c278?w=600",
            pickupLocation = "Cổng KTX UTE",
            ownerId = "u2",
            ownerName = "Minh Thư",
            ownerPhone = "0905123456",
            requesterId = "u1",
            requesterName = "Nguyễn Tấn Thắng",
            requesterStudentId = "2415141122119",
            requesterClass = "126LTTD01",
            requesterPhone = "0796658054",
            message = "Em ở KTX phòng 304, mất điện thường xuyên nên rất cần quạt tích điện ạ. Em có thể nhận chiều nay được không ạ?",
            requestStatus = RequestStatus.PENDING,
            createdAt = System.currentTimeMillis() - 2 * 60 * 60 * 1000L
        ),
        ExchangeRequest(
            requestId = "req_sent_2",
            postId = "p_demo_2",
            postTitle = "Sách Giải Tích 1",
            postImageUrl = "https://images.unsplash.com/photo-1544716278-ca5e3f4abd8c?w=600",
            pickupLocation = "Thư viện trường",
            ownerId = "u3",
            ownerName = "Trần Anh",
            ownerPhone = "0796658054",
            requesterId = "u1",
            requesterName = "Nguyễn Tấn Thắng",
            requesterStudentId = "2415141122119",
            requesterClass = "126LTTD01",
            requesterPhone = "0796658054",
            message = "Kỳ này em học môn này, em xin sách để ôn thi cuối kỳ ạ. Em cảm ơn anh nhiều!",
            requestStatus = RequestStatus.ACCEPTED,
            createdAt = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        ),
        ExchangeRequest(
            requestId = "req_sent_3",
            postId = "p_demo_3",
            postTitle = "Máy tính Casio fx-570",
            postImageUrl = "https://images.unsplash.com/photo-1587145820266-a5951ee6f620?w=600",
            pickupLocation = "Căng tin trường",
            ownerId = "u2",
            ownerName = "Minh Thư",
            ownerPhone = "0905123456",
            requesterId = "u1",
            requesterName = "Nguyễn Tấn Thắng",
            requesterStudentId = "2415141122119",
            requesterClass = "126LTTD01",
            requesterPhone = "0796658054",
            message = "Em xin máy tính để học toán ạ",
            requestStatus = RequestStatus.REJECTED,
            rejectReason = "Em đã trao cho bạn cần hơn rồi ạ",
            createdAt = System.currentTimeMillis() - 3 * 24 * 60 * 60 * 1000L
        ),
        // 1 yêu cầu u3 gửi tới bài đăng của u1
        ExchangeRequest(
            requestId = "req_recv_1",
            postId = "p4",
            postTitle = "Chuột không dây Logitech M185",
            postImageUrl = "https://images.unsplash.com/photo-1527864550417-7fd91fc51a46?w=600",
            pickupLocation = "Căng tin trường",
            ownerId = "u1",
            ownerName = "Nguyễn Tấn Thắng",
            ownerPhone = "0796658054",
            requesterId = "u3",
            requesterName = "Trần Anh",
            requesterStudentId = "2315053122088",
            requesterClass = "K24KTPM",
            requesterPhone = "0796658054",
            message = "Em đang học môn lập trình kỳ 1, chưa có chuột để làm bài thực hành. Em có thể nhận chuột này được không ạ?",
            requestStatus = RequestStatus.PENDING,
            createdAt = System.currentTimeMillis() - 30 * 60 * 1000L
        )
    )


    fun login(email: String, password: String): User? {

        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) {
            return null
        }

        if (password.isBlank()) {
            return null
        }

        return registeredAccounts.firstOrNull {
            it.first.email.equals(
                email.trim(),
                ignoreCase = true
            ) &&
                    it.second == password
        }?.first
    }



    fun register(newUser: User, password: String): Boolean {

        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) {
            return false
        }

        val exists = registeredAccounts.any {
            it.first.email.equals(
                newUser.email,
                ignoreCase = true
            )
        }

        if (exists) return false

        registeredAccounts.add(newUser to password)

        return true
    }


    fun updateUser(updated: User) {
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase") return
        val index = registeredAccounts.indexOfFirst { it.first.userId == updated.userId }
        if (index != -1) {
            val oldPass = registeredAccounts[index].second
            registeredAccounts[index] = Pair(updated, oldPass)
            FirebaseSyncManager.syncUser(updated)
        }
    }

    fun isUserLocked(userId: String): Boolean {
        if (userId.isBlank()) return true
        val user = registeredAccounts.firstOrNull { it.first.userId == userId }?.first ?: return true
        return user.isLocked
    }

    fun normalizeCategoryId(categoryId: String?): String? {
        return when (categoryId?.trim()?.lowercase()) {
            null, "" -> null
            "personal" -> "study"
            else -> categoryId.trim().lowercase()
        }
    }

    fun getFavoritePostIds(userId: String): Set<String> {
        if (userId.isBlank()) return emptySet()
        return favoritesByUser[userId]?.toSet().orEmpty()
    }

    fun isFavorite(userId: String, postId: String): Boolean {
        if (userId.isBlank()) return false
        return favoritesByUser[userId]?.contains(postId) == true
    }

    // FB-09: Cache thông tin liên hệ đã được chia sẻ có kiểm soát cho các giao dịch ACCEPTED
    private val contactSharesByRequest = mutableMapOf<String, Map<String, String>>()

    fun addFavorite(userId: String, postId: String) {
        if (userId.isBlank() || postId.isBlank()) return
        if (posts.none { it.postId == postId }) return
        val userFavs = favoritesByUser.getOrPut(userId) { mutableSetOf() }
        userFavs.add(postId)
        FirebaseSyncManager.addFavoriteRemote(userId, postId)
    }

    fun removeFavorite(userId: String, postId: String) {
        if (userId.isBlank()) return
        val userFavs = favoritesByUser[userId] ?: return
        userFavs.remove(postId)
        FirebaseSyncManager.removeFavoriteRemote(userId, postId)
    }

    fun toggleFavorite(userId: String, postId: String): Boolean {
        if (userId.isBlank() || postId.isBlank()) return false
        val userFavs = favoritesByUser.getOrPut(userId) { mutableSetOf() }
        val added = if (userFavs.contains(postId)) {
            userFavs.remove(postId)
            FirebaseSyncManager.removeFavoriteRemote(userId, postId)
            false
        } else {
            if (posts.none { it.postId == postId }) return false
            userFavs.add(postId)
            FirebaseSyncManager.addFavoriteRemote(userId, postId)
            true
        }
        return added
    }

    @Synchronized
    fun sendRequest(post: Post, requester: User, message: String): ExchangeRequest? {
        return sendRequestById(post.postId, requester.userId, message)
    }

    /** Đọc lại bài đăng & người dùng mới nhất từ store để tránh dùng đối tượng Post cũ từ UI */
    @Synchronized
    fun sendRequestById(postId: String, actingUserId: String, message: String): ExchangeRequest? {
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) return null
        val cleanMessage = message.trim()
        if (postId.isBlank() || actingUserId.isBlank() || cleanMessage.length !in 1..200) return null
        val pIdx = posts.indexOfFirst { it.postId == postId }
        if (pIdx == -1) return null
        val post = posts[pIdx]
        val requester = registeredAccounts.firstOrNull { it.first.userId == actingUserId }?.first ?: return null
        if (requester.isLocked) return null

        val alreadySent = requests.any { it.postId == post.postId && it.requesterId == requester.userId }
        if (alreadySent || post.ownerId == requester.userId || post.postStatus != PostStatus.AVAILABLE) {
            return null
        }
        // FB-10: ID yêu cầu xác định theo (postId, requesterId) để chống gửi trùng ở cả client lẫn Firestore
        val req = ExchangeRequest(
            requestId = "req_${post.postId}_${requester.userId}",
            postId = post.postId,
            postTitle = post.title,
            postImageUrl = post.imageUrl,
            pickupLocation = post.pickupLocation,
            ownerId = post.ownerId,
            ownerName = post.ownerName,
            ownerPhone = post.ownerPhone,
            requesterId = requester.userId,
            requesterName = requester.fullName,
            requesterStudentId = requester.studentId,
            requesterClass = requester.className,
            requesterPhone = requester.phone,
            message = cleanMessage,
            requestStatus = RequestStatus.PENDING
        )
        requests.add(0, req)
        val updatedPost = post.copy(requestCount = post.requestCount + 1)
        posts[pIdx] = updatedPost
        FirebaseSyncManager.syncSendRequestTransaction(req)
        return req
    }

    @Synchronized
    fun getAuthorizedContact(requestId: String, actingUserId: String): ContactInfo? {
        if (requestId.isBlank() || actingUserId.isBlank()) return null
        val req = requests.firstOrNull { it.requestId == requestId } ?: return null
        if (req.requestStatus != RequestStatus.ACCEPTED) return null
        val isOwner = req.ownerId == actingUserId
        val isRequester = req.requesterId == actingUserId
        if (!isOwner && !isRequester) return null

        val partnerId = if (isOwner) req.requesterId else req.ownerId
        val shared = contactSharesByRequest[requestId]
        val partnerUser = registeredAccounts.firstOrNull { it.first.userId == partnerId }?.first
        val sharedPhone = if (isOwner) shared?.get("requesterPhone") else shared?.get("ownerPhone")
        val sharedZalo = if (isOwner) shared?.get("requesterZalo") else shared?.get("ownerZalo")
        val sharedName = if (isOwner) shared?.get("requesterName") else shared?.get("ownerName")
        val fallbackPhone = if (isOwner) req.requesterPhone else req.ownerPhone

        // In Firebase mode ONLY contactShares is authoritative; do not infer a
        // partner phone from cached private users or historical Request fields.
        val cloudMode = BuildConfig.CAMPUSSHARE_BACKEND == "firebase"
        val phone = sharedPhone?.trim()?.ifBlank { null }
            ?: if (cloudMode) null else (partnerUser?.phone?.trim()?.ifBlank { null }
                ?: fallbackPhone.trim().ifBlank { null })
        val zalo = sharedZalo?.trim()?.ifBlank { null }
            ?: if (cloudMode) null else (partnerUser?.zaloPhone?.trim()?.ifBlank { null } ?: phone)
        val partnerName = sharedName?.trim()?.ifBlank { null }
            ?: partnerUser?.fullName?.ifBlank { null }
            ?: if (isOwner) req.requesterName else req.ownerName
        val roleLabel = if (isOwner) {
            "Người nhận được duyệt • Điểm hẹn: ${req.pickupLocation}"
        } else {
            "Chủ bài đăng đã duyệt • Điểm hẹn: ${req.pickupLocation}"
        }
        return ContactInfo(
            userId = partnerId,
            fullName = partnerName,
            phone = phone,
            zalo = zalo,
            roleLabel = roleLabel,
            pickupLocation = req.pickupLocation
        )
    }

    @Synchronized
    fun createPostAndAwardPoints(
        post: Post,
        actingUserId: String,
        rewardPoints: Int = 10
    ): Int? {
        // Không ghi dữ liệu local trước khi transaction Firebase xác nhận.
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) return null
        if (actingUserId.isBlank() || post.postId.isBlank() || post.ownerId != actingUserId) return null
        if (post.postStatus != PostStatus.PENDING) return null
        // Chống cộng điểm trùng nếu postId đã tồn tại
        if (posts.any { it.postId == post.postId }) return null
        val ownerIdx = registeredAccounts.indexOfFirst { it.first.userId == actingUserId }
        if (ownerIdx == -1) return null
        val (owner, pass) = registeredAccounts[ownerIdx]
        if (owner.isLocked) return null

        val normalizedCategory = normalizeCategoryId(post.categoryId) ?: post.categoryId
        val categoryName = post.categoryName.ifBlank {
            categories.firstOrNull { it.id == normalizedCategory }?.name ?: ""
        }
        val savedPost = post.copy(
            categoryId = normalizedCategory,
            categoryName = categoryName
        )
        posts.add(0, savedPost)
        val updatedOwner = owner.copy(greenPoints = owner.greenPoints + rewardPoints)
        registeredAccounts[ownerIdx] = updatedOwner to pass
        FirebaseSyncManager.syncCreatePostTransaction(savedPost, actingUserId, rewardPoints)
        return updatedOwner.greenPoints
    }

    @Synchronized
    fun cancelRequest(requestId: String, actingUserId: String): Boolean {
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase") return false
        if (actingUserId.isBlank() || isUserLocked(actingUserId)) return false
        val idx = requests.indexOfFirst { it.requestId == requestId }
        if (idx == -1) return false
        val req = requests[idx]
        if (req.requesterId != actingUserId) return false
        if (req.requestStatus != RequestStatus.PENDING) return false
        val cancelled = req.copy(requestStatus = RequestStatus.CANCELLED)
        requests[idx] = cancelled
        // requestCount biểu thị TỔNG yêu cầu đã gửi, không giảm khi CANCELLED.
        // Tránh ghi đè Post bằng snapshot cũ và tránh hai thao tác ghi rời rạc.
        FirebaseSyncManager.syncRequest(cancelled)
        return true
    }

    @Synchronized
    fun rejectRequest(
        requestId: String,
        reason: String = "Chủ bài đăng đã từ chối",
        actingUserId: String
    ): Boolean {
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase") return false
        if (actingUserId.isBlank() || isUserLocked(actingUserId)) return false
        val idx = requests.indexOfFirst { it.requestId == requestId }
        if (idx == -1) return false
        val req = requests[idx]
        if (req.ownerId != actingUserId) return false
        if (req.requestStatus != RequestStatus.PENDING) return false
        val rejected = req.copy(
            requestStatus = RequestStatus.REJECTED,
            rejectReason = reason
        )
        requests[idx] = rejected
        FirebaseSyncManager.syncRequest(rejected)
        return true
    }

    /** Chấp nhận 1 người nhận duy nhất: khóa bài đăng, từ chối các yêu cầu còn lại và cộng +20 Điểm Sống Xanh cho chủ bài */
    @Synchronized
    fun acceptRequest(postId: String, requestId: String, actingUserId: String): Boolean {
        // Luồng Firebase phải đi qua RequestRepository.acceptRequestConfirmed().
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) return false
        if (actingUserId.isBlank() || isUserLocked(actingUserId)) return false
        val winner = requests.firstOrNull { it.requestId == requestId && it.postId == postId } ?: return false
        val postIdx = posts.indexOfFirst { it.postId == postId }
        if (postIdx == -1) return false

        val post = posts[postIdx]
        if (post.ownerId != actingUserId) return false
        if (post.postStatus != PostStatus.AVAILABLE || !post.acceptedRequestId.isNullOrBlank() || winner.requestStatus != RequestStatus.PENDING) {
            return false
        }

        val nextPostStatus = if (post.postType == PostType.GIVE_AWAY) {
            PostStatus.TAKEN
        } else {
            PostStatus.EXCHANGED
        }
        val updatedPost = post.copy(
            postStatus = nextPostStatus,
            acceptedRequestId = requestId
        )
        posts[postIdx] = updatedPost

        for (i in requests.indices) {
            val item = requests[i]
            if (item.postId == postId) {
                if (item.requestId == requestId) {
                    requests[i] = item.copy(requestStatus = RequestStatus.ACCEPTED)
                } else if (item.requestStatus == RequestStatus.PENDING) {
                    requests[i] = item.copy(
                        requestStatus = RequestStatus.REJECTED,
                        rejectReason = "Chủ bài đăng đã chọn trao cho sinh viên khác"
                    )
                }
            }
        }

        val ownerIdx = registeredAccounts.indexOfFirst { it.first.userId == post.ownerId }
        val ownerUser = if (ownerIdx != -1) {
            val (owner, pass) = registeredAccounts[ownerIdx]
            val updatedOwner = owner.copy(greenPoints = owner.greenPoints + 20)
            registeredAccounts[ownerIdx] = updatedOwner to pass
            updatedOwner
        } else null
        val requesterUser = registeredAccounts.firstOrNull { it.first.userId == winner.requesterId }?.first

        FirebaseSyncManager.syncAcceptRequestTransaction(
            post = updatedPost,
            acceptedRequest = winner,
            owner = ownerUser,
            requester = requesterUser,
            rewardPoints = 20
        )
        return true
    }

    val categories = mutableListOf(
        CategoryItem("books", "Giáo trình", "Sách giáo khoa, tài liệu ôn thi, đề cương các khoa"),
        CategoryItem("tech", "Thiết bị điện tử", "Máy tính bỏ túi, chuột, tai nghe, cáp sạc"),
        CategoryItem("dorm", "Đồ dùng KTX", "Quạt mini, đèn bàn, kệ sách, đồ sinh hoạt"),
        CategoryItem("study", "Dụng cụ học tập", "Balo, thước kỹ thuật, bảng vẽ, dụng cụ thực hành")
    )

    fun isActiveAdmin(userId: String): Boolean {
        if (userId.isBlank()) return false
        return registeredAccounts.any { (user, _) ->
            user.userId == userId && user.role == "ADMIN" && !user.isLocked
        }
    }

    @Synchronized
    fun hidePostByOwner(postId: String, actingUserId: String): Boolean {
        if (actingUserId.isBlank() || isUserLocked(actingUserId)) return false
        val idx = posts.indexOfFirst { it.postId == postId }
        if (idx == -1) return false
        val old = posts[idx]
        if (old.ownerId != actingUserId) return false
        if (old.postStatus != PostStatus.AVAILABLE && old.postStatus != PostStatus.PENDING) return false
        val updated = old.copy(
            postStatus = PostStatus.HIDDEN,
            hiddenBy = "OWNER",
            hiddenFromStatus = old.postStatus
        )
        posts[idx] = updated
        FirebaseSyncManager.syncPost(updated)
        return true
    }

    @Synchronized
    fun restorePostByOwner(postId: String, actingUserId: String): Boolean {
        if (actingUserId.isBlank() || isUserLocked(actingUserId)) return false
        val idx = posts.indexOfFirst { it.postId == postId }
        if (idx == -1) return false
        val old = posts[idx]
        if (old.ownerId != actingUserId) return false
        if (old.postStatus != PostStatus.HIDDEN) return false
        // Chủ bài không được tự mở lại bài bị Admin ẩn vì vi phạm
        if (old.hiddenBy == "ADMIN") return false
        val restoredStatus = when (old.hiddenFromStatus) {
            PostStatus.PENDING -> PostStatus.PENDING
            else -> PostStatus.AVAILABLE
        }
        val updated = old.copy(
            postStatus = restoredStatus,
            hiddenBy = null,
            hiddenFromStatus = null
        )
        posts[idx] = updated
        FirebaseSyncManager.syncPost(updated)
        return true
    }

    @Synchronized
    fun adminToggleHidePost(postId: String, actingAdminId: String): Post? {
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase") return null
        if (!isActiveAdmin(actingAdminId)) return null
        val idx = posts.indexOfFirst { it.postId == postId }
        if (idx == -1) return null
        val old = posts[idx]
        if (old.postStatus in listOf(PostStatus.TAKEN, PostStatus.EXCHANGED, PostStatus.DELETED)) return null
        if (old.postStatus == PostStatus.HIDDEN &&
            old.hiddenFromStatus !in listOf(PostStatus.PENDING, PostStatus.AVAILABLE)) return null
        val updated = if (old.postStatus == PostStatus.HIDDEN) {
            val restoredStatus = when (old.hiddenFromStatus) {
                PostStatus.PENDING -> PostStatus.PENDING
                else -> PostStatus.AVAILABLE
            }
            old.copy(
                postStatus = restoredStatus,
                hiddenBy = null,
                hiddenFromStatus = null
            )
        } else {
            old.copy(
                postStatus = PostStatus.HIDDEN,
                hiddenBy = "ADMIN",
                hiddenFromStatus = old.postStatus
            )
        }
        posts[idx] = updated
        FirebaseSyncManager.syncPost(updated)
        return updated
    }

    @Synchronized
    fun deletePostByOwner(postId: String, actingUserId: String): Boolean {
        if (actingUserId.isBlank() || isUserLocked(actingUserId)) return false
        val index = posts.indexOfFirst { it.postId == postId }
        if (index < 0) return false
        val current = posts[index]
        if (current.ownerId != actingUserId ||
            current.postStatus !in listOf(PostStatus.PENDING, PostStatus.AVAILABLE, PostStatus.HIDDEN) ||
            !current.acceptedRequestId.isNullOrBlank()) return false
        val deleted = current.copy(postStatus = PostStatus.DELETED)
        posts[index] = deleted
        for (i in requests.indices) {
            val request = requests[i]
            if (request.postId == postId && request.requestStatus == RequestStatus.PENDING) {
                requests[i] = request.copy(
                    requestStatus = RequestStatus.REJECTED,
                    rejectReason = "Bài đăng đã bị tác giả xóa"
                )
            }
        }
        // Preserve favorites and historical requests; public views exclude DELETED.
        FirebaseSyncManager.syncPost(deleted)
        return true
    }

    @Synchronized
    fun adminDeletePost(postId: String, actingAdminId: String): Boolean {
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase" || !isActiveAdmin(actingAdminId)) return false
        // Admin moderation is soft hide, never a physical removal of request history.
        val existing = posts.firstOrNull { it.postId == postId } ?: return false
        if (existing.postStatus !in listOf(PostStatus.PENDING, PostStatus.AVAILABLE)) return false
        return adminToggleHidePost(postId, actingAdminId)?.postStatus == PostStatus.HIDDEN
    }

    fun addCategory(name: String, description: String): CategoryItem {
        val item = CategoryItem(
            id = "cat_${System.currentTimeMillis().toString().takeLast(4)}",
            name = name.trim(),
            description = description.trim().ifBlank { "Danh mục đồ dùng sinh viên UTE" }
        )
        categories.add(item)
        return item
    }

    fun findUserByStudentIdOrEmail(input: String): User? {
        val key = input.trim().lowercase()
        return registeredAccounts.firstOrNull { (user, _) ->
            user.studentId.lowercase() == key || user.email.lowercase() == key
        }?.first
    }

    fun updatePassword(userId: String, newPassword: String): Boolean {
        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) {
            return false
        }
        val idx = registeredAccounts.indexOfFirst { it.first.userId == userId }
        if (idx != -1) {
            val user = registeredAccounts[idx].first
            registeredAccounts[idx] = user to newPassword
            return true
        }
        return false
    }

    @Synchronized
    fun adminApprovePost(postId: String, actingAdminId: String): Boolean {
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase") return false
        if (!isActiveAdmin(actingAdminId)) return false
        val idx = posts.indexOfFirst { it.postId == postId }
        if (idx == -1) return false
        if (posts[idx].postStatus != PostStatus.PENDING) return false
        val updated = posts[idx].copy(postStatus = PostStatus.AVAILABLE)
        posts[idx] = updated
        FirebaseSyncManager.syncPost(updated)
        return true
    }

    @Synchronized
    fun adminToggleLockUser(userId: String, actingAdminId: String): Boolean? {
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase") return null
        if (!isActiveAdmin(actingAdminId)) return null
        val idx = registeredAccounts.indexOfFirst { it.first.userId == userId }
        if (idx == -1) return null
        val (user, pass) = registeredAccounts[idx]
        if (user.role == "ADMIN") return null
        val updated = user.copy(isLocked = !user.isLocked)
        registeredAccounts[idx] = updated to pass
        FirebaseSyncManager.syncAdminLockUser(userId, updated.isLocked)
        return updated.isLocked
    }

    // ---- Đồng bộ dữ liệu từ Cloud Firestore (Realtime Listeners) ----
    @Synchronized
    internal fun clearFirebaseCache() {
        registeredAccounts.clear()
        posts.clear()
        requests.clear()
        favoritesByUser.clear()
        contactSharesByRequest.clear()
    }

    @Synchronized
    internal fun mergePublicProfilesFromRemote(profiles: List<User>) {
        profiles.forEach { profile ->
            val idx = registeredAccounts.indexOfFirst { it.first.userId == profile.userId }
            if (idx != -1) {
                val (existing, pass) = registeredAccounts[idx]
                registeredAccounts[idx] = existing.copy(
                    fullName = profile.fullName.ifBlank { existing.fullName },
                    className = profile.className.ifBlank { existing.className },
                    avatarUrl = profile.avatarUrl.ifBlank { existing.avatarUrl },
                    greenPoints = profile.greenPoints
                ) to pass
            } else {
                registeredAccounts.add(profile to "")
            }
        }
    }

    @Synchronized
    internal fun replaceContactSharesFromRemote(remote: Map<String, Map<String, String>>) {
        contactSharesByRequest.clear()
        contactSharesByRequest.putAll(remote)
    }


    @Synchronized
    internal fun cacheRemoteUser(user: User) {
        val index = registeredAccounts.indexOfFirst {
            it.first.userId == user.userId
        }

        if (index >= 0) {
            registeredAccounts[index] = user to ""
        } else {
            registeredAccounts.add(user to "")
        }
    }

    @Synchronized
    internal fun replaceUsersFromRemote(
        remoteUsers: List<User>
    ) {
        registeredAccounts.clear()

        remoteUsers.forEach { user ->
            registeredAccounts.add(user to "")
        }
    }


    @Synchronized
    internal fun replaceCategoriesFromRemote(remote: List<CategoryItem>) {
        categories.clear()
        categories.addAll(remote)
    }

    @Synchronized
    internal fun mergeUsersFromRemote(remoteUsers: List<User>) {
        remoteUsers.forEach { remote ->
            val idx = registeredAccounts.indexOfFirst { it.first.userId == remote.userId }
            if (idx != -1) {
                val existingPass = registeredAccounts[idx].second
                registeredAccounts[idx] = remote to existingPass
            } else {
                registeredAccounts.add(remote to "")
            }
        }
    }

    @Synchronized
    internal fun replacePostsFromRemote(remote: List<Post>) {
        posts.clear()
        posts.addAll(remote)
    }

    @Synchronized
    internal fun replaceRequestsFromRemote(remote: List<ExchangeRequest>) {
        requests.clear()
        requests.addAll(remote)
    }

    @Synchronized
    internal fun replaceFavoritesFromRemote(remote: Map<String, MutableSet<String>>) {
        favoritesByUser.clear()
        remote.forEach { (uid, ids) ->
            favoritesByUser[uid] = ids.toMutableSet()
        }
    }

    init {
        // Tài khoản Admin
        if (registeredAccounts.none { it.first.role == "ADMIN" }) {
            registeredAccounts.add(
                User(
                    userId = "admin_1",
                    fullName = "Quản Trị Viên UTE",
                    studentId = "ADMIN",
                    className = "Phòng CTSV",
                    email = "admin@ute.udn.vn",
                    phone = "02363822571",
                    zaloPhone = "02363822571",
                    greenPoints = 999,
                    role = "ADMIN"
                ) to "admin123"
            )
        }

        // Tài khoản sinh viên bị khóa mẫu (để test lọc "Đã khóa" & nút "Mở khóa")
        if (registeredAccounts.none { it.first.userId == "u_locked" }) {
            registeredAccounts.add(
                User(
                    userId = "u_locked",
                    fullName = "Lê Văn Hoàng",
                    studentId = "2315053122045",
                    className = "23T2",
                    email = "2315053122045@sv.ute.udn.vn",
                    phone = "0905999888",
                    zaloPhone = "0905999888",
                    greenPoints = 10,
                    role = "STUDENT",
                    isLocked = true
                ) to "123456"
            )
        }

        // Bài đăng đang CHỜ DUYỆT mẫu (để test nút "Duyệt bài" và "Gỡ bài")
        if (posts.none { it.postId == "p_pending_1" }) {
            posts.add(
                0,
                Post(
                    postId = "p_pending_1",
                    ownerId = "u1",
                    ownerName = "Nguyễn Tấn Thắng",
                    categoryId = "books",
                    title = "Giáo trình Lập trình Android cơ bản",
                    description = "Sách còn mới, không rách trang, có ghi chú bài tập chương 1-5. Tặng lại cho bạn sinh viên khóa dưới cần học môn này.",
                    conditionPercent = 90,
                    postType = PostType.GIVE_AWAY,
                    postStatus = PostStatus.PENDING,
                    pickupLocation = "Sảnh Khu A UTE",
                    imageUrl = "https://images.unsplash.com/photo-1532012197267-da84d127e765?w=500",
                    createdAt = System.currentTimeMillis() - 10 * 60000L
                )
            )
        }
    }
}