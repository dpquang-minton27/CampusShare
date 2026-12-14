package com.example.baocaocuoiky.data.repository

import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.model.User

class UserRepository {
    
    fun login(email: String, password: String): User? {
        return AppDataStore.login(email, password)
    }
    
    fun register(newUser: User, password: String): Boolean {
        return AppDataStore.register(newUser, password)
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
