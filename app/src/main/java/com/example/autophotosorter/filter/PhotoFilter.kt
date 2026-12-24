package com.example.autophotosorter.filter

import com.example.autophotosorter.model.PhotoItem

interface PhotoFilter {
    fun isEligible(photo: PhotoItem): Boolean
}
