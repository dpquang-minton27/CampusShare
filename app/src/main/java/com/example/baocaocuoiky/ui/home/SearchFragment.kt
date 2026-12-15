package com.example.baocaocuoiky.ui.home

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import com.example.baocaocuoiky.R
import com.example.baocaocuoiky.data.model.PostType
import com.example.baocaocuoiky.databinding.FragmentSearchBinding

/** Search & Filter (Figma node 16:10). Layout IDs from the existing Fragment remain stable. */
class SearchFragment : Fragment() {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: PostGridAdapter
    private val viewModel: SearchViewModel by viewModels()
    private var isRestoringControls = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = PostGridAdapter(emptyList()) { post ->
            startActivity(
                android.content.Intent(
                    requireContext(),
                    com.example.baocaocuoiky.ui.detail.PostDetailActivity::class.java
                ).apply {
                    putExtra("EXTRA_POST_ID", post.postId)
                }
            )
        }
        binding.rvSearchResults.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvSearchResults.adapter = adapter

        // Restore UI controls from ViewModel state (preserves filters across rotation)
        syncControlsFromFilters(viewModel.currentFilters())

        // Observe ViewModel state
        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            adapter.updateData(state.posts)
            binding.tvResultCount.text = "Tìm thấy ${state.posts.size} kết quả"
            binding.tvEmptySearch.visibility = if (state.posts.isEmpty()) View.VISIBLE else View.GONE

            val activeFilters = state.filters.activeFilterCount
            binding.tvActiveFilterCount.text = activeFilters.toString()
            binding.tvActiveFilterCount.visibility =
                if (activeFilters == 0) View.GONE else View.VISIBLE
            binding.btnClearSearch.visibility =
                if (state.filters.keyword.isBlank()) View.GONE else View.VISIBLE
            binding.tvConditionLabel.text = "${state.filters.minCondition}%"
            updateConditionPreset(state.filters.minCondition)
        }
        viewModel.syncVersion.observe(viewLifecycleOwner) {
            viewModel.refresh()
        }

        binding.edtSearchQuery.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (isRestoringControls) return
                val text = s?.toString().orEmpty()
                viewModel.updateFilters { it.copy(keyword = text) }
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        binding.btnClearSearch.setOnClickListener { binding.edtSearchQuery.setText("") }

        binding.btnToggleFilters.setOnClickListener {
            val expanding = binding.filterCard.visibility != View.VISIBLE
            binding.filterCard.visibility = if (expanding) View.VISIBLE else View.GONE
            binding.btnToggleFilters.contentDescription =
                if (expanding) "Ẩn bộ lọc" else "Hiện bộ lọc"
        }

        binding.chipGroupType.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isRestoringControls) return@setOnCheckedStateChangeListener
            val postType = when (checkedIds.firstOrNull()) {
                R.id.chipTypeGive -> PostType.GIVE_AWAY
                R.id.chipTypeExchange -> PostType.EXCHANGE
                else -> null
            }
            viewModel.updateFilters { it.copy(postType = postType) }
        }
        binding.chipGroupSearchCat.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isRestoringControls) return@setOnCheckedStateChangeListener
            val category = when (checkedIds.firstOrNull()) {
                R.id.chipSearchCatBooks -> "books"
                R.id.chipSearchCatTech -> "tech"
                R.id.chipSearchCatDorm -> "dorm"
                R.id.chipSearchCatStudy -> "study"
                else -> null
            }
            viewModel.updateFilters { it.copy(categoryId = category) }
        }
        binding.chipGroupStatus.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isRestoringControls) return@setOnCheckedStateChangeListener
            val completedOnly = checkedIds.firstOrNull() == R.id.chipStatusCompleted
            viewModel.updateFilters { it.copy(completedOnly = completedOnly) }
        }

        binding.sliderCondition.addOnChangeListener { _, value, _ ->
            if (isRestoringControls) return@addOnChangeListener
            viewModel.updateFilters { it.copy(minCondition = value.toInt()) }
        }
        binding.chipGroupCondition.setOnCheckedStateChangeListener { _, checkedIds ->
            if (isRestoringControls) return@setOnCheckedStateChangeListener
            val chosenValue = when (checkedIds.firstOrNull()) {
                R.id.chipCondition70 -> 70
                R.id.chipCondition80 -> 80
                R.id.chipCondition90 -> 90
                else -> null
            }
            val currentCondition = viewModel.currentFilters().minCondition
            if (chosenValue != null && chosenValue != currentCondition) {
                binding.sliderCondition.value = chosenValue.toFloat()
            } else if (chosenValue == null) {
                updateConditionPreset(currentCondition)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null && ::adapter.isInitialized) viewModel.refresh()
    }

    private fun syncControlsFromFilters(filters: SearchFilters) {
        isRestoringControls = true
        try {
            if (binding.edtSearchQuery.text?.toString().orEmpty() != filters.keyword) {
                binding.edtSearchQuery.setText(filters.keyword)
            }
            val catChip = when (filters.categoryId) {
                "books" -> R.id.chipSearchCatBooks
                "tech" -> R.id.chipSearchCatTech
                "dorm" -> R.id.chipSearchCatDorm
                "study", "personal" -> R.id.chipSearchCatStudy
                else -> R.id.chipSearchCatAll
            }
            binding.chipGroupSearchCat.check(catChip)

            when (filters.postType) {
                PostType.GIVE_AWAY -> binding.chipGroupType.check(R.id.chipTypeGive)
                PostType.EXCHANGE -> binding.chipGroupType.check(R.id.chipTypeExchange)
                else -> binding.chipGroupType.clearCheck()
            }

            binding.chipGroupStatus.check(
                if (filters.completedOnly) R.id.chipStatusCompleted else R.id.chipStatusAvailable
            )

            binding.sliderCondition.value = filters.minCondition.coerceIn(0, 100).toFloat()
            binding.tvConditionLabel.text = "${filters.minCondition}%"
            updateConditionPreset(filters.minCondition)
        } finally {
            isRestoringControls = false
        }
    }

    private fun updateConditionPreset(minCondition: Int) {
        val preset = when (minCondition) {
            70 -> R.id.chipCondition70
            80 -> R.id.chipCondition80
            90 -> R.id.chipCondition90
            else -> View.NO_ID
        }
        if (preset == View.NO_ID) {
            if (binding.chipGroupCondition.checkedChipId != View.NO_ID) {
                binding.chipGroupCondition.clearCheck()
            }
        } else if (binding.chipGroupCondition.checkedChipId != preset) {
            binding.chipGroupCondition.check(preset)
        }
    }

    override fun onDestroyView() {
        binding.rvSearchResults.adapter = null
        super.onDestroyView()
        _binding = null
    }
}
