package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName

@Keep
@IgnoreExtraProperties
data class ChecklistItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val sharedName: String = "",
    val partyName: String = "",
    val price: String = "",
    val purchase: String = "",
    val quantity: String = "",
    val category: String = "General Stock",
    val tags: String = "",
    val notes: String = "",
    val piecesLeft: String = "",
    val piecesLeftDate: String = "",
    val piecesLeftHistory: List<PiecesLeftEntry> = emptyList(),
    @get:PropertyName("isChecked")
    @PropertyName("isChecked")
    val isChecked: Boolean = false,
    @get:PropertyName("isDeleted")
    @PropertyName("isDeleted")
    val isDeleted: Boolean = false,
    val imageBase64: String = "",
    val extraImagesBase64: List<String> = emptyList(),
    val orderIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val userId: String = ""
) {
    fun allImagesBase64(): List<String> =
        (listOf(imageBase64) + extraImagesBase64).map { it.trim() }.filter { it.isNotBlank() }
}
