package com.example.ui.components

import com.example.data.model.AreaPhoto
import com.example.data.model.BillArticlePhoto
import com.example.data.model.ChecklistItem
import com.example.data.model.CategorySortHelper
import com.example.data.model.PiecesLeftEntry
import com.example.data.model.SharedChecklist
import com.example.data.model.SharedChecklistItem
import com.example.data.model.ShopBill
import com.example.data.model.resolvePiecesLeftHistory

enum class LibraryPhotoSourceType(val shortLabel: String) {
    STOCK_LIST("My Stock"),
    SHOP_PHOTOS("Shop Photos"),
    BILLS("Bills"),
    SHARED_BOARD("Live Board")
}

enum class LibrarySortOrder(val label: String) {
    NAME_ASC("A → Z"),
    NAME_DESC("Z → A"),
    NEWEST("Newest")
}

data class LibraryPhotoEntry(
    val id: String,
    val title: String,
    val sharedName: String = "",
    val category: String,
    val partyName: String = "",
    val price: String = "",
    val purchase: String = "",
    val profitPercentage: String = "",
    val tags: String = "",
    val quantity: String = "",
    val notes: String = "",
    val piecesLeft: String = "",
    val piecesLeftDate: String = "",
    val piecesLeftHistory: List<PiecesLeftEntry> = emptyList(),
    val imageBase64: String,
    val sourceType: LibraryPhotoSourceType,
    val sourceLabel: String,
    val sourceBoardCode: String? = null,
    val timestamp: Long = 0L,
    val contentHash: String = computeContentHash(imageBase64),
    val usedInSources: List<String> = listOf(sourceLabel)
) {
    val sourceFilterKey: String
        get() = when (sourceType) {
            LibraryPhotoSourceType.STOCK_LIST -> SOURCE_STOCK_LIST
            LibraryPhotoSourceType.SHOP_PHOTOS -> SOURCE_SHOP_PHOTOS
            LibraryPhotoSourceType.BILLS -> SOURCE_BILLS
            LibraryPhotoSourceType.SHARED_BOARD -> "BOARD:${sourceBoardCode.orEmpty().uppercase()}"
        }

    companion object {
        const val SOURCE_ALL = "ALL"
        const val SOURCE_STOCK_LIST = "STOCK_LIST"
        const val SOURCE_SHOP_PHOTOS = "SHOP_PHOTOS"
        const val SOURCE_BILLS = "BILLS"

        fun computeContentHash(base64: String): String {
            var start = 0
            var end = base64.length
            while (start < end && base64[start].isWhitespace()) start++
            while (end > start && base64[end - 1].isWhitespace()) end--
            val len = end - start
            if (len <= 0) return ""
            val headEnd = minOf(end, start + 64)
            var headHash = 0
            for (i in start until headEnd) {
                headHash = 31 * headHash + base64[i].code
            }
            val tailStart = maxOf(start, end - 64)
            var tailHash = 0
            for (i in tailStart until end) {
                tailHash = 31 * tailHash + base64[i].code
            }
            return "${len}_${headHash}_$tailHash"
        }
    }
}

object UploadedPhotoLibrary {
    const val TARGET_PERSONAL_STOCK = "__PERSONAL_STOCK__"
    const val TARGET_SHOP_PHOTOS = "__SHOP_PHOTOS__"

    private val genericTitleRegex = Regex(
        "^(photo note|shop photo)(\\s+\\d+)?$",
        RegexOption.IGNORE_CASE
    )

    fun collectEntries(
        shopPhotos: List<AreaPhoto>,
        stockItems: List<ChecklistItem>,
        sharedBoards: List<SharedChecklist>,
        sharedBoardItemsByCode: Map<String, List<SharedChecklistItem>>,
        activeSharedCode: String? = null,
        activeSharedItems: List<SharedChecklistItem> = emptyList(),
        bills: List<ShopBill> = emptyList(),
        billArticlesByBillId: Map<String, List<BillArticlePhoto>> = emptyMap()
    ): List<LibraryPhotoEntry> {
        val entries = mutableListOf<LibraryPhotoEntry>()

        // 1. Live board items (prefer activeSharedItems for currently selected board)
        val mergedBoardMap = sharedBoardItemsByCode.toMutableMap()
        if (!activeSharedCode.isNullOrBlank()) {
            mergedBoardMap[activeSharedCode.trim().uppercase()] = activeSharedItems
        }

        val boardTitleByCode = sharedBoards.associate { board ->
            board.shareCode.trim().uppercase() to board.title.trim().ifBlank { board.shareCode }
        }

        mergedBoardMap.forEach { (rawCode, items) ->
            val code = rawCode.trim().uppercase()
            if (code.isBlank()) return@forEach
            val boardLabel = boardTitleByCode[code] ?: code
            items.forEach { item ->
                val photos = item.allImagesBase64()
                val ts = maxOf(item.updatedAt, item.createdAt)
                photos.forEachIndexed { idx, imgB64 ->
                    entries.add(
                        LibraryPhotoEntry(
                            id = if (idx == 0) "board_${code}_${item.id}" else "board_${code}_${item.id}_extra_$idx",
                            title = item.title.trim().ifBlank { "Photo Note" },
                            sharedName = item.sharedName.trim(),
                            category = item.category.trim().ifBlank { "Supplies" },
                            partyName = item.partyName.trim(),
                            price = item.price.trim(),
                            purchase = item.purchase.trim(),
                            tags = item.tags.trim(),
                            quantity = item.quantity.trim(),
                            notes = item.notes.trim(),
                            piecesLeft = item.piecesLeft.trim(),
                            piecesLeftDate = item.piecesLeftDate.trim(),
                            piecesLeftHistory = resolvePiecesLeftHistory(item.piecesLeftHistory, item.piecesLeft, item.piecesLeftDate),
                            imageBase64 = imgB64,
                            sourceType = LibraryPhotoSourceType.SHARED_BOARD,
                            sourceLabel = boardLabel,
                            sourceBoardCode = code,
                            timestamp = ts
                        )
                    )
                }
            }
        }

        // 2. My Stock Lists photo notes
        stockItems
            .filter { !it.isDeleted }
            .forEach { item ->
                val photos = item.allImagesBase64()
                val ts = maxOf(item.updatedAt, item.createdAt)
                photos.forEachIndexed { idx, imgB64 ->
                    entries.add(
                        LibraryPhotoEntry(
                            id = if (idx == 0) "stock_${item.id}" else "stock_${item.id}_extra_$idx",
                            title = item.title.trim().ifBlank { "Photo Note" },
                            sharedName = item.sharedName.trim(),
                            category = item.category.trim().ifBlank { "General Stock" },
                            partyName = item.partyName.trim(),
                            price = item.price.trim(),
                            purchase = item.purchase.trim(),
                            tags = item.tags.trim(),
                            quantity = item.quantity.trim(),
                            notes = item.notes.trim(),
                            piecesLeft = item.piecesLeft.trim(),
                            piecesLeftDate = item.piecesLeftDate.trim(),
                            piecesLeftHistory = resolvePiecesLeftHistory(item.piecesLeftHistory, item.piecesLeft, item.piecesLeftDate),
                            imageBase64 = imgB64,
                            sourceType = LibraryPhotoSourceType.STOCK_LIST,
                            sourceLabel = "My Stock Lists",
                            sourceBoardCode = null,
                            timestamp = ts
                        )
                    )
                }
            }

        // 3. Shop Photos gallery items
        shopPhotos.forEach { photo ->
            val photos = photo.allImagesBase64()
            val ts = maxOf(photo.updatedAt, photo.createdAt)
            photos.forEachIndexed { idx, imgB64 ->
                entries.add(
                    LibraryPhotoEntry(
                        id = if (idx == 0) "shop_${photo.id}" else "shop_${photo.id}_extra_$idx",
                        title = photo.title.trim().ifBlank { "Shop Photo" },
                        sharedName = photo.sharedName.trim(),
                        category = photo.category.trim().ifBlank { "Display Shelves" },
                        partyName = photo.partyName.trim(),
                        price = photo.price.trim(),
                        purchase = photo.purchase.trim(),
                        tags = photo.tags.trim(),
                        quantity = "",
                        notes = photo.notes.trim(),
                        piecesLeft = photo.piecesLeft.trim(),
                        piecesLeftDate = photo.piecesLeftDate.trim(),
                        piecesLeftHistory = resolvePiecesLeftHistory(photo.piecesLeftHistory, photo.piecesLeft, photo.piecesLeftDate),
                        imageBase64 = imgB64,
                        sourceType = LibraryPhotoSourceType.SHOP_PHOTOS,
                        sourceLabel = "Shop Photos",
                        sourceBoardCode = null,
                        timestamp = ts
                    )
                )
            }
        }

        // 4. Bills & attached article photos
        val billById = bills.associateBy { it.id }
        bills
            .filter { it.billImageBase64.isNotBlank() }
            .forEach { bill ->
                val ts = maxOf(bill.updatedAt, bill.createdAt)
                entries.add(
                    LibraryPhotoEntry(
                        id = "bill_${bill.id}",
                        title = bill.title.trim().ifBlank { "Bill" },
                        category = bill.category.trim().ifBlank { "Suits" },
                        partyName = bill.partyName.trim(),
                        price = bill.totalAmount.trim(),
                        purchase = "",
                        tags = bill.tags.trim(),
                        quantity = "",
                        notes = bill.notes.trim(),
                        imageBase64 = bill.billImageBase64,
                        sourceType = LibraryPhotoSourceType.BILLS,
                        sourceLabel = "Bills • ${bill.title.ifBlank { bill.category }}",
                        sourceBoardCode = null,
                        timestamp = ts
                    )
                )
            }

        billArticlesByBillId.forEach { (billId, articles) ->
            val parentBill = billById[billId]
            val billTitle = parentBill?.title?.trim().orEmpty().ifBlank { "Bill" }
            articles.forEach { art ->
                val photos = art.allImagesBase64()
                val ts = maxOf(art.updatedAt, art.createdAt)
                photos.forEachIndexed { idx, imgB64 ->
                    entries.add(
                        LibraryPhotoEntry(
                            id = if (idx == 0) "billart_${billId}_${art.id}" else "billart_${billId}_${art.id}_extra_$idx",
                            title = art.title.trim().ifBlank { "Article Photo" },
                            category = art.category.trim().ifBlank { parentBill?.category ?: "Suits" },
                            partyName = art.partyName.trim().ifBlank { parentBill?.partyName.orEmpty() },
                            price = art.price.trim(),
                            purchase = art.purchase.trim(),
                            profitPercentage = com.example.data.model.resolveDisplayProfitPercentage(
                                art.profitPercentage,
                                art.price,
                                art.purchase
                            ),
                            tags = art.tags.trim(),
                            quantity = art.quantity.trim(),
                            notes = art.notes.trim(),
                            piecesLeft = art.piecesLeft.trim(),
                            piecesLeftDate = art.piecesLeftDate.trim(),
                            piecesLeftHistory = resolvePiecesLeftHistory(art.piecesLeftHistory, art.piecesLeft, art.piecesLeftDate),
                            imageBase64 = imgB64,
                            sourceType = LibraryPhotoSourceType.BILLS,
                            sourceLabel = "Bills • $billTitle",
                            sourceBoardCode = null,
                            timestamp = ts
                        )
                    )
                }
            }
        }

        return entries.sortedWith(
            Comparator { a, b ->
                val cmp = CategorySortHelper.compareNaturally(a.title, b.title)
                if (cmp != 0) cmp else b.timestamp.compareTo(a.timestamp)
            }
        )
    }

    fun countUniquePhotos(
        shopPhotos: List<AreaPhoto>,
        stockItems: List<ChecklistItem>,
        sharedBoards: List<SharedChecklist>,
        sharedBoardItemsByCode: Map<String, List<SharedChecklistItem>>,
        activeSharedCode: String? = null,
        activeSharedItems: List<SharedChecklistItem> = emptyList(),
        bills: List<ShopBill> = emptyList(),
        billArticlesByBillId: Map<String, List<BillArticlePhoto>> = emptyMap()
    ): Int {
        val hashes = HashSet<String>(1024)
        fun record(b64: String) {
            if (b64.isNotBlank()) {
                val h = LibraryPhotoEntry.computeContentHash(b64)
                if (h.isNotEmpty()) hashes.add(h)
            }
        }
        val normalizedActive = activeSharedCode?.trim()?.uppercase().orEmpty()
        sharedBoardItemsByCode.forEach { (rawCode, items) ->
            val code = rawCode.trim().uppercase()
            if (code.isNotBlank() && code != normalizedActive) {
                items.forEach { item ->
                    record(item.imageBase64)
                    item.extraImagesBase64.forEach(::record)
                }
            }
        }
        if (normalizedActive.isNotBlank()) {
            activeSharedItems.forEach { item ->
                record(item.imageBase64)
                item.extraImagesBase64.forEach(::record)
            }
        }
        stockItems.forEach { item ->
            if (!item.isDeleted) {
                record(item.imageBase64)
                item.extraImagesBase64.forEach(::record)
            }
        }
        shopPhotos.forEach { photo ->
            record(photo.imageBase64)
            photo.extraImagesBase64.forEach(::record)
        }
        bills.forEach { bill ->
            record(bill.billImageBase64)
        }
        billArticlesByBillId.values.forEach { articles ->
            articles.forEach { art ->
                record(art.imageBase64)
                art.extraImagesBase64.forEach(::record)
            }
        }
        return hashes.size
    }

    private fun metadataFieldCount(entry: LibraryPhotoEntry): Int {
        var count = 0
        if (entry.partyName.isNotBlank()) count++
        if (entry.price.isNotBlank()) count++
        if (entry.purchase.isNotBlank()) count++
        if (entry.tags.isNotBlank()) count++
        if (entry.notes.isNotBlank()) count++
        if (entry.piecesLeft.isNotBlank()) count++
        if (entry.piecesLeftDate.isNotBlank()) count++
        return count
    }

    fun deduplicateEntries(entries: List<LibraryPhotoEntry>): List<LibraryPhotoEntry> {
        if (entries.isEmpty()) return emptyList()
        return entries
            .groupBy { it.contentHash }
            .values
            .map { group ->
                if (group.size == 1) return@map group[0]
                val best = group.maxWithOrNull(
                    compareBy<LibraryPhotoEntry>(
                        { it.title.isNotBlank() && !genericTitleRegex.matches(it.title.trim()) },
                        { metadataFieldCount(it) },
                        { it.title.trim().length },
                        { it.timestamp }
                    )
                ) ?: group.first()
                val sources = group.map { it.sourceLabel }.distinct()
                best.copy(
                    sharedName = best.sharedName.ifBlank { group.firstNotNullOfOrNull { it.sharedName.takeIf(String::isNotBlank) } ?: "" },
                    partyName = best.partyName.ifBlank { group.firstNotNullOfOrNull { it.partyName.takeIf(String::isNotBlank) } ?: "" },
                    price = best.price.ifBlank { group.firstNotNullOfOrNull { it.price.takeIf(String::isNotBlank) } ?: "" },
                    purchase = best.purchase.ifBlank { group.firstNotNullOfOrNull { it.purchase.takeIf(String::isNotBlank) } ?: "" },
                    tags = best.tags.ifBlank { group.firstNotNullOfOrNull { it.tags.takeIf(String::isNotBlank) } ?: "" },
                    notes = best.notes.ifBlank { group.firstNotNullOfOrNull { it.notes.takeIf(String::isNotBlank) } ?: "" },
                    piecesLeft = best.piecesLeft.ifBlank { group.firstNotNullOfOrNull { it.piecesLeft.takeIf(String::isNotBlank) } ?: "" },
                    piecesLeftDate = best.piecesLeftDate.ifBlank { group.firstNotNullOfOrNull { it.piecesLeftDate.takeIf(String::isNotBlank) } ?: "" },
                    piecesLeftHistory = best.piecesLeftHistory.ifEmpty {
                        group.firstOrNull { it.piecesLeftHistory.isNotEmpty() }?.piecesLeftHistory ?: emptyList()
                    },
                    usedInSources = sources
                )
            }
    }

    fun filterAndSort(
        entries: List<LibraryPhotoEntry>,
        sourceFilterKey: String = LibraryPhotoEntry.SOURCE_ALL,
        searchQuery: String = "",
        sortOrder: LibrarySortOrder = LibrarySortOrder.NAME_ASC,
        deduplicateInAll: Boolean = true
    ): List<LibraryPhotoEntry> {
        val base = when (sourceFilterKey) {
            LibraryPhotoEntry.SOURCE_ALL -> {
                if (deduplicateInAll) deduplicateEntries(entries) else entries
            }
            else -> entries.filter { it.sourceFilterKey.equals(sourceFilterKey, ignoreCase = true) }
        }

        val q = searchQuery.trim()
        val searched = if (q.isBlank()) {
            base
        } else {
            base.filter { entry ->
                entry.title.contains(q, ignoreCase = true) ||
                    entry.sharedName.contains(q, ignoreCase = true) ||
                    entry.partyName.contains(q, ignoreCase = true) ||
                    entry.price.contains(q, ignoreCase = true) ||
                    entry.purchase.contains(q, ignoreCase = true) ||
                    entry.category.contains(q, ignoreCase = true) ||
                    entry.tags.contains(q, ignoreCase = true) ||
                    entry.notes.contains(q, ignoreCase = true) ||
                    entry.piecesLeft.contains(q, ignoreCase = true) ||
                    entry.piecesLeftDate.contains(q, ignoreCase = true) ||
                    entry.piecesLeftHistory.any { h ->
                        h.date.contains(q, ignoreCase = true) || h.piecesLeft.contains(q, ignoreCase = true)
                    } ||
                    entry.sourceLabel.contains(q, ignoreCase = true) ||
                    entry.usedInSources.any { it.contains(q, ignoreCase = true) }
            }
        }

        return when (sortOrder) {
            LibrarySortOrder.NEWEST -> searched.sortedWith(
                compareByDescending<LibraryPhotoEntry> { it.timestamp }
                    .thenComparator { a, b -> CategorySortHelper.compareNaturally(a.title, b.title) }
            )
            LibrarySortOrder.NAME_ASC -> searched.sortedWith(
                Comparator { a, b ->
                    val cmp = CategorySortHelper.compareNaturally(a.title, b.title)
                    if (cmp != 0) cmp else b.timestamp.compareTo(a.timestamp)
                }
            )
            LibrarySortOrder.NAME_DESC -> searched.sortedWith(
                Comparator { a, b ->
                    val cmp = CategorySortHelper.compareNaturally(b.title, a.title)
                    if (cmp != 0) cmp else b.timestamp.compareTo(a.timestamp)
                }
            )
        }
    }

    fun toPickerPhotoItems(entries: List<LibraryPhotoEntry>): List<PickerPhotoItem> {
        return entries.map { entry ->
            PickerPhotoItem(
                id = if (entry.sourceType == LibraryPhotoSourceType.SHOP_PHOTOS) {
                    entry.id
                } else {
                    "lib_${entry.id}"
                },
                displayName = entry.title.ifBlank { "Photo Note" },
                albumName = entry.category.ifBlank { entry.sourceLabel },
                uri = null,
                base64 = entry.imageBase64,
                lastModified = entry.timestamp
            )
        }
    }
}
