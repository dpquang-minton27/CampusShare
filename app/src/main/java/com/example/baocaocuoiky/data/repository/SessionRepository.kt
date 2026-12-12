package com.example.baocaocuoiky.data.repository

import android.content.Context
import android.net.Uri
import com.example.baocaocuoiky.data.local.AppDataStore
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
        val savedUser = SessionManager.getCurrentUser(appContext) ?: return SessionRestoreResult.None
        val storeUser = AppDataStore.registeredAccounts
            .firstOrNull { it.first.userId == savedUser.userId }
            ?.first

        if (storeUser != null && storeUser.isLocked) {
            SessionManager.clearSession(appContext)
            return SessionRestoreResult.Locked(storeUser.fullName)
        }

        val mergedBase = if (storeUser != null) {
            savedUser.copy(
                greenPoints = storeUser.greenPoints,
                role = storeUser.role,
                isLocked = storeUser.isLocked
            )
        } else {
            savedUser
        }
        val restored = ProfileLocalStore.applySaved(appContext, mergedBase)
        AppDataStore.updateUser(restored)
        SessionManager.saveUser(appContext, restored)
        return SessionRestoreResult.Active(restored)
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

    fun saveCurrentUser(user: User) {
        AppDataStore.updateUser(user)
        SessionManager.saveUser(appContext, user)
    }

    fun updateProfile(updated: User, pendingAvatarUri: Uri? = null) {
        AppDataStore.updateUser(updated)
        SessionManager.saveUser(appContext, updated)
        ProfileLocalStore.saveProfile(appContext, updated)
        if (pendingAvatarUri != null) {
            ProfileLocalStore.saveAvatar(appContext, updated.userId, pendingAvatarUri)
        }
    }

    fun syncCurrentUserFromStore(): User? {
        val current = SessionManager.getCurrentUser(appContext) ?: return null
        val latest = AppDataStore.registeredAccounts
            .firstOrNull { it.first.userId == current.userId }
            ?.first ?: current
        if (latest.isLocked) {
            SessionManager.clearSession(appContext)
            return null
        }
        SessionManager.saveUser(appContext, latest)
        return latest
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
        SessionManager.clearSession(appContext)
    }
}
