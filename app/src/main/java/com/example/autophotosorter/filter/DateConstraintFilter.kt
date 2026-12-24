package com.example.autophotosorter.filter

import com.example.autophotosorter.model.PhotoItem
import java.util.Calendar

class DateConstraintFilter(
    private val minYear: Int = 2016,
    private val minMonth: Int = Calendar.JANUARY,
    private val minDay: Int = 10,
) : PhotoFilter {
    private val minTimestampSeconds: Long = Calendar.getInstance().apply {
        set(minYear, minMonth, minDay, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis / 1000L

    fun filter(photos: List<PhotoItem>): List<PhotoItem> {
        return photos.filter { isEligible(it) }
    }

    override fun isEligible(photo: PhotoItem): Boolean {
        val isAfterCutoffDate = photo.dateAddedSeconds >= minTimestampSeconds

        // Bỏ qua ảnh đã nằm trong thư mục đích hoặc thư mục rác hệ thống
        val ignoredFolders = listOf(
            "AutoSort", "Banking", "QRCodes", "Anime2D", "ThuCung",
            "Android/", ".thumbnails",
        )
        val isNotIgnored = ignoredFolders.none { photo.relativePath.contains(it, ignoreCase = true) }

        return isAfterCutoffDate && isNotIgnored
    }

    fun isMatch(photo: PhotoItem): Boolean {
        return isEligible(photo)
    }
}
