package com.example.baocaocuoiky.ui.detail

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.baocaocuoiky.data.local.SessionManager
import com.example.baocaocuoiky.data.model.ExchangeRequest
import com.example.baocaocuoiky.databinding.ActivityRequestsBinding
import com.google.android.material.tabs.TabLayout

class RequestsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRequestsBinding
    private val viewModel: RequestsViewModel by viewModels()
    private lateinit var adapter: RequestAdapter
    private var currentTab = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRequestsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val uid = SessionManager.getCurrentUser(this)?.userId ?: run {
            finish()
            return
        }

        binding.btnBack.setOnClickListener { finish() }

        adapter = RequestAdapter(
            items = emptyList(),
            isReceivedTab = false,
            onOpenPost = { req ->
                startActivity(Intent(this, PostDetailActivity::class.java).apply {
                    putExtra("EXTRA_POST_ID", req.postId)
                })
            },
            onAccept = { req -> confirmAccept(req, uid) },
            onReject = { req ->
                viewModel.rejectRequest(req.requestId, "Chủ bài đăng đã từ chối", uid)
                Toast.makeText(this, "Đã từ chối yêu cầu", Toast.LENGTH_SHORT).show()
            },
            onCancel = { req ->
                viewModel.cancelRequest(req.requestId, uid)
                Toast.makeText(this, "Đã hủy yêu cầu", Toast.LENGTH_SHORT).show()
            },
            onContact = { req -> ContactBottomSheet.show(this, req, uid) }
        )

        binding.rvRequests.layoutManager = LinearLayoutManager(this)
        binding.rvRequests.adapter = adapter

        // Observe ViewModel
        viewModel.sentRequests.observe(this) { requests ->
            if (currentTab == 0) {
                adapter.updateData(requests, false)
                binding.tvEmptyRequests.visibility = if (requests.isEmpty()) View.VISIBLE else View.GONE
            }
        }

        viewModel.receivedRequests.observe(this) { requests ->
            if (currentTab == 1) {
                adapter.updateData(requests, true)
                binding.tvEmptyRequests.visibility = if (requests.isEmpty()) View.VISIBLE else View.GONE
            }
        }

        currentTab = intent.getIntExtra("EXTRA_INITIAL_TAB", 0)
        binding.tabLayoutRequests.getTabAt(currentTab)?.select()

        binding.tabLayoutRequests.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                currentTab = tab?.position ?: 0
                viewModel.loadRequests(uid, currentTab == 1)
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })

        viewModel.loadRequests(uid, currentTab == 1)
    }

    private fun confirmAccept(req: ExchangeRequest, uid: String) {
        AlertDialog.Builder(this)
            .setTitle("Chấp nhận người nhận này?")
            .setMessage("Hệ thống sẽ chốt giao dịch cho ${req.requesterName}, tự động từ chối các yêu cầu còn lại và cộng cho bạn +20 Điểm Sống Xanh.")
            .setNegativeButton("Quay lại", null)
            .setPositiveButton("Đồng ý") { _, _ ->
                viewModel.acceptRequest(req.postId, req.requestId, uid)
                Toast.makeText(this, "Đã chốt giao dịch! +20 Điểm Sống Xanh", Toast.LENGTH_LONG).show()
                viewModel.loadRequests(uid, currentTab == 1)
            }
            .show()
    }
}
