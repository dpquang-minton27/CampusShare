package com.example.baocaocuoiky.data.local

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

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
                assertTrue("Password must be stored as a PBKDF2 hash", LocalPasswordHasher.isEncoded(storedPassword))
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun pickedPostImage_isCopiedIntoPrivateStorageAndSurvivesSourceRemoval() {
        LocalMediaStore.initialize(context)
        val source = File(context.cacheDir, "campusshare_post_${UUID.randomUUID()}.jpg")
        source.writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6))
        val latch = CountDownLatch(1)
        var outcome: Result<List<String>>? = null

        LocalMediaStore.persistPostImages("media_test_post", listOf(Uri.fromFile(source).toString())) {
            outcome = it
            latch.countDown()
        }

        assertTrue("Ảnh phải được sao chép trong thời hạn kiểm thử.", latch.await(15, TimeUnit.SECONDS))
        val savedUri = Uri.parse(outcome!!.getOrThrow().single())
        assertEquals("file", savedUri.scheme)
        val savedFile = File(savedUri.path!!)
        assertTrue(savedFile.isFile)
        assertTrue(savedFile.absolutePath.startsWith(context.filesDir.absolutePath))
        source.delete()
        assertTrue("Ảnh đã lưu phải còn tồn tại sau khi xóa URI nguồn.", savedFile.isFile)
        savedFile.delete()
    }

    @Test
    fun pickedAvatar_isCopiedAsynchronouslyIntoPrivateStorage() {
        LocalMediaStore.initialize(context)
        val source = File(context.cacheDir, "campusshare_avatar_${UUID.randomUUID()}.jpg")
        source.writeBytes(byteArrayOf(9, 8, 7, 6, 5, 4))
        val latch = CountDownLatch(1)
        var outcome: Result<Uri>? = null

        LocalMediaStore.persistAvatar(context, "media_test_user", Uri.fromFile(source)) {
            outcome = it
            latch.countDown()
        }

        assertTrue("Avatar phải được sao chép trong thời hạn kiểm thử.", latch.await(15, TimeUnit.SECONDS))
        val savedUri = outcome!!.getOrThrow()
        assertEquals("file", savedUri.scheme)
        val savedFile = File(savedUri.path!!)
        assertTrue(savedFile.isFile)
        assertTrue(savedFile.absolutePath.startsWith(context.filesDir.absolutePath))
        source.delete()
        assertTrue("Avatar đã lưu phải còn tồn tại sau khi xóa URI nguồn.", savedFile.isFile)
        savedFile.delete()
    }
}
