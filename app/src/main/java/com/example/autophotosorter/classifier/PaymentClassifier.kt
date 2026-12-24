package com.example.autophotosorter.classifier

import com.example.autophotosorter.model.PhotoCategory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

class PaymentClassifier : ImageClassifier {
    override val id = "payment_v1"
    override val category = PhotoCategory.PAYMENT
    override val priority = 1 // Kiểm tra trước tiên

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    private val paymentKeywords = listOf(
        "vnd", "vnđ", "chuyen khoan", "chuyển khoản", "giao dich", "giao dịch",
        "thanh toan", "thanh toán", "so tien", "số tiền", "ngan hang", "ngân hàng",
        "momo", "zalopay", "vnpay", "vietcombank", "techcombank", "mb bank", "mbbank",
        "bidv", "agribank", "vpbank", "tpbank", "acb", "sacombank",
    )

    override suspend fun matches(image: InputImage): Boolean {
        val result = recognizer.process(image).await()
        val text = result.text.lowercase()
        return paymentKeywords.any { keyword -> text.contains(keyword) }
    }
}
