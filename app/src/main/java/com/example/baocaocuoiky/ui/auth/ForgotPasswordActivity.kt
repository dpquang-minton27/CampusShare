package com.example.baocaocuoiky.ui.auth

import android.graphics.Rect
import android.os.Bundle
import android.os.CountDownTimer
import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.baocaocuoiky.databinding.ActivityForgotPasswordBinding

class ForgotPasswordActivity : AppCompatActivity() {

    private lateinit var binding: ActivityForgotPasswordBinding
    private val viewModel: ForgotPasswordViewModel by viewModels()
    private lateinit var otpBoxes: List<EditText>
    private var timer: CountDownTimer? = null
    private var canResend = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Layout can extend edge-to-edge; manually keep controls clear of system bars and IME.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityForgotPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (viewModel.isFirebaseMode()) {

            binding.edtNewPassword.visibility = View.GONE

            binding.edtConfirmPassword.visibility = View.GONE

            binding.edtStudentIdOrEmail.hint =
                "Nhập email đã đăng ký"

            binding.btnSendOtp.text =
                "Gửi liên kết đặt lại mật khẩu"
        }
        viewModel.isLoading.observe(this) { loading ->
            binding.btnSendOtp.isEnabled = !loading
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())

            // When the keyboard opens, extra bottom scroll padding keeps the form reachable.
            view.updatePadding(
                top = bars.top,
                bottom = maxOf(bars.bottom, keyboard.bottom)
            )
            insets
        }
        ViewCompat.requestApplyInsets(binding.root)

        otpBoxes = listOf(
            binding.edtOtp1, binding.edtOtp2, binding.edtOtp3,
            binding.edtOtp4, binding.edtOtp5, binding.edtOtp6
        )
        setupOtpInputs()
        setupKeyboardSafeScrolling()

        // Observe ViewModel state
        viewModel.uiState.observe(this) { state ->
            binding.tvMaskedEmail.text = state.maskedEmail
            if (state.isOtpStep) {
                binding.layoutStep1Forgot.visibility = View.GONE
                binding.layoutStep2Otp.visibility = View.VISIBLE
                binding.tvBackAction.text = "← Quay lại"
            } else {
                timer?.cancel()
                binding.layoutStep1Forgot.visibility = View.VISIBLE
                binding.layoutStep2Otp.visibility = View.GONE
                binding.tvBackAction.text = "← Quay lại Đăng nhập"
            }
        }

        // Observe one-shot ViewModel events
        viewModel.event.observe(this) { event ->
            event ?: return@observe
            when (event) {
                is ForgotPasswordEvent.ValidationError -> {
                    when (event.field) {
                        "studentIdOrEmail" -> binding.edtStudentIdOrEmail.error = event.message
                        "newPassword" -> binding.edtNewPassword.error = event.message
                        "confirmPassword" -> binding.edtConfirmPassword.error = event.message
                    }
                }
                is ForgotPasswordEvent.OtpSent -> {
                    otpBoxes.forEach { it.setText("") }
                    otpBoxes[0].requestFocus()
                    // Hiển thị mã OTP qua Toast để dễ kiểm thử trên máy ảo
                    Toast.makeText(this, "Mã OTP gửi tới email UTE: ${event.demoOtp}", Toast.LENGTH_LONG).show()
                    startCountdown()
                }
                ForgotPasswordEvent.OtpInvalid -> {
                    Toast.makeText(this, "Mã OTP không đúng. Vui lòng thử lại.", Toast.LENGTH_SHORT).show()
                    otpBoxes.forEach { it.setText("") }
                    otpBoxes[0].requestFocus()
                }
                ForgotPasswordEvent.PasswordResetSuccess -> {
                    Toast.makeText(this, "Đổi mật khẩu thành công! Vui lòng đăng nhập lại.", Toast.LENGTH_LONG).show()
                    finish()
                }
                is ForgotPasswordEvent.Error -> {
                    Toast.makeText(this, event.message, Toast.LENGTH_SHORT).show()
                }

                ForgotPasswordEvent.ResetEmailSent -> {

                    Toast.makeText(
                        this,
                        "Nếu email đã được đăng ký, " +
                                "hãy kiểm tra hộp thư để đặt lại mật khẩu.",
                        Toast.LENGTH_LONG
                    ).show()

                    finish()
                }

            }
            viewModel.clearEvent()
        }

        binding.btnSendOtp.setOnClickListener {
            viewModel.requestPasswordReset(
                studentIdOrEmail = binding.edtStudentIdOrEmail.text.toString(),
                newPassword = binding.edtNewPassword.text.toString(),
                confirmPassword = binding.edtConfirmPassword.text.toString()
            )
        }

        binding.tvResendOtp.setOnClickListener {
            if (canResend) {
                viewModel.resendOtp()
            }
        }

        binding.tvBackAction.setOnClickListener {
            if (viewModel.uiState.value?.isOtpStep == true) {
                viewModel.backToStep1()
            } else {
                finish()
            }
        }
    }

    /** Keep the focused input visible above the IME on compact phones. */
    private fun setupKeyboardSafeScrolling() {
        val fields = listOf(
            binding.edtStudentIdOrEmail,
            binding.edtNewPassword,
            binding.edtConfirmPassword
        ) + otpBoxes

        fields.forEach { field ->
            field.setOnFocusChangeListener { view, hasFocus ->
                if (hasFocus) {
                    // Let the soft keyboard resize/inset the window before scrolling.
                    view.postDelayed({
                        val focusedBounds = Rect(0, 0, view.width, view.height)
                        view.requestRectangleOnScreen(focusedBounds, false)
                    }, 220L)
                }
            }
        }
    }

    private fun startCountdown() {
        canResend = false
        timer?.cancel()
        timer = object : CountDownTimer(45_000L, 1_000L) {
            override fun onTick(millisUntilFinished: Long) {
                val sec = millisUntilFinished / 1000
                binding.tvResendOtp.text = String.format("Gửi lại (00:%02d)", sec)
            }

            override fun onFinish() {
                canResend = true
                binding.tvResendOtp.text = "Gửi lại mã ngay"
            }
        }.start()
    }

    private fun setupOtpInputs() {
        otpBoxes.forEachIndexed { index, editText ->
            editText.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    if (s?.length == 1) {
                        if (index < otpBoxes.lastIndex) {
                            otpBoxes[index + 1].requestFocus()
                        } else {
                            checkOtpAndReset()
                        }
                    }
                }
            })

            editText.setOnKeyListener { _, keyCode, event ->
                if (keyCode == KeyEvent.KEYCODE_DEL &&
                    event.action == KeyEvent.ACTION_DOWN &&
                    editText.text.isEmpty() &&
                    index > 0
                ) {
                    otpBoxes[index - 1].requestFocus()
                    otpBoxes[index - 1].setText("")
                    true
                } else {
                    false
                }
            }
        }
    }

    private fun checkOtpAndReset() {
        val enteredOtp = otpBoxes.joinToString("") { it.text.toString() }
        if (enteredOtp.length < 6) return

        viewModel.verifyOtpAndReset(enteredOtp)
    }

    override fun onDestroy() {
        super.onDestroy()
        timer?.cancel()
    }
}
