package com.example.autophotosorter.classifier

import com.example.autophotosorter.model.PhotoCategory
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.tasks.await

class QrCodeClassifier : ImageClassifier {
    override val id = "qr_v1"
    override val category = PhotoCategory.QR_CODE
    override val priority = 2 // Kiểm tra sau Payment (1)

    private val scanner = BarcodeScanning.getClient()

    override suspend fun matches(image: InputImage): Boolean {
        val barcodes = scanner.process(image).await()
        return barcodes.isNotEmpty()
    }
}
