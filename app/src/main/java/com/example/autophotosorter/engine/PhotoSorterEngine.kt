package com.example.autophotosorter.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.autophotosorter.classifier.ImageClassifier
import com.example.autophotosorter.filter.PhotoFilter
import com.example.autophotosorter.model.PhotoCategory
import com.example.autophotosorter.model.PhotoItem
import com.example.autophotosorter.storage.PhotoFileMover
import com.example.autophotosorter.storage.ScanHistoryDb
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class PhotoSorterEngine(
    private val context: Context,
    private val filter: PhotoFilter,
    classifiers: List<ImageClassifier>,
    private val fileMover: PhotoFileMover,
    private val historyDb: ScanHistoryDb,
    private val isDryRun: Boolean = false,
) {
    private val sortedClassifiers = classifiers.sortedBy { it.priority }
    private val allClassifierIds = sortedClassifiers.map { it.id }.toSet()

    suspend fun processPhotos(
        photos: List<PhotoItem>,
        batchLimit: Int? = null,
        lowRamMode: Boolean = false,
        forceRescan: Boolean = false, // true = xóa tag cũ và phân loại lại
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> },
    ): Int {
        // Nếu bật quét lại (và đang chạy thật) -> xóa toàn bộ tag đã gán trong SQLite
        if (forceRescan && !isDryRun) {
            historyDb.clearAll()
        }

        // Nếu forceRescan = true thì coi như lịch sử trống (kể cả khi đang Dry Run)
        val historyMap = if (forceRescan) emptyMap() else historyDb.getAllTestedMap()

        // Vẫn lọc qua filter.isEligible(photo) để bỏ qua ảnh trong thư mục đã duyệt
        val eligiblePhotos = photos.filter { photo ->
            if (!filter.isEligible(photo)) return@filter false
            val testedIds = historyMap[photo.id] ?: emptySet()
            !testedIds.containsAll(allClassifierIds)
        }

        val targetPhotos = if (batchLimit != null) {
            eligiblePhotos.take(batchLimit)
        } else {
            eligiblePhotos
        }

        val total = targetPhotos.size
        onProgress(0, total)

        var processedCount = 0
        for (photo in targetPhotos) {
            currentCoroutineContext().ensureActive()

            val alreadyTested = historyMap[photo.id] ?: emptySet()
            val pendingClassifiers = sortedClassifiers.filter { it.id !in alreadyTested }

            val matchedCategory = classify(photo, pendingClassifiers, lowRamMode)

            currentCoroutineContext().ensureActive()

            if (matchedCategory != null) {
                if (isDryRun) {
                    Log.d("AutoSort_DryRun", "[Dry Run] ${photo.displayName} -> ${matchedCategory.folderName}")
                } else {
                    fileMover.moveToCategory(photo, matchedCategory)
                }
            } else {
                // Không khớp loại nào -> Giữ nguyên ảnh tại chỗ, chỉ đánh dấu đã kiểm tra vào SQLite
                if (isDryRun) {
                    Log.d("AutoSort_DryRun", "[Dry Run] ${photo.displayName} -> Giữ nguyên (Ảnh thường)")
                } else {
                    val updatedTested = alreadyTested + pendingClassifiers.map { it.id }
                    historyDb.markAsTested(photo.id, updatedTested)
                }
            }

            processedCount++
            onProgress(processedCount, total)
        }
        return processedCount
    }

    private suspend fun classify(
        photo: PhotoItem,
        classifiersToRun: List<ImageClassifier>,
        lowRamMode: Boolean,
    ): PhotoCategory? {
        var tempBitmap: Bitmap? = null
        return try {
            val (inputImage, bitmap) = loadInputImage(photo.uri, lowRamMode)
            tempBitmap = bitmap

            for (classifier in classifiersToRun) {
                currentCoroutineContext().ensureActive()
                if (classifier.matches(inputImage)) {
                    return classifier.category
                }
            }
            null // Không khớp bộ nhận diện nào
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("AutoSort", "Lỗi đọc ảnh ${photo.displayName}", e)
            null
        } finally {
            tempBitmap?.recycle()
        }
    }

    private fun loadInputImage(uri: Uri, lowRamMode: Boolean): Pair<InputImage, Bitmap?> {
        if (!lowRamMode || (Build.VERSION.SDK_INT < Build.VERSION_CODES.P)) {
            return InputImage.fromFilePath(context, uri) to null
        }

        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val maxDim = maxOf(info.size.width, info.size.height)
            val sampleSize = (maxDim / 1024).coerceAtLeast(1)
            decoder.setTargetSampleSize(sampleSize)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        return InputImage.fromBitmap(bitmap, 0) to bitmap
    }
}
