package com.example.baocaocuoiky.ui.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.baocaocuoiky.data.model.ContactInfo
import com.example.baocaocuoiky.databinding.BottomSheetContactBinding
import com.google.android.material.bottomsheet.BottomSheetDialog

object ContactBottomSheet {

    fun show(context: Context, contact: ContactInfo) {
        val dialog = BottomSheetDialog(context)
        val binding = BottomSheetContactBinding.inflate(dialog.layoutInflater)
        dialog.setContentView(binding.root)

        val phone = contact.phone?.trim()?.ifBlank { null }
        val zalo = contact.zalo?.trim()?.ifBlank { null } ?: phone

        binding.tvContactRole.text = contact.roleLabel
        binding.tvContactName.text = "Sinh viên: ${contact.fullName}"
        binding.tvContactPhone.text = if (phone != null) {
            "Số điện thoại: $phone"
        } else {
            "Số điện thoại: Chưa cập nhật"
        }
        binding.tvContactZalo.text = if (zalo != null) {
            "Zalo liên hệ: $zalo"
        } else {
            "Zalo liên hệ: Chưa cập nhật"
        }

        val copyValue = phone ?: zalo
        binding.btnCopyPhone.isEnabled = copyValue != null
        binding.btnCopyPhone.setOnClickListener {
            if (copyValue == null) {
                Toast.makeText(context, "Đối tác chưa cung cấp số liên hệ.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("SĐT CampusShare", copyValue))
            Toast.makeText(context, "Đã sao chép SĐT / Zalo: $copyValue", Toast.LENGTH_SHORT).show()
        }

        binding.btnCallPhone.isEnabled = phone != null
        binding.btnCallPhone.setOnClickListener {
            if (phone == null) {
                Toast.makeText(context, "Đối tác chưa cung cấp số điện thoại.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
            context.startActivity(intent)
        }

        dialog.show()
    }
}