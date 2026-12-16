package com.example.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InventorySheetCalculatorTest {

    @Test
    fun parseNumericAmount_and_parseQuantityInt_handleShopFormats() {
        assertEquals(500.0, InventorySheetCalculator.parseNumericAmount("Rs. 500")!!, 0.001)
        assertEquals(1250.5, InventorySheetCalculator.parseNumericAmount("₹1,250.50 / pc")!!, 0.001)
        assertNull(InventorySheetCalculator.parseNumericAmount(""))
        assertNull(InventorySheetCalculator.parseNumericAmount("N/A"))

        assertEquals(12, InventorySheetCalculator.parseQuantityInt("12 pcs"))
        assertEquals(24, InventorySheetCalculator.parseQuantityInt("Qty: 24"))
        assertEquals(0, InventorySheetCalculator.parseQuantityInt("0"))
        assertNull(InventorySheetCalculator.parseQuantityInt("-"))
    }

    @Test
    fun buildInventorySheetRows_computesProfitSoldValuationAndHealth() {
        val checklist = listOf(
            ChecklistItem(
                id = "c1",
                title = "Banarasi Silk Saree",
                partyName = "Kashi Looms",
                purchase = "1000",
                price = "1500",
                quantity = "10 pcs",
                piecesLeft = "2",
                category = "Sarees"
            ),
            ChecklistItem(
                id = "c_del",
                title = "Deleted Item",
                isDeleted = true
            )
        )
        val bills = listOf(
            ShopBill(id = "b1", title = "Lot 12", partyName = "Surat Mills", category = "Suits", billNumber = "104")
        )
        val billArticles = mapOf(
            "b1" to listOf(
                BillArticlePhoto(
                    id = "a1",
                    billId = "b1",
                    title = "Cotton Suit Set",
                    purchase = "400",
                    price = "600",
                    quantity = "5",
                    piecesLeft = "0",
                    isBillPage = false
                ),
                BillArticlePhoto(
                    id = "a_page",
                    billId = "b1",
                    title = "Bill Page 1",
                    isBillPage = true
                )
            )
        )

        val rows = InventorySheetCalculator.buildInventorySheetRows(
            checklistItems = checklist,
            bills = bills,
            billArticlesByBillId = billArticles,
            sharedBoards = emptyList(),
            sharedBoardItemsCache = emptyMap(),
            activeSharedCode = null,
            activeSharedItems = emptyList(),
            photos = emptyList(),
            lowStockThreshold = 3
        )

        assertEquals(2, rows.size)

        val saree = rows.first { it.itemId == "c1" }
        assertEquals(500.0, saree.profitPerUnit!!, 0.001)
        assertEquals(50.0, saree.profitPercent!!, 0.001)
        assertEquals(10, saree.piecesBought)
        assertEquals(2, saree.piecesLeft)
        assertEquals(8, saree.piecesSold)
        assertEquals(2000.0, saree.stockValueAtCost!!, 0.001)
        assertEquals(3000.0, saree.stockValueAtSell!!, 0.001)
        assertEquals(1000.0, saree.expectedProfitOnLeft!!, 0.001)
        assertEquals(StockHealth.LOW_STOCK, saree.stockHealth)

        val suit = rows.first { it.itemId == "a1" }
        assertEquals("Surat Mills", suit.partyName)
        assertEquals("Suits", suit.category)
        assertEquals(5, suit.piecesSold)
        assertEquals(StockHealth.OUT_OF_STOCK, suit.stockHealth)

        val summary = InventorySheetCalculator.computeInventorySummary(rows)
        assertEquals(2, summary.totalItems)
        assertEquals(15, summary.totalPiecesBought)
        assertEquals(2, summary.totalPiecesLeft)
        assertEquals(13, summary.totalPiecesSold)
        assertEquals(2000.0, summary.totalStockValueAtCost, 0.001)
        assertEquals(3000.0, summary.totalStockValueAtSell, 0.001)
        assertEquals(1000.0, summary.totalExpectedProfitLeft, 0.001)
        assertEquals(1, summary.lowStockCount)
        assertEquals(1, summary.outOfStockCount)
    }

    @Test
    fun sortInventoryRows_naturalAsc_and_csvEscaping_workCorrectly() {
        val rows = InventorySheetCalculator.buildInventorySheetRows(
            checklistItems = listOf(
                ChecklistItem(id = "10", title = "Item 10, Blue", purchase = "100", price = "150", quantity = "4", piecesLeft = "4"),
                ChecklistItem(id = "2", title = "Item 2 \"Special\"", purchase = "200", price = "250", quantity = "6", piecesLeft = "1")
            ),
            bills = emptyList(),
            billArticlesByBillId = emptyMap(),
            sharedBoards = emptyList(),
            sharedBoardItemsCache = emptyMap(),
            activeSharedCode = null,
            activeSharedItems = emptyList(),
            photos = emptyList(),
            lowStockThreshold = 2
        )

        val sortedName = InventorySheetCalculator.sortInventoryRows(rows, InventorySortColumn.NAME_ASC)
        assertEquals(listOf("2", "10"), sortedName.map { it.itemId })

        val sortedLeft = InventorySheetCalculator.sortInventoryRows(rows, InventorySortColumn.LEFT_ASC)
        assertEquals(listOf("2", "10"), sortedLeft.map { it.itemId })

        val summary = InventorySheetCalculator.computeInventorySummary(sortedName)
        val csv = InventorySheetCalculator.buildInventoryCsv(sortedName, summary)
        assertTrue(csv.contains("\"Item 2 \"\"Special\"\"\""))
        assertTrue(csv.contains("\"Item 10, Blue\""))
        assertTrue(csv.contains("TOTAL (2 items)"))
    }
}
