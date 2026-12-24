package com.example.autophotosorter.classifier

import android.content.Context
import android.util.Log
import com.example.autophotosorter.model.PhotoCategory
import com.example.autophotosorter.model.PhotoItem
import com.example.autophotosorter.util.ImageUtils
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.tasks.await

class CombinedImageLabelClassifier : PhotoClassifier {

    private val labeler = ImageLabeling.getClient(
        ImageLabelerOptions.Builder()
            .setConfidenceThreshold(0.65f)
            .build(),
    )

    private val anime2DLabels = setOf(
        "cartoon", "comics", "animation", "manga", "anime",
        "illustration", "drawing", "fictional character", "cg artwork", "art",
    )

    private val petLabels = setOf(
        "pet", "dog", "cat", "puppy", "kitten",
        "bird", "hamster", "rabbit", "guinea pig", "fish",
    )

    override suspend fun classify(context: Context, photo: PhotoItem): PhotoCategory? {
        return try {
            ImageUtils.withDownsampledInputImage(context, photo.uri) { image ->
                val detectedLabels = labeler.process(image).await()
                val labelTexts = detectedLabels.map { it.text.lowercase() }

                // 1. Kiểm tra 2D / Anime trước
                val isAnime2D = labelTexts.any { it in anime2DLabels }
                if (isAnime2D) {
                    return@withDownsampledInputImage PhotoCategory.ANIME_2D
                }

                // 2. Nếu không phải Anime, kiểm tra Thú cưng
                val isPet = detectedLabels.any { label ->
                    label.text.lowercase() in petLabels && label.confidence >= 0.70f
                }
                if (isPet) {
                    return@withDownsampledInputImage PhotoCategory.PET
                }

                null
            }
        } catch (e: Exception) {
            Log.e("CombinedImageLabel", "Error labeling image ${photo.displayName}", e)
            null
        }
    }
}
