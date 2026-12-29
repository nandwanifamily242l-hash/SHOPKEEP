package com.example.widget

import com.example.data.model.HouseholdTask
import com.example.data.model.SharedChecklistItem
import com.example.data.model.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveBoardWidgetStoreTest {

    private fun sampleBoard(): WidgetBoardSnapshot = WidgetBoardSnapshot(
        shareCode = "ABC123",
        title = "Main Showroom",
        hideItemName = false,
        declaredCategories = listOf("2.SUITS", "1.SAREES", "9.EMPTY"),
        items = listOf(
            WidgetItemSnapshot("i1", "10-Silk", "1.SAREES", "₹1200", 10L, "i1.jpg"),
            WidgetItemSnapshot("i2", "2-Cotton", "1.SAREES", "5 pcs", 20L, "i2.jpg"),
            WidgetItemSnapshot("i3", "5-Banarasi", "1.SAREES", "", 30L, "i3.jpg"),
            WidgetItemSnapshot("i4", "1-Anarkali", "2.SUITS", "₹950", 40L, "i4.jpg"),
            WidgetItemSnapshot("i5", "0-Dupatta", "0.LOW", "", 50L, "i5.jpg")
        ),
        updatedAt = 100L
    )

    @Test
    fun buildCategorySummaries_ordersNonEmptyNaturallyBeforeEmpty() {
        val summaries = LiveBoardWidgetStore.buildCategorySummaries(sampleBoard())
        assertEquals(
            listOf("0.LOW", "1.SAREES", "2.SUITS", "9.EMPTY"),
            summaries.map { it.name }
        )
        assertEquals(listOf(1, 3, 1, 0), summaries.map { it.count })
    }

    @Test
    fun buildWidgetRows_allCategories_groupsWithHeadersAndPairs() {
        val rows = LiveBoardWidgetStore.buildWidgetRows(sampleBoard(), WIDGET_ALL_CATEGORIES)
        // Expected: [Header(0.LOW, 1), Pair(i5, null), Header(1.SAREES, 3), Pair(i2, i3), Pair(i1, null), Header(2.SUITS, 1), Pair(i4, null)]
        assertEquals(7, rows.size)
        assertEquals(WidgetListRow.CategoryHeader("0.LOW", 1), rows[0])
        val lowPair = rows[1] as WidgetListRow.PhotoPair
        assertEquals("i5", lowPair.left.id)
        assertNull(lowPair.right)

        assertEquals(WidgetListRow.CategoryHeader("1.SAREES", 3), rows[2])
        val sareePair1 = rows[3] as WidgetListRow.PhotoPair
        assertEquals("i2", sareePair1.left.id) // "2-Cotton" sorts naturally before "5-Banarasi" and "10-Silk"
        assertEquals("i3", sareePair1.right?.id)
        val sareePair2 = rows[4] as WidgetListRow.PhotoPair
        assertEquals("i1", sareePair2.left.id)
        assertNull(sareePair2.right)
    }

    @Test
    fun buildWidgetRows_specificCategory_filtersWithoutHeaders() {
        val rows = LiveBoardWidgetStore.buildWidgetRows(sampleBoard(), "1.SAREES")
        assertEquals(2, rows.size)
        assertTrue(rows.all { it is WidgetListRow.PhotoPair })
        val first = rows[0] as WidgetListRow.PhotoPair
        assertEquals("i2", first.left.id)
        assertEquals("i3", first.right?.id)
    }

    @Test
    fun resolveAdjacentIndex_wrapsBothDirections() {
        assertEquals(2, LiveBoardWidgetStore.resolveAdjacentIndex(0, 3, -1))
        assertEquals(0, LiveBoardWidgetStore.resolveAdjacentIndex(2, 3, 1))
        assertEquals(1, LiveBoardWidgetStore.resolveAdjacentIndex(0, 3, 1))
        assertEquals(0, LiveBoardWidgetStore.resolveAdjacentIndex(0, 0, 1))
    }

    @Test
    fun buildItemBadge_prefersPiecesThenPriceThenExtraPhotoCount() {
        assertEquals(
            "4 pcs",
            LiveBoardWidgetStore.buildItemBadge(SharedChecklistItem(piecesLeft = "4", price = "500"))
        )
        assertEquals(
            "₹750",
            LiveBoardWidgetStore.buildItemBadge(SharedChecklistItem(price = "750"))
        )
        assertEquals(
            "₹750",
            LiveBoardWidgetStore.buildItemBadge(SharedChecklistItem(price = "₹750"))
        )
        assertEquals(
            "+2",
            LiveBoardWidgetStore.buildItemBadge(
                SharedChecklistItem(imageBase64 = "a", extraImagesBase64 = listOf("b", "c"))
            )
        )
        assertEquals("", LiveBoardWidgetStore.buildItemBadge(SharedChecklistItem(imageBase64 = "a")))
    }

    @Test
    fun sortNotesForWidget_ordersPinnedThenIncompleteThenNewest() {
        val notes = listOf(
            WidgetNoteSnapshot("n1", "Old Active", "", isPinned = false, isCompleted = false, updatedAt = 10L),
            WidgetNoteSnapshot("n2", "New Completed", "", isPinned = false, isCompleted = true, updatedAt = 90L),
            WidgetNoteSnapshot("n3", "New Active", "", isPinned = false, isCompleted = false, updatedAt = 50L),
            WidgetNoteSnapshot("n4", "Pinned Completed", "", isPinned = true, isCompleted = true, updatedAt = 30L),
            WidgetNoteSnapshot("n5", "Pinned Active", "", isPinned = true, isCompleted = false, updatedAt = 20L)
        )
        assertEquals(
            listOf("n5", "n4", "n3", "n1", "n2"),
            LiveBoardWidgetStore.sortNotesForWidget(notes).map { it.id }
        )
    }

    @Test
    fun fromHouseholdTask_derivesTitlePinAndLatestTimestamp() {
        val pinned = HouseholdTask(
            id = "t1",
            title = "",
            description = "Call silk vendor\nAsk for samples",
            priority = TaskPriority.URGENT_IMPORTANT.name,
            isCompleted = false,
            createdAt = 100L,
            updatedAt = 250L
        )
        val snap = LiveBoardWidgetStore.fromHouseholdTask(pinned)
        assertEquals("t1", snap.id)
        assertEquals("Call silk vendor", snap.title)
        assertTrue(snap.isPinned)
        assertEquals(250L, snap.updatedAt)
        assertEquals("Call silk vendor Ask for samples", LiveBoardWidgetStore.formatNoteSnippet(snap))
    }

    @Test
    fun formatNoteCounter_handlesEmptyAndOutOfRangeIndexes() {
        assertEquals("", LiveBoardWidgetStore.formatNoteCounter(0, 0))
        assertEquals("1/4", LiveBoardWidgetStore.formatNoteCounter(-2, 4))
        assertEquals("3/4", LiveBoardWidgetStore.formatNoteCounter(2, 4))
        assertEquals("4/4", LiveBoardWidgetStore.formatNoteCounter(99, 4))
    }

    @Test
    fun buildNoteStripItems_placesAddButtonAfterActiveAndBeforeCompleted() {
        val notes = listOf(
            WidgetNoteSnapshot("done1", "Old Done", "", isPinned = false, isCompleted = true, updatedAt = 90L),
            WidgetNoteSnapshot("act1", "Active Note", "", isPinned = false, isCompleted = false, updatedAt = 50L),
            WidgetNoteSnapshot("pin1", "Pinned Note", "", isPinned = true, isCompleted = false, updatedAt = 10L),
            WidgetNoteSnapshot("donePin", "Pinned Done", "", isPinned = true, isCompleted = true, updatedAt = 20L)
        )
        val items = LiveBoardWidgetStore.buildNoteStripItems(notes)
        val labels = items.map { item ->
            when (item) {
                is LiveBoardWidgetStore.WidgetNoteStripItem.NoteCard -> item.note.id
                is LiveBoardWidgetStore.WidgetNoteStripItem.AddButton -> "+"
            }
        }
        assertEquals(listOf("pin1", "act1", "+", "donePin", "done1"), labels)
    }

    @Test
    fun visibleNoteSlotCount_adaptsAcrossPhoneAndWideLayouts() {
        assertEquals(3, LiveBoardWidgetStore.visibleNoteSlotCount(280))
        assertEquals(4, LiveBoardWidgetStore.visibleNoteSlotCount(360))
        assertEquals(5, LiveBoardWidgetStore.visibleNoteSlotCount(500))
    }

    @Test
    fun resolveNoteRowOffset_pagesClampsAndWrapsCleanly() {
        // 11 items, 4 visible => maxOffset = 7
        assertEquals(4, LiveBoardWidgetStore.resolveNoteRowOffset(0, 1, 11, 4))
        assertEquals(7, LiveBoardWidgetStore.resolveNoteRowOffset(4, 1, 11, 4))
        assertEquals(0, LiveBoardWidgetStore.resolveNoteRowOffset(7, 1, 11, 4))
        assertEquals(7, LiveBoardWidgetStore.resolveNoteRowOffset(0, -1, 11, 4))
        assertEquals(3, LiveBoardWidgetStore.resolveNoteRowOffset(7, -1, 11, 4))
        assertEquals(0, LiveBoardWidgetStore.resolveNoteRowOffset(2, 1, 3, 4))
    }

    @Test
    fun formatNoteSubtitle_usesSnippetOrFallbackLabel() {
        assertEquals(
            "CALL TODAY",
            LiveBoardWidgetStore.formatNoteSubtitle(
                WidgetNoteSnapshot("a", "Vendor", "call today", isPinned = false, isCompleted = false, updatedAt = 1L)
            )
        )
        assertEquals(
            "PINNED",
            LiveBoardWidgetStore.formatNoteSubtitle(
                WidgetNoteSnapshot("b", "Urgent", "", isPinned = true, isCompleted = false, updatedAt = 1L)
            )
        )
        assertEquals(
            "DONE",
            LiveBoardWidgetStore.formatNoteSubtitle(
                WidgetNoteSnapshot("c", "Old", "", isPinned = true, isCompleted = true, updatedAt = 1L)
            )
        )
        assertEquals(
            "SHOP NOTE",
            LiveBoardWidgetStore.formatNoteSubtitle(
                WidgetNoteSnapshot("d", "Same", "same", isPinned = false, isCompleted = false, updatedAt = 1L)
            )
        )
    }
}
