package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName

@Keep
@IgnoreExtraProperties
data class ChecklistCategory(
    @DocumentId val id: String = "",
    val name: String = "",
    @get:PropertyName("isHidden")
    @PropertyName("isHidden")
    val isHidden: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val userId: String = ""
)

enum class ChecklistSortOption(val label: String) {
    ALPHABETICAL_ASC("A -> Z"),
    ALPHABETICAL_DESC("Z -> A"),
    ITEM_COUNT_DESC("Most Items"),
    UNCHECKED_FIRST("Pending First"),
    CUSTOM_ORDER("Custom Order")
}

object CategorySortHelper {
    private val chunkRegex = Regex("(\\d+|\\D+)")

    fun compareNaturally(a: String, b: String): Int {
        val partsA = chunkRegex.findAll(a.trim()).map { it.value }.toList()
        val partsB = chunkRegex.findAll(b.trim()).map { it.value }.toList()
        val limit = minOf(partsA.size, partsB.size)
        for (i in 0 until limit) {
            val pa = partsA[i]
            val pb = partsB[i]
            val numA = pa.toLongOrNull()
            val numB = pb.toLongOrNull()
            val cmp = if (numA != null && numB != null) {
                numA.compareTo(numB)
            } else {
                pa.lowercase().compareTo(pb.lowercase())
            }
            if (cmp != 0) return cmp
        }
        return partsA.size.compareTo(partsB.size)
    }

    fun sortCategories(
        categories: List<String>,
        sortOption: ChecklistSortOption,
        totalCountOf: (String) -> Int,
        pendingCountOf: (String) -> Int,
        customOrderIndexOf: (String) -> Int = { Int.MAX_VALUE }
    ): List<String> {
        return when (sortOption) {
            ChecklistSortOption.ALPHABETICAL_ASC -> categories.sortedWith { a, b -> compareNaturally(a, b) }
            ChecklistSortOption.ALPHABETICAL_DESC -> categories.sortedWith { a, b -> compareNaturally(b, a) }
            ChecklistSortOption.ITEM_COUNT_DESC -> categories.sortedWith(
                compareByDescending<String> { totalCountOf(it) }
                    .thenComparator { a, b -> compareNaturally(a, b) }
            )
            ChecklistSortOption.UNCHECKED_FIRST -> categories.sortedWith(
                compareByDescending<String> { pendingCountOf(it) }
                    .thenComparator { a, b -> compareNaturally(a, b) }
            )
            ChecklistSortOption.CUSTOM_ORDER -> categories.sortedWith(
                compareBy<String> { customOrderIndexOf(it) }
                    .thenComparator { a, b -> compareNaturally(a, b) }
            )
        }
    }
}

