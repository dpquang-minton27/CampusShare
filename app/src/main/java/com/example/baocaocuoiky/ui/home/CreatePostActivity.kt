package com.example.baocaocuoiky.ui.home

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.example.baocaocuoiky.R
import com.example.baocaocuoiky.ui.common.KeyboardInsetsHelper
import com.example.baocaocuoiky.data.model.PostType
import com.example.baocaocuoiky.databinding.ActivityCreatePostBinding

/**
 * Create/Edit Post aligned to Figma 06_Create_Post_Screen (16:140).
 * The existing Post.imageUrl remains the cover image; imageUrls stores up to 3
 * local prototype images. This app does not yet upload images to a backend.
 */
class CreatePostActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCreatePostBinding
    private val viewModel: CreatePostViewModel by viewModels()
    private var selectedImageUris: MutableList<String> = mutableListOf()
    private var conditionValue: Int = 85
    private var editingPostId: String? = null

    private val pickImagesLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(3)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedImageUris = uris.take(3).map { uri ->
                runCatching {
                    contentResolver.takePersistableUriPermission(
                        uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                uri.toString()
            }.toMutableList()
            refreshImagePreviews()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreatePostBinding.inflate(layoutInflater)
        setContentView(binding.root)
        selectedImageUris = savedInstanceState?.getStringArrayList("cs_create_images")
            ?.toMutableList() ?: mutableListOf()
        conditionValue = savedInstanceState?.getInt("cs_create_condition", 85) ?: 85
        KeyboardInsetsHelper.apply(window, binding.root)

        editingPostId = intent.getStringExtra("EXTRA_POST_ID")
        
        // Setup observers
        viewModel.editingPost.observe(this) { post ->
            // Do not overwrite unsaved form fields restored by Android after rotation.
            if (savedInstanceState == null) post?.let { loadExistingPostUI(it) }
        }
        
        viewModel.createResult.observe(this) { result ->
            when (result) {
                is CreatePostResult.Success -> {
                    val msg = if (editingPostId == null) "Đã gửi bài, chờ Admin phê duyệt! +10 Điểm Sống Xanh" else "Đã lưu thay đổi, bài cần Admin duyệt lại!"
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    finish()
                }
                is CreatePostResult.ValidationError -> {
                    when (result.field) {
                        "title" -> binding.edtTitle.error = result.message
                        "location" -> binding.edtLocation.error = result.message
                        "description" -> binding.edtDescription.error = result.message
                        "exchangeNote" -> binding.edtExchangeNote.error = result.message
                        "contact" -> Toast.makeText(
                            this,
                            result.message,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                is CreatePostResult.Error -> {
                    Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
        
        // Load post if editing
        viewModel.loadPost(editingPostId)

        binding.btnBack.setOnClickListener { finish() }
        binding.layoutPhotoPicker.setOnClickListener {
            pickImagesLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        // Preserved for compatibility; shortcut is hidden because it is not in Figma.
        binding.btnUseSamplePhoto.setOnClickListener {
            selectedImageUris = mutableListOf(DEFAULT_SAMPLE_IMAGE)
            refreshImagePreviews()
            Toast.makeText(this, "Đã chọn ảnh minh họa mẫu!", Toast.LENGTH_SHORT).show()
        }

        binding.chipGroupPostType.setOnCheckedChangeListener { _, checkedId ->
            binding.tilExchangeNote.visibility =
                if (checkedId == R.id.chipPostExchange) View.VISIBLE else View.GONE
            refreshGiveAwayCheck()
        }
        refreshGiveAwayCheck()
        if (savedInstanceState != null) refreshImagePreviews()

        binding.sliderPostCondition.addOnChangeListener { _, value, _ ->
            conditionValue = value.toInt()
            updateConditionLabel()
        }
        updateConditionLabel()

        viewModel.isSubmitting.observe(this) { submitting ->
            binding.btnSubmitPost.isEnabled = !submitting
        }
        binding.btnSubmitPost.setOnClickListener { savePost() }
    }

    private fun refreshGiveAwayCheck() {
        val isGiveAway = binding.chipPostGiveAway.isChecked
        binding.chipPostGiveAway.setCompoundDrawablesRelativeWithIntrinsicBounds(
            if (isGiveAway) R.drawable.post_ic_green_check_badge else 0, 0, 0, 0
        )
    }

    private fun updateConditionLabel() {
        binding.tvPostCondition.text = "Tình trạng đồ dùng (%)"
        binding.tvPostConditionValue.text = "Mới $conditionValue%"
    }

    private fun refreshImagePreviews() {
        val main = selectedImageUris.firstOrNull()
        if (main == null) {
            binding.imgPreview.visibility = View.GONE
            binding.layoutPhotoPlaceholder.visibility = View.VISIBLE
            Glide.with(this).clear(binding.imgPreview)
        } else {
            binding.layoutPhotoPlaceholder.visibility = View.GONE
            binding.imgPreview.visibility = View.VISIBLE
            Glide.with(this).load(main).centerCrop().into(binding.imgPreview)
        }

        val extraImages = listOf(binding.imgPostThumb1, binding.imgPostThumb2)
        for ((index, thumbnail) in extraImages.withIndex()) {
            val next = selectedImageUris.getOrNull(index + 1)
            Glide.with(this).clear(thumbnail)
            if (next == null) {
                thumbnail.setImageDrawable(null)
            } else {
                Glide.with(this).load(next).centerCrop().into(thumbnail)
            }
        }
    }

    private fun loadExistingPostUI(post: com.example.baocaocuoiky.data.model.Post) {
        binding.tvToolbarTitle.text = "CHỈNH SỬA BÀI ĐĂNG"
        binding.btnSubmitPost.text = "LƯU THAY ĐỔI"
        binding.edtTitle.setText(post.title)
        binding.edtDescription.setText(post.description)
        binding.edtLocation.setText(post.pickupLocation)

        // Slider uses 1% increments; existing values such as 88% are valid.
        conditionValue = post.conditionPercent.coerceIn(10, 100)
        binding.sliderPostCondition.value = conditionValue.toFloat()
        updateConditionLabel()

        selectedImageUris = (
            post.imageUrls.ifEmpty {
                post.imageUrl.takeIf { it.isNotBlank() }?.let { listOf(it) }.orEmpty()
            }
        ).take(3).toMutableList()
        refreshImagePreviews()

        when (post.categoryId) {
            "books" -> binding.chipPostBooks.isChecked = true
            "tech" -> binding.chipPostTech.isChecked = true
            "dorm" -> binding.chipPostDorm.isChecked = true
            "study" -> binding.chipPostStudy.isChecked = true // legacy storage ID
        }

        if (post.postType == PostType.EXCHANGE) {
            binding.chipPostExchange.isChecked = true
            binding.tilExchangeNote.visibility = View.VISIBLE
            binding.edtExchangeNote.setText(post.exchangeNote)
        } else {
            binding.chipPostGiveAway.isChecked = true
        }
        refreshGiveAwayCheck()
    }

    private fun savePost() {
        val (catId, catName) = when (binding.chipGroupPostCat.checkedChipId) {
            R.id.chipPostTech -> "tech" to "Thiết bị điện tử"
            R.id.chipPostDorm -> "dorm" to "Đồ dùng KTX"
            R.id.chipPostStudy -> "study" to "Đồ cá nhân"
            else -> "books" to "Giáo trình"
        }

        val isExchange = binding.chipGroupPostType.checkedRadioButtonId == R.id.chipPostExchange
        val postType = if (isExchange) PostType.EXCHANGE else PostType.GIVE_AWAY

        val images = selectedImageUris.take(3).ifEmpty { listOf(DEFAULT_SAMPLE_IMAGE) }

        viewModel.createOrUpdatePost(
            editingPostId = editingPostId,
            title = binding.edtTitle.text.toString(),
            location = binding.edtLocation.text.toString(),
            description = binding.edtDescription.text.toString(),
            categoryId = catId,
            categoryName = catName,
            postType = postType,
            exchangeNote = binding.edtExchangeNote.text.toString(),
            conditionValue = conditionValue,
            imageUrls = images
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putStringArrayList("cs_create_images", ArrayList(selectedImageUris))
        outState.putInt("cs_create_condition", conditionValue)
        super.onSaveInstanceState(outState)
    }

    private companion object {
        const val DEFAULT_SAMPLE_IMAGE =
            "https://images.unsplash.com/photo-1516979187457-637abb4f9353?w=600"
    }
}
