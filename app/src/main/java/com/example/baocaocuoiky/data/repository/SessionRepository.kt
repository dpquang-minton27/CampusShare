package com.example.baocaocuoiky.data.repository

import android.content.Context
import android.net.Uri
import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.local.ProfileLocalStore
import com.example.baocaocuoiky.data.local.SessionManager
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.remote.FirebaseAuthService
import com.example.baocaocuoiky.data.remote.FirebaseStorageService

sealed class SessionRestoreResult {
    data class Active(val user: User) : SessionRestoreResult()
    data class Locked(val userName: String) : SessionRestoreResult()
    object None : SessionRestoreResult()
}

class SessionRepository(context: Context) {

    private val appContext = context.applicationContext

    fun restoreSession(): SessionRestoreResult {
        val savedUser = SessionManager.getCurrentUser(appContext)
        val storeUser = savedUser?.let { saved ->
            AppDataStore.registeredAccounts
                .firstOrNull { it.first.userId == saved.userId }
                ?.first
        }

        val result = resolveSession(savedUser, storeUser) { base ->
            ProfileLocalStore.applySaved(appContext, base)
        }

        when (result) {
            is SessionRestoreResult.Active -> {
                AppDataStore.updateUser(result.user)
                SessionManager.saveUser(appContext, result.user)
            }
            is SessionRestoreResult.Locked,
            SessionRestoreResult.None -> {
                if (savedUser != null) {
                    SessionManager.clearSession(appContext)
                }
            }
        }
        return result
    }

    fun getCurrentUser(): User? {
        return when (val result = restoreSession()) {
            is SessionRestoreResult.Active -> result.user
            else -> null
        }
    }

    fun saveLoggedInUser(user: User): User {
        val restored = ProfileLocalStore.applySaved(appContext, user)
        AppDataStore.updateUser(restored)
        SessionManager.saveUser(appContext, restored)
        return restored
    }

    fun updateProfile(updated: User, pendingAvatarUri: Uri? = null) {
        AppDataStore.updateUser(updated)
        SessionManager.saveUser(appContext, updated)
        ProfileLocalStore.saveProfile(appContext, updated)
        if (pendingAvatarUri != null) {
            ProfileLocalStore.saveAvatar(appContext, updated.userId, pendingAvatarUri)
            FirebaseStorageService.uploadAvatar(updated.userId, pendingAvatarUri) { downloadUrl ->
                if (!downloadUrl.isNullOrBlank()) {
                    val withRemoteAvatar = updated.copy(avatarUrl = downloadUrl)
                    AppDataStore.updateUser(withRemoteAvatar)
                    SessionManager.saveUser(appContext, withRemoteAvatar)
                }
            }
        }
    }

    fun syncCurrentUserFromStore(): User? {
        return getCurrentUser()
    }

    fun getAvatarUri(userId: String): Uri? {
        return ProfileLocalStore.avatarUri(appContext, userId)
    }

    fun grantAvatarRead(uri: Uri): Boolean {
        return ProfileLocalStore.grantAvatarRead(appContext, uri)
    }

    fun saveAvatar(userId: String, uri: Uri) {
        ProfileLocalStore.saveAvatar(appContext, userId, uri)
    }

    fun clearSession() {
        FirebaseAuthService.signOut()
        SessionManager.clearSession(appContext)
    }

    companion object {
        /**
         * Authoritative session resolution:
         * - Missing saved session or user no longer present in store -> None (caller clears session)
         * - User locked in store -> Locked (caller clears session)
         * - Active user -> uses storeUser as base and merges only allowed local profile overrides.
         */
        internal fun resolveSession(
            savedUser: User?,
            storeUser: User?,
            applyLocalOverrides: (User) -> User = { it }
        ): SessionRestoreResult {
            if (savedUser == null || storeUser == null) {
                return SessionRestoreResult.None
            }
            if (storeUser.isLocked) {
                return SessionRestoreResult.Locked(storeUser.fullName)
            }
            val merged = applyLocalOverrides(storeUser).copy(
                userId = storeUser.userId,
                studentId = storeUser.studentId,
                email = storeUser.email,
                greenPoints = storeUser.greenPoints,
                role = storeUser.role,
                isLocked = false
            )
            return SessionRestoreResult.Active(merged)
        }
    }
}
