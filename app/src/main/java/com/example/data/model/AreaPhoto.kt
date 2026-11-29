package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class AreaPhoto(
    @DocumentId val id: String = "",
    val title: String = "",
    val partyName: String = "",
    val price: String = "",
    val purchase: String = "",
    val category: String = "Display Shelves",
    val tags: String = "",
    val notes: String = "",
    val piecesLeft: String = "",
    val piecesLeftDate: String = "",
    val piecesLeftHistory: List<PiecesLeftEntry> = emptyList(),
    val imageUri: String = "",
    val imageBase64: String = "",
    val mediaType: String = "IMAGE",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val userId: String = ""
)
