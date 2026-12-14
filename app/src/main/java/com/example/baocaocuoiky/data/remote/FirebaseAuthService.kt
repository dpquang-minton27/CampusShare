package com.example.baocaocuoiky.data.remote

import android.util.Log
import com.google.firebase.auth.FirebaseAuth

/**
 * Dịch vụ xác thực qua Firebase Authentication (Phương án B).
 * Tự động bỏ qua an toàn khi ứng dụng chạy ở chế độ local/test chưa có google-services.json.
 */
object FirebaseAuthService {

    private const val TAG = "FirebaseAuthService"

    fun isAvailable(): Boolean = FirebaseSyncManager.isFirebaseActive

    fun signIn(email: String, password: String, onComplete: (Boolean, String?) -> Unit) {
        if (!isAvailable()) {
            onComplete(false, null)
            return
        }
        try {
            FirebaseAuth.getInstance()
                .signInWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener { result ->
                    onComplete(true, result.user?.uid)
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "FirebaseAuth signIn thất bại: ${e.message}")
                    onComplete(false, e.message)
                }
        } catch (e: Throwable) {
            onComplete(false, e.message)
        }
    }

    fun register(email: String, password: String, onComplete: (Boolean, String?) -> Unit) {
        if (!isAvailable()) {
            onComplete(false, null)
            return
        }
        try {
            FirebaseAuth.getInstance()
                .createUserWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener { result ->
                    onComplete(true, result.user?.uid)
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "FirebaseAuth register thất bại: ${e.message}")
                    onComplete(false, e.message)
                }
        } catch (e: Throwable) {
            onComplete(false, e.message)
        }
    }

    fun sendPasswordResetEmail(email: String, onComplete: (Boolean, String?) -> Unit) {
        if (!isAvailable()) {
            onComplete(false, null)
            return
        }
        try {
            FirebaseAuth.getInstance()
                .sendPasswordResetEmail(email.trim())
                .addOnSuccessListener { onComplete(true, null) }
                .addOnFailureListener { e ->
                    Log.w(TAG, "sendPasswordResetEmail thất bại: ${e.message}")
                    onComplete(false, e.message)
                }
        } catch (e: Throwable) {
            onComplete(false, e.message)
        }
    }

    fun signOut() {
        if (!isAvailable()) return
        try {
            FirebaseAuth.getInstance().signOut()
        } catch (_: Throwable) {
        }
    }
}
