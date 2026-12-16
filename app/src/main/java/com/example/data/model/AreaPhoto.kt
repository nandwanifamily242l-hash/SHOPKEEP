package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class AreaPhoto(
    @DocumentId val id: String = "",
    val title: String = "",
    val sharedName: String = "",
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
    val extraImagesBase64: List<String> = emptyList(),
    val mediaType: String = "IMAGE",
    val sourceUri: String = "",
    val sourceName: String = "",
    val sourceFileHash: String = "",
    val sourceImageHash: String = "",
    val sourceSizeBytes: Long = 0L,
    val sourceLastModified: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val userId: String = ""
) {
    fun allImagesBase64(): List<String> =
        (listOf(imageBase64) + extraImagesBase64).map { it.trim() }.filter { it.isNotBlank() }
}

@Keep
@IgnoreExtraProperties
data class GalleryUploadRecord(
    @DocumentId val id: String = "",
    val photoId: String = "",
    val sourceUri: String = "",
    val sourceName: String = "",
    val albumName: String = "",
    val treeUri: String = "",
    val fileHash: String = "",
    val imageHash: String = "",
    val sizeBytes: Long = 0L,
    val lastModified: Long = 0L,
    val uploadedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val userId: String = ""
)
