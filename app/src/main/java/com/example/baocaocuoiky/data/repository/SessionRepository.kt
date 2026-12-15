package com.example.baocaocuoiky.data.repository

import com.example.baocaocuoiky.BuildConfig
import android.content.Context
import android.net.Uri
import androidx.lifecycle.LiveData
import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.local.ProfileLocalStore
import com.example.baocaocuoiky.data.local.SessionManager
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.remote.FirebaseAuthService
import com.example.baocaocuoiky.data.remote.FirebaseStorageService
import com.example.baocaocuoiky.data.remote.FirebaseSyncManager
import com.example.baocaocuoiky.data.remote.FirestoreCommandService
sealed class SessionRestoreResult {
    data class Active(val user: User) : SessionRestoreResult()
    data class Locked(val userName: String) : SessionRestoreResult()
    object None : SessionRestoreResult()
}

class SessionRepository(context: Context) {

    private val appContext = context.applicationContext

    val syncVersion: LiveData<Long>
        get() = FirebaseSyncManager.syncVersion

    fun restoreSession(): SessionRestoreResult {

        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) {
            if (!FirebaseAuthService.isCurrentEmailVerified()) return SessionRestoreResult.None

            val uid = FirebaseAuthService.getCurrentUid()
                ?: return SessionRestoreResult.None

            val cachedUser = AppDataStore.registeredAccounts
                .firstOrNull { it.first.userId == uid }?.first
                ?: return SessionRestoreResult.None

            if (cachedUser.isLocked) {
                clearSession()
                return SessionRestoreResult.Locked(cachedUser.fullName)
            }

            return SessionRestoreResult.Active(cachedUser)
        }

        val savedUser =
            SessionManager.getCurrentUser(appContext)

        val storeUser = savedUser?.let { saved ->
            AppDataStore.registeredAccounts
                .firstOrNull {
                    it.first.userId == saved.userId
                }?.first
        }

        return resolveSession(savedUser, storeUser) { base ->
            ProfileLocalStore.applySaved(appContext, base)
        }
    }


    fun restoreSessionAsync(
        onResult: (SessionRestoreResult) -> Unit
    ) {
        if (!(BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) {
            onResult(restoreSession())
            return
        }

        val uid = FirebaseAuthService.getCurrentUid()

        if (uid == null) {
            SessionManager.clearSession(appContext)

            onResult(SessionRestoreResult.None)
            return
        }
        if (!FirebaseAuthService.isCurrentEmailVerified()) {
            clearSession()
            onResult(SessionRestoreResult.None)
            return
        }

        FirebaseSyncManager.getUserByUid(uid) { user ->
            when {
                FirebaseAuthService.getCurrentUid() != uid -> {
                    onResult(SessionRestoreResult.None)
                }
                user == null -> {
                    clearSession()

                    onResult(SessionRestoreResult.None)
                }

                user.isLocked -> {
                    clearSession()

                    onResult(
                        SessionRestoreResult.Locked(user.fullName)
                    )
                }

                user.role !in setOf("ADMIN", "STUDENT") ||
                    !user.email.equals(FirebaseAuthService.getCurrentEmail(), ignoreCase = true) -> {
                    clearSession()

                    onResult(SessionRestoreResult.None)
                }

                else -> {
                    AppDataStore.cacheRemoteUser(user)

                    SessionManager.saveUser(
                        appContext,
                        user
                    )

                    onResult(
                        SessionRestoreResult.Active(user)
                    )
                }
            }
        }
    }


    fun getCurrentUser(): User? {
        return when (val result = restoreSession()) {
            is SessionRestoreResult.Active -> result.user
            else -> null
        }
    }


    fun saveLoggedInUser(user: User): User {

        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) {

            check(
                FirebaseAuthService.getCurrentUid() == user.userId
            ) {
                "Firebase UID không trùng User ID"
            }

            AppDataStore.cacheRemoteUser(user)

            SessionManager.saveUser(
                appContext,
                user
            )

            return user
        }

        val restored =
            ProfileLocalStore.applySaved(
                appContext,
                user
            )

        AppDataStore.updateUser(restored)

        SessionManager.saveUser(
            appContext,
            restored
        )

        return restored
    }


    /** Only signal success after Firestore confirms both profile documents. */
    fun updateProfileConfirmed(updated: User, pendingAvatarUri: Uri? = null,
                               onComplete: (Boolean, String?) -> Unit) {
        if (!(BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) {
            updateProfile(updated, pendingAvatarUri)
            onComplete(true, null)
            return
        }
        val uid = FirebaseAuthService.getCurrentUid()
        if (uid == null || updated.userId != uid) {
            onComplete(false, "Phiên Firebase không hợp lệ")
            return
        }
        fun commit(user: User) {
            FirestoreCommandService.updateProfileConfirmed(user, uid) confirmed@{ ok, error ->
                if (FirebaseAuthService.getCurrentUid() != uid) {
                    onComplete(false, "Phiên đăng nhập đã thay đổi")
                    return@confirmed
                }
                if (ok) {
                    // Firestore is authoritative. Preserve any points/role change received meanwhile.
                    val latest = AppDataStore.registeredAccounts.firstOrNull { it.first.userId == uid }?.first
                    if (latest == null || latest.isLocked) {
                        onComplete(false, "Phiên không còn hợp lệ")
                        return@confirmed
                    }
                    val confirmed = latest.copy(
                        fullName = user.fullName, className = user.className,
                        phone = user.phone, zaloPhone = user.zaloPhone, avatarUrl = user.avatarUrl
                    )
                    AppDataStore.cacheRemoteUser(confirmed)
                    SessionManager.saveUser(appContext, confirmed)
                }
                onComplete(ok, error)
            }
        }
        if (pendingAvatarUri == null) {
            commit(updated)
        } else {
            FirebaseStorageService.uploadAvatar(uid, pendingAvatarUri) { url ->
                if (url.isNullOrBlank()) onComplete(false, "Không tải được avatar lên Storage")
                else commit(updated.copy(avatarUrl = url))
            }
        }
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
        if (BuildConfig.CAMPUSSHARE_BACKEND == "firebase") {
            // Never let a previous device-local URI shadow a newer Firestore avatar.
            return AppDataStore.registeredAccounts.firstOrNull { it.first.userId == userId }
                ?.first?.avatarUrl?.takeIf { it.startsWith("https://", ignoreCase = true) }
                ?.let(Uri::parse)
        }
        return ProfileLocalStore.avatarUri(appContext, userId)
    }

    fun grantAvatarRead(uri: Uri): Boolean {
        return ProfileLocalStore.grantAvatarRead(appContext, uri)
    }

    fun saveAvatar(userId: String, uri: Uri) {
        ProfileLocalStore.saveAvatar(appContext, userId, uri)
    }


    fun clearSession() {

        if ((BuildConfig.CAMPUSSHARE_BACKEND == "firebase")) {
            FirebaseSyncManager.detachRealtimeListeners()

            FirebaseAuthService.signOut()

            AppDataStore.clearFirebaseCache()
        }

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
