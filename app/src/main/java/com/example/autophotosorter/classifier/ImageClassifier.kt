package com.example.autophotosorter.classifier

import com.example.autophotosorter.model.PhotoCategory
import com.google.mlkit.vision.common.InputImage

interface ImageClassifier {
    val id: String // Định danh duy nhất + phiên bản (vd: "payment_v1")
    val category: PhotoCategory
    val priority: Int
    suspend fun matches(image: InputImage): Boolean
}
