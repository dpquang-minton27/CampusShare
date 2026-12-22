package com.example.baocaocuoiky.ui.detail

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.baocaocuoiky.MainActivity
import com.example.baocaocuoiky.databinding.FragmentFavoritesBinding

/** Figma 16:656: vertical favorite cards. The bottom navigation belongs to MainActivity. */
class FavoritesFragment : Fragment() {

    private var _binding: FragmentFavoritesBinding? = null
    private val binding get() = requireNotNull(_binding)
    private lateinit var adapter: FavoritePostAdapter
    private val viewModel: FavoritesViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFavoritesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = FavoritePostAdapter(
            onOpenDetail = { post -> openDetail(post.postId, false) },
            onRequest = { post -> openDetail(post.postId, true) }
        )
        binding.rvFavorites.layoutManager = LinearLayoutManager(requireContext())
        binding.rvFavorites.adapter = adapter
        
        // Observe ViewModel
        viewModel.favoriteRows.observe(viewLifecycleOwner) { rows ->
            adapter.submitList(rows.toList())
            binding.tvEmptyFav.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
        }
        viewModel.syncVersion.observe(viewLifecycleOwner) {
            viewModel.loadFavorites()
        }
        viewModel.favoriteError.observe(viewLifecycleOwner) { error ->
            if (!error.isNullOrBlank()) {
                Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show()
                viewModel.clearFavoriteError()
            }
        }
        
        binding.btnFavBack.setOnClickListener {
            (activity as? MainActivity)?.openHomeTab()
                ?: requireActivity().onBackPressedDispatcher.onBackPressed()
        }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) viewModel.loadFavorites()
    }

    private fun openDetail(postId: String, requestImmediately: Boolean) {
        val intent = Intent(requireContext(), PostDetailActivity::class.java).apply {
            putExtra("EXTRA_POST_ID", postId)
            putExtra(PostDetailActivity.EXTRA_OPEN_REQUEST_DIALOG, requestImmediately)
        }
        startActivity(intent)
    }

    override fun onDestroyView() {
        binding.rvFavorites.adapter = null
        _binding = null
        super.onDestroyView()
    }
}
