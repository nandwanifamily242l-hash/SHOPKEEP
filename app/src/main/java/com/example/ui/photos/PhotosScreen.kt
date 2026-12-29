package com.example.ui.photos

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.CropRotate
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AreaPhoto
import com.example.data.model.CategorySortHelper
import com.example.data.model.ChecklistSortOption
import com.example.data.model.finalizePiecesLeftHistory
import com.example.data.model.latestPiecesSnapshot
import com.example.data.model.resolvePiecesLeftHistory
import com.example.sync.AlbumAutoSyncManager
import com.example.sync.FolderInspectionInfo
import com.example.ui.ai.ShopAiAssistantDialog
import com.example.ui.checklist.ChecklistPhotoNotePreviewDialog
import com.example.ui.checklist.DraftMultiPhoto
import com.example.ui.checklist.EditableCategoryEntry
import com.example.ui.checklist.ImageFooterDetails
import com.example.ui.checklist.ImageMetadataDraft
import com.example.ui.checklist.ImageMetadataFormFields
import com.example.ui.checklist.ManageCategoriesDialog
import com.example.ui.checklist.MoveToNamedGroupDialog
import com.example.ui.checklist.MultiPhotoUploadDialog
import com.example.ui.checklist.ProductPhotosEditorSection
import com.example.ui.checklist.SmartPhotoSourceDialog
import com.example.ui.checklist.UploadedPhotoLibraryBrowser
import com.example.ui.components.DeviceAlbumBrowser
import com.example.ui.components.ImageEditorDialog
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material3.CircularProgressIndicator
import com.example.data.remote.ImageKitService
import com.example.ui.components.ImageKitMigrationDialog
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
import java.util.UUID

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotosScreen(
    uiState: ShopKeepUiState,
    viewModel: TaskViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedCategoryFilter by remember { mutableStateOf("All") }
    var showUploadedLibraryMode by remember { mutableStateOf(false) }
    var pendingEditorBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var editorPhotoIndex by remember { mutableIntStateOf(0) }
    var pendingSinglePhotoTitle by remember { mutableStateOf("") }
    var pendingSingleSourceUri by remember { mutableStateOf("") }
    var pendingSingleSourceName by remember { mutableStateOf("") }
    var pendingSingleSourceFileHash by remember { mutableStateOf("") }
    var pendingSingleSourceSize by remember { mutableStateOf(0L) }
    var pendingSingleSourceModified by remember { mutableStateOf(0L) }
    var editingExistingPhoto by remember { mutableStateOf<AreaPhoto?>(null) }
    var editingPhotoDraft by remember { mutableStateOf<ImageMetadataDraft?>(null) }
    var previewingAreaPhotoId by remember { mutableStateOf<String?>(null) }
    var appendingToAreaPhoto by remember { mutableStateOf<AreaPhoto?>(null) }
    var showMetadataDialog by remember { mutableStateOf(false) }
    var draftPhotosList by remember { mutableStateOf<List<String>>(emptyList()) }
    var draftMultiPhotos by remember { mutableStateOf<List<DraftMultiPhoto>>(emptyList()) }
    var isPreparingPhotos by remember { mutableStateOf(false) }
    var showSmartPhotoSourceDialog by remember { mutableStateOf(false) }
    var albumRefreshKey by remember { mutableIntStateOf(0) }
    var aiPhotoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showManagePhotoCategoriesDialog by remember { mutableStateOf(false) }
    val photoCategorySortOption = uiState.photoCategorySortOption
    var showPhotoCategorySortMenu by remember { mutableStateOf(false) }
    var showAlbumAutoSyncDialog by remember { mutableStateOf(false) }
    var pendingConfigureAlbumFolder by remember { mutableStateOf<FolderInspectionInfo?>(null) }
    var unconfiguredPersistedFolders by remember { mutableStateOf<List<FolderInspectionInfo>>(emptyList()) }
    var isMultiSelectMode by remember { mutableStateOf(false) }
    var selectedPhotoIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var movePhotosToChecklistTarget by remember { mutableStateOf<List<AreaPhoto>>(emptyList()) }
    var movePhotosToAlbumTarget by remember { mutableStateOf<List<AreaPhoto>>(emptyList()) }
    var showImageKitDialog by remember { mutableStateOf(false) }

    val activeSelectedPhotoIds = remember(selectedPhotoIds, uiState.photos) {
        val liveIds = uiState.photos.mapTo(HashSet()) { it.id }
        selectedPhotoIds.filterTo(HashSet()) { it in liveIds }
    }

    val needLibraryEntries = showUploadedLibraryMode || showSmartPhotoSourceDialog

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

    val uniqueLibraryCount by produceState(
        initialValue = uiState.photos.size,
        uiState.photos,
        uiState.checklistItems,
        uiState.sharedChecklists,
        uiState.sharedBoardItemsCache,
        uiState.activeSharedCode,
        uiState.activeSharedItems,
        uiState.bills,
        uiState.billArticlesByBillId
    ) {
        value = withContext(Dispatchers.Default) {
            UploadedPhotoLibrary.countUniquePhotos(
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

    fun appendPhotosToAreaPhoto(target: AreaPhoto, newBase64s: List<String>) {
        val cleanNew = newBase64s.filter { it.isNotBlank() }
        if (cleanNew.isEmpty()) return
        val merged = target.allImagesBase64() + cleanNew
        val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(merged)
        viewModel.savePhoto(
            id = target.id,
            title = target.title,
            category = target.category,
            notes = target.notes,
            imageUri = target.imageUri,
            imageBase64 = primaryImg,
            mediaType = target.mediaType,
            partyName = target.partyName,
            price = target.price,
            purchase = target.purchase,
            tags = target.tags,
            piecesLeft = target.piecesLeft,
            piecesLeftDate = target.piecesLeftDate,
            piecesLeftHistory = target.piecesLeftHistory,
            extraImagesBase64 = extraImgs
        )
    }

    fun handleAreaPhotoUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val appendTarget = appendingToAreaPhoto
        if (appendTarget != null) {
            appendingToAreaPhoto = null
            scope.launch {
                isPreparingPhotos = true
                val encodedList = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        val bmp = ImageUtils.decodeBitmapFromUri(context, uri, maxDimension = 1024)
                        bmp?.let { ImageUtils.encodeToBase64(it, maxWidth = 760, quality = 70, maxRawBytes = 150_000).takeIf(String::isNotBlank) }
                    }
                }
                isPreparingPhotos = false
                if (encodedList.isNotEmpty()) {
                    appendPhotosToAreaPhoto(appendTarget, encodedList)
                }
            }
            return
        }
        if (showMetadataDialog) {
            scope.launch {
                isPreparingPhotos = true
                val encodedList = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        val bmp = ImageUtils.decodeBitmapFromUri(context, uri, maxDimension = 1024)
                        bmp?.let { ImageUtils.encodeToBase64(it, maxWidth = 760, quality = 70, maxRawBytes = 150_000).takeIf(String::isNotBlank) }
                    }
                }
                isPreparingPhotos = false
                if (encodedList.isNotEmpty()) {
                    draftPhotosList = draftPhotosList + encodedList
                }
            }
            return
        }
        if (uris.size == 1 && draftMultiPhotos.isEmpty()) {
            val uri = uris.first()
            scope.launch {
                isPreparingPhotos = true
                val prepared = withContext(Dispatchers.IO) {
                    val bmp = ImageUtils.decodeBitmapFromUri(context, uri) ?: return@withContext null
                    val name = DeviceAlbumBrowser.queryDisplayName(context, uri)
                    val fileHash = ImageUtils.sha256FromUri(context, uri)
                    val (sizeBytes, modified) = ImageUtils.queryUriSizeAndModified(context, uri)
                    Triple(bmp, name, Triple(fileHash, sizeBytes, modified))
                }
                isPreparingPhotos = false
                if (prepared != null) {
                    val (bmp, name, meta) = prepared
                    editingExistingPhoto = null
                    editingPhotoDraft = null
                    editorPhotoIndex = 0
                    draftPhotosList = emptyList()
                    pendingSinglePhotoTitle = name
                    pendingSingleSourceUri = uri.toString()
                    pendingSingleSourceName = name
                    pendingSingleSourceFileHash = meta.first
                    pendingSingleSourceSize = meta.second
                    pendingSingleSourceModified = meta.third
                    pendingEditorBitmap = bmp
                }
            }
        } else {
            scope.launch {
                isPreparingPhotos = true
                val decoded = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        val bmp = ImageUtils.decodeBitmapFromUri(context, uri, maxDimension = 1024)
                        bmp?.let {
                            val b64 = ImageUtils.encodeToBase64(it, maxWidth = 760, quality = 70, maxRawBytes = 150_000)
                            val cachedUri = ImageUtils.saveBitmapToCacheFile(context, it, "shopkeep_multi").toString()
                            val name = DeviceAlbumBrowser.queryDisplayName(context, uri)
                            val fileHash = ImageUtils.sha256FromUri(context, uri)
                            val (sizeBytes, modified) = ImageUtils.queryUriSizeAndModified(context, uri)
                            if (b64.isNotBlank()) {
                                DraftMultiPhoto(
                                    id = UUID.randomUUID().toString(),
                                    base64 = b64,
                                    cacheUri = cachedUri,
                                    displayName = name,
                                    sourceUri = uri.toString(),
                                    sourceFileHash = fileHash,
                                    sizeBytes = sizeBytes,
                                    lastModified = modified
                                )
                            } else {
                                null
                            }
                        }
                    }
                }
                isPreparingPhotos = false
                if (decoded.isNotEmpty()) {
                    draftMultiPhotos = draftMultiPhotos + decoded
                }
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris -> handleAreaPhotoUris(uris) }

    val fileSearchPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> handleAreaPhotoUris(uris) }

    val nativeGalleryPicker = rememberNativeGalleryPickerLauncher(
        maxSelection = 20
    ) { uris -> handleAreaPhotoUris(uris) }

    val linkAlbumFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            DeviceAlbumBrowser.savePersistedTreeUri(context, treeUri)
            albumRefreshKey += 1
        }
    }

    val connectAutoSyncFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            scope.launch {
                isPreparingPhotos = true
                val info = AlbumAutoSyncManager.inspectFolder(context, treeUri)
                albumRefreshKey += 1
                isPreparingPhotos = false
                pendingConfigureAlbumFolder = info
            }
        }
    }

    fun openAlbumAutoSyncManager() {
        viewModel.refreshAlbumSyncRules()
        showAlbumAutoSyncDialog = true
        scope.launch {
            val configuredUris = AlbumAutoSyncManager.getRules(context).map { it.treeUri }.toSet()
            val persisted = DeviceAlbumBrowser.getPersistedTreeUris(context)
                .filterNot { it.toString() in configuredUris }
            unconfiguredPersistedFolders = persisted
                .map { uri -> AlbumAutoSyncManager.inspectFolder(context, uri) }
                .sortedWith { a, b -> CategorySortHelper.compareNaturally(a.albumName, b.albumName) }
        }
    }

    val availableCategories = remember(
        uiState.photos,
        uiState.customPhotoCategories,
        uiState.hiddenPhotoCategories,
        photoCategorySortOption
    ) {
        viewModel.distinctPhotoCategories(uiState)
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

    val filteredPhotos = remember(uiState.photos, selectedCategoryFilter) {
        val matching = if (selectedCategoryFilter == "All") {
            uiState.photos
        } else {
            uiState.photos.filter { it.category.equals(selectedCategoryFilter, ignoreCase = true) }
        }
        matching.sortedWith(
            Comparator { a, b ->
                val cmp = CategorySortHelper.compareNaturally(a.title, b.title)
                if (cmp != 0) cmp else b.createdAt.compareTo(a.createdAt)
            }
        )
    }

    LaunchedEffect(uiState.sharedChecklists, uiState.bills) {
        viewModel.loadAllBoardsForPhotoLibrary(force = false)
        viewModel.loadAllBillArticles(uiState.bills, force = false)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (!showUploadedLibraryMode) {
                FloatingActionButton(
                    onClick = {
                        appendingToAreaPhoto = null
                        viewModel.loadAllBoardsForPhotoLibrary(force = false)
                        viewModel.loadAllBillArticles(force = false)
                        showSmartPhotoSourceDialog = true
                    },
                    modifier = Modifier.testTag("add_shop_photo_fab")
                ) {
                    Icon(Icons.Rounded.AddAPhoto, contentDescription = "Pick and edit shop photo")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isPreparingPhotos || uiState.isSyncingAlbums || uiState.isRefreshingCloud) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (!showUploadedLibraryMode) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (!showUploadedLibraryMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showUploadedLibraryMode = false }
                        .testTag("photos_mode_shop")
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Shop Photos (${uiState.photos.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (!showUploadedLibraryMode) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (!showUploadedLibraryMode) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (showUploadedLibraryMode) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (showUploadedLibraryMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            showUploadedLibraryMode = true
                            viewModel.loadAllBoardsForPhotoLibrary(force = false)
                        }
                        .testTag("photos_mode_library")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (showUploadedLibraryMode) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Uploaded Library ($uniqueLibraryCount)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (showUploadedLibraryMode) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (showUploadedLibraryMode) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val activeAutoSyncCount = uiState.albumSyncRules.count { it.autoSyncEnabled }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { openAlbumAutoSyncManager() }
                        .testTag("photos_album_autosync_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.CloudSync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (activeAutoSyncCount > 0) {
                                "Auto-Sync Albums ($activeAutoSyncCount active)"
                            } else {
                                "Connect Album Auto-Sync"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (activeAutoSyncCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (uiState.isSyncingAlbums) {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .height(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !uiState.isSyncingAlbums) {
                                viewModel.runAlbumAutoSync(silent = false)
                            }
                            .testTag("photos_album_sync_now_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = if (uiState.isSyncingAlbums) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (uiState.isSyncingAlbums) "Syncing..." else "Sync Now",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = if (uiState.isSyncingAlbums) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !uiState.isRefreshingCloud) {
                            viewModel.refreshCloudData(includeLibrary = true)
                        }
                        .testTag("photos_cloud_refresh_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Refresh cloud data",
                            tint = if (uiState.isRefreshingCloud) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (ImageKitService.isConfigured()) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showImageKitDialog = true }
                        .testTag("photos_imagekit_storage_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.CloudUpload,
                            contentDescription = "ImageKit photo storage and migration",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            if (!uiState.albumSyncError.isNullOrBlank() && !showUploadedLibraryMode) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("photos_album_sync_error_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Album sync paused: ${uiState.albumSyncError}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { viewModel.runAlbumAutoSync(silent = false) },
                            enabled = !uiState.isSyncingAlbums
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }

            if (showUploadedLibraryMode) {
                UploadedPhotoLibraryBrowser(
                    entries = uploadedLibraryEntries,
                    sharedBoards = uiState.sharedChecklists,
                    personalCategories = viewModel.visibleChecklistCategories(),
                    photoCategories = availableCategories,
                    defaultTargetBoardKey = uiState.activeSharedCode ?: UploadedPhotoLibrary.TARGET_PERSONAL_STOCK,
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
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val allSelected = selectedCategoryFilter == "All"
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (allSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (allSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .height(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedCategoryFilter = "All" }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "All (${uiState.photos.size})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (allSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (allSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
                availableCategories.forEach { cat ->
                    val isSelected = selectedCategoryFilter == cat
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedCategoryFilter = cat }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .height(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showManagePhotoCategoriesDialog = true }
                        .testTag("photos_edit_categories_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Edit categories",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 1.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedCategoryFilter == "All") "All Photo Categories" else selectedCategoryFilter,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        if (isMultiSelectMode) {
                            isMultiSelectMode = false
                            selectedPhotoIds = emptySet()
                        } else {
                            isMultiSelectMode = true
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("photos_multi_select_button")
                ) {
                    Icon(
                        Icons.Rounded.Checklist,
                        contentDescription = if (isMultiSelectMode) "Exit selection" else "Select photos",
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        if (isMultiSelectMode) "Done (${activeSelectedPhotoIds.size})" else "Select",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Box {
                    TextButton(
                        onClick = { showPhotoCategorySortMenu = true },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.height(30.dp).testTag("photos_sort_categories_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(photoCategorySortOption.label, style = MaterialTheme.typography.labelSmall)
                    }
                    DropdownMenu(
                        expanded = showPhotoCategorySortMenu,
                        onDismissRequest = { showPhotoCategorySortMenu = false }
                    ) {
                        listOf(
                            ChecklistSortOption.ALPHABETICAL_ASC to "A -> Z",
                            ChecklistSortOption.ALPHABETICAL_DESC to "Z -> A",
                            ChecklistSortOption.ITEM_COUNT_DESC to "Most Photos"
                        ).forEach { (option, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    viewModel.setPhotoCategorySortOption(option)
                                    showPhotoCategorySortMenu = false
                                }
                            )
                        }
                    }
                }
                TextButton(
                    onClick = { showManagePhotoCategoriesDialog = true },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(30.dp).testTag("rename_photo_category_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Edit", style = MaterialTheme.typography.labelSmall)
                }
            }

            if (isMultiSelectMode) {
                val selectedPhotos = filteredPhotos.filter { it.id in activeSelectedPhotoIds }
                    .ifEmpty { uiState.photos.filter { it.id in activeSelectedPhotoIds } }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("photos_multi_select_bar")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${activeSelectedPhotoIds.size} selected",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                val visibleIds = remember(filteredPhotos) { filteredPhotos.map { it.id }.toSet() }
                                val allVisibleSelected = visibleIds.isNotEmpty() && visibleIds.all { it in activeSelectedPhotoIds }
                                TextButton(
                                    onClick = {
                                        selectedPhotoIds = if (allVisibleSelected) {
                                            activeSelectedPhotoIds - visibleIds
                                        } else {
                                            activeSelectedPhotoIds + visibleIds
                                        }
                                    },
                                    modifier = Modifier.testTag("photos_select_all_button")
                                ) {
                                    Text(if (allVisibleSelected) "Clear" else "Select All", style = MaterialTheme.typography.labelSmall)
                                }
                                TextButton(
                                    onClick = {
                                        isMultiSelectMode = false
                                        selectedPhotoIds = emptySet()
                                    },
                                    modifier = Modifier.testTag("photos_done_selecting_button")
                                ) {
                                    Text("Done", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { movePhotosToChecklistTarget = selectedPhotos },
                                enabled = selectedPhotos.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("photos_bulk_move_to_checklist_button")
                            ) {
                                Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("To Checklist", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { movePhotosToAlbumTarget = selectedPhotos },
                                enabled = selectedPhotos.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("photos_bulk_move_album_button")
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Move Album", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (filteredPhotos.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Text("No shop photos in this category", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Tap the camera button to pick one or multiple shelf, display, or invoice photos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 108.dp),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 80.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize().testTag("photos_grid")
                ) {
                    items(filteredPhotos, key = { it.id }) { photo ->
                        val decodedBitmap by rememberSmartBitmap(
                            rawImage = photo.imageBase64,
                            maxDimension = 260,
                            isThumbnail = true
                        )
                        val totalPhotoCount = remember(photo.imageBase64, photo.extraImagesBase64) {
                            photo.allImagesBase64().size
                        }
                        val isPhotoSelected = photo.id in activeSelectedPhotoIds
                        Card(
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = if (isPhotoSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                val cardBitmap = decodedBitmap
                                if (cardBitmap != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(80.dp)
                                            .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                                    ) {
                                        Image(
                                            bitmap = cardBitmap.asImageBitmap(),
                                            contentDescription = photo.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .combinedClickable(
                                                    onClick = {
                                                        if (isMultiSelectMode) {
                                                            selectedPhotoIds = if (photo.id in activeSelectedPhotoIds) {
                                                                activeSelectedPhotoIds - photo.id
                                                            } else {
                                                                activeSelectedPhotoIds + photo.id
                                                            }
                                                        } else {
                                                            previewingAreaPhotoId = photo.id
                                                        }
                                                    },
                                                    onLongClick = {
                                                        isMultiSelectMode = true
                                                        selectedPhotoIds = activeSelectedPhotoIds + photo.id
                                                    }
                                                )
                                                .testTag("area_photo_image_${photo.id}")
                                        )
                                        if (isMultiSelectMode) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (isPhotoSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.5f),
                                                border = BorderStroke(1.5.dp, Color.White),
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(5.dp)
                                                    .size(22.dp)
                                                    .testTag("area_photo_select_badge_${photo.id}")
                                            ) {
                                                if (isPhotoSelected) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = "Selected",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (totalPhotoCount > 1) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color.Black.copy(alpha = 0.68f),
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(4.dp)
                                                    .testTag("area_photo_count_badge_${photo.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Collections,
                                                        contentDescription = "$totalPhotoCount photos",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                    Text(
                                                        text = "$totalPhotoCount",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                val openDetailsEditor: () -> Unit = {
                                    val resolvedHist = resolvePiecesLeftHistory(
                                        photo.piecesLeftHistory,
                                        photo.piecesLeft,
                                        photo.piecesLeftDate
                                    )
                                    val (snapPieces, snapDate) = latestPiecesSnapshot(
                                        resolvedHist,
                                        photo.piecesLeft,
                                        photo.piecesLeftDate
                                    )
                                    editingExistingPhoto = photo
                                    draftPhotosList = photo.allImagesBase64()
                                    editingPhotoDraft = ImageMetadataDraft(
                                        name = photo.title,
                                        sharedName = photo.sharedName,
                                        partyName = photo.partyName,
                                        price = photo.price,
                                        purchase = photo.purchase,
                                        category = photo.category,
                                        tags = photo.tags,
                                        notes = photo.notes,
                                        piecesLeft = snapPieces,
                                        piecesLeftDate = snapDate,
                                        piecesLeftHistory = resolvedHist
                                    )
                                    showMetadataDialog = true
                                }
                                ImageFooterDetails(
                                    title = photo.title,
                                    category = photo.category,
                                    partyName = photo.partyName,
                                    price = photo.price,
                                    purchase = photo.purchase,
                                    piecesLeft = photo.piecesLeft,
                                    piecesLeftDate = photo.piecesLeftDate,
                                    tags = photo.tags,
                                    notes = photo.notes,
                                    extraBadge = photo.sharedName.trim().takeIf { it.isNotEmpty() }?.let { "Shared: $it" }.orEmpty(),
                                    compact = true,
                                    footerTestTag = "area_photo_footer_${photo.id}",
                                    onBodyClick = {
                                        if (isMultiSelectMode) {
                                            selectedPhotoIds = if (photo.id in activeSelectedPhotoIds) {
                                                activeSelectedPhotoIds - photo.id
                                            } else {
                                                activeSelectedPhotoIds + photo.id
                                            }
                                        } else {
                                            openDetailsEditor()
                                        }
                                    },
                                    trailingActions = {
                                        IconButton(
                                            onClick = {
                                                appendingToAreaPhoto = photo
                                                viewModel.loadAllBoardsForPhotoLibrary(force = false)
                                                showSmartPhotoSourceDialog = true
                                            },
                                            modifier = Modifier.size(30.dp).testTag("add_more_photo_${photo.id}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.AddAPhoto,
                                                contentDescription = "Add more photos",
                                                modifier = Modifier.size(15.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            onClick = openDetailsEditor,
                                            modifier = Modifier.size(34.dp).testTag("edit_photo_metadata_${photo.id}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.Edit,
                                                contentDescription = "Edit photo details",
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (decodedBitmap != null) {
                                            IconButton(
                                                onClick = {
                                                    openDetailsEditor()
                                                    showMetadataDialog = false
                                                    editorPhotoIndex = 0
                                                    scope.launch {
                                                        pendingEditorBitmap = resolveBitmapSuspend(context, photo.imageBase64) ?: decodedBitmap
                                                    }
                                                },
                                                modifier = Modifier.size(30.dp).testTag("edit_photo_${photo.id}")
                                            ) {
                                                Icon(
                                                    Icons.Rounded.CropRotate,
                                                    contentDescription = "Crop and edit photo",
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        aiPhotoBitmap = resolveBitmapSuspend(context, photo.imageBase64) ?: decodedBitmap
                                                    }
                                                },
                                                modifier = Modifier.size(30.dp).testTag("ai_scan_photo_${photo.id}")
                                            ) {
                                                Icon(
                                                    Icons.Rounded.AutoAwesome,
                                                    contentDescription = "Scan photo with AI",
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { movePhotosToChecklistTarget = listOf(photo) },
                                            modifier = Modifier.testTag("move_photo_to_checklist_${photo.id}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.SwapHoriz,
                                                contentDescription = "Move to Checklist category",
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.deletePhoto(photo.id) },
                                            modifier = Modifier.size(30.dp).testTag("delete_photo_${photo.id}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Delete photo",
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }

    previewingAreaPhotoId?.let { previewId ->
        val photo = uiState.photos.firstOrNull { it.id == previewId }
        if (photo == null) {
            previewingAreaPhotoId = null
        } else {
            val previewBmp by rememberSmartBitmap(
                rawImage = photo.imageBase64,
                maxDimension = 0,
                isThumbnail = false
            )
            val resolvedPreviewBmp = previewBmp
            if (resolvedPreviewBmp != null) {
                ChecklistPhotoNotePreviewDialog(
                    title = photo.title,
                    quantity = "",
                    notes = photo.notes,
                    isSelected = false,
                    bitmap = resolvedPreviewBmp,
                    extraImagesBase64 = photo.extraImagesBase64,
                    onToggleSelect = {},
                    onOpenEditor = {
                        val resolvedHist = resolvePiecesLeftHistory(
                            photo.piecesLeftHistory,
                            photo.piecesLeft,
                            photo.piecesLeftDate
                        )
                        val (snapPieces, snapDate) = latestPiecesSnapshot(
                            resolvedHist,
                            photo.piecesLeft,
                            photo.piecesLeftDate
                        )
                        editingExistingPhoto = photo
                        draftPhotosList = photo.allImagesBase64()
                        editingPhotoDraft = ImageMetadataDraft(
                            name = photo.title,
                            sharedName = photo.sharedName,
                            partyName = photo.partyName,
                            price = photo.price,
                            purchase = photo.purchase,
                            category = photo.category,
                            tags = photo.tags,
                            notes = photo.notes,
                            piecesLeft = snapPieces,
                            piecesLeftDate = snapDate,
                            piecesLeftHistory = resolvedHist
                        )
                        editorPhotoIndex = 0
                        pendingEditorBitmap = previewBmp
                        previewingAreaPhotoId = null
                    },
                    onOpenEditorAtIndex = { idx, bmp ->
                        val resolvedHist = resolvePiecesLeftHistory(
                            photo.piecesLeftHistory,
                            photo.piecesLeft,
                            photo.piecesLeftDate
                        )
                        val (snapPieces, snapDate) = latestPiecesSnapshot(
                            resolvedHist,
                            photo.piecesLeft,
                            photo.piecesLeftDate
                        )
                        editingExistingPhoto = photo
                        draftPhotosList = photo.allImagesBase64()
                        editingPhotoDraft = ImageMetadataDraft(
                            name = photo.title,
                            sharedName = photo.sharedName,
                            partyName = photo.partyName,
                            price = photo.price,
                            purchase = photo.purchase,
                            category = photo.category,
                            tags = photo.tags,
                            notes = photo.notes,
                            piecesLeft = snapPieces,
                            piecesLeftDate = snapDate,
                            piecesLeftHistory = resolvedHist
                        )
                        editorPhotoIndex = idx
                        pendingEditorBitmap = bmp
                        previewingAreaPhotoId = null
                    },
                    onEditDetails = {
                        val resolvedHist = resolvePiecesLeftHistory(
                            photo.piecesLeftHistory,
                            photo.piecesLeft,
                            photo.piecesLeftDate
                        )
                        val (snapPieces, snapDate) = latestPiecesSnapshot(
                            resolvedHist,
                            photo.piecesLeft,
                            photo.piecesLeftDate
                        )
                        editingExistingPhoto = photo
                        draftPhotosList = photo.allImagesBase64()
                        editingPhotoDraft = ImageMetadataDraft(
                            name = photo.title,
                            sharedName = photo.sharedName,
                            partyName = photo.partyName,
                            price = photo.price,
                            purchase = photo.purchase,
                            category = photo.category,
                            tags = photo.tags,
                            notes = photo.notes,
                            piecesLeft = snapPieces,
                            piecesLeftDate = snapDate,
                            piecesLeftHistory = resolvedHist
                        )
                        showMetadataDialog = true
                        previewingAreaPhotoId = null
                    },
                    onAddMorePhotos = {
                        appendingToAreaPhoto = photo
                        viewModel.loadAllBoardsForPhotoLibrary(force = false)
                        showSmartPhotoSourceDialog = true
                    },
                    showSelectionToggle = false,
                    onDismiss = { previewingAreaPhotoId = null },
                    partyName = photo.partyName,
                    price = photo.price,
                    purchase = photo.purchase,
                    category = photo.category,
                    tags = photo.tags,
                    piecesLeft = photo.piecesLeft,
                    piecesLeftDate = photo.piecesLeftDate,
                    piecesLeftHistory = resolvePiecesLeftHistory(
                        photo.piecesLeftHistory,
                        photo.piecesLeft,
                        photo.piecesLeftDate
                    ),
                    onPiecesLeftHistoryChange = { updatedHistory ->
                        val (snapPieces, snapDate) = latestPiecesSnapshot(updatedHistory)
                        viewModel.savePhoto(
                            id = photo.id,
                            title = photo.title,
                            category = photo.category,
                            notes = photo.notes,
                            imageUri = photo.imageUri,
                            imageBase64 = photo.imageBase64,
                            mediaType = photo.mediaType,
                            partyName = photo.partyName,
                            price = photo.price,
                            purchase = photo.purchase,
                            tags = photo.tags,
                            piecesLeft = snapPieces,
                            piecesLeftDate = snapDate,
                            piecesLeftHistory = updatedHistory,
                            extraImagesBase64 = photo.extraImagesBase64
                        )
                    },
                    onMoveToBoard = {
                        previewingAreaPhotoId = null
                        movePhotosToChecklistTarget = listOf(photo)
                    },
                    moveToBoardLabel = "Move to Checklist Category",
                    sharedName = photo.sharedName
                )
            } else if (ImageKitService.isImageUrl(photo.imageBase64)) {
                AlertDialog(
                    onDismissRequest = { previewingAreaPhotoId = null },
                    title = { Text(photo.title.ifBlank { "Shop Photo" }) },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Text("Loading photo from ImageKit...")
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { previewingAreaPhotoId = null }) { Text("Close") }
                    }
                )
            } else {
                previewingAreaPhotoId = null
            }
        }
    }

    pendingEditorBitmap?.let { bmp ->
        ImageEditorDialog(
            sourceBitmap = bmp,
            onDismiss = { pendingEditorBitmap = null },
            onApply = { edited ->
                pendingEditorBitmap = null
                val encoded = ImageUtils.encodeToBase64(edited, maxWidth = 760, quality = 70, maxRawBytes = 150_000)
                if (encoded.isNotBlank()) {
                    if (draftPhotosList.isNotEmpty() && editorPhotoIndex in draftPhotosList.indices) {
                        val mutable = draftPhotosList.toMutableList()
                        mutable[editorPhotoIndex] = encoded
                        draftPhotosList = mutable
                    } else {
                        draftPhotosList = listOf(encoded)
                    }
                }
                showMetadataDialog = true
            }
        )
    }

    if (showMetadataDialog && (draftPhotosList.isNotEmpty() || editingExistingPhoto != null)) {
        val existing = editingExistingPhoto
        val fallbackCategory = existing?.category
            ?: if (selectedCategoryFilter != "All") {
                selectedCategoryFilter
            } else {
                availableCategories.firstOrNull() ?: "Display Shelves"
            }
        val activeDraft = editingPhotoDraft ?: ImageMetadataDraft(
            name = existing?.title ?: pendingSinglePhotoTitle,
            sharedName = existing?.sharedName ?: "",
            partyName = existing?.partyName ?: "",
            price = existing?.price ?: "",
            purchase = existing?.purchase ?: "",
            category = fallbackCategory,
            tags = existing?.tags ?: "",
            notes = existing?.notes ?: "",
            piecesLeft = existing?.piecesLeft ?: "",
            piecesLeftDate = existing?.piecesLeftDate ?: "",
            piecesLeftHistory = resolvePiecesLeftHistory(
                existing?.piecesLeftHistory.orEmpty(),
                existing?.piecesLeft.orEmpty(),
                existing?.piecesLeftDate.orEmpty()
            )
        ).also { editingPhotoDraft = it }

        AlertDialog(
            onDismissRequest = {
                showMetadataDialog = false
                editingExistingPhoto = null
                editingPhotoDraft = null
                draftPhotosList = emptyList()
                pendingSingleSourceUri = ""
                pendingSingleSourceName = ""
                pendingSingleSourceFileHash = ""
                pendingSingleSourceSize = 0L
                pendingSingleSourceModified = 0L
            },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .widthIn(max = 540.dp),
            title = { Text(if (existing == null) "Save Edited Photo" else "Update Shop Photo") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .imePadding()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProductPhotosEditorSection(
                        photosBase64 = draftPhotosList,
                        onCropPhotoAt = { idx, bmp ->
                            editorPhotoIndex = idx
                            pendingEditorBitmap = bmp
                            showMetadataDialog = false
                        },
                        onRemovePhotoAt = { idx ->
                            if (idx in draftPhotosList.indices) {
                                draftPhotosList = draftPhotosList.toMutableList().also { it.removeAt(idx) }
                            }
                        },
                        onAddMorePhotosClick = {
                            appendingToAreaPhoto = null
                            viewModel.loadAllBoardsForPhotoLibrary(force = false)
                            showSmartPhotoSourceDialog = true
                        },
                        cropButtonTag = "photo_dialog_crop_button",
                        addMoreButtonTag = "photo_dialog_add_more_photos_button",
                        removeButtonTag = "photo_dialog_remove_photo_button"
                    )
                    ImageMetadataFormFields(
                        name = activeDraft.name,
                        onNameChange = { updated ->
                            editingPhotoDraft = (editingPhotoDraft ?: activeDraft).copy(name = updated)
                        },
                        sharedName = activeDraft.sharedName,
                        onSharedNameChange = { updated ->
                            editingPhotoDraft = (editingPhotoDraft ?: activeDraft).copy(sharedName = updated)
                        },
                        partyName = activeDraft.partyName,
                        onPartyNameChange = { updated ->
                            editingPhotoDraft = (editingPhotoDraft ?: activeDraft).copy(partyName = updated)
                        },
                        price = activeDraft.price,
                        onPriceChange = { updated ->
                            editingPhotoDraft = (editingPhotoDraft ?: activeDraft).copy(price = updated)
                        },
                        purchase = activeDraft.purchase,
                        onPurchaseChange = { updated ->
                            editingPhotoDraft = (editingPhotoDraft ?: activeDraft).copy(purchase = updated)
                        },
                        category = activeDraft.category,
                        onCategoryChange = { updated ->
                            editingPhotoDraft = (editingPhotoDraft ?: activeDraft).copy(category = updated)
                        },
                        tags = activeDraft.tags,
                        onTagsChange = { updated ->
                            editingPhotoDraft = (editingPhotoDraft ?: activeDraft).copy(tags = updated)
                        },
                        notes = activeDraft.notes,
                        onNotesChange = { updated ->
                            editingPhotoDraft = (editingPhotoDraft ?: activeDraft).copy(notes = updated)
                        },
                        availableCategories = availableCategories,
                        availableParties = partyOptions,
                        onAddParty = { viewModel.addCustomPartyName(it) },
                        onEditParty = { oldV, newV -> viewModel.renamePartyName(oldV, newV) },
                        availableTags = tagOptions,
                        onAddTag = { viewModel.addCustomTag(it) },
                        onEditTag = { oldV, newV -> viewModel.renameTag(oldV, newV) },
                        onAddCategory = { viewModel.addPhotoCategory(it) },
                        onEditCategory = { oldCat, newCat ->
                            viewModel.renamePhotoCategory(oldCat, newCat)
                            if (selectedCategoryFilter.equals(oldCat, ignoreCase = true)) {
                                selectedCategoryFilter = newCat.trim()
                            }
                        },
                        nameLabel = "1. Name (e.g. Beverage Shelf)",
                        piecesLeft = activeDraft.piecesLeft,
                        onPiecesLeftChange = { updated ->
                            editingPhotoDraft = (editingPhotoDraft ?: activeDraft).copy(piecesLeft = updated)
                        },
                        piecesLeftDate = activeDraft.piecesLeftDate,
                        onPiecesLeftDateChange = { updated ->
                            editingPhotoDraft = (editingPhotoDraft ?: activeDraft).copy(piecesLeftDate = updated)
                        },
                        piecesLeftHistory = activeDraft.piecesLeftHistory,
                        onPiecesLeftHistoryChange = { updated ->
                            editingPhotoDraft = (editingPhotoDraft ?: activeDraft).copy(piecesLeftHistory = updated)
                        },
                        nameTestTag = "photo_title_input",
                        categoryTestTag = "photo_category_input"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val saveDraft = editingPhotoDraft ?: activeDraft
                        val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(draftPhotosList)
                        val primaryChanged = primaryImg.isNotBlank() && primaryImg != existing?.imageBase64
                        val finalHistory = finalizePiecesLeftHistory(
                            existingHistory = saveDraft.piecesLeftHistory,
                            legacyPiecesLeft = "",
                            legacyPiecesLeftDate = "",
                            currentPiecesLeft = saveDraft.piecesLeft,
                            currentPiecesLeftDate = saveDraft.piecesLeftDate
                        )
                        val (snapPieces, snapDate) = latestPiecesSnapshot(
                            finalHistory,
                            saveDraft.piecesLeft,
                            saveDraft.piecesLeftDate
                        )
                        val resolvedTitle = saveDraft.name.trim().ifBlank { "Shop Photo" }
                        val resolvedCategory = saveDraft.category.trim().ifBlank { "Display Shelves" }
                        val existingUri = existing?.imageUri.orEmpty()
                        val targetId = existing?.id ?: ""
                        val srcUri = existing?.sourceUri?.ifBlank { existingUri.takeIf { it.startsWith("content://") }.orEmpty() }
                            ?: pendingSingleSourceUri
                        val srcName = existing?.sourceName?.ifBlank { pendingSingleSourceName } ?: pendingSingleSourceName
                        val srcFileHash = existing?.sourceFileHash?.ifBlank { pendingSingleSourceFileHash } ?: pendingSingleSourceFileHash
                        val srcSize = if ((existing?.sourceSizeBytes ?: 0L) > 0L) existing?.sourceSizeBytes ?: 0L else pendingSingleSourceSize
                        val srcModified = if ((existing?.sourceLastModified ?: 0L) > 0L) existing?.sourceLastModified ?: 0L else pendingSingleSourceModified
                        draftPhotosList = emptyList()
                        editingExistingPhoto = null
                        editingPhotoDraft = null
                        pendingSingleSourceUri = ""
                        pendingSingleSourceName = ""
                        pendingSingleSourceFileHash = ""
                        pendingSingleSourceSize = 0L
                        pendingSingleSourceModified = 0L
                        showMetadataDialog = false

                        if (primaryChanged) {
                            scope.launch {
                                val cachedUri = withContext(Dispatchers.IO) {
                                    resolveBitmapSuspend(context, primaryImg)
                                        ?.let { ImageUtils.saveBitmapToCacheFile(context, it).toString() }
                                } ?: existingUri
                                viewModel.savePhoto(
                                    id = targetId,
                                    title = resolvedTitle,
                                    sharedName = saveDraft.sharedName,
                                    category = resolvedCategory,
                                    notes = saveDraft.notes,
                                    imageUri = cachedUri,
                                    imageBase64 = primaryImg,
                                    partyName = saveDraft.partyName,
                                    price = saveDraft.price,
                                    purchase = saveDraft.purchase,
                                    tags = saveDraft.tags,
                                    piecesLeft = snapPieces,
                                    piecesLeftDate = snapDate,
                                    piecesLeftHistory = finalHistory,
                                    extraImagesBase64 = extraImgs,
                                    sourceUri = srcUri,
                                    sourceName = srcName,
                                    sourceFileHash = srcFileHash,
                                    sourceSizeBytes = srcSize,
                                    sourceLastModified = srcModified
                                )
                            }
                        } else {
                            viewModel.savePhoto(
                                id = targetId,
                                title = resolvedTitle,
                                sharedName = saveDraft.sharedName,
                                category = resolvedCategory,
                                notes = saveDraft.notes,
                                imageUri = existingUri,
                                imageBase64 = primaryImg,
                                partyName = saveDraft.partyName,
                                price = saveDraft.price,
                                purchase = saveDraft.purchase,
                                tags = saveDraft.tags,
                                piecesLeft = snapPieces,
                                piecesLeftDate = snapDate,
                                piecesLeftHistory = finalHistory,
                                extraImagesBase64 = extraImgs,
                                sourceUri = srcUri,
                                sourceName = srcName,
                                sourceFileHash = srcFileHash,
                                sourceSizeBytes = srcSize,
                                sourceLastModified = srcModified
                            )
                        }
                    },
                    enabled = draftPhotosList.any { it.isNotBlank() } || (existing != null && activeDraft.name.isNotBlank()),
                    modifier = Modifier.testTag("confirm_save_photo_button")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showMetadataDialog = false
                        editingExistingPhoto = null
                        editingPhotoDraft = null
                        draftPhotosList = emptyList()
                        pendingSingleSourceUri = ""
                        pendingSingleSourceName = ""
                        pendingSingleSourceFileHash = ""
                        pendingSingleSourceSize = 0L
                        pendingSingleSourceModified = 0L
                    }
                ) { Text("Cancel") }
            }
        )
    }

    if (showManagePhotoCategoriesDialog) {
        ManageCategoriesDialog(
            title = "Edit Photo Categories",
            categories = availableCategories.map { cat ->
                EditableCategoryEntry(
                    name = cat,
                    itemCount = uiState.photos.count { it.category.equals(cat, ignoreCase = true) }
                )
            },
            fallbackMoveTarget = "Display Shelves",
            currentSortOption = photoCategorySortOption,
            sortOptions = listOf(
                ChecklistSortOption.ALPHABETICAL_ASC,
                ChecklistSortOption.ALPHABETICAL_DESC,
                ChecklistSortOption.ITEM_COUNT_DESC
            ),
            onSelectSortOption = { viewModel.setPhotoCategorySortOption(it) },
            onAddCategory = { viewModel.addPhotoCategory(it) },
            onRenameCategory = { oldCat, newCat ->
                viewModel.renamePhotoCategory(oldCat, newCat)
                if (selectedCategoryFilter.equals(oldCat, ignoreCase = true)) {
                    selectedCategoryFilter = newCat.trim()
                }
            },
            onDeleteCategory = { catName, moveTo ->
                viewModel.deletePhotoCategory(catName, moveTo)
                if (selectedCategoryFilter.equals(catName, ignoreCase = true)) {
                    selectedCategoryFilter = moveTo?.trim()?.takeIf { it.isNotEmpty() } ?: "All"
                }
            },
            onDismiss = { showManagePhotoCategoriesDialog = false }
        )
    }

    aiPhotoBitmap?.let { bmp ->
        ShopAiAssistantDialog(
            contextSummary = "Analyzing shop photo log",
            bitmapToAnalyze = bmp,
            onDismiss = { aiPhotoBitmap = null },
            onAddChecklistSuggestions = { items ->
                items.forEach { line ->
                    viewModel.saveChecklistItem(title = line, quantity = "", category = "General Stock")
                }
            }
        )
    }

    if (draftMultiPhotos.isNotEmpty()) {
        MultiPhotoUploadDialog(
            title = "Add Shop Photos",
            photos = draftMultiPhotos,
            availableCategories = availableCategories,
            availableParties = partyOptions,
            onAddParty = { viewModel.addCustomPartyName(it) },
            onEditParty = { oldV, newV -> viewModel.renamePartyName(oldV, newV) },
            availableTags = tagOptions,
            onAddTag = { viewModel.addCustomTag(it) },
            onEditTag = { oldV, newV -> viewModel.renameTag(oldV, newV) },
            onAddCategory = { viewModel.addPhotoCategory(it) },
            onEditCategory = { oldCat, newCat ->
                viewModel.renamePhotoCategory(oldCat, newCat)
                if (selectedCategoryFilter.equals(oldCat, ignoreCase = true)) {
                    selectedCategoryFilter = newCat.trim()
                }
            },
            initialCategory = if (selectedCategoryFilter != "All") {
                selectedCategoryFilter
            } else {
                availableCategories.firstOrNull() ?: "Display Shelves"
            },
            showQuantityField = false,
            onAddMoreClick = { showSmartPhotoSourceDialog = true },
            onRemovePhoto = { id ->
                draftMultiPhotos = draftMultiPhotos.filterNot { it.id == id }
            },
            onUpdatePhoto = { id, updatedBase64 ->
                draftMultiPhotos = draftMultiPhotos.map {
                    if (it.id == id) it.copy(base64 = updatedBase64) else it
                }
            },
            onSaveMetadataWithMode = { meta, saveAsSingleEntry ->
                viewModel.saveMultipleAreaPhotos(
                    encodedPhotos = draftMultiPhotos.map { it.cacheUri to it.base64 },
                    baseTitle = meta.name,
                    sharedName = meta.sharedName,
                    category = meta.category,
                    notes = meta.notes,
                    photoTitles = draftMultiPhotos.map { it.displayName },
                    partyName = meta.partyName,
                    price = meta.price,
                    purchase = meta.purchase,
                    tags = meta.tags,
                    piecesLeft = meta.piecesLeft,
                    piecesLeftDate = meta.piecesLeftDate,
                    piecesLeftHistory = meta.piecesLeftHistory,
                    saveAsSingleEntry = saveAsSingleEntry,
                    sourceEntries = draftMultiPhotos
                )
                draftMultiPhotos = emptyList()
            },
            onDismiss = { draftMultiPhotos = emptyList() }
        )
    }

    if (showSmartPhotoSourceDialog) {
        SmartPhotoSourceDialog(
            title = when {
                appendingToAreaPhoto != null -> "Add More Photos to ${appendingToAreaPhoto?.title.orEmpty().ifBlank { "Entry" }}"
                showMetadataDialog -> "Add More Photo(s)"
                else -> "Select Shop Photo(s)"
            },
            savedAreaPhotos = uiState.photos,
            uploadedLibraryPhotos = uploadedLibraryEntries,
            isLoadingLibrary = uiState.isLoadingLibrary,
            folderRefreshKey = albumRefreshKey,
            sortOrder = uiState.photoPickerSortOrder,
            onSortOrderChange = { viewModel.setPhotoPickerSortOrder(it) },
            onOpenFileSearchPicker = {
                showSmartPhotoSourceDialog = false
                fileSearchPicker.launch(arrayOf("image/*"))
            },
            onOpenGalleryPicker = {
                showSmartPhotoSourceDialog = false
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onOpenNativeGalleryApp = { galleryApp ->
                showSmartPhotoSourceDialog = false
                NativeGalleryPicker.launchNativeGalleryPicker(
                    launcher = nativeGalleryPicker,
                    app = galleryApp,
                    allowMultiple = true
                )
            },
            onLaunchLinkAlbumFolder = {
                linkAlbumFolderLauncher.launch(null)
            },
            onConfirmPickedPhotos = { picked ->
                showSmartPhotoSourceDialog = false
                val uriList = picked.mapNotNull { it.uri }
                if (uriList.size == picked.size) {
                    handleAreaPhotoUris(uriList)
                } else {
                    val appendTarget = appendingToAreaPhoto
                    appendingToAreaPhoto = null
                    scope.launch {
                        isPreparingPhotos = true
                        val converted = withContext(Dispatchers.IO) {
                            picked.mapNotNull { item ->
                                val bmp = when {
                                    item.uri != null -> ImageUtils.decodeBitmapFromUri(context, item.uri, maxDimension = 1024)
                                    item.base64.isNotBlank() -> resolveBitmapSuspend(context, item.base64)
                                    else -> null
                                }
                                bmp?.let {
                                    val b64 = item.base64.ifBlank { ImageUtils.encodeToBase64(it, maxWidth = 760, quality = 70, maxRawBytes = 150_000) }
                                    val cachedUri = ImageUtils.saveBitmapToCacheFile(context, it, "shopkeep_multi").toString()
                                    val fileHash = item.uri?.let { u -> ImageUtils.sha256FromUri(context, u) }.orEmpty()
                                    DraftMultiPhoto(
                                        id = UUID.randomUUID().toString(),
                                        base64 = b64,
                                        cacheUri = cachedUri,
                                        displayName = item.displayName,
                                        sourceUri = item.uri?.toString().orEmpty(),
                                        sourceFileHash = fileHash,
                                        sizeBytes = item.sizeBytes,
                                        lastModified = item.lastModified
                                    )
                                }
                            }
                        }
                        isPreparingPhotos = false
                        if (appendTarget != null) {
                            if (converted.isNotEmpty()) {
                                appendPhotosToAreaPhoto(appendTarget, converted.map { it.base64 })
                            }
                        } else if (showMetadataDialog) {
                            if (converted.isNotEmpty()) {
                                draftPhotosList = draftPhotosList + converted.map { it.base64 }
                            }
                        } else if (converted.size == 1 && draftMultiPhotos.isEmpty()) {
                            val single = converted.first()
                            val bmp = resolveBitmapSuspend(context, single.base64)
                            if (bmp != null) {
                                editingExistingPhoto = null
                                editingPhotoDraft = null
                                editorPhotoIndex = 0
                                draftPhotosList = emptyList()
                                pendingSinglePhotoTitle = single.displayName
                                pendingSingleSourceUri = single.sourceUri
                                pendingSingleSourceName = single.displayName
                                pendingSingleSourceFileHash = single.sourceFileHash
                                pendingSingleSourceSize = single.sizeBytes
                                pendingSingleSourceModified = single.lastModified
                                pendingEditorBitmap = bmp
                            }
                        } else if (converted.isNotEmpty()) {
                            draftMultiPhotos = draftMultiPhotos + converted
                        }
                    }
                }
            },
            onDismiss = {
                showSmartPhotoSourceDialog = false
                appendingToAreaPhoto = null
            }
        )
    }

    if (showAlbumAutoSyncDialog) {
        ConnectedAlbumsAutoSyncDialog(
            rules = uiState.albumSyncRules,
            unconfiguredPersistedFolders = unconfiguredPersistedFolders,
            isSyncing = uiState.isSyncingAlbums,
            syncError = uiState.albumSyncError,
            onConnectNewAlbumClick = {
                connectAutoSyncFolderLauncher.launch(null)
            },
            onQuickConfigureExistingFolder = { folder ->
                pendingConfigureAlbumFolder = folder
            },
            onToggleAutoSync = { treeUri, enabled ->
                viewModel.toggleAlbumAutoSync(treeUri, enabled)
            },
            onToggleSkipPreviouslyUploaded = { treeUri, skip ->
                viewModel.toggleAlbumSkipPreviouslyUploaded(treeUri, skip)
            },
            onSyncAllNow = {
                viewModel.runAlbumAutoSync(silent = false)
            },
            onSyncSingleAlbum = { treeUri ->
                viewModel.runAlbumAutoSync(targetTreeUri = treeUri, silent = false)
            },
            onRemoveRule = { treeUri ->
                viewModel.removeAlbumSyncRule(treeUri)
            },
            onDismiss = { showAlbumAutoSyncDialog = false }
        )
    }

    pendingConfigureAlbumFolder?.let { folderInfo ->
        ConfigureAlbumAutoSyncDialog(
            folderInfo = folderInfo,
            availableCategories = availableCategories,
            onConfirm = { targetCategory, partyName, tags, autoSyncEnabled, uploadExistingPhotos, skipPreviouslyUploaded ->
                viewModel.connectAlbumForAutoSync(
                    treeUri = folderInfo.treeUri,
                    albumName = folderInfo.albumName,
                    targetCategory = targetCategory,
                    partyName = partyName,
                    tags = tags,
                    autoSyncEnabled = autoSyncEnabled,
                    uploadExistingPhotos = uploadExistingPhotos,
                    skipPreviouslyUploaded = skipPreviouslyUploaded
                )
                unconfiguredPersistedFolders = unconfiguredPersistedFolders.filterNot {
                    it.treeUri == folderInfo.treeUri
                }
                pendingConfigureAlbumFolder = null
            },
            onDismiss = { pendingConfigureAlbumFolder = null }
        )
    }

    if (movePhotosToChecklistTarget.isNotEmpty()) {
        val photosToMove = movePhotosToChecklistTarget
        val checklistCategories = remember(
            uiState.checklistItems,
            uiState.customCategories,
            uiState.checklistSortOption
        ) {
            viewModel.visibleChecklistCategories()
        }
        MoveToNamedGroupDialog(
            title = "Move to Checklist Category",
            subtitle = if (photosToMove.size == 1) {
                "Move \"${photosToMove.first().title}\" to an existing Checklist category or create a new one:"
            } else {
                "Move ${photosToMove.size} shop photo(s) to an existing Checklist category or create a new one:"
            },
            existingGroups = checklistCategories,
            newGroupPlaceholder = "Or create new checklist category",
            confirmButtonLabel = "Move (${photosToMove.size})",
            onConfirm = { targetCategory ->
                viewModel.movePhotosToChecklistCategory(
                    photoIds = photosToMove.map { it.id },
                    targetCategory = targetCategory
                )
                isMultiSelectMode = false
                selectedPhotoIds = emptySet()
                movePhotosToChecklistTarget = emptyList()
            },
            onDismiss = { movePhotosToChecklistTarget = emptyList() }
        )
    }

    if (movePhotosToAlbumTarget.isNotEmpty()) {
        val photosToMove = movePhotosToAlbumTarget
        MoveToNamedGroupDialog(
            title = "Move to Photos Album",
            subtitle = if (photosToMove.size == 1) {
                "Move \"${photosToMove.first().title}\" to an existing Photos album or create a new one:"
            } else {
                "Move ${photosToMove.size} photo(s) to an existing Photos album or create a new one:"
            },
            existingGroups = availableCategories,
            newGroupPlaceholder = "Or create new album",
            confirmButtonLabel = "Move (${photosToMove.size})",
            onConfirm = { targetAlbum ->
                viewModel.movePhotosToAlbum(
                    photoIds = photosToMove.map { it.id },
                    targetAlbum = targetAlbum
                )
                isMultiSelectMode = false
                selectedPhotoIds = emptySet()
                movePhotosToAlbumTarget = emptyList()
            },
            onDismiss = { movePhotosToAlbumTarget = emptyList() }
        )
    }

    if (showImageKitDialog) {
        ImageKitMigrationDialog(
            state = uiState.photoMigration,
            onStartMigration = { viewModel.startImageKitMigration() },
            onClearResult = { viewModel.clearImageKitMigrationResult() },
            onDismiss = { showImageKitDialog = false }
        )
    }
}
