package com.example.baocaocuoiky.ui.detail

import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.bumptech.glide.Glide
import com.example.baocaocuoiky.R
import com.example.baocaocuoiky.data.model.*
import com.example.baocaocuoiky.databinding.ActivityPostDetailBinding
import com.example.baocaocuoiky.databinding.DialogSendRequestBinding
import java.util.concurrent.TimeUnit

/** Screen source: Figma 08_Item_Detail_Screen (node 16:398). */
class PostDetailActivity : AppCompatActivity() {

    companion object {
        /** Favorite card CTA opens the same validated request dialog as the detail action. */
        const val EXTRA_OPEN_REQUEST_DIALOG = "EXTRA_OPEN_REQUEST_DIALOG"
    }

    private lateinit var binding: ActivityPostDetailBinding
    private val viewModel: PostDetailViewModel by viewModels()
    private var postId: String = ""
    private var galleryUrls: List<String> = emptyList()
    private var galleryIndex: Int = 0
    private var pendingAutoRequest: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPostDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        window.statusBarColor = ContextCompat.getColor(this, R.color.white)
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = true

        postId = intent.getStringExtra("EXTRA_POST_ID").orEmpty()
        if (postId.isBlank()) {
            finish()
            return
        }

        // Consume this one-shot request only on fresh navigation, never on rotation.
        pendingAutoRequest = savedInstanceState == null &&
            intent.getBooleanExtra(EXTRA_OPEN_REQUEST_DIALOG, false)

        // Do not treat a cold Firestore cache as a deleted post.
        viewModel.isLoadingPost.observe(this) { loading ->
            if (loading) {
                binding.btnPrimaryAction.isEnabled = false
                binding.btnPrimaryAction.text = "Đang tải bài đăng..."
            }
        }
        viewModel.loadError.observe(this) { error ->
            if (!error.isNullOrBlank() && !isFinishing) {
                Toast.makeText(this, error, Toast.LENGTH_LONG).show()
                finish()
            }
        }
        // Setup observers
        viewModel.uiState.observe(this) { state ->
            if (state == null) {
                Toast.makeText(
                    this,
                    "Không tìm thấy bài đăng hoặc phiên đăng nhập không hợp lệ.",
                    Toast.LENGTH_SHORT
                ).show()
                finish()
                return@observe
            }
            displayPost(state)
            updateFavoriteIcon(state.isFavorite)
            updateRequestUI(state)
        }

        viewModel.loadPost(postId)
        viewModel.syncVersion.observe(this) { viewModel.loadPost(postId) }

        binding.btnBack.setOnClickListener { finish() }
        binding.btnShare.setOnClickListener { sharePost() }
        binding.btnFavorite.setOnClickListener {
            binding.btnFavorite.isEnabled = false
            viewModel.toggleFavoriteConfirmed(postId) { isFav, error ->
                if (isFinishing || isDestroyed) return@toggleFavoriteConfirmed
                runOnUiThread {
                    binding.btnFavorite.isEnabled = true
                    Toast.makeText(this,
                        if (isFav == null) (error ?: "Không đồng bộ được yêu thích")
                        else if (isFav) "Đã lưu vào danh sách yêu thích"
                        else "Đã bỏ yêu thích", Toast.LENGTH_SHORT).show()
                }
            }
        }
        // Simple multi-image fallback without adding a new ViewPager dependency.
        binding.imgPostDetail.setOnClickListener {
            if (galleryUrls.size > 1) {
                galleryIndex = (galleryIndex + 1) % galleryUrls.size
                showGalleryImage()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadPost(postId)
    }

    private fun updateFavoriteIcon(isFavorite: Boolean) {
        binding.btnFavorite.setImageResource(
            if (isFavorite) R.drawable.cs_detail_ic_heart_filled
            else R.drawable.cs_detail_ic_heart_outline
        )
        binding.btnFavorite.contentDescription =
            if (isFavorite) "B\u1ecf y\u00eau th\u00edch" else "Y\u00eau th\u00edch"
    }

    private fun displayPost(state: PostDetailUiState) {
        val post = state.post
        binding.tvTitle.text = post.title
        binding.tvCategory.text = post.categoryName
        binding.tvCondition.text = "T\u00ecnh tr\u1ea1ng: M\u1edbi ${post.conditionPercent}%"
        binding.tvPostTime.text = formatPostedAt(post.createdAt)
        binding.tvLocation.text = "\u0110\u1ecba \u0111i\u1ec3m nh\u1eadn: ${post.pickupLocation}"
        binding.tvDescription.text = post.description
        binding.tvOwnerName.text = buildString {
            append(post.ownerName)
            if (post.ownerClass.isNotBlank()) append(" (${post.ownerClass})")
        }
        // Retain the old view ID but the class is merged into the Figma name row.
        binding.tvOwnerClass.text = post.ownerClass
        binding.tvOwnerClass.visibility = View.GONE
        binding.tvOwnerInitial.text = abbreviateName(post.ownerName)

        // The current User/Post models have no verifiedStudent, rating or reviewCount.
        // Do not display fabricated Figma demo values as real account facts.
        binding.tvOwnerVerified.visibility = View.GONE
        binding.tvOwnerRating.visibility = View.GONE

        if (post.postType == PostType.GIVE_AWAY) {
            binding.tvTypeBadge.text = "0\u0111 GIVE_AWAY (CHO T\u1eb6NG)"
            binding.tvTypeBadge.setTextColor(ContextCompat.getColor(this, R.color.status_green))
            binding.tvTypeBadge.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.status_green_bg)
            )
            binding.layoutExchangeBox.visibility = View.GONE
        } else {
            binding.tvTypeBadge.text = "EXCHANGE (TRAO \u0110\u1ed4I)"
            binding.tvTypeBadge.setTextColor(ContextCompat.getColor(this, R.color.primary_blue))
            binding.tvTypeBadge.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.primary_blue_light)
            )
            binding.layoutExchangeBox.visibility = View.VISIBLE
            binding.tvExchangeNote.text = post.exchangeNote.ifBlank { "Trao \u0111\u1ed5i \u0111\u1ed3 d\u00f9ng h\u1ecdc t\u1eadp" }
        }
        binding.tvStatusBadge.text = when (post.postStatus) {
            PostStatus.AVAILABLE -> "AVAILABLE (C\u00d2N \u0110\u1ed2)"
            PostStatus.TAKEN -> "TAKEN (\u0110\u00c3 CHO)"
            PostStatus.EXCHANGED -> "EXCHANGED (\u0110\u00c3 TRAO)"
            PostStatus.PENDING -> "PENDING (CHỜ DUYỆT)"
            PostStatus.HIDDEN -> "HIDDEN (\u0110\u00c3 \u1ea8N)"
            PostStatus.DELETED -> "DELETED (ĐÃ XÓA)"
            else -> "TRẠNG THÁI KHÔNG HỢP LỆ"
        }
        val available = post.postStatus == PostStatus.AVAILABLE
        binding.tvStatusBadge.setTextColor(ContextCompat.getColor(
            this, if (available) R.color.status_green else R.color.status_orange
        ))
        binding.tvStatusBadge.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(
            this, if (available) R.color.status_green_bg else R.color.status_orange_bg
        ))

        galleryUrls = (listOf(post.imageUrl) + post.imageUrls).filter { it.isNotBlank() }.distinct()
        galleryIndex = 0
        showGalleryImage()
        maybeOpenFavoriteRequestDialog(state)
    }

    /** Reuses the normal validated flow; an owner, unavailable post or repeat requester
     *  must never see an automatically opened request dialog. */
    private fun maybeOpenFavoriteRequestDialog(state: PostDetailUiState) {
        if (!pendingAutoRequest) return
        pendingAutoRequest = false
        if (state.canSendRequest) {
            showSendRequestDialog(state.post)
        }
    }

    private fun showGalleryImage() {
        Glide.with(this)
            .load(galleryUrls.getOrNull(galleryIndex))
            .placeholder(android.R.drawable.ic_menu_gallery)
            .error(android.R.drawable.ic_menu_gallery)
            .into(binding.imgPostDetail)
        binding.tvGalleryIndicator.visibility = if (galleryUrls.size > 1) View.VISIBLE else View.GONE
        if (galleryUrls.size > 1) {
            binding.tvGalleryIndicator.text = "${galleryIndex + 1} / ${galleryUrls.size}"
        }
    }

    private fun sharePost() {
        val post = viewModel.uiState.value?.post ?: return
        val text = buildString {
            append(post.title)
            append("\n")
            append(post.description)
            if (post.pickupLocation.isNotBlank()) {
                append("\n\u0110\u1ecba \u0111i\u1ec3m nh\u1eadn: ")
                append(post.pickupLocation)
            }
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, post.title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(send, "Chia s\u1ebb b\u00e0i \u0111\u0103ng"))
    }

    private fun abbreviateName(fullName: String): String {
        val words = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return words.take(3).mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("").ifBlank { "SV" }
    }

    private fun formatPostedAt(timeMillis: Long): String {
        if (timeMillis <= 0L) return "\u0110\u0103ng g\u1ea7n \u0111\u00e2y"
        val age = (System.currentTimeMillis() - timeMillis).coerceAtLeast(0L)
        val min = TimeUnit.MILLISECONDS.toMinutes(age)
        val hour = TimeUnit.MILLISECONDS.toHours(age)
        val day = TimeUnit.MILLISECONDS.toDays(age)
        return when {
            min < 1L -> "\u0110\u0103ng v\u1eeba xong"
            min < 60L -> "\u0110\u0103ng $min ph\u00fat tr\u01b0\u1edbc"
            hour < 24L -> "\u0110\u0103ng $hour gi\u1edd tr\u01b0\u1edbc"
            day < 30L -> "\u0110\u0103ng $day ng\u00e0y tr\u01b0\u1edbc"
            else -> "\u0110\u0103ng h\u01a1n 1 th\u00e1ng tr\u01b0\u1edbc"
        }
    }

    private fun showSendIcon(show: Boolean) {
        binding.btnPrimaryAction.icon = if (show) {
            ContextCompat.getDrawable(this, R.drawable.cs_detail_ic_send)
        } else null
    }

    private fun updateRequestUI(state: PostDetailUiState) {
        val post = state.post
        val myRequest = state.myRequest
        val currentUser = state.currentUser

        binding.btnSecondaryAction.visibility = View.GONE
        binding.tvRequestStatusBanner.visibility = View.GONE
        showSendIcon(false)

        if (state.isOwner) {
            binding.tvRequestStatusBanner.visibility = View.VISIBLE
            binding.tvRequestStatusBanner.text =
                "\u0110\u00e2y l\u00e0 b\u00e0i \u0111\u0103ng c\u1ee7a b\u1ea1n (${post.requestCount} l\u01b0\u1ee3t \u0111\u0103ng k\u00fd)."
            binding.btnPrimaryAction.isEnabled = true
            binding.btnPrimaryAction.text = "XEM Y\u00caU C\u1ea6U NH\u1eacN \u0110\u1ed2"
            binding.btnPrimaryAction.setOnClickListener {
                startActivity(Intent(this, RequestsActivity::class.java).apply {
                    putExtra("EXTRA_INITIAL_TAB", 1)
                })
            }
            return
        }

        when {
            myRequest != null -> {
                binding.tvRequestStatusBanner.visibility = View.VISIBLE
                when (myRequest.requestStatus) {
                    RequestStatus.PENDING -> {
                        binding.tvRequestStatusBanner.text =
                            "Y\u00eau c\u1ea7u c\u1ee7a b\u1ea1n \u0111ang ch\u1edd ch\u1ee7 b\u00e0i \u0111\u0103ng duy\u1ec7t."
                        binding.btnSecondaryAction.visibility = View.VISIBLE
                        binding.btnSecondaryAction.text = "H\u1ee7y y\u00eau c\u1ea7u"
                        binding.btnSecondaryAction.setOnClickListener {
                            viewModel.cancelRequestConfirmed(post.postId, myRequest.requestId) { ok, error ->
                                Toast.makeText(this,
                                    if (ok) "Đã hủy yêu cầu!" else (error ?: "Không thể hủy yêu cầu"),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        binding.btnPrimaryAction.isEnabled = false
                        binding.btnPrimaryAction.text = "\u0110ANG CH\u1ecc DUY\u1ec6T"
                    }
                    RequestStatus.ACCEPTED -> {
                        binding.tvRequestStatusBanner.text =
                            "Ch\u00fac m\u1eebng! B\u1ea1n \u0111\u00e3 \u0111\u01b0\u1ee3c ch\u1ecdn nh\u1eadn m\u00f3n \u0111\u1ed3 n\u00e0y."
                        binding.btnPrimaryAction.isEnabled = true
                        binding.btnPrimaryAction.text = "LI\u00caN H\u1ec6 S\u0110T / ZALO"
                        binding.btnPrimaryAction.setOnClickListener {
                            val contact = viewModel.getAuthorizedContact(myRequest.requestId)
                            if (contact != null) {
                                ContactBottomSheet.show(this, contact)
                            } else {
                                Toast.makeText(
                                    this,
                                    "Bạn không có quyền xem thông tin liên hệ này.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                    RequestStatus.REJECTED -> {
                        binding.tvRequestStatusBanner.text =
                            myRequest.rejectReason.ifBlank { "Chủ bài đã từ chối yêu cầu của bạn." }
                        binding.btnPrimaryAction.isEnabled = false
                        binding.btnPrimaryAction.text = "KH\u00d4NG \u0110\u01af\u1ee2C CH\u1eccN"
                    }
                    else -> {
                        binding.tvRequestStatusBanner.text = "B\u1ea1n \u0111\u00e3 h\u1ee7y y\u00eau c\u1ea7u tr\u01b0\u1edbc \u0111\u00f3."
                        binding.btnPrimaryAction.isEnabled = false
                        binding.btnPrimaryAction.text = "\u0110\u00c3 H\u1ee6Y Y\u00caU C\u1ea6U"
                    }
                }
            }
            post.postStatus != PostStatus.AVAILABLE -> {
                binding.btnPrimaryAction.isEnabled = false
                binding.btnPrimaryAction.text = "M\u00d3N \u0110\u1ed2 \u0110\u00c3 H\u1ebeT"
            }
            else -> {
                binding.btnPrimaryAction.isEnabled = true
                val giveaway = post.postType == PostType.GIVE_AWAY
                binding.btnPrimaryAction.text =
                    if (giveaway) "G\u1eecI Y\u00caU C\u1ea6U NH\u1eacN \u0110\u1ed2" else "\u0110\u1ec0 XU\u1ea4T TRAO \u0110\u1ed4I"
                showSendIcon(true)
                binding.btnPrimaryAction.setOnClickListener {
                    showSendRequestDialog(post)
                }
            }
        }
    }

    private fun showSendRequestDialog(post: Post) {
        val dialogBinding = DialogSendRequestBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(this)
            .setTitle(if (post.postType == PostType.GIVE_AWAY) "\u0110\u0103ng k\u00fd nh\u1eadn \u0111\u1ed3" else "\u0110\u1ec1 xu\u1ea5t trao \u0111\u1ed5i")
            .setView(dialogBinding.root)
            .setNegativeButton("\u0110\u00f3ng", null)
            .setPositiveButton("G\u1eedi y\u00eau c\u1ea7u", null)
            .create()

        dialog.setOnShowListener {
            val positiveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            positiveBtn.isEnabled = false
            fun updateSendEnabled() {
                val len = dialogBinding.edtRequestMessage.text?.toString()?.trim()?.length ?: 0
                positiveBtn.isEnabled = len in 1..200 && dialogBinding.cbContactConsent.isChecked
            }
            dialogBinding.cbContactConsent.setOnCheckedChangeListener { _, _ -> updateSendEnabled() }
            dialogBinding.edtRequestMessage.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val len = s?.toString()?.trim()?.length ?: 0
                    dialogBinding.tvCharCount.text = "$len/200"
                    updateSendEnabled()
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
            positiveBtn.setOnClickListener {
                val msg = dialogBinding.edtRequestMessage.text.toString().trim()
                positiveBtn.isEnabled = false
                viewModel.sendRequestConfirmed(post.postId, msg,
                    dialogBinding.cbContactConsent.isChecked) { sent, error ->
                    if (isFinishing || isDestroyed) return@sendRequestConfirmed
                    runOnUiThread {
                        positiveBtn.isEnabled = true
                        if (sent) {
                            Toast.makeText(this, "Đã gửi yêu cầu lên Firebase!", Toast.LENGTH_SHORT).show()
                            dialog.dismiss()
                        } else {
                            Toast.makeText(this,
                                error ?: "Không gửi được yêu cầu, vui lòng thử lại",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            }
        }
        dialog.show()
        dialog.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
    }
}
