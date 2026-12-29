package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName

@Keep
@IgnoreExtraProperties
data class SharedChecklist(
    @DocumentId val id: String = "",
    val shareCode: String = "",
    val activeShareCode: String = "",
    val title: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val memberIds: List<String> = emptyList(),
    val categories: List<String> = listOf("Beverages", "Dairy & Cold", "Snacks", "Supplies"),
    @get:PropertyName("isPublicEditable")
    @PropertyName("isPublicEditable")
    val isPublicEditable: Boolean = true,
    @get:PropertyName("hideItemName")
    @PropertyName("hideItemName")
    val hideItemName: Boolean = true,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

val DEFAULT_SHARED_BOARD_CATEGORIES = listOf("Beverages", "Dairy & Cold", "Snacks", "Supplies")

object DefaultSharedCategoryHelper {
    fun normalize(raw: List<String>): List<String> =
        raw.map { it.trim().take(100) }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }

    fun add(current: List<String>, name: String): List<String> {
        val clean = name.trim().take(100)
        if (clean.isEmpty()) return normalize(current)
        return normalize(current + clean)
    }

    fun rename(current: List<String>, oldName: String, newName: String): List<String> {
        val oldClean = oldName.trim()
        val newClean = newName.trim().take(100)
        if (oldClean.isEmpty() || newClean.isEmpty()) return normalize(current)
        val replaced = current.map { entry ->
            if (entry.trim().equals(oldClean, ignoreCase = true)) newClean else entry
        }
        return normalize(
            if (replaced.none { it.trim().equals(newClean, ignoreCase = true) }) {
                replaced + newClean
            } else {
                replaced
            }
        )
    }

    fun remove(current: List<String>, name: String): List<String> {
        val clean = name.trim()
        if (clean.isEmpty()) return normalize(current)
        return normalize(current.filterNot { it.trim().equals(clean, ignoreCase = true) })
    }

    fun move(current: List<String>, name: String, direction: Int): List<String> {
        val list = normalize(current).toMutableList()
        val idx = list.indexOfFirst { it.equals(name.trim(), ignoreCase = true) }
        if (idx == -1) return list
        val target = (idx + direction).coerceIn(0, list.lastIndex)
        if (target == idx) return list
        val moved = list.removeAt(idx)
        list.add(target, moved)
        return list
    }

    fun applyDefaultsToBoardCategories(
        currentBoardCategories: List<String>,
        categoriesWithItemsLower: Set<String>,
        newDefaults: List<String>,
        replaceEmptyCategories: Boolean = true
    ): List<String> {
        val cleanDefaults = normalize(newDefaults)
        val keptBoardCats = normalize(currentBoardCategories).filter { cat ->
            !replaceEmptyCategories || cat.lowercase() in categoriesWithItemsLower
        }
        return normalize(
            if (replaceEmptyCategories) {
                cleanDefaults + keptBoardCats
            } else {
                keptBoardCats + cleanDefaults
            }
        )
    }
}

@Keep
@IgnoreExtraProperties
data class SharedChecklistItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val sharedName: String = "",
    val partyName: String = "",
    val price: String = "",
    val purchase: String = "",
    val quantity: String = "",
    val category: String = "Supplies",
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
    val addedByUid: String = "",
    val addedByName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun allImagesBase64(): List<String> =
        (listOf(imageBase64) + extraImagesBase64).map { it.trim() }.filter { it.isNotBlank() }

    fun displayTitle(hideItemName: Boolean = true): String {
        val cleanShared = sharedName.trim()
        if (hideItemName) {
            if (cleanShared.isNotEmpty()) return cleanShared
            return if (imageBase64.isNotBlank()) "Photo Note" else "Stock Item"
        }
        return title.trim().ifBlank { cleanShared }.ifBlank {
            if (imageBase64.isNotBlank()) "Photo Note" else "Stock Item"
        }
    }
}
