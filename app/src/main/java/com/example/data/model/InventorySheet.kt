package com.example.data.model

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class InventorySource(val label: String, val shortLabel: String) {
    CHECKLIST("Stock Checklist", "Checklist"),
    BILL_ARTICLE("Bills", "Bill"),
    SHARED_BOARD("Shared Boards", "Board"),
    PHOTO("Shop Photos", "Photo")
}

enum class StockHealth(val label: String) {
    OUT_OF_STOCK("Out of Stock"),
    LOW_STOCK("Low Stock"),
    IN_STOCK("In Stock"),
    UNTRACKED("Untracked")
}

enum class InventoryQuickFilter(val label: String) {
    ALL("All Items"),
    LOW_OR_OUT("Low / Out"),
    OUT_OF_STOCK("Out of Stock"),
    IN_STOCK("In Stock"),
    PRICED_ONLY("Has Price/Cost"),
    UNTRACKED("No Stock Count")
}

enum class InventorySortColumn(val label: String) {
    NAME_ASC("Name (A -> Z)"),
    NAME_DESC("Name (Z -> A)"),
    COST_ASC("Cost Price Low -> High"),
    COST_DESC("Cost Price High -> Low"),
    SELL_ASC("Selling Price Low -> High"),
    SELL_DESC("Selling Price High -> Low"),
    PROFIT_PCT_DESC("Profit % High -> Low"),
    PROFIT_PCT_ASC("Profit % Low -> High"),
    PROFIT_RS_DESC("Profit / Pc High -> Low"),
    BOUGHT_DESC("Pieces Bought High -> Low"),
    LEFT_ASC("Pieces Left Low -> High"),
    LEFT_DESC("Pieces Left High -> Low"),
    SOLD_DESC("Pieces Sold High -> Low"),
    VALUE_COST_DESC("Stock Value (Cost) High -> Low"),
    VALUE_SELL_DESC("Stock Value (Sell) High -> Low"),
    UPDATED_DESC("Recently Updated")
}

data class InventorySheetRow(
    val rowKey: String,
    val source: InventorySource,
    val itemId: String,
    val containerId: String,
    val sourceContextName: String,
    val title: String,
    val sharedName: String,
    val category: String,
    val partyName: String,
    val tags: String,
    val notes: String,
    val thumbnailBase64: String,
    val costRaw: String,
    val costPrice: Double?,
    val sellingRaw: String,
    val sellingPrice: Double?,
    val explicitProfitRaw: String,
    val profitPerUnit: Double?,
    val profitPercent: Double?,
    val boughtRaw: String,
    val piecesBought: Int?,
    val leftRaw: String,
    val piecesLeft: Int?,
    val piecesSold: Int?,
    val sellThroughPercent: Double?,
    val totalInvestedCost: Double?,
    val stockValueAtCost: Double?,
    val stockValueAtSell: Double?,
    val expectedProfitOnLeft: Double?,
    val lowStockThreshold: Int,
    val stockHealth: StockHealth,
    val lastStockDate: String,
    val piecesLeftHistory: List<PiecesLeftEntry>,
    val isChecked: Boolean,
    val createdAt: Long,
    val updatedAt: Long
) {
    val displayTitle: String
        get() = title.trim().ifBlank { sharedName.trim() }.ifBlank { "Untitled Item" }
}

data class InventorySheetSummary(
    val totalItems: Int = 0,
    val itemsWithCost: Int = 0,
    val itemsWithSell: Int = 0,
    val totalPiecesBought: Int = 0,
    val totalPiecesLeft: Int = 0,
    val totalPiecesSold: Int = 0,
    val totalInvestedCost: Double = 0.0,
    val totalStockValueAtCost: Double = 0.0,
    val totalStockValueAtSell: Double = 0.0,
    val totalExpectedProfitLeft: Double = 0.0,
    val weightedMarginPercent: Double? = null,
    val averageItemMarginPercent: Double? = null,
    val inStockCount: Int = 0,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0,
    val untrackedCount: Int = 0
)

object InventorySheetCalculator {
    private val numericRegex = Regex("-?\\d+(?:\\.\\d+)?")

    fun parseNumericAmount(raw: String): Double? {
        val cleaned = raw.replace(",", "").trim()
        if (cleaned.isEmpty()) return null
        val value = numericRegex.find(cleaned)?.value?.toDoubleOrNull() ?: return null
        return value.takeIf { it.isFinite() }
    }

    fun parseQuantityInt(raw: String): Int? {
        val cleaned = raw.replace(",", "").trim()
        if (cleaned.isEmpty()) return null
        val match = numericRegex.find(cleaned)?.value ?: return null
        val asDouble = match.toDoubleOrNull() ?: return null
        if (!asDouble.isFinite()) return null
        return asDouble.roundToInt().coerceAtLeast(0)
    }

    fun computeStockHealth(piecesLeft: Int?, lowStockThreshold: Int): StockHealth {
        val threshold = lowStockThreshold.coerceAtLeast(1)
        return when {
            piecesLeft == null -> StockHealth.UNTRACKED
            piecesLeft <= 0 -> StockHealth.OUT_OF_STOCK
            piecesLeft <= threshold -> StockHealth.LOW_STOCK
            else -> StockHealth.IN_STOCK
        }
    }

    fun formatCurrencyInr(amount: Double?): String {
        if (amount == null || !amount.isFinite()) return "—"
        val absVal = kotlin.math.abs(amount)
        val sign = if (amount < 0) "-" else ""
        val symbols = DecimalFormatSymbols(Locale.US)
        val formatted = if (absVal % 1.0 == 0.0 || kotlin.math.abs(absVal - absVal.roundToLong()) < 0.005) {
            DecimalFormat("#,##0", symbols).format(absVal.roundToLong())
        } else {
            DecimalFormat("#,##0.##", symbols).format(absVal)
        }
        return "${sign}₹$formatted"
    }

    fun formatPercent(pct: Double?): String {
        if (pct == null || !pct.isFinite()) return "—"
        val rounded = (pct * 10.0).roundToLong() / 10.0
        return if (rounded % 1.0 == 0.0) {
            "${rounded.toLong()}%"
        } else {
            String.format(Locale.US, "%.1f%%", rounded)
        }
    }

    fun formatUpdatedDate(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return SimpleDateFormat("dd MMM yy", Locale.getDefault()).format(Date(timestampMs))
    }

    fun buildInventorySheetRows(
        checklistItems: List<ChecklistItem>,
        bills: List<ShopBill>,
        billArticlesByBillId: Map<String, List<BillArticlePhoto>>,
        sharedBoards: List<SharedChecklist>,
        sharedBoardItemsCache: Map<String, List<SharedChecklistItem>>,
        activeSharedCode: String?,
        activeSharedItems: List<SharedChecklistItem>,
        photos: List<AreaPhoto>,
        lowStockThreshold: Int = 3
    ): List<InventorySheetRow> {
        val rows = mutableListOf<InventorySheetRow>()
        val billById = bills.associateBy { it.id }
        val boardByCode = sharedBoards.associateBy { it.shareCode.trim().uppercase() }

        // 1. Personal Stock Checklist items
        checklistItems
            .asSequence()
            .filter { !it.isDeleted }
            .forEach { item ->
                val history = resolvePiecesLeftHistory(
                    item.piecesLeftHistory,
                    item.piecesLeft,
                    item.piecesLeftDate
                )
                val (snapLeft, snapDate) = latestPiecesSnapshot(
                    history,
                    item.piecesLeft,
                    item.piecesLeftDate
                )
                rows += createRow(
                    rowKey = "${InventorySource.CHECKLIST.name}::${item.id}",
                    source = InventorySource.CHECKLIST,
                    itemId = item.id,
                    containerId = "",
                    sourceContextName = "Stock Checklist",
                    title = item.title,
                    sharedName = item.sharedName,
                    category = item.category.ifBlank { "General Stock" },
                    partyName = item.partyName,
                    tags = item.tags,
                    notes = item.notes,
                    thumbnailBase64 = item.imageBase64,
                    costRaw = item.purchase,
                    sellingRaw = item.price,
                    explicitProfitRaw = "",
                    boughtRaw = item.quantity,
                    leftRaw = snapLeft,
                    lastStockDate = snapDate,
                    piecesLeftHistory = history,
                    isChecked = item.isChecked,
                    lowStockThreshold = lowStockThreshold,
                    createdAt = item.createdAt,
                    updatedAt = item.updatedAt
                )
            }

        // 2. Bill Articles (excluding pure bill-page scans without inventory numbers)
        billArticlesByBillId.forEach { (billId, articles) ->
            val parentBill = billById[billId]
            val billLabel = parentBill?.let { b ->
                val num = b.billNumber.trim().takeIf { it.isNotEmpty() }?.let { " #$it" }.orEmpty()
                "${b.title.ifBlank { "Bill" }}$num"
            } ?: "Bill"
            articles.forEach { art ->
                val hasInventoryData = art.price.isNotBlank() ||
                    art.purchase.isNotBlank() ||
                    art.quantity.isNotBlank() ||
                    art.piecesLeft.isNotBlank()
                if (art.isBillPage && !hasInventoryData) return@forEach

                val history = resolvePiecesLeftHistory(
                    art.piecesLeftHistory,
                    art.piecesLeft,
                    art.piecesLeftDate
                )
                val (snapLeft, snapDate) = latestPiecesSnapshot(
                    history,
                    art.piecesLeft,
                    art.piecesLeftDate
                )
                val resolvedCategory = art.category.ifBlank { parentBill?.category.orEmpty() }
                    .ifBlank { "Bills" }
                val resolvedParty = art.partyName.ifBlank { parentBill?.partyName.orEmpty() }
                rows += createRow(
                    rowKey = "${InventorySource.BILL_ARTICLE.name}:$billId:${art.id}",
                    source = InventorySource.BILL_ARTICLE,
                    itemId = art.id,
                    containerId = billId,
                    sourceContextName = billLabel,
                    title = art.title,
                    sharedName = "",
                    category = resolvedCategory,
                    partyName = resolvedParty,
                    tags = art.tags,
                    notes = art.notes,
                    thumbnailBase64 = art.imageBase64,
                    costRaw = art.purchase,
                    sellingRaw = art.price,
                    explicitProfitRaw = art.profitPercentage,
                    boughtRaw = art.quantity,
                    leftRaw = snapLeft,
                    lastStockDate = snapDate,
                    piecesLeftHistory = history,
                    isChecked = false,
                    lowStockThreshold = lowStockThreshold,
                    createdAt = art.createdAt,
                    updatedAt = art.updatedAt
                )
            }
        }

        // 3. Shared Boards (merge active + cached per normalized shareCode)
        val mergedBoards = linkedMapOf<String, List<SharedChecklistItem>>()
        sharedBoardItemsCache.forEach { (rawCode, items) ->
            val code = rawCode.trim().uppercase()
            if (code.isNotEmpty()) mergedBoards[code] = items
        }
        val cleanActiveCode = activeSharedCode?.trim()?.uppercase().orEmpty()
        if (cleanActiveCode.isNotEmpty()) {
            mergedBoards[cleanActiveCode] = activeSharedItems
        }
        mergedBoards.forEach { (code, items) ->
            val boardTitle = boardByCode[code]?.title?.takeIf { it.isNotBlank() } ?: "Board $code"
            items.forEach { item ->
                val history = resolvePiecesLeftHistory(
                    item.piecesLeftHistory,
                    item.piecesLeft,
                    item.piecesLeftDate
                )
                val (snapLeft, snapDate) = latestPiecesSnapshot(
                    history,
                    item.piecesLeft,
                    item.piecesLeftDate
                )
                rows += createRow(
                    rowKey = "${InventorySource.SHARED_BOARD.name}:$code:${item.id}",
                    source = InventorySource.SHARED_BOARD,
                    itemId = item.id,
                    containerId = code,
                    sourceContextName = boardTitle,
                    title = item.title.ifBlank { item.sharedName },
                    sharedName = item.sharedName,
                    category = item.category.ifBlank { "Supplies" },
                    partyName = item.partyName,
                    tags = item.tags,
                    notes = item.notes,
                    thumbnailBase64 = item.imageBase64,
                    costRaw = item.purchase,
                    sellingRaw = item.price,
                    explicitProfitRaw = "",
                    boughtRaw = item.quantity,
                    leftRaw = snapLeft,
                    lastStockDate = snapDate,
                    piecesLeftHistory = history,
                    isChecked = item.isChecked,
                    lowStockThreshold = lowStockThreshold,
                    createdAt = item.createdAt,
                    updatedAt = item.updatedAt
                )
            }
        }

        // 4. Shop Photos
        photos.forEach { photo ->
            val history = resolvePiecesLeftHistory(
                photo.piecesLeftHistory,
                photo.piecesLeft,
                photo.piecesLeftDate
            )
            val (snapLeft, snapDate) = latestPiecesSnapshot(
                history,
                photo.piecesLeft,
                photo.piecesLeftDate
            )
            rows += createRow(
                rowKey = "${InventorySource.PHOTO.name}::${photo.id}",
                source = InventorySource.PHOTO,
                itemId = photo.id,
                containerId = "",
                sourceContextName = "Shop Photos",
                title = photo.title,
                sharedName = photo.sharedName,
                category = photo.category.ifBlank { "Display Shelves" },
                partyName = photo.partyName,
                tags = photo.tags,
                notes = photo.notes,
                thumbnailBase64 = photo.imageBase64,
                costRaw = photo.purchase,
                sellingRaw = photo.price,
                explicitProfitRaw = "",
                boughtRaw = "",
                leftRaw = snapLeft,
                lastStockDate = snapDate,
                piecesLeftHistory = history,
                isChecked = false,
                lowStockThreshold = lowStockThreshold,
                createdAt = photo.createdAt,
                updatedAt = photo.updatedAt
            )
        }

        return rows
    }

    private fun createRow(
        rowKey: String,
        source: InventorySource,
        itemId: String,
        containerId: String,
        sourceContextName: String,
        title: String,
        sharedName: String,
        category: String,
        partyName: String,
        tags: String,
        notes: String,
        thumbnailBase64: String,
        costRaw: String,
        sellingRaw: String,
        explicitProfitRaw: String,
        boughtRaw: String,
        leftRaw: String,
        lastStockDate: String,
        piecesLeftHistory: List<PiecesLeftEntry>,
        isChecked: Boolean,
        lowStockThreshold: Int,
        createdAt: Long,
        updatedAt: Long
    ): InventorySheetRow {
        val cost = parseNumericAmount(costRaw)
        val sell = parseNumericAmount(sellingRaw)
        val profitUnit = if (cost != null && sell != null) sell - cost else null
        val computedPct = if (cost != null && sell != null && cost > 0.0) {
            ((sell - cost) / cost) * 100.0
        } else {
            parseNumericAmount(explicitProfitRaw)
        }
        val bought = parseQuantityInt(boughtRaw)
        val left = parseQuantityInt(leftRaw)
        val sold = if (bought != null && left != null) (bought - left).coerceAtLeast(0) else null
        val sellThrough = if (bought != null && bought > 0 && sold != null) {
            (sold.toDouble() / bought.toDouble()) * 100.0
        } else {
            null
        }
        val effectiveLeftForValuation = left ?: bought
        val invested = if (cost != null && bought != null) cost * bought else null
        val stockCostVal = if (cost != null && effectiveLeftForValuation != null) {
            cost * effectiveLeftForValuation
        } else {
            null
        }
        val stockSellVal = if (sell != null && effectiveLeftForValuation != null) {
            sell * effectiveLeftForValuation
        } else {
            null
        }
        val expectedProfitLeft = if (profitUnit != null && effectiveLeftForValuation != null) {
            profitUnit * effectiveLeftForValuation
        } else {
            null
        }

        return InventorySheetRow(
            rowKey = rowKey,
            source = source,
            itemId = itemId,
            containerId = containerId,
            sourceContextName = sourceContextName,
            title = title.trim(),
            sharedName = sharedName.trim(),
            category = category.trim(),
            partyName = partyName.trim(),
            tags = tags.trim(),
            notes = notes.trim(),
            thumbnailBase64 = thumbnailBase64,
            costRaw = costRaw.trim(),
            costPrice = cost,
            sellingRaw = sellingRaw.trim(),
            sellingPrice = sell,
            explicitProfitRaw = explicitProfitRaw.trim(),
            profitPerUnit = profitUnit,
            profitPercent = computedPct,
            boughtRaw = boughtRaw.trim(),
            piecesBought = bought,
            leftRaw = leftRaw.trim(),
            piecesLeft = left,
            piecesSold = sold,
            sellThroughPercent = sellThrough,
            totalInvestedCost = invested,
            stockValueAtCost = stockCostVal,
            stockValueAtSell = stockSellVal,
            expectedProfitOnLeft = expectedProfitLeft,
            lowStockThreshold = lowStockThreshold.coerceAtLeast(1),
            stockHealth = computeStockHealth(left, lowStockThreshold),
            lastStockDate = lastStockDate.trim(),
            piecesLeftHistory = piecesLeftHistory,
            isChecked = isChecked,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    fun computeInventorySummary(rows: List<InventorySheetRow>): InventorySheetSummary {
        var itemsWithCost = 0
        var itemsWithSell = 0
        var totalBought = 0
        var totalLeft = 0
        var totalSold = 0
        var totalInvested = 0.0
        var totalCostVal = 0.0
        var totalSellVal = 0.0
        var totalProfitLeft = 0.0
        var inStock = 0
        var lowStock = 0
        var outOfStock = 0
        var untracked = 0
        val itemMargins = mutableListOf<Double>()

        rows.forEach { row ->
            if (row.costPrice != null) itemsWithCost++
            if (row.sellingPrice != null) itemsWithSell++
            if (row.piecesBought != null) totalBought += row.piecesBought
            if (row.piecesLeft != null) totalLeft += row.piecesLeft
            if (row.piecesSold != null) totalSold += row.piecesSold
            if (row.totalInvestedCost != null) totalInvested += row.totalInvestedCost
            if (row.stockValueAtCost != null) totalCostVal += row.stockValueAtCost
            if (row.stockValueAtSell != null) totalSellVal += row.stockValueAtSell
            if (row.expectedProfitOnLeft != null) totalProfitLeft += row.expectedProfitOnLeft
            if (row.profitPercent != null) itemMargins += row.profitPercent
            when (row.stockHealth) {
                StockHealth.IN_STOCK -> inStock++
                StockHealth.LOW_STOCK -> lowStock++
                StockHealth.OUT_OF_STOCK -> outOfStock++
                StockHealth.UNTRACKED -> untracked++
            }
        }

        val weightedMargin = if (totalCostVal > 0.0 && totalSellVal > 0.0) {
            ((totalSellVal - totalCostVal) / totalCostVal) * 100.0
        } else {
            null
        }
        val avgMargin = if (itemMargins.isNotEmpty()) itemMargins.average() else null

        return InventorySheetSummary(
            totalItems = rows.size,
            itemsWithCost = itemsWithCost,
            itemsWithSell = itemsWithSell,
            totalPiecesBought = totalBought,
            totalPiecesLeft = totalLeft,
            totalPiecesSold = totalSold,
            totalInvestedCost = totalInvested,
            totalStockValueAtCost = totalCostVal,
            totalStockValueAtSell = totalSellVal,
            totalExpectedProfitLeft = totalProfitLeft,
            weightedMarginPercent = weightedMargin,
            averageItemMarginPercent = avgMargin,
            inStockCount = inStock,
            lowStockCount = lowStock,
            outOfStockCount = outOfStock,
            untrackedCount = untracked
        )
    }

    fun sortInventoryRows(
        rows: List<InventorySheetRow>,
        sortColumn: InventorySortColumn
    ): List<InventorySheetRow> {
        fun compareNames(a: InventorySheetRow, b: InventorySheetRow): Int =
            CategorySortHelper.compareNaturally(a.displayTitle, b.displayTitle)

        fun compareNullableDoubleAsc(
            a: InventorySheetRow,
            b: InventorySheetRow,
            selector: (InventorySheetRow) -> Double?
        ): Int {
            val va = selector(a)
            val vb = selector(b)
            return when {
                va != null && vb != null -> {
                    val cmp = va.compareTo(vb)
                    if (cmp != 0) cmp else compareNames(a, b)
                }
                va != null -> -1
                vb != null -> 1
                else -> compareNames(a, b)
            }
        }

        fun compareNullableDoubleDesc(
            a: InventorySheetRow,
            b: InventorySheetRow,
            selector: (InventorySheetRow) -> Double?
        ): Int {
            val va = selector(a)
            val vb = selector(b)
            return when {
                va != null && vb != null -> {
                    val cmp = vb.compareTo(va)
                    if (cmp != 0) cmp else compareNames(a, b)
                }
                va != null -> -1
                vb != null -> 1
                else -> compareNames(a, b)
            }
        }

        fun compareNullableIntAsc(
            a: InventorySheetRow,
            b: InventorySheetRow,
            selector: (InventorySheetRow) -> Int?
        ): Int {
            val va = selector(a)
            val vb = selector(b)
            return when {
                va != null && vb != null -> {
                    val cmp = va.compareTo(vb)
                    if (cmp != 0) cmp else compareNames(a, b)
                }
                va != null -> -1
                vb != null -> 1
                else -> compareNames(a, b)
            }
        }

        fun compareNullableIntDesc(
            a: InventorySheetRow,
            b: InventorySheetRow,
            selector: (InventorySheetRow) -> Int?
        ): Int {
            val va = selector(a)
            val vb = selector(b)
            return when {
                va != null && vb != null -> {
                    val cmp = vb.compareTo(va)
                    if (cmp != 0) cmp else compareNames(a, b)
                }
                va != null -> -1
                vb != null -> 1
                else -> compareNames(a, b)
            }
        }

        return when (sortColumn) {
            InventorySortColumn.NAME_ASC -> rows.sortedWith { a, b ->
                val cmp = compareNames(a, b)
                if (cmp != 0) cmp else b.updatedAt.compareTo(a.updatedAt)
            }
            InventorySortColumn.NAME_DESC -> rows.sortedWith { a, b ->
                val cmp = compareNames(b, a)
                if (cmp != 0) cmp else b.updatedAt.compareTo(a.updatedAt)
            }
            InventorySortColumn.COST_ASC -> rows.sortedWith { a, b ->
                compareNullableDoubleAsc(a, b) { it.costPrice }
            }
            InventorySortColumn.COST_DESC -> rows.sortedWith { a, b ->
                compareNullableDoubleDesc(a, b) { it.costPrice }
            }
            InventorySortColumn.SELL_ASC -> rows.sortedWith { a, b ->
                compareNullableDoubleAsc(a, b) { it.sellingPrice }
            }
            InventorySortColumn.SELL_DESC -> rows.sortedWith { a, b ->
                compareNullableDoubleDesc(a, b) { it.sellingPrice }
            }
            InventorySortColumn.PROFIT_PCT_DESC -> rows.sortedWith { a, b ->
                compareNullableDoubleDesc(a, b) { it.profitPercent }
            }
            InventorySortColumn.PROFIT_PCT_ASC -> rows.sortedWith { a, b ->
                compareNullableDoubleAsc(a, b) { it.profitPercent }
            }
            InventorySortColumn.PROFIT_RS_DESC -> rows.sortedWith { a, b ->
                compareNullableDoubleDesc(a, b) { it.profitPerUnit }
            }
            InventorySortColumn.BOUGHT_DESC -> rows.sortedWith { a, b ->
                compareNullableIntDesc(a, b) { it.piecesBought }
            }
            InventorySortColumn.LEFT_ASC -> rows.sortedWith { a, b ->
                compareNullableIntAsc(a, b) { it.piecesLeft }
            }
            InventorySortColumn.LEFT_DESC -> rows.sortedWith { a, b ->
                compareNullableIntDesc(a, b) { it.piecesLeft }
            }
            InventorySortColumn.SOLD_DESC -> rows.sortedWith { a, b ->
                compareNullableIntDesc(a, b) { it.piecesSold }
            }
            InventorySortColumn.VALUE_COST_DESC -> rows.sortedWith { a, b ->
                compareNullableDoubleDesc(a, b) { it.stockValueAtCost }
            }
            InventorySortColumn.VALUE_SELL_DESC -> rows.sortedWith { a, b ->
                compareNullableDoubleDesc(a, b) { it.stockValueAtSell }
            }
            InventorySortColumn.UPDATED_DESC -> rows.sortedWith(
                compareByDescending<InventorySheetRow> { it.updatedAt }
                    .thenComparator { a, b -> compareNames(a, b) }
            )
        }
    }

    fun buildInventoryCsv(
        rows: List<InventorySheetRow>,
        summary: InventorySheetSummary
    ): String = buildString {
        appendLine(
            listOf(
                "Item Name",
                "Shared Name",
                "Source",
                "Source Detail",
                "Category",
                "Party / Supplier",
                "Cost Price",
                "Selling Price",
                "Profit Per Pc",
                "Profit %",
                "Pieces Bought",
                "Pieces Left",
                "Pieces Sold",
                "Stock Status",
                "Total Invested (Cost)",
                "Stock Value (Cost)",
                "Stock Value (Sell)",
                "Expected Profit Left",
                "Stock Date",
                "Tags",
                "Notes"
            ).joinToString(",") { escapeCsv(it) }
        )

        rows.forEach { row ->
            appendLine(
                listOf(
                    row.displayTitle,
                    row.sharedName,
                    row.source.label,
                    row.sourceContextName,
                    row.category,
                    row.partyName,
                    row.costPrice?.let { formatCsvNumber(it) } ?: row.costRaw,
                    row.sellingPrice?.let { formatCsvNumber(it) } ?: row.sellingRaw,
                    row.profitPerUnit?.let { formatCsvNumber(it) } ?: "",
                    row.profitPercent?.let { formatPercent(it) } ?: row.explicitProfitRaw,
                    row.piecesBought?.toString() ?: row.boughtRaw,
                    row.piecesLeft?.toString() ?: row.leftRaw,
                    row.piecesSold?.toString() ?: "",
                    row.stockHealth.label,
                    row.totalInvestedCost?.let { formatCsvNumber(it) } ?: "",
                    row.stockValueAtCost?.let { formatCsvNumber(it) } ?: "",
                    row.stockValueAtSell?.let { formatCsvNumber(it) } ?: "",
                    row.expectedProfitOnLeft?.let { formatCsvNumber(it) } ?: "",
                    row.lastStockDate,
                    row.tags,
                    row.notes
                ).joinToString(",") { escapeCsv(it) }
            )
        }

        appendLine(
            listOf(
                "TOTAL (${summary.totalItems} items)",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                summary.weightedMarginPercent?.let { formatPercent(it) } ?: "",
                summary.totalPiecesBought.toString(),
                summary.totalPiecesLeft.toString(),
                summary.totalPiecesSold.toString(),
                "${summary.lowStockCount} Low / ${summary.outOfStockCount} Out",
                formatCsvNumber(summary.totalInvestedCost),
                formatCsvNumber(summary.totalStockValueAtCost),
                formatCsvNumber(summary.totalStockValueAtSell),
                formatCsvNumber(summary.totalExpectedProfitLeft),
                "",
                "",
                ""
            ).joinToString(",") { escapeCsv(it) }
        )
    }

    private fun formatCsvNumber(value: Double): String {
        val rounded = (value * 100.0).roundToLong() / 100.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", rounded)
        }
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\r\n", " ").replace("\n", " ")
        val needsQuotes = clean.contains(',') || clean.contains('"') || clean.contains('\n')
        return if (needsQuotes) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
