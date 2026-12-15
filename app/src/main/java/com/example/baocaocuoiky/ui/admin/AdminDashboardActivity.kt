package com.example.baocaocuoiky.ui.admin

import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.baocaocuoiky.R
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.databinding.ActivityAdminDashboardBinding
import com.example.baocaocuoiky.databinding.DialogAdminRejectBinding
import com.example.baocaocuoiky.ui.auth.LoginActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
class AdminDashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminDashboardBinding
    private val viewModel: AdminViewModel by viewModels()
    private lateinit var postAdapter: AdminPostAdapter
    private lateinit var userAdapter: AdminUserAdapter

    private var mainTab = 0   // 0: Bài đăng, 1: Sinh viên
    private var subFilter = 0 // Tab 0: (0=Chờ duyệt, 1=Tất cả, 2=Đang hiển thị) | Tab 1: (0=Tất cả, 1=Hoạt động, 2=Đã khóa)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)


        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val safeInsets = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout()
            )

            view.setPadding(
                safeInsets.left,
                safeInsets.top,
                safeInsets.right,
                safeInsets.bottom
            )

            insets
        }

        ViewCompat.requestApplyInsets(binding.root)

        // Setup observers
        viewModel.stats.observe(this) { stats ->
            binding.tvStatTotalPosts.text = stats.totalPosts.toString()
            binding.tvStatPending.text = stats.pendingPosts.toString()
            binding.tvStatStudents.text = stats.totalStudents.toString()
            binding.tvStatCompleted.text = stats.completedPosts.toString()
        }
        
        viewModel.posts.observe(this) { posts ->
            postAdapter.updateData(posts)
            updateEmptyState()
        }
        
        viewModel.users.observe(this) { users ->
            userAdapter.updateData(users)
            updateEmptyState()
        }
        viewModel.syncVersion.observe(this) {
            refreshUI()
        }

        postAdapter = AdminPostAdapter(
            items = emptyList(),
            onOpenDetail = { post ->
                startActivity(Intent(this, AdminPostDetailActivity::class.java).apply {
                    putExtra("EXTRA_POST_ID", post.postId)
                })
            },
            onApprove = { post ->
                viewModel.approvePostConfirmed(post.postId) { ok, error ->
                    val msg = if (ok) "Đã duyệt bài: ${post.title}"
                              else error ?: "Không thể duyệt bài trên Firestore"
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    if (ok) refreshUI()
                }
            },
            onDelete = { post -> showRejectDialog(post) }
        )

        userAdapter = AdminUserAdapter(emptyList()) { user ->
            viewModel.toggleLockUserConfirmed(user.userId) { lockedNow, error ->
                val msg = when (lockedNow) {
                    true -> "Đã khóa tài khoản ${user.fullName}"
                    false -> "Đã mở khóa ${user.fullName}"
                    null -> error ?: "Không có quyền thay đổi trạng thái tài khoản này"
                }
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                if (lockedNow != null) refreshUI()
            }
        }

        binding.rvAdminList.layoutManager = LinearLayoutManager(this)

        binding.navTabPosts.setOnClickListener { switchMainTab(0) }
        binding.navTabUsers.setOnClickListener { switchMainTab(1) }
        binding.cardStatPending.setOnClickListener {
            subFilter = 0
            refreshUI()
        }
        binding.cardStatStudents.setOnClickListener { switchMainTab(1) }

        binding.pillFilter1.setOnClickListener { subFilter = 0; refreshUI() }
        binding.pillFilter2.setOnClickListener { subFilter = 1; refreshUI() }
        binding.pillFilter3.setOnClickListener { subFilter = 2; refreshUI() }

        binding.edtAdminSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { refreshUI() }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnAdminLogout.setOnClickListener {
            viewModel.logout()
            startActivity(Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
        }

        // Initial load
        viewModel.loadPosts()
        viewModel.loadUsers()
        switchMainTab(0)
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadPosts()
        viewModel.loadUsers()
        refreshUI()
    }
    
    private fun switchMainTab(tab: Int) {
        mainTab = tab
        subFilter = 0
        binding.edtAdminSearch.setText("")

        val blue = ContextCompat.getColor(this, R.color.primary_blue)
        val gray = ContextCompat.getColor(this, R.color.text_secondary)

        if (tab == 0) {
            binding.tvHeaderTitle.text = "Quản Trị Hệ Thống"
            binding.tvHeaderSubtitle.text = "CampusShare UTE"
            binding.layoutStatsGrid.visibility = View.VISIBLE
            binding.edtAdminSearch.hint = "Tìm bài đăng, người đăng, MSV..."

            binding.icNavPosts.imageTintList = ColorStateList.valueOf(blue)
            binding.tvNavPosts.setTextColor(blue)
            binding.icNavUsers.imageTintList = ColorStateList.valueOf(gray)
            binding.tvNavUsers.setTextColor(gray)

            binding.rvAdminList.adapter = postAdapter
        } else {
            binding.tvHeaderTitle.text = "Danh Sách Sinh Viên"
            binding.tvHeaderSubtitle.text = "Quản lý tài khoản & Điểm Sống Xanh UTE"
            binding.layoutStatsGrid.visibility = View.GONE
            binding.edtAdminSearch.hint = "Tìm họ tên, MSV hoặc lớp học phần..."

            binding.icNavUsers.imageTintList = ColorStateList.valueOf(blue)
            binding.tvNavUsers.setTextColor(blue)
            binding.icNavPosts.imageTintList = ColorStateList.valueOf(gray)
            binding.tvNavPosts.setTextColor(gray)

            binding.rvAdminList.adapter = userAdapter
        }
        refreshUI()
    }

    private fun refreshUI() {
        val query = binding.edtAdminSearch.text?.toString()?.trim()?.lowercase().orEmpty()
        
        if (mainTab == 0) {
            viewModel.filterPosts(subFilter, query)
        } else {
            viewModel.filterUsers(subFilter, query)
        }
        
        // Update filter pill styles
        stylePill(binding.pillFilter1, subFilter == 0)
        stylePill(binding.pillFilter2, subFilter == 1)
        stylePill(binding.pillFilter3, subFilter == 2)
        
        updateEmptyState()
    }
    
    private fun updateEmptyState() {
        if (mainTab == 0) {
            val posts = viewModel.posts.value.orEmpty()
            binding.rvAdminList.visibility = if (posts.isEmpty()) View.GONE else View.VISIBLE
            binding.tvAdminEmpty.visibility = if (posts.isEmpty()) View.VISIBLE else View.GONE
        } else {
            val users = viewModel.users.value.orEmpty()
            binding.rvAdminList.visibility = if (users.isEmpty()) View.GONE else View.VISIBLE
            binding.tvAdminEmpty.visibility = if (users.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun stylePill(pill: TextView, active: Boolean) {
        val blue = ContextCompat.getColor(this, R.color.primary_blue)
        val white = ContextCompat.getColor(this, R.color.white)
        pill.setBackgroundResource(if (active) R.drawable.bg_pill_blue else R.drawable.bg_pill_outline)
        pill.setTextColor(if (active) white else blue)
    }

    private fun showRejectDialog(post: Post) {
        val dialogBinding = DialogAdminRejectBinding.inflate(layoutInflater)
        dialogBinding.tvRejectSubtitle.text = "Chọn hoặc nhập lý do gửi thông báo đến sinh viên ${post.ownerName}:"

        val dialog = AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        dialogBinding.btnCancelReject.setOnClickListener { dialog.dismiss() }
        dialogBinding.btnConfirmReject.setOnClickListener {
            val selectedText = when (dialogBinding.rgRejectReasons.checkedRadioButtonId) {
                R.id.rbReason1 -> dialogBinding.rbReason1.text.toString()
                R.id.rbReason2 -> dialogBinding.rbReason2.text.toString()
                else -> dialogBinding.rbReason3.text.toString()
            }
            val note = dialogBinding.edtCustomReason.text.toString().trim()
            val finalReason = if (note.isNotEmpty()) "$selectedText ($note)" else selectedText

            viewModel.hidePostConfirmed(post.postId) { ok, error ->
                val msg = if (ok) "Đã ẩn bài: $finalReason"
                          else error ?: "Không gỡ được bài trên Firestore"
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                if (ok) {
                    dialog.dismiss()
                    refreshUI()
                }
            }
        }

        dialog.show()
    }
}
