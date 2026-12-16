package com.example.data.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DefaultSharedCategoryHelperTest {

    @Test
    fun addRenameRemoveMove_preserveOrderAndDeduplicateCaseInsensitively() {
        val initial = listOf("Suits", "Sarees")
        val added = DefaultSharedCategoryHelper.add(initial, "  Kurtis ")
        assertThat(added).containsExactly("Suits", "Sarees", "Kurtis").inOrder()

        // Duplicate differing only in case is ignored
        val deduped = DefaultSharedCategoryHelper.add(added, "suits")
        assertThat(deduped).containsExactly("Suits", "Sarees", "Kurtis").inOrder()

        val renamed = DefaultSharedCategoryHelper.rename(added, "Sarees", "Bridal Sarees")
        assertThat(renamed).containsExactly("Suits", "Bridal Sarees", "Kurtis").inOrder()

        val moved = DefaultSharedCategoryHelper.move(renamed, "Kurtis", -1)
        assertThat(moved).containsExactly("Suits", "Kurtis", "Bridal Sarees").inOrder()

        val removed = DefaultSharedCategoryHelper.remove(moved, "suits")
        assertThat(removed).containsExactly("Kurtis", "Bridal Sarees").inOrder()
    }

    @Test
    fun applyDefaultsToBoardCategories_replacesEmptyDefaultsAndKeepsNonEmptyCategories() {
        val currentBoard = listOf("Beverages", "Dairy & Cold", "Snacks", "Supplies")
        val categoriesWithItems = setOf("supplies") // only Supplies has items
        val customDefaults = listOf("Low Range", "Medium Range", "High Range")

        val merged = DefaultSharedCategoryHelper.applyDefaultsToBoardCategories(
            currentBoardCategories = currentBoard,
            categoriesWithItemsLower = categoriesWithItems,
            newDefaults = customDefaults,
            replaceEmptyCategories = true
        )

        assertThat(merged).containsExactly("Low Range", "Medium Range", "High Range", "Supplies").inOrder()
    }
}
