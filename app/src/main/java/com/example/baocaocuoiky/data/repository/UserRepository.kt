package com.example.baocaocuoiky.data.repository

import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.remote.FirebaseAuthService

class UserRepository {

    fun isFirebaseAuthEnabled(): Boolean = FirebaseAuthService.isAvailable()

    fun login(email: String, password: String): User? {
        return AppDataStore.login(email, password)
    }

    /**
     * Đăng nhập kết hợp Firebase Authentication (khi đã gắn google-services.json) và hồ sơ Firestore.
     * Tự động fallback mượt về AppDataStore nếu chạy offline hoặc chưa bật Firebase.
     */
    fun loginWithFirebase(email: String, password: String, onResult: (User?) -> Unit) {
        if (!FirebaseAuthService.isAvailable()) {
            onResult(login(email, password))
            return
        }
        FirebaseAuthService.signIn(email, password) { success, _ ->
            if (success) {
                val profile = findUserByStudentIdOrEmail(email) ?: login(email, password)
                onResult(profile)
            } else {
                // Fallback cho tài khoản demo seed sẵn chưa tạo trên Firebase Auth Console
                onResult(login(email, password))
            }
        }
    }

    fun register(newUser: User, password: String): Boolean {
        val ok = AppDataStore.register(newUser, password)
        if (ok && FirebaseAuthService.isAvailable()) {
            FirebaseAuthService.register(newUser.email, password) { _, _ -> }
        }
        return ok
    }

    fun sendPasswordResetEmail(email: String, onComplete: (Boolean, String?) -> Unit) {
        FirebaseAuthService.sendPasswordResetEmail(email, onComplete)
    }
    
    fun updateUser(user: User) {
        AppDataStore.updateUser(user)
    }
    
    fun updatePassword(userId: String, newPassword: String): Boolean {
        return AppDataStore.updatePassword(userId, newPassword)
    }
    
    fun findUserByStudentIdOrEmail(input: String): User? {
        return AppDataStore.findUserByStudentIdOrEmail(input)
    }
    
    fun getUserById(userId: String): User? {
        return AppDataStore.registeredAccounts
            .firstOrNull { it.first.userId == userId }?.first
    }
    
    fun getAllUsers(): List<User> {
        return AppDataStore.registeredAccounts.map { it.first }
    }

    fun toggleLockUser(userId: String, actingAdminId: String): Boolean? {
        return AppDataStore.adminToggleLockUser(userId, actingAdminId)
    }
}
