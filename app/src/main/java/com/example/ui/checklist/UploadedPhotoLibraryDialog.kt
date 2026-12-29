package com.example.ui.checklist

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DEFAULT_SHARED_BOARD_CATEGORIES
import com.example.data.model.SharedChecklist
import com.example.ui.components.ImageUtils
import com.example.ui.components.rememberSmartBitmap
import com.example.ui.components.LibraryPhotoEntry
import com.example.ui.components.LibraryPhotoSourceType
import com.example.ui.components.LibrarySortOrder
import com.example.ui.components.UploadedPhotoLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun UploadedPhotoLibraryDialog(
    entries: List<LibraryPhotoEntry>,
    sharedBoards: List<SharedChecklist>,
    personalCategories: List<String>,
    photoCategories: List<String>,
    defaultTargetBoardKey: String,
    defaultTargetCategory: String? = null,
    defaultSharedCategories: List<String> = DEFAULT_SHARED_BOARD_CATEGORIES,
    isLoadingLibrary: Boolean,
    sortOrder: LibrarySortOrder? = null,
    onSortOrderChange: ((LibrarySortOrder) -> Unit)? = null,
    onRefreshLibrary: () -> Unit,
    onCopyPhotosToBoard: (
        selected: List<LibraryPhotoEntry>,
        targetBoardKey: String,
        overrideCategory: String?,
        customNotes: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .testTag("uploaded_photo_library_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Uploaded Photo Library",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Browse pics already uploaded across all boards & reuse them",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRefreshLibrary,
                        modifier = Modifier.size(48.dp).testTag("refresh_photo_library_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh photo library")
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp).testTag("close_photo_library_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close library")
                    }
                }

                UploadedPhotoLibraryBrowser(
                    entries = entries,
                    sharedBoards = sharedBoards,
                    personalCategories = personalCategories,
                    photoCategories = photoCategories,
                    defaultTargetBoardKey = defaultTargetBoardKey,
                    defaultTargetCategory = defaultTargetCategory,
                    defaultSharedCategories = defaultSharedCategories,
                    isLoadingLibrary = isLoadingLibrary,
                    sortOrder = sortOrder,
                    onSortOrderChange = onSortOrderChange,
                    onRefreshLibrary = onRefreshLibrary,
                    onCopyPhotosToBoard = { picked, boardKey, overrideCategory, customNotes ->
                        onCopyPhotosToBoard(picked, boardKey, overrideCategory, customNotes)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun UploadedPhotoLibraryBrowser(
    entries: List<LibraryPhotoEntry>,
    sharedBoards: List<SharedChecklist>,
    personalCategories: List<String>,
    photoCategories: List<String>,
    defaultTargetBoardKey: String = UploadedPhotoLibrary.TARGET_PERSONAL_STOCK,
    defaultTargetCategory: String? = null,
    defaultSharedCategories: List<String> = DEFAULT_SHARED_BOARD_CATEGORIES,
    isLoadingLibrary: Boolean = false,
    sortOrder: LibrarySortOrder? = null,
    onSortOrderChange: ((LibrarySortOrder) -> Unit)? = null,
    onRefreshLibrary: () -> Unit = {},
    onCopyPhotosToBoard: (
        selected: List<LibraryPhotoEntry>,
        targetBoardKey: String,
        overrideCategory: String?,
        customNotes: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedSourceKey by remember { mutableStateOf(LibraryPhotoEntry.SOURCE_ALL) }
    var localSortOrder by remember { mutableStateOf(sortOrder ?: LibrarySortOrder.NAME_ASC) }
    val activeSortOrder = sortOrder ?: localSortOrder
    var showSortMenu by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var previewEntry by remember { mutableStateOf<LibraryPhotoEntry?>(null) }
    var pendingTransferEntries by remember { mutableStateOf<List<LibraryPhotoEntry>>(emptyList()) }

    val allUniqueEntries = remember(entries) {
        UploadedPhotoLibrary.deduplicateEntries(entries)
    }

    val stockCount = remember(entries) {
        entries.count { it.sourceType == LibraryPhotoSourceType.STOCK_LIST }
    }
    val shopPhotosCount = remember(entries) {
        entries.count { it.sourceType == LibraryPhotoSourceType.SHOP_PHOTOS }
    }
    val billsCount = remember(entries) {
        entries.count { it.sourceType == LibraryPhotoSourceType.BILLS }
    }
    val boardCounts = remember(entries) {
        entries
            .filter { it.sourceType == LibraryPhotoSourceType.SHARED_BOARD && !it.sourceBoardCode.isNullOrBlank() }
            .groupingBy { it.sourceBoardCode!!.trim().uppercase() }
            .eachCount()
    }

    val filteredEntries = remember(entries, allUniqueEntries, selectedSourceKey, searchQuery, activeSortOrder) {
        UploadedPhotoLibrary.filterAndSort(
            entries = if (selectedSourceKey == LibraryPhotoEntry.SOURCE_ALL) allUniqueEntries else entries,
            sourceFilterKey = selectedSourceKey,
            searchQuery = searchQuery,
            sortOrder = activeSortOrder,
            deduplicateInAll = false
        )
    }

    val entryLookup = remember(entries, allUniqueEntries) {
        (entries + allUniqueEntries).associateBy { it.id }
    }

    Column(modifier = modifier) {
        if (isLoadingLibrary) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // Compact single-line Search + Sort row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search name, party, price, tags...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("library_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
            Box {
                OutlinedButton(
                    onClick = { showSortMenu = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(38.dp).testTag("library_sort_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort photos", modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(activeSortOrder.label, style = MaterialTheme.typography.labelSmall)
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false }
                ) {
                    LibrarySortOrder.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                localSortOrder = option
                                onSortOrderChange?.invoke(option)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }
        }

        // Compact source filter strip (All / My Stock / Shop Photos / Individual Live Boards)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibrarySourceFilterPill(
                label = "All (${allUniqueEntries.size})",
                selected = selectedSourceKey == LibraryPhotoEntry.SOURCE_ALL,
                onClick = { selectedSourceKey = LibraryPhotoEntry.SOURCE_ALL },
                testTag = "library_source_${LibraryPhotoEntry.SOURCE_ALL}"
            )
            if (stockCount > 0) {
                LibrarySourceFilterPill(
                    label = "My Stock ($stockCount)",
                    selected = selectedSourceKey == LibraryPhotoEntry.SOURCE_STOCK_LIST,
                    onClick = { selectedSourceKey = LibraryPhotoEntry.SOURCE_STOCK_LIST },
                    testTag = "library_source_${LibraryPhotoEntry.SOURCE_STOCK_LIST}"
                )
            }
            if (shopPhotosCount > 0) {
                LibrarySourceFilterPill(
                    label = "Shop Photos ($shopPhotosCount)",
                    selected = selectedSourceKey == LibraryPhotoEntry.SOURCE_SHOP_PHOTOS,
                    onClick = { selectedSourceKey = LibraryPhotoEntry.SOURCE_SHOP_PHOTOS },
                    testTag = "library_source_${LibraryPhotoEntry.SOURCE_SHOP_PHOTOS}"
                )
            }
            if (billsCount > 0) {
                LibrarySourceFilterPill(
                    label = "Bills ($billsCount)",
                    selected = selectedSourceKey == LibraryPhotoEntry.SOURCE_BILLS,
                    onClick = { selectedSourceKey = LibraryPhotoEntry.SOURCE_BILLS },
                    testTag = "library_source_${LibraryPhotoEntry.SOURCE_BILLS}"
                )
            }
            sharedBoards.forEach { board ->
                val code = board.shareCode.trim().uppercase()
                val count = boardCounts[code] ?: 0
                if (count > 0) {
                    val key = "BOARD:$code"
                    val title = board.title.trim().ifBlank { code }
                    LibrarySourceFilterPill(
                        label = "$title ($count)",
                        selected = selectedSourceKey == key,
                        onClick = { selectedSourceKey = key },
                        testTag = "library_source_BOARD_$code"
                    )
                }
            }
        }

        if (filteredEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = if (isLoadingLibrary) "Loading photos from your boards..." else "No uploaded photos found",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Upload photo notes in any Checklist, Live Board, or Shop Photos and they will appear here ready to reuse anywhere.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = onRefreshLibrary) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sync From All Boards")
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("library_photos_grid")
            ) {
                items(filteredEntries, key = { it.id }) { entry ->
                    val isSelected = selectedIds.contains(entry.id)
                    LibraryPhotoGridCard(
                        entry = entry,
                        isSelected = isSelected,
                        onToggleSelect = {
                            selectedIds = if (isSelected) {
                                selectedIds - entry.id
                            } else {
                                selectedIds + entry.id
                            }
                        },
                        onPreview = { previewEntry = entry }
                    )
                }
            }
        }

        // Bottom Selection Bar
        Surface(
            tonalElevation = 3.dp,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selectedIds.isEmpty()) {
                            "Tap photos to select (${filteredEntries.size} shown)"
                        } else {
                            "${selectedIds.size} photo(s) selected"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (selectedIds.isNotEmpty()) {
                        Text(
                            text = "Clear selection",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { selectedIds = emptyList() }
                                .padding(top = 1.dp)
                                .testTag("library_clear_selection_button")
                        )
                    }
                }
                Button(
                    onClick = {
                        val picked = selectedIds.mapNotNull { entryLookup[it] }
                        if (picked.isNotEmpty()) {
                            pendingTransferEntries = picked
                        }
                    },
                    enabled = selectedIds.isNotEmpty(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(40.dp).testTag("library_use_in_board_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Use in Board (${selectedIds.size})", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }

    previewEntry?.let { entry ->
        val bmp = rememberSmartBitmap(
            rawImage = entry.imageBase64,
            maxDimension = 0,
            isThumbnail = false
        ).value
        AlertDialog(
            onDismissRequest = { previewEntry = null },
            title = { Text(entry.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = entry.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                        )
                    }
                    ImageMetadataDetailCard(
                        name = entry.title,
                        sharedName = entry.sharedName,
                        partyName = entry.partyName,
                        price = entry.price,
                        purchase = entry.purchase,
                        category = entry.category,
                        tags = entry.tags,
                        notes = entry.notes,
                        quantity = entry.quantity,
                        profitPercentage = entry.profitPercentage,
                        piecesLeft = entry.piecesLeft,
                        piecesLeftDate = entry.piecesLeftDate,
                        piecesLeftHistory = entry.piecesLeftHistory
                    )
                    Text(
                        text = "Uploaded in: ${entry.usedInSources.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val target = previewEntry
                    previewEntry = null
                    if (target != null) {
                        pendingTransferEntries = listOf(target)
                    }
                }) {
                    Text("Use in Board")
                }
            },
            dismissButton = {
                TextButton(onClick = { previewEntry = null }) { Text("Close") }
            }
        )
    }

    if (pendingTransferEntries.isNotEmpty()) {
        ChooseDestinationBoardDialog(
            selectedEntries = pendingTransferEntries,
            sharedBoards = sharedBoards,
            personalCategories = personalCategories,
            photoCategories = photoCategories,
            defaultTargetBoardKey = defaultTargetBoardKey,
            defaultTargetCategory = defaultTargetCategory,
            defaultSharedCategories = defaultSharedCategories,
            onConfirm = { boardKey, overrideCategory, customNotes ->
                val transferred = pendingTransferEntries
                pendingTransferEntries = emptyList()
                selectedIds = emptyList()
                onCopyPhotosToBoard(transferred, boardKey, overrideCategory, customNotes)
            },
            onDismiss = { pendingTransferEntries = emptyList() }
        )
    }
}

@Composable
private fun LibrarySourceFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LibraryPhotoGridCard(
    entry: LibraryPhotoEntry,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onPreview: () -> Unit
) {
    val bmp by rememberSmartBitmap(
        rawImage = entry.imageBase64,
        maxDimension = 220,
        isThumbnail = true
    )
    Card(
        shape = RoundedCornerShape(10.dp),
        border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleSelect)
            .testTag("library_photo_card_${entry.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                val currentBmp = bmp
                if (currentBmp != null) {
                    Image(
                        bitmap = currentBmp.asImageBitmap(),
                        contentDescription = entry.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.55f),
                    border = BorderStroke(1.5.dp, Color.White),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.52f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(24.dp)
                        .clickable(onClick = onPreview)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ZoomIn,
                            contentDescription = "Preview ${entry.title}",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            val sourceBadge = if (entry.usedInSources.size > 1) {
                "${entry.sourceLabel} +${entry.usedInSources.size - 1}"
            } else {
                entry.sourceLabel
            }
            ImageFooterDetails(
                title = entry.title,
                category = entry.category,
                partyName = entry.partyName,
                price = entry.price,
                purchase = entry.purchase,
                profitPercentage = entry.profitPercentage,
                quantity = entry.quantity,
                piecesLeft = entry.piecesLeft,
                piecesLeftDate = entry.piecesLeftDate,
                tags = entry.tags,
                notes = entry.notes,
                extraBadge = sourceBadge,
                isSelected = isSelected,
                compact = true,
                footerTestTag = "library_photo_footer_${entry.id}"
            )
        }
    }
}

@Composable
private fun ChooseDestinationBoardDialog(
    selectedEntries: List<LibraryPhotoEntry>,
    sharedBoards: List<SharedChecklist>,
    personalCategories: List<String>,
    photoCategories: List<String>,
    defaultTargetBoardKey: String,
    defaultTargetCategory: String?,
    defaultSharedCategories: List<String>,
    onConfirm: (targetBoardKey: String, overrideCategory: String?, customNotes: String) -> Unit,
    onDismiss: () -> Unit
) {
    val initialKey = remember(defaultTargetBoardKey, sharedBoards) {
        when (defaultTargetBoardKey) {
            UploadedPhotoLibrary.TARGET_PERSONAL_STOCK,
            UploadedPhotoLibrary.TARGET_SHOP_PHOTOS -> defaultTargetBoardKey
            else -> sharedBoards.firstOrNull {
                it.shareCode.equals(defaultTargetBoardKey, ignoreCase = true)
            }?.shareCode?.uppercase() ?: UploadedPhotoLibrary.TARGET_PERSONAL_STOCK
        }
    }
    var selectedTargetKey by remember(initialKey) { mutableStateOf(initialKey) }
    var keepOriginalCategory by remember { mutableStateOf(defaultTargetCategory.isNullOrBlank()) }
    var targetCategory by remember(defaultTargetCategory, initialKey) {
        mutableStateOf(
            defaultTargetCategory?.takeIf { it.isNotBlank() }
                ?: selectedEntries.firstOrNull()?.category?.ifBlank { "General Stock" }
                ?: "General Stock"
        )
    }
    var customNotes by remember { mutableStateOf("") }

    val availableCategoriesForTarget = remember(
        selectedTargetKey,
        sharedBoards,
        personalCategories,
        photoCategories,
        defaultSharedCategories
    ) {
        when (selectedTargetKey) {
            UploadedPhotoLibrary.TARGET_PERSONAL_STOCK -> personalCategories
            UploadedPhotoLibrary.TARGET_SHOP_PHOTOS -> photoCategories
            else -> {
                sharedBoards.firstOrNull { it.shareCode.equals(selectedTargetKey, ignoreCase = true) }
                    ?.categories
                    .orEmpty()
                    .ifEmpty { defaultSharedCategories }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Use ${selectedEntries.size} Photo(s) in Board", fontWeight = FontWeight.Bold)
                Text(
                    text = "Copy without re-uploading from device",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Destination Board",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                TargetBoardRadioRow(
                    label = "My Stock Lists (Private)",
                    selected = selectedTargetKey == UploadedPhotoLibrary.TARGET_PERSONAL_STOCK,
                    onClick = { selectedTargetKey = UploadedPhotoLibrary.TARGET_PERSONAL_STOCK },
                    testTag = "target_board_personal"
                )

                sharedBoards.forEach { board ->
                    val code = board.shareCode.trim().uppercase()
                    val title = board.title.trim().ifBlank { code }
                    TargetBoardRadioRow(
                        label = "$title ($code)",
                        selected = selectedTargetKey.equals(code, ignoreCase = true),
                        onClick = { selectedTargetKey = code },
                        testTag = "target_board_$code"
                    )
                }

                TargetBoardRadioRow(
                    label = "Shop Photos Gallery",
                    selected = selectedTargetKey == UploadedPhotoLibrary.TARGET_SHOP_PHOTOS,
                    onClick = { selectedTargetKey = UploadedPhotoLibrary.TARGET_SHOP_PHOTOS },
                    testTag = "target_board_shop_photos"
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { keepOriginalCategory = !keepOriginalCategory }
                ) {
                    Checkbox(
                        checked = keepOriginalCategory,
                        onCheckedChange = { keepOriginalCategory = it }
                    )
                    Text(
                        text = "Keep each photo's original category",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (!keepOriginalCategory) {
                    OutlinedTextField(
                        value = targetCategory,
                        onValueChange = { targetCategory = it },
                        label = { Text("Target Category") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("target_category_input")
                    )
                    if (availableCategoriesForTarget.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableCategoriesForTarget.forEach { cat ->
                                FilterChip(
                                    selected = targetCategory.equals(cat, ignoreCase = true),
                                    onClick = { targetCategory = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = customNotes,
                    onValueChange = { customNotes = it },
                    label = { Text("Optional Note Override") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val overrideCat = if (keepOriginalCategory) null else targetCategory.trim().ifBlank { null }
                    onConfirm(selectedTargetKey, overrideCat, customNotes)
                },
                modifier = Modifier.testTag("confirm_use_library_photos_button")
            ) {
                Text("Add (${selectedEntries.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TargetBoardRadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
