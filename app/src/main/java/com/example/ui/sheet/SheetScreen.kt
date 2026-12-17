package com.example.ui.sheet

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CategorySortHelper
import com.example.data.model.InventoryQuickFilter
import com.example.data.model.InventorySheetCalculator
import com.example.data.model.InventorySheetRow
import com.example.data.model.InventorySheetSummary
import com.example.data.model.InventorySortColumn
import com.example.data.model.InventorySource
import com.example.data.model.PiecesLeftEntry
import com.example.data.model.StockHealth
import com.example.data.model.appendPiecesLeftEntryIfChanged
import com.example.data.model.currentStockDateString
import com.example.ui.checklist.PiecesLeftHistoryTable
import com.example.ui.components.EditableOptionDropdownField
import com.example.ui.components.ImageUtils
import com.example.ui.components.ShareUtils
import com.example.viewmodel.ShopKeepUiState
import com.example.viewmodel.TaskViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private val COL_ITEM_W = 122.dp
private val COL_COST_W = 58.dp
private val COL_SELL_W = 58.dp
private val COL_LEFT_W = 84.dp
private val COL_PROFIT_W = 70.dp
private val COL_BOUGHT_W = 52.dp
private val COL_SOLD_W = 46.dp
private val COL_STATUS_W = 68.dp
private val COL_VAL_COST_W = 78.dp
private val COL_VAL_SELL_W = 78.dp
private val COL_EST_PROFIT_W = 78.dp
private val COL_CAT_W = 88.dp
private val COL_PARTY_W = 92.dp
private val COL_DATE_W = 74.dp
private val COL_NOTES_W = 108.dp
private val COL_ACTION_W = 42.dp

@Composable
fun SheetScreen(
    uiState: ShopKeepUiState,
    viewModel: TaskViewModel
) {
    val context = LocalContext.current
    LaunchedEffect(uiState.sharedChecklists, uiState.bills) {
        viewModel.loadAllBoardsForPhotoLibrary(force = false)
        viewModel.loadAllBillArticles(uiState.bills, force = false)
    }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedSource by rememberSaveable { mutableStateOf<InventorySource?>(null) }
    var quickFilter by rememberSaveable { mutableStateOf(InventoryQuickFilter.ALL) }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }
    var selectedParty by rememberSaveable { mutableStateOf("All") }
    var sortColumn by rememberSaveable { mutableStateOf(InventorySortColumn.NAME_ASC) }
    var isTableView by rememberSaveable { mutableStateOf(true) }
    var showSummaryExpanded by rememberSaveable { mutableStateOf(false) }

    var showSortMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showPartyMenu by remember { mutableStateOf(false) }
    var showThresholdDialog by remember { mutableStateOf(false) }
    var editingRow by remember { mutableStateOf<InventorySheetRow?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var deletingRow by remember { mutableStateOf<InventorySheetRow?>(null) }
    var zoomPhotoRow by remember { mutableStateOf<InventorySheetRow?>(null) }

    val allRows = remember(
        uiState.checklistItems,
        uiState.bills,
        uiState.billArticlesByBillId,
        uiState.sharedChecklists,
        uiState.sharedBoardItemsCache,
        uiState.activeSharedCode,
        uiState.activeSharedItems,
        uiState.photos,
        uiState.inventoryLowStockThreshold
    ) {
        InventorySheetCalculator.buildInventorySheetRows(
            checklistItems = uiState.checklistItems,
            bills = uiState.bills,
            billArticlesByBillId = uiState.billArticlesByBillId,
            sharedBoards = uiState.sharedChecklists,
            sharedBoardItemsCache = uiState.sharedBoardItemsCache,
            activeSharedCode = uiState.activeSharedCode,
            activeSharedItems = uiState.activeSharedItems,
            photos = uiState.photos,
            lowStockThreshold = uiState.inventoryLowStockThreshold
        )
    }

    val sourceCounts = remember(allRows) {
        InventorySource.entries.associateWith { src -> allRows.count { it.source == src } }
    }

    val categoryOptions = remember(allRows) {
        allRows.map { it.category.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.getDefault()) }
            .sortedWith { a, b -> CategorySortHelper.compareNaturally(a, b) }
    }

    val partyOptions = remember(allRows) {
        allRows.map { it.partyName.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.getDefault()) }
            .sortedWith { a, b -> CategorySortHelper.compareNaturally(a, b) }
    }

    val filteredAndSortedRows = remember(
        allRows,
        searchQuery,
        selectedSource,
        quickFilter,
        selectedCategory,
        selectedParty,
        sortColumn
    ) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        val filtered = allRows.filter { row ->
            if (selectedSource != null && row.source != selectedSource) return@filter false
            if (selectedCategory != "All" && !row.category.equals(selectedCategory, ignoreCase = true)) {
                return@filter false
            }
            if (selectedParty != "All" && !row.partyName.equals(selectedParty, ignoreCase = true)) {
                return@filter false
            }
            val matchesQuick = when (quickFilter) {
                InventoryQuickFilter.ALL -> true
                InventoryQuickFilter.LOW_OR_OUT ->
                    row.stockHealth == StockHealth.LOW_STOCK || row.stockHealth == StockHealth.OUT_OF_STOCK
                InventoryQuickFilter.OUT_OF_STOCK -> row.stockHealth == StockHealth.OUT_OF_STOCK
                InventoryQuickFilter.IN_STOCK -> row.stockHealth == StockHealth.IN_STOCK
                InventoryQuickFilter.PRICED_ONLY -> row.costPrice != null || row.sellingPrice != null
                InventoryQuickFilter.UNTRACKED -> row.stockHealth == StockHealth.UNTRACKED
            }
            if (!matchesQuick) return@filter false
            if (q.isNotEmpty()) {
                val hay = listOf(
                    row.title,
                    row.sharedName,
                    row.category,
                    row.partyName,
                    row.sourceContextName,
                    row.tags,
                    row.notes,
                    row.costRaw,
                    row.sellingRaw
                ).joinToString(" ").lowercase(Locale.getDefault())
                if (!hay.contains(q)) return@filter false
            }
            true
        }
        InventorySheetCalculator.sortInventoryRows(filtered, sortColumn)
    }

    val summary = remember(filteredAndSortedRows) {
        InventorySheetCalculator.computeInventorySummary(filteredAndSortedRows)
    }

    val horizontalTableScroll = rememberScrollState()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Ultra-Compact Header, Summary Strip & Single-Row Search/Filters
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (filteredAndSortedRows.size == allRows.size) {
                                    "Inventory (${allRows.size})"
                                } else {
                                    "Inventory (${filteredAndSortedRows.size}/${allRows.size})"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showAddDialog = true }
                                    .testTag("sheet_add_item_fab")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = "Add Stock Item",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Add",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showThresholdDialog = true },
                                modifier = Modifier.size(34.dp).testTag("sheet_threshold_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Tune,
                                    contentDescription = "Low Stock Threshold",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { isTableView = !isTableView },
                                modifier = Modifier.size(34.dp).testTag("sheet_toggle_view_button")
                            ) {
                                Icon(
                                    imageVector = if (isTableView) Icons.Rounded.ViewAgenda else Icons.Rounded.TableChart,
                                    contentDescription = if (isTableView) "Switch to Card View" else "Switch to Spreadsheet View",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    val csv = InventorySheetCalculator.buildInventoryCsv(
                                        rows = filteredAndSortedRows,
                                        summary = summary
                                    )
                                    ShareUtils.exportInventoryCsvFile(
                                        context = context,
                                        title = "ShopKeep Inventory Sheet (${filteredAndSortedRows.size} items)",
                                        csvContent = csv
                                    )
                                },
                                enabled = filteredAndSortedRows.isNotEmpty(),
                                modifier = Modifier.size(34.dp).testTag("sheet_export_csv_button")
                            ) {
                                Icon(
                                    Icons.Rounded.FileDownload,
                                    contentDescription = "Export CSV",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Compact Collapsible KPI Summary Strip
                    InventorySummaryCard(
                        summary = summary,
                        lowStockThreshold = uiState.inventoryLowStockThreshold,
                        expanded = showSummaryExpanded,
                        onToggleExpand = { showSummaryExpanded = !showSummaryExpanded },
                        onTapLowStock = {
                            quickFilter = if (quickFilter == InventoryQuickFilter.LOW_OR_OUT) {
                                InventoryQuickFilter.ALL
                            } else {
                                InventoryQuickFilter.LOW_OR_OUT
                            }
                        },
                        onTapThreshold = { showThresholdDialog = true }
                    )

                    // Slim Single-Line Search + Compact Sort
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = "Search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search item, party, cat, bill...",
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
                                            .testTag("sheet_search_input")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.size(22.dp)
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
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showSortMenu = true }
                                    .testTag("sheet_sort_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.SwapVert,
                                        contentDescription = "Sort sheet",
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = sortColumn.label.substringBefore(" "),
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                InventorySortColumn.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.label,
                                                fontWeight = if (option == sortColumn) FontWeight.Bold else FontWeight.Normal,
                                                color = if (option == sortColumn) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        },
                                        onClick = {
                                            sortColumn = option
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Single Slim Filter Strip (Source + Category + Party + Stock Filter)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            SheetCompactFilterPill(
                                label = "All (${allRows.size})",
                                selected = selectedSource == null && quickFilter == InventoryQuickFilter.ALL && selectedCategory == "All" && selectedParty == "All",
                                onClick = {
                                    selectedSource = null
                                    quickFilter = InventoryQuickFilter.ALL
                                    selectedCategory = "All"
                                    selectedParty = "All"
                                },
                                testTag = "sheet_source_all"
                            )
                        }
                        item {
                            Box {
                                SheetCompactFilterPill(
                                    label = if (selectedCategory == "All") "Cat: All ▾" else "Cat: $selectedCategory ▾",
                                    selected = selectedCategory != "All",
                                    onClick = { showCategoryMenu = true },
                                    testTag = "sheet_category_filter_chip"
                                )
                                DropdownMenu(
                                    expanded = showCategoryMenu,
                                    onDismissRequest = { showCategoryMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("All Categories") },
                                        onClick = {
                                            selectedCategory = "All"
                                            showCategoryMenu = false
                                        }
                                    )
                                    categoryOptions.forEach { cat ->
                                        DropdownMenuItem(
                                            text = { Text(cat) },
                                            onClick = {
                                                selectedCategory = cat
                                                showCategoryMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            Box {
                                SheetCompactFilterPill(
                                    label = if (selectedParty == "All") "Party: All ▾" else "Party: $selectedParty ▾",
                                    selected = selectedParty != "All",
                                    onClick = { showPartyMenu = true },
                                    testTag = "sheet_party_filter_chip"
                                )
                                DropdownMenu(
                                    expanded = showPartyMenu,
                                    onDismissRequest = { showPartyMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("All Parties") },
                                        onClick = {
                                            selectedParty = "All"
                                            showPartyMenu = false
                                        }
                                    )
                                    partyOptions.forEach { party ->
                                        DropdownMenuItem(
                                            text = { Text(party) },
                                            onClick = {
                                                selectedParty = party
                                                showPartyMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        items(InventorySource.entries) { src ->
                            val count = sourceCounts[src] ?: 0
                            SheetCompactFilterPill(
                                label = "${src.shortLabel} ($count)",
                                selected = selectedSource == src,
                                onClick = {
                                    selectedSource = if (selectedSource == src) null else src
                                },
                                testTag = "sheet_source_${src.name.lowercase()}"
                            )
                        }
                        items(InventoryQuickFilter.entries.filter { it != InventoryQuickFilter.ALL }) { filter ->
                            SheetCompactFilterPill(
                                label = filter.label,
                                selected = quickFilter == filter,
                                onClick = {
                                    quickFilter = if (quickFilter == filter) InventoryQuickFilter.ALL else filter
                                },
                                testTag = "sheet_filter_${filter.name.lowercase()}"
                            )
                        }
                    }
                }
            }

            if (filteredAndSortedRows.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = if (allRows.isEmpty()) {
                                "Your Inventory Sheet is ready"
                            } else {
                                "No matching stock rows"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (allRows.isEmpty()) {
                                "Tap + to add stock with cost price, selling price, pieces bought, and pieces left."
                            } else {
                                "Try clearing search or filter chips to view all ${allRows.size} inventory items."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (allRows.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    searchQuery = ""
                                    selectedSource = null
                                    quickFilter = InventoryQuickFilter.ALL
                                    selectedCategory = "All"
                                    selectedParty = "All"
                                }
                            ) {
                                Text("Reset Filters")
                            }
                        }
                    }
                }
            } else if (isTableView) {
                InventorySpreadsheetTable(
                    rows = filteredAndSortedRows,
                    summary = summary,
                    sortColumn = sortColumn,
                    horizontalScroll = horizontalTableScroll,
                    onSortChange = { sortColumn = it },
                    onEditRow = { editingRow = it },
                    onAdjustPiecesLeft = { row, delta ->
                        viewModel.adjustInventoryPiecesLeft(row, delta)
                    },
                    onZoomPhoto = { zoomPhotoRow = it }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("sheet_card_list"),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredAndSortedRows, key = { it.rowKey }) { row ->
                        InventoryRowCard(
                            row = row,
                            onEdit = { editingRow = row },
                            onAdjustLeft = { delta -> viewModel.adjustInventoryPiecesLeft(row, delta) },
                            onZoomPhoto = { zoomPhotoRow = row }
                        )
                    }
                }
            }
        }
    }

    editingRow?.let { targetRow ->
        InventoryRowEditDialog(
            existingRow = targetRow,
            categoryOptions = (viewModel.visibleChecklistCategories() +
                viewModel.visibleBillCategories(uiState) +
                viewModel.visibleSharedCategories() +
                categoryOptions).distinctBy { it.lowercase() },
            partyOptions = viewModel.distinctPartyNameOptions(uiState),
            tagOptions = viewModel.distinctTagOptions(uiState),
            bills = uiState.bills,
            sharedBoards = uiState.sharedChecklists,
            onAddParty = { viewModel.addCustomPartyName(it) },
            onEditParty = { oldVal, newVal -> viewModel.renamePartyName(oldVal, newVal) },
            onAddTag = { viewModel.addCustomTag(it) },
            onEditTag = { oldVal, newVal -> viewModel.renameTag(oldVal, newVal) },
            onDismiss = { editingRow = null },
            onSave = { _, _, title, sharedName, category, party, cost, sell, bought, left, stockDate, history, tags, notes ->
                viewModel.saveInventorySheetRow(
                    row = targetRow,
                    title = title,
                    sharedName = sharedName,
                    category = category,
                    partyName = party,
                    costPriceRaw = cost,
                    sellingPriceRaw = sell,
                    piecesBoughtRaw = bought,
                    piecesLeftRaw = left,
                    piecesLeftDate = stockDate,
                    piecesLeftHistory = history,
                    tags = tags,
                    notes = notes
                )
                editingRow = null
            },
            onRequestDelete = {
                deletingRow = targetRow
                editingRow = null
            }
        )
    }

    if (showAddDialog) {
        InventoryRowEditDialog(
            existingRow = null,
            categoryOptions = (viewModel.visibleChecklistCategories() +
                viewModel.visibleBillCategories(uiState) +
                viewModel.visibleSharedCategories() +
                categoryOptions).distinctBy { it.lowercase() },
            partyOptions = viewModel.distinctPartyNameOptions(uiState),
            tagOptions = viewModel.distinctTagOptions(uiState),
            bills = uiState.bills,
            sharedBoards = uiState.sharedChecklists,
            onAddParty = { viewModel.addCustomPartyName(it) },
            onEditParty = { oldVal, newVal -> viewModel.renamePartyName(oldVal, newVal) },
            onAddTag = { viewModel.addCustomTag(it) },
            onEditTag = { oldVal, newVal -> viewModel.renameTag(oldVal, newVal) },
            onDismiss = { showAddDialog = false },
            onSave = { targetSource, targetContainerId, title, sharedName, category, party, cost, sell, bought, left, _, _, tags, notes ->
                viewModel.addNewInventorySheetItem(
                    targetSource = targetSource,
                    targetContainerId = targetContainerId,
                    title = title,
                    sharedName = sharedName,
                    category = category,
                    partyName = party,
                    costPriceRaw = cost,
                    sellingPriceRaw = sell,
                    piecesBoughtRaw = bought,
                    piecesLeftRaw = left,
                    tags = tags,
                    notes = notes
                )
                showAddDialog = false
            },
            onRequestDelete = null
        )
    }

    deletingRow?.let { rowToDelete ->
        AlertDialog(
            onDismissRequest = { deletingRow = null },
            title = { Text("Remove Inventory Row?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove \"${rowToDelete.displayTitle}\" from ${rowToDelete.sourceContextName}?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteInventorySheetRow(rowToDelete)
                        deletingRow = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingRow = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showThresholdDialog) {
        LowStockThresholdDialog(
            currentThreshold = uiState.inventoryLowStockThreshold,
            onDismiss = { showThresholdDialog = false },
            onSave = { next ->
                viewModel.setInventoryLowStockThreshold(next)
                showThresholdDialog = false
            }
        )
    }

    zoomPhotoRow?.let { row ->
        SheetPhotoZoomDialog(
            row = row,
            onDismiss = { zoomPhotoRow = null }
        )
    }
}

@Composable
private fun SheetCompactFilterPill(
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
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 9.dp),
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
private fun InventorySummaryCard(
    summary: InventorySheetSummary,
    lowStockThreshold: Int,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onTapLowStock: () -> Unit,
    onTapThreshold: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusCountPill(
                        text = "${summary.inStockCount} In",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (summary.lowStockCount > 0 || summary.outOfStockCount > 0) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier.clickable { onTapLowStock() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (summary.lowStockCount > 0 || summary.outOfStockCount > 0) {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = "Low or out of stock alert",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Text(
                                text = "${summary.lowStockCount} Low • ${summary.outOfStockCount} Out",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (summary.lowStockCount > 0 || summary.outOfStockCount > 0) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.clickable { onTapThreshold() }
                    ) {
                        Text(
                            text = "<=$lowStockThreshold",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (!expanded) {
                        Text(
                            text = "Left:${summary.totalPiecesLeft} • Cost:${InventorySheetCalculator.formatCurrencyInr(summary.totalStockValueAtCost)} • Sell:${InventorySheetCalculator.formatCurrencyInr(summary.totalStockValueAtSell)} • Prof:${InventorySheetCalculator.formatCurrencyInr(summary.totalExpectedProfitLeft)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.clickable { onToggleExpand() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (expanded) "Less" else "Totals",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (expanded) "Collapse summary" else "Expand summary",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            if (expanded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SummaryMetricTile(
                        label = "Bought / Left / Sold",
                        value = "${summary.totalPiecesBought} / ${summary.totalPiecesLeft} / ${summary.totalPiecesSold}",
                        modifier = Modifier.weight(1.1f)
                    )
                    SummaryMetricTile(
                        label = "Cost Value",
                        value = InventorySheetCalculator.formatCurrencyInr(summary.totalStockValueAtCost),
                        modifier = Modifier.weight(0.95f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SummaryMetricTile(
                        label = "Sell Value",
                        value = InventorySheetCalculator.formatCurrencyInr(summary.totalStockValueAtSell),
                        modifier = Modifier.weight(0.95f)
                    )
                    val marginSuffix = (summary.weightedMarginPercent ?: summary.averageItemMarginPercent)
                        ?.let { " (${InventorySheetCalculator.formatPercent(it)})" }
                        .orEmpty()
                    SummaryMetricTile(
                        label = "Est. Profit Left",
                        value = "${InventorySheetCalculator.formatCurrencyInr(summary.totalExpectedProfitLeft)}$marginSuffix",
                        valueColor = if (summary.totalExpectedProfitLeft >= 0.0) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        modifier = Modifier.weight(1.1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatusCountPill(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun InventorySpreadsheetTable(
    rows: List<InventorySheetRow>,
    summary: InventorySheetSummary,
    sortColumn: InventorySortColumn,
    horizontalScroll: androidx.compose.foundation.ScrollState,
    onSortChange: (InventorySortColumn) -> Unit,
    onEditRow: (InventorySheetRow) -> Unit,
    onAdjustPiecesLeft: (InventorySheetRow, Int) -> Unit,
    onZoomPhoto: (InventorySheetRow) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("sheet_spreadsheet_table")
    ) {
        // Frozen Compact Column Header Row (priority: Item | Cost | Sell | Left | Profit)
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SortableHeaderCell(
                    title = "Item",
                    width = COL_ITEM_W,
                    isActive = sortColumn == InventorySortColumn.NAME_ASC || sortColumn == InventorySortColumn.NAME_DESC,
                    arrow = when (sortColumn) {
                        InventorySortColumn.NAME_ASC -> " ↑"
                        InventorySortColumn.NAME_DESC -> " ↓"
                        else -> ""
                    },
                    onClick = {
                        onSortChange(
                            if (sortColumn == InventorySortColumn.NAME_ASC) {
                                InventorySortColumn.NAME_DESC
                            } else {
                                InventorySortColumn.NAME_ASC
                            }
                        )
                    }
                )
                Row(
                    modifier = Modifier.horizontalScroll(horizontalScroll),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SortableHeaderCell(
                        title = "Cost",
                        width = COL_COST_W,
                        alignEnd = true,
                        isActive = sortColumn == InventorySortColumn.COST_ASC || sortColumn == InventorySortColumn.COST_DESC,
                        arrow = if (sortColumn == InventorySortColumn.COST_DESC) " ↓" else if (sortColumn == InventorySortColumn.COST_ASC) " ↑" else "",
                        onClick = {
                            onSortChange(
                                if (sortColumn == InventorySortColumn.COST_DESC) InventorySortColumn.COST_ASC else InventorySortColumn.COST_DESC
                            )
                        }
                    )
                    SortableHeaderCell(
                        title = "Sell",
                        width = COL_SELL_W,
                        alignEnd = true,
                        isActive = sortColumn == InventorySortColumn.SELL_ASC || sortColumn == InventorySortColumn.SELL_DESC,
                        arrow = if (sortColumn == InventorySortColumn.SELL_DESC) " ↓" else if (sortColumn == InventorySortColumn.SELL_ASC) " ↑" else "",
                        onClick = {
                            onSortChange(
                                if (sortColumn == InventorySortColumn.SELL_DESC) InventorySortColumn.SELL_ASC else InventorySortColumn.SELL_DESC
                            )
                        }
                    )
                    SortableHeaderCell(
                        title = "Left",
                        width = COL_LEFT_W,
                        alignCenter = true,
                        isActive = sortColumn == InventorySortColumn.LEFT_ASC || sortColumn == InventorySortColumn.LEFT_DESC,
                        arrow = if (sortColumn == InventorySortColumn.LEFT_ASC) " ↑" else if (sortColumn == InventorySortColumn.LEFT_DESC) " ↓" else "",
                        onClick = {
                            onSortChange(
                                if (sortColumn == InventorySortColumn.LEFT_ASC) InventorySortColumn.LEFT_DESC else InventorySortColumn.LEFT_ASC
                            )
                        }
                    )
                    SortableHeaderCell(
                        title = "Profit",
                        width = COL_PROFIT_W,
                        alignEnd = true,
                        isActive = sortColumn == InventorySortColumn.PROFIT_PCT_DESC || sortColumn == InventorySortColumn.PROFIT_PCT_ASC,
                        arrow = if (sortColumn == InventorySortColumn.PROFIT_PCT_DESC) " ↓" else if (sortColumn == InventorySortColumn.PROFIT_PCT_ASC) " ↑" else "",
                        onClick = {
                            onSortChange(
                                if (sortColumn == InventorySortColumn.PROFIT_PCT_DESC) InventorySortColumn.PROFIT_PCT_ASC else InventorySortColumn.PROFIT_PCT_DESC
                            )
                        }
                    )
                    SortableHeaderCell(
                        title = "Bought",
                        width = COL_BOUGHT_W,
                        alignEnd = true,
                        isActive = sortColumn == InventorySortColumn.BOUGHT_DESC,
                        arrow = if (sortColumn == InventorySortColumn.BOUGHT_DESC) " ↓" else "",
                        onClick = { onSortChange(InventorySortColumn.BOUGHT_DESC) }
                    )
                    SortableHeaderCell(
                        title = "Sold",
                        width = COL_SOLD_W,
                        alignEnd = true,
                        isActive = sortColumn == InventorySortColumn.SOLD_DESC,
                        arrow = if (sortColumn == InventorySortColumn.SOLD_DESC) " ↓" else "",
                        onClick = { onSortChange(InventorySortColumn.SOLD_DESC) }
                    )
                    HeaderCell(title = "Status", width = COL_STATUS_W, alignCenter = true)
                    SortableHeaderCell(
                        title = "CostVal",
                        width = COL_VAL_COST_W,
                        alignEnd = true,
                        isActive = sortColumn == InventorySortColumn.VALUE_COST_DESC,
                        arrow = if (sortColumn == InventorySortColumn.VALUE_COST_DESC) " ↓" else "",
                        onClick = { onSortChange(InventorySortColumn.VALUE_COST_DESC) }
                    )
                    SortableHeaderCell(
                        title = "SellVal",
                        width = COL_VAL_SELL_W,
                        alignEnd = true,
                        isActive = sortColumn == InventorySortColumn.VALUE_SELL_DESC,
                        arrow = if (sortColumn == InventorySortColumn.VALUE_SELL_DESC) " ↓" else "",
                        onClick = { onSortChange(InventorySortColumn.VALUE_SELL_DESC) }
                    )
                    HeaderCell(title = "Est.Prof", width = COL_EST_PROFIT_W, alignEnd = true)
                    HeaderCell(title = "Category", width = COL_CAT_W)
                    HeaderCell(title = "Party", width = COL_PARTY_W)
                    SortableHeaderCell(
                        title = "Date",
                        width = COL_DATE_W,
                        isActive = sortColumn == InventorySortColumn.UPDATED_DESC,
                        arrow = if (sortColumn == InventorySortColumn.UPDATED_DESC) " ↓" else "",
                        onClick = { onSortChange(InventorySortColumn.UPDATED_DESC) }
                    )
                    HeaderCell(title = "Notes", width = COL_NOTES_W)
                    HeaderCell(title = "Edit", width = COL_ACTION_W, alignCenter = true)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Scrollable Compact Sheet Rows
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            itemsIndexed(rows, key = { _, row -> row.rowKey }) { index, row ->
                val isAlt = index % 2 == 1
                Surface(
                    color = if (isAlt) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditRow(row) }
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Pinned Compact Item Cell
                        Row(
                            modifier = Modifier
                                .width(COL_ITEM_W)
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (row.thumbnailBase64.isNotBlank()) {
                                Base64Thumbnail(
                                    base64 = row.thumbnailBase64,
                                    contentDescription = row.displayTitle,
                                    size = 28.dp,
                                    onClick = { onZoomPhoto(row) }
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.displayTitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 12.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOfNotNull(
                                        row.source.shortLabel,
                                        row.category.takeIf { it.isNotBlank() }
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Horizontally Scrollable Compact Columns
                        Row(
                            modifier = Modifier.horizontalScroll(horizontalScroll),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextCell(
                                text = InventorySheetCalculator.formatCurrencyInr(row.costPrice)
                                    .let { if (it == "—" && row.costRaw.isNotBlank()) row.costRaw else it },
                                width = COL_COST_W,
                                alignEnd = true
                            )
                            TextCell(
                                text = InventorySheetCalculator.formatCurrencyInr(row.sellingPrice)
                                    .let { if (it == "—" && row.sellingRaw.isNotBlank()) row.sellingRaw else it },
                                width = COL_SELL_W,
                                alignEnd = true,
                                fontWeight = FontWeight.SemiBold
                            )
                            // Compact Interactive Pieces Left Stepper
                            Row(
                                modifier = Modifier
                                    .width(COL_LEFT_W)
                                    .padding(horizontal = 2.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clickable { onAdjustPiecesLeft(row, -1) }
                                        .testTag("sheet_dec_${row.itemId}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Remove,
                                            contentDescription = "Decrease pieces left",
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = row.piecesLeft?.toString()
                                        ?: row.leftRaw.ifBlank { "—" },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.width(30.dp)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clickable { onAdjustPiecesLeft(row, +1) }
                                        .testTag("sheet_inc_${row.itemId}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = "Increase pieces left",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                            // Profit Rs + %
                            Column(
                                modifier = Modifier
                                    .width(COL_PROFIT_W)
                                    .padding(horizontal = 4.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                val profitColor = when {
                                    (row.profitPerUnit ?: 0.0) > 0.0 -> MaterialTheme.colorScheme.tertiary
                                    (row.profitPerUnit ?: 0.0) < 0.0 -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                Text(
                                    text = InventorySheetCalculator.formatCurrencyInr(row.profitPerUnit),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = profitColor,
                                    maxLines = 1
                                )
                                Text(
                                    text = InventorySheetCalculator.formatPercent(row.profitPercent),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = profitColor,
                                    maxLines = 1
                                )
                            }
                            TextCell(
                                text = row.piecesBought?.toString()
                                    ?: row.boughtRaw.ifBlank { "—" },
                                width = COL_BOUGHT_W,
                                alignEnd = true
                            )
                            TextCell(
                                text = row.piecesSold?.toString() ?: "—",
                                width = COL_SOLD_W,
                                alignEnd = true
                            )
                            Box(
                                modifier = Modifier
                                    .width(COL_STATUS_W)
                                    .padding(horizontal = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                StockHealthBadge(row.stockHealth)
                            }
                            TextCell(
                                text = InventorySheetCalculator.formatCurrencyInr(row.stockValueAtCost),
                                width = COL_VAL_COST_W,
                                alignEnd = true
                            )
                            TextCell(
                                text = InventorySheetCalculator.formatCurrencyInr(row.stockValueAtSell),
                                width = COL_VAL_SELL_W,
                                alignEnd = true
                            )
                            TextCell(
                                text = InventorySheetCalculator.formatCurrencyInr(row.expectedProfitOnLeft),
                                width = COL_EST_PROFIT_W,
                                alignEnd = true,
                                color = when {
                                    (row.expectedProfitOnLeft ?: 0.0) > 0.0 -> MaterialTheme.colorScheme.tertiary
                                    (row.expectedProfitOnLeft ?: 0.0) < 0.0 -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                            TextCell(
                                text = row.category.ifBlank { "—" },
                                width = COL_CAT_W
                            )
                            TextCell(
                                text = row.partyName.ifBlank { "—" },
                                width = COL_PARTY_W
                            )
                            TextCell(
                                text = row.lastStockDate.ifBlank {
                                    InventorySheetCalculator.formatUpdatedDate(row.updatedAt)
                                }.ifBlank { "—" },
                                width = COL_DATE_W
                            )
                            TextCell(
                                text = row.notes.ifBlank { "—" },
                                width = COL_NOTES_W
                            )
                            Box(
                                modifier = Modifier.width(COL_ACTION_W),
                                contentAlignment = Alignment.Center
                            ) {
                                IconButton(
                                    onClick = { onEditRow(row) },
                                    modifier = Modifier.size(32.dp).testTag("sheet_edit_${row.itemId}")
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "Edit ${row.displayTitle}",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            }
        }

        // Unobstructed Slim Totals Footer Row
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TOTAL (${summary.totalItems})",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .width(COL_ITEM_W)
                        .padding(horizontal = 6.dp)
                )
                Row(
                    modifier = Modifier.horizontalScroll(horizontalScroll),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextCell(text = "${summary.itemsWithCost}", width = COL_COST_W, alignEnd = true, fontWeight = FontWeight.SemiBold)
                    TextCell(text = "${summary.itemsWithSell}", width = COL_SELL_W, alignEnd = true, fontWeight = FontWeight.SemiBold)
                    TextCell(
                        text = summary.totalPiecesLeft.toString(),
                        width = COL_LEFT_W,
                        alignCenter = true,
                        fontWeight = FontWeight.Bold
                    )
                    TextCell(
                        text = InventorySheetCalculator.formatPercent(
                            summary.weightedMarginPercent ?: summary.averageItemMarginPercent
                        ),
                        width = COL_PROFIT_W,
                        alignEnd = true,
                        fontWeight = FontWeight.Bold
                    )
                    TextCell(
                        text = summary.totalPiecesBought.toString(),
                        width = COL_BOUGHT_W,
                        alignEnd = true,
                        fontWeight = FontWeight.Bold
                    )
                    TextCell(
                        text = summary.totalPiecesSold.toString(),
                        width = COL_SOLD_W,
                        alignEnd = true,
                        fontWeight = FontWeight.Bold
                    )
                    TextCell(
                        text = "${summary.lowStockCount} Low",
                        width = COL_STATUS_W,
                        alignCenter = true,
                        fontWeight = FontWeight.Bold
                    )
                    TextCell(
                        text = InventorySheetCalculator.formatCurrencyInr(summary.totalStockValueAtCost),
                        width = COL_VAL_COST_W,
                        alignEnd = true,
                        fontWeight = FontWeight.Bold
                    )
                    TextCell(
                        text = InventorySheetCalculator.formatCurrencyInr(summary.totalStockValueAtSell),
                        width = COL_VAL_SELL_W,
                        alignEnd = true,
                        fontWeight = FontWeight.Bold
                    )
                    TextCell(
                        text = InventorySheetCalculator.formatCurrencyInr(summary.totalExpectedProfitLeft),
                        width = COL_EST_PROFIT_W,
                        alignEnd = true,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(Modifier.width(COL_CAT_W + COL_PARTY_W + COL_DATE_W + COL_NOTES_W + COL_ACTION_W))
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(
    title: String,
    width: Dp,
    alignEnd: Boolean = false,
    alignCenter: Boolean = false
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        textAlign = when {
            alignEnd -> TextAlign.End
            alignCenter -> TextAlign.Center
            else -> TextAlign.Start
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp, vertical = 6.dp)
    )
}

@Composable
private fun SortableHeaderCell(
    title: String,
    width: Dp,
    alignEnd: Boolean = false,
    alignCenter: Boolean = false,
    isActive: Boolean = false,
    arrow: String = "",
    onClick: () -> Unit
) {
    Text(
        text = "$title$arrow",
        style = MaterialTheme.typography.labelSmall,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer,
        textAlign = when {
            alignEnd -> TextAlign.End
            alignCenter -> TextAlign.Center
            else -> TextAlign.Start
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 6.dp)
    )
}

@Composable
private fun TextCell(
    text: String,
    width: Dp,
    alignEnd: Boolean = false,
    alignCenter: Boolean = false,
    fontWeight: FontWeight = FontWeight.Normal,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        fontSize = 11.sp,
        fontWeight = fontWeight,
        color = color,
        textAlign = when {
            alignEnd -> TextAlign.End
            alignCenter -> TextAlign.Center
            else -> TextAlign.Start
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}

@Composable
private fun StockHealthBadge(health: StockHealth) {
    val (bg, fg) = when (health) {
        StockHealth.IN_STOCK -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        StockHealth.LOW_STOCK -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        StockHealth.OUT_OF_STOCK -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        StockHealth.UNTRACKED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg
    ) {
        Text(
            text = health.label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun InventoryRowCard(
    row: InventorySheetRow,
    onEdit: () -> Unit,
    onAdjustLeft: (Int) -> Unit,
    onZoomPhoto: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (row.thumbnailBase64.isNotBlank()) {
                    Base64Thumbnail(
                        base64 = row.thumbnailBase64,
                        contentDescription = row.displayTitle,
                        size = 38.dp,
                        onClick = onZoomPhoto
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.displayTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(row.source.shortLabel)
                            if (row.category.isNotBlank()) append(" • ${row.category}")
                            if (row.partyName.isNotBlank()) append(" • ${row.partyName}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StockHealthBadge(row.stockHealth)
            }

            // Compact All-In-One Financial & Stock Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CardMetricBox(
                        label = "Cost",
                        value = InventorySheetCalculator.formatCurrencyInr(row.costPrice),
                        modifier = Modifier.weight(1f)
                    )
                    CardMetricBox(
                        label = "Sell",
                        value = InventorySheetCalculator.formatCurrencyInr(row.sellingPrice),
                        modifier = Modifier.weight(1f)
                    )
                    CardMetricBox(
                        label = "Margin",
                        value = row.profitPercent?.let { InventorySheetCalculator.formatPercent(it) }
                            ?: InventorySheetCalculator.formatCurrencyInr(row.profitPerUnit),
                        valueColor = if ((row.profitPerUnit ?: 0.0) >= 0.0) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Inline Left Stepper
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        IconButton(
                            onClick = { onAdjustLeft(-1) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease pieces left", modifier = Modifier.size(14.dp))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = row.piecesLeft?.toString() ?: "—",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Left",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onAdjustLeft(+1) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase pieces left", modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }

            if (row.piecesBought != null || row.piecesSold != null || row.stockValueAtSell != null) {
                Text(
                    text = listOfNotNull(
                        row.piecesBought?.let { "Bought: $it" },
                        row.piecesSold?.let { "Sold: $it" },
                        row.stockValueAtCost?.let { "CostVal: ${InventorySheetCalculator.formatCurrencyInr(it)}" },
                        row.stockValueAtSell?.let { "SellVal: ${InventorySheetCalculator.formatCurrencyInr(it)}" },
                        row.notes.takeIf { it.isNotBlank() }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CardMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun Base64Thumbnail(
    base64: String,
    contentDescription: String,
    size: Dp,
    onClick: () -> Unit
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, base64) {
        value = withContext(Dispatchers.Default) {
            ImageUtils.decodeBitmapFromBase64(base64, maxDimension = 160)?.asImageBitmap()
        }
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Rounded.Inventory2,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(size * 0.5f)
            )
        }
    }
}

@Composable
private fun InventoryRowEditDialog(
    existingRow: InventorySheetRow?,
    categoryOptions: List<String>,
    partyOptions: List<String>,
    tagOptions: List<String>,
    bills: List<com.example.data.model.ShopBill>,
    sharedBoards: List<com.example.data.model.SharedChecklist>,
    onAddParty: (String) -> Unit,
    onEditParty: (String, String) -> Unit,
    onAddTag: (String) -> Unit,
    onEditTag: (String, String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        targetSource: InventorySource,
        targetContainerId: String,
        title: String,
        sharedName: String,
        category: String,
        partyName: String,
        costPrice: String,
        sellingPrice: String,
        piecesBought: String,
        piecesLeft: String,
        stockDate: String,
        history: List<PiecesLeftEntry>,
        tags: String,
        notes: String
    ) -> Unit,
    onRequestDelete: (() -> Unit)?
) {
    var targetSource by remember { mutableStateOf(existingRow?.source ?: InventorySource.CHECKLIST) }
    var selectedBillId by remember { mutableStateOf(bills.firstOrNull()?.id.orEmpty()) }
    var selectedBoardCode by remember { mutableStateOf(sharedBoards.firstOrNull()?.shareCode.orEmpty()) }

    var title by remember { mutableStateOf(existingRow?.title.orEmpty()) }
    var sharedName by remember { mutableStateOf(existingRow?.sharedName.orEmpty()) }
    var category by remember { mutableStateOf(existingRow?.category ?: "General Stock") }
    var partyName by remember { mutableStateOf(existingRow?.partyName.orEmpty()) }
    var costPrice by remember { mutableStateOf(existingRow?.costRaw.orEmpty()) }
    var sellingPrice by remember { mutableStateOf(existingRow?.sellingRaw.orEmpty()) }
    var piecesBought by remember { mutableStateOf(existingRow?.boughtRaw.orEmpty()) }
    var piecesLeft by remember { mutableStateOf(existingRow?.leftRaw.orEmpty()) }
    var stockDate by remember {
        mutableStateOf(
            existingRow?.lastStockDate?.takeIf { it.isNotBlank() } ?: currentStockDateString()
        )
    }
    var history by remember { mutableStateOf(existingRow?.piecesLeftHistory.orEmpty()) }
    var tags by remember { mutableStateOf(existingRow?.tags.orEmpty()) }
    var notes by remember { mutableStateOf(existingRow?.notes.orEmpty()) }

    val parsedCost = remember(costPrice) { InventorySheetCalculator.parseNumericAmount(costPrice) }
    val parsedSell = remember(sellingPrice) { InventorySheetCalculator.parseNumericAmount(sellingPrice) }
    val parsedBought = remember(piecesBought) { InventorySheetCalculator.parseQuantityInt(piecesBought) }
    val parsedLeft = remember(piecesLeft) { InventorySheetCalculator.parseQuantityInt(piecesLeft) }

    val liveProfitUnit = if (parsedCost != null && parsedSell != null) parsedSell - parsedCost else null
    val liveMarginPct = if (parsedCost != null && parsedSell != null && parsedCost > 0.0) {
        ((parsedSell - parsedCost) / parsedCost) * 100.0
    } else null
    val liveSold = if (parsedBought != null && parsedLeft != null) (parsedBought - parsedLeft).coerceAtLeast(0) else null
    val liveStockCostVal = if (parsedCost != null && (parsedLeft ?: parsedBought) != null) {
        parsedCost * (parsedLeft ?: parsedBought)!!
    } else null
    val liveStockSellVal = if (parsedSell != null && (parsedLeft ?: parsedBought) != null) {
        parsedSell * (parsedLeft ?: parsedBought)!!
    } else null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp)
                .testTag("sheet_edit_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (existingRow == null) "Add Inventory Item" else "Edit Inventory Row",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = existingRow?.sourceContextName ?: "Saves directly to ShopKeep cloud",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (onRequestDelete != null) {
                        IconButton(onClick = onRequestDelete) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete item",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close dialog")
                    }
                }
                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (existingRow == null) {
                        Text(
                            text = "Save To",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = targetSource == InventorySource.CHECKLIST,
                                onClick = { targetSource = InventorySource.CHECKLIST },
                                label = { Text("Stock Checklist") }
                            )
                            if (bills.isNotEmpty()) {
                                FilterChip(
                                    selected = targetSource == InventorySource.BILL_ARTICLE,
                                    onClick = { targetSource = InventorySource.BILL_ARTICLE },
                                    label = { Text("Bill") }
                                )
                            }
                            if (sharedBoards.isNotEmpty()) {
                                FilterChip(
                                    selected = targetSource == InventorySource.SHARED_BOARD,
                                    onClick = { targetSource = InventorySource.SHARED_BOARD },
                                    label = { Text("Board") }
                                )
                            }
                        }
                        if (targetSource == InventorySource.BILL_ARTICLE && bills.isNotEmpty()) {
                            var expandBillPicker by remember { mutableStateOf(false) }
                            val chosenBill = bills.firstOrNull { it.id == selectedBillId } ?: bills.first()
                            Box {
                                OutlinedButton(
                                    onClick = { expandBillPicker = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Bill: ${chosenBill.title.ifBlank { "Untitled Bill" }}")
                                    Spacer(Modifier.weight(1f))
                                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                                }
                                DropdownMenu(
                                    expanded = expandBillPicker,
                                    onDismissRequest = { expandBillPicker = false }
                                ) {
                                    bills.forEach { bill ->
                                        DropdownMenuItem(
                                            text = { Text("${bill.title.ifBlank { "Bill" }} (${bill.partyName.ifBlank { bill.category }})") },
                                            onClick = {
                                                selectedBillId = bill.id
                                                if (partyName.isBlank() && bill.partyName.isNotBlank()) {
                                                    partyName = bill.partyName
                                                }
                                                if (category == "General Stock" && bill.category.isNotBlank()) {
                                                    category = bill.category
                                                }
                                                expandBillPicker = false
                                            }
                                        )
                                    }
                                }
                            }
                        } else if (targetSource == InventorySource.SHARED_BOARD && sharedBoards.isNotEmpty()) {
                            var expandBoardPicker by remember { mutableStateOf(false) }
                            val chosenBoard = sharedBoards.firstOrNull {
                                it.shareCode.equals(selectedBoardCode, ignoreCase = true)
                            } ?: sharedBoards.first()
                            Box {
                                OutlinedButton(
                                    onClick = { expandBoardPicker = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Board: ${chosenBoard.title}")
                                    Spacer(Modifier.weight(1f))
                                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                                }
                                DropdownMenu(
                                    expanded = expandBoardPicker,
                                    onDismissRequest = { expandBoardPicker = false }
                                ) {
                                    sharedBoards.forEach { board ->
                                        DropdownMenuItem(
                                            text = { Text(board.title) },
                                            onClick = {
                                                selectedBoardCode = board.shareCode
                                                expandBoardPicker = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Item / Article Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheet_dialog_title_input")
                    )

                    if (existingRow?.source != InventorySource.BILL_ARTICLE && targetSource != InventorySource.BILL_ARTICLE) {
                        OutlinedTextField(
                            value = sharedName,
                            onValueChange = { sharedName = it },
                            label = { Text("Shared / Customer Code Name (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = costPrice,
                            onValueChange = { costPrice = it },
                            label = { Text("Cost Price (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sheet_dialog_cost_input")
                        )
                        OutlinedTextField(
                            value = sellingPrice,
                            onValueChange = { sellingPrice = it },
                            label = { Text("Selling Price (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sheet_dialog_sell_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = piecesBought,
                            onValueChange = { piecesBought = it },
                            label = { Text("Pieces Bought") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sheet_dialog_bought_input")
                        )
                        OutlinedTextField(
                            value = piecesLeft,
                            onValueChange = { nextLeft ->
                                piecesLeft = nextLeft
                                if (nextLeft.isNotBlank() && stockDate.isBlank()) {
                                    stockDate = currentStockDateString()
                                }
                            },
                            label = { Text("Pieces Left") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sheet_dialog_left_input")
                        )
                    }

                    // Live Auto-Calculated Margin & Stock Valuation Card
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Live Inventory Calculation",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Profit/pc: ${InventorySheetCalculator.formatCurrencyInr(liveProfitUnit)}  •  Margin: ${InventorySheetCalculator.formatPercent(liveMarginPct)}  •  Sold: ${liveSold ?: "—"}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Stock Val (Cost): ${InventorySheetCalculator.formatCurrencyInr(liveStockCostVal)}  •  Sell Val: ${InventorySheetCalculator.formatCurrencyInr(liveStockSellVal)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    EditableOptionDropdownField(
                        value = category,
                        onValueChange = { category = it },
                        label = "Category",
                        entityLabel = "Category",
                        options = categoryOptions,
                        testTag = "sheet_dialog_category"
                    )

                    EditableOptionDropdownField(
                        value = partyName,
                        onValueChange = { partyName = it },
                        label = "Party / Supplier",
                        entityLabel = "Party Name",
                        options = partyOptions,
                        onAddOption = onAddParty,
                        onEditOption = onEditParty,
                        testTag = "sheet_dialog_party"
                    )

                    EditableOptionDropdownField(
                        value = tags,
                        onValueChange = { tags = it },
                        label = "Tags (comma-separated)",
                        entityLabel = "Tag",
                        options = tagOptions,
                        isMultiToken = true,
                        onAddOption = onAddTag,
                        onEditOption = onEditTag,
                        testTag = "sheet_dialog_tags"
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes / Rack / Size / Colour") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (existingRow != null || piecesLeft.isNotBlank()) {
                        OutlinedTextField(
                            value = stockDate,
                            onValueChange = { stockDate = it },
                            label = { Text("Stock Count Date") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        PiecesLeftHistoryTable(
                            entries = appendPiecesLeftEntryIfChanged(
                                history = history,
                                piecesLeft = piecesLeft,
                                piecesLeftDate = stockDate
                            ),
                            onHistoryChange = { updated ->
                                history = updated
                                updated.lastOrNull()?.let { latest ->
                                    if (latest.piecesLeft.isNotBlank()) piecesLeft = latest.piecesLeft
                                    if (latest.date.isNotBlank()) stockDate = latest.date
                                }
                            }
                        )
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val containerId = when (targetSource) {
                                InventorySource.BILL_ARTICLE -> selectedBillId
                                InventorySource.SHARED_BOARD -> selectedBoardCode
                                else -> ""
                            }
                            onSave(
                                targetSource,
                                containerId,
                                title,
                                sharedName,
                                category,
                                partyName,
                                costPrice,
                                sellingPrice,
                                piecesBought,
                                piecesLeft,
                                stockDate,
                                history,
                                tags,
                                notes
                            )
                        },
                        enabled = title.isNotBlank(),
                        modifier = Modifier.testTag("sheet_dialog_save_button")
                    ) {
                        Text(if (existingRow == null) "Add to Sheet" else "Save Changes")
                    }
                }
            }
        }
    }
}

@Composable
private fun LowStockThresholdDialog(
    currentThreshold: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var draft by remember { mutableStateOf(currentThreshold.toString()) }
    var selectedPreset by remember { mutableIntStateOf(currentThreshold) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Low Stock Alert Threshold", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Highlight items as \"Low Stock\" when Pieces Left is at or below this count:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 2, 3, 5, 10).forEach { preset ->
                        FilterChip(
                            selected = selectedPreset == preset,
                            onClick = {
                                selectedPreset = preset
                                draft = preset.toString()
                            },
                            label = { Text("$preset") }
                        )
                    }
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { input ->
                        draft = input.filter { it.isDigit() }
                        selectedPreset = draft.toIntOrNull() ?: -1
                    },
                    label = { Text("Pieces Threshold (min 1)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = (draft.toIntOrNull() ?: currentThreshold).coerceIn(1, 500)
                    onSave(value)
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SheetPhotoZoomDialog(
    row: InventorySheetRow,
    onDismiss: () -> Unit
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, row.thumbnailBase64) {
        value = withContext(Dispatchers.Default) {
            ImageUtils.decodeBitmapFromBase64(row.thumbnailBase64, maxDimension = 1024)?.asImageBitmap()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(row.displayTitle, fontWeight = FontWeight.Bold, maxLines = 2) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = row.displayTitle,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
                Text(
                    text = "Cost: ${InventorySheetCalculator.formatCurrencyInr(row.costPrice)}  •  Sell: ${InventorySheetCalculator.formatCurrencyInr(row.sellingPrice)}  •  Left: ${row.piecesLeft ?: "—"}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
