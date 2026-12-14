package com.example.baocaocuoiky.data.local

import com.example.baocaocuoiky.data.model.*
import android.content.Context
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID


data class CategoryItem(
    val id: String,
    val name: String,
    val description: String,
    var isActive: Boolean = true
)

object AppDataStore {
    private const val TAG = "AppDataStore"
    @Volatile private var localDatabase: LocalDatabase? = null
    private var lastKnownGoodSnapshot: String? = null
    private val encodedPasswords = mutableMapOf<String, String>()
    private val _changeVersion = MutableLiveData(0L)
    val changeVersion: LiveData<Long> = _changeVersion

    @Synchronized
    fun initialize(context: Context) {
        if (localDatabase != null) return
        val database = LocalDatabase(context.applicationContext)
        localDatabase = database
        val candidates = database.loadSnapshots()
        var restoredIndex = -1
        for ((index, candidate) in candidates.withIndex()) {
            try {
                restoreState(JSONObject(candidate))
                lastKnownGoodSnapshot = candidate
                restoredIndex = index
                break
            } catch (error: Exception) {
                Log.w(TAG, "Không thể đọc snapshot Local; thử bản sao lưu: ${error.message}")
            }
        }
        val restored = restoredIndex >= 0
        if (!restored && candidates.isNotEmpty()) {
            Log.e(TAG, "Snapshot Local và bản sao lưu không hợp lệ; khởi tạo dữ liệu mẫu.")
        }
        val needsPasswordMigration = registeredAccounts.any { !LocalPasswordHasher.isEncoded(it.second) }
        if (!restored || restoredIndex > 0 || needsPasswordMigration) persist()
    }

    @Synchronized
    fun persist(): Boolean {
        val store = localDatabase ?: return true
        return try {
            val root = JSONObject()
                .put("schemaVersion", 1)
                .put("users", JSONArray().apply {
                    registeredAccounts.forEach { (user, password) ->
                        val encoded = encodedPasswords[user.userId]
                            ?: LocalPasswordHasher.encode(password).also { encodedPasswords[user.userId] = it }
                        put(userToJson(user).put("password", encoded))
                    }
                })
                .put("posts", JSONArray().apply { posts.forEach { put(postToJson(it)) } })
                .put("requests", JSONArray().apply { requests.forEach { put(requestToJson(it)) } })
                .put("categories", JSONArray().apply { categories.forEach { put(categoryToJson(it)) } })
                .put("favorites", JSONObject().apply { favoritesByUser.forEach { (id, ids) -> put(id, JSONArray(ids.toList())) } })
            val snapshot = root.toString()
            val saved = store.saveSnapshot(snapshot, lastKnownGoodSnapshot)
            if (saved) {
                lastKnownGoodSnapshot = snapshot
                _changeVersion.postValue((_changeVersion.value ?: 0L) + 1L)
            } else {
                Log.e(TAG, "Không thể ghi dữ liệu CampusShare vào SQLite.")
            }
            saved
        } catch (error: Exception) {
            Log.e(TAG, "Lỗi khi lưu dữ liệu cục bộ.", error); false
        }
    }

    private fun restoreState(root: JSONObject) {
        root.optJSONArray("users")?.takeIf { it.length() > 0 }?.let { array ->
            val restored = mutableListOf<Pair<User, String>>()
            encodedPasswords.clear()
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index); val user = userFromJson(item)
                val password = item.optString("password", "")
                if (LocalPasswordHasher.isEncoded(password)) encodedPasswords[user.userId] = password
                restored += user to password
            }
            registeredAccounts.clear(); registeredAccounts.addAll(restored)
        }
        root.optJSONArray("posts")?.let { a -> val x=(0 until a.length()).map { postFromJson(a.getJSONObject(it)) }; posts.clear(); posts.addAll(x) }
        root.optJSONArray("requests")?.let { a -> val x=(0 until a.length()).map { requestFromJson(a.getJSONObject(it)) }; requests.clear(); requests.addAll(x) }
        root.optJSONArray("categories")?.let { a -> val x=(0 until a.length()).map { categoryFromJson(a.getJSONObject(it)) }; categories.clear(); categories.addAll(x) }
        root.optJSONObject("favorites")?.let { saved ->
            favoritesByUser.clear()
            val keys=saved.keys()
            while(keys.hasNext()) { val id=keys.next(); val a=saved.optJSONArray(id) ?: JSONArray()
                favoritesByUser[id]=(0 until a.length()).mapNotNull { a.optString(it).takeIf { v -> v.isNotBlank() } }.toMutableSet()
            }
        }
    }

    private fun userToJson(u: User)=JSONObject().apply {
        put("userId",u.userId);put("fullName",u.fullName);put("studentId",u.studentId);put("className",u.className)
        put("email",u.email);put("phone",u.phone);put("zaloPhone",u.zaloPhone);put("greenPoints",u.greenPoints)
        put("role",u.role);put("isLocked",u.isLocked);put("avatarUrl",u.avatarUrl)
    }
    private fun userFromJson(j:JSONObject)=User(
        userId=j.optString("userId",""),fullName=j.optString("fullName",""),studentId=j.optString("studentId",""),
        className=j.optString("className",""),email=j.optString("email",""),phone=j.optString("phone",""),
        zaloPhone=j.optString("zaloPhone",""),greenPoints=j.optInt("greenPoints",100),role=j.optString("role","STUDENT"),
        isLocked=j.optBoolean("isLocked",false),avatarUrl=j.optString("avatarUrl","")
    )
    private fun postToJson(p:Post)=JSONObject().apply {
        put("postId",p.postId);put("ownerId",p.ownerId);put("ownerName",p.ownerName);put("ownerClass",p.ownerClass);put("ownerPhone",p.ownerPhone)
        put("categoryId",p.categoryId);put("categoryName",p.categoryName);put("title",p.title);put("description",p.description)
        put("conditionPercent",p.conditionPercent);put("pickupLocation",p.pickupLocation);put("imageUrl",p.imageUrl)
        put("postType",p.postType);put("postStatus",p.postStatus);put("exchangeNote",p.exchangeNote);put("requestCount",p.requestCount)
        put("createdAt",p.createdAt);put("imageUrls",JSONArray(p.imageUrls));put("hiddenBy",p.hiddenBy ?: JSONObject.NULL)
        put("hiddenFromStatus",p.hiddenFromStatus ?: JSONObject.NULL)
    }
    private fun postFromJson(j:JSONObject)=Post(
        postId=j.optString("postId",""),ownerId=j.optString("ownerId",""),ownerName=j.optString("ownerName",""),
        ownerClass=j.optString("ownerClass",""),ownerPhone=j.optString("ownerPhone",""),categoryId=j.optString("categoryId",""),
        categoryName=j.optString("categoryName",""),title=j.optString("title",""),description=j.optString("description",""),
        conditionPercent=j.optInt("conditionPercent",90),pickupLocation=j.optString("pickupLocation",""),imageUrl=j.optString("imageUrl",""),
        postType=j.optString("postType",PostType.GIVE_AWAY),postStatus=j.optString("postStatus",PostStatus.AVAILABLE),
        exchangeNote=j.optString("exchangeNote",""),requestCount=j.optInt("requestCount",0),createdAt=j.optLong("createdAt",System.currentTimeMillis()),
        imageUrls=j.optJSONArray("imageUrls")?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).takeIf { v -> v.isNotBlank() } } }.orEmpty(),
        hiddenBy=j.optString("hiddenBy").takeUnless { it.isBlank() || it=="null" },
        hiddenFromStatus=j.optString("hiddenFromStatus").takeUnless { it.isBlank() || it=="null" }
    )
    private fun requestToJson(r:ExchangeRequest)=JSONObject().apply {
        put("requestId",r.requestId);put("postId",r.postId);put("postTitle",r.postTitle);put("postImageUrl",r.postImageUrl)
        put("pickupLocation",r.pickupLocation);put("ownerId",r.ownerId);put("ownerName",r.ownerName);put("ownerPhone",r.ownerPhone)
        put("requesterId",r.requesterId);put("requesterName",r.requesterName);put("requesterStudentId",r.requesterStudentId)
        put("requesterClass",r.requesterClass);put("requesterPhone",r.requesterPhone);put("message",r.message)
        put("requestStatus",r.requestStatus);put("createdAt",r.createdAt);put("rejectReason",r.rejectReason)
    }
    private fun requestFromJson(j:JSONObject)=ExchangeRequest(
        requestId=j.optString("requestId",""),postId=j.optString("postId",""),postTitle=j.optString("postTitle",""),
        postImageUrl=j.optString("postImageUrl",""),pickupLocation=j.optString("pickupLocation",""),ownerId=j.optString("ownerId",""),
        ownerName=j.optString("ownerName",""),ownerPhone=j.optString("ownerPhone",""),requesterId=j.optString("requesterId",""),
        requesterName=j.optString("requesterName",""),requesterStudentId=j.optString("requesterStudentId",""),
        requesterClass=j.optString("requesterClass",""),requesterPhone=j.optString("requesterPhone",""),message=j.optString("message",""),
        requestStatus=j.optString("requestStatus",RequestStatus.PENDING),createdAt=j.optLong("createdAt",System.currentTimeMillis()),
        rejectReason=j.optString("rejectReason","")
    )
    private fun categoryToJson(c:CategoryItem)=JSONObject().apply { put("id",c.id);put("name",c.name);put("description",c.description);put("isActive",c.isActive) }
    private fun categoryFromJson(j:JSONObject)=CategoryItem(j.optString("id",""),j.optString("name",""),j.optString("description",""),j.optBoolean("isActive",true))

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
        return registeredAccounts.firstOrNull { account ->
            account.first.email.equals(email.trim(), ignoreCase = true) &&
                LocalPasswordHasher.verify(encodedPasswords[account.first.userId] ?: account.second, password)
        }?.first
    }

    fun register(newUser: User, password: String): Boolean {
        val exists = registeredAccounts.any { it.first.email.equals(newUser.email.trim(), ignoreCase = true) || it.first.studentId.equals(newUser.studentId.trim(), ignoreCase = true) }
        if (exists) return false
        registeredAccounts.add(Pair(newUser, password))
        encodedPasswords.remove(newUser.userId)
        persist()
        return true
    }

    fun updateUser(updated: User) {
        val index = registeredAccounts.indexOfFirst { it.first.userId == updated.userId }
        if (index != -1) {
            val oldPass = registeredAccounts[index].second
            if (registeredAccounts[index].first == updated) return
            registeredAccounts[index] = Pair(updated, oldPass)
            persist()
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

    fun addFavorite(userId: String, postId: String) {
        if (userId.isBlank() || postId.isBlank()) return
        if (posts.none { it.postId == postId }) return
        val userFavs = favoritesByUser.getOrPut(userId) { mutableSetOf() }
        userFavs.add(postId)
        persist()
    }

    fun removeFavorite(userId: String, postId: String) {
        if (userId.isBlank()) return
        val userFavs = favoritesByUser[userId] ?: return
        userFavs.remove(postId)
        persist()
    }

    fun toggleFavorite(userId: String, postId: String): Boolean {
        if (userId.isBlank() || postId.isBlank()) return false
        val userFavs = favoritesByUser.getOrPut(userId) { mutableSetOf() }
        val added = if (userFavs.contains(postId)) {
            userFavs.remove(postId)
            false
        } else {
            if (posts.none { it.postId == postId }) return false
            userFavs.add(postId)
            true
        }
        persist()
        return added
    }

    @Synchronized
    fun sendRequest(post: Post, requester: User, message: String): ExchangeRequest? {
        return sendRequestById(post.postId, requester.userId, message)
    }

    /** Đọc lại bài đăng & người dùng mới nhất từ store để tránh dùng đối tượng Post cũ từ UI */
    @Synchronized
    fun sendRequestById(postId: String, actingUserId: String, message: String): ExchangeRequest? {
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
        val req = ExchangeRequest(
            requestId = "req_${UUID.randomUUID().toString().take(6)}",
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
        persist()
        persist()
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
        val partnerUser = registeredAccounts.firstOrNull { it.first.userId == partnerId }?.first
        val fallbackPhone = if (isOwner) req.requesterPhone else req.ownerPhone
        val phone = partnerUser?.phone?.trim()?.ifBlank { null }
            ?: fallbackPhone.trim().ifBlank { null }
        val zalo = partnerUser?.zaloPhone?.trim()?.ifBlank { null } ?: phone
        val partnerName = partnerUser?.fullName?.ifBlank { null }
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
        if (actingUserId.isBlank() || post.postId.isBlank() || post.ownerId != actingUserId) return null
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
        persist()
        return updatedOwner.greenPoints
    }

    @Synchronized
    fun cancelRequest(requestId: String, actingUserId: String): Boolean {
        if (actingUserId.isBlank() || isUserLocked(actingUserId)) return false
        val idx = requests.indexOfFirst { it.requestId == requestId }
        if (idx == -1) return false
        val req = requests[idx]
        if (req.requesterId != actingUserId) return false
        if (req.requestStatus != RequestStatus.PENDING) return false
        val cancelled = req.copy(requestStatus = RequestStatus.CANCELLED)
        requests[idx] = cancelled
        val pIdx = posts.indexOfFirst { it.postId == req.postId }
        if (pIdx != -1) {
            val nextCount = (posts[pIdx].requestCount - 1).coerceAtLeast(0)
            val updatedPost = posts[pIdx].copy(requestCount = nextCount)
            posts[pIdx] = updatedPost
            persist()
        }
        persist()
        return true
    }

    @Synchronized
    fun rejectRequest(
        requestId: String,
        reason: String = "Chủ bài đăng đã từ chối",
        actingUserId: String
    ): Boolean {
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
        persist()
        return true
    }

    /** Chấp nhận 1 người nhận duy nhất: khóa bài đăng, từ chối các yêu cầu còn lại và cộng +20 Điểm Sống Xanh cho chủ bài */
    @Synchronized
    fun acceptRequest(postId: String, requestId: String, actingUserId: String): Boolean {
        if (actingUserId.isBlank() || isUserLocked(actingUserId)) return false
        val winner = requests.firstOrNull { it.requestId == requestId && it.postId == postId } ?: return false
        val postIdx = posts.indexOfFirst { it.postId == postId }
        if (postIdx == -1) return false

        val post = posts[postIdx]
        if (post.ownerId != actingUserId) return false
        if (post.postStatus != PostStatus.AVAILABLE || winner.requestStatus != RequestStatus.PENDING) {
            return false
        }

        val nextPostStatus = if (post.postType == PostType.GIVE_AWAY) {
            PostStatus.TAKEN
        } else {
            PostStatus.EXCHANGED
        }
        val updatedPost = post.copy(postStatus = nextPostStatus)
        posts[postIdx] = updatedPost

        val rejectedIds = mutableListOf<String>()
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
                    rejectedIds.add(item.requestId)
                }
            }
        }

        val ownerIdx = registeredAccounts.indexOfFirst { it.first.userId == post.ownerId }
        if (ownerIdx != -1) {
            val (owner, pass) = registeredAccounts[ownerIdx]
            registeredAccounts[ownerIdx] = owner.copy(greenPoints = owner.greenPoints + 20) to pass
        }

        persist()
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
        persist()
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
        persist()
        return true
    }

    @Synchronized
    fun adminToggleHidePost(postId: String, actingAdminId: String): Post? {
        if (!isActiveAdmin(actingAdminId)) return null
        val idx = posts.indexOfFirst { it.postId == postId }
        if (idx == -1) return null
        val old = posts[idx]
        if (old.postStatus == PostStatus.TAKEN || old.postStatus == PostStatus.EXCHANGED) return null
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
        persist()
        return updated
    }

    @Synchronized
    fun deletePostByOwner(postId: String, actingUserId: String): Boolean {
        if (actingUserId.isBlank() || isUserLocked(actingUserId)) return false
        val existing = posts.firstOrNull { it.postId == postId } ?: return false
        if (existing.ownerId != actingUserId) return false
        // Bảo toàn lịch sử giao dịch cho bài đã hoàn tất
        if (existing.postStatus == PostStatus.TAKEN || existing.postStatus == PostStatus.EXCHANGED) {
            return false
        }
        return deletePostInternal(postId)
    }

    @Synchronized
    fun adminDeletePost(postId: String, actingAdminId: String): Boolean {
        if (!isActiveAdmin(actingAdminId)) return false
        return deletePostInternal(postId)
    }

    internal fun deletePostInternal(postId: String): Boolean {
        val removed = posts.removeAll { it.postId == postId }
        requests.removeAll { it.postId == postId }
        favoritesByUser.values.forEach { it.remove(postId) }
        if (removed) {
            persist()
        }
        return removed
    }

    fun addCategory(name: String, description: String): CategoryItem {
        val item = CategoryItem(
            id = "cat_${System.currentTimeMillis().toString().takeLast(4)}",
            name = name.trim(),
            description = description.trim().ifBlank { "Danh mục đồ dùng sinh viên UTE" }
        )
        categories.add(item)
        persist()
        return item
    }

    fun findUserByStudentIdOrEmail(input: String): User? {
        val key = input.trim().lowercase()
        return registeredAccounts.firstOrNull { (user, _) ->
            user.studentId.lowercase() == key || user.email.lowercase() == key
        }?.first
    }

    fun updatePassword(userId: String, newPassword: String): Boolean {
        val idx = registeredAccounts.indexOfFirst { it.first.userId == userId }
        if (idx != -1) {
            val user = registeredAccounts[idx].first
            registeredAccounts[idx] = user to newPassword
            encodedPasswords.remove(userId)
            persist()
            return true
        }
        return false
    }

    @Synchronized
    fun adminApprovePost(postId: String, actingAdminId: String): Boolean {
        if (!isActiveAdmin(actingAdminId)) return false
        val idx = posts.indexOfFirst { it.postId == postId }
        if (idx == -1) return false
        if (posts[idx].postStatus != PostStatus.PENDING) return false
        val updated = posts[idx].copy(postStatus = PostStatus.AVAILABLE)
        posts[idx] = updated
        persist()
        return true
    }

    @Synchronized
    fun adminToggleLockUser(userId: String, actingAdminId: String): Boolean? {
        if (!isActiveAdmin(actingAdminId)) return null
        val idx = registeredAccounts.indexOfFirst { it.first.userId == userId }
        if (idx == -1) return null
        val (user, pass) = registeredAccounts[idx]
        if (user.role == "ADMIN") return null
        val updated = user.copy(isLocked = !user.isLocked)
        registeredAccounts[idx] = updated to pass
        persist()
        return updated.isLocked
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