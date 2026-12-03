package com.example.ui.photos

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.CropRotate
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.example.data.model.AreaPhoto
import com.example.data.model.CategorySortHelper
import com.example.data.model.ChecklistSortOption
import com.example.data.model.finalizePiecesLeftHistory
import com.example.data.model.latestPiecesSnapshot
import com.example.data.model.resolvePiecesLeftHistory
import com.example.ui.ai.ShopAiAssistantDialog
import com.example.ui.checklist.ChecklistPhotoNotePreviewDialog
import com.example.ui.checklist.DraftMultiPhoto
import com.example.ui.checklist.ImageFooterDetails
import com.example.ui.checklist.ImageMetadataFormFields
import com.example.ui.checklist.MultiPhotoUploadDialog
import com.example.ui.checklist.ProductPhotosEditorSection
import com.example.ui.checklist.SmartPhotoSourceDialog
import com.example.ui.checklist.UploadedPhotoLibraryBrowser
import com.example.ui.components.DeviceAlbumBrowser
import com.example.ui.components.ImageEditorDialog
import com.example.ui.components.ImageUtils
import com.example.ui.components.PickerPhotoItem
import com.example.ui.components.UploadedPhotoLibrary
import com.example.viewmodel.ShopKeepUiState
import com.example.viewmodel.TaskViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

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
    var editingExistingPhoto by remember { mutableStateOf<AreaPhoto?>(null) }
    var previewingAreaPhotoId by remember { mutableStateOf<String?>(null) }
    var appendingToAreaPhoto by remember { mutableStateOf<AreaPhoto?>(null) }
    var showMetadataDialog by remember { mutableStateOf(false) }
    var draftPhotosList by remember { mutableStateOf<List<String>>(emptyList()) }
    var draftMultiPhotos by remember { mutableStateOf<List<DraftMultiPhoto>>(emptyList()) }
    var isPreparingPhotos by remember { mutableStateOf(false) }
    var showSmartPhotoSourceDialog by remember { mutableStateOf(false) }
    var albumRefreshKey by remember { mutableIntStateOf(0) }
    var aiPhotoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var renamingPhotoCategory by remember { mutableStateOf<String?>(null) }
    val photoCategorySortOption = uiState.photoCategorySortOption
    var showPhotoCategorySortMenu by remember { mutableStateOf(false) }

    val uploadedLibraryEntries = remember(
        uiState.photos,
        uiState.checklistItems,
        uiState.sharedChecklists,
        uiState.sharedBoardItemsCache,
        uiState.activeSharedCode,
        uiState.activeSharedItems,
        uiState.bills,
        uiState.billArticlesByBillId
    ) {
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

    val uniqueLibraryCount = remember(uploadedLibraryEntries) {
        UploadedPhotoLibrary.deduplicateEntries(uploadedLibraryEntries).size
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
                        bmp?.let { ImageUtils.encodeToBase64(it, maxWidth = 840, quality = 76).takeIf(String::isNotBlank) }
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
                        bmp?.let { ImageUtils.encodeToBase64(it, maxWidth = 840, quality = 76).takeIf(String::isNotBlank) }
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
            val bmp = ImageUtils.decodeBitmapFromUri(context, uri)
            if (bmp != null) {
                editingExistingPhoto = null
                editorPhotoIndex = 0
                draftPhotosList = emptyList()
                pendingSinglePhotoTitle = DeviceAlbumBrowser.queryDisplayName(context, uri)
                pendingEditorBitmap = bmp
            }
        } else {
            scope.launch {
                isPreparingPhotos = true
                val decoded = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        val bmp = ImageUtils.decodeBitmapFromUri(context, uri, maxDimension = 1024)
                        bmp?.let {
                            val b64 = ImageUtils.encodeToBase64(it, maxWidth = 840, quality = 76)
                            val cachedUri = ImageUtils.saveBitmapToCacheFile(context, it, "shopkeep_multi").toString()
                            val name = DeviceAlbumBrowser.queryDisplayName(context, uri)
                            if (b64.isNotBlank()) {
                                DraftMultiPhoto(
                                    id = UUID.randomUUID().toString(),
                                    base64 = b64,
                                    cacheUri = cachedUri,
                                    displayName = name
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

    val linkAlbumFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            DeviceAlbumBrowser.savePersistedTreeUri(context, treeUri)
            albumRefreshKey += 1
        }
    }

    val availableCategories = remember(
        uiState.photos,
        uiState.customPhotoCategories,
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

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (!showUploadedLibraryMode) {
                FloatingActionButton(
                    onClick = {
                        appendingToAreaPhoto = null
                        viewModel.loadAllBoardsForPhotoLibrary(force = false)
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
            if (isPreparingPhotos) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !showUploadedLibraryMode,
                    onClick = { showUploadedLibraryMode = false },
                    label = { Text("Shop Photos (${uiState.photos.size})") },
                    modifier = Modifier.weight(1f).testTag("photos_mode_shop")
                )
                FilterChip(
                    selected = showUploadedLibraryMode,
                    onClick = {
                        showUploadedLibraryMode = true
                        viewModel.loadAllBoardsForPhotoLibrary(force = false)
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Uploaded Library ($uniqueLibraryCount)") },
                    modifier = Modifier.weight(1f).testTag("photos_mode_library")
                )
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
                    onRefreshLibrary = { viewModel.loadAllBoardsForPhotoLibrary(force = true) },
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
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedCategoryFilter == "All",
                    onClick = { selectedCategoryFilter = "All" },
                    label = { Text("All (${uiState.photos.size})") }
                )
                availableCategories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryFilter == cat,
                        onClick = { selectedCategoryFilter = cat },
                        label = { Text(cat) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedCategoryFilter == "All") "All Photo Categories" else selectedCategoryFilter,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    TextButton(
                        onClick = { showPhotoCategorySortMenu = true },
                        modifier = Modifier.testTag("photos_sort_categories_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(photoCategorySortOption.label)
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
                    onClick = {
                        renamingPhotoCategory = if (selectedCategoryFilter == "All") {
                            availableCategories.firstOrNull()
                        } else {
                            selectedCategoryFilter
                        }
                    },
                    modifier = Modifier.testTag("rename_photo_category_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit Category")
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
                    columns = GridCells.Adaptive(minSize = 158.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize().testTag("photos_grid")
                ) {
                    items(filteredPhotos, key = { it.id }) { photo ->
                        val decodedBitmap = remember(photo.imageBase64) {
                            ImageUtils.decodeBitmapFromBase64(photo.imageBase64)
                        }
                        val totalPhotoCount = remember(photo.imageBase64, photo.extraImagesBase64) {
                            photo.allImagesBase64().size
                        }
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                if (decodedBitmap != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(132.dp)
                                            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                                    ) {
                                        Image(
                                            bitmap = decodedBitmap.asImageBitmap(),
                                            contentDescription = photo.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clickable {
                                                    previewingAreaPhotoId = photo.id
                                                }
                                                .testTag("area_photo_image_${photo.id}")
                                        )
                                        if (totalPhotoCount > 1) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = Color.Black.copy(alpha = 0.68f),
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(6.dp)
                                                    .testTag("area_photo_count_badge_${photo.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Collections,
                                                        contentDescription = "$totalPhotoCount photos",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(12.dp)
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
                                    footerTestTag = "area_photo_footer_${photo.id}",
                                    trailingActions = {
                                        IconButton(
                                            onClick = {
                                                appendingToAreaPhoto = photo
                                                viewModel.loadAllBoardsForPhotoLibrary(force = false)
                                                showSmartPhotoSourceDialog = true
                                            },
                                            modifier = Modifier.size(32.dp).testTag("add_more_photo_${photo.id}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.AddAPhoto,
                                                contentDescription = "Add more photos",
                                                modifier = Modifier.size(17.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (decodedBitmap != null) {
                                            IconButton(
                                                onClick = {
                                                    editingExistingPhoto = photo
                                                    draftPhotosList = photo.allImagesBase64()
                                                    showMetadataDialog = true
                                                },
                                                modifier = Modifier.size(32.dp).testTag("edit_photo_metadata_${photo.id}")
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Edit,
                                                    contentDescription = "Edit photo details",
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    editingExistingPhoto = photo
                                                    draftPhotosList = photo.allImagesBase64()
                                                    editorPhotoIndex = 0
                                                    pendingEditorBitmap = decodedBitmap
                                                },
                                                modifier = Modifier.size(32.dp).testTag("edit_photo_${photo.id}")
                                            ) {
                                                Icon(
                                                    Icons.Rounded.CropRotate,
                                                    contentDescription = "Crop and edit photo",
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { aiPhotoBitmap = decodedBitmap },
                                                modifier = Modifier.size(32.dp).testTag("ai_scan_photo_${photo.id}")
                                            ) {
                                                Icon(
                                                    Icons.Rounded.AutoAwesome,
                                                    contentDescription = "Scan photo with AI",
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { viewModel.deletePhoto(photo.id) },
                                            modifier = Modifier.size(32.dp).testTag("delete_photo_${photo.id}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Delete photo",
                                                modifier = Modifier.size(17.dp)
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
            val previewBmp = remember(photo.imageBase64) {
                ImageUtils.decodeBitmapFromBase64(photo.imageBase64)
            }
            if (previewBmp != null) {
                ChecklistPhotoNotePreviewDialog(
                    title = photo.title,
                    quantity = "",
                    notes = photo.notes,
                    isSelected = false,
                    bitmap = previewBmp,
                    extraImagesBase64 = photo.extraImagesBase64,
                    onToggleSelect = {},
                    onOpenEditor = {
                        editingExistingPhoto = photo
                        draftPhotosList = photo.allImagesBase64()
                        editorPhotoIndex = 0
                        pendingEditorBitmap = previewBmp
                        previewingAreaPhotoId = null
                    },
                    onOpenEditorAtIndex = { idx, bmp ->
                        editingExistingPhoto = photo
                        draftPhotosList = photo.allImagesBase64()
                        editorPhotoIndex = idx
                        pendingEditorBitmap = bmp
                        previewingAreaPhotoId = null
                    },
                    onEditDetails = {
                        editingExistingPhoto = photo
                        draftPhotosList = photo.allImagesBase64()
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
                    }
                )
            }
        }
    }

    pendingEditorBitmap?.let { bmp ->
        ImageEditorDialog(
            sourceBitmap = bmp,
            onDismiss = { pendingEditorBitmap = null },
            onApply = { edited ->
                pendingEditorBitmap = null
                val encoded = ImageUtils.encodeToBase64(edited)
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
        var title by remember(existing?.id, pendingSinglePhotoTitle) {
            mutableStateOf(existing?.title ?: pendingSinglePhotoTitle)
        }
        var partyName by remember(existing?.id) { mutableStateOf(existing?.partyName ?: "") }
        var price by remember(existing?.id) { mutableStateOf(existing?.price ?: "") }
        var purchase by remember(existing?.id) { mutableStateOf(existing?.purchase ?: "") }
        var category by remember(existing?.id, selectedCategoryFilter) {
            mutableStateOf(
                existing?.category
                    ?: if (selectedCategoryFilter != "All") selectedCategoryFilter else availableCategories.first()
            )
        }
        var tags by remember(existing?.id) { mutableStateOf(existing?.tags ?: "") }
        var notes by remember(existing?.id) { mutableStateOf(existing?.notes ?: "") }
        var piecesLeft by remember(existing?.id) { mutableStateOf(existing?.piecesLeft ?: "") }
        var piecesLeftDate by remember(existing?.id) { mutableStateOf(existing?.piecesLeftDate ?: "") }
        var piecesLeftHistory by remember(existing?.id) {
            mutableStateOf(
                resolvePiecesLeftHistory(
                    existing?.piecesLeftHistory.orEmpty(),
                    existing?.piecesLeft.orEmpty(),
                    existing?.piecesLeftDate.orEmpty()
                )
            )
        }
        AlertDialog(
            onDismissRequest = {
                showMetadataDialog = false
                editingExistingPhoto = null
                draftPhotosList = emptyList()
            },
            title = { Text(if (existing == null) "Save Edited Photo" else "Update Shop Photo") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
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
                        name = title,
                        onNameChange = { title = it },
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
                        piecesLeft = piecesLeft,
                        onPiecesLeftChange = { piecesLeft = it },
                        piecesLeftDate = piecesLeftDate,
                        onPiecesLeftDateChange = { piecesLeftDate = it },
                        piecesLeftHistory = piecesLeftHistory,
                        onPiecesLeftHistoryChange = { piecesLeftHistory = it },
                        nameTestTag = "photo_title_input",
                        categoryTestTag = "photo_category_input"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(draftPhotosList)
                        val cachedUri = ImageUtils.decodeBitmapFromBase64(primaryImg)
                            ?.let { ImageUtils.saveBitmapToCacheFile(context, it).toString() }
                            ?: existing?.imageUri.orEmpty()
                        val finalHistory = finalizePiecesLeftHistory(
                            existingHistory = piecesLeftHistory,
                            legacyPiecesLeft = "",
                            legacyPiecesLeftDate = "",
                            currentPiecesLeft = piecesLeft,
                            currentPiecesLeftDate = piecesLeftDate
                        )
                        val (snapPieces, snapDate) = latestPiecesSnapshot(finalHistory, piecesLeft, piecesLeftDate)
                        viewModel.savePhoto(
                            id = existing?.id ?: "",
                            title = title.ifBlank { "Shop Photo" },
                            category = category.ifBlank { "Display Shelves" },
                            notes = notes,
                            imageUri = cachedUri,
                            imageBase64 = primaryImg,
                            partyName = partyName,
                            price = price,
                            purchase = purchase,
                            tags = tags,
                            piecesLeft = snapPieces,
                            piecesLeftDate = snapDate,
                            piecesLeftHistory = finalHistory,
                            extraImagesBase64 = extraImgs
                        )
                        draftPhotosList = emptyList()
                        editingExistingPhoto = null
                        showMetadataDialog = false
                    },
                    enabled = draftPhotosList.any { it.isNotBlank() },
                    modifier = Modifier.testTag("confirm_save_photo_button")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showMetadataDialog = false
                        editingExistingPhoto = null
                        draftPhotosList = emptyList()
                    }
                ) { Text("Cancel") }
            }
        )
    }

    renamingPhotoCategory?.let { oldCat ->
        var newCat by remember(oldCat) { mutableStateOf(oldCat) }
        AlertDialog(
            onDismissRequest = { renamingPhotoCategory = null },
            title = { Text("Rename Photo Category") },
            text = {
                OutlinedTextField(
                    value = newCat,
                    onValueChange = { newCat = it },
                    label = { Text("Category Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newCat.isNotBlank()) {
                        viewModel.renamePhotoCategory(oldCat, newCat)
                        if (selectedCategoryFilter == oldCat) {
                            selectedCategoryFilter = newCat.trim()
                        }
                        renamingPhotoCategory = null
                    }
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renamingPhotoCategory = null }) { Text("Cancel") }
            }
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
            onSaveMetadata = { meta ->
                viewModel.saveMultipleAreaPhotos(
                    encodedPhotos = draftMultiPhotos.map { it.cacheUri to it.base64 },
                    baseTitle = meta.name,
                    category = meta.category,
                    notes = meta.notes,
                    photoTitles = draftMultiPhotos.map { it.displayName },
                    partyName = meta.partyName,
                    price = meta.price,
                    purchase = meta.purchase,
                    tags = meta.tags,
                    piecesLeft = meta.piecesLeft,
                    piecesLeftDate = meta.piecesLeftDate,
                    piecesLeftHistory = meta.piecesLeftHistory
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
                                    item.base64.isNotBlank() -> ImageUtils.decodeBitmapFromBase64(item.base64)
                                    else -> null
                                }
                                bmp?.let {
                                    val b64 = item.base64.ifBlank { ImageUtils.encodeToBase64(it, maxWidth = 840, quality = 76) }
                                    val cachedUri = ImageUtils.saveBitmapToCacheFile(context, it, "shopkeep_multi").toString()
                                    DraftMultiPhoto(
                                        id = UUID.randomUUID().toString(),
                                        base64 = b64,
                                        cacheUri = cachedUri,
                                        displayName = item.displayName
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
                            val bmp = ImageUtils.decodeBitmapFromBase64(converted.first().base64)
                            if (bmp != null) {
                                editingExistingPhoto = null
                                editorPhotoIndex = 0
                                draftPhotosList = emptyList()
                                pendingSinglePhotoTitle = converted.first().displayName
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
}
