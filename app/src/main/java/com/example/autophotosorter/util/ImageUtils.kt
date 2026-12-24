package com.example.autophotosorter.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.common.InputImage

object ImageUtils {

    fun loadDownsampledBitmap(context: Context, uri: Uri, maxDimension: Int = 1024): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
            val width = options.outWidth
            val height = options.outHeight
            if ((width <= 0) || (height <= 0)) return null

            var sampleSize = 1
            while ((width / sampleSize > maxDimension) || (height / sampleSize > maxDimension)) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        } catch (_: Exception) {
            null
        }
    }

    inline fun <T> withDownsampledInputImage(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1024,
        block: (InputImage) -> T,
    ): T? {
        val bitmap = loadDownsampledBitmap(context, uri, maxDimension) ?: return null
        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            block(image)
        } finally {
            bitmap.recycle()
        }
    }
}
