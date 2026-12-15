package com.example.baocaocuoiky

import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import com.example.baocaocuoiky.data.model.PostType
import com.example.baocaocuoiky.data.model.RequestStatus
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.RequestRepository
import com.example.baocaocuoiky.data.repository.SessionRepository
import com.example.baocaocuoiky.data.repository.SessionRestoreResult
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.ui.home.SearchFilters
import com.example.baocaocuoiky.ui.home.SearchViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

class CampusShareMvvmUnitTest {

    @Before
    fun requireLocalDemoBackend() {
        assumeTrue(
            "Local fixture suite: run with -PcampusshareBackend=local; " +
                "Firebase behavior requires separate integration tests.",
            BuildConfig.CAMPUSSHARE_BACKEND == "local"
        )
    }

    private val postRepository = PostRepository()
    private val requestRepository = RequestRepository()
    private val userRepository = UserRepository()

    private fun purgeTestFixture(postId: String) {
        // Test-only data removal; production admin moderation must not erase history.
        AppDataStore.posts.removeAll { it.postId == postId }
        AppDataStore.requests.removeAll { it.postId == postId }
        AppDataStore.registeredAccounts.forEach { (user, _) ->
            AppDataStore.removeFavorite(user.userId, postId)
        }
    }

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
            purgeTestFixture(testPostId)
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
            val updatedReqs = requestRepository.getRequestsByPostId(testPostId)
            assertEquals(RequestStatus.ACCEPTED, updatedReqs.first { it.requestId == req1.requestId }.requestStatus)
            assertEquals(RequestStatus.REJECTED, updatedReqs.first { it.requestId == req2.requestId }.requestStatus)
            assertEquals(initialPoints + 20, userRepository.getUserById("u1")!!.greenPoints)

            // Second accept on same post must fail and NOT add points again
            assertFalse(requestRepository.acceptRequest(testPostId, req2.requestId, actingUserId = "u1"))
            assertEquals(initialPoints + 20, userRepository.getUserById("u1")!!.greenPoints)
        } finally {
            purgeTestFixture(testPostId)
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

    // --- 6. Fail-closed blank/invalid actingUserId on user writes ---

    @Test
    fun repositories_blankActingUserId_isRejectedAcrossWriteOperations() {
        val testPostId = "p_unit_auth_1"
        val owner = userRepository.getUserById("u1")!!
        val u2 = userRepository.getUserById("u2")!!
        val post = Post(
            postId = testPostId,
            ownerId = owner.userId,
            ownerName = owner.fullName,
            categoryId = "books",
            categoryName = "Giáo trình",
            title = "Sách kiểm tra quyền",
            description = "Mô tả sách kiểm tra quyền sở hữu",
            conditionPercent = 85,
            pickupLocation = "Thư viện",
            postType = PostType.GIVE_AWAY,
            postStatus = PostStatus.AVAILABLE
        )
        postRepository.createPost(post)
        try {
            val req = requestRepository.sendRequest(post, u2, "Em xin nhận ạ")!!
            assertFalse(requestRepository.acceptRequest(testPostId, req.requestId, actingUserId = ""))
            assertFalse(requestRepository.rejectRequest(req.requestId, "Lý do", actingUserId = ""))
            assertFalse(requestRepository.cancelRequest(req.requestId, actingUserId = ""))
            assertFalse(postRepository.updatePost(post.copy(title = "Hack"), actingUserId = ""))
            assertFalse(postRepository.deletePost(testPostId, actingUserId = ""))
        } finally {
            purgeTestFixture(testPostId)
        }
    }

    // --- 7. Session restoration rejects missing or locked accounts & uses storeUser as base ---

    @Test
    fun sessionRestore_missingAccountInStore_returnsNone() {
        val staleSaved = User(userId = "u_deleted_after_restart", fullName = "Ghost User")
        val result = SessionRepository.resolveSession(savedUser = staleSaved, storeUser = null)
        assertEquals(SessionRestoreResult.None, result)
    }

    @Test
    fun sessionRestore_lockedAccount_returnsLocked() {
        val saved = User(userId = "u_locked", fullName = "Lê Văn Hoàng", isLocked = false)
        val store = User(userId = "u_locked", fullName = "Lê Văn Hoàng", isLocked = true)
        val result = SessionRepository.resolveSession(savedUser = saved, storeUser = store)
        assertTrue(result is SessionRestoreResult.Locked)
    }

    @Test
    fun sessionRestore_activeAccount_usesStoreUserAsBaseAndPreservesImmutableFields() {
        val staleSaved = User(
            userId = "u1",
            fullName = "Tên cũ",
            studentId = "FAKE_MSV",
            email = "fake@sv.ute.udn.vn",
            greenPoints = 10,
            role = "ADMIN"
        )
        val store = User(
            userId = "u1",
            fullName = "Nguyễn Tấn Thắng",
            studentId = "2415141122119",
            className = "126LTTD01",
            email = "2415141122119@sv.ute.udn.vn",
            greenPoints = 150,
            role = "STUDENT",
            isLocked = false
        )
        val result = SessionRepository.resolveSession(savedUser = staleSaved, storeUser = store) { base ->
            base.copy(fullName = "Nguyễn Tấn Thắng (Updated)", phone = "0901234567")
        }
        assertTrue(result is SessionRestoreResult.Active)
        val active = (result as SessionRestoreResult.Active).user
        assertEquals("Nguyễn Tấn Thắng (Updated)", active.fullName)
        assertEquals("0901234567", active.phone)
        assertEquals("2415141122119", active.studentId)
        assertEquals("2415141122119@sv.ute.udn.vn", active.email)
        assertEquals(150, active.greenPoints)
        assertEquals("STUDENT", active.role)
    }

    // --- 8. Atomic createPostAndAwardPoints in data layer ---

    @Test
    fun postRepository_createPostAndAwardPoints_awardsPointsAtomicallyAndRejectsLockedUser() {
        val owner = userRepository.getUserById("u1")!!
        val initialPoints = owner.greenPoints
        val newPostId = "p_unit_create_1"
        val validPost = Post(
            postId = newPostId,
            ownerId = owner.userId,
            ownerName = owner.fullName,
            categoryId = "personal",
            title = "Balo sinh viên mới",
            description = "Balo còn mới 95% tặng bạn cần",
            conditionPercent = 95,
            pickupLocation = "Sảnh Khu A",
            postType = PostType.GIVE_AWAY,
            postStatus = PostStatus.PENDING
        )
        try {
            val newPoints = postRepository.createPostAndAwardPoints(validPost, actingUserId = owner.userId)
            assertEquals(initialPoints + 10, newPoints)
            assertEquals(initialPoints + 10, userRepository.getUserById("u1")!!.greenPoints)
            assertEquals("study", postRepository.getPostById(newPostId)?.categoryId)

            // Locked user must be rejected
            val lockedPost = validPost.copy(postId = "p_unit_locked_1", ownerId = "u_locked")
            assertNull(postRepository.createPostAndAwardPoints(lockedPost, actingUserId = "u_locked"))
            assertNull(postRepository.getPostById("p_unit_locked_1"))
        } finally {
            purgeTestFixture(newPostId)
            AppDataStore.updateUser(userRepository.getUserById("u1")!!.copy(greenPoints = initialPoints))
        }
    }

    // --- 9. Authorized Contact privacy (CONTACT01-04) ---

    @Test
    fun requestRepository_getAuthorizedContact_returnsPartnerOnlyForAcceptedParties() {
        // req_sent_2 is ACCEPTED: owner u3 (Trần Anh), requester u1 (Nguyễn Tấn Thắng)
        val ownerView = requestRepository.getAuthorizedContact("req_sent_2", actingUserId = "u3")
        assertNotNull(ownerView)
        assertEquals("u1", ownerView!!.userId)
        assertEquals("0796658054", ownerView.phone)

        val requesterView = requestRepository.getAuthorizedContact("req_sent_2", actingUserId = "u1")
        assertNotNull(requesterView)
        assertEquals("u3", requesterView!!.userId)
        assertEquals("0796658054", requesterView.phone)

        // Outsider u2 must be rejected
        assertNull(requestRepository.getAuthorizedContact("req_sent_2", actingUserId = "u2"))
        // PENDING request (req_sent_1) must be rejected even for requester u1
        assertNull(requestRepository.getAuthorizedContact("req_sent_1", actingUserId = "u1"))
        // REJECTED request (req_sent_3) must be rejected
        assertNull(requestRepository.getAuthorizedContact("req_sent_3", actingUserId = "u1"))
    }

    // --- 10. Admin permission enforcement (ADMIN01-05) ---

    @Test
    fun adminOperations_rejectNormalStudentAndAllowActiveAdmin() {
        val pendingId = "p_unit_admin_1"
        postRepository.createPost(
            Post(
                postId = pendingId,
                ownerId = "u1",
                ownerName = "Nguyễn Tấn Thắng",
                categoryId = "books",
                title = "Sách chờ duyệt test",
                description = "Mô tả sách chờ duyệt test",
                postType = PostType.GIVE_AWAY,
                postStatus = PostStatus.PENDING
            )
        )
        try {
            // Normal student u1 must be rejected
            assertFalse(postRepository.adminApprovePost(pendingId, actingAdminId = "u1"))
            assertFalse(postRepository.adminDeletePost(pendingId, actingAdminId = "u1"))
            assertNull(userRepository.toggleLockUser("u2", actingAdminId = "u1"))

            // Active admin1 succeeds
            assertTrue(postRepository.adminApprovePost(pendingId, actingAdminId = "admin1"))
            assertEquals(PostStatus.AVAILABLE, postRepository.getPostById(pendingId)?.postStatus)
            // Cannot lock another ADMIN
            assertNull(userRepository.toggleLockUser("admin1", actingAdminId = "admin1"))
        } finally {
            purgeTestFixture(pendingId)
        }
    }

    // --- 11. Owner hide/restore post cannot reopen TAKEN/EXCHANGED (POST09-11) ---

    @Test
    fun postRepository_hideAndRestorePost_respectsOwnershipAndNeverReopensCompletedPost() {
        val testPostId = "p_unit_hide_1"
        postRepository.createPost(
            Post(
                postId = testPostId,
                ownerId = "u1",
                ownerName = "Nguyễn Tấn Thắng",
                categoryId = "books",
                title = "Sách test ẩn/hiện",
                description = "Mô tả sách test ẩn/hiện",
                postType = PostType.GIVE_AWAY,
                postStatus = PostStatus.AVAILABLE
            )
        )
        try {
            // Non-owner cannot hide
            assertFalse(postRepository.hidePost(testPostId, actingUserId = "u2"))
            // Owner hides AVAILABLE -> HIDDEN
            assertTrue(postRepository.hidePost(testPostId, actingUserId = "u1"))
            assertEquals(PostStatus.HIDDEN, postRepository.getPostById(testPostId)?.postStatus)
            // Sending request to HIDDEN post must fail
            assertNull(requestRepository.sendRequest(testPostId, actingUserId = "u2", message = "Xin nhận"))
            // Owner restores HIDDEN -> AVAILABLE
            assertTrue(postRepository.restorePost(testPostId, actingUserId = "u1"))
            assertEquals(PostStatus.AVAILABLE, postRepository.getPostById(testPostId)?.postStatus)

            // Completed post (p_demo_2 is TAKEN, owner u3) CANNOT be restored to AVAILABLE
            assertFalse(postRepository.restorePost("p_demo_2", actingUserId = "u3"))
            assertEquals(PostStatus.TAKEN, postRepository.getPostById("p_demo_2")?.postStatus)
        } finally {
            purgeTestFixture(testPostId)
        }
    }

    // --- 12. Pending hide/restore never bypasses moderation & owner cannot unhide admin-hidden post ---

    @Test
    fun postRepository_hideAndRestore_preservesPendingStatusAndBlocksOwnerUnhidingAdminAction() {
        val pendingPostId = "p_unit_pending_hide"
        postRepository.createPost(
            Post(
                postId = pendingPostId,
                ownerId = "u1",
                ownerName = "Nguyễn Tấn Thắng",
                categoryId = "books",
                title = "Sách chờ duyệt ẩn thử",
                description = "Kiểm tra không vượt qua duyệt bài",
                postType = PostType.GIVE_AWAY,
                postStatus = PostStatus.PENDING
            )
        )
        try {
            assertTrue(postRepository.hidePost(pendingPostId, actingUserId = "u1"))
            assertEquals(PostStatus.HIDDEN, postRepository.getPostById(pendingPostId)?.postStatus)
            assertEquals("OWNER", postRepository.getPostById(pendingPostId)?.hiddenBy)

            // Restore must return to PENDING, not AVAILABLE
            assertTrue(postRepository.restorePost(pendingPostId, actingUserId = "u1"))
            assertEquals(PostStatus.PENDING, postRepository.getPostById(pendingPostId)?.postStatus)

            // Admin hides the post -> owner MUST NOT be able to restore it
            assertNotNull(postRepository.adminToggleHidePost(pendingPostId, actingAdminId = "admin1"))
            assertEquals("ADMIN", postRepository.getPostById(pendingPostId)?.hiddenBy)
            assertFalse(postRepository.restorePost(pendingPostId, actingUserId = "u1"))
            assertEquals(PostStatus.HIDDEN, postRepository.getPostById(pendingPostId)?.postStatus)
        } finally {
            purgeTestFixture(pendingPostId)
        }
    }

    // --- 13. updatePost protects immutable fields & blocks editing/deleting completed posts ---

    @Test
    fun postRepository_updateAndDelete_protectsImmutableFieldsAndCompletedHistory() {
        val testPostId = "p_unit_immut_1"
        val original = Post(
            postId = testPostId,
            ownerId = "u1",
            ownerName = "Nguyễn Tấn Thắng",
            categoryId = "books",
            title = "Tiêu đề gốc",
            description = "Mô tả gốc",
            conditionPercent = 85,
            pickupLocation = "Khu A",
            postType = PostType.GIVE_AWAY,
            postStatus = PostStatus.PENDING,
            requestCount = 2,
            createdAt = 123456789L
        )
        postRepository.createPost(original)
        try {
            val tampered = original.copy(
                ownerId = "u2",
                postStatus = PostStatus.AVAILABLE,
                requestCount = 99,
                createdAt = 999999999L,
                title = "Tiêu đề mới"
            )
            assertTrue(postRepository.updatePost(tampered, actingUserId = "u1"))
            val saved = postRepository.getPostById(testPostId)!!
            assertEquals("Tiêu đề mới", saved.title)
            assertEquals("u1", saved.ownerId)
            assertEquals(PostStatus.PENDING, saved.postStatus)
            assertEquals(2, saved.requestCount)
            assertEquals(123456789L, saved.createdAt)

            // Completed post p_demo_2 (TAKEN, owner u3) cannot be deleted by owner
            assertFalse(postRepository.deletePost("p_demo_2", actingUserId = "u3"))
            assertNotNull(postRepository.getPostById("p_demo_2"))
        } finally {
            purgeTestFixture(testPostId)
        }
    }

    // --- 14. Duplicate postId point guard & message length 1..200 & favorite existence check ---

    @Test
    fun dataLayer_enforcesDuplicatePostGuardMessageLimitAndFavoritePostExistence() {
        val owner = userRepository.getUserById("u1")!!
        val initialPoints = owner.greenPoints
        val dupId = "p_unit_dup_1"
        val post = Post(
            postId = dupId,
            ownerId = owner.userId,
            ownerName = owner.fullName,
            categoryId = "tech",
            title = "Chuột test trùng ID",
            description = "Mô tả chuột test",
            postType = PostType.GIVE_AWAY,
            postStatus = PostStatus.PENDING
        )
        try {
            assertEquals(initialPoints + 10, postRepository.createPostAndAwardPoints(post, owner.userId))
            // Second create with same postId must fail and NOT award points again
            assertNull(postRepository.createPostAndAwardPoints(post, owner.userId))
            assertEquals(initialPoints + 10, userRepository.getUserById("u1")!!.greenPoints)

            // Message > 200 chars must be rejected
            val tooLong = "a".repeat(201)
            assertNull(requestRepository.sendRequest(dupId, actingUserId = "u2", message = tooLong))

            // Non-existent postId must NOT be added to favorites
            assertFalse(postRepository.toggleFavorite("u1", "p_does_not_exist_999"))
            assertFalse(postRepository.isFavorite("u1", "p_does_not_exist_999"))
        } finally {
            purgeTestFixture(dupId)
            AppDataStore.updateUser(userRepository.getUserById("u1")!!.copy(greenPoints = initialPoints))
        }
    }

    // --- 15. Firebase hardening: acceptedRequestId invariant & deterministic requestId & remote URL guard ---

    @Test
    fun acceptRequest_setsAcceptedRequestIdAndUsesDeterministicRequestId() {
        val postId = "p_unit_fb_accept_1"
        val owner = userRepository.getUserById("u1")!!
        val initialPoints = owner.greenPoints
        postRepository.createPost(
            Post(
                postId = postId,
                ownerId = "u1",
                ownerName = owner.fullName,
                categoryId = "books",
                title = "Sách test acceptedRequestId",
                description = "Kiểm tra bất biến acceptedRequestId",
                postType = PostType.GIVE_AWAY,
                postStatus = PostStatus.AVAILABLE
            )
        )
        try {
            val req = requestRepository.sendRequest(postId, actingUserId = "u2", message = "Em xin nhận ạ")
            assertNotNull(req)
            assertEquals("req_${postId}_u2", req!!.requestId)
            // Duplicate request by same user must fail
            assertNull(requestRepository.sendRequest(postId, actingUserId = "u2", message = "Gửi lại lần 2"))

            assertTrue(requestRepository.acceptRequest(postId, req.requestId, actingUserId = "u1"))
            val updatedPost = postRepository.getPostById(postId)!!
            assertEquals(PostStatus.TAKEN, updatedPost.postStatus)
            assertEquals(req.requestId, updatedPost.acceptedRequestId)
            // Second accept attempt must fail
            assertFalse(requestRepository.acceptRequest(postId, req.requestId, actingUserId = "u1"))

            // Storage remote URL check blocks content:// and file:// URIs
            assertTrue(com.example.baocaocuoiky.data.remote.FirebaseStorageService.isRemoteUrl("https://firebasestorage.googleapis.com/v0/b/test/o/a.jpg"))
            assertFalse(com.example.baocaocuoiky.data.remote.FirebaseStorageService.isRemoteUrl("content://media/picker/0/1"))
            assertFalse(com.example.baocaocuoiky.data.remote.FirebaseStorageService.isRemoteUrl("file:///data/user/0/cache/a.jpg"))
        } finally {
            purgeTestFixture(postId)
            AppDataStore.updateUser(userRepository.getUserById("u1")!!.copy(greenPoints = initialPoints))
        }
    }

    @Test
    fun ownerSoftDelete_preservesTombstoneAndRejectsNonOwner() {
        val id = "p_unit_soft_delete"
        val post = Post(postId = id, ownerId = "u1", title = "Delete example",
            description = "Example object", pickupLocation = "Campus", postStatus = PostStatus.PENDING)
        postRepository.createPost(post)
        try {
            assertFalse(postRepository.deletePost(id, actingUserId = "u2"))
            assertTrue(postRepository.deletePost(id, actingUserId = "u1"))
            assertEquals(PostStatus.DELETED, postRepository.getPostById(id)?.postStatus)
            assertFalse(postRepository.deletePost(id, actingUserId = "u1"))
            assertFalse(postRepository.updatePost(post.copy(title = "Restore"), actingUserId = "u1"))
        } finally {
            purgeTestFixture(id)
        }
    }

    @Test
    fun ownerEditApprovedPost_requiresModerationAgain() {
        val id = "p_unit_reapprove"
        val post = Post(postId = id, ownerId = "u1", title = "Approved post",
            description = "Old description", pickupLocation = "Campus", postStatus = PostStatus.AVAILABLE)
        postRepository.createPost(post)
        try {
            assertTrue(postRepository.updatePost(post.copy(title = "Updated post"), actingUserId = "u1"))
            assertEquals(PostStatus.PENDING, postRepository.getPostById(id)?.postStatus)
        } finally {
            purgeTestFixture(id)
        }
    }
}
