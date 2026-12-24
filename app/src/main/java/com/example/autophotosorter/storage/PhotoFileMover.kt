package com.example.autophotosorter.storage

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.example.autophotosorter.model.PhotoCategory
import com.example.autophotosorter.model.PhotoItem
import java.io.File

class PhotoFileMover(private val context: Context) {

    fun moveToCategory(photo: PhotoItem, category: PhotoCategory): Boolean {
        val sourcePath = getRealPathFromUri(photo) ?: return false
        val sourceFile = File(sourcePath)
        if (!sourceFile.exists()) return false

        val destDir = File(Environment.getExternalStorageDirectory(), category.folderName)
        if (!destDir.exists()) {
            destDir.mkdirs()
        }

        // Tránh trùng tên file bằng cách thêm timestamp nếu file đích đã tồn tại
        var destFile = File(destDir, photo.displayName)
        if (destFile.exists()) {
            val nameWithoutExt = destFile.nameWithoutExtension
            val ext = destFile.extension
            destFile = File(destDir, "${nameWithoutExt}_${System.currentTimeMillis()}.$ext")
        }

        return try {
            // Thử đổi đường dẫn trực tiếp (rất nhanh nếu cùng phân vùng bộ nhớ)
            var moved = sourceFile.renameTo(destFile)
            if (!moved) {
                // Nếu không rename được thì copy rồi mới xóa file gốc
                sourceFile.copyTo(destFile, overwrite = false)
                if (destFile.exists() && (destFile.length() == sourceFile.length())) {
                    sourceFile.delete()
                    moved = true
                }
            }

            if (moved) {
                // Báo cho ứng dụng Thư viện (Gallery) cập nhật ngay vị trí mới
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(sourceFile.absolutePath, destFile.absolutePath),
                    null,
                    null,
                )
                Log.d("AutoSort", "Đã chuyển: ${photo.displayName} -> ${category.folderName}")
            }
            moved
        } catch (e: Exception) {
            Log.e("AutoSort", "Lỗi khi chuyển file ${photo.displayName}", e)
            false
        }
    }

    private fun getRealPathFromUri(photo: PhotoItem): String? {
        val projection = arrayOf(MediaStore.Images.Media.DATA)
        context.contentResolver.query(photo.uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val colIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATA)
                return cursor.getString(colIndex)
            }
        }
        return null
    }
}
