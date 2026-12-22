package com.example.baocaocuoiky.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import com.example.baocaocuoiky.R
import com.example.baocaocuoiky.ui.common.KeyboardInsetsHelper
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostType
import com.example.baocaocuoiky.databinding.ActivityEditPostBinding

/** Full-screen editor matching Figma 60:389; no change to CreatePostActivity. */
class EditPostActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_POST_ID = "EXTRA_POST_ID"
    }

    private lateinit var binding: ActivityEditPostBinding
    private val viewModel: EditPostViewModel by viewModels()
    private lateinit var postId: String
    private var imageUrl: String = ""
    private var isExchange: Boolean = false
    private var initialPostRendered = false

    private val pickImage = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            // The current app uses in-memory posts. Persist URI access where the provider allows it;
            // an actual multi-device backend will need a media upload instead of saving content://.
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Some pickers provide temporary access instead.
            }
            imageUrl = uri.toString()
            renderImage()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditPostBinding.inflate(layoutInflater)
        setContentView(binding.root)
        if (savedInstanceState != null) {
            imageUrl = savedInstanceState.getString("cs_edit_image", "")
            isExchange = savedInstanceState.getBoolean("cs_edit_exchange", false)
        }
        KeyboardInsetsHelper.apply(window, binding.root)

        postId = intent.getStringExtra(EXTRA_POST_ID).orEmpty()
        if (postId.isBlank()) {
            Toast.makeText(this, "Thiếu mã bài đăng", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        viewModel.loadPost(postId)

        viewModel.loadState.observe(this) { state ->
            when (state) {
                EditPostLoadState.Loading -> {
                    binding.btnSavePost.isEnabled = false
                    binding.layoutPhotoPicker.isEnabled = false
                }
                is EditPostLoadState.Loaded -> {
                    // A realtime refresh must not overwrite unsaved form edits.
                    if (!initialPostRendered) {
                        if (savedInstanceState == null) loadPost(state.post)
                        else { renderImage(); updateTypeStyle(); updateCategoryStyle() }
                        initialPostRendered = true
                    }
                    binding.btnSavePost.isEnabled = viewModel.isSaving.value != true
                    binding.layoutPhotoPicker.isEnabled = viewModel.isSaving.value != true
                }
                EditPostLoadState.NotFound -> {
                    Toast.makeText(this, "Không thể chỉnh sửa bài đăng này", Toast.LENGTH_SHORT).show()
                    finish()
                }
                EditPostLoadState.Unauthorized -> {
                    Toast.makeText(this, "Không có quyền chỉnh sửa bài đăng này", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        }
        viewModel.syncVersion.observe(this) { viewModel.loadPost(postId) }

        viewModel.isSaving.observe(this) { saving ->
            val loaded = viewModel.loadState.value is EditPostLoadState.Loaded
            binding.btnSavePost.isEnabled = !saving && loaded
            binding.layoutPhotoPicker.isEnabled = !saving && loaded
        }
        viewModel.saveResult.observe(this) { result ->
            when (result) {
                EditPostSaveResult.Success -> {
                    Toast.makeText(this, "Đã cập nhật bài đăng!", Toast.LENGTH_SHORT).show()
                    setResult(RESULT_OK)
                    finish()
                }
                is EditPostSaveResult.ValidationError -> {
                    when (result.field) {
                        "title" -> binding.edtTitle.error = result.message
                        "description" -> binding.edtDescription.error = result.message
                        "location" -> binding.edtLocation.error = result.message
                        "exchangeNote" -> binding.edtExchangeNote.error = result.message
                    }
                }
                is EditPostSaveResult.Failure -> {
                    Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
        binding.btnBack.setOnClickListener { finish() }
        binding.layoutPhotoPicker.setOnClickListener {
            pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        binding.btnGiveAway.setOnClickListener { isExchange = false; updateTypeStyle() }
        binding.btnExchange.setOnClickListener { isExchange = true; updateTypeStyle() }
        binding.chipGroupCategory.setOnCheckedStateChangeListener { _, _ -> updateCategoryStyle() }
        binding.sliderCondition.addOnChangeListener { _, value, _ ->
            binding.tvCondition.text = "Mới ${value.toInt()}%"
        }
        binding.btnSavePost.setOnClickListener { saveChanges() }
    }

    private fun loadPost(post: Post) {
        binding.edtTitle.setText(post.title)
        binding.edtDescription.setText(post.description)
        binding.edtLocation.setText(post.pickupLocation)
        binding.edtExchangeNote.setText(post.exchangeNote)

        imageUrl = post.imageUrl
        renderImage()

        val condition = post.conditionPercent.coerceIn(0, 100)
        binding.sliderCondition.value = condition.toFloat()
        binding.tvCondition.text = "Mới $condition%"

        binding.chipStudyLegacy.visibility =
            if (post.categoryId == "study") {
                View.VISIBLE
            } else {
                View.GONE
            }

        val selectedChipId = when (post.categoryId) {
            "books" -> R.id.chipBooks
            "tech" -> R.id.chipTech
            "dorm" -> R.id.chipDorm
            "personal" -> R.id.chipPersonal
            "study" -> R.id.chipStudyLegacy
            else -> R.id.chipBooks
        }

        binding.chipGroupCategory.check(selectedChipId)

        isExchange = post.postType == PostType.EXCHANGE

        updateTypeStyle()
        updateCategoryStyle()
    }

    private fun renderImage() {
        binding.tvPhotoEmpty.visibility = if (imageUrl.isBlank()) View.VISIBLE else View.GONE
        binding.imgPreview.visibility = if (imageUrl.isBlank()) View.INVISIBLE else View.VISIBLE
        if (imageUrl.isNotBlank()) Glide.with(this).load(imageUrl).into(binding.imgPreview)
        else Glide.with(this).clear(binding.imgPreview)
    }

    private fun updateCategoryStyle() {
        val active = ContextCompat.getColor(this, R.color.cs_edit_blue)
        val inactive = ContextCompat.getColor(this, R.color.cs_edit_ink)
        val white = ContextCompat.getColor(this, R.color.white)
        val gray = ContextCompat.getColor(this, R.color.cs_edit_chip)
        listOf(binding.chipBooks, binding.chipTech, binding.chipDorm,
            binding.chipPersonal, binding.chipStudyLegacy).forEach { chip ->
            chip.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(if (chip.isChecked) active else gray))
            chip.setTextColor(if (chip.isChecked) white else inactive)
        }
    }

    private fun updateTypeStyle() {
        binding.tilExchangeNote.visibility = if (isExchange) View.VISIBLE else View.GONE
        binding.btnGiveAway.setBackgroundResource(if (isExchange) R.drawable.cs_edit_gray_pill else R.drawable.cs_edit_green_pill)
        binding.btnGiveAway.setTextColor(ContextCompat.getColor(this,
            if (isExchange) R.color.cs_edit_ink else R.color.cs_edit_green))
        binding.btnGiveAway.text = if (isExchange) "Cho tặng 0đ\n(GIVE_AWAY)" else "✓  Cho tặng 0đ\n    (GIVE_AWAY)"
        binding.btnExchange.setBackgroundResource(if (isExchange) R.drawable.cs_edit_blue_pill else R.drawable.cs_edit_outline_pill)
        binding.btnExchange.setTextColor(ContextCompat.getColor(this,
            if (isExchange) R.color.white else R.color.cs_edit_ink))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("cs_edit_image", imageUrl)
        outState.putBoolean("cs_edit_exchange", isExchange)
        super.onSaveInstanceState(outState)
    }

    private fun saveChanges() {
        val category = when (binding.chipGroupCategory.checkedChipId) {
            R.id.chipTech -> "tech"
            R.id.chipDorm -> "dorm"
            R.id.chipPersonal -> "personal"
            R.id.chipStudyLegacy -> "study"
            else -> "books"
        }

        val postType = if (isExchange) PostType.EXCHANGE else PostType.GIVE_AWAY

        viewModel.updatePost(
            postId = postId,
            title = binding.edtTitle.text.toString(),
            description = binding.edtDescription.text.toString(),
            location = binding.edtLocation.text.toString(),
            categoryId = category,
            conditionPercent = binding.sliderCondition.value.toInt(),
            postType = postType,
            exchangeNote = binding.edtExchangeNote.text.toString(),
            imageUrl = imageUrl
        )
    }
}
