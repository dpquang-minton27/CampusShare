
package com.example.baocaocuoiky.data.repository

import com.example.baocaocuoiky.data.remote.FirestoreAdminService
import com.example.baocaocuoiky.BuildConfig
import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.remote.FirebaseAuthService
import com.example.baocaocuoiky.data.remote.FirebaseSyncManager

class UserRepository {

    fun isFirebaseAuthEnabled(): Boolean {
        return BuildConfig.CAMPUSSHARE_BACKEND == "firebase"
    }

    fun login(
        email: String,
        password: String
    ): User? {
        if (isFirebaseAuthEnabled()) {
            return null
        }

        return AppDataStore.login(email, password)
    }

    fun loginWithFirebase(
        email: String,
        password: String,
        onResult: (User?) -> Unit
    ) {
        if (!isFirebaseAuthEnabled()) {
            onResult(login(email, password))
            return
        }

        FirebaseAuthService.signIn(
            email,
            password
        ) { success, uid ->

            if (!success || uid.isNullOrBlank()) {
                onResult(null)
            } else {

                FirebaseSyncManager.getUserByUid(uid) { user ->

                    if (user == null) {
                        FirebaseAuthService.signOut()
                        onResult(null)

                    } else if (
                        user.isLocked ||
                        !user.email.equals(
                            email.trim(),
                            ignoreCase = true
                        ) ||
                        user.role !in setOf("STUDENT", "ADMIN")
                    ) {

                        FirebaseAuthService.signOut()

                        onResult(
                            if (user.isLocked) user else null
                        )

                    } else {
                        onResult(user)
                    }
                }
            }
        }
    }

    fun register(
        newUser: User,
        password: String
    ): Boolean {
        if (isFirebaseAuthEnabled()) {
            return false
        }

        return AppDataStore.register(newUser, password)
    }

    fun registerWithFirebase(
        newUser: User,
        password: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        if (!isFirebaseAuthEnabled()) {
            val success = register(newUser, password)

            onComplete(
                success,
                if (success) null else "Tài khoản đã tồn tại"
            )
            return
        }

        FirebaseAuthService.register(
            newUser.email,
            password
        ) { success, uid ->

            if (!success || uid.isNullOrBlank()) {

                onComplete(
                    false,
                    uid ?: "Không thể tạo tài khoản"
                )

            } else {

                val firebaseUser = newUser.copy(
                    userId = uid,
                    role = "STUDENT",
                    isLocked = false,
                    greenPoints = 50
                )

                FirebaseSyncManager.createUserProfile(
                    firebaseUser
                ) { created, error ->

                    if (!created) {
                        // Rollback tài khoản Auth nếu tạo hồ sơ Firestore thất bại để tránh tài khoản mồ côi
                        FirebaseAuthService.deleteCurrentUser { removed ->
                            FirebaseAuthService.signOut()
                            onComplete(false,
                                if (removed) "Không thể lưu hồ sơ Firestore. ${error.orEmpty()}"
                                else "Không lưu được hồ sơ và không hoàn tác được tài khoản Auth. " +
                                     "Liên hệ quản trị để xử lý tài khoản mồ côi. ${error.orEmpty()}")
                        }
                    } else {
                        // FB-08: Gửi email xác minh tài khoản sinh viên trước khi đăng xuất
                        FirebaseAuthService.sendEmailVerification { sent, error ->
                            FirebaseAuthService.signOut()
                            onComplete(true,
                                if (sent) null else "Tài khoản đã được tạo nhưng chưa gửi được thư xác minh. " +
                                    "Hãy đăng nhập để gửi lại email xác minh. ${error.orEmpty()}")
                        }
                    }
                }
            }
        }
    }

    fun sendPasswordResetEmail(
        email: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        FirebaseAuthService.sendPasswordResetEmail(
            email,
            onComplete
        )
    }

    fun updateUser(user: User) {
        AppDataStore.updateUser(user)
    }

    fun updatePassword(
        userId: String,
        newPassword: String
    ): Boolean {
        if (isFirebaseAuthEnabled()) {
            return false
        }

        return AppDataStore.updatePassword(
            userId,
            newPassword
        )
    }

    fun findUserByStudentIdOrEmail(
        input: String
    ): User? {
        return AppDataStore.findUserByStudentIdOrEmail(input)
    }

    fun getUserById(userId: String): User? {
        return AppDataStore.registeredAccounts
            .firstOrNull {
                it.first.userId == userId
            }?.first
    }

    fun getAllUsers(): List<User> {
        return AppDataStore.registeredAccounts.map {
            it.first
        }
    }

    /** Result available only after the server has accepted the action. */
    fun toggleLockUserConfirmed(userId: String, actingAdminId: String,
                                onComplete: (Boolean?, String?) -> Unit) {
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase") {
            FirestoreAdminService.toggleLockUser(userId, actingAdminId, onComplete)
        } else {
            val result = toggleLockUser(userId, actingAdminId)
            onComplete(result, if (result == null) "Không có quyền đổi trạng thái" else null)
        }
    }

    fun toggleLockUser(
        userId: String,
        actingAdminId: String
    ): Boolean? {
        return AppDataStore.adminToggleLockUser(
            userId,
            actingAdminId
        )
    }
}
