package com.example.data.model

import com.example.ui.components.LibraryPhotoEntry
import com.example.ui.components.UploadedPhotoLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategorySortHelperTest {

    @Test
    fun compareNaturally_zeroLeadingSortsBeforeOneAndNumericOrderPreserved() {
        val input = listOf(
            "10.BULK",
            "2.HIGH",
            "1.MED-1 RANGE",
            "0.LOW RANGE",
            "00.FIRST",
            "01.SECOND",
            "0.General Stock",
            "44B-TANA TAN",
            "44D-ZR",
            "48-AAINA"
        )
        val sorted = input.sortedWith { a, b -> CategorySortHelper.compareNaturally(a, b) }
        assertEquals(
            listOf(
                "0.General Stock",
                "0.LOW RANGE",
                "00.FIRST",
                "01.SECOND",
                "1.MED-1 RANGE",
                "2.HIGH",
                "10.BULK",
                "44B-TANA TAN",
                "44D-ZR",
                "48-AAINA"
            ),
            sorted
        )
    }

    @Test
    fun compareNaturally_matchesLegacyRegexSemanticsOnEdgeCases() {
        assertTrue(CategorySortHelper.compareNaturally("0", "1") < 0)
        assertTrue(CategorySortHelper.compareNaturally("09", "1") < 0)
        assertTrue(CategorySortHelper.compareNaturally("  abc 2  ", "ABC 10") < 0)
        assertEquals(0, CategorySortHelper.compareNaturally("  Item 04 ", "item 04"))
        assertTrue(CategorySortHelper.compareNaturally("A", "A1") < 0)
    }

    @Test
    fun contentHash_matchesTrimmedHeadAndTailHashesWithoutSubstrings() {
        val sample = "   ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789  "
        val clean = sample.trim()
        val expected = "${clean.length}_${clean.take(64).hashCode()}_${clean.takeLast(64).hashCode()}"
        assertEquals(expected, LibraryPhotoEntry.computeContentHash(sample))
        assertEquals("", LibraryPhotoEntry.computeContentHash("   "))
    }

    @Test
    fun countUniquePhotos_deduplicatesIdenticalBase64AcrossSources() {
        val b64a = "AAAABBBBCCCCDDDD11112222"
        val b64b = "EEEEFFFFGGGGHHHH33334444"
        val count = UploadedPhotoLibrary.countUniquePhotos(
            shopPhotos = listOf(AreaPhoto(id = "p1", title = "A", imageBase64 = b64a)),
            stockItems = listOf(ChecklistItem(id = "c1", title = "A copy", imageBase64 = " $b64a "), ChecklistItem(id = "c2", title = "B", imageBase64 = b64b)),
            sharedBoards = emptyList(),
            sharedBoardItemsByCode = emptyMap()
        )
        assertEquals(2, count)
    }
}
