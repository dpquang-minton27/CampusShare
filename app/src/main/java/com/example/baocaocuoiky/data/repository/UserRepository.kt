package com.example.baocaocuoiky.data.repository

import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.model.User

/** Local-only repository. No remote identity provider or network is required. */
class UserRepository {
    fun login(email: String, password: String): User? = AppDataStore.login(email, password)
    fun register(newUser: User, password: String): Boolean = AppDataStore.register(newUser, password)
    fun updateUser(user: User) = AppDataStore.updateUser(user)
    fun updatePassword(userId: String, newPassword: String): Boolean = AppDataStore.updatePassword(userId, newPassword)
    fun findUserByStudentIdOrEmail(input: String): User? = AppDataStore.findUserByStudentIdOrEmail(input)
    fun getUserById(userId: String): User? = AppDataStore.registeredAccounts.firstOrNull { it.first.userId == userId }?.first
    fun getAllUsers(): List<User> = AppDataStore.registeredAccounts.map { it.first }
    fun toggleLockUser(userId: String, actingAdminId: String): Boolean? = AppDataStore.adminToggleLockUser(userId, actingAdminId)
}
