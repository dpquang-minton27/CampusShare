package com.example.baocaocuoiky.ui.profile

import android.app.Activity
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.bumptech.glide.Glide
import com.example.baocaocuoiky.R
import com.example.baocaocuoiky.databinding.ActivityEditProfileBinding

class EditProfileActivity : AppCompatActivity() {
    private lateinit var binding: ActivityEditProfileBinding
    private val viewModel: EditProfileViewModel by viewModels()
    private var fieldsInitialized = false

    private val pickAvatarLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null && !viewModel.selectAvatar(uri)) {
                Toast.makeText(this, "Không thể giữ quyền đọc ảnh đã chọn.", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Consistent edge-to-edge behavior on Android 15+ and older Android versions.
        // The ScrollView handles system-bar and keyboard insets exactly once.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        binding = ActivityEditProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)
        configureKeyboardAwareScrolling()
        // Avoid opening the keyboard immediately when entering the profile editor.
        binding.scrollEditProfile.requestFocus()

        binding.btnBack.setOnClickListener { finish() }
        binding.layoutAvatar.setOnClickListener {
            pickAvatarLauncher.launch(arrayOf("image/*"))
        }

        viewModel.currentUser.observe(this) { current ->
            if (current == null) {
                finish()
                return@observe
            }
            if (!fieldsInitialized) {
                fieldsInitialized = true
                binding.edtFullName.setText(current.fullName)
                binding.edtClassName.setText(current.className)
                binding.edtContact.setText(current.phone.ifBlank { current.zaloPhone })
                binding.tvStudentId.text = current.studentId
                binding.tvEmail.text = current.email
            }
        }

        viewModel.avatarUri.observe(this) { uri ->
            Glide.with(this)
                .load(uri ?: R.drawable.logo_ute)
                .placeholder(R.drawable.logo_ute)
                .error(R.drawable.logo_ute)
                .into(binding.imgAvatar)
        }

        viewModel.isSaving.observe(this) { saving ->
            binding.btnSave.isEnabled = !saving
            binding.layoutAvatar.isEnabled = !saving
        }
        viewModel.updateResult.observe(this) { result ->
            when (result) {
                UpdateProfileResult.Success -> {
                    setResult(Activity.RESULT_OK)
                    Toast.makeText(this, "Đã lưu thay đổi hồ sơ!", Toast.LENGTH_SHORT).show()
                    finish()
                }
                is UpdateProfileResult.ValidationError -> {
                    when (result.field) {
                        "fullName" -> {
                            binding.edtFullName.error = result.message
                            binding.edtFullName.requestFocus()
                        }
                        "className" -> {
                            binding.edtClassName.error = result.message
                            binding.edtClassName.requestFocus()
                        }
                        "contact" -> {
                            binding.edtContact.error = result.message
                            binding.edtContact.requestFocus()
                        }
                    }
                }
                is UpdateProfileResult.Failure -> {
                    Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                }
                is UpdateProfileResult.SessionExpired -> {
                    Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }

        binding.btnSave.setOnClickListener {
            viewModel.updateProfile(
                name = binding.edtFullName.text.toString(),
                className = binding.edtClassName.text.toString(),
                contact = binding.edtContact.text.toString()
            )
        }

        viewModel.loadCurrentUser()
    }

    /**
     * Do not scale or compress the form when the IME opens. Instead, reserve
     * keyboard space as ScrollView padding so even the Save button can be
     * scrolled fully above the on-screen keyboard.
     *
     * ScrollView in XML has fitsSystemWindows=false to prevent applying
     * status/navigation insets a second time.
     */
    private fun configureKeyboardAwareScrolling() {
        val scroll = binding.scrollEditProfile
        val baseLeft = scroll.paddingLeft
        val baseTop = scroll.paddingTop
        val baseRight = scroll.paddingRight
        val baseBottom = scroll.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, insets ->
            val safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout()
            )
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.updatePadding(
                left = baseLeft + safe.left,
                top = baseTop + safe.top,
                right = baseRight + safe.right,
                bottom = baseBottom + maxOf(safe.bottom, keyboard.bottom)
            )
            // Keep insets available for the Android view hierarchy.
            insets
        }
        ViewCompat.requestApplyInsets(scroll)
    }
}
