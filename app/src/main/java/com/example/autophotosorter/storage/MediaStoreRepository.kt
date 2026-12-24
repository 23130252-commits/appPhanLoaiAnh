package com.example.autophotosorter.storage

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import com.example.autophotosorter.model.PhotoItem
import java.util.Calendar

class MediaStoreRepository(private val context: Context) {

    fun getPhotosFromDate(
        year: Int = 2016,
        month: Int = Calendar.JANUARY,
        day: Int = 10,
        limit: Int = 300,
    ): List<PhotoItem> {
        val photos = mutableListOf<PhotoItem>()

        val minTimestampSeconds = Calendar.getInstance().apply {
            set(year, month, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis / 1000L

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.RELATIVE_PATH,
        )

        val selection = """
            ${MediaStore.Images.Media.DATE_ADDED} >= ?
            AND ${MediaStore.Images.Media.RELATIVE_PATH} NOT LIKE '%AutoSort%'
            AND ${MediaStore.Images.Media.RELATIVE_PATH} NOT LIKE '%Banking%'
            AND ${MediaStore.Images.Media.RELATIVE_PATH} NOT LIKE '%QRCodes%'
            AND ${MediaStore.Images.Media.RELATIVE_PATH} NOT LIKE '%Anime2D%'
            AND ${MediaStore.Images.Media.RELATIVE_PATH} NOT LIKE '%ThuCung%'
        """.trimIndent()

        val selectionArgs = arrayOf(minTimestampSeconds.toString())
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder,
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)

            while (cursor.moveToNext() && ((limit <= 0) || (photos.size < limit))) {
                val id = cursor.getLong(idCol)
                val name = cursor.getString(nameCol) ?: "unknown.jpg"
                val dateAdded = cursor.getLong(dateCol)
                val relativePath = cursor.getString(pathCol) ?: ""
                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    id,
                )

                photos.add(
                    PhotoItem(
                        id = id,
                        uri = contentUri,
                        displayName = name,
                        dateAddedSeconds = dateAdded,
                        relativePath = relativePath,
                    ),
                )
            }
        }
        return photos
    }
}
