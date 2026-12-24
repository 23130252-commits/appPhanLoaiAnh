package com.example.autophotosorter.storage

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class ScanHistoryDb(context: Context) : SQLiteOpenHelper(
    context,
    "auto_photo_sorter_history.db",
    null,
    1,
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE scan_history (
                photo_id INTEGER PRIMARY KEY,
                tested_ids TEXT NOT NULL
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS scan_history")
        onCreate(db)
    }

    // Lấy toàn bộ lịch sử lên RAM 1 lần trước khi quét để tra cứu tức thì (0ms)
    fun getAllTestedMap(): Map<Long, Set<String>> {
        val result = mutableMapOf<Long, Set<String>>()
        readableDatabase.rawQuery("SELECT photo_id, tested_ids FROM scan_history", null).use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow("photo_id")
            val testedCol = cursor.getColumnIndexOrThrow("tested_ids")
            while (cursor.moveToNext()) {
                val photoId = cursor.getLong(idCol)
                val ids = cursor.getString(testedCol)
                    .split(",")
                    .filter { it.isNotBlank() }
                    .toSet()
                result[photoId] = ids
            }
        }
        return result
    }

    // Lưu hoặc cập nhật danh sách các bộ nhận diện đã kiểm tra cho 1 ảnh
    fun markAsTested(photoId: Long, testedIds: Set<String>) {
        val values = ContentValues().apply {
            put("photo_id", photoId)
            put("tested_ids", testedIds.joinToString(","))
        }
        writableDatabase.insertWithOnConflict(
            "scan_history",
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    // Dùng khi muốn xóa sạch lịch sử để quét lại từ đầu
    fun clearAll() {
        writableDatabase.delete("scan_history", null, null)
    }
}
