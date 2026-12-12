package com.example.baocaocuoiky

import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import com.example.baocaocuoiky.data.model.PostType
import com.example.baocaocuoiky.data.model.RequestStatus
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.RequestRepository
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.ui.home.SearchFilters
import com.example.baocaocuoiky.ui.home.SearchViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CampusShareMvvmUnitTest {

    private val postRepository = PostRepository()
    private val requestRepository = RequestRepository()
    private val userRepository = UserRepository()

    // --- 1. SearchViewModel 6 core test cases from MVVM plan ---

    @Test
    fun search_defaultFilters_returnsSixAvailablePostsAndExcludesPendingOrHidden() {
        val vm = SearchViewModel(postRepository)
        val results = vm.filterPosts(SearchFilters())
        assertTrue(results.all { it.postStatus == PostStatus.AVAILABLE })
        assertTrue(results.none { it.postStatus == PostStatus.PENDING || it.postStatus == PostStatus.HIDDEN })
        assertTrue(results.size >= 6)
    }

    @Test
    fun search_techExchangeMin85_returnsCasio580Only() {
        val vm = SearchViewModel(postRepository)
        val results = vm.filterPosts(
            SearchFilters(
                categoryId = "tech",
                postType = PostType.EXCHANGE,
                minCondition = 85,
                completedOnly = false
            )
        )
        assertEquals(1, results.size)
        assertEquals("p2", results.first().postId)
    }

    @Test
    fun search_techExchangeMin86_returnsEmpty() {
        val vm = SearchViewModel(postRepository)
        val results = vm.filterPosts(
            SearchFilters(
                categoryId = "tech",
                postType = PostType.EXCHANGE,
                minCondition = 86,
                completedOnly = false
            )
        )
        assertTrue(results.isEmpty())
    }

    @Test
    fun search_accentInsensitiveKeyword_matchesGiaiTich() {
        val vm = SearchViewModel(postRepository)
        val results = vm.filterPosts(
            SearchFilters(keyword = "giai tich", completedOnly = false)
        )
        assertTrue(results.any { it.postId == "p1" })
        assertTrue(results.all { it.postStatus == PostStatus.AVAILABLE })
    }

    @Test
    fun search_completedOnly_neverLeaksPendingOrHiddenPosts() {
        val vm = SearchViewModel(postRepository)
        val results = vm.filterPosts(SearchFilters(completedOnly = true))
        assertTrue(results.isNotEmpty())
        assertTrue(
            results.all {
                it.postStatus == PostStatus.TAKEN || it.postStatus == PostStatus.EXCHANGED
            }
        )
        assertTrue(results.none { it.postStatus == PostStatus.PENDING || it.postStatus == PostStatus.HIDDEN })
    }

    @Test
    fun search_activeFilterCount_tracksAllFourFilterDimensions() {
        assertEquals(0, SearchFilters().activeFilterCount)
        assertEquals(
            4,
            SearchFilters(
                categoryId = "tech",
                postType = PostType.EXCHANGE,
                minCondition = 80,
                completedOnly = true
            ).activeFilterCount
        )
    }

    // --- 2. EditPost full fields + ownership + category normalization ---

    @Test
    fun postRepository_updatePost_savesAllFieldsAndEnforcesOwnership() {
        val testPostId = "p_unit_edit_1"
        val original = Post(
            postId = testPostId,
            ownerId = "u1",
            ownerName = "Nguyễn Tấn Thắng",
            categoryId = "books",
            categoryName = "Giáo trình",
            title = "Tiêu đề cũ",
            description = "Mô tả cũ dài hơn 5 ký tự",
            conditionPercent = 70,
            pickupLocation = "Thư viện cũ",
            imageUrl = "https://example.com/old.jpg",
            imageUrls = listOf("https://example.com/old.jpg", "https://example.com/extra.jpg"),
            postType = PostType.GIVE_AWAY,
            postStatus = PostStatus.AVAILABLE
        )
        postRepository.createPost(original)
        try {
            // Non-owner must be rejected
            val unauthorized = postRepository.updatePost(
                original.copy(title = "Bị sửa trái phép"),
                actingUserId = "u2"
            )
            assertFalse(unauthorized)

            // Owner update persists all fields and normalizes "personal" -> "study"
            val updated = original.copy(
                title = "Tiêu đề mới",
                description = "Mô tả mới đầy đủ",
                categoryId = "personal",
                categoryName = "",
                pickupLocation = "Sảnh Khu B",
                conditionPercent = 92,
                postType = PostType.EXCHANGE,
                exchangeNote = "Đổi lấy tai nghe",
                imageUrl = "https://example.com/new.jpg",
                imageUrls = listOf("https://example.com/new.jpg", "https://example.com/extra.jpg")
            )
            assertTrue(postRepository.updatePost(updated, actingUserId = "u1"))

            val reloaded = postRepository.getPostById(testPostId)
            assertNotNull(reloaded)
            assertEquals("Tiêu đề mới", reloaded!!.title)
            assertEquals("Sảnh Khu B", reloaded.pickupLocation)
            assertEquals(92, reloaded.conditionPercent)
            assertEquals(PostType.EXCHANGE, reloaded.postType)
            assertEquals("Đổi lấy tai nghe", reloaded.exchangeNote)
            assertEquals("study", reloaded.categoryId)
            assertEquals("https://example.com/new.jpg", reloaded.imageUrl)
            assertEquals(2, reloaded.imageUrls.size)
        } finally {
            postRepository.adminDeletePost(testPostId)
        }
    }

    // --- 3. Per-user favorites isolation ---

    @Test
    fun postRepository_favorites_areIsolatedPerUser() {
        postRepository.addFavorite("u2", "p2")
        try {
            assertTrue(postRepository.isFavorite("u2", "p2"))
            assertFalse(postRepository.isFavorite("u3", "p2"))

            postRepository.removeFavorite("u2", "p2")
            assertFalse(postRepository.isFavorite("u2", "p2"))
        } finally {
            postRepository.removeFavorite("u2", "p2")
        }
    }

    // --- 4. Request acceptance returns Boolean, awards +20 greenPoints once, rejects duplicate ---

    @Test
    fun requestRepository_acceptRequest_awardsGreenPointsOnceAndRejectsSecondAccept() {
        val testPostId = "p_unit_req_1"
        val ownerBefore = userRepository.getUserById("u1")!!
        val initialPoints = ownerBefore.greenPoints
        val post = Post(
            postId = testPostId,
            ownerId = "u1",
            ownerName = ownerBefore.fullName,
            categoryId = "books",
            categoryName = "Giáo trình",
            title = "Sách test duyệt yêu cầu",
            description = "Mô tả sách test duyệt yêu cầu",
            conditionPercent = 90,
            pickupLocation = "Sảnh A",
            postType = PostType.GIVE_AWAY,
            postStatus = PostStatus.AVAILABLE
        )
        postRepository.createPost(post)
        val u2 = userRepository.getUserById("u2")!!
        val u3 = userRepository.getUserById("u3")!!

        try {
            val req1 = requestRepository.sendRequest(post, u2, "Em xin nhận sách ạ")!!
            val req2 = requestRepository.sendRequest(post, u3, "Em cũng muốn nhận ạ")!!

            // Non-owner cannot accept
            assertFalse(requestRepository.acceptRequest(testPostId, req1.requestId, actingUserId = "u2"))

            // Owner accepts req1
            assertTrue(requestRepository.acceptRequest(testPostId, req1.requestId, actingUserId = "u1"))
            assertEquals(PostStatus.TAKEN, postRepository.getPostById(testPostId)?.postStatus)
            assertEquals(RequestStatus.ACCEPTED, req1.requestStatus)
            assertEquals(RequestStatus.REJECTED, req2.requestStatus)
            assertEquals(initialPoints + 20, userRepository.getUserById("u1")!!.greenPoints)

            // Second accept on same post must fail and NOT add points again
            assertFalse(requestRepository.acceptRequest(testPostId, req2.requestId, actingUserId = "u1"))
            assertEquals(initialPoints + 20, userRepository.getUserById("u1")!!.greenPoints)
        } finally {
            postRepository.adminDeletePost(testPostId)
            // Restore u1 greenPoints
            AppDataStore.updateUser(userRepository.getUserById("u1")!!.copy(greenPoints = initialPoints))
        }
    }

    // --- 5. Locked account check ---

    @Test
    fun userRepository_lockedUser_hasIsLockedTrue() {
        val locked = userRepository.login("2315053122045@sv.ute.udn.vn", "123456")
        assertNotNull(locked)
        assertTrue(locked!!.isLocked)
    }
}
