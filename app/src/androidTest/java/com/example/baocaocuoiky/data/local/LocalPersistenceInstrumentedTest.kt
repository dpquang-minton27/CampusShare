package com.example.baocaocuoiky.data.local

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.baocaocuoiky.data.model.User
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class LocalPersistenceInstrumentedTest {

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun sqliteSnapshot_survivesHelperCloseAndReopen_andKeepsBackup() {
        val databaseName = "campusshare_test_${UUID.randomUUID()}.db"
        val current = """{"schemaVersion":1,"marker":"current"}"""
        val backup = """{"schemaVersion":1,"marker":"backup"}"""

        val first = LocalDatabase(context, databaseName)
        try {
            assertTrue(first.saveSnapshot(backup, null))
            assertTrue(first.saveSnapshot(current, backup))
        } finally {
            first.close()
        }

        val reopened = LocalDatabase(context, databaseName)
        try {
            assertEquals(listOf(current, backup), reopened.loadSnapshots())
            reopened.readableDatabase.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("ok", cursor.getString(0))
            }
        } finally {
            reopened.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun appDataStore_persistsUserChangesToSqliteSnapshot() {
        val account = AppDataStore.registeredAccounts.first { it.first.userId == "u1" }
        val original = account.first
        val marker = "Kiểm thử lưu Local ${System.currentTimeMillis()}"
        val database = LocalDatabase(context)
        try {
            AppDataStore.updateUser(original.copy(fullName = marker))
            val snapshot = database.loadSnapshots().firstOrNull()
            assertNotNull(snapshot)
            val users = JSONObject(snapshot!!).getJSONArray("users")
            val saved = (0 until users.length())
                .map { users.getJSONObject(it) }
                .first { it.getString("userId") == original.userId }
            assertEquals(marker, saved.getString("fullName"))
        } finally {
            AppDataStore.updateUser(original)
            database.close()
        }
    }

    @Test
    fun appDataStore_persistsOnlyHashedPasswords() {
        val database = LocalDatabase(context)
        try {
            val snapshot = database.loadSnapshots().firstOrNull()
            assertNotNull(snapshot)
            val users = JSONObject(snapshot!!).getJSONArray("users")
            assertTrue(users.length() > 0)
            for (index in 0 until users.length()) {
                val storedPassword = users.getJSONObject(index).getString("password")
                assertTrue(
                    "Password must be stored as a PBKDF2 hash",
                    LocalPasswordHasher.isEncoded(storedPassword)
                )
            }
        } finally {
            database.close()
        }
    }
}
