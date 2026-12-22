package com.example.baocaocuoiky.ui.home

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.baocaocuoiky.R
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.databinding.ActivityMyPostsBinding
import com.example.baocaocuoiky.ui.detail.PostDetailActivity

class MyPostsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMyPostsBinding
    private val viewModel: MyPostsViewModel by viewModels()
    private lateinit var adapter: MyPostAdapter
    private var selectedTab = 0 // 0: Đang hiển thị, 1: Chờ duyệt, 2: Đã hoàn tất, 3: Đã ẩn

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMyPostsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Setup observer
        viewModel.postsState.observe(this) { state ->
            binding.tvTabActiveCount.text = state.activePosts.size.toString()
            binding.tvTabPendingCount.text = state.pendingPosts.size.toString()
            binding.tvTabCompletedCount.text = state.completedPosts.size.toString()
            binding.tvTabHiddenCount.text = state.hiddenPosts.size.toString()
            
            val showing = when (selectedTab) {
                0 -> state.activePosts
                1 -> state.pendingPosts
                2 -> state.completedPosts
                else -> state.hiddenPosts
            }
            
            adapter.updateData(showing)
            binding.tvEmptyMyPosts.visibility = if (showing.isEmpty()) View.VISIBLE else View.GONE
        }
        viewModel.syncVersion.observe(this) {
            viewModel.loadMyPosts()
        }

        binding.btnBack.setOnClickListener { finish() }

        val openCreate = View.OnClickListener {
            startActivity(Intent(this, CreatePostActivity::class.java))
        }
        binding.btnAddPostTop.setOnClickListener(openCreate)
        binding.fabAddPost.setOnClickListener(openCreate)

        adapter = MyPostAdapter(
            items = emptyList(),
            onOpenDetail = { post ->
                startActivity(Intent(this, PostDetailActivity::class.java).apply {
                    putExtra("EXTRA_POST_ID", post.postId)
                })
            },
            onViewRequests = { post ->
                startActivity(Intent(this, com.example.baocaocuoiky.ui.detail.PostRequestsActivity::class.java).apply {
                    putExtra("EXTRA_POST_ID", post.postId)
                })
            },
            onEditPost = { post ->
                startActivity(Intent(this, EditPostActivity::class.java).apply {
                    putExtra(EditPostActivity.EXTRA_POST_ID, post.postId)
                })
            },
            onToggleHidePost = { post -> handleToggleHidePost(post) },
            onDeletePost = { post -> confirmDeletePost(post) }
        )

        binding.rvMyPosts.layoutManager = LinearLayoutManager(this)
        binding.rvMyPosts.adapter = adapter

        binding.tabActive.setOnClickListener { switchTab(0) }
        binding.tabPending.setOnClickListener { switchTab(1) }
        binding.tabCompleted.setOnClickListener { switchTab(2) }
        binding.tabHidden.setOnClickListener { switchTab(3) }
        
        // Initial load
        viewModel.loadMyPosts()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadMyPosts()
    }

    private fun switchTab(tabIndex: Int) {
        selectedTab = tabIndex
        updateTabStyles()
        viewModel.loadMyPosts()
    }

    private fun updateTabStyles() {
        styleTab(binding.tabActive, binding.tvTabActiveLabel, binding.tvTabActiveCount, selectedTab == 0)
        styleTab(binding.tabPending, binding.tvTabPendingLabel, binding.tvTabPendingCount, selectedTab == 1)
        styleTab(binding.tabCompleted, binding.tvTabCompletedLabel, binding.tvTabCompletedCount, selectedTab == 2)
        styleTab(binding.tabHidden, binding.tvTabHiddenLabel, binding.tvTabHiddenCount, selectedTab == 3)
    }

    private fun styleTab(container: View, label: TextView, badge: TextView, active: Boolean) {
        val blue = ContextCompat.getColor(this, R.color.primary_blue)
        val white = ContextCompat.getColor(this, R.color.white)

        if (active) {
            container.setBackgroundResource(R.drawable.bg_pill_blue)
            label.setTextColor(white)
            badge.setBackgroundResource(R.drawable.bg_circle_white_border)
            badge.setTextColor(blue)
        } else {
            container.setBackgroundResource(R.drawable.bg_pill_outline)
            label.setTextColor(blue)
            badge.setBackgroundResource(R.drawable.bg_circle_light_blue)
            badge.setTextColor(blue)
        }
    }

    private fun handleToggleHidePost(post: Post) {
        val hide = post.postStatus != com.example.baocaocuoiky.data.model.PostStatus.HIDDEN
        viewModel.setHiddenConfirmed(post.postId, hide) { ok, error ->
            Toast.makeText(this,
                if (ok) (if (hide) "Đã ẩn bài đăng" else "Đã khôi phục bài đăng")
                else (error ?: "Không thể đổi trạng thái bài đăng"),
                Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmDeletePost(post: Post) {
        AlertDialog.Builder(this)
            .setTitle("Xóa bài đăng?")
            .setMessage("Bạn chắc chắn muốn xóa \"${post.title}\" không?")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa") { _, _ ->
                viewModel.deletePostConfirmed(post.postId) { ok, warning ->
                    val message = if (ok) {
                        warning ?: "Đã xóa bài đăng!"
                    } else {
                        warning ?: "Không thể xóa bài đăng này!"
                    }
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                }
            }
            .show()
    }
}
