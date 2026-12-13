package com.example.baocaocuoiky.ui.detail

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.baocaocuoiky.data.model.ExchangeRequest
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.RequestRepository
import com.example.baocaocuoiky.data.repository.SessionRepository
import com.example.baocaocuoiky.data.repository.UserRepository

data class PostRequestRow(
    val request: ExchangeRequest,
    val requesterStudentId: String?,
    val requesterClass: String?
)

sealed class PostRequestActionResult {
    data class AcceptSuccess(
        val postTitle: String,
        val requesterName: String,
        val zaloPhone: String
    ) : PostRequestActionResult()

    object RejectSuccess : PostRequestActionResult()
    data class Failure(val message: String) : PostRequestActionResult()
}

class PostRequestsViewModel(application: Application) : AndroidViewModel(application) {

    private val postRepository: PostRepository = PostRepository()
    private val requestRepository: RequestRepository = RequestRepository()
    private val userRepository: UserRepository = UserRepository()
    private val sessionRepository: SessionRepository = SessionRepository(application)

    private val _post = MutableLiveData<Post?>()
    val post: LiveData<Post?> = _post

    private val _requests = MutableLiveData<List<PostRequestRow>>()
    val requests: LiveData<List<PostRequestRow>> = _requests

    private val _actionResult = MutableLiveData<PostRequestActionResult?>()
    val actionResult: LiveData<PostRequestActionResult?> = _actionResult

    fun loadPost(postId: String) {
        _post.value = postRepository.getPostById(postId)
        _requests.value = buildRows(postId)
    }

    fun acceptRequest(postId: String, req: ExchangeRequest) {
        val uid = sessionRepository.getCurrentUser()?.userId
        if (uid == null) {
            _actionResult.value = PostRequestActionResult.Failure(
                "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại."
            )
            return
        }
        val ok = requestRepository.acceptRequest(postId, req.requestId, actingUserId = uid)
        _post.value = postRepository.getPostById(postId)
        _requests.value = buildRows(postId)

        if (ok) {
            sessionRepository.syncCurrentUserFromStore()
            val requester = userRepository.getUserById(req.requesterId)
            val zaloPhone = requester?.zaloPhone?.ifBlank { requester.phone }
                ?.ifBlank { req.requesterPhone }
                ?: req.requesterPhone.ifBlank { "Chưa cập nhật" }
            val postTitle = _post.value?.title ?: "món đồ"
            _actionResult.value = PostRequestActionResult.AcceptSuccess(
                postTitle = postTitle,
                requesterName = req.requesterName,
                zaloPhone = zaloPhone
            )
        } else {
            _actionResult.value = PostRequestActionResult.Failure(
                "Không thể chấp nhận yêu cầu này (bài đăng đã hoàn tất hoặc không hợp lệ)."
            )
        }
    }

    fun rejectRequest(requestId: String, reason: String) {
        val uid = sessionRepository.getCurrentUser()?.userId
        if (uid == null) {
            _actionResult.value = PostRequestActionResult.Failure(
                "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại."
            )
            return
        }
        val ok = requestRepository.rejectRequest(requestId, reason, actingUserId = uid)
        _post.value?.let { currentPost ->
            _requests.value = buildRows(currentPost.postId)
        }
        _actionResult.value = if (ok) {
            PostRequestActionResult.RejectSuccess
        } else {
            PostRequestActionResult.Failure("Không thể từ chối yêu cầu này.")
        }
    }

    fun clearActionResult() {
        _actionResult.value = null
    }

    private fun buildRows(postId: String): List<PostRequestRow> {
        val usersById = userRepository.getAllUsers().associateBy { it.userId }
        return requestRepository.getRequestsByPostId(postId)
            .sortedByDescending { it.createdAt }
            .map { req ->
                val sender = usersById[req.requesterId]
                PostRequestRow(
                    request = req,
                    requesterStudentId = sender?.studentId?.ifBlank { req.requesterStudentId }
                        ?: req.requesterStudentId.ifBlank { null },
                    requesterClass = sender?.className?.ifBlank { req.requesterClass }
                        ?: req.requesterClass.ifBlank { null }
                )
            }
    }
}
