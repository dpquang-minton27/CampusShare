package com.example.baocaocuoiky.data.model

object PostType {
    const val GIVE_AWAY = "GIVE_AWAY" // Cho tặng 0đ
    const val EXCHANGE = "EXCHANGE"   // Trao đổi đồ dùng
}

object PostStatus {
    const val PENDING = "PENDING"     // Chờ duyệt
    const val AVAILABLE = "AVAILABLE" // Đang sẵn sàng
    const val TAKEN = "TAKEN"         // Đã cho xong
    const val EXCHANGED = "EXCHANGED" // Đã đổi xong
    const val HIDDEN = "HIDDEN"       // Đã ẩn
    const val DELETED = "DELETED"     // Xoa logic; khong cong khai, giu lich su
}

data class Post(
    val postId: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val ownerClass: String = "",
    val ownerPhone: String = "",
    val categoryId: String = "",      // "books", "tech", "dorm", "study" (legacy personal)
    val categoryName: String = "",
    val title: String = "",
    val description: String = "",
    val conditionPercent: Int = 90,
    val pickupLocation: String = "",
    val imageUrl: String = "",
    val postType: String = PostType.GIVE_AWAY,
    val postStatus: String = PostStatus.PENDING,
    val exchangeNote: String = "",
    val requestCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    // Backward-compatible extension: older screens read imageUrl as the cover.
    // Additional local prototype images are kept here until a shared media backend exists.
    val imageUrls: List<String> = emptyList(),
    // Phân biệt bài do OWNER hay ADMIN ẩn và lưu trạng thái trước khi ẩn để khôi phục đúng quy trình duyệt.
    val hiddenBy: String? = null,
    val hiddenFromStatus: String? = null,
    // FB-06: Lưu ID yêu cầu duy nhất đã được chấp nhận để bảo vệ bất biến nghiệp vụ trên Firestore.
    val acceptedRequestId: String? = null
)
