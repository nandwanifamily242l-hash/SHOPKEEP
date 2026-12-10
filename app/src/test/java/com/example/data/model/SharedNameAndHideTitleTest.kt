package com.example.data.model

import com.example.ui.components.HtmlChecklistItem
import com.example.ui.components.ShareUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedNameAndHideTitleTest {

    @Test
    fun sharedChecklist_defaultsHideItemNameTrue() {
        val board = SharedChecklist(shareCode = "SHOP123", title = "Public Board")
        assertTrue(board.hideItemName)
    }

    @Test
    fun sharedChecklistItem_displayTitle_hidesPrivateNameWhenEnabled() {
        val withSharedPhoto = SharedChecklistItem(
            id = "1",
            title = "PRIVATE-SUPPLIER-CODE-44B",
            sharedName = "Festive Silk Saree",
            imageBase64 = "abc123"
        )
        assertEquals("Festive Silk Saree", withSharedPhoto.displayTitle(hideItemName = true))
        assertEquals("PRIVATE-SUPPLIER-CODE-44B", withSharedPhoto.displayTitle(hideItemName = false))

        val withoutSharedPhoto = SharedChecklistItem(
            id = "2",
            title = "PRIVATE-SUPPLIER-CODE-99X",
            sharedName = "",
            imageBase64 = "abc123"
        )
        assertEquals("Photo Note", withoutSharedPhoto.displayTitle(hideItemName = true))

        val withoutSharedText = SharedChecklistItem(
            id = "3",
            title = "PRIVATE-TEXT-ITEM",
            sharedName = "",
            imageBase64 = ""
        )
        assertEquals("Stock Item", withoutSharedText.displayTitle(hideItemName = true))
    }

    @Test
    fun sortSharedChecklistItems_respectsHideItemNameFlag() {
        val items = listOf(
            SharedChecklistItem(id = "a", title = "Z-Private", sharedName = "A-Shared"),
            SharedChecklistItem(id = "b", title = "A-Private", sharedName = "Z-Shared")
        )
        val sortedHidden = CategorySortHelper.sortSharedChecklistItems(
            items = items,
            sortOption = ChecklistItemSortOption.NAME_ASC,
            hideItemName = true
        )
        assertEquals(listOf("a", "b"), sortedHidden.map { it.id })

        val sortedVisible = CategorySortHelper.sortSharedChecklistItems(
            items = items,
            sortOption = ChecklistItemSortOption.NAME_ASC,
            hideItemName = false
        )
        assertEquals(listOf("b", "a"), sortedVisible.map { it.id })
    }

    @Test
    fun buildChecklistHtml_includesSharedNameAndHideFlag() {
        val html = ShareUtils.buildChecklistHtml(
            title = "Shop Board",
            sections = listOf(
                "Sarees" to listOf(
                    HtmlChecklistItem(
                        title = "Public Design 101",
                        sharedName = "Public Design 101",
                        hideNameInExport = true,
                        imageBase64 = "aGVsbG8="
                    )
                )
            )
        )
        assertTrue(html.contains("data-shared-name=\"Public Design 101\""))
        assertTrue(html.contains("data-hide-name=\"1\""))
        assertTrue(html.contains("Public Design 101"))
    }
}
