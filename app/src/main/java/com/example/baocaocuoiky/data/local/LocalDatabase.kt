package com.example.baocaocuoiky.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Small app-private SQLite store for the serialized local domain snapshot.
 * A current and last-known-good snapshot are kept in the same atomic row.
 */
class LocalDatabase(
    context: Context,
    databaseName: String = DATABASE_NAME
) : SQLiteOpenHelper(
    context.applicationContext,
    databaseName,
    null,
    DATABASE_VERSION
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_STATE (
                id INTEGER PRIMARY KEY CHECK (id = 1),
                payload TEXT NOT NULL,
                backup_payload TEXT,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 is the initial snapshot schema. Future changes should migrate in place.
    }

    @Synchronized
    fun loadSnapshots(): List<String> {
        val snapshots = mutableListOf<String>()
        readableDatabase.query(
            TABLE_STATE,
            arrayOf(COLUMN_PAYLOAD, COLUMN_BACKUP),
            "id = 1",
            null,
            null,
            null,
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                val currentIndex = cursor.getColumnIndex(COLUMN_PAYLOAD)
                val backupIndex = cursor.getColumnIndex(COLUMN_BACKUP)
                if (currentIndex >= 0 && !cursor.isNull(currentIndex)) snapshots += cursor.getString(currentIndex)
                if (backupIndex >= 0 && !cursor.isNull(backupIndex)) snapshots += cursor.getString(backupIndex)
            }
        }
        return snapshots
    }

    @Synchronized
    fun saveSnapshot(payload: String, lastKnownGood: String?): Boolean {
        val values = ContentValues().apply {
            put(COLUMN_ID, 1)
            put(COLUMN_PAYLOAD, payload)
            if (lastKnownGood == null) putNull(COLUMN_BACKUP) else put(COLUMN_BACKUP, lastKnownGood)
            put(COLUMN_UPDATED_AT, System.currentTimeMillis())
        }
        return writableDatabase.insertWithOnConflict(
            TABLE_STATE,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        ) != -1L
    }

    companion object {
        private const val DATABASE_NAME = "campusshare_local.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_STATE = "local_state"
        private const val COLUMN_ID = "id"
        private const val COLUMN_PAYLOAD = "payload"
        private const val COLUMN_BACKUP = "backup_payload"
        private const val COLUMN_UPDATED_AT = "updated_at"
    }
}
