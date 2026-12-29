package com.example.ui.bills

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BillArticlePhoto
import com.example.data.model.CategorySortHelper
import com.example.data.model.ChecklistItemSortOption
import com.example.data.model.ShopBill
import com.example.data.model.finalizePiecesLeftHistory
import com.example.data.model.latestPiecesSnapshot
import com.example.data.model.resolveDisplayProfitPercentage
import com.example.ui.checklist.DraftMultiPhoto
import com.example.ui.checklist.EditableCategoryEntry
import com.example.ui.checklist.ImageFooterDetails
import com.example.ui.checklist.ManageCategoriesDialog
import com.example.ui.checklist.MultiPhotoUploadDialog
import com.example.ui.checklist.SmartPhotoSourceDialog
import com.example.ui.checklist.formatPiecesLeftSummary
import com.example.ui.components.DeviceAlbumBrowser
import com.example.ui.components.ImageEditorDialog
import com.example.ui.components.ImageUtils
import com.example.ui.components.rememberSmartBitmap
import com.example.ui.components.resolveBitmapSuspend
import com.example.ui.components.NativeGalleryPicker
import com.example.ui.components.PickerPhotoItem
import com.example.ui.components.UploadedPhotoLibrary
import com.example.ui.components.rememberNativeGalleryPickerLauncher
import com.example.viewmodel.ShopKeepUiState
import com.example.viewmodel.TaskViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

private enum class BillPickTarget {
    DRAFT_BILL_PHOTO,
    DRAFT_BILL_ARTICLES,
    EXISTING_BILL_ARTICLES,
    APPEND_TO_ARTICLE
}

private enum class BillEditorTarget {
    DRAFT_BILL_PHOTO,
    DETAIL_BILL_PHOTO,
    DRAFT_ARTICLE_PHOTO,
    EXISTING_ARTICLE_PHOTO
}

private data class ZoomPhotoRequest(
    val title: String,
    val subtitle: String,
    val bitmap: Bitmap,
    val footerDetails: List<Pair<String, String>> = emptyList(),
    val onCrop: (() -> Unit)? = null
)

private const val UNASSIGNED_PARTY_KEY = "__unassigned__"
private const val MAX_VISIBLE_BILL_CARD_ARTICLES = 15
private const val MAX_BILL_ARTICLE_PICK_SELECTION = 50

private data class PartyBillGroup(
    val key: String,
    val displayName: String,
    val isNamedParty: Boolean,
    val bills: List<ShopBill>
)

private fun clubBillsByParty(bills: List<ShopBill>): List<PartyBillGroup> {
    if (bills.isEmpty()) return emptyList()
    val grouped = linkedMapOf<String, MutableList<ShopBill>>()
    val displayByKey = linkedMapOf<String, String>()

    bills.forEach { bill ->
        val trimmed = bill.partyName.trim()
        val key = if (trimmed.isEmpty()) UNASSIGNED_PARTY_KEY else trimmed.lowercase(Locale.getDefault())
        if (!displayByKey.containsKey(key)) {
            displayByKey[key] = if (trimmed.isEmpty()) "No Party Assigned" else trimmed
        }
        grouped.getOrPut(key) { mutableListOf() }.add(bill)
    }

    val namedKeys = grouped.keys
        .filter { it != UNASSIGNED_PARTY_KEY }
        .sortedWith { k1, k2 ->
            CategorySortHelper.compareNaturally(
                displayByKey[k1].orEmpty(),
                displayByKey[k2].orEmpty()
            )
        }

    val orderedKeys = if (grouped.containsKey(UNASSIGNED_PARTY_KEY)) {
        namedKeys + UNASSIGNED_PARTY_KEY
    } else {
        namedKeys
    }

    return orderedKeys.map { key ->
        PartyBillGroup(
            key = key,
            displayName = displayByKey[key].orEmpty(),
            isNamedParty = key != UNASSIGNED_PARTY_KEY,
            bills = grouped[key].orEmpty()
        )
    }
}

@Composable
fun BillsScreen(
    uiState: ShopKeepUiState,
    viewModel: TaskViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState.bills) {
        viewModel.loadAllBillArticles(uiState.bills, force = false)
    }

    var selectedCategory by rememberSaveable { mutableStateOf("All") }
    var selectedParty by rememberSaveable { mutableStateOf("All") }
    var showPartyFilterMenu by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isGroupedByCategory by rememberSaveable { mutableStateOf(false) }
    var isClubbedByParty by rememberSaveable { mutableStateOf(false) }
    var collapsedCategoryKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var collapsedPartyKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showManageCategoriesDialog by remember { mutableStateOf(false) }
    var showShareBillsDialog by remember { mutableStateOf(false) }
    var showSharedWithMeDialog by remember { mutableStateOf(false) }
    var moveNewCategoryBillTarget by remember { mutableStateOf<ShopBill?>(null) }
    var assignNewPartyBillTarget by remember { mutableStateOf<ShopBill?>(null) }
    var renamePartyTarget by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var isPreparingPhotos by remember { mutableStateOf(false) }

    var showAddEditDialog by rememberSaveable { mutableStateOf(false) }
    var draftInitialCategory by rememberSaveable { mutableStateOf("Suits") }
    var draftInitialParty by rememberSaveable { mutableStateOf("") }
    var editingBillId by rememberSaveable { mutableStateOf<String?>(null) }
    var draftBillImageBase64 by remember { mutableStateOf("") }
    var draftBillArticles by remember { mutableStateOf<List<DraftBillArticle>>(emptyList()) }

    var viewingBillId by rememberSaveable { mutableStateOf<String?>(null) }
    var viewingArticlePair by remember { mutableStateOf<Pair<String, BillArticlePhoto>?>(null) }
    var deletingBillTarget by remember { mutableStateOf<ShopBill?>(null) }
    var reorderArticlesBillTarget by remember { mutableStateOf<ShopBill?>(null) }
    var zoomRequest by remember { mutableStateOf<ZoomPhotoRequest?>(null) }

    var pendingExistingBillId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingExistingBillArticleDrafts by remember { mutableStateOf<List<DraftMultiPhoto>>(emptyList()) }

    var showSmartPhotoSourceDialog by remember { mutableStateOf(false) }
    var pickTarget by rememberSaveable { mutableStateOf(BillPickTarget.DRAFT_BILL_PHOTO) }
    var albumRefreshKey by remember { mutableIntStateOf(0) }

    var editorBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var editorTarget by remember { mutableStateOf<BillEditorTarget?>(null) }
    var editorTargetDraftArticleId by remember { mutableStateOf<String?>(null) }
    var editorTargetBill by remember { mutableStateOf<ShopBill?>(null) }
    var editorTargetArticle by remember { mutableStateOf<BillArticlePhoto?>(null) }
    var editorTargetArticlePhotoIndex by remember { mutableIntStateOf(0) }
    var appendingBillId by rememberSaveable { mutableStateOf<String?>(null) }
    var appendingArticleId by rememberSaveable { mutableStateOf<String?>(null) }

    var showArticleSortMenu by remember { mutableStateOf(false) }

    val activeSharedBundle = uiState.activeSharedBillBundle
    val isViewingShared = activeSharedBundle != null
    val activeBills = activeSharedBundle?.bills ?: uiState.bills
    val rawArticlesByBillId = activeSharedBundle?.articlesByBillId ?: uiState.billArticlesByBillId
    val activeArticlesByBillId = remember(rawArticlesByBillId, uiState.billArticleSortOption) {
        rawArticlesByBillId.mapValues { (_, list) ->
            CategorySortHelper.sortItemsByOption(
                items = list,
                sortOption = uiState.billArticleSortOption,
                titleOf = { it.title },
                priceOf = { it.price },
                orderIndexOf = { it.sortOrder },
                createdAtOf = { it.createdAt }
            )
        }
    }
    val editingBill = editingBillId?.let { id -> uiState.bills.firstOrNull { it.id == id } }
    val pendingExistingBillForArticles = pendingExistingBillId?.let { id ->
        activeBills.firstOrNull { it.id == id } ?: uiState.bills.firstOrNull { it.id == id }
    }

    val availableCategories = remember(
        activeSharedBundle,
        activeBills,
        uiState.customBillCategories,
        uiState.billCategorySortOption
    ) {
        if (activeSharedBundle != null) {
            activeBills.map { it.category.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase(Locale.getDefault()) }
                .sortedWith { a, b -> CategorySortHelper.compareNaturally(a, b) }
        } else {
            viewModel.visibleBillCategories(uiState)
        }
    }

    val allParties = remember(activeSharedBundle, activeBills) {
        if (activeSharedBundle != null) {
            activeBills.map { it.partyName.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase(Locale.getDefault()) }
                .sortedWith { a, b -> CategorySortHelper.compareNaturally(a, b) }
        } else {
            viewModel.distinctBillParties(uiState, "All")
        }
    }

    val dropdownParties = remember(
        activeSharedBundle,
        activeBills,
        uiState.customPartyNames,
        uiState.checklistItems,
        uiState.activeSharedItems,
        uiState.sharedBoardItemsCache,
        uiState.photos,
        uiState.bills,
        uiState.billArticlesByBillId
    ) {
        if (activeSharedBundle != null) allParties else viewModel.distinctPartyNameOptions(uiState)
    }

    val tagOptions = remember(
        uiState.customTags,
        uiState.checklistItems,
        uiState.activeSharedItems,
        uiState.sharedBoardItemsCache,
        uiState.photos,
        uiState.bills,
        uiState.billArticlesByBillId
    ) {
        viewModel.distinctTagOptions(uiState)
    }

    val scopedBillsByCategory = remember(activeBills, selectedCategory) {
        if (selectedCategory == "All") {
            activeBills
        } else {
            activeBills.filter { it.category.equals(selectedCategory, ignoreCase = true) }
        }
    }

    val scopedParties = remember(activeSharedBundle, activeBills, selectedCategory) {
        if (activeSharedBundle != null) {
            scopedBillsByCategory.map { it.partyName.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase(Locale.getDefault()) }
                .sortedWith { a, b -> CategorySortHelper.compareNaturally(a, b) }
        } else {
            viewModel.distinctBillParties(uiState, selectedCategory)
        }
    }

    val unassignedInScopeCount = remember(scopedBillsByCategory) {
        scopedBillsByCategory.count { it.partyName.isBlank() }
    }

    val uploadedLibraryEntries by produceState(
        initialValue = emptyList<com.example.ui.components.LibraryPhotoEntry>(),
        showSmartPhotoSourceDialog,
        uiState.photos,
        uiState.checklistItems,
        uiState.sharedChecklists,
        uiState.sharedBoardItemsCache,
        uiState.activeSharedCode,
        uiState.activeSharedItems,
        uiState.bills,
        uiState.billArticlesByBillId
    ) {
        if (!showSmartPhotoSourceDialog) {
            value = emptyList()
        } else {
            value = withContext(Dispatchers.Default) {
                UploadedPhotoLibrary.collectEntries(
                    shopPhotos = uiState.photos,
                    stockItems = uiState.checklistItems,
                    sharedBoards = uiState.sharedChecklists,
                    sharedBoardItemsByCode = uiState.sharedBoardItemsCache,
                    activeSharedCode = uiState.activeSharedCode,
                    activeSharedItems = uiState.activeSharedItems,
                    bills = uiState.bills,
                    billArticlesByBillId = uiState.billArticlesByBillId
                )
            }
        }
    }

    val filteredBills = remember(
        activeBills,
        activeArticlesByBillId,
        selectedCategory,
        selectedParty,
        searchQuery
    ) {
        val q = searchQuery.trim()
        activeBills
            .filter { bill ->
                selectedCategory == "All" || bill.category.equals(selectedCategory, ignoreCase = true)
            }
            .filter { bill ->
                when (selectedParty) {
                    "All" -> true
                    UNASSIGNED_PARTY_KEY -> bill.partyName.isBlank()
                    else -> bill.partyName.trim().equals(selectedParty, ignoreCase = true)
                }
            }
            .filter { bill ->
                if (q.isBlank()) return@filter true
                val articles = activeArticlesByBillId[bill.id].orEmpty()
                bill.title.contains(q, ignoreCase = true) ||
                    bill.partyName.contains(q, ignoreCase = true) ||
                    bill.billNumber.contains(q, ignoreCase = true) ||
                    bill.category.contains(q, ignoreCase = true) ||
                    bill.totalAmount.contains(q, ignoreCase = true) ||
                    bill.tags.contains(q, ignoreCase = true) ||
                    bill.notes.contains(q, ignoreCase = true) ||
                    articles.any { art ->
                        art.title.contains(q, ignoreCase = true) ||
                            art.partyName.contains(q, ignoreCase = true) ||
                            art.price.contains(q, ignoreCase = true) ||
                            art.quantity.contains(q, ignoreCase = true) ||
                            art.profitPercentage.contains(q, ignoreCase = true) ||
                            art.piecesLeft.contains(q, ignoreCase = true) ||
                            art.piecesLeftDate.contains(q, ignoreCase = true) ||
                            art.piecesLeftHistory.any { entry ->
                                entry.date.contains(q, ignoreCase = true) ||
                                    entry.piecesLeft.contains(q, ignoreCase = true)
                            } ||
                            art.tags.contains(q, ignoreCase = true) ||
                            art.notes.contains(q, ignoreCase = true)
                    }
            }
            .sortedWith(
                Comparator { a, b ->
                    val cmp = CategorySortHelper.compareNaturally(a.title, b.title)
                    if (cmp != 0) cmp else b.createdAt.compareTo(a.createdAt)
                }
            )
    }

    fun applyPickedEncoded(items: List<Pair<String, String>>) {
        if (items.isEmpty()) {
            Toast.makeText(context, "Could not load selected photo(s)", Toast.LENGTH_SHORT).show()
            return
        }
        when (pickTarget) {
            BillPickTarget.DRAFT_BILL_PHOTO -> {
                val firstB64 = items.first().second
                scope.launch {
                    val bmp = resolveBitmapSuspend(context, firstB64)
                    if (bmp != null) {
                        editorTarget = BillEditorTarget.DRAFT_BILL_PHOTO
                        editorBitmap = bmp
                    } else {
                        draftBillImageBase64 = firstB64
                    }
                }
            }
            BillPickTarget.DRAFT_BILL_ARTICLES -> {
                val baseCat = editingBill?.category
                    ?: if (selectedCategory != "All") selectedCategory else "Suits"
                val baseParty = editingBill?.partyName ?: ""
                val newDrafts = items.mapIndexed { idx, (name, b64) ->
                    DraftBillArticle(
                        localId = UUID.randomUUID().toString(),
                        title = name.ifBlank { "Article ${draftBillArticles.size + idx + 1}" },
                        partyName = baseParty,
                        category = baseCat,
                        imageBase64 = b64
                    )
                }
                draftBillArticles = draftBillArticles + newDrafts
            }
            BillPickTarget.EXISTING_BILL_ARTICLES -> {
                val multi = items.mapIndexed { idx, (name, b64) ->
                    DraftMultiPhoto(
                        id = UUID.randomUUID().toString(),
                        base64 = b64,
                        displayName = name.ifBlank { "Article ${idx + 1}" }
                    )
                }
                pendingExistingBillArticleDrafts = pendingExistingBillArticleDrafts + multi
            }
            BillPickTarget.APPEND_TO_ARTICLE -> {
                val targetBillId = appendingBillId
                val targetArtId = appendingArticleId
                if (targetBillId != null && targetArtId != null) {
                    val latestArt = activeArticlesByBillId[targetBillId]?.firstOrNull { it.id == targetArtId }
                    if (latestArt != null) {
                        val merged = latestArt.allImagesBase64() + items.map { it.second }
                        val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(merged)
                        val updated = latestArt.copy(imageBase64 = primaryImg, extraImagesBase64 = extraImgs)
                        viewModel.upsertBillArticle(targetBillId, updated)
                        viewingArticlePair = targetBillId to updated
                    }
                    appendingBillId = null
                    appendingArticleId = null
                }
            }
        }
    }

    fun handleSelectedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            isPreparingPhotos = true
            val encoded = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    try {
                        val isBillScan = pickTarget == BillPickTarget.DRAFT_BILL_PHOTO
                        val maxDim = if (isBillScan) 1440 else 800
                        val width = if (isBillScan) 960 else 560
                        val quality = if (isBillScan) 80 else 70
                        val bmp = ImageUtils.decodeBitmapFromUri(context, uri, maxDimension = maxDim)
                        bmp?.let {
                            val b64 = ImageUtils.encodeToBase64(it, maxWidth = width, quality = quality)
                            if (!it.isRecycled) it.recycle()
                            val name = DeviceAlbumBrowser.queryDisplayName(context, uri)
                            if (b64.isNotBlank()) name to b64 else null
                        }
                    } catch (_: Throwable) {
                        null
                    }
                }
            }
            isPreparingPhotos = false
            if (encoded.isNotEmpty() && encoded.size < uris.size) {
                Toast.makeText(
                    context,
                    "Loaded ${encoded.size} of ${uris.size} selected photo(s)",
                    Toast.LENGTH_SHORT
                ).show()
            }
            applyPickedEncoded(encoded)
        }
    }

    fun handlePickedBrowserPhotos(picked: List<PickerPhotoItem>) {
        if (picked.isEmpty()) return
        scope.launch {
            isPreparingPhotos = true
            val encoded = withContext(Dispatchers.IO) {
                picked.mapNotNull { item ->
                    val resolved = when {
                        item.base64.isNotBlank() -> item.base64
                        item.uri != null -> {
                            val bmp = ImageUtils.decodeBitmapFromUri(context, item.uri, maxDimension = 1024)
                            bmp?.let { ImageUtils.encodeToBase64(it, maxWidth = 680, quality = 72) } ?: ""
                        }
                        else -> ""
                    }
                    if (resolved.isNotBlank()) item.displayName to resolved else null
                }
            }
            isPreparingPhotos = false
            applyPickedEncoded(encoded)
        }
    }

    val singlePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) handleSelectedUris(listOf(uri)) }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris -> handleSelectedUris(uris) }

    val fileSearchPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val list = if (pickTarget == BillPickTarget.DRAFT_BILL_PHOTO) uris.take(1) else uris
        handleSelectedUris(list)
    }

    val nativeGalleryPicker = rememberNativeGalleryPickerLauncher(
        maxSelection = MAX_BILL_ARTICLE_PICK_SELECTION
    ) { uris ->
        val list = if (pickTarget == BillPickTarget.DRAFT_BILL_PHOTO) uris.take(1) else uris
        handleSelectedUris(list)
    }

    val linkAlbumFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            DeviceAlbumBrowser.savePersistedTreeUri(context, treeUri)
            albumRefreshKey += 1
        }
    }

    fun selectCategoryFilter(targetCategory: String) {
        selectedCategory = targetCategory
        if (selectedParty != "All") {
            val stillHasParty = activeBills.any { b ->
                (targetCategory == "All" || b.category.equals(targetCategory, ignoreCase = true)) &&
                    if (selectedParty == UNASSIGNED_PARTY_KEY) b.partyName.isBlank()
                    else b.partyName.trim().equals(selectedParty, ignoreCase = true)
            }
            if (!stillHasParty) {
                selectedParty = "All"
            }
        }
    }

    fun openAddBillDialog(initialCat: String? = null, initialParty: String? = null) {
        editingBillId = null
        draftBillImageBase64 = ""
        draftBillArticles = emptyList()
        draftInitialCategory = initialCat?.takeIf { it.isNotBlank() }
            ?: if (selectedCategory != "All") selectedCategory else availableCategories.firstOrNull() ?: "Suits"
        draftInitialParty = initialParty?.takeIf { it.isNotBlank() }
            ?: if (selectedParty != "All" && selectedParty != UNASSIGNED_PARTY_KEY) selectedParty else ""
        showAddEditDialog = true
    }

    fun launchPhotoPickerFor(target: BillPickTarget) {
        pickTarget = target
        viewModel.loadAllBoardsForPhotoLibrary(force = false)
        showSmartPhotoSourceDialog = true
    }

    @Composable
    fun BillCardItem(bill: ShopBill) {
        val articles = activeArticlesByBillId[bill.id].orEmpty()
        BillSummaryCard(
            bill = bill,
            articles = articles,
            availableCategories = availableCategories,
            availableParties = allParties,
            isReadOnly = isViewingShared,
            onMoveToCategory = { targetCat ->
                viewModel.moveBillToCategory(bill.id, targetCat)
            },
            onCreateNewCategoryForBill = {
                moveNewCategoryBillTarget = bill
            },
            onAssignParty = { targetParty ->
                viewModel.assignBillParty(bill.id, targetParty)
            },
            onCreateNewPartyForBill = {
                assignNewPartyBillTarget = bill
            },
            onFilterByParty = { party ->
                selectedParty = party
                isClubbedByParty = true
            },
            onClickBill = { viewingBillId = bill.id },
            onZoomBillPhoto = { bmp ->
                zoomRequest = ZoomPhotoRequest(
                    title = bill.title.ifBlank { "Bill Photo" },
                    subtitle = listOfNotNull(
                        bill.partyName.takeIf { it.isNotBlank() },
                        bill.billNumber.takeIf { it.isNotBlank() }?.let { "#$it" },
                        bill.billDate.takeIf { it.isNotBlank() }
                    ).joinToString(" • "),
                    bitmap = bmp,
                    footerDetails = listOf(
                        "Category" to bill.category,
                        "Party" to bill.partyName,
                        "Bill No." to bill.billNumber,
                        "Date" to bill.billDate,
                        "Amount" to bill.totalAmount,
                        "Tags" to bill.tags,
                        "Notes" to bill.notes
                    ),
                    onCrop = if (isViewingShared) {
                        null
                    } else {
                        {
                            zoomRequest = null
                            editorTarget = BillEditorTarget.DETAIL_BILL_PHOTO
                            editorTargetBill = bill
                            editorBitmap = bmp
                        }
                    }
                )
            },
            onEditBill = {
                editingBillId = bill.id
                draftBillImageBase64 = bill.billImageBase64
                draftBillArticles = emptyList()
                draftInitialParty = bill.partyName
                showAddEditDialog = true
            },
            onDeleteBill = { deletingBillTarget = bill },
            onAddArticles = {
                pendingExistingBillId = bill.id
                launchPhotoPickerFor(BillPickTarget.EXISTING_BILL_ARTICLES)
            },
            onReorderArticles = {
                reorderArticlesBillTarget = bill
            },
            onClickArticle = { article ->
                viewingArticlePair = bill.id to article
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (!isViewingShared) {
                FloatingActionButton(
                    onClick = { openAddBillDialog() },
                    modifier = Modifier.testTag("add_bill_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Upload new bill")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isPreparingPhotos || uiState.isLoadingBills || uiState.isLoadingSharedBills) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (activeSharedBundle != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("shared_bills_viewer_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                selectedCategory = "All"
                                selectedParty = "All"
                                viewModel.closeSharedBillViewer()
                            },
                            modifier = Modifier.testTag("close_shared_bills_viewer_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to my bills"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeSharedBundle.link.title.ifBlank { "Shared Bills" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val ownerLabel = activeSharedBundle.link.ownerName
                                .ifBlank { activeSharedBundle.link.ownerEmail }
                                .ifBlank { "Shop Owner" }
                            Text(
                                text = "From $ownerLabel • Read-Only • ${activeSharedBundle.link.allowedEmails.size} allowed email(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                viewModel.openSharedBillLink(
                                    activeSharedBundle.link.shareCode,
                                    forceRefresh = true
                                )
                            },
                            enabled = !uiState.isLoadingSharedBills,
                            modifier = Modifier.testTag("refresh_shared_bills_viewer_button")
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Refresh shared bills"
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val myShareCount = uiState.mySharedBillLinks.size
                    val incomingCount = uiState.sharedWithMeBillLinks.size
                    Button(
                        onClick = { showShareBillsDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bills_share_link_button")
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (myShareCount > 0) "Share Bills ($myShareCount)" else "Share Bills Link",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    AssistChip(
                        onClick = { showSharedWithMeDialog = true },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.FolderShared,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (incomingCount > 0) "Shared With Me ($incomingCount)" else "Open Shared",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("open_shared_bills_button")
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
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
                                    text = "Search bills, party, bill no., or articles...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bills_search_input")
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedCategory == "All",
                        onClick = { selectCategoryFilter("All") },
                        label = { Text("All (${activeBills.size})") },
                        modifier = Modifier.testTag("bills_filter_All")
                    )
                    availableCategories.forEach { cat ->
                        val count = activeBills.count { it.category.equals(cat, ignoreCase = true) }
                        FilterChip(
                            selected = selectedCategory.equals(cat, ignoreCase = true),
                            onClick = { selectCategoryFilter(cat) },
                            label = { Text("$cat ($count)") },
                            modifier = Modifier.testTag("bills_filter_$cat")
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = isClubbedByParty,
                        onClick = { isClubbedByParty = !isClubbedByParty },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Storefront,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(if (isClubbedByParty) "Clubbed by Party" else "Club by Party") },
                        modifier = Modifier.testTag("bills_club_party_toggle_button")
                    )
                    Box {
                        val partyChipLabel = when (selectedParty) {
                            "All" -> "All"
                            UNASSIGNED_PARTY_KEY -> "No Party"
                            else -> selectedParty
                        }
                        AssistChip(
                            onClick = { showPartyFilterMenu = true },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Storefront,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    Icons.Rounded.ArrowDropDown,
                                    contentDescription = "Select party filter",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = { Text("Party: $partyChipLabel") },
                            modifier = Modifier.testTag("bills_party_filter_button")
                        )
                        DropdownMenu(
                            expanded = showPartyFilterMenu,
                            onDismissRequest = { showPartyFilterMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Parties (${scopedBillsByCategory.size})") },
                                leadingIcon = if (selectedParty == "All") {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                onClick = {
                                    showPartyFilterMenu = false
                                    selectedParty = "All"
                                },
                                modifier = Modifier.testTag("party_filter_item_All")
                            )
                            scopedParties.forEach { partyOption ->
                                val partyCount = scopedBillsByCategory.count {
                                    it.partyName.trim().equals(partyOption, ignoreCase = true)
                                }
                                val isCurrent = selectedParty.equals(partyOption, ignoreCase = true)
                                DropdownMenuItem(
                                    text = { Text("$partyOption ($partyCount)") },
                                    leadingIcon = if (isCurrent) {
                                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    onClick = {
                                        showPartyFilterMenu = false
                                        selectedParty = partyOption
                                        isClubbedByParty = true
                                    },
                                    modifier = Modifier.testTag("party_filter_item_$partyOption")
                                )
                            }
                            if (unassignedInScopeCount > 0) {
                                val isUnassigned = selectedParty == UNASSIGNED_PARTY_KEY
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("No Party Assigned ($unassignedInScopeCount)") },
                                    leadingIcon = if (isUnassigned) {
                                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    onClick = {
                                        showPartyFilterMenu = false
                                        selectedParty = UNASSIGNED_PARTY_KEY
                                        isClubbedByParty = true
                                    },
                                    modifier = Modifier.testTag("party_filter_item_$UNASSIGNED_PARTY_KEY")
                                )
                            }
                        }
                    }
                    FilterChip(
                        selected = isGroupedByCategory,
                        onClick = { isGroupedByCategory = !isGroupedByCategory },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.FolderCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(if (isGroupedByCategory) "Grouped by Category" else "Group by Category") },
                        modifier = Modifier.testTag("bills_group_toggle_button")
                    )
                    Box {
                        FilterChip(
                            selected = uiState.billArticleSortOption != ChecklistItemSortOption.NAME_ASC,
                            onClick = { showArticleSortMenu = true },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.SwapVert,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Articles: ${uiState.billArticleSortOption.label}") },
                            modifier = Modifier.testTag("bills_article_sort_button")
                        )
                        DropdownMenu(
                            expanded = showArticleSortMenu,
                            onDismissRequest = { showArticleSortMenu = false }
                        ) {
                            ChecklistItemSortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = {
                                        viewModel.setBillArticleSortOption(option)
                                        showArticleSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                    if (!isViewingShared) {
                        AssistChip(
                            onClick = { showManageCategoriesDialog = true },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Organize Categories") },
                            modifier = Modifier.testTag("bills_manage_categories_button")
                        )
                    }
                }
            }

            if (filteredBills.isEmpty() && !isGroupedByCategory) {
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
                            Icons.AutoMirrored.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = if (activeBills.isEmpty()) {
                                if (isViewingShared) "No bills in this shared view" else "No bills uploaded yet"
                            } else {
                                "No matching bills in $selectedCategory"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isViewingShared) {
                                "Ask the shop owner to sync the latest bills or adjust the category filter."
                            } else {
                                "Upload bills for Suits, Sarees, and Pant-Shirts on the left, with article thumbnails stacked vertically on the right."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!isViewingShared) {
                            Button(
                                onClick = { openAddBillDialog() },
                                modifier = Modifier.testTag("empty_upload_bill_button")
                            ) {
                                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Upload Bill & Articles")
                            }
                        }
                    }
                }
            } else if (isGroupedByCategory) {
                val visibleGroups = remember(availableCategories, selectedCategory, selectedParty, searchQuery, filteredBills) {
                    val baseCats = if (selectedCategory == "All") {
                        availableCategories
                    } else {
                        availableCategories.filter { it.equals(selectedCategory, ignoreCase = true) }
                            .ifEmpty { listOf(selectedCategory) }
                    }
                    if (searchQuery.isBlank() && selectedParty == "All") {
                        baseCats
                    } else {
                        baseCats.filter { cat ->
                            filteredBills.any { it.category.equals(cat, ignoreCase = true) }
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("bills_list"),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (visibleGroups.isEmpty()) {
                        item(key = "no_grouped_matches") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No bills match your filter or search.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        visibleGroups.forEach { cat ->
                            val catBills = filteredBills.filter { it.category.equals(cat, ignoreCase = true) }
                            val catKey = cat.lowercase()
                            val isCollapsed = catKey in collapsedCategoryKeys
                            val numericTotal = catBills.sumOf { b ->
                                b.totalAmount.replace(",", "").replace("₹", "").trim().toDoubleOrNull() ?: 0.0
                            }
                            item(key = "cat_header_$catKey") {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bill_category_section_$cat")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                collapsedCategoryKeys = if (isCollapsed) {
                                                    collapsedCategoryKeys - catKey
                                                } else {
                                                    collapsedCategoryKeys + catKey
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                            .testTag("toggle_bill_category_$cat"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cat,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            val subtitle = buildString {
                                                append("${catBills.size} ${if (catBills.size == 1) "bill" else "bills"}")
                                                if (isClubbedByParty && catBills.isNotEmpty()) {
                                                    val partyCount = catBills.map { it.partyName.trim().lowercase() }.distinct().size
                                                    append(" • $partyCount ${if (partyCount == 1) "party" else "parties"}")
                                                }
                                                if (numericTotal > 0.0) {
                                                    val formatted = if (numericTotal % 1.0 == 0.0) {
                                                        numericTotal.toLong().toString()
                                                    } else {
                                                        String.format("%.2f", numericTotal)
                                                    }
                                                    append(" • Total $formatted")
                                                }
                                            }
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TextButton(
                                            onClick = { openAddBillDialog(initialCat = cat) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("add_bill_in_cat_$cat")
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(2.dp))
                                            Text("Add", style = MaterialTheme.typography.labelMedium)
                                        }
                                        Icon(
                                            imageVector = if (isCollapsed) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                                            contentDescription = if (isCollapsed) "Expand $cat" else "Collapse $cat",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            if (!isCollapsed) {
                                if (catBills.isEmpty()) {
                                    item(key = "cat_empty_$catKey") {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "No bills in \"$cat\" yet. Tap + Add or tap any bill's category pill to move it here.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }
                                } else if (isClubbedByParty) {
                                    val partyGroups = clubBillsByParty(catBills)
                                    partyGroups.forEach { partyGroup ->
                                        val partyTagKey = "${catKey}_${partyGroup.key}"
                                        val isPartyCollapsed = partyTagKey in collapsedPartyKeys
                                        val articleCount = partyGroup.bills.sumOf {
                                            uiState.billArticlesByBillId[it.id].orEmpty().size
                                        }
                                        item(key = "party_header_$partyTagKey") {
                                            PartyClubHeader(
                                                tagKey = partyTagKey,
                                                displayName = partyGroup.displayName,
                                                isNamedParty = partyGroup.isNamedParty,
                                                bills = partyGroup.bills,
                                                articleCount = articleCount,
                                                isCollapsed = isPartyCollapsed,
                                                onToggleCollapse = {
                                                    collapsedPartyKeys = if (isPartyCollapsed) {
                                                        collapsedPartyKeys - partyTagKey
                                                    } else {
                                                        collapsedPartyKeys + partyTagKey
                                                    }
                                                },
                                                onRenameOrMerge = {
                                                    renamePartyTarget = partyGroup.displayName to cat
                                                },
                                                onAddBillForParty = {
                                                    openAddBillDialog(
                                                        initialCat = cat,
                                                        initialParty = partyGroup.displayName
                                                    )
                                                }
                                            )
                                        }
                                        if (!isPartyCollapsed) {
                                            items(partyGroup.bills, key = { "${partyTagKey}_${it.id}" }) { bill ->
                                                BillCardItem(bill)
                                            }
                                        }
                                    }
                                } else {
                                    items(catBills, key = { "${catKey}_${it.id}" }) { bill ->
                                        BillCardItem(bill)
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (isClubbedByParty) {
                val partyGroups = remember(filteredBills) { clubBillsByParty(filteredBills) }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("bills_list"),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    partyGroups.forEach { partyGroup ->
                        val partyTagKey = partyGroup.key
                        val isPartyCollapsed = partyTagKey in collapsedPartyKeys
                        val articleCount = partyGroup.bills.sumOf {
                            uiState.billArticlesByBillId[it.id].orEmpty().size
                        }
                        item(key = "party_header_$partyTagKey") {
                            PartyClubHeader(
                                tagKey = partyTagKey,
                                displayName = partyGroup.displayName,
                                isNamedParty = partyGroup.isNamedParty,
                                bills = partyGroup.bills,
                                articleCount = articleCount,
                                isCollapsed = isPartyCollapsed,
                                onToggleCollapse = {
                                    collapsedPartyKeys = if (isPartyCollapsed) {
                                        collapsedPartyKeys - partyTagKey
                                    } else {
                                        collapsedPartyKeys + partyTagKey
                                    }
                                },
                                onRenameOrMerge = {
                                    val scopeCat = selectedCategory.takeIf { it != "All" }
                                    renamePartyTarget = partyGroup.displayName to scopeCat
                                },
                                onAddBillForParty = {
                                    openAddBillDialog(
                                        initialCat = selectedCategory.takeIf { it != "All" },
                                        initialParty = partyGroup.displayName
                                    )
                                }
                            )
                        }
                        if (!isPartyCollapsed) {
                            items(partyGroup.bills, key = { "${partyTagKey}_${it.id}" }) { bill ->
                                BillCardItem(bill)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("bills_list"),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredBills, key = { it.id }) { bill ->
                        BillCardItem(bill)
                    }
                }
            }
        }
    }

    if (showAddEditDialog) {
        val currentEditing = editingBill
        AddOrEditBillDialog(
            existingBill = currentEditing,
            billImageBase64 = draftBillImageBase64,
            draftArticles = draftBillArticles,
            availableCategories = availableCategories,
            initialCategory = draftInitialCategory,
            availableParties = dropdownParties,
            initialPartyName = draftInitialParty,
            availableTags = tagOptions,
            onAddCategory = { viewModel.addBillCategory(it) },
            onEditCategory = { oldCat, newCat ->
                viewModel.renameBillCategory(oldCat, newCat)
                if (selectedCategory.equals(oldCat, ignoreCase = true)) {
                    selectedCategory = newCat.trim()
                }
            },
            onAddParty = { viewModel.addCustomPartyName(it) },
            onEditParty = { oldParty, newParty ->
                viewModel.renamePartyName(oldParty, newParty)
                if (selectedParty.equals(oldParty, ignoreCase = true)) {
                    selectedParty = newParty.trim()
                }
            },
            onAddTag = { viewModel.addCustomTag(it) },
            onEditTag = { oldTag, newTag -> viewModel.renameTag(oldTag, newTag) },
            existingArticlesCount = currentEditing?.let { uiState.billArticlesByBillId[it.id]?.size ?: 0 } ?: 0,
            onPickBillPhotoClick = { launchPhotoPickerFor(BillPickTarget.DRAFT_BILL_PHOTO) },
            onCropBillPhotoClick = { bmp ->
                editorTarget = BillEditorTarget.DRAFT_BILL_PHOTO
                editorBitmap = bmp
            },
            onZoomBillPhotoClick = { bmp ->
                zoomRequest = ZoomPhotoRequest(
                    title = currentEditing?.title?.ifBlank { "Bill Photo" } ?: "Bill Photo",
                    subtitle = "Pinch or double-tap to zoom",
                    bitmap = bmp,
                    onCrop = {
                        zoomRequest = null
                        editorTarget = BillEditorTarget.DRAFT_BILL_PHOTO
                        editorBitmap = bmp
                    }
                )
            },
            onRemoveBillPhotoClick = { draftBillImageBase64 = "" },
            onAddDraftArticlesClick = { launchPhotoPickerFor(BillPickTarget.DRAFT_BILL_ARTICLES) },
            onUpdateDraftArticle = { updated ->
                draftBillArticles = draftBillArticles.map {
                    if (it.localId == updated.localId) updated else it
                }
            },
            onMoveDraftArticle = { localId, direction ->
                val idx = draftBillArticles.indexOfFirst { it.localId == localId }
                val targetIdx = idx + direction
                if (idx in draftBillArticles.indices && targetIdx in draftBillArticles.indices) {
                    val mutable = draftBillArticles.toMutableList()
                    val moved = mutable.removeAt(idx)
                    mutable.add(targetIdx, moved)
                    draftBillArticles = mutable
                }
            },
            onCropDraftArticleClick = { draftArt, bmp ->
                editorTarget = BillEditorTarget.DRAFT_ARTICLE_PHOTO
                editorTargetDraftArticleId = draftArt.localId
                editorBitmap = bmp
            },
            onRemoveDraftArticle = { localId ->
                draftBillArticles = draftBillArticles.filterNot { it.localId == localId }
            },
            onSave = { title, partyName, category, billNumber, billDate, totalAmount, tags, notes ->
                val mappedArticles = draftBillArticles.mapIndexed { idx, d ->
                    val finalHistory = finalizePiecesLeftHistory(
                        existingHistory = d.piecesLeftHistory,
                        legacyPiecesLeft = "",
                        legacyPiecesLeftDate = "",
                        currentPiecesLeft = d.piecesLeft,
                        currentPiecesLeftDate = d.piecesLeftDate
                    )
                    val (snapPieces, snapDate) = latestPiecesSnapshot(finalHistory, d.piecesLeft, d.piecesLeftDate)
                    BillArticlePhoto(
                        title = d.title,
                        partyName = d.partyName,
                        price = d.price,
                        quantity = d.quantity,
                        purchase = d.purchase,
                        profitPercentage = d.profitPercentage,
                        category = d.category.ifBlank { category.ifBlank { "Suits" } },
                        tags = d.tags,
                        notes = d.notes,
                        piecesLeft = snapPieces,
                        piecesLeftDate = snapDate,
                        piecesLeftHistory = finalHistory,
                        imageBase64 = d.imageBase64,
                        isBillPage = false,
                        sortOrder = 0
                    )
                }
                viewModel.saveBillWithArticles(
                    billId = currentEditing?.id ?: "",
                    title = title,
                    partyName = partyName,
                    category = category,
                    billNumber = billNumber,
                    billDate = billDate,
                    totalAmount = totalAmount,
                    tags = tags,
                    notes = notes,
                    billImageBase64 = draftBillImageBase64,
                    newArticles = mappedArticles
                )
                showAddEditDialog = false
                editingBillId = null
                draftBillImageBase64 = ""
                draftBillArticles = emptyList()
            },
            onDismiss = {
                showAddEditDialog = false
                editingBillId = null
                draftBillImageBase64 = ""
                draftBillArticles = emptyList()
            }
        )
    }

    viewingBillId?.let { activeId ->
        val latestBill = activeBills.firstOrNull { it.id == activeId }
        if (latestBill != null) {
            val articles = activeArticlesByBillId[latestBill.id].orEmpty()
            BillDetailDialog(
                bill = latestBill,
                articles = articles,
                availableCategories = availableCategories,
                onMoveToCategory = if (isViewingShared) null else ({ targetCat ->
                    viewModel.moveBillToCategory(latestBill.id, targetCat)
                }),
                availableParties = allParties,
                onAssignParty = if (isViewingShared) null else ({ targetParty ->
                    viewModel.assignBillParty(latestBill.id, targetParty)
                }),
                onEditBill = {
                    viewingBillId = null
                    editingBillId = latestBill.id
                    draftBillImageBase64 = latestBill.billImageBase64
                    draftBillArticles = emptyList()
                    draftInitialParty = latestBill.partyName
                    showAddEditDialog = true
                },
                onZoomBillPhoto = { bmp ->
                    zoomRequest = ZoomPhotoRequest(
                        title = latestBill.title.ifBlank { "Bill Photo" },
                        subtitle = listOfNotNull(
                            latestBill.partyName.takeIf { it.isNotBlank() },
                            latestBill.billNumber.takeIf { it.isNotBlank() }?.let { "#$it" }
                        ).joinToString(" • "),
                        bitmap = bmp,
                        footerDetails = listOf(
                            "Category" to latestBill.category,
                            "Party" to latestBill.partyName,
                            "Bill No." to latestBill.billNumber,
                            "Date" to latestBill.billDate,
                            "Amount" to latestBill.totalAmount,
                            "Tags" to latestBill.tags,
                            "Notes" to latestBill.notes
                        ),
                        onCrop = if (isViewingShared) {
                            null
                        } else {
                            {
                                zoomRequest = null
                                editorTarget = BillEditorTarget.DETAIL_BILL_PHOTO
                                editorTargetBill = latestBill
                                editorBitmap = bmp
                            }
                        }
                    )
                },
                onCropBillPhoto = { bmp ->
                    editorTarget = BillEditorTarget.DETAIL_BILL_PHOTO
                    editorTargetBill = latestBill
                    editorBitmap = bmp
                },
                onAddArticlesClick = {
                    pendingExistingBillId = latestBill.id
                    launchPhotoPickerFor(BillPickTarget.EXISTING_BILL_ARTICLES)
                },
                onReorderArticlesClick = {
                    reorderArticlesBillTarget = latestBill
                },
                onClickArticle = { art ->
                    viewingArticlePair = latestBill.id to art
                },
                isReadOnly = isViewingShared,
                onDismiss = { viewingBillId = null }
            )
        } else {
            viewingBillId = null
        }
    }

    viewingArticlePair?.let { (billId, article) ->
        val latestArticle = activeArticlesByBillId[billId]
            ?.firstOrNull { it.id == article.id }
            ?: article
        ArticlePreviewDialog(
            article = latestArticle,
            availableCategories = availableCategories,
            availableParties = dropdownParties,
            onAddParty = { viewModel.addCustomPartyName(it) },
            onEditParty = { oldParty, newParty -> viewModel.renamePartyName(oldParty, newParty) },
            availableTags = tagOptions,
            onAddTag = { viewModel.addCustomTag(it) },
            onEditTag = { oldTag, newTag -> viewModel.renameTag(oldTag, newTag) },
            onAddCategory = { viewModel.addBillCategory(it) },
            onEditCategory = { oldCat, newCat -> viewModel.renameBillCategory(oldCat, newCat) },
            onZoomPhoto = { bmp ->
                val resolvedProfit = resolveDisplayProfitPercentage(
                    latestArticle.profitPercentage,
                    latestArticle.price,
                    latestArticle.purchase
                )
                zoomRequest = ZoomPhotoRequest(
                    title = latestArticle.title.ifBlank { "Article Photo" },
                    subtitle = latestArticle.price.ifBlank { latestArticle.category },
                    bitmap = bmp,
                    footerDetails = listOf(
                        "Category" to latestArticle.category,
                        "Party" to latestArticle.partyName,
                        "Price" to latestArticle.price,
                        "Quantity" to latestArticle.quantity,
                        "Purchase" to latestArticle.purchase,
                        "Profit %" to resolvedProfit,
                        "Stock" to formatPiecesLeftSummary(latestArticle.piecesLeft, latestArticle.piecesLeftDate),
                        "Tags" to latestArticle.tags,
                        "Notes" to latestArticle.notes
                    ),
                    onCrop = if (isViewingShared) {
                        null
                    } else {
                        {
                            zoomRequest = null
                            editorTarget = BillEditorTarget.EXISTING_ARTICLE_PHOTO
                            editorTargetBill = uiState.bills.firstOrNull { it.id == billId }
                            editorTargetArticle = latestArticle
                            editorBitmap = bmp
                        }
                    }
                )
            },
            onCropPhoto = { bmp ->
                editorTarget = BillEditorTarget.EXISTING_ARTICLE_PHOTO
                editorTargetBill = uiState.bills.firstOrNull { it.id == billId }
                editorTargetArticle = latestArticle
                editorTargetArticlePhotoIndex = 0
                editorBitmap = bmp
            },
            onCropPhotoAtIndex = { idx, bmp ->
                editorTarget = BillEditorTarget.EXISTING_ARTICLE_PHOTO
                editorTargetBill = uiState.bills.firstOrNull { it.id == billId }
                editorTargetArticle = latestArticle
                editorTargetArticlePhotoIndex = idx
                editorBitmap = bmp
            },
            onAddMorePhotos = {
                appendingBillId = billId
                appendingArticleId = latestArticle.id
                launchPhotoPickerFor(BillPickTarget.APPEND_TO_ARTICLE)
            },
            onSaveUpdated = { updated ->
                viewModel.upsertBillArticle(billId, updated)
                viewingArticlePair = billId to updated
            },
            onDelete = {
                viewModel.deleteBillArticle(billId, latestArticle.id)
                viewingArticlePair = null
            },
            isReadOnly = isViewingShared,
            onDismiss = { viewingArticlePair = null }
        )
    }

    zoomRequest?.let { req ->
        ZoomableBillPhotoDialog(
            title = req.title,
            subtitle = req.subtitle,
            bitmap = req.bitmap,
            footerDetails = req.footerDetails,
            onCropClick = req.onCrop,
            onDismiss = { zoomRequest = null }
        )
    }

    deletingBillTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingBillTarget = null },
            title = { Text("Delete Bill?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Delete \"${target.title.ifBlank { target.category }}\" and its attached article thumbnails?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteBill(target.id)
                        deletingBillTarget = null
                    },
                    modifier = Modifier.testTag("confirm_delete_bill_button")
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingBillTarget = null }) { Text("Cancel") }
            }
        )
    }

    val targetBill = pendingExistingBillForArticles
    if (targetBill != null && pendingExistingBillArticleDrafts.isNotEmpty()) {
        MultiPhotoUploadDialog(
            title = "Add Article to ${targetBill.title.ifBlank { targetBill.category }}",
            photos = pendingExistingBillArticleDrafts,
            availableCategories = availableCategories,
            availableParties = dropdownParties,
            onAddParty = { viewModel.addCustomPartyName(it) },
            onEditParty = { oldParty, newParty -> viewModel.renamePartyName(oldParty, newParty) },
            availableTags = tagOptions,
            onAddTag = { viewModel.addCustomTag(it) },
            onEditTag = { oldTag, newTag -> viewModel.renameTag(oldTag, newTag) },
            onAddCategory = { viewModel.addBillCategory(it) },
            onEditCategory = { oldCat, newCat -> viewModel.renameBillCategory(oldCat, newCat) },
            initialCategory = targetBill.category.ifBlank { "Suits" },
            showQuantityField = true,
            showProfitPercentageField = true,
            allowSeparateEntriesToggle = true,
            onAddMoreClick = { launchPhotoPickerFor(BillPickTarget.EXISTING_BILL_ARTICLES) },
            onRemovePhoto = { id ->
                pendingExistingBillArticleDrafts = pendingExistingBillArticleDrafts.filterNot { it.id == id }
            },
            onUpdatePhoto = { id, updatedBase64 ->
                pendingExistingBillArticleDrafts = pendingExistingBillArticleDrafts.map {
                    if (it.id == id) it.copy(base64 = updatedBase64) else it
                }
            },
            onSaveMetadata = {},
            onSaveMetadataWithMode = { meta, saveAsSingleEntry ->
                val typedPrefix = meta.name.trim()
                val items = if (saveAsSingleEntry || pendingExistingBillArticleDrafts.size == 1) {
                    val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(
                        pendingExistingBillArticleDrafts.map { it.base64 }
                    )
                    val resolvedTitle = typedPrefix.ifBlank {
                        pendingExistingBillArticleDrafts.firstOrNull()?.displayName?.ifBlank { "Article" } ?: "Article"
                    }
                    listOf(
                        BillArticlePhoto(
                            billId = targetBill.id,
                            title = resolvedTitle,
                            partyName = meta.partyName.ifBlank { targetBill.partyName },
                            price = meta.price,
                            quantity = meta.quantity,
                            purchase = meta.purchase,
                            profitPercentage = meta.profitPercentage,
                            category = meta.category.ifBlank { targetBill.category },
                            tags = meta.tags,
                            notes = meta.notes,
                            piecesLeft = meta.piecesLeft,
                            piecesLeftDate = meta.piecesLeftDate,
                            piecesLeftHistory = meta.piecesLeftHistory,
                            imageBase64 = primaryImg,
                            extraImagesBase64 = extraImgs,
                            isBillPage = false
                        )
                    )
                } else {
                    pendingExistingBillArticleDrafts.mapIndexed { idx, draft ->
                        val resolvedTitle = when {
                            typedPrefix.isNotBlank() -> "$typedPrefix ${idx + 1}"
                            else -> draft.displayName.ifBlank { "Article ${idx + 1}" }
                        }
                        BillArticlePhoto(
                            billId = targetBill.id,
                            title = resolvedTitle,
                            partyName = meta.partyName.ifBlank { targetBill.partyName },
                            price = meta.price,
                            quantity = meta.quantity,
                            purchase = meta.purchase,
                            profitPercentage = meta.profitPercentage,
                            category = meta.category.ifBlank { targetBill.category },
                            tags = meta.tags,
                            notes = meta.notes,
                            piecesLeft = meta.piecesLeft,
                            piecesLeftDate = meta.piecesLeftDate,
                            piecesLeftHistory = meta.piecesLeftHistory,
                            imageBase64 = draft.base64,
                            isBillPage = false
                        )
                    }
                }
                viewModel.addArticlesToBill(targetBill.id, items)
                pendingExistingBillArticleDrafts = emptyList()
                pendingExistingBillId = null
            },
            onDismiss = {
                pendingExistingBillArticleDrafts = emptyList()
                pendingExistingBillId = null
            }
        )
    }

    reorderArticlesBillTarget?.let { targetBillForReorder ->
        val latestArticles = activeArticlesByBillId[targetBillForReorder.id].orEmpty()
        if (latestArticles.isNotEmpty()) {
            ReorderBillArticlesDialog(
                billTitle = targetBillForReorder.title.ifBlank { targetBillForReorder.category },
                articles = latestArticles,
                onSaveOrder = { ordered ->
                    viewModel.reorderBillArticles(targetBillForReorder.id, ordered)
                    reorderArticlesBillTarget = null
                },
                onDismiss = { reorderArticlesBillTarget = null }
            )
        } else {
            reorderArticlesBillTarget = null
        }
    }

    editorBitmap?.let { bmp ->
        ImageEditorDialog(
            sourceBitmap = bmp,
            onDismiss = {
                editorBitmap = null
                editorTarget = null
                editorTargetDraftArticleId = null
                editorTargetBill = null
                editorTargetArticle = null
            },
            onApply = { edited ->
                val maxW = if (editorTarget == BillEditorTarget.DRAFT_BILL_PHOTO ||
                    editorTarget == BillEditorTarget.DETAIL_BILL_PHOTO
                ) 960 else 680
                val encoded = ImageUtils.encodeToBase64(edited, maxWidth = maxW, quality = 78)
                when (editorTarget) {
                    BillEditorTarget.DRAFT_BILL_PHOTO -> {
                        draftBillImageBase64 = encoded
                    }
                    BillEditorTarget.DETAIL_BILL_PHOTO -> {
                        val b = editorTargetBill
                        if (b != null) {
                            viewModel.saveBillWithArticles(
                                billId = b.id,
                                title = b.title,
                                partyName = b.partyName,
                                category = b.category,
                                billNumber = b.billNumber,
                                billDate = b.billDate,
                                totalAmount = b.totalAmount,
                                tags = b.tags,
                                notes = b.notes,
                                billImageBase64 = encoded
                            )
                        }
                    }
                    BillEditorTarget.DRAFT_ARTICLE_PHOTO -> {
                        val targetId = editorTargetDraftArticleId
                        if (targetId != null) {
                            draftBillArticles = draftBillArticles.map {
                                if (it.localId == targetId) it.copy(imageBase64 = encoded) else it
                            }
                        }
                    }
                    BillEditorTarget.EXISTING_ARTICLE_PHOTO -> {
                        val b = editorTargetBill
                        val art = editorTargetArticle
                        if (b != null && art != null) {
                            val currentPhotos = art.allImagesBase64().toMutableList()
                            if (currentPhotos.isEmpty()) {
                                currentPhotos.add(encoded)
                            } else {
                                val targetIdx = editorTargetArticlePhotoIndex.coerceIn(0, currentPhotos.lastIndex)
                                currentPhotos[targetIdx] = encoded
                            }
                            val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(currentPhotos)
                            val updated = art.copy(imageBase64 = primaryImg, extraImagesBase64 = extraImgs)
                            viewModel.upsertBillArticle(b.id, updated)
                            viewingArticlePair = b.id to updated
                        }
                    }
                    null -> {}
                }
                editorBitmap = null
                editorTarget = null
                editorTargetDraftArticleId = null
                editorTargetBill = null
                editorTargetArticle = null
                editorTargetArticlePhotoIndex = 0
            }
        )
    }

    if (showSmartPhotoSourceDialog) {
        val isSingle = pickTarget == BillPickTarget.DRAFT_BILL_PHOTO
        SmartPhotoSourceDialog(
            title = when (pickTarget) {
                BillPickTarget.DRAFT_BILL_PHOTO -> "Select Bill Photo"
                BillPickTarget.APPEND_TO_ARTICLE -> "Add More Photos to Article"
                else -> "Select Article Thumbnail Photo(s)"
            },
            savedAreaPhotos = uiState.photos,
            uploadedLibraryPhotos = uploadedLibraryEntries,
            isLoadingLibrary = uiState.isLoadingLibrary,
            folderRefreshKey = albumRefreshKey,
            maxSelection = if (isSingle) 1 else MAX_BILL_ARTICLE_PICK_SELECTION,
            onOpenFileSearchPicker = {
                showSmartPhotoSourceDialog = false
                fileSearchPicker.launch(arrayOf("image/*"))
            },
            onOpenGalleryPicker = {
                showSmartPhotoSourceDialog = false
                val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                if (isSingle) {
                    singlePhotoPicker.launch(req)
                } else {
                    multiPhotoPicker.launch(req)
                }
            },
            onOpenNativeGalleryApp = { galleryApp ->
                showSmartPhotoSourceDialog = false
                NativeGalleryPicker.launchNativeGalleryPicker(
                    launcher = nativeGalleryPicker,
                    app = galleryApp,
                    allowMultiple = !isSingle
                )
            },
            onLaunchLinkAlbumFolder = {
                linkAlbumFolderLauncher.launch(null)
            },
            onConfirmPickedPhotos = { picked ->
                showSmartPhotoSourceDialog = false
                handlePickedBrowserPhotos(picked)
            },
            onDismiss = {
                showSmartPhotoSourceDialog = false
                appendingBillId = null
                appendingArticleId = null
            }
        )
    }

    if (showManageCategoriesDialog) {
        ManageCategoriesDialog(
            title = "Organize Bill Categories",
            categories = availableCategories.map { cat ->
                EditableCategoryEntry(
                    name = cat,
                    itemCount = uiState.bills.count { it.category.equals(cat, ignoreCase = true) }
                )
            },
            fallbackMoveTarget = availableCategories.firstOrNull() ?: "Suits",
            currentSortOption = uiState.billCategorySortOption,
            onSelectSortOption = { viewModel.setBillCategorySortOption(it) },
            onMoveCategory = { name, dir -> viewModel.moveBillCategory(name, dir) },
            onAddCategory = { viewModel.addBillCategory(it) },
            onRenameCategory = { oldName, newName ->
                if (selectedCategory.equals(oldName, ignoreCase = true)) {
                    selectedCategory = newName
                }
                viewModel.renameBillCategory(oldName, newName)
            },
            onDeleteCategory = { name, moveTo ->
                if (selectedCategory.equals(name, ignoreCase = true)) {
                    selectedCategory = "All"
                }
                viewModel.deleteBillCategory(name, moveTo)
            },
            onDismiss = { showManageCategoriesDialog = false }
        )
    }

    moveNewCategoryBillTarget?.let { targetBillForMove ->
        var newCatInput by remember(targetBillForMove.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { moveNewCategoryBillTarget = null },
            title = { Text("Move Bill to New Category", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter a new category for \"${targetBillForMove.title.ifBlank { "Shop Bill" }}\":",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = newCatInput,
                        onValueChange = { newCatInput = it },
                        label = { Text("Category Name (e.g. Kurtis, Lehengas)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("move_bill_new_cat_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newCatInput.trim()
                        if (trimmed.isNotEmpty()) {
                            viewModel.addBillCategory(trimmed)
                            viewModel.moveBillToCategory(targetBillForMove.id, trimmed)
                            moveNewCategoryBillTarget = null
                        }
                    },
                    enabled = newCatInput.trim().isNotEmpty(),
                    modifier = Modifier.testTag("confirm_move_bill_new_cat_button")
                ) {
                    Text("Move Bill")
                }
            },
            dismissButton = {
                TextButton(onClick = { moveNewCategoryBillTarget = null }) { Text("Cancel") }
            }
        )
    }

    assignNewPartyBillTarget?.let { targetBillForParty ->
        var newPartyInput by remember(targetBillForParty.id) { mutableStateOf(targetBillForParty.partyName) }
        AlertDialog(
            onDismissRequest = { assignNewPartyBillTarget = null },
            title = { Text("Assign / Club Party", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Club \"${targetBillForParty.title.ifBlank { "Shop Bill" }}\" under a party / supplier:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = newPartyInput,
                        onValueChange = { newPartyInput = it },
                        label = { Text("Party / Supplier Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("assign_bill_party_input")
                    )
                    if (allParties.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allParties.forEach { partyOpt ->
                                FilterChip(
                                    selected = newPartyInput.trim().equals(partyOpt, ignoreCase = true),
                                    onClick = { newPartyInput = partyOpt },
                                    label = { Text(partyOpt) },
                                    modifier = Modifier.testTag("quick_assign_party_$partyOpt")
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newPartyInput.trim()
                        viewModel.assignBillParty(targetBillForParty.id, trimmed)
                        assignNewPartyBillTarget = null
                    },
                    modifier = Modifier.testTag("confirm_assign_bill_party_button")
                ) {
                    Text("Save Party")
                }
            },
            dismissButton = {
                TextButton(onClick = { assignNewPartyBillTarget = null }) { Text("Cancel") }
            }
        )
    }

    renamePartyTarget?.let { (oldParty, scopeCat) ->
        var newPartyNameInput by remember(oldParty, scopeCat) { mutableStateOf(oldParty) }
        val otherParties = remember(allParties, oldParty) {
            allParties.filterNot { it.equals(oldParty, ignoreCase = true) }
        }
        AlertDialog(
            onDismissRequest = { renamePartyTarget = null },
            title = { Text("Rename or Merge Party", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (scopeCat != null) {
                            "Rename \"$oldParty\" or merge its bills in \"$scopeCat\" with another party:"
                        } else {
                            "Rename \"$oldParty\" or merge all its bills into another party:"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = newPartyNameInput,
                        onValueChange = { newPartyNameInput = it },
                        label = { Text("Target Party Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rename_party_input")
                    )
                    if (otherParties.isNotEmpty()) {
                        Text(
                            text = "Or tap a party below to club together:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            otherParties.forEach { otherParty ->
                                FilterChip(
                                    selected = newPartyNameInput.trim().equals(otherParty, ignoreCase = true),
                                    onClick = { newPartyNameInput = otherParty },
                                    label = { Text(otherParty) },
                                    modifier = Modifier.testTag("merge_into_party_$otherParty")
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newPartyNameInput.trim()
                        if (trimmed.isNotEmpty() && trimmed != oldParty) {
                            viewModel.renameOrMergeBillParty(oldParty, trimmed, scopeCat)
                            if (selectedParty.equals(oldParty, ignoreCase = true)) {
                                selectedParty = trimmed
                            }
                            renamePartyTarget = null
                        }
                    },
                    enabled = newPartyNameInput.trim().isNotEmpty() && newPartyNameInput.trim() != oldParty,
                    modifier = Modifier.testTag("confirm_rename_party_button")
                ) {
                    Text("Club / Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamePartyTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showShareBillsDialog) {
        ShareBillsLinkDialog(
            mySharedLinks = uiState.mySharedBillLinks,
            availableCategories = availableCategories,
            totalBillsCount = uiState.bills.size,
            isBusy = uiState.isLoadingSharedBills,
            initialCategoryScope = selectedCategory,
            onPublishOrUpdate = { existingCode, linkTitle, emails, catScope ->
                viewModel.publishOrUpdateSharedBillLink(
                    existingShareCode = existingCode,
                    title = linkTitle,
                    allowedEmails = emails,
                    categoryFilter = catScope
                )
            },
            onDeleteLink = { code ->
                viewModel.deleteSharedBillLink(code)
            },
            onPreviewInApp = { code ->
                selectedCategory = "All"
                selectedParty = "All"
                viewModel.openSharedBillLink(code)
            },
            onDismiss = { showShareBillsDialog = false }
        )
    }

    if (showSharedWithMeDialog) {
        SharedWithMeBillsDialog(
            sharedWithMeLinks = uiState.sharedWithMeBillLinks,
            isLoading = uiState.isLoadingSharedBills,
            onOpenSharedLink = { codeOrUrl ->
                selectedCategory = "All"
                selectedParty = "All"
                viewModel.openSharedBillLink(codeOrUrl)
            },
            onDismiss = { showSharedWithMeDialog = false }
        )
    }
}

@Composable
private fun PartyClubHeader(
    tagKey: String,
    displayName: String,
    isNamedParty: Boolean,
    bills: List<ShopBill>,
    articleCount: Int,
    isCollapsed: Boolean,
    isReadOnly: Boolean = false,
    onToggleCollapse: () -> Unit,
    onRenameOrMerge: () -> Unit,
    onAddBillForParty: () -> Unit
) {
    val numericTotal = bills.sumOf { b ->
        b.totalAmount.replace(",", "").replace("₹", "").trim().toDoubleOrNull() ?: 0.0
    }
    val containerColor = if (isNamedParty) {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val borderColor = if (isNamedParty) {
        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    }
    val accentTint = if (isNamedParty) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("party_club_section_$tagKey")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onToggleCollapse() }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Rounded.Storefront,
                    contentDescription = null,
                    tint = accentTint,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildString {
                        append("${bills.size} ${if (bills.size == 1) "bill" else "bills"}")
                        append(" • $articleCount ${if (articleCount == 1) "article" else "articles"}")
                        if (numericTotal > 0.0) {
                            val formatted = if (numericTotal % 1.0 == 0.0) {
                                numericTotal.toLong().toString()
                            } else {
                                String.format("%.2f", numericTotal)
                            }
                            append(" • Total $formatted")
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isNamedParty && !isReadOnly) {
                IconButton(
                    onClick = onRenameOrMerge,
                    modifier = Modifier.testTag("rename_party_club_$tagKey")
                ) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "Rename or merge $displayName",
                        tint = accentTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                TextButton(
                    onClick = onAddBillForParty,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("add_bill_for_party_$tagKey")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("Add", style = MaterialTheme.typography.labelMedium)
                }
            }
            IconButton(
                onClick = onToggleCollapse,
                modifier = Modifier.testTag("toggle_party_club_$tagKey")
            ) {
                Icon(
                    imageVector = if (isCollapsed) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                    contentDescription = if (isCollapsed) "Expand $displayName" else "Collapse $displayName",
                    tint = accentTint
                )
            }
        }
    }
}

@Composable
private fun BillSummaryCard(
    bill: ShopBill,
    articles: List<BillArticlePhoto>,
    availableCategories: List<String>,
    availableParties: List<String>,
    isReadOnly: Boolean = false,
    onMoveToCategory: (String) -> Unit,
    onCreateNewCategoryForBill: () -> Unit,
    onAssignParty: (String) -> Unit,
    onCreateNewPartyForBill: () -> Unit,
    onFilterByParty: (String) -> Unit,
    onClickBill: () -> Unit,
    onZoomBillPhoto: (Bitmap) -> Unit,
    onEditBill: () -> Unit,
    onDeleteBill: () -> Unit,
    onAddArticles: () -> Unit,
    onReorderArticles: () -> Unit = {},
    onClickArticle: (BillArticlePhoto) -> Unit
) {
    val billBitmap = rememberSmartBitmap(
        rawImage = bill.billImageBase64,
        maxDimension = 0,
        isThumbnail = false
    ).value
    var showMoveCategoryMenu by remember { mutableStateOf(false) }
    var showPartyMenu by remember { mutableStateOf(false) }
    var isBillFooterExpanded by rememberSaveable(bill.id) { mutableStateOf(true) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClickBill() }
            .testTag("bill_card_${bill.id}")
    ) {
        // Left: Bill Photo (tappable to zoom!) + Bill Info | Right: Vertical Column of Article Pics in one line
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = if (isReadOnly) {
                                Modifier.testTag("move_bill_category_${bill.id}")
                            } else {
                                Modifier
                                    .clickable { showMoveCategoryMenu = true }
                                    .testTag("move_bill_category_${bill.id}")
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 8.dp, end = if (isReadOnly) 8.dp else 4.dp, top = 3.dp, bottom = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = bill.category.ifBlank { "Suits" },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                if (!isReadOnly) {
                                    Icon(
                                        Icons.Rounded.ArrowDropDown,
                                        contentDescription = "Move bill to category",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                        if (!isReadOnly) {
                            DropdownMenu(
                                expanded = showMoveCategoryMenu,
                                onDismissRequest = { showMoveCategoryMenu = false }
                            ) {
                                availableCategories.forEach { catOption ->
                                    val isCurrent = bill.category.equals(catOption, ignoreCase = true)
                                    DropdownMenuItem(
                                        text = { Text(catOption) },
                                        leadingIcon = if (isCurrent) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        onClick = {
                                            showMoveCategoryMenu = false
                                            if (!isCurrent) onMoveToCategory(catOption)
                                        },
                                        modifier = Modifier.testTag("move_bill_${bill.id}_to_$catOption")
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("New Category...") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    onClick = {
                                        showMoveCategoryMenu = false
                                        onCreateNewCategoryForBill()
                                    },
                                    modifier = Modifier.testTag("move_bill_new_cat_${bill.id}")
                                )
                            }
                        }
                    }
                    if (!isReadOnly) {
                        Row {
                            IconButton(
                                onClick = onEditBill,
                                modifier = Modifier.testTag("edit_bill_${bill.id}")
                            ) {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "Edit bill",
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = onDeleteBill,
                                modifier = Modifier.testTag("delete_bill_${bill.id}")
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete bill",
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }

                // Party Assignment / Clubbing Pill
                if (!isReadOnly || bill.partyName.isNotBlank()) {
                    Box {
                        val hasParty = bill.partyName.isNotBlank()
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (hasParty) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = if (isReadOnly) {
                                Modifier.testTag("bill_party_pill_${bill.id}")
                            } else {
                                Modifier
                                    .clickable { showPartyMenu = true }
                                    .testTag("bill_party_pill_${bill.id}")
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 7.dp, end = if (isReadOnly) 7.dp else 4.dp, top = 3.dp, bottom = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Storefront,
                                    contentDescription = null,
                                    tint = if (hasParty) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = bill.partyName.ifBlank { "+ Assign Party" },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasParty) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!isReadOnly) {
                                    Icon(
                                        Icons.Rounded.ArrowDropDown,
                                        contentDescription = "Assign or club party",
                                        tint = if (hasParty) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                        if (!isReadOnly) {
                            DropdownMenu(
                                expanded = showPartyMenu,
                                onDismissRequest = { showPartyMenu = false }
                            ) {
                                availableParties.forEach { partyOption ->
                                    val isCurrent = bill.partyName.trim().equals(partyOption, ignoreCase = true)
                                    DropdownMenuItem(
                                        text = { Text(partyOption) },
                                        leadingIcon = if (isCurrent) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        onClick = {
                                            showPartyMenu = false
                                            if (!isCurrent) onAssignParty(partyOption)
                                        },
                                        modifier = Modifier.testTag("assign_bill_${bill.id}_party_$partyOption")
                                    )
                                }
                                if (availableParties.isNotEmpty()) {
                                    HorizontalDivider()
                                }
                                DropdownMenuItem(
                                    text = { Text("New / Edit Party...") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    onClick = {
                                        showPartyMenu = false
                                        onCreateNewPartyForBill()
                                    },
                                    modifier = Modifier.testTag("bill_party_new_${bill.id}")
                                )
                                if (hasParty) {
                                    DropdownMenuItem(
                                        text = { Text("Club Only \"${bill.partyName.trim()}\"") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        onClick = {
                                            showPartyMenu = false
                                            onFilterByParty(bill.partyName.trim())
                                        },
                                        modifier = Modifier.testTag("filter_only_party_${bill.id}")
                                    )
                                }
                            }
                        }
                    }
                }

                // Bill Photo + attached Bottom Footer card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(142.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                                .clickable {
                                    if (billBitmap != null) {
                                        onZoomBillPhoto(billBitmap)
                                    } else if (!isReadOnly) {
                                        onEditBill()
                                    } else {
                                        onClickBill()
                                    }
                                }
                                .testTag("bill_photo_thumb_${bill.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (billBitmap != null) {
                                Image(
                                    bitmap = billBitmap.asImageBitmap(),
                                    contentDescription = bill.title.ifBlank { "Bill scan" },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.ZoomIn,
                                            contentDescription = "Tap to zoom bill photo",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Zoom",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ReceiptLong,
                                        contentDescription = "Add bill photo",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = "Tap to add bill pic",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        val subLine = listOfNotNull(
                            bill.partyName.takeIf { it.isNotBlank() },
                            bill.billNumber.takeIf { it.isNotBlank() }?.let { "#$it" },
                            bill.billDate.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        val hasBillFooterDetails = subLine.isNotBlank() ||
                            bill.totalAmount.isNotBlank() ||
                            bill.tags.isNotBlank() ||
                            bill.notes.isNotBlank()
                        val showBillFooterBody = !hasBillFooterDetails || isBillFooterExpanded

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("bill_photo_footer_${bill.id}"),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (hasBillFooterDetails) {
                                            Modifier
                                                .clickable { isBillFooterExpanded = !isBillFooterExpanded }
                                                .testTag("bill_photo_footer_${bill.id}_toggle")
                                        } else {
                                            Modifier
                                        }
                                    ),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = bill.title.ifBlank {
                                        if (bill.billNumber.isNotBlank()) "Bill #${bill.billNumber}" else "Shop Bill"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = if (showBillFooterBody) 2 else 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (hasBillFooterDetails) {
                                    Icon(
                                        imageVector = if (isBillFooterExpanded) {
                                            Icons.Rounded.KeyboardArrowUp
                                        } else {
                                            Icons.Rounded.KeyboardArrowDown
                                        },
                                        contentDescription = if (isBillFooterExpanded) {
                                            "Collapse bill footer"
                                        } else {
                                            "Expand bill footer"
                                        },
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            if (hasBillFooterDetails) {
                                AnimatedVisibility(
                                    visible = isBillFooterExpanded,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (subLine.isNotBlank()) {
                                            Text(
                                                text = subLine,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        if (bill.totalAmount.isNotBlank()) {
                                            Text(
                                                text = "Amount: ${bill.totalAmount}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }

                                        if (bill.tags.isNotBlank()) {
                                            Text(
                                                text = "#${bill.tags.trim()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }

                                        if (bill.notes.isNotBlank()) {
                                            Text(
                                                text = bill.notes.trim(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // RIGHT SIDE: Vertical single-line column of attached Article Pics + "+ Add Pics" button
            Column(
                modifier = Modifier
                    .width(98.dp)
                    .testTag("bill_articles_right_column_${bill.id}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Articles (${articles.size})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )

                if (!isReadOnly) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable { onAddArticles() }
                            .testTag("add_articles_to_bill_${bill.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Rounded.AddAPhoto,
                                contentDescription = "Add article thumbnails",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "+ Add Pics",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                    }

                    if (articles.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onReorderArticles() }
                                .testTag("reorder_bill_articles_${bill.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.SwapVert,
                                    contentDescription = "Reorder article images",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = "Reorder",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                val rightColumnArticles = if (articles.size <= 4) articles else articles.take(3)
                rightColumnArticles.forEach { article ->
                    BillCardArticleThumbnail(
                        article = article,
                        imageHeightDp = 54,
                        onClick = { onClickArticle(article) }
                    )
                }
            }
        }

        if (articles.size > 4) {
            val gridArticles = articles.drop(3).take(MAX_VISIBLE_BILL_CARD_ARTICLES - 3)
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("bill_articles_grid_${bill.id}"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                gridArticles.chunked(4).forEach { rowArticles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowArticles.forEach { article ->
                            BillCardArticleThumbnail(
                                article = article,
                                imageHeightDp = 48,
                                onClick = { onClickArticle(article) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(4 - rowArticles.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                if (articles.size > MAX_VISIBLE_BILL_CARD_ARTICLES) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clickable { onClickBill() }
                            .testTag("bill_articles_more_${bill.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "+${articles.size - MAX_VISIBLE_BILL_CARD_ARTICLES} more (View all ${articles.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BillCardArticleThumbnail(
    article: BillArticlePhoto,
    imageHeightDp: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbBmp by rememberSmartBitmap(
        rawImage = article.imageBase64,
        maxDimension = 240,
        isThumbnail = true
    )
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("bill_article_thumb_${article.id}")
    ) {
        val photoCount = remember(article.imageBase64, article.extraImagesBase64) {
            article.allImagesBase64().size
        }
        Column(modifier = Modifier.padding(4.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(imageHeightDp.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val currentThumb = thumbBmp
                if (currentThumb != null) {
                    Image(
                        bitmap = currentThumb.asImageBitmap(),
                        contentDescription = article.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (photoCount > 1) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.68f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .testTag("bill_article_count_badge_${article.id}")
                    ) {
                        Text(
                            text = "$photoCount",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            ImageFooterDetails(
                title = article.title.ifBlank { "Article" },
                category = article.category,
                partyName = article.partyName,
                price = article.price,
                purchase = article.purchase,
                profitPercentage = article.profitPercentage,
                quantity = article.quantity,
                piecesLeft = article.piecesLeft,
                piecesLeftDate = article.piecesLeftDate,
                tags = article.tags,
                notes = article.notes,
                compact = true,
                separateMetricLines = true,
                footerTestTag = "bill_article_footer_${article.id}"
            )
        }
    }
}
