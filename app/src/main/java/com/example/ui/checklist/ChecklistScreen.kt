package com.example.ui.checklist

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropRotate
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Html
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveDone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CategorySortHelper
import com.example.data.model.ChecklistItem
import com.example.data.model.ChecklistItemSortOption
import com.example.data.model.ChecklistSortOption
import com.example.data.model.DefaultSharedCategoryHelper
import com.example.data.model.SharedChecklist
import com.example.data.model.SharedChecklistItem
import com.example.data.model.finalizePiecesLeftHistory
import com.example.data.model.latestPiecesSnapshot
import com.example.data.model.resolvePiecesLeftHistory
import com.example.ui.components.DeviceAlbumBrowser
import com.example.ui.components.HtmlChecklistItem
import com.example.ui.components.ImageEditorDialog
import com.example.data.remote.ImageKitService
import com.example.ui.components.ImageUtils
import com.example.ui.components.rememberSmartBitmap
import com.example.ui.components.NativeGalleryPicker
import com.example.ui.components.PickerPhotoItem
import com.example.ui.components.ShareLinkReadyDialog
import com.example.ui.components.ShareUtils
import com.example.ui.components.rememberNativeGalleryPickerLauncher
import com.example.ui.components.UploadedPhotoLibrary
import com.example.viewmodel.ShopKeepUiState
import com.example.viewmodel.TaskViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
fun ChecklistScreen(
    uiState: ShopKeepUiState,
    viewModel: TaskViewModel,
    forcedSubTab: Int? = null,
    openShareDialogInitially: Boolean = false,
    onConsumedOpenShareDialog: (() -> Unit)? = null,
    onNavigateToLiveBoards: ((openShareDialog: Boolean) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedSubTab by rememberSaveable { mutableIntStateOf(forcedSubTab ?: 0) } // 0 = My Stock, 1 = Shared Live
    val effectiveSubTab = forcedSubTab ?: selectedSubTab
    LaunchedEffect(uiState.navigateToSharedTabEvent, forcedSubTab) {
        if (forcedSubTab == null && uiState.navigateToSharedTabEvent > 0) {
            selectedSubTab = 1
            viewModel.consumeSharedTabNavigation()
        }
    }
    var searchQuery by remember { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }
    var showSharedSortMenu by remember { mutableStateOf(false) }
    var showItemSortMenu by remember { mutableStateOf(false) }
    var showSharedItemSortMenu by remember { mutableStateOf(false) }
    var reorderPersonalCategoryTarget by remember { mutableStateOf<String?>(null) }
    var reorderSharedCategoryTarget by remember { mutableStateOf<String?>(null) }

    var showAddPersonalItemDialog by remember { mutableStateOf(false) }
    var editingPersonalItem by remember { mutableStateOf<ChecklistItem?>(null) }
    var preselectedCategory by remember { mutableStateOf("General Stock") }

    var draftPersonalPhotos by remember { mutableStateOf<List<String>>(emptyList()) }
    var draftPersonalPhotoTitle by remember { mutableStateOf("") }
    var draftSharedPhotos by remember { mutableStateOf<List<String>>(emptyList()) }
    var draftSharedPhotoTitle by remember { mutableStateOf("") }
    var draftMultiPersonalPhotos by remember { mutableStateOf<List<DraftMultiPhoto>>(emptyList()) }
    var draftMultiSharedPhotos by remember { mutableStateOf<List<DraftMultiPhoto>>(emptyList()) }
    var isPreparingPhotos by remember { mutableStateOf(false) }
    var showSmartPhotoSourceDialog by remember { mutableStateOf(false) }
    var albumRefreshKey by remember { mutableIntStateOf(0) }
    var editorTargetBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var editorForShared by remember { mutableStateOf(false) }
    var editorPhotoIndex by remember { mutableIntStateOf(0) }
    var editorDirectSavePersonal by remember { mutableStateOf<ChecklistItem?>(null) }
    var editorDirectSaveShared by remember { mutableStateOf<SharedChecklistItem?>(null) }
    var appendingToPersonalPreviewItem by remember { mutableStateOf<ChecklistItem?>(null) }
    var appendingToSharedPreviewItem by remember { mutableStateOf<SharedChecklistItem?>(null) }

    var previewPersonalPhotoItem by remember { mutableStateOf<ChecklistItem?>(null) }
    var previewSharedPhotoItem by remember { mutableStateOf<SharedChecklistItem?>(null) }
    var editingSharedItem by remember { mutableStateOf<SharedChecklistItem?>(null) }

    var showManagePersonalCategories by remember { mutableStateOf(false) }
    var showManageSharedCategories by remember { mutableStateOf(false) }
    var showManageDefaultSharedCategories by remember { mutableStateOf(false) }
    var renamingCategoryTarget by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // name to isShared

    var showCreateBoardDialog by remember { mutableStateOf(false) }
    var showJoinBoardDialog by remember { mutableStateOf(false) }
    var showManageSharedBoards by remember { mutableStateOf(false) }
    var renamingBoardTarget by remember { mutableStateOf<SharedChecklist?>(null) }
    var showAddSharedItemDialog by remember { mutableStateOf(false) }

    LaunchedEffect(
        uiState.pendingDeepLinkShareItemId,
        uiState.activeSharedItems,
        uiState.activeSharedCode,
        effectiveSubTab
    ) {
        val targetItemId = uiState.pendingDeepLinkShareItemId?.trim().orEmpty()
        if (targetItemId.isEmpty() || effectiveSubTab != 1) return@LaunchedEffect
        val matched = uiState.activeSharedItems.firstOrNull { it.id == targetItemId } ?: return@LaunchedEffect
        if (matched.imageBase64.isNotBlank()) {
            previewSharedPhotoItem = matched
        } else {
            editingSharedItem = matched
            draftSharedPhotos = matched.allImagesBase64()
            showAddSharedItemDialog = true
        }
        viewModel.consumePendingDeepLinkItemId()
    }
    var showShareDialog by remember { mutableStateOf(false) }
    LaunchedEffect(openShareDialogInitially) {
        if (openShareDialogInitially) {
            showShareDialog = true
            onConsumedOpenShareDialog?.invoke()
        }
    }
    var showPhotoLibraryDialog by remember { mutableStateOf(false) }

    var isPersonalMultiSelectMode by rememberSaveable { mutableStateOf(false) }
    var multiSelectedPersonalIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isSharedMultiSelectMode by rememberSaveable { mutableStateOf(false) }
    var multiSelectedSharedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBulkMoveCategoryForShared by remember { mutableStateOf<Boolean?>(null) }
    var moveSharedItemsBoardTarget by remember { mutableStateOf<List<SharedChecklistItem>?>(null) }
    var moveSharedItemsUsedCheckedSelection by remember { mutableStateOf(false) }
    var movePersonalToPhotosTarget by remember { mutableStateOf<List<ChecklistItem>>(emptyList()) }
    var unmarkCategoryConfirmTarget by remember { mutableStateOf<UnmarkCategoryConfirmation?>(null) }

    val needLibraryEntries = showPhotoLibraryDialog || showSmartPhotoSourceDialog
    val uploadedLibraryEntries by produceState(
        initialValue = emptyList<com.example.ui.components.LibraryPhotoEntry>(),
        needLibraryEntries,
        uiState.photos,
        uiState.checklistItems,
        uiState.sharedChecklists,
        uiState.sharedBoardItemsCache,
        uiState.activeSharedCode,
        uiState.activeSharedItems,
        uiState.bills,
        uiState.billArticlesByBillId
    ) {
        if (!needLibraryEntries) {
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

    val sortedCategories = remember(
        uiState.checklistItems,
        uiState.customCategories,
        uiState.checklistSortOption
    ) {
        viewModel.visibleChecklistCategories()
    }

    val partyOptions = remember(
        uiState.customPartyNames,
        uiState.checklistItems,
        uiState.activeSharedItems,
        uiState.sharedBoardItemsCache,
        uiState.photos,
        uiState.bills,
        uiState.billArticlesByBillId
    ) {
        viewModel.distinctPartyNameOptions(uiState)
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

    var pickForSharedBoard by rememberSaveable { mutableStateOf(false) }

    fun resetPersonalItemDialog() {
        showAddPersonalItemDialog = false
        editingPersonalItem = null
        draftPersonalPhotos = emptyList()
        draftPersonalPhotoTitle = ""
    }

    fun resetSharedItemDialog() {
        showAddSharedItemDialog = false
        editingSharedItem = null
        draftSharedPhotos = emptyList()
        draftSharedPhotoTitle = ""
    }

    fun applyEncodedPhotos(encodedList: List<DraftMultiPhoto>) {
        if (encodedList.isEmpty()) {
            appendingToPersonalPreviewItem = null
            appendingToSharedPreviewItem = null
            Toast.makeText(context, "Could not load selected photo(s)", Toast.LENGTH_SHORT).show()
            return
        }
        val newBase64List = encodedList.map { it.base64 }.filter { it.isNotBlank() }
        if (pickForSharedBoard) {
            val previewAppendTarget = appendingToSharedPreviewItem
            if (previewAppendTarget != null) {
                appendingToSharedPreviewItem = null
                val latestTarget = uiState.activeSharedItems.firstOrNull { it.id == previewAppendTarget.id } ?: previewAppendTarget
                val combined = latestTarget.allImagesBase64() + newBase64List
                viewModel.saveSharedItem(
                    id = latestTarget.id,
                    title = latestTarget.title,
                    quantity = latestTarget.quantity,
                    category = latestTarget.category,
                    notes = latestTarget.notes,
                    imageBase64 = combined.firstOrNull().orEmpty(),
                    extraImagesBase64 = combined.drop(1),
                    partyName = latestTarget.partyName,
                    price = latestTarget.price,
                    purchase = latestTarget.purchase,
                    tags = latestTarget.tags,
                    piecesLeft = latestTarget.piecesLeft,
                    piecesLeftDate = latestTarget.piecesLeftDate,
                    piecesLeftHistory = latestTarget.piecesLeftHistory
                )
                return
            }
            if (showAddSharedItemDialog) {
                draftSharedPhotos = draftSharedPhotos + newBase64List
                return
            }
            val alreadyMulti = draftMultiSharedPhotos.isNotEmpty()
            if (encodedList.size == 1 && !alreadyMulti) {
                draftSharedPhotos = listOf(encodedList.first().base64)
                draftSharedPhotoTitle = encodedList.first().displayName
                if (uiState.activeSharedBoard != null) {
                    editingSharedItem = null
                    showAddSharedItemDialog = true
                }
            } else {
                resetSharedItemDialog()
                draftMultiSharedPhotos = draftMultiSharedPhotos + encodedList
            }
        } else {
            val previewAppendTarget = appendingToPersonalPreviewItem
            if (previewAppendTarget != null) {
                appendingToPersonalPreviewItem = null
                val latestTarget = uiState.checklistItems.firstOrNull { it.id == previewAppendTarget.id } ?: previewAppendTarget
                val combined = latestTarget.allImagesBase64() + newBase64List
                viewModel.saveChecklistItem(
                    id = latestTarget.id,
                    title = latestTarget.title,
                    quantity = latestTarget.quantity,
                    category = latestTarget.category,
                    notes = latestTarget.notes,
                    imageBase64 = combined.firstOrNull().orEmpty(),
                    extraImagesBase64 = combined.drop(1),
                    partyName = latestTarget.partyName,
                    price = latestTarget.price,
                    purchase = latestTarget.purchase,
                    tags = latestTarget.tags,
                    piecesLeft = latestTarget.piecesLeft,
                    piecesLeftDate = latestTarget.piecesLeftDate,
                    piecesLeftHistory = latestTarget.piecesLeftHistory
                )
                return
            }
            if (showAddPersonalItemDialog) {
                draftPersonalPhotos = draftPersonalPhotos + newBase64List
                return
            }
            val alreadyMulti = draftMultiPersonalPhotos.isNotEmpty()
            if (encodedList.size == 1 && !alreadyMulti) {
                draftPersonalPhotos = listOf(encodedList.first().base64)
                draftPersonalPhotoTitle = encodedList.first().displayName
                editingPersonalItem = null
                preselectedCategory = sortedCategories.firstOrNull() ?: "General Stock"
                showAddPersonalItemDialog = true
            } else {
                resetPersonalItemDialog()
                draftMultiPersonalPhotos = draftMultiPersonalPhotos + encodedList
            }
        }
    }

    fun handleSelectedUris(uris: List<Uri>) {
        if (uris.isEmpty()) {
            appendingToPersonalPreviewItem = null
            appendingToSharedPreviewItem = null
            return
        }
        scope.launch {
            isPreparingPhotos = true
            val encodedList = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    val bmp = ImageUtils.decodeBitmapFromUri(context, uri, maxDimension = 1024)
                    bmp?.let {
                        val b64 = ImageUtils.encodeToBase64(it, maxWidth = 720, quality = 74)
                        val name = DeviceAlbumBrowser.queryDisplayName(context, uri)
                        if (b64.isNotBlank()) {
                            DraftMultiPhoto(
                                id = UUID.randomUUID().toString(),
                                base64 = b64,
                                displayName = name
                            )
                        } else {
                            null
                        }
                    }
                }
            }
            isPreparingPhotos = false
            applyEncodedPhotos(encodedList)
        }
    }

    fun handlePickedBrowserPhotos(picked: List<PickerPhotoItem>) {
        if (picked.isEmpty()) return
        scope.launch {
            isPreparingPhotos = true
            val encodedList = withContext(Dispatchers.IO) {
                picked.mapNotNull { item ->
                    val resolvedB64 = when {
                        item.base64.isNotBlank() -> item.base64
                        item.uri != null -> {
                            val bmp = ImageUtils.decodeBitmapFromUri(context, item.uri, maxDimension = 1024)
                            bmp?.let { ImageUtils.encodeToBase64(it, maxWidth = 720, quality = 74) } ?: ""
                        }
                        else -> ""
                    }
                    if (resolvedB64.isNotBlank()) {
                        DraftMultiPhoto(
                            id = UUID.randomUUID().toString(),
                            base64 = resolvedB64,
                            displayName = item.displayName
                        )
                    } else {
                        null
                    }
                }
            }
            isPreparingPhotos = false
            applyEncodedPhotos(encodedList)
        }
    }

    val checklistPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris -> handleSelectedUris(uris) }

    val checklistFileSearchPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> handleSelectedUris(uris) }

    val checklistNativeGalleryPicker = rememberNativeGalleryPickerLauncher(
        maxSelection = 20
    ) { uris -> handleSelectedUris(uris) }

    val linkAlbumFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            DeviceAlbumBrowser.savePersistedTreeUri(context, treeUri)
            albumRefreshKey += 1
        }
    }

    val activePersonalItems = remember(uiState.checklistItems, searchQuery) {
        uiState.checklistItems
            .filter { !it.isDeleted }
            .filter {
                searchQuery.isBlank() ||
                    it.title.contains(searchQuery, ignoreCase = true) ||
                    it.sharedName.contains(searchQuery, ignoreCase = true) ||
                    it.partyName.contains(searchQuery, ignoreCase = true) ||
                    it.price.contains(searchQuery, ignoreCase = true) ||
                    it.purchase.contains(searchQuery, ignoreCase = true) ||
                    it.category.contains(searchQuery, ignoreCase = true) ||
                    it.tags.contains(searchQuery, ignoreCase = true) ||
                    it.notes.contains(searchQuery, ignoreCase = true) ||
                    it.piecesLeft.contains(searchQuery, ignoreCase = true) ||
                    it.piecesLeftDate.contains(searchQuery, ignoreCase = true) ||
                    it.piecesLeftHistory.any { entry ->
                        entry.date.contains(searchQuery, ignoreCase = true) ||
                            entry.piecesLeft.contains(searchQuery, ignoreCase = true)
                    }
            }
    }

    val selectedPersonalPhotoCount = remember(activePersonalItems) {
        activePersonalItems.count { it.imageBase64.isNotBlank() && it.isChecked }
    }
    val selectedSharedPhotoCount = remember(uiState.activeSharedItems) {
        uiState.activeSharedItems.count { it.imageBase64.isNotBlank() && it.isChecked }
    }

    val effectivePersonalSelectedIds = remember(
        isPersonalMultiSelectMode,
        multiSelectedPersonalIds,
        activePersonalItems
    ) {
        if (isPersonalMultiSelectMode) {
            val validIds = activePersonalItems.map { it.id }.toSet()
            multiSelectedPersonalIds.filter { it in validIds }.toSet()
        } else {
            activePersonalItems.filter { it.imageBase64.isNotBlank() && it.isChecked }.map { it.id }.toSet()
        }
    }

    val effectiveSharedSelectedIds = remember(
        isSharedMultiSelectMode,
        multiSelectedSharedIds,
        uiState.activeSharedItems
    ) {
        if (isSharedMultiSelectMode) {
            val validIds = uiState.activeSharedItems.map { it.id }.toSet()
            multiSelectedSharedIds.filter { it in validIds }.toSet()
        } else {
            uiState.activeSharedItems.filter { it.imageBase64.isNotBlank() && it.isChecked }.map { it.id }.toSet()
        }
    }

    BackHandler(
        enabled = (effectiveSubTab == 0 && isPersonalMultiSelectMode) ||
            (effectiveSubTab == 1 && isSharedMultiSelectMode)
    ) {
        if (effectiveSubTab == 0) {
            isPersonalMultiSelectMode = false
            multiSelectedPersonalIds = emptySet()
        } else {
            isSharedMultiSelectMode = false
            multiSelectedSharedIds = emptySet()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (effectiveSubTab == 0) {
                        editingPersonalItem = null
                        draftPersonalPhotos = emptyList()
                        draftPersonalPhotoTitle = ""
                        preselectedCategory = sortedCategories.firstOrNull() ?: "General Stock"
                        showAddPersonalItemDialog = true
                    } else if (uiState.activeSharedBoard != null) {
                        editingSharedItem = null
                        draftSharedPhotos = emptyList()
                        draftSharedPhotoTitle = ""
                        showAddSharedItemDialog = true
                    } else {
                        showCreateBoardDialog = true
                    }
                },
                modifier = Modifier.testTag("checklist_fab")
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = if (effectiveSubTab == 0) "Add checklist item" else "Add shared board or item"
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (forcedSubTab == null) {
                TabRow(selectedTabIndex = selectedSubTab) {
                    Tab(
                        selected = selectedSubTab == 0,
                        onClick = { selectedSubTab = 0 },
                        modifier = Modifier.height(38.dp),
                        text = { Text("My Stock Lists", style = MaterialTheme.typography.labelLarge) }
                    )
                    Tab(
                        selected = selectedSubTab == 1,
                        onClick = { selectedSubTab = 1 },
                        modifier = Modifier.height(38.dp),
                        text = { Text("Shared Live Boards", style = MaterialTheme.typography.labelLarge) }
                    )
                }
            }
            if (isPreparingPhotos) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            val showStickyPersonalBar = effectiveSubTab == 0 &&
                (isPersonalMultiSelectMode || selectedPersonalPhotoCount > 0)
            val showStickySharedBar = effectiveSubTab == 1 &&
                (isSharedMultiSelectMode || selectedSharedPhotoCount > 0)
            if (showStickyPersonalBar || showStickySharedBar) {
                val isSharedBar = showStickySharedBar
                val activeCount = if (isSharedBar) effectiveSharedSelectedIds.size else effectivePersonalSelectedIds.size
                val isMultiMode = if (isSharedBar) isSharedMultiSelectMode else isPersonalMultiSelectMode
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(if (isSharedBar) "shared_selection_sticky_bar" else "personal_selection_sticky_bar")
                ) {
                    if (isSharedBar) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            activeCount > 0 -> "$activeCount photo(s) selected"
                                            else -> "Tap photos to select"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (isMultiMode && activeCount == 0) {
                                        Text(
                                            text = "Select photos to move category or board",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        if (isSharedMultiSelectMode) {
                                            isSharedMultiSelectMode = false
                                            multiSelectedSharedIds = emptySet()
                                        } else {
                                            viewModel.unselectAllSharedPhotos()
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("unselect_all_shared_photos_button")
                                ) {
                                    Text(if (isMultiMode) "Done" else "Unselect")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { showBulkMoveCategoryForShared = true },
                                    enabled = activeCount > 0,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .testTag("shared_bulk_change_category_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text("Category", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = {
                                        val selectedList = uiState.activeSharedItems.filter {
                                            it.id in effectiveSharedSelectedIds
                                        }
                                        if (selectedList.isNotEmpty()) {
                                            moveSharedItemsUsedCheckedSelection = !isSharedMultiSelectMode
                                            moveSharedItemsBoardTarget = selectedList
                                        }
                                    },
                                    enabled = activeCount > 0,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .testTag("shared_bulk_move_board_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapHoriz,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text("Move Board", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            activeCount > 0 -> "$activeCount photo(s) selected"
                                            else -> "Tap photos to select"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (isMultiMode && activeCount == 0) {
                                        Text(
                                            text = "Select photos to change category or move to Photos tab",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        if (isPersonalMultiSelectMode) {
                                            isPersonalMultiSelectMode = false
                                            multiSelectedPersonalIds = emptySet()
                                        } else {
                                            viewModel.unselectAllChecklistPhotos()
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("unselect_all_photos_button")
                                ) {
                                    Text(if (isMultiMode) "Done" else "Unselect")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { showBulkMoveCategoryForShared = false },
                                    enabled = activeCount > 0,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .testTag("personal_bulk_change_category_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text("Category", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = {
                                        val selectedPhotos = uiState.checklistItems.filter {
                                            !it.isDeleted &&
                                                it.id in effectivePersonalSelectedIds &&
                                                it.allImagesBase64().isNotEmpty()
                                        }
                                        if (selectedPhotos.isNotEmpty()) {
                                            movePersonalToPhotosTarget = selectedPhotos
                                        }
                                    },
                                    enabled = activeCount > 0,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .testTag("personal_bulk_move_to_photos_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapHoriz,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text("To Photos", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            if (effectiveSubTab == 0) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("personal_checklist_list"),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "personal_compact_controls") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            // Compact single-line search bar (36dp height)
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
                                                text = "Search items or categories...",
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
                                                .testTag("checklist_search_input")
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

                            // Single compact horizontally-scrollable action strip (32dp chips)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        pickForSharedBoard = false
                                        viewModel.loadAllBoardsForPhotoLibrary(force = false)
                                        showSmartPhotoSourceDialog = true
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(15.dp))
                                    },
                                    label = { Text("+ Photo(s)") },
                                    modifier = Modifier.height(32.dp).testTag("add_photo_note_button")
                                )
                                FilterChip(
                                    selected = isPersonalMultiSelectMode,
                                    onClick = {
                                        if (isPersonalMultiSelectMode) {
                                            isPersonalMultiSelectMode = false
                                            multiSelectedPersonalIds = emptySet()
                                        } else {
                                            multiSelectedPersonalIds = emptySet()
                                            isPersonalMultiSelectMode = true
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(15.dp))
                                    },
                                    label = { Text(if (isPersonalMultiSelectMode) "Selecting" else "Multi-Select") },
                                    modifier = Modifier.height(32.dp).testTag("personal_multiselect_chip")
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        viewModel.loadAllBoardsForPhotoLibrary(force = false)
                                        showPhotoLibraryDialog = true
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(15.dp))
                                    },
                                    label = { Text("Library") },
                                    modifier = Modifier.height(32.dp).testTag("open_photo_library_button")
                                )
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        viewModel.publishPersonalListToPublicBoard {
                                            if (forcedSubTab != null && onNavigateToLiveBoards != null) {
                                                onNavigateToLiveBoards(true)
                                            } else {
                                                selectedSubTab = 1
                                                showShareDialog = true
                                            }
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(15.dp))
                                    },
                                    label = { Text("Public Link") },
                                    modifier = Modifier.height(32.dp).testTag("publish_public_link_button")
                                )
                                Box {
                                    FilterChip(
                                        selected = false,
                                        onClick = { showSortMenu = true },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, modifier = Modifier.size(15.dp))
                                        },
                                        label = { Text(uiState.checklistSortOption.label) },
                                        modifier = Modifier.height(32.dp).testTag("checklist_sort_button")
                                    )
                                    DropdownMenu(
                                        expanded = showSortMenu,
                                        onDismissRequest = { showSortMenu = false }
                                    ) {
                                        ChecklistSortOption.entries.forEach { option ->
                                            DropdownMenuItem(
                                                text = { Text(option.label) },
                                                onClick = {
                                                    viewModel.setChecklistSortOption(option)
                                                    showSortMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                                FilterChip(
                                    selected = false,
                                    onClick = { showManagePersonalCategories = true },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                    },
                                    label = { Text("Categories") },
                                    modifier = Modifier.height(32.dp).testTag("edit_categories_button")
                                )
                                Box {
                                    FilterChip(
                                        selected = uiState.checklistItemSortOption != ChecklistItemSortOption.NAME_ASC,
                                        onClick = { showItemSortMenu = true },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(15.dp))
                                        },
                                        label = { Text("Items: ${uiState.checklistItemSortOption.label}") },
                                        modifier = Modifier.height(32.dp).testTag("checklist_item_sort_button")
                                    )
                                    DropdownMenu(
                                        expanded = showItemSortMenu,
                                        onDismissRequest = { showItemSortMenu = false }
                                    ) {
                                        ChecklistItemSortOption.entries.forEach { option ->
                                            DropdownMenuItem(
                                                text = { Text(option.label) },
                                                onClick = {
                                                    viewModel.setChecklistItemSortOption(option)
                                                    showItemSortMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val grouped = sortedCategories.map { cat ->
                                            cat to CategorySortHelper.sortChecklistItems(
                                                activePersonalItems.filter { it.category.equals(cat, ignoreCase = true) },
                                                uiState.checklistItemSortOption
                                            )
                                                .map {
                                                    HtmlChecklistItem(
                                                        title = it.title,
                                                        quantity = it.quantity,
                                                        notes = it.notes,
                                                        isChecked = it.isChecked,
                                                        imageBase64 = it.imageBase64,
                                                        extraImagesBase64 = it.extraImagesBase64,
                                                        updatedAt = it.updatedAt,
                                                        partyName = it.partyName,
                                                        price = it.price,
                                                        purchase = it.purchase,
                                                        category = it.category,
                                                        tags = it.tags,
                                                        piecesLeft = it.piecesLeft,
                                                        piecesLeftDate = it.piecesLeftDate,
                                                        piecesLeftHistory = resolvePiecesLeftHistory(
                                                            it.piecesLeftHistory,
                                                            it.piecesLeft,
                                                            it.piecesLeftDate
                                                        )
                                                    )
                                                }
                                        }.filter { it.second.isNotEmpty() }
                                        ShareUtils.exportChecklistHtmlFile(
                                            context = context,
                                            title = "ShopKeep Restock Checklist",
                                            sections = grouped
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Html, contentDescription = "Export interactive HTML checklist", modifier = Modifier.size(15.dp))
                                    },
                                    label = { Text("HTML") },
                                    modifier = Modifier.height(32.dp).testTag("export_html_checklist_button")
                                )
                            }
                        }
                    }

                    items(sortedCategories, key = { it }) { category ->
                        val catItems = remember(activePersonalItems, category, uiState.checklistItemSortOption) {
                            CategorySortHelper.sortChecklistItems(
                                items = activePersonalItems.filter {
                                    it.category.equals(category, ignoreCase = true)
                                },
                                sortOption = uiState.checklistItemSortOption
                            )
                        }
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = category,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "${catItems.count { !it.isChecked }} pending • ${catItems.size} total",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (isPersonalMultiSelectMode) {
                                            val catPhotoIds = remember(catItems) {
                                                catItems.filter { it.imageBase64.isNotBlank() }.map { it.id }
                                            }
                                            if (catPhotoIds.isNotEmpty()) {
                                                val allSelectedInCat = catPhotoIds.all { it in multiSelectedPersonalIds }
                                                TextButton(
                                                    onClick = {
                                                        multiSelectedPersonalIds = if (allSelectedInCat) {
                                                            multiSelectedPersonalIds - catPhotoIds.toSet()
                                                        } else {
                                                            multiSelectedPersonalIds + catPhotoIds.toSet()
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                    modifier = Modifier.height(34.dp).testTag("select_all_cat_$category")
                                                ) {
                                                    Text(if (allSelectedInCat) "Unselect" else "Select All")
                                                }
                                            }
                                        }
                                        if (catItems.size >= 2) {
                                            IconButton(
                                                onClick = { reorderPersonalCategoryTarget = category },
                                                modifier = Modifier.testTag("reorder_category_items_$category")
                                            ) {
                                                Icon(
                                                    Icons.Rounded.SwapVert,
                                                    contentDescription = "Reorder or sort items in $category"
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { renamingCategoryTarget = category to false },
                                            modifier = Modifier.testTag("rename_category_${category}")
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit category name")
                                        }
                                        IconButton(
                                            onClick = {
                                                editingPersonalItem = null
                                                draftPersonalPhotos = emptyList()
                                                draftPersonalPhotoTitle = ""
                                                preselectedCategory = category
                                                showAddPersonalItemDialog = true
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Add item to $category")
                                        }
                                    }
                                }

                                val markedPersonalInCat = remember(catItems) { catItems.filter { it.isChecked } }
                                if (markedPersonalInCat.isNotEmpty()) {
                                    CategoryUnmarkAllStrip(
                                        markedCount = markedPersonalInCat.size,
                                        categoryName = category,
                                        testTag = "unmark_all_category_$category",
                                        onUnmarkAll = {
                                            unmarkCategoryConfirmTarget = UnmarkCategoryConfirmation(
                                                category = category,
                                                itemIds = markedPersonalInCat.map { it.id },
                                                isShared = false
                                            )
                                        }
                                    )
                                }

                                if (catItems.isEmpty()) {
                                    Text(
                                        text = "No items yet. Tap + or + Photo Note to add to $category.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                } else {
                                    val ordered = orderPersonalCategoryItems(catItems)
                                    val unmarkedPhotos = ordered.unmarkedPhotos
                                    val orderedTextItems = ordered.orderedText
                                    val markedPhotos = ordered.markedPhotos

                                    if (unmarkedPhotos.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        ResponsivePhotoGrid(items = unmarkedPhotos) { photoItem, cardModifier ->
                                                ChecklistPhotoNoteCard(
                                                    itemId = photoItem.id,
                                                    title = photoItem.title,
                                                    quantity = photoItem.quantity,
                                                    notes = photoItem.notes,
                                                    isSelected = if (isPersonalMultiSelectMode) {
                                                        photoItem.id in multiSelectedPersonalIds
                                                    } else {
                                                        photoItem.isChecked
                                                    },
                                                    imageBase64 = photoItem.imageBase64,
                                                    extraImagesBase64 = photoItem.extraImagesBase64,
                                                    onToggleSelect = {
                                                        if (isPersonalMultiSelectMode) {
                                                            multiSelectedPersonalIds = if (photoItem.id in multiSelectedPersonalIds) {
                                                                multiSelectedPersonalIds - photoItem.id
                                                            } else {
                                                                multiSelectedPersonalIds + photoItem.id
                                                            }
                                                        } else {
                                                            viewModel.toggleChecklistItem(photoItem)
                                                        }
                                                    },
                                                    onPreviewPhoto = {
                                                        if (isPersonalMultiSelectMode) {
                                                            multiSelectedPersonalIds = if (photoItem.id in multiSelectedPersonalIds) {
                                                                multiSelectedPersonalIds - photoItem.id
                                                            } else {
                                                                multiSelectedPersonalIds + photoItem.id
                                                            }
                                                        } else {
                                                            previewPersonalPhotoItem = photoItem
                                                        }
                                                    },
                                                    onLongSelect = {
                                                        isPersonalMultiSelectMode = true
                                                        multiSelectedPersonalIds = multiSelectedPersonalIds + photoItem.id
                                                    },
                                                    onEdit = {
                                                        editingPersonalItem = photoItem
                                                        draftPersonalPhotos = photoItem.allImagesBase64()
                                                        preselectedCategory = photoItem.category
                                                        showAddPersonalItemDialog = true
                                                    },
                                                    onMove = {
                                                        movePersonalToPhotosTarget = listOf(photoItem)
                                                    },
                                                    moveContentDescription = "Move to Photos album",
                                                    onDelete = { viewModel.deleteChecklistItem(photoItem.id, permanent = false) },
                                                    modifier = cardModifier,
                                                    partyName = photoItem.partyName,
                                                    price = photoItem.price,
                                                    purchase = photoItem.purchase,
                                                    category = photoItem.category,
                                                    tags = photoItem.tags,
                                                    piecesLeft = photoItem.piecesLeft,
                                                    piecesLeftDate = photoItem.piecesLeftDate,
                                                    extraBadge = photoItem.sharedName.trim().takeIf { it.isNotEmpty() }?.let { "Shared: $it" }.orEmpty()
                                                )
                                        }
                                    }

                                    if (orderedTextItems.isNotEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        orderedTextItems.forEach { item ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        editingPersonalItem = item
                                                        draftPersonalPhotos = item.allImagesBase64()
                                                        preselectedCategory = item.category
                                                        showAddPersonalItemDialog = true
                                                    }
                                                    .padding(vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = item.isChecked,
                                                    onCheckedChange = { viewModel.toggleChecklistItem(item) }
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = item.title,
                                                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else null,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    if (item.quantity.isNotBlank() || item.notes.isNotBlank()) {
                                                        Text(
                                                            text = listOf(item.quantity, item.notes).filter { it.isNotBlank() }.joinToString(" • "),
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                IconButton(onClick = { viewModel.deleteChecklistItem(item.id, permanent = false) }) {
                                                    Icon(
                                                        Icons.Rounded.Delete,
                                                        contentDescription = "Move to recycle bin",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (markedPhotos.isNotEmpty()) {
                                        if (unmarkedPhotos.isNotEmpty() || orderedTextItems.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 10.dp, bottom = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Marked (${markedPhotos.size})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                TextButton(
                                                    onClick = {
                                                        unmarkCategoryConfirmTarget = UnmarkCategoryConfirmation(
                                                            category = category,
                                                            itemIds = markedPersonalInCat.map { it.id },
                                                            isShared = false
                                                        )
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                    modifier = Modifier
                                                        .height(32.dp)
                                                        .testTag("unmark_all_marked_section_$category")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.RemoveDone,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Unmark All", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        } else {
                                            Spacer(Modifier.height(8.dp))
                                        }
                                        ResponsivePhotoGrid(items = markedPhotos) { photoItem, cardModifier ->
                                                ChecklistPhotoNoteCard(
                                                    itemId = photoItem.id,
                                                    title = photoItem.title,
                                                    quantity = photoItem.quantity,
                                                    notes = photoItem.notes,
                                                    isSelected = if (isPersonalMultiSelectMode) {
                                                        photoItem.id in multiSelectedPersonalIds
                                                    } else {
                                                        photoItem.isChecked
                                                    },
                                                    imageBase64 = photoItem.imageBase64,
                                                    extraImagesBase64 = photoItem.extraImagesBase64,
                                                    onToggleSelect = {
                                                        if (isPersonalMultiSelectMode) {
                                                            multiSelectedPersonalIds = if (photoItem.id in multiSelectedPersonalIds) {
                                                                multiSelectedPersonalIds - photoItem.id
                                                            } else {
                                                                multiSelectedPersonalIds + photoItem.id
                                                            }
                                                        } else {
                                                            viewModel.toggleChecklistItem(photoItem)
                                                        }
                                                    },
                                                    onPreviewPhoto = {
                                                        if (isPersonalMultiSelectMode) {
                                                            multiSelectedPersonalIds = if (photoItem.id in multiSelectedPersonalIds) {
                                                                multiSelectedPersonalIds - photoItem.id
                                                            } else {
                                                                multiSelectedPersonalIds + photoItem.id
                                                            }
                                                        } else {
                                                            previewPersonalPhotoItem = photoItem
                                                        }
                                                    },
                                                    onLongSelect = {
                                                        isPersonalMultiSelectMode = true
                                                        multiSelectedPersonalIds = multiSelectedPersonalIds + photoItem.id
                                                    },
                                                    onEdit = {
                                                        editingPersonalItem = photoItem
                                                        draftPersonalPhotos = photoItem.allImagesBase64()
                                                        preselectedCategory = photoItem.category
                                                        showAddPersonalItemDialog = true
                                                    },
                                                    onDelete = { viewModel.deleteChecklistItem(photoItem.id, permanent = false) },
                                                    onMove = { movePersonalToPhotosTarget = listOf(photoItem) },
                                                    moveContentDescription = "Move to Photos album",
                                                modifier = cardModifier,
                                                partyName = photoItem.partyName,
                                                price = photoItem.price,
                                                purchase = photoItem.purchase,
                                                category = photoItem.category,
                                                tags = photoItem.tags,
                                                piecesLeft = photoItem.piecesLeft,
                                                piecesLeftDate = photoItem.piecesLeftDate,
                                                extraBadge = photoItem.sharedName.trim().takeIf { it.isNotEmpty() }?.let { "Shared: $it" }.orEmpty()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // SHARED REAL-TIME BOARDS TAB (compact scrollable header so photos & categories fill the screen)
                val activeBoard = uiState.activeSharedBoard
                val hideSharedItemName = activeBoard?.hideItemName != false
                val sharedCategories = remember(
                    activeBoard?.categories,
                    uiState.activeSharedItems,
                    uiState.sharedChecklistSortOption
                ) {
                    viewModel.visibleSharedCategories()
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("shared_checklist_list"),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "shared_compact_controls") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = true,
                                    onClick = { showCreateBoardDialog = true },
                                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                    label = { Text("New Board") },
                                    modifier = Modifier.height(32.dp).testTag("create_shared_board_button")
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { showJoinBoardDialog = true },
                                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                    label = { Text("Join Code") },
                                    modifier = Modifier.height(32.dp).testTag("join_shared_board_button")
                                )
                                if (uiState.sharedChecklists.isNotEmpty()) {
                                    FilterChip(
                                        selected = false,
                                        onClick = { showManageSharedBoards = true },
                                        leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                        label = { Text("Boards") },
                                        modifier = Modifier.height(32.dp).testTag("manage_shared_boards_button")
                                    )
                                }
                                FilterChip(
                                    selected = false,
                                    onClick = { showManageDefaultSharedCategories = true },
                                    leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                    label = { Text("Default Cats") },
                                    modifier = Modifier.height(32.dp).testTag("default_shared_categories_chip")
                                )
                                if (activeBoard != null) {
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            pickForSharedBoard = true
                                            viewModel.loadAllBoardsForPhotoLibrary(force = false)
                                            showSmartPhotoSourceDialog = true
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                        label = { Text("+ Photo(s)") },
                                        modifier = Modifier.height(32.dp).testTag("add_shared_photo_note_button")
                                    )
                                    FilterChip(
                                        selected = isSharedMultiSelectMode,
                                        onClick = {
                                            if (isSharedMultiSelectMode) {
                                                isSharedMultiSelectMode = false
                                                multiSelectedSharedIds = emptySet()
                                            } else {
                                                multiSelectedSharedIds = emptySet()
                                                isSharedMultiSelectMode = true
                                            }
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                        label = { Text(if (isSharedMultiSelectMode) "Selecting" else "Multi-Select") },
                                        modifier = Modifier.height(32.dp).testTag("shared_multiselect_chip")
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            viewModel.loadAllBoardsForPhotoLibrary(force = false)
                                            showPhotoLibraryDialog = true
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                        label = { Text("Library") },
                                        modifier = Modifier.height(32.dp).testTag("open_shared_photo_library_button")
                                    )
                                    FilterChip(
                                        selected = true,
                                        onClick = { showShareDialog = true },
                                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                        label = { Text("Public Link") },
                                        modifier = Modifier.height(32.dp).testTag("open_share_link_dialog_button")
                                    )
                                    FilterChip(
                                        selected = hideSharedItemName,
                                        onClick = {
                                            viewModel.toggleSharedBoardHideItemName(
                                                activeBoard.shareCode,
                                                !hideSharedItemName
                                            )
                                        },
                                        label = {
                                            Text(if (hideSharedItemName) "Name: Hidden" else "Name: Visible")
                                        },
                                        modifier = Modifier.height(32.dp).testTag("hide_shared_name_chip")
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = { showManageSharedCategories = true },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                        label = { Text("Categories") },
                                        modifier = Modifier.height(32.dp).testTag("edit_shared_categories_button")
                                    )
                                    FilterChip(
                                        selected = false,
                                        enabled = !uiState.isRefreshingCloud,
                                        onClick = { viewModel.refreshActiveSharedBoard() },
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                        label = { Text(if (uiState.isRefreshingCloud) "Syncing..." else "Sync") },
                                        modifier = Modifier.height(32.dp).testTag("refresh_shared_board_button")
                                    )
                                    Box {
                                        FilterChip(
                                            selected = false,
                                            onClick = { showSharedSortMenu = true },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                            label = { Text(uiState.sharedChecklistSortOption.label) },
                                            modifier = Modifier.height(32.dp).testTag("shared_checklist_sort_button")
                                        )
                                        DropdownMenu(
                                            expanded = showSharedSortMenu,
                                            onDismissRequest = { showSharedSortMenu = false }
                                        ) {
                                            ChecklistSortOption.entries.forEach { option ->
                                                DropdownMenuItem(
                                                    text = { Text(option.label) },
                                                    onClick = {
                                                        viewModel.setSharedChecklistSortOption(option)
                                                        showSharedSortMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    Box {
                                        FilterChip(
                                            selected = uiState.sharedItemSortOption != ChecklistItemSortOption.NAME_ASC,
                                            onClick = { showSharedItemSortMenu = true },
                                            leadingIcon = { Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                            label = { Text("Items: ${uiState.sharedItemSortOption.label}") },
                                            modifier = Modifier.height(32.dp).testTag("shared_item_sort_button")
                                        )
                                        DropdownMenu(
                                            expanded = showSharedItemSortMenu,
                                            onDismissRequest = { showSharedItemSortMenu = false }
                                        ) {
                                            ChecklistItemSortOption.entries.forEach { option ->
                                                DropdownMenuItem(
                                                    text = { Text(option.label) },
                                                    onClick = {
                                                        viewModel.setSharedItemSortOption(option)
                                                        showSharedItemSortMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val grouped = sharedCategories.map { cat ->
                                                cat to CategorySortHelper.sortSharedChecklistItems(
                                                    uiState.activeSharedItems.filter { it.category.equals(cat, ignoreCase = true) },
                                                    uiState.sharedItemSortOption,
                                                    hideItemName = hideSharedItemName
                                                )
                                                    .map {
                                                        HtmlChecklistItem(
                                                            title = it.displayTitle(hideSharedItemName),
                                                            sharedName = it.sharedName,
                                                            hideNameInExport = hideSharedItemName,
                                                            quantity = it.quantity,
                                                            notes = it.notes,
                                                            isChecked = it.isChecked,
                                                            imageBase64 = it.imageBase64,
                                                            extraImagesBase64 = it.extraImagesBase64,
                                                            updatedAt = it.updatedAt,
                                                            partyName = it.partyName,
                                                            price = it.price,
                                                            purchase = it.purchase,
                                                            category = it.category,
                                                            tags = it.tags,
                                                            piecesLeft = it.piecesLeft,
                                                            piecesLeftDate = it.piecesLeftDate,
                                                            piecesLeftHistory = resolvePiecesLeftHistory(
                                                                it.piecesLeftHistory,
                                                                it.piecesLeft,
                                                                it.piecesLeftDate
                                                            )
                                                        )
                                                    }
                                            }.filter { it.second.isNotEmpty() }
                                            ShareUtils.exportChecklistHtmlFile(
                                                context = context,
                                                title = activeBoard.title.ifBlank { "ShopKeep Live Board" },
                                                sections = grouped
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Html, contentDescription = "Export shared board HTML", modifier = Modifier.size(15.dp)) },
                                        label = { Text("HTML") },
                                        modifier = Modifier.height(32.dp).testTag("export_shared_html_checklist_button")
                                    )
                                }
                            }

                            val sortedSharedBoards = remember(
                                uiState.sharedChecklists,
                                uiState.sharedBoardSortOption
                            ) {
                                viewModel.sortedSharedBoards(
                                    uiState.sharedChecklists,
                                    uiState.sharedBoardSortOption
                                )
                            }
                            if (sortedSharedBoards.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    sortedSharedBoards.forEach { board ->
                                        val isActiveBoard = uiState.activeSharedCode == board.shareCode
                                        FilterChip(
                                            selected = isActiveBoard,
                                            onClick = { viewModel.selectSharedChecklist(board.shareCode) },
                                            label = { Text("${board.title} (${board.shareCode})") },
                                            trailingIcon = if (isActiveBoard) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Edit,
                                                        contentDescription = "Rename ${board.title}",
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clickable { renamingBoardTarget = board }
                                                            .testTag("chip_rename_board_${board.shareCode}")
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                            modifier = Modifier.height(30.dp)
                                        )
                                    }
                                }
                            }

                            if (activeBoard != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { renamingBoardTarget = activeBoard }
                                        ) {
                                            Text(
                                                text = activeBoard.title.ifBlank { "Live Board" },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = (if (activeBoard.isPublicEditable) {
                                                    "Public: View & Mark/Unmark only"
                                                } else {
                                                    "Public: Strictly view-only"
                                                }) + " • " + if (hideSharedItemName) {
                                                    "Name hidden (Shared Name)"
                                                } else {
                                                    "Name visible"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { renamingBoardTarget = activeBoard },
                                            modifier = Modifier.testTag("active_board_rename_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Rename Live Board",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (activeBoard == null) {
                        item(key = "shared_empty_card") {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Real-Time Live Web Sharing", fontWeight = FontWeight.Bold)
                                    }
                                    Text(
                                        text = "Create a live board to get a shareable Web URL. Visitors can open the URL in any browser to view & mark items.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    } else {
                        items(sharedCategories, key = { it }) { cat ->
                                val itemsInCat = remember(uiState.activeSharedItems, cat, uiState.sharedItemSortOption, hideSharedItemName) {
                                    CategorySortHelper.sortSharedChecklistItems(
                                        items = uiState.activeSharedItems.filter {
                                            it.category.equals(cat, ignoreCase = true)
                                        },
                                        sortOption = uiState.sharedItemSortOption,
                                        hideItemName = hideSharedItemName
                                    )
                                }
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = cat,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (itemsInCat.isNotEmpty()) {
                                                    Text(
                                                        text = "${itemsInCat.count { !it.isChecked }} pending • ${itemsInCat.size} total",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (isSharedMultiSelectMode) {
                                                    val catPhotoIds = remember(itemsInCat) {
                                                        itemsInCat.filter { it.imageBase64.isNotBlank() }.map { it.id }
                                                    }
                                                    if (catPhotoIds.isNotEmpty()) {
                                                        val allSelectedInCat = catPhotoIds.all { it in multiSelectedSharedIds }
                                                        TextButton(
                                                            onClick = {
                                                                multiSelectedSharedIds = if (allSelectedInCat) {
                                                                    multiSelectedSharedIds - catPhotoIds.toSet()
                                                                } else {
                                                                    multiSelectedSharedIds + catPhotoIds.toSet()
                                                                }
                                                            },
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                            modifier = Modifier.height(34.dp).testTag("select_all_shared_cat_$cat")
                                                        ) {
                                                            Text(if (allSelectedInCat) "Unselect" else "Select All")
                                                        }
                                                    }
                                                }
                                                if (itemsInCat.size >= 2) {
                                                    IconButton(
                                                        onClick = { reorderSharedCategoryTarget = cat },
                                                        modifier = Modifier.testTag("reorder_shared_category_items_$cat")
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.SwapVert,
                                                            contentDescription = "Reorder or sort items in $cat"
                                                        )
                                                    }
                                                }
                                                IconButton(
                                                    onClick = { renamingCategoryTarget = cat to true },
                                                    modifier = Modifier.testTag("rename_shared_category_$cat")
                                                ) {
                                                    Icon(Icons.Rounded.Edit, contentDescription = "Rename shared category")
                                                }
                                            }
                                        }

                                        val markedSharedInCat = remember(itemsInCat) { itemsInCat.filter { it.isChecked } }
                                        if (markedSharedInCat.isNotEmpty()) {
                                            CategoryUnmarkAllStrip(
                                                markedCount = markedSharedInCat.size,
                                                categoryName = cat,
                                                testTag = "unmark_all_shared_category_$cat",
                                                onUnmarkAll = {
                                                    unmarkCategoryConfirmTarget = UnmarkCategoryConfirmation(
                                                        category = cat,
                                                        itemIds = markedSharedInCat.map { it.id },
                                                        isShared = true
                                                    )
                                                }
                                            )
                                        }

                                        val orderedShared = orderSharedCategoryItems(itemsInCat)
                                        val unmarkedSharedPhotos = orderedShared.unmarkedPhotos
                                        val orderedSharedText = orderedShared.orderedText
                                        val markedSharedPhotos = orderedShared.markedPhotos

                                        if (unmarkedSharedPhotos.isNotEmpty()) {
                                            Spacer(Modifier.height(6.dp))
                                            ResponsivePhotoGrid(items = unmarkedSharedPhotos) { photoItem, cardModifier ->
                                                ChecklistPhotoNoteCard(
                                                    itemId = photoItem.id,
                                                    title = photoItem.displayTitle(hideSharedItemName),
                                                    quantity = photoItem.quantity,
                                                    notes = photoItem.notes,
                                                    isSelected = if (isSharedMultiSelectMode) {
                                                        photoItem.id in multiSelectedSharedIds
                                                    } else {
                                                        photoItem.isChecked
                                                    },
                                                    imageBase64 = photoItem.imageBase64,
                                                    extraImagesBase64 = photoItem.extraImagesBase64,
                                                    onToggleSelect = {
                                                        if (isSharedMultiSelectMode) {
                                                            multiSelectedSharedIds = if (photoItem.id in multiSelectedSharedIds) {
                                                                multiSelectedSharedIds - photoItem.id
                                                            } else {
                                                                multiSelectedSharedIds + photoItem.id
                                                            }
                                                        } else {
                                                            viewModel.toggleSharedItem(photoItem)
                                                        }
                                                    },
                                                    onPreviewPhoto = {
                                                        if (isSharedMultiSelectMode) {
                                                            multiSelectedSharedIds = if (photoItem.id in multiSelectedSharedIds) {
                                                                multiSelectedSharedIds - photoItem.id
                                                            } else {
                                                                multiSelectedSharedIds + photoItem.id
                                                            }
                                                        } else {
                                                            previewSharedPhotoItem = photoItem
                                                        }
                                                    },
                                                    onLongSelect = {
                                                        isSharedMultiSelectMode = true
                                                        multiSelectedSharedIds = multiSelectedSharedIds + photoItem.id
                                                    },
                                                    onEdit = {
                                                        editingSharedItem = photoItem
                                                        draftSharedPhotos = photoItem.allImagesBase64()
                                                        showAddSharedItemDialog = true
                                                    },
                                                    onMove = {
                                                        moveSharedItemsUsedCheckedSelection = photoItem.isChecked
                                                        moveSharedItemsBoardTarget = listOf(photoItem)
                                                    },
                                                    onDelete = { viewModel.deleteSharedItem(photoItem.id) },
                                                    modifier = cardModifier,
                                                    partyName = photoItem.partyName,
                                                    price = photoItem.price,
                                                    purchase = photoItem.purchase,
                                                    category = photoItem.category,
                                                    tags = photoItem.tags,
                                                    piecesLeft = photoItem.piecesLeft,
                                                    piecesLeftDate = photoItem.piecesLeftDate
                                                )
                                            }
                                        }

                                        orderedSharedText.forEach { item ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        editingSharedItem = item
                                                        draftSharedPhotos = item.allImagesBase64()
                                                        draftSharedPhotoTitle = ""
                                                        showAddSharedItemDialog = true
                                                    }
                                                    .padding(vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = item.isChecked,
                                                    onCheckedChange = { viewModel.toggleSharedItem(item) }
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = item.displayTitle(hideSharedItemName),
                                                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else null
                                                    )
                                                    if (item.quantity.isNotBlank()) {
                                                        Text(item.quantity, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }
                                                IconButton(onClick = { viewModel.deleteSharedItem(item.id) }) {
                                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove shared item")
                                                }
                                            }
                                        }

                                        if (markedSharedPhotos.isNotEmpty()) {
                                            if (unmarkedSharedPhotos.isNotEmpty() || orderedSharedText.isNotEmpty()) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 10.dp, bottom = 4.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "Marked (${markedSharedPhotos.size})",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    TextButton(
                                                        onClick = {
                                                            unmarkCategoryConfirmTarget = UnmarkCategoryConfirmation(
                                                                category = cat,
                                                                itemIds = markedSharedInCat.map { it.id },
                                                                isShared = true
                                                            )
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                        modifier = Modifier
                                                            .height(32.dp)
                                                            .testTag("unmark_all_shared_marked_section_$cat")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.RemoveDone,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Unmark All", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            } else {
                                                Spacer(Modifier.height(6.dp))
                                            }
                                            ResponsivePhotoGrid(items = markedSharedPhotos) { photoItem, cardModifier ->
                                                ChecklistPhotoNoteCard(
                                                    itemId = photoItem.id,
                                                    title = photoItem.displayTitle(hideSharedItemName),
                                                    quantity = photoItem.quantity,
                                                    notes = photoItem.notes,
                                                    isSelected = if (isSharedMultiSelectMode) {
                                                        photoItem.id in multiSelectedSharedIds
                                                    } else {
                                                        photoItem.isChecked
                                                    },
                                                    imageBase64 = photoItem.imageBase64,
                                                    extraImagesBase64 = photoItem.extraImagesBase64,
                                                    onToggleSelect = {
                                                        if (isSharedMultiSelectMode) {
                                                            multiSelectedSharedIds = if (photoItem.id in multiSelectedSharedIds) {
                                                                multiSelectedSharedIds - photoItem.id
                                                            } else {
                                                                multiSelectedSharedIds + photoItem.id
                                                            }
                                                        } else {
                                                            viewModel.toggleSharedItem(photoItem)
                                                        }
                                                    },
                                                    onPreviewPhoto = {
                                                        if (isSharedMultiSelectMode) {
                                                            multiSelectedSharedIds = if (photoItem.id in multiSelectedSharedIds) {
                                                                multiSelectedSharedIds - photoItem.id
                                                            } else {
                                                                multiSelectedSharedIds + photoItem.id
                                                            }
                                                        } else {
                                                            previewSharedPhotoItem = photoItem
                                                        }
                                                    },
                                                    onLongSelect = {
                                                        isSharedMultiSelectMode = true
                                                        multiSelectedSharedIds = multiSelectedSharedIds + photoItem.id
                                                    },
                                                    onEdit = {
                                                        editingSharedItem = photoItem
                                                        draftSharedPhotos = photoItem.allImagesBase64()
                                                        showAddSharedItemDialog = true
                                                    },
                                                    onMove = {
                                                        moveSharedItemsUsedCheckedSelection = photoItem.isChecked
                                                        moveSharedItemsBoardTarget = listOf(photoItem)
                                                    },
                                                    onDelete = { viewModel.deleteSharedItem(photoItem.id) },
                                                    modifier = cardModifier,
                                                    partyName = photoItem.partyName,
                                                    price = photoItem.price,
                                                    purchase = photoItem.purchase,
                                                    category = photoItem.category,
                                                    tags = photoItem.tags,
                                                    piecesLeft = photoItem.piecesLeft,
                                                    piecesLeftDate = photoItem.piecesLeftDate
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

    if (showAddPersonalItemDialog) {
        val dialogSessionKey = editingPersonalItem?.id ?: "new_personal"
        var title by remember(dialogSessionKey) {
            mutableStateOf(editingPersonalItem?.title ?: draftPersonalPhotoTitle)
        }
        LaunchedEffect(draftPersonalPhotoTitle, dialogSessionKey) {
            if (editingPersonalItem == null && title.isBlank() && draftPersonalPhotoTitle.isNotBlank()) {
                title = draftPersonalPhotoTitle
            }
        }
        var sharedName by remember(dialogSessionKey) { mutableStateOf(editingPersonalItem?.sharedName ?: "") }
        var partyName by remember(dialogSessionKey) { mutableStateOf(editingPersonalItem?.partyName ?: "") }
        var price by remember(dialogSessionKey) { mutableStateOf(editingPersonalItem?.price ?: "") }
        var purchase by remember(dialogSessionKey) { mutableStateOf(editingPersonalItem?.purchase ?: "") }
        var qty by remember(dialogSessionKey) { mutableStateOf(editingPersonalItem?.quantity ?: "") }
        var category by remember(dialogSessionKey, preselectedCategory) { mutableStateOf(preselectedCategory) }
        var tags by remember(dialogSessionKey) { mutableStateOf(editingPersonalItem?.tags ?: "") }
        var notes by remember(dialogSessionKey) { mutableStateOf(editingPersonalItem?.notes ?: "") }
        var piecesLeft by remember(dialogSessionKey) { mutableStateOf(editingPersonalItem?.piecesLeft ?: "") }
        var piecesLeftDate by remember(dialogSessionKey) { mutableStateOf(editingPersonalItem?.piecesLeftDate ?: "") }
        var piecesLeftHistory by remember(dialogSessionKey) {
            mutableStateOf(
                resolvePiecesLeftHistory(
                    editingPersonalItem?.piecesLeftHistory.orEmpty(),
                    editingPersonalItem?.piecesLeft.orEmpty(),
                    editingPersonalItem?.piecesLeftDate.orEmpty()
                )
            )
        }
        val hasDraftPhotos = draftPersonalPhotos.any { it.isNotBlank() }
        AlertDialog(
            onDismissRequest = { resetPersonalItemDialog() },
            title = {
                Text(
                    when {
                        editingPersonalItem != null -> "Edit Stock Item"
                        hasDraftPhotos -> "Add Photo Note"
                        else -> "Add Stock Item"
                    }
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProductPhotosEditorSection(
                        photosBase64 = draftPersonalPhotos,
                        onCropPhotoAt = { idx, bmp ->
                            editorForShared = false
                            editorPhotoIndex = idx
                            editorDirectSavePersonal = null
                            editorTargetBitmap = bmp
                        },
                        onRemovePhotoAt = { idx ->
                            draftPersonalPhotos = draftPersonalPhotos.filterIndexed { i, _ -> i != idx }
                        },
                        onAddMorePhotosClick = {
                            pickForSharedBoard = false
                            appendingToPersonalPreviewItem = null
                            viewModel.loadAllBoardsForPhotoLibrary(force = false)
                            showSmartPhotoSourceDialog = true
                        },
                        cropButtonTag = "edit_dialog_crop_photo_button",
                        addMoreButtonTag = if (hasDraftPhotos) "edit_dialog_add_more_photos_button" else "attach_checklist_photo_button",
                        removeButtonTag = "edit_dialog_remove_photo_button"
                    )
                    ImageMetadataFormFields(
                        name = title,
                        onNameChange = { title = it },
                        sharedName = sharedName,
                        onSharedNameChange = { sharedName = it },
                        partyName = partyName,
                        onPartyNameChange = { partyName = it },
                        price = price,
                        onPriceChange = { price = it },
                        purchase = purchase,
                        onPurchaseChange = { purchase = it },
                        category = category,
                        onCategoryChange = { category = it },
                        tags = tags,
                        onTagsChange = { tags = it },
                        notes = notes,
                        onNotesChange = { notes = it },
                        availableCategories = sortedCategories,
                        availableParties = partyOptions,
                        onAddParty = { viewModel.addCustomPartyName(it) },
                        onEditParty = { oldV, newV -> viewModel.renamePartyName(oldV, newV) },
                        availableTags = tagOptions,
                        onAddTag = { viewModel.addCustomTag(it) },
                        onEditTag = { oldV, newV -> viewModel.renameTag(oldV, newV) },
                        onAddCategory = { viewModel.addChecklistCategory(it) },
                        onEditCategory = { oldCat, newCat ->
                            viewModel.renameChecklistCategory(oldCat, newCat)
                        },
                        nameLabel = if (hasDraftPhotos) "1. Name (optional)" else "1. Name",
                        quantity = qty,
                        onQuantityChange = { qty = it },
                        piecesLeft = piecesLeft,
                        onPiecesLeftChange = { piecesLeft = it },
                        piecesLeftDate = piecesLeftDate,
                        onPiecesLeftDateChange = { piecesLeftDate = it },
                        piecesLeftHistory = piecesLeftHistory,
                        onPiecesLeftHistoryChange = { piecesLeftHistory = it },
                        nameTestTag = "checklist_item_title_input",
                        sharedNameTestTag = "checklist_item_shared_name_input",
                        categoryTestTag = "checklist_item_category_input"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val effectiveTitle = title.trim().ifBlank {
                            if (hasDraftPhotos) "Photo Note" else sharedName.trim()
                        }
                        if (effectiveTitle.isNotBlank()) {
                            val finalHistory = finalizePiecesLeftHistory(
                                existingHistory = piecesLeftHistory,
                                legacyPiecesLeft = "",
                                legacyPiecesLeftDate = "",
                                currentPiecesLeft = piecesLeft,
                                currentPiecesLeftDate = piecesLeftDate
                            )
                            val (snapPieces, snapDate) = latestPiecesSnapshot(finalHistory, piecesLeft, piecesLeftDate)
                            val cleanPhotos = draftPersonalPhotos.map { it.trim() }.filter { it.isNotBlank() }
                            viewModel.saveChecklistItem(
                                id = editingPersonalItem?.id ?: "",
                                title = effectiveTitle,
                                sharedName = sharedName,
                                quantity = qty,
                                category = category,
                                notes = notes,
                                imageBase64 = cleanPhotos.firstOrNull().orEmpty(),
                                extraImagesBase64 = cleanPhotos.drop(1),
                                partyName = partyName,
                                price = price,
                                purchase = purchase,
                                tags = tags,
                                piecesLeft = snapPieces,
                                piecesLeftDate = snapDate,
                                piecesLeftHistory = finalHistory
                            )
                            resetPersonalItemDialog()
                        }
                    },
                    modifier = Modifier.testTag("save_checklist_item_button")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { resetPersonalItemDialog() }) { Text("Cancel") }
            }
        )
    }

    if (showManagePersonalCategories) {
        val entries = sortedCategories.map { cat ->
            EditableCategoryEntry(
                name = cat,
                itemCount = activePersonalItems.count { it.category.equals(cat, ignoreCase = true) }
            )
        }
        ManageCategoriesDialog(
            title = "Edit Stock Categories",
            categories = entries,
            fallbackMoveTarget = "General Stock",
            currentSortOption = uiState.checklistSortOption,
            onSelectSortOption = { viewModel.setChecklistSortOption(it) },
            onMoveCategory = { name, dir -> viewModel.movePersonalCategory(name, dir) },
            onAddCategory = { viewModel.addChecklistCategory(it) },
            onRenameCategory = { oldName, newName -> viewModel.renameChecklistCategory(oldName, newName) },
            onDeleteCategory = { name, moveTo -> viewModel.deleteChecklistCategory(name, moveTo) },
            onDismiss = { showManagePersonalCategories = false }
        )
    }

    val currentSharedBoardForCategories = uiState.activeSharedBoard
    if (showManageSharedCategories && currentSharedBoardForCategories != null) {
        val sharedCatNames = viewModel.visibleSharedCategories()
        val entries = sharedCatNames.map { cat ->
            EditableCategoryEntry(
                name = cat,
                itemCount = uiState.activeSharedItems.count { it.category.equals(cat, ignoreCase = true) }
            )
        }
        ManageCategoriesDialog(
            title = "Edit Live Board Categories",
            categories = entries,
            fallbackMoveTarget = sharedCatNames.firstOrNull()
                ?: uiState.defaultSharedCategories.firstOrNull()
                ?: "General",
            currentSortOption = uiState.sharedChecklistSortOption,
            onSelectSortOption = { viewModel.setSharedChecklistSortOption(it) },
            onMoveCategory = { name, dir -> viewModel.moveSharedCategory(name, dir) },
            onAddCategory = { viewModel.addSharedCategory(it) },
            onRenameCategory = { oldName, newName -> viewModel.renameSharedCategory(oldName, newName) },
            onDeleteCategory = { name, moveTo -> viewModel.deleteSharedCategory(name, moveTo) },
            headerContent = {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "By-Default Categories for New Boards (${uiState.defaultSharedCategories.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    showManageSharedCategories = false
                                    showManageDefaultSharedCategories = true
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .testTag("manage_categories_edit_defaults_button")
                            ) {
                                Text("Change Defaults", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { viewModel.saveActiveBoardCategoriesAsDefault() },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .testTag("manage_categories_save_as_default_button")
                            ) {
                                Text("Save These as Default", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }
            },
            onDismiss = { showManageSharedCategories = false }
        )
    }

    renamingCategoryTarget?.let { (oldName, isShared) ->
        var updatedName by remember(oldName) { mutableStateOf(oldName) }
        AlertDialog(
            onDismissRequest = { renamingCategoryTarget = null },
            title = { Text("Rename Category") },
            text = {
                OutlinedTextField(
                    value = updatedName,
                    onValueChange = { updatedName = it },
                    label = { Text("Category Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rename_category_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (updatedName.isNotBlank()) {
                            if (isShared) {
                                viewModel.renameSharedCategory(oldName, updatedName)
                            } else {
                                viewModel.renameChecklistCategory(oldName, updatedName)
                            }
                            renamingCategoryTarget = null
                        }
                    },
                    modifier = Modifier.testTag("confirm_rename_category_button")
                ) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renamingCategoryTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showManageSharedBoards) {
        val sortedSharedBoards = remember(uiState.sharedChecklists, uiState.sharedBoardSortOption) {
            viewModel.sortedSharedBoards(
                uiState.sharedChecklists,
                uiState.sharedBoardSortOption
            )
        }
        ManageSharedBoardsDialog(
            boards = sortedSharedBoards,
            activeShareCode = uiState.activeSharedCode,
            onSelectBoard = { code -> viewModel.selectSharedChecklist(code) },
            onCreateNewBoard = { showCreateBoardDialog = true },
            onMoveBoard = { code, dir -> viewModel.moveSharedBoard(code, dir) },
            onRenameBoard = { code, newTitle -> viewModel.renameSharedBoard(code, newTitle) },
            onDeleteBoard = { code -> viewModel.deleteSharedBoard(code) },
            onSortBoardsAtoZ = {
                viewModel.setSharedBoardSortOption(ChecklistSortOption.ALPHABETICAL_ASC)
            },
            defaultCategoriesCount = uiState.defaultSharedCategories.size,
            onEditDefaultCategories = { showManageDefaultSharedCategories = true },
            onDismiss = { showManageSharedBoards = false }
        )
    }

    renamingBoardTarget?.let { target ->
        var boardTitleInput by remember(target.shareCode, target.title) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renamingBoardTarget = null },
            title = { Text("Rename Live Board", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Board code: ${target.shareCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = boardTitleInput,
                        onValueChange = { boardTitleInput = it },
                        label = { Text("Live Board Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("active_rename_board_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = boardTitleInput.trim()
                        if (trimmed.isNotEmpty() && trimmed != target.title) {
                            viewModel.renameSharedBoard(target.shareCode, trimmed)
                        }
                        renamingBoardTarget = null
                    },
                    enabled = boardTitleInput.trim().isNotEmpty(),
                    modifier = Modifier.testTag("active_confirm_rename_board_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingBoardTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCreateBoardDialog) {
        var boardTitle by remember { mutableStateOf("") }
        var draftCategories by remember(uiState.defaultSharedCategories) {
            mutableStateOf(uiState.defaultSharedCategories)
        }
        var newStartCategory by remember { mutableStateOf("") }
        var saveAsDefault by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showCreateBoardDialog = false },
            title = { Text("Create Real-Time Shared Board") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = boardTitle,
                        onValueChange = { boardTitle = it },
                        label = { Text("Board Title (e.g. Sunita Set)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("shared_board_title_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Default Categories (${draftCategories.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(
                            onClick = {
                                showCreateBoardDialog = false
                                showManageDefaultSharedCategories = true
                            },
                            modifier = Modifier.testTag("create_board_edit_defaults_button")
                        ) {
                            Text("Edit Saved")
                        }
                    }

                    @OptIn(ExperimentalLayoutApi::class)
                    if (draftCategories.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            draftCategories.forEach { cat ->
                                InputChip(
                                    selected = false,
                                    onClick = {
                                        draftCategories = DefaultSharedCategoryHelper.remove(draftCategories, cat)
                                    },
                                    label = { Text(cat, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Remove $cat",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("create_board_cat_chip_$cat")
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "No starting categories — add one below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newStartCategory,
                            onValueChange = { newStartCategory = it },
                            label = { Text("Add category") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("create_board_new_cat_input")
                        )
                        Button(
                            onClick = {
                                val trimmed = newStartCategory.trim()
                                if (trimmed.isNotEmpty()) {
                                    draftCategories = DefaultSharedCategoryHelper.add(draftCategories, trimmed)
                                    newStartCategory = ""
                                }
                            },
                            modifier = Modifier.testTag("create_board_add_cat_button")
                        ) {
                            Text("Add")
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { saveAsDefault = !saveAsDefault }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = saveAsDefault,
                            onCheckedChange = { saveAsDefault = it },
                            modifier = Modifier.testTag("create_board_save_default_checkbox")
                        )
                        Text(
                            text = "Save these as default for future boards",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val pendingTyped = newStartCategory.trim()
                        val finalCategories = if (pendingTyped.isNotEmpty()) {
                            DefaultSharedCategoryHelper.add(draftCategories, pendingTyped)
                        } else {
                            draftCategories
                        }
                        if (saveAsDefault) {
                            viewModel.setDefaultSharedCategories(finalCategories, statusMessage = null)
                        }
                        viewModel.createSharedChecklist(
                            title = boardTitle.ifBlank { "Shop Restock Board" },
                            initialCategories = finalCategories
                        ) {
                            showShareDialog = true
                        }
                        showCreateBoardDialog = false
                    },
                    modifier = Modifier.testTag("confirm_create_board_button")
                ) { Text("Create & Get Link") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateBoardDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showManageDefaultSharedCategories) {
        val activeBoardForDefaults = uiState.activeSharedBoard
        DefaultSharedCategoriesDialog(
            defaultCategories = uiState.defaultSharedCategories,
            activeBoardTitle = activeBoardForDefaults?.title?.ifBlank { activeBoardForDefaults.shareCode },
            activeBoardCategories = if (activeBoardForDefaults != null) viewModel.visibleSharedCategories() else emptyList(),
            onAddCategory = { viewModel.addDefaultSharedCategory(it) },
            onRenameCategory = { oldName, newName -> viewModel.renameDefaultSharedCategory(oldName, newName) },
            onDeleteCategory = { viewModel.deleteDefaultSharedCategory(it) },
            onMoveCategory = { name, dir -> viewModel.moveDefaultSharedCategory(name, dir) },
            onSortAtoZ = { viewModel.sortDefaultSharedCategoriesAtoZ() },
            onResetDefaults = { viewModel.resetDefaultSharedCategories() },
            onCopyFromActiveBoard = if (activeBoardForDefaults != null) {
                { viewModel.saveActiveBoardCategoriesAsDefault() }
            } else null,
            onApplyToActiveBoard = if (activeBoardForDefaults != null) {
                { viewModel.applyDefaultCategoriesToActiveBoard(replaceEmptyCategories = true) }
            } else null,
            onDismiss = { showManageDefaultSharedCategories = false }
        )
    }

    if (showJoinBoardDialog) {
        var codeInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinBoardDialog = false },
            title = { Text("Join Shared Board") },
            text = {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it },
                    label = { Text("Share Code or Web URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (codeInput.isNotBlank()) {
                        viewModel.joinSharedChecklist(codeInput)
                        showJoinBoardDialog = false
                    }
                }) { Text("Join") }
            },
            dismissButton = {
                TextButton(onClick = { showJoinBoardDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddSharedItemDialog) {
        val board = uiState.activeSharedBoard
        val hideNameOnBoard = board?.hideItemName != false
        val dialogSessionKey = editingSharedItem?.id ?: "new_shared"
        var title by remember(dialogSessionKey) {
            mutableStateOf(editingSharedItem?.title ?: draftSharedPhotoTitle)
        }
        LaunchedEffect(draftSharedPhotoTitle, dialogSessionKey) {
            if (editingSharedItem == null && title.isBlank() && draftSharedPhotoTitle.isNotBlank()) {
                title = draftSharedPhotoTitle
            }
        }
        var sharedName by remember(dialogSessionKey) {
            mutableStateOf(editingSharedItem?.sharedName ?: "")
        }
        var partyName by remember(dialogSessionKey) { mutableStateOf(editingSharedItem?.partyName ?: "") }
        var price by remember(dialogSessionKey) { mutableStateOf(editingSharedItem?.price ?: "") }
        var purchase by remember(dialogSessionKey) { mutableStateOf(editingSharedItem?.purchase ?: "") }
        var qty by remember(dialogSessionKey) { mutableStateOf(editingSharedItem?.quantity ?: "") }
        var category by remember(dialogSessionKey, board?.shareCode) {
            mutableStateOf(
                editingSharedItem?.category
                    ?: board?.categories?.firstOrNull()
                    ?: uiState.defaultSharedCategories.firstOrNull()
                    ?: "General"
            )
        }
        var tags by remember(dialogSessionKey) { mutableStateOf(editingSharedItem?.tags ?: "") }
        var notes by remember(dialogSessionKey) { mutableStateOf(editingSharedItem?.notes ?: "") }
        var piecesLeft by remember(dialogSessionKey) { mutableStateOf(editingSharedItem?.piecesLeft ?: "") }
        var piecesLeftDate by remember(dialogSessionKey) { mutableStateOf(editingSharedItem?.piecesLeftDate ?: "") }
        var piecesLeftHistory by remember(dialogSessionKey) {
            mutableStateOf(
                resolvePiecesLeftHistory(
                    editingSharedItem?.piecesLeftHistory.orEmpty(),
                    editingSharedItem?.piecesLeft.orEmpty(),
                    editingSharedItem?.piecesLeftDate.orEmpty()
                )
            )
        }
        val hasSharedDraftPhotos = draftSharedPhotos.any { it.isNotBlank() }
        AlertDialog(
            onDismissRequest = { resetSharedItemDialog() },
            title = {
                Text(
                    when {
                        editingSharedItem != null -> "Edit Shared Item"
                        hasSharedDraftPhotos -> "Add Photo Note to Board"
                        else -> "Add to Shared Board"
                    }
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProductPhotosEditorSection(
                        photosBase64 = draftSharedPhotos,
                        onCropPhotoAt = { idx, bmp ->
                            editorForShared = true
                            editorPhotoIndex = idx
                            editorDirectSaveShared = null
                            editorTargetBitmap = bmp
                        },
                        onRemovePhotoAt = { idx ->
                            draftSharedPhotos = draftSharedPhotos.filterIndexed { i, _ -> i != idx }
                        },
                        onAddMorePhotosClick = {
                            pickForSharedBoard = true
                            appendingToSharedPreviewItem = null
                            viewModel.loadAllBoardsForPhotoLibrary(force = false)
                            showSmartPhotoSourceDialog = true
                        },
                        cropButtonTag = "shared_edit_dialog_crop_photo_button",
                        addMoreButtonTag = "shared_edit_dialog_add_more_photos_button",
                        removeButtonTag = "shared_edit_dialog_remove_photo_button"
                    )
                    val sharedCatChoices = ((board?.categories ?: emptyList()) + uiState.activeSharedItems.map { it.category })
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinctBy { it.lowercase() }
                        .sortedBy { it.lowercase() }
                    ImageMetadataFormFields(
                        name = title,
                        onNameChange = { title = it },
                        showNameField = !hideNameOnBoard,
                        sharedName = sharedName,
                        onSharedNameChange = { sharedName = it },
                        sharedNameLabel = if (hideNameOnBoard) "1. Shared Name" else "Shared Name (for Shared Board)",
                        partyName = partyName,
                        onPartyNameChange = { partyName = it },
                        price = price,
                        onPriceChange = { price = it },
                        purchase = purchase,
                        onPurchaseChange = { purchase = it },
                        category = category,
                        onCategoryChange = { category = it },
                        tags = tags,
                        onTagsChange = { tags = it },
                        notes = notes,
                        onNotesChange = { notes = it },
                        availableCategories = sharedCatChoices,
                        availableParties = partyOptions,
                        onAddParty = { viewModel.addCustomPartyName(it) },
                        onEditParty = { oldV, newV -> viewModel.renamePartyName(oldV, newV) },
                        availableTags = tagOptions,
                        onAddTag = { viewModel.addCustomTag(it) },
                        onEditTag = { oldV, newV -> viewModel.renameTag(oldV, newV) },
                        onAddCategory = { viewModel.addSharedCategory(it) },
                        onEditCategory = { oldCat, newCat ->
                            viewModel.renameSharedCategory(oldCat, newCat)
                        },
                        nameLabel = if (hasSharedDraftPhotos) "1. Name (optional)" else "1. Name",
                        quantity = qty,
                        onQuantityChange = { qty = it },
                        piecesLeft = piecesLeft,
                        onPiecesLeftChange = { piecesLeft = it },
                        piecesLeftDate = piecesLeftDate,
                        onPiecesLeftDateChange = { piecesLeftDate = it },
                        piecesLeftHistory = piecesLeftHistory,
                        onPiecesLeftHistoryChange = { piecesLeftHistory = it },
                        nameTestTag = "shared_item_title_input",
                        sharedNameTestTag = "shared_item_shared_name_input",
                        categoryTestTag = "shared_item_category_input"
                    )
                    val movingItem = editingSharedItem
                    if (movingItem != null) {
                        OutlinedButton(
                            onClick = {
                                moveSharedItemsUsedCheckedSelection = movingItem.isChecked
                                resetSharedItemDialog()
                                moveSharedItemsBoardTarget = listOf(movingItem)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_shared_move_board_button")
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Move to Another Live Board")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanSharedName = sharedName.trim()
                        val canSave = if (hideNameOnBoard) {
                            cleanSharedName.isNotBlank() || hasSharedDraftPhotos || editingSharedItem != null
                        } else {
                            title.isNotBlank() || cleanSharedName.isNotBlank() || hasSharedDraftPhotos
                        }
                        if (canSave) {
                            val effectiveTitle = if (hideNameOnBoard) {
                                editingSharedItem?.title?.takeIf { it.isNotBlank() }
                                    ?: if (hasSharedDraftPhotos) "Photo Note" else cleanSharedName.ifBlank { "Stock Item" }
                            } else {
                                title.trim().ifBlank { if (hasSharedDraftPhotos) "Photo Note" else cleanSharedName }
                            }
                            val finalHistory = finalizePiecesLeftHistory(
                                existingHistory = piecesLeftHistory,
                                legacyPiecesLeft = "",
                                legacyPiecesLeftDate = "",
                                currentPiecesLeft = piecesLeft,
                                currentPiecesLeftDate = piecesLeftDate
                            )
                            val (snapPieces, snapDate) = latestPiecesSnapshot(finalHistory, piecesLeft, piecesLeftDate)
                            val cleanPhotos = draftSharedPhotos.map { it.trim() }.filter { it.isNotBlank() }
                            viewModel.saveSharedItem(
                                id = editingSharedItem?.id ?: "",
                                title = effectiveTitle,
                                sharedName = sharedName,
                                quantity = qty,
                                category = category,
                                notes = notes,
                                imageBase64 = cleanPhotos.firstOrNull().orEmpty(),
                                extraImagesBase64 = cleanPhotos.drop(1),
                                partyName = partyName,
                                price = price,
                                purchase = purchase,
                                tags = tags,
                                piecesLeft = snapPieces,
                                piecesLeftDate = snapDate,
                                piecesLeftHistory = finalHistory
                            )
                            resetSharedItemDialog()
                        }
                    },
                    modifier = Modifier.testTag("save_shared_item_button")
                ) { Text(if (editingSharedItem != null) "Save" else "Add Item") }
            },
            dismissButton = {
                TextButton(onClick = { resetSharedItemDialog() }) { Text("Cancel") }
            }
        )
    }

    previewPersonalPhotoItem?.let { item ->
        val latest = uiState.checklistItems.firstOrNull { it.id == item.id } ?: item
        val bmp by rememberSmartBitmap(
            rawImage = latest.imageBase64,
            maxDimension = 0,
            isThumbnail = false
        )
        if (bmp != null) {
            val resolvedHist = resolvePiecesLeftHistory(
                latest.piecesLeftHistory,
                latest.piecesLeft,
                latest.piecesLeftDate
            )
            ChecklistPhotoNotePreviewDialog(
                title = latest.title,
                quantity = latest.quantity,
                notes = latest.notes,
                isSelected = latest.isChecked,
                bitmap = bmp!!,
                onToggleSelect = { viewModel.toggleChecklistItem(latest) },
                onOpenEditor = {
                    editorForShared = false
                    editorPhotoIndex = 0
                    editorDirectSavePersonal = latest
                    editorTargetBitmap = bmp!!
                    previewPersonalPhotoItem = null
                },
                onOpenEditorAtIndex = { idx, activeBmp ->
                    editorForShared = false
                    editorPhotoIndex = idx
                    editorDirectSavePersonal = latest
                    editorTargetBitmap = activeBmp
                    previewPersonalPhotoItem = null
                },
                onAddMorePhotos = {
                    pickForSharedBoard = false
                    appendingToPersonalPreviewItem = latest
                    viewModel.loadAllBoardsForPhotoLibrary(force = false)
                    showSmartPhotoSourceDialog = true
                },
                extraImagesBase64 = latest.extraImagesBase64,
                onDismiss = { previewPersonalPhotoItem = null },
                partyName = latest.partyName,
                price = latest.price,
                purchase = latest.purchase,
                category = latest.category,
                tags = latest.tags,
                piecesLeft = latest.piecesLeft,
                piecesLeftDate = latest.piecesLeftDate,
                piecesLeftHistory = resolvedHist,
                onPiecesLeftHistoryChange = { updated ->
                    val (snapPieces, snapDate) = latestPiecesSnapshot(updated)
                    viewModel.saveChecklistItem(
                        id = latest.id,
                        title = latest.title,
                        quantity = latest.quantity,
                        category = latest.category,
                        notes = latest.notes,
                        imageBase64 = latest.imageBase64,
                        extraImagesBase64 = latest.extraImagesBase64,
                        partyName = latest.partyName,
                        price = latest.price,
                        purchase = latest.purchase,
                        tags = latest.tags,
                        piecesLeft = snapPieces,
                        piecesLeftDate = snapDate,
                        piecesLeftHistory = updated
                    )
                },
                onEditDetails = {
                    editingPersonalItem = latest
                    draftPersonalPhotos = latest.allImagesBase64()
                    preselectedCategory = latest.category
                    previewPersonalPhotoItem = null
                    showAddPersonalItemDialog = true
                },
                onMoveToBoard = {
                    previewPersonalPhotoItem = null
                    movePersonalToPhotosTarget = listOf(latest)
                },
                moveToBoardLabel = "Move to Photos Album",
                sharedName = latest.sharedName
            )
        } else if (ImageKitService.isImageUrl(latest.imageBase64)) {
            AlertDialog(
                onDismissRequest = { previewPersonalPhotoItem = null },
                title = { Text(latest.title.ifBlank { "Photo Note" }) },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(22.dp))
                        Text("Loading photo from ImageKit...")
                    }
                },
                confirmButton = {
                    TextButton(onClick = { previewPersonalPhotoItem = null }) { Text("Close") }
                }
            )
        } else {
            previewPersonalPhotoItem = null
        }
    }

    previewSharedPhotoItem?.let { item ->
        val latest = uiState.activeSharedItems.firstOrNull { it.id == item.id } ?: item
        val bmp by rememberSmartBitmap(
            rawImage = latest.imageBase64,
            maxDimension = 0,
            isThumbnail = false
        )
        if (bmp != null) {
            val resolvedHist = resolvePiecesLeftHistory(
                latest.piecesLeftHistory,
                latest.piecesLeft,
                latest.piecesLeftDate
            )
            val hideNameOnBoard = uiState.activeSharedBoard?.hideItemName != false
            ChecklistPhotoNotePreviewDialog(
                title = latest.displayTitle(hideNameOnBoard),
                sharedName = latest.sharedName,
                showNameField = !hideNameOnBoard,
                quantity = latest.quantity,
                notes = latest.notes,
                isSelected = latest.isChecked,
                bitmap = bmp!!,
                onToggleSelect = { viewModel.toggleSharedItem(latest) },
                onOpenEditor = {
                    editorForShared = true
                    editorPhotoIndex = 0
                    editorDirectSaveShared = latest
                    editorTargetBitmap = bmp!!
                    previewSharedPhotoItem = null
                },
                onOpenEditorAtIndex = { idx, activeBmp ->
                    editorForShared = true
                    editorPhotoIndex = idx
                    editorDirectSaveShared = latest
                    editorTargetBitmap = activeBmp
                    previewSharedPhotoItem = null
                },
                onAddMorePhotos = {
                    pickForSharedBoard = true
                    appendingToSharedPreviewItem = latest
                    viewModel.loadAllBoardsForPhotoLibrary(force = false)
                    showSmartPhotoSourceDialog = true
                },
                extraImagesBase64 = latest.extraImagesBase64,
                onDismiss = { previewSharedPhotoItem = null },
                partyName = latest.partyName,
                price = latest.price,
                purchase = latest.purchase,
                category = latest.category,
                tags = latest.tags,
                piecesLeft = latest.piecesLeft,
                piecesLeftDate = latest.piecesLeftDate,
                piecesLeftHistory = resolvedHist,
                onPiecesLeftHistoryChange = { updated ->
                    val (snapPieces, snapDate) = latestPiecesSnapshot(updated)
                    viewModel.saveSharedItem(
                        id = latest.id,
                        title = latest.title,
                        quantity = latest.quantity,
                        category = latest.category,
                        notes = latest.notes,
                        imageBase64 = latest.imageBase64,
                        extraImagesBase64 = latest.extraImagesBase64,
                        partyName = latest.partyName,
                        price = latest.price,
                        purchase = latest.purchase,
                        tags = latest.tags,
                        piecesLeft = snapPieces,
                        piecesLeftDate = snapDate,
                        piecesLeftHistory = updated
                    )
                },
                onEditDetails = {
                    editingSharedItem = latest
                    draftSharedPhotos = latest.allImagesBase64()
                    previewSharedPhotoItem = null
                    showAddSharedItemDialog = true
                },
                onMoveToBoard = {
                    moveSharedItemsUsedCheckedSelection = latest.isChecked
                    previewSharedPhotoItem = null
                    moveSharedItemsBoardTarget = listOf(latest)
                }
            )
        } else if (ImageKitService.isImageUrl(latest.imageBase64)) {
            AlertDialog(
                onDismissRequest = { previewSharedPhotoItem = null },
                title = { Text(latest.title.ifBlank { "Photo Note" }) },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(22.dp))
                        Text("Loading photo from ImageKit...")
                    }
                },
                confirmButton = {
                    TextButton(onClick = { previewSharedPhotoItem = null }) { Text("Close") }
                }
            )
        } else {
            previewSharedPhotoItem = null
        }
    }

    editorTargetBitmap?.let { bmp ->
        ImageEditorDialog(
            sourceBitmap = bmp,
            onDismiss = {
                editorTargetBitmap = null
                editorDirectSavePersonal = null
                editorDirectSaveShared = null
            },
            onApply = { edited ->
                val encoded = ImageUtils.encodeToBase64(edited, maxWidth = 720, quality = 74)
                val directPersonal = editorDirectSavePersonal
                val directShared = editorDirectSaveShared
                if (directPersonal != null) {
                    val currentList = directPersonal.allImagesBase64().toMutableList()
                    if (editorPhotoIndex in currentList.indices) {
                        currentList[editorPhotoIndex] = encoded
                    } else if (encoded.isNotBlank()) {
                        currentList.add(encoded)
                    }
                    viewModel.saveChecklistItem(
                        id = directPersonal.id,
                        title = directPersonal.title,
                        quantity = directPersonal.quantity,
                        category = directPersonal.category,
                        notes = directPersonal.notes,
                        imageBase64 = currentList.firstOrNull().orEmpty(),
                        extraImagesBase64 = currentList.drop(1),
                        partyName = directPersonal.partyName,
                        price = directPersonal.price,
                        purchase = directPersonal.purchase,
                        tags = directPersonal.tags,
                        piecesLeft = directPersonal.piecesLeft,
                        piecesLeftDate = directPersonal.piecesLeftDate,
                        piecesLeftHistory = directPersonal.piecesLeftHistory
                    )
                } else if (directShared != null) {
                    val currentList = directShared.allImagesBase64().toMutableList()
                    if (editorPhotoIndex in currentList.indices) {
                        currentList[editorPhotoIndex] = encoded
                    } else if (encoded.isNotBlank()) {
                        currentList.add(encoded)
                    }
                    viewModel.saveSharedItem(
                        id = directShared.id,
                        title = directShared.title,
                        quantity = directShared.quantity,
                        category = directShared.category,
                        notes = directShared.notes,
                        imageBase64 = currentList.firstOrNull().orEmpty(),
                        extraImagesBase64 = currentList.drop(1),
                        partyName = directShared.partyName,
                        price = directShared.price,
                        purchase = directShared.purchase,
                        tags = directShared.tags,
                        piecesLeft = directShared.piecesLeft,
                        piecesLeftDate = directShared.piecesLeftDate,
                        piecesLeftHistory = directShared.piecesLeftHistory
                    )
                } else if (editorForShared) {
                    val updated = draftSharedPhotos.toMutableList()
                    if (editorPhotoIndex in updated.indices) {
                        updated[editorPhotoIndex] = encoded
                    } else if (encoded.isNotBlank()) {
                        updated.add(encoded)
                    }
                    draftSharedPhotos = updated
                } else {
                    val updated = draftPersonalPhotos.toMutableList()
                    if (editorPhotoIndex in updated.indices) {
                        updated[editorPhotoIndex] = encoded
                    } else if (encoded.isNotBlank()) {
                        updated.add(encoded)
                    }
                    draftPersonalPhotos = updated
                }
                editorTargetBitmap = null
                editorDirectSavePersonal = null
                editorDirectSaveShared = null
            }
        )
    }

    val currentBoard = uiState.activeSharedBoard
    if (showShareDialog && currentBoard != null) {
        ShareLinkReadyDialog(
            board = currentBoard,
            items = uiState.activeSharedItems,
            onTogglePublicEditable = { enabled ->
                viewModel.toggleSharedBoardPublicEditable(currentBoard.shareCode, enabled)
            },
            onToggleHideItemName = { enabled ->
                viewModel.toggleSharedBoardHideItemName(currentBoard.shareCode, enabled)
            },
            onSetAsPublicDefault = {
                viewModel.setBoardAsPublicDefault(currentBoard)
            },
            onRenameBoard = { newTitle ->
                viewModel.renameSharedBoard(currentBoard.shareCode, newTitle)
            },
            onDismiss = { showShareDialog = false }
        )
    }

    if (draftMultiPersonalPhotos.isNotEmpty()) {
        MultiPhotoUploadDialog(
            title = "Add Photo Notes",
            photos = draftMultiPersonalPhotos,
            availableCategories = sortedCategories,
            availableParties = partyOptions,
            onAddParty = { viewModel.addCustomPartyName(it) },
            onEditParty = { oldV, newV -> viewModel.renamePartyName(oldV, newV) },
            availableTags = tagOptions,
            onAddTag = { viewModel.addCustomTag(it) },
            onEditTag = { oldV, newV -> viewModel.renameTag(oldV, newV) },
            onAddCategory = { viewModel.addChecklistCategory(it) },
            onEditCategory = { oldCat, newCat -> viewModel.renameChecklistCategory(oldCat, newCat) },
            initialCategory = preselectedCategory.ifBlank { sortedCategories.firstOrNull() ?: "General Stock" },
            showQuantityField = true,
            onAddMoreClick = {
                pickForSharedBoard = false
                showSmartPhotoSourceDialog = true
            },
            onRemovePhoto = { id ->
                draftMultiPersonalPhotos = draftMultiPersonalPhotos.filterNot { it.id == id }
            },
            onUpdatePhoto = { id, updatedBase64 ->
                draftMultiPersonalPhotos = draftMultiPersonalPhotos.map {
                    if (it.id == id) it.copy(base64 = updatedBase64) else it
                }
            },
            onSaveMetadataWithMode = { meta, saveAsSingleEntry ->
                viewModel.saveMultipleChecklistPhotos(
                    photosBase64 = draftMultiPersonalPhotos.map { it.base64 },
                    baseTitle = meta.name,
                    sharedName = meta.sharedName,
                    quantity = meta.quantity,
                    category = meta.category,
                    notes = meta.notes,
                    photoTitles = draftMultiPersonalPhotos.map { it.displayName },
                    partyName = meta.partyName,
                    price = meta.price,
                    purchase = meta.purchase,
                    tags = meta.tags,
                    piecesLeft = meta.piecesLeft,
                    piecesLeftDate = meta.piecesLeftDate,
                    piecesLeftHistory = meta.piecesLeftHistory,
                    saveAsSingleEntry = saveAsSingleEntry
                )
                draftMultiPersonalPhotos = emptyList()
            },
            onDismiss = { draftMultiPersonalPhotos = emptyList() }
        )
    }

    if (draftMultiSharedPhotos.isNotEmpty()) {
        val board = uiState.activeSharedBoard
        val sharedCats = ((board?.categories ?: emptyList()) + uiState.activeSharedItems.map { it.category })
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
        MultiPhotoUploadDialog(
            title = "Add Live Board Photos",
            photos = draftMultiSharedPhotos,
            availableCategories = sharedCats,
            availableParties = partyOptions,
            onAddParty = { viewModel.addCustomPartyName(it) },
            onEditParty = { oldV, newV -> viewModel.renamePartyName(oldV, newV) },
            availableTags = tagOptions,
            onAddTag = { viewModel.addCustomTag(it) },
            onEditTag = { oldV, newV -> viewModel.renameTag(oldV, newV) },
            onAddCategory = { viewModel.addSharedCategory(it) },
            onEditCategory = { oldCat, newCat -> viewModel.renameSharedCategory(oldCat, newCat) },
            initialCategory = sharedCats.firstOrNull()
                ?: uiState.defaultSharedCategories.firstOrNull()
                ?: "General",
            showQuantityField = true,
            showNameField = (board?.hideItemName == false),
            onAddMoreClick = {
                pickForSharedBoard = true
                showSmartPhotoSourceDialog = true
            },
            onRemovePhoto = { id ->
                draftMultiSharedPhotos = draftMultiSharedPhotos.filterNot { it.id == id }
            },
            onUpdatePhoto = { id, updatedBase64 ->
                draftMultiSharedPhotos = draftMultiSharedPhotos.map {
                    if (it.id == id) it.copy(base64 = updatedBase64) else it
                }
            },
            onSaveMetadataWithMode = { meta, saveAsSingleEntry ->
                viewModel.saveMultipleSharedPhotos(
                    photosBase64 = draftMultiSharedPhotos.map { it.base64 },
                    baseTitle = meta.name,
                    sharedName = meta.sharedName,
                    quantity = meta.quantity,
                    category = meta.category,
                    notes = meta.notes,
                    photoTitles = draftMultiSharedPhotos.map { it.displayName },
                    partyName = meta.partyName,
                    price = meta.price,
                    purchase = meta.purchase,
                    tags = meta.tags,
                    piecesLeft = meta.piecesLeft,
                    piecesLeftDate = meta.piecesLeftDate,
                    piecesLeftHistory = meta.piecesLeftHistory,
                    saveAsSingleEntry = saveAsSingleEntry
                )
                draftMultiSharedPhotos = emptyList()
            },
            onDismiss = { draftMultiSharedPhotos = emptyList() }
        )
    }

    if (showSmartPhotoSourceDialog) {
        SmartPhotoSourceDialog(
            title = if (pickForSharedBoard) "Add Shared Photo Note(s)" else "Add Photo Note(s)",
            savedAreaPhotos = uiState.photos,
            uploadedLibraryPhotos = uploadedLibraryEntries,
            isLoadingLibrary = uiState.isLoadingLibrary,
            folderRefreshKey = albumRefreshKey,
            sortOrder = uiState.photoPickerSortOrder,
            onSortOrderChange = { viewModel.setPhotoPickerSortOrder(it) },
            onOpenFileSearchPicker = {
                showSmartPhotoSourceDialog = false
                checklistFileSearchPicker.launch(arrayOf("image/*"))
            },
            onOpenGalleryPicker = {
                showSmartPhotoSourceDialog = false
                checklistPhotoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onOpenNativeGalleryApp = { galleryApp ->
                showSmartPhotoSourceDialog = false
                NativeGalleryPicker.launchNativeGalleryPicker(
                    launcher = checklistNativeGalleryPicker,
                    app = galleryApp,
                    allowMultiple = true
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
                appendingToPersonalPreviewItem = null
                appendingToSharedPreviewItem = null
                showSmartPhotoSourceDialog = false
            }
        )
    }

    if (showPhotoLibraryDialog) {
        LaunchedEffect(Unit) {
            viewModel.loadAllBoardsForPhotoLibrary(force = false)
            viewModel.loadAllBillArticles(force = false)
        }
        val defaultTargetKey = if (effectiveSubTab == 1 && uiState.activeSharedCode != null) {
            uiState.activeSharedCode!!
        } else {
            UploadedPhotoLibrary.TARGET_PERSONAL_STOCK
        }
        val photoCategories = remember(
            uiState.photos,
            uiState.customPhotoCategories,
            uiState.hiddenPhotoCategories,
            uiState.photoCategorySortOption
        ) {
            viewModel.distinctPhotoCategories(uiState)
        }
        UploadedPhotoLibraryDialog(
            entries = uploadedLibraryEntries,
            sharedBoards = uiState.sharedChecklists,
            personalCategories = sortedCategories,
            photoCategories = photoCategories,
            defaultTargetBoardKey = defaultTargetKey,
            defaultSharedCategories = uiState.defaultSharedCategories,
            isLoadingLibrary = uiState.isLoadingLibrary,
            sortOrder = uiState.librarySortOrder,
            onSortOrderChange = { viewModel.setLibrarySortOrder(it) },
            onRefreshLibrary = { viewModel.refreshCloudData(includeLibrary = true) },
            onCopyPhotosToBoard = { picked, boardKey, overrideCategory, customNotes ->
                viewModel.copyLibraryPhotosToTarget(
                    entries = picked,
                    targetBoardKey = boardKey,
                    overrideCategory = overrideCategory,
                    customNotes = customNotes
                )
            },
            onDismiss = { showPhotoLibraryDialog = false }
        )
    }

    reorderPersonalCategoryTarget?.let { targetCategory ->
        val itemsForCategory = CategorySortHelper.sortChecklistItems(
            items = uiState.checklistItems.filter {
                !it.isDeleted && it.category.equals(targetCategory, ignoreCase = true)
            },
            sortOption = uiState.checklistItemSortOption
        )
        val entries = itemsForCategory.map { item ->
            val sub = listOfNotNull(
                item.price.takeIf { it.isNotBlank() }?.let { "Price: $it" },
                item.quantity.takeIf { it.isNotBlank() }?.let { "Qty: $it" },
                item.piecesLeft.takeIf { it.isNotBlank() }?.let { "Left: $it" },
                if (item.isChecked) "Marked" else null
            ).joinToString(" • ")
            ReorderableChecklistEntry(
                id = item.id,
                title = item.title,
                subtitle = sub,
                imageBase64 = item.imageBase64,
                price = item.price,
                orderIndex = item.orderIndex,
                createdAt = item.createdAt,
                isChecked = item.isChecked
            )
        }
        if (entries.isNotEmpty()) {
            val byId = itemsForCategory.associateBy { it.id }
            ReorderChecklistItemsDialog(
                categoryName = targetCategory,
                entries = entries,
                onSaveOrder = { orderedEntries ->
                    val reorderedItems = orderedEntries.mapNotNull { byId[it.id] }
                    viewModel.reorderPersonalCategoryItems(targetCategory, reorderedItems)
                    reorderPersonalCategoryTarget = null
                },
                onDismiss = { reorderPersonalCategoryTarget = null }
            )
        }
    }

    reorderSharedCategoryTarget?.let { targetCategory ->
        val hideNameOnBoard = uiState.activeSharedBoard?.hideItemName != false
        val itemsForCategory = CategorySortHelper.sortSharedChecklistItems(
            items = uiState.activeSharedItems.filter {
                it.category.equals(targetCategory, ignoreCase = true)
            },
            sortOption = uiState.sharedItemSortOption,
            hideItemName = hideNameOnBoard
        )
        val entries = itemsForCategory.map { item ->
            val sub = listOfNotNull(
                item.price.takeIf { it.isNotBlank() }?.let { "Price: $it" },
                item.quantity.takeIf { it.isNotBlank() }?.let { "Qty: $it" },
                item.piecesLeft.takeIf { it.isNotBlank() }?.let { "Left: $it" },
                if (item.isChecked) "Marked" else null
            ).joinToString(" • ")
            ReorderableChecklistEntry(
                id = item.id,
                title = item.displayTitle(hideNameOnBoard),
                subtitle = sub,
                imageBase64 = item.imageBase64,
                price = item.price,
                orderIndex = item.orderIndex,
                createdAt = item.createdAt,
                isChecked = item.isChecked
            )
        }
        if (entries.isNotEmpty()) {
            val byId = itemsForCategory.associateBy { it.id }
            ReorderChecklistItemsDialog(
                categoryName = targetCategory,
                entries = entries,
                onSaveOrder = { orderedEntries ->
                    val reorderedItems = orderedEntries.mapNotNull { byId[it.id] }
                    viewModel.reorderSharedCategoryItems(targetCategory, reorderedItems)
                    reorderSharedCategoryTarget = null
                },
                onDismiss = { reorderSharedCategoryTarget = null }
            )
        }
    }

    showBulkMoveCategoryForShared?.let { forShared ->
        val selectedIds = if (forShared) effectiveSharedSelectedIds.toList() else effectivePersonalSelectedIds.toList()
        val categories = if (forShared) viewModel.visibleSharedCategories() else sortedCategories
        val usedCheckedSelection = if (forShared) !isSharedMultiSelectMode else !isPersonalMultiSelectMode
        var chosenCategory by remember(forShared, categories) {
            mutableStateOf(categories.firstOrNull().orEmpty())
        }
        var newCategoryInput by remember(forShared) { mutableStateOf("") }
        var unmarkAfterMove by remember(forShared, usedCheckedSelection) { mutableStateOf(usedCheckedSelection) }

        if (selectedIds.isNotEmpty()) {
            val resolvedTarget = newCategoryInput.trim().ifEmpty { chosenCategory.trim() }
            AlertDialog(
                onDismissRequest = { showBulkMoveCategoryForShared = null },
                title = {
                    Text(
                        text = "Change Category (${selectedIds.size} photo${if (selectedIds.size == 1) "" else "s"})",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Pick an existing category or type a new one:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (categories.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                categories.forEach { cat ->
                                    val isChosen = newCategoryInput.isBlank() &&
                                        chosenCategory.equals(cat, ignoreCase = true)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isChosen) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                chosenCategory = cat
                                                newCategoryInput = ""
                                            }
                                            .testTag("bulk_move_target_$cat")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = cat,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isChosen) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isChosen) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isChosen) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = newCategoryInput,
                            onValueChange = { newCategoryInput = it },
                            label = { Text("Or create new category") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bulk_move_new_category_input")
                        )
                        if (usedCheckedSelection) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { unmarkAfterMove = !unmarkAfterMove }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = unmarkAfterMove,
                                    onCheckedChange = { unmarkAfterMove = it }
                                )
                                Text(
                                    text = "Unmark photos after moving",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (resolvedTarget.isNotEmpty()) {
                                if (forShared) {
                                    viewModel.moveSharedItemsCategory(
                                        itemIds = selectedIds,
                                        targetCategory = resolvedTarget,
                                        unmarkAfterMove = unmarkAfterMove
                                    )
                                    isSharedMultiSelectMode = false
                                    multiSelectedSharedIds = emptySet()
                                } else {
                                    viewModel.moveChecklistItemsCategory(
                                        itemIds = selectedIds,
                                        targetCategory = resolvedTarget,
                                        unmarkAfterMove = unmarkAfterMove
                                    )
                                    isPersonalMultiSelectMode = false
                                    multiSelectedPersonalIds = emptySet()
                                }
                                showBulkMoveCategoryForShared = null
                            }
                        },
                        enabled = resolvedTarget.isNotEmpty(),
                        modifier = Modifier.testTag("confirm_bulk_move_category_button")
                    ) {
                        Text("Move (${selectedIds.size})")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showBulkMoveCategoryForShared = null }) {
                        Text("Cancel")
                    }
                }
            )
        } else {
            showBulkMoveCategoryForShared = null
        }
    }

    moveSharedItemsBoardTarget?.let { itemsToMove ->
        val sourceCode = uiState.activeSharedCode?.trim()?.uppercase().orEmpty()
        LaunchedEffect(sourceCode) {
            viewModel.loadAllBoardsForPhotoLibrary(force = false)
        }
        val otherBoards = remember(uiState.sharedChecklists, sourceCode, uiState.sharedBoardSortOption) {
            viewModel.sortedSharedBoards(
                uiState.sharedChecklists.filterNot { it.shareCode.equals(sourceCode, ignoreCase = true) },
                uiState.sharedBoardSortOption
            )
        }
        var selectedTargetCode by remember(otherBoards, sourceCode) {
            mutableStateOf(otherBoards.firstOrNull()?.shareCode.orEmpty())
        }
        var newBoardNameInput by remember(sourceCode, itemsToMove.size) { mutableStateOf("") }
        var targetCategoryOverride by remember(sourceCode, itemsToMove.size) { mutableStateOf("") }
        var unmarkAfterBoardMove by remember(sourceCode, moveSharedItemsUsedCheckedSelection) {
            mutableStateOf(moveSharedItemsUsedCheckedSelection)
        }

        val selectedDestBoard = otherBoards.firstOrNull {
            it.shareCode.equals(selectedTargetCode, ignoreCase = true)
        }
        val destCategories = remember(selectedDestBoard, uiState.sharedBoardItemsCache, newBoardNameInput) {
            if (newBoardNameInput.isNotBlank()) {
                uiState.defaultSharedCategories
            } else if (selectedDestBoard != null) {
                val itemCats = uiState.sharedBoardItemsCache[selectedDestBoard.shareCode]
                    .orEmpty()
                    .map { it.category }
                (selectedDestBoard.categories + itemCats)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                    .sortedBy { it.lowercase() }
            } else {
                emptyList()
            }
        }
        val canConfirmMove = newBoardNameInput.trim().isNotEmpty() || selectedTargetCode.isNotBlank()

        if (itemsToMove.isNotEmpty()) {
            AlertDialog(
                onDismissRequest = { moveSharedItemsBoardTarget = null },
                title = {
                    Text(
                        text = "Move to Live Board (${itemsToMove.size} photo${if (itemsToMove.size == 1) "" else "s"})",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (otherBoards.isNotEmpty()) {
                            Text(
                                text = "Choose destination Live Board:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                otherBoards.forEach { board ->
                                    val isChosen = newBoardNameInput.isBlank() &&
                                        selectedTargetCode.equals(board.shareCode, ignoreCase = true)
                                    val boardItemCount = uiState.sharedBoardItemsCache[board.shareCode]?.size
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isChosen) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                selectedTargetCode = board.shareCode
                                                newBoardNameInput = ""
                                            }
                                            .testTag("move_board_target_${board.shareCode}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = board.title.ifBlank { board.shareCode },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isChosen) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = if (isChosen) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = buildString {
                                                        append(board.shareCode)
                                                        if (boardItemCount != null) {
                                                            append(" • $boardItemCount item")
                                                            if (boardItemCount != 1) append("s")
                                                        }
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isChosen) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                            }
                                            if (isChosen) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "You do not have another Live Board yet. Enter a name below to create a new Live Board and move the selected item(s) there.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedTextField(
                            value = newBoardNameInput,
                            onValueChange = { newBoardNameInput = it },
                            label = {
                                Text(
                                    if (otherBoards.isNotEmpty()) "Or create new Live Board"
                                    else "New Live Board name"
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("move_board_new_board_input")
                        )

                        OutlinedTextField(
                            value = targetCategoryOverride,
                            onValueChange = { targetCategoryOverride = it },
                            label = { Text("Category on destination board (optional)") },
                            placeholder = { Text("Leave blank to keep current category") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("move_board_category_override_input")
                        )

                        if (destCategories.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = targetCategoryOverride.isBlank(),
                                    onClick = { targetCategoryOverride = "" },
                                    label = { Text("Keep current") }
                                )
                                destCategories.forEach { cat ->
                                    FilterChip(
                                        selected = targetCategoryOverride.equals(cat, ignoreCase = true),
                                        onClick = { targetCategoryOverride = cat },
                                        label = { Text(cat) }
                                    )
                                }
                            }
                        }

                        if (moveSharedItemsUsedCheckedSelection) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { unmarkAfterBoardMove = !unmarkAfterBoardMove }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = unmarkAfterBoardMove,
                                    onCheckedChange = { unmarkAfterBoardMove = it }
                                )
                                Text(
                                    text = "Unmark photos after moving",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val ids = itemsToMove.map { it.id }
                            val catOverride = targetCategoryOverride.trim().ifBlank { null }
                            val cleanNewBoard = newBoardNameInput.trim()
                            if (cleanNewBoard.isNotEmpty()) {
                                viewModel.createSharedBoardAndMoveItems(
                                    newBoardTitle = cleanNewBoard,
                                    itemIds = ids,
                                    targetCategory = catOverride,
                                    unmarkAfterMove = unmarkAfterBoardMove
                                )
                            } else if (selectedTargetCode.isNotBlank()) {
                                viewModel.moveSharedItemsToBoard(
                                    itemIds = ids,
                                    targetBoardCode = selectedTargetCode,
                                    targetCategory = catOverride,
                                    unmarkAfterMove = unmarkAfterBoardMove
                                )
                            }
                            isSharedMultiSelectMode = false
                            multiSelectedSharedIds = emptySet()
                            moveSharedItemsBoardTarget = null
                        },
                        enabled = canConfirmMove,
                        modifier = Modifier.testTag("confirm_move_to_board_button")
                    ) {
                        Text("Move (${itemsToMove.size})")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { moveSharedItemsBoardTarget = null }) {
                        Text("Cancel")
                    }
                }
            )
        } else {
            moveSharedItemsBoardTarget = null
        }
    }

    unmarkCategoryConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { unmarkCategoryConfirmTarget = null },
            title = { Text("Unmark All in ${target.category}?") },
            text = {
                Text("Unmark all ${target.itemIds.size} marked item(s) in \"${target.category}\" at once?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (target.isShared) {
                            viewModel.unmarkAllInSharedCategory(target.category, target.itemIds)
                        } else {
                            viewModel.unmarkAllInChecklistCategory(target.category, target.itemIds)
                        }
                        unmarkCategoryConfirmTarget = null
                    },
                    modifier = Modifier.testTag("confirm_unmark_all_category_button")
                ) {
                    Text("Unmark All (${target.itemIds.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { unmarkCategoryConfirmTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (movePersonalToPhotosTarget.isNotEmpty()) {
        val itemsToMove = movePersonalToPhotosTarget
        val photoAlbums = remember(
            uiState.photos,
            uiState.customPhotoCategories,
            uiState.hiddenPhotoCategories,
            uiState.photoCategorySortOption
        ) {
            viewModel.distinctPhotoCategories(uiState)
        }
        MoveToNamedGroupDialog(
            title = "Move to Photos Album",
            subtitle = if (itemsToMove.size == 1) {
                "Move \"${itemsToMove.first().title}\" to an existing Photos album or create a new one:"
            } else {
                "Move ${itemsToMove.size} checklist photo(s) to an existing Photos album or create a new one:"
            },
            existingGroups = photoAlbums,
            newGroupPlaceholder = "Or create new album (e.g. Bridal Sarees)",
            confirmButtonLabel = "Move (${itemsToMove.size})",
            onConfirm = { targetAlbum ->
                viewModel.moveChecklistPhotosToPhotosAlbum(
                    itemIds = itemsToMove.map { it.id },
                    targetAlbum = targetAlbum
                )
                isPersonalMultiSelectMode = false
                multiSelectedPersonalIds = emptySet()
                movePersonalToPhotosTarget = emptyList()
            },
            onDismiss = { movePersonalToPhotosTarget = emptyList() }
        )
    }
}

private data class UnmarkCategoryConfirmation(
    val category: String,
    val itemIds: List<String>,
    val isShared: Boolean
)

@Composable
private fun CategoryUnmarkAllStrip(
    markedCount: Int,
    categoryName: String,
    testTag: String,
    onUnmarkAll: () -> Unit
) {
    Spacer(Modifier.height(6.dp))
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$markedCount marked in $categoryName",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onUnmarkAll,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .height(34.dp)
                    .testTag(testTag)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RemoveDone,
                    contentDescription = "Unmark all in $categoryName",
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Unmark All ($markedCount)",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1
                )
            }
        }
    }
}
