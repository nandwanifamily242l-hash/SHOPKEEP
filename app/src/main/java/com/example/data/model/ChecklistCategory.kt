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
    private val priceNumberRegex = Regex("-?\\d+(?:\\.\\d+)?")

    fun compareNaturally(a: String, b: String): Int {
        var ia = 0
        var endA = a.length
        while (ia < endA && a[ia].isWhitespace()) ia++
        while (endA > ia && a[endA - 1].isWhitespace()) endA--

        var ib = 0
        var endB = b.length
        while (ib < endB && b[ib].isWhitespace()) ib++
        while (endB > ib && b[endB - 1].isWhitespace()) endB--

        while (ia < endA && ib < endB) {
            val digitA = a[ia].isDigit()
            val digitB = b[ib].isDigit()

            var chunkEndA = ia + 1
            while (chunkEndA < endA && a[chunkEndA].isDigit() == digitA) chunkEndA++

            var chunkEndB = ib + 1
            while (chunkEndB < endB && b[chunkEndB].isDigit() == digitB) chunkEndB++

            val lenA = chunkEndA - ia
            val lenB = chunkEndB - ib

            val cmp = if (digitA && digitB) {
                val zeroA = a[ia] == '0'
                val zeroB = b[ib] == '0'
                when {
                    zeroA && !zeroB -> -1
                    !zeroA && zeroB -> 1
                    zeroA && zeroB -> compareSubstringsExact(a, ia, lenA, b, ib, lenB)
                    else -> {
                        val lenCmp = lenA.compareTo(lenB)
                        if (lenCmp != 0) lenCmp else compareSubstringsExact(a, ia, lenA, b, ib, lenB)
                    }
                }
            } else {
                compareSubstringsIgnoreCase(a, ia, lenA, b, ib, lenB)
            }
            if (cmp != 0) return cmp

            ia = chunkEndA
            ib = chunkEndB
        }

        return when {
            ia < endA -> 1
            ib < endB -> -1
            else -> 0
        }
    }

    private fun compareSubstringsExact(
        a: String,
        startA: Int,
        lenA: Int,
        b: String,
        startB: Int,
        lenB: Int
    ): Int {
        val minLen = minOf(lenA, lenB)
        for (k in 0 until minLen) {
            val diff = a[startA + k].compareTo(b[startB + k])
            if (diff != 0) return diff
        }
        return lenA.compareTo(lenB)
    }

    private fun compareSubstringsIgnoreCase(
        a: String,
        startA: Int,
        lenA: Int,
        b: String,
        startB: Int,
        lenB: Int
    ): Int {
        val minLen = minOf(lenA, lenB)
        for (k in 0 until minLen) {
            val ca = a[startA + k].lowercaseChar()
            val cb = b[startB + k].lowercaseChar()
            val diff = ca.compareTo(cb)
            if (diff != 0) return diff
        }
        return lenA.compareTo(lenB)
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

    private fun parseNumericPrice(raw: String): Double? {
        val cleaned = if (raw.indexOf(',') >= 0) raw.replace(",", "").trim() else raw.trim()
        val match = priceNumberRegex.find(cleaned) ?: return null
        return match.value.toDoubleOrNull()
    }

    fun <T> sortItemsByOption(
        items: List<T>,
        sortOption: ChecklistItemSortOption,
        titleOf: (T) -> String,
        priceOf: (T) -> String,
        orderIndexOf: (T) -> Int,
        createdAtOf: (T) -> Long
    ): List<T> {
        return when (sortOption) {
            ChecklistItemSortOption.SAVED_ORDER -> items.sortedWith(
                Comparator { a, b ->
                    val oa = orderIndexOf(a)
                    val ob = orderIndexOf(b)
                    val hasA = oa > 0
                    val hasB = ob > 0
                    when {
                        hasA && hasB -> {
                            val cmp = oa.compareTo(ob)
                            if (cmp != 0) cmp else createdAtOf(b).compareTo(createdAtOf(a))
                        }
                        hasA -> -1
                        hasB -> 1
                        else -> {
                            val cmp = createdAtOf(b).compareTo(createdAtOf(a))
                            if (cmp != 0) cmp else compareNaturally(titleOf(a), titleOf(b))
                        }
                    }
                }
            )
            ChecklistItemSortOption.NAME_ASC -> items.sortedWith(
                Comparator { a, b ->
                    val cmp = compareNaturally(titleOf(a), titleOf(b))
                    if (cmp != 0) cmp else createdAtOf(b).compareTo(createdAtOf(a))
                }
            )
            ChecklistItemSortOption.NAME_DESC -> items.sortedWith(
                Comparator { a, b ->
                    val cmp = compareNaturally(titleOf(b), titleOf(a))
                    if (cmp != 0) cmp else createdAtOf(b).compareTo(createdAtOf(a))
                }
            )
            ChecklistItemSortOption.NEWEST -> items.sortedWith(
                compareByDescending<T> { createdAtOf(it) }
                    .thenComparator { a, b -> compareNaturally(titleOf(a), titleOf(b)) }
            )
            ChecklistItemSortOption.OLDEST -> items.sortedWith(
                compareBy<T> { createdAtOf(it) }
                    .thenComparator { a, b -> compareNaturally(titleOf(a), titleOf(b)) }
            )
            ChecklistItemSortOption.PRICE_LOW_HIGH -> items.sortedWith(
                Comparator { a, b ->
                    val pa = parseNumericPrice(priceOf(a))
                    val pb = parseNumericPrice(priceOf(b))
                    when {
                        pa != null && pb != null -> {
                            val cmp = pa.compareTo(pb)
                            if (cmp != 0) cmp else compareNaturally(titleOf(a), titleOf(b))
                        }
                        pa != null -> -1
                        pb != null -> 1
                        else -> compareNaturally(titleOf(a), titleOf(b))
                    }
                }
            )
            ChecklistItemSortOption.PRICE_HIGH_LOW -> items.sortedWith(
                Comparator { a, b ->
                    val pa = parseNumericPrice(priceOf(a))
                    val pb = parseNumericPrice(priceOf(b))
                    when {
                        pa != null && pb != null -> {
                            val cmp = pb.compareTo(pa)
                            if (cmp != 0) cmp else compareNaturally(titleOf(a), titleOf(b))
                        }
                        pa != null -> -1
                        pb != null -> 1
                        else -> compareNaturally(titleOf(a), titleOf(b))
                    }
                }
            )
        }
    }

    fun sortChecklistItems(
        items: List<ChecklistItem>,
        sortOption: ChecklistItemSortOption
    ): List<ChecklistItem> = sortItemsByOption(
        items = items,
        sortOption = sortOption,
        titleOf = { it.title },
        priceOf = { it.price },
        orderIndexOf = { it.orderIndex },
        createdAtOf = { it.createdAt }
    )

    fun sortSharedChecklistItems(
        items: List<SharedChecklistItem>,
        sortOption: ChecklistItemSortOption,
        hideItemName: Boolean = false
    ): List<SharedChecklistItem> = sortItemsByOption(
        items = items,
        sortOption = sortOption,
        titleOf = { it.displayTitle(hideItemName) },
        priceOf = { it.price },
        orderIndexOf = { it.orderIndex },
        createdAtOf = { it.createdAt }
    )
}

enum class ChecklistItemSortOption(val label: String) {
    NAME_ASC("Name A -> Z"),
    NAME_DESC("Name Z -> A"),
    NEWEST("Newest"),
    OLDEST("Oldest"),
    PRICE_LOW_HIGH("Price Low -> High"),
    PRICE_HIGH_LOW("Price High -> Low"),
    SAVED_ORDER("Saved Order")
}

