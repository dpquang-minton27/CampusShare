package com.example.baocaocuoiky.ui.detail

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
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

        val uid = viewModel.getCurrentUserId() ?: run {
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
            onAccept = { req -> confirmAccept(req) },
            onReject = { req ->
                viewModel.rejectRequest(req.requestId, "Chủ bài đăng đã từ chối")
            },
            onCancel = { req ->
                viewModel.cancelRequest(req.requestId)
            },
            onContact = { req ->
                val contact = viewModel.getAuthorizedContact(req.requestId)
                if (contact != null) {
                    ContactBottomSheet.show(this, contact)
                } else {
                    Toast.makeText(this, "Bạn không có quyền xem thông tin liên hệ này.", Toast.LENGTH_SHORT).show()
                }
            }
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
        viewModel.syncVersion.observe(this) {
            viewModel.loadRequests(currentTab == 1)
        }

        viewModel.actionResult.observe(this) { result ->
            result ?: return@observe
            when (result) {
                is RequestActionResult.AcceptSuccess -> {
                    Toast.makeText(this, "Đã chốt giao dịch! +20 Điểm Sống Xanh", Toast.LENGTH_LONG).show()
                }
                RequestActionResult.RejectSuccess -> {
                    Toast.makeText(this, "Đã từ chối yêu cầu", Toast.LENGTH_SHORT).show()
                }
                RequestActionResult.CancelSuccess -> {
                    Toast.makeText(this, "Đã hủy yêu cầu", Toast.LENGTH_SHORT).show()
                }
                is RequestActionResult.Failure -> {
                    Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
                }
            }
            viewModel.clearActionResult()
        }

        currentTab = intent.getIntExtra("EXTRA_INITIAL_TAB", 0)
        binding.tabLayoutRequests.getTabAt(currentTab)?.select()

        binding.tabLayoutRequests.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                currentTab = tab?.position ?: 0
                viewModel.loadRequests(currentTab == 1)
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })

        viewModel.loadRequests(currentTab == 1)
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadRequests(currentTab == 1)
    }

    private fun confirmAccept(req: ExchangeRequest) {
        AlertDialog.Builder(this)
            .setTitle("Chấp nhận người nhận này?")
            .setMessage("Hệ thống sẽ chốt giao dịch cho ${req.requesterName}, từ chối các yêu cầu còn lại và cộng +20 Điểm Sống Xanh. Thông tin liên hệ của bạn sẽ được chia sẻ với người nhận.")
            .setNegativeButton("Quay lại", null)
            .setPositiveButton("Đồng ý") { _, _ ->
                viewModel.acceptRequest(req.postId, req.requestId)
            }
            .show()
    }
}
