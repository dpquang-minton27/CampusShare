package com.example.baocaocuoiky.ui.detail

import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.example.baocaocuoiky.R
import com.example.baocaocuoiky.BuildConfig
import com.example.baocaocuoiky.data.remote.FirebaseSyncManager
import com.example.baocaocuoiky.data.model.ExchangeRequest
import com.example.baocaocuoiky.data.model.PostType
import com.example.baocaocuoiky.data.model.RequestStatus
import com.example.baocaocuoiky.databinding.ActivityPostRequestsBinding
import com.example.baocaocuoiky.databinding.DialogAcceptSuccessBinding
import com.example.baocaocuoiky.databinding.DialogRejectRequestBinding

class PostRequestsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPostRequestsBinding
    private val viewModel: PostRequestsViewModel by viewModels()
    private lateinit var adapter: PostRequestAdapter
    private var postId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPostRequestsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        postId = intent.getStringExtra("EXTRA_POST_ID") ?: ""
        binding.btnBack.setOnClickListener { finish() }

        adapter = PostRequestAdapter(
            items = emptyList(),
            onReject = { req -> handleReject(req) },
            onAccept = { req -> confirmAccept(req) }
        )
        binding.rvPostRequests.layoutManager = LinearLayoutManager(this)
        binding.rvPostRequests.adapter = adapter

        viewModel.loadPost(postId)
        viewModel.syncVersion.observe(this) { viewModel.loadPost(postId) }
        
        viewModel.post.observe(this) { post ->
            if (post == null) {
                if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase" &&
                    !FirebaseSyncManager.postsReady && FirebaseSyncManager.postsLoadError == null) {
                    binding.tvPendingCount.text = "Đang đồng bộ bài đăng..."
                    return@observe
                }
                Toast.makeText(this,
                    FirebaseSyncManager.postsLoadError ?: "Không tìm thấy bài đăng",
                    Toast.LENGTH_LONG).show()
                finish()
                return@observe
            }

            binding.tvPostTitle.text = post.title
            Glide.with(this)
                .load(post.imageUrl.ifBlank { null })
                .placeholder(android.R.drawable.ic_menu_gallery)
                .into(binding.imgPostThumb)

            if (post.postType == PostType.GIVE_AWAY) {
                binding.tvTypePrefix.visibility = View.VISIBLE
                binding.tvTypePrefix.text = "0Đ"
                binding.tvTypeLabel.text = "GIVE_AWAY"
                binding.tvTypeLabel.setTextColor(ContextCompat.getColor(this, R.color.status_green))
                binding.layoutTypeBadge.backgroundTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(this, R.color.status_green_bg)
                )
            } else {
                binding.tvTypePrefix.visibility = View.GONE
                binding.tvTypeLabel.text = "TRAO ĐỔI EXCHANGE"
                binding.tvTypeLabel.setTextColor(Color.parseColor("#E65100"))
                binding.layoutTypeBadge.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#FFF3E0"))
            }
        }

        viewModel.requests.observe(this) { list ->
            val pendingCount = list.count { it.request.requestStatus == RequestStatus.PENDING }
            binding.tvPendingCount.text = "$pendingCount yêu cầu đang chờ"

            adapter.updateData(list)
            binding.tvEmptyRequests.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }

        viewModel.actionResult.observe(this) { result ->
            result ?: return@observe
            when (result) {
                is PostRequestActionResult.AcceptSuccess -> {
                    showAcceptSuccessDialog(
                        postTitle = result.postTitle,
                        requesterName = result.requesterName,
                        zaloPhone = result.zaloPhone
                    )
                }
                PostRequestActionResult.RejectSuccess -> {
                    Toast.makeText(this, "Đã từ chối yêu cầu!", Toast.LENGTH_SHORT).show()
                }
                is PostRequestActionResult.Failure -> {
                    Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
                }
            }
            viewModel.clearActionResult()
        }
    }

    private fun handleReject(req: ExchangeRequest) {
        val dialogBinding = DialogRejectRequestBinding.inflate(layoutInflater)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Từ chối yêu cầu")
            .setMessage("Nhập lý do từ chối gửi tới ${req.requesterName}:")
            .setView(dialogBinding.root)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xác nhận từ chối") { _, _ ->
                val reason = dialogBinding.edtReason.text.toString().trim()
                if (reason.isBlank()) {
                    Toast.makeText(this, "Vui lòng nhập lý do từ chối!", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                viewModel.rejectRequest(req.requestId, reason)
            }
            .show()
        dialog.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
    }

    private fun confirmAccept(req: ExchangeRequest) {
        AlertDialog.Builder(this)
            .setTitle("Chấp nhận yêu cầu?")
            .setMessage("Sau khi chốt giao dịch, số liên hệ của bạn sẽ được chia sẻ với " +
                "người nhận và bạn sẽ nhận +20 Điểm Sống Xanh. Tiếp tục?")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Đồng ý") { _, _ -> viewModel.acceptRequest(postId, req) }
            .show()
    }

    private fun showAcceptSuccessDialog(
        postTitle: String,
        requesterName: String,
        zaloPhone: String
    ) {
        val shortName = requesterName.trim().substringAfterLast(" ")

        val dialogBinding = DialogAcceptSuccessBinding.inflate(layoutInflater)
        dialogBinding.tvSuccessBody.text =
            "Bạn đã chấp nhận yêu cầu của $requesterName. Trạng thái bài đăng \"$postTitle\" đã tự động cập nhật sang ĐÃ HOÀN TẤT (+20 Điểm Sống Xanh)"
        dialogBinding.tvZaloNotice.text =
            "Thông tin liên hệ của bạn $shortName: $zaloPhone\nHãy liên hệ để hẹn thời gian, địa điểm bàn giao đồ nhé!"

        val dialog = AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .setCancelable(false)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        dialogBinding.btnCloseAndReturn.setOnClickListener {
            dialog.dismiss()
            finish()
        }

        dialog.show()
    }
}
