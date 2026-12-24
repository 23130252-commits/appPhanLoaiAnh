package com.example.autophotosorter.classifier

import com.example.autophotosorter.model.PhotoCategory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.tasks.await

class PetClassifier : ImageClassifier {
    override val id = "pet_v1"
    override val category = PhotoCategory.PET
    override val priority = 4

    private val labeler = ImageLabeling.getClient(
        ImageLabelerOptions.Builder()
            .setConfidenceThreshold(0.70f) // Độ tin cậy tối thiểu 70%
            .build(),
    )

    private val petLabels = setOf(
        "pet", "dog", "cat", "puppy", "kitten",
        "bird", "hamster", "rabbit", "guinea pig", "fish",
    )

    override suspend fun matches(image: InputImage): Boolean {
        val labels = labeler.process(image).await()
        return labels.any { it.text.lowercase() in petLabels }
    }
}
