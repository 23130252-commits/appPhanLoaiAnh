package com.example.autophotosorter.classifier

import android.content.Context
import com.example.autophotosorter.model.PhotoCategory
import com.example.autophotosorter.model.PhotoItem

interface PhotoClassifier {
    suspend fun classify(context: Context, photo: PhotoItem): PhotoCategory?
}
