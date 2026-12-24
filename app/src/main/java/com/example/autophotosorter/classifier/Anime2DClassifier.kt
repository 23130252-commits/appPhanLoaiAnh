package com.example.autophotosorter.classifier

import com.example.autophotosorter.model.PhotoCategory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.tasks.await

class Anime2DClassifier : ImageClassifier {
    override val id = "anime_v1"
    override val category = PhotoCategory.ANIME_2D
    override val priority = 3 // Kiểm tra sau Payment (1) và QR (2)

    private val labeler = ImageLabeling.getClient(
        ImageLabelerOptions.Builder()
            .setConfidenceThreshold(0.65f) // Độ tin cậy tối thiểu 65%
            .build(),
    )

    private val anime2DLabels = setOf(
        "cartoon", "comics", "animation", "manga", "anime",
        "illustration", "drawing", "fictional character", "cg artwork", "art",
    )

    override suspend fun matches(image: InputImage): Boolean {
        val labels = labeler.process(image).await()
        return labels.any { it.text.lowercase() in anime2DLabels }
    }
}
