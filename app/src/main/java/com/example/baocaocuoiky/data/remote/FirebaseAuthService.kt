
package com.example.baocaocuoiky.data.remote

import com.example.baocaocuoiky.BuildConfig
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException

object FirebaseAuthService {

    private const val TAG = "FirebaseAuthService"

    fun isAvailable(): Boolean {
        if (BuildConfig.CAMPUSSHARE_BACKEND != "firebase") return false
        return try {
            FirebaseApp.getInstance()
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun getCurrentUid(): String? {
        if (!isAvailable()) return null
        return FirebaseAuth.getInstance().currentUser?.uid
    }

    fun getCurrentEmail(): String? {
        if (!isAvailable()) return null
        return FirebaseAuth.getInstance().currentUser?.email
    }

    fun isSignedIn(): Boolean {
        return getCurrentUid() != null
    }

    fun isCurrentEmailVerified(): Boolean {
        if (!isAvailable()) return false
        return FirebaseAuth.getInstance().currentUser?.isEmailVerified == true
    }

    fun signIn(
        email: String,
        password: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        if (!isAvailable()) {
            onComplete(false, "Firebase chưa được cấu hình")
            return
        }

        FirebaseAuth.getInstance()
            .signInWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid

                if (uid.isNullOrBlank()) {
                    onComplete(false, "Không nhận được UID")
                    return@addOnSuccessListener
                }

                Log.d(TAG, "Firebase đăng nhập thành công")
                onComplete(true, uid)
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Firebase signIn thất bại", e)
                onComplete(false, e.message)
            }
    }

    fun register(
        email: String,
        password: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        if (!isAvailable()) {
            onComplete(false, "Firebase chưa được cấu hình")
            return
        }

        FirebaseAuth.getInstance()
            .createUserWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid

                if (uid.isNullOrBlank()) {
                    onComplete(false, "Không nhận được UID")
                    return@addOnSuccessListener
                }

                Log.d(TAG, "Firebase tạo tài khoản thành công")
                onComplete(true, uid)
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Firebase register thất bại", e)
                val message = if (e is FirebaseAuthUserCollisionException) {
                    "Email đã tồn tại trong Firebase Authentication. " +
                        "Hãy đăng nhập hoặc chọn Quên mật khẩu; " +
                        "xóa hồ sơ trong Firestore không xóa tài khoản đăng nhập."
                } else {
                    e.message ?: "Không thể tạo tài khoản Firebase"
                }
                onComplete(false, message)
            }
    }

    fun sendPasswordResetEmail(
        email: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        if (!isAvailable()) {
            onComplete(false, "Firebase chưa được cấu hình")
            return
        }

        FirebaseAuth.getInstance()
            .sendPasswordResetEmail(email.trim())
            .addOnSuccessListener {
                onComplete(true, null)
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Password reset thất bại", e)
                onComplete(false, e.message)
            }
    }

    fun sendEmailVerification(
        onComplete: (Boolean, String?) -> Unit
    ) {
        if (!isAvailable()) {
            onComplete(false, "Firebase chưa được cấu hình")
            return
        }

        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            onComplete(false, "Chưa có phiên đăng nhập")
            return
        }

        user.sendEmailVerification()
            .addOnSuccessListener {
                onComplete(true, null)
            }
            .addOnFailureListener { e ->
                onComplete(false, e.message)
            }
    }

    fun deleteCurrentUser(onComplete: (Boolean) -> Unit = {}) {
        if (!isAvailable()) {
            onComplete(false)
            return
        }
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            onComplete(false)
            return
        }
        user.delete().addOnCompleteListener { onComplete(it.isSuccessful) }
    }

    fun signOut() {
        if (isAvailable()) {
            FirebaseAuth.getInstance().signOut()
        }
    }
}
