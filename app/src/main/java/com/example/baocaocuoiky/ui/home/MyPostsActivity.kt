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
import com.example.baocaocuoiky.data.local.SessionManager
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.databinding.ActivityMyPostsBinding
import com.example.baocaocuoiky.ui.detail.PostDetailActivity
import com.example.baocaocuoiky.ui.detail.RequestsActivity

class MyPostsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMyPostsBinding
    private val viewModel: MyPostsViewModel by viewModels()
    private lateinit var adapter: MyPostAdapter
    private var selectedTab = 0 // 0: Đang hiển thị, 1: Chờ duyệt, 2: Đã hoàn tất

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMyPostsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Setup observer
        viewModel.postsState.observe(this) { state ->
            binding.tvTabActiveCount.text = state.activePosts.size.toString()
            binding.tvTabPendingCount.text = state.pendingPosts.size.toString()
            binding.tvTabCompletedCount.text = state.completedPosts.size.toString()
            
            val showing = when (selectedTab) {
                0 -> state.activePosts
                1 -> state.pendingPosts
                else -> state.completedPosts
            }
            
            adapter.updateData(showing)
            binding.tvEmptyMyPosts.visibility = if (showing.isEmpty()) View.VISIBLE else View.GONE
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
            onDeletePost = { post -> confirmDeletePost(post) }
        )

        binding.rvMyPosts.layoutManager = LinearLayoutManager(this)
        binding.rvMyPosts.adapter = adapter

        binding.tabActive.setOnClickListener { switchTab(0) }
        binding.tabPending.setOnClickListener { switchTab(1) }
        binding.tabCompleted.setOnClickListener { switchTab(2) }
        
        // Initial load
        val uid = SessionManager.getCurrentUser(this)?.userId
        if (uid != null) {
            viewModel.loadMyPosts(uid)
        }
    }

    override fun onResume() {
        super.onResume()
        val uid = SessionManager.getCurrentUser(this)?.userId
        if (uid != null) {
            viewModel.loadMyPosts(uid)
        }
    }

    private fun switchTab(tabIndex: Int) {
        selectedTab = tabIndex
        updateTabStyles()
        val uid = SessionManager.getCurrentUser(this)?.userId
        if (uid != null) {
            viewModel.loadMyPosts(uid)
        }
    }

    private fun updateTabStyles() {
        styleTab(binding.tabActive, binding.tvTabActiveLabel, binding.tvTabActiveCount, selectedTab == 0)
        styleTab(binding.tabPending, binding.tvTabPendingLabel, binding.tvTabPendingCount, selectedTab == 1)
        styleTab(binding.tabCompleted, binding.tvTabCompletedLabel, binding.tvTabCompletedCount, selectedTab == 2)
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

    private fun confirmDeletePost(post: Post) {
        AlertDialog.Builder(this)
            .setTitle("Xóa bài đăng?")
            .setMessage("Bạn chắc chắn muốn xóa \"${post.title}\" không?")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa") { _, _ ->
                val uid = SessionManager.getCurrentUser(this)?.userId
                if (uid != null) {
                    viewModel.deletePost(post.postId, uid)
                    Toast.makeText(this, "Đã xóa bài đăng!", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }
}
