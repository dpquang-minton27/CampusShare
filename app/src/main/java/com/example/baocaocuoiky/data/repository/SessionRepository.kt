package com.example.baocaocuoiky.data.repository

import android.content.Context
import android.net.Uri
import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.local.LocalMediaStore
import com.example.baocaocuoiky.data.local.ProfileLocalStore
import com.example.baocaocuoiky.data.local.SessionManager
import com.example.baocaocuoiky.data.model.User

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
                if (savedUser != null) SessionManager.clearSession(appContext)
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

    fun updateProfile(
        updated: User,
        pendingAvatarUri: Uri? = null,
        onComplete: (Result<User>) -> Unit
    ) {
        if (pendingAvatarUri == null) {
            saveProfile(updated)
            onComplete(Result.success(updated))
            return
        }

        LocalMediaStore.persistAvatar(appContext, updated.userId, pendingAvatarUri) { result ->
            result.onSuccess { localAvatar ->
                val savedUser = updated.copy(avatarUrl = localAvatar.toString())
                ProfileLocalStore.saveAvatar(appContext, updated.userId, localAvatar)
                saveProfile(savedUser)
                onComplete(Result.success(savedUser))
            }.onFailure { error ->
                onComplete(Result.failure(error))
            }
        }
    }

    private fun saveProfile(user: User) {
        AppDataStore.updateUser(user)
        SessionManager.saveUser(appContext, user)
        ProfileLocalStore.saveProfile(appContext, user)
    }

    fun syncCurrentUserFromStore(): User? = getCurrentUser()

    fun getAvatarUri(userId: String): Uri? = ProfileLocalStore.avatarUri(appContext, userId)

    fun grantAvatarRead(uri: Uri): Boolean = ProfileLocalStore.grantAvatarRead(appContext, uri)

    fun saveAvatar(userId: String, uri: Uri, onComplete: (Result<Uri>) -> Unit = {}) {
        LocalMediaStore.persistAvatar(appContext, userId, uri) { result ->
            result.onSuccess { localAvatar ->
                ProfileLocalStore.saveAvatar(appContext, userId, localAvatar)
                AppDataStore.registeredAccounts.firstOrNull { it.first.userId == userId }?.first?.let { user ->
                    val updated = user.copy(avatarUrl = localAvatar.toString())
                    AppDataStore.updateUser(updated)
                    SessionManager.saveUser(appContext, updated)
                }
            }
            onComplete(result)
        }
    }

    fun clearSession() {
        SessionManager.clearSession(appContext)
    }

    companion object {
        internal fun resolveSession(
            savedUser: User?,
            storeUser: User?,
            applyLocalOverrides: (User) -> User = { it }
        ): SessionRestoreResult {
            if (savedUser == null || storeUser == null) return SessionRestoreResult.None
            if (storeUser.isLocked) return SessionRestoreResult.Locked(storeUser.fullName)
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
