package com.example.widget

import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoAlbum
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import com.example.data.model.SharedChecklistItem
import com.example.data.repository.TaskRepository
import com.example.ui.components.DeviceAlbumBrowser
import com.example.ui.components.ImageUtils
import com.example.ui.components.NativeGalleryPicker
import com.example.ui.components.rememberNativeGalleryPickerLauncher
import com.example.ui.theme.ShopKeepTheme
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class WidgetAddPhotoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val initialBoardCode = intent?.getStringExtra(LiveBoardWidgetProvider.EXTRA_BOARD_CODE).orEmpty()
        val initialCategory = intent?.getStringExtra(LiveBoardWidgetProvider.EXTRA_CATEGORY).orEmpty()
        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setContent {
            ShopKeepTheme {
                WidgetAddPhotoScreen(
                    initialBoardCode = initialBoardCode,
                    initialCategory = initialCategory,
                    appWidgetId = appWidgetId,
                    onDone = { finish() }
                )
            }
        }
    }
}

private data class WidgetPickedPhoto(
    val id: String,
    val displayName: String,
    val base64: String,
    val preview: Bitmap
)

@Composable
private fun WidgetAddPhotoScreen(
    initialBoardCode: String,
    initialCategory: String,
    appWidgetId: Int,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { runCatching { FirebaseAuth.getInstance() }.getOrNull() }
    val currentUser = auth?.currentUser

    var boards by remember { mutableStateOf(LiveBoardWidgetStore.loadSnapshots(context)) }
    var selectedBoardCode by remember {
        mutableStateOf(
            LiveBoardWidgetStore.resolveBoardForWidget(boards, initialBoardCode)?.shareCode.orEmpty()
        )
    }
    var selectedCategory by remember { mutableStateOf(initialCategory.trim()) }
    var customCategory by remember { mutableStateOf("") }
    var sharedNameInput by remember { mutableStateOf("") }
    var priceInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }
    var pickedPhotos by remember { mutableStateOf<List<WidgetPickedPhoto>>(emptyList()) }
    var isPreparing by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val galleryApps = remember(context) { NativeGalleryPicker.discoverGalleryApps(context) }

    LaunchedEffect(Unit) {
        if (boards.isEmpty() && currentUser != null) {
            runCatching { LiveBoardWidgetStore.refreshFromFirestore(context, forceServer = false) }
            val loaded = LiveBoardWidgetStore.loadSnapshots(context)
            boards = loaded
            if (selectedBoardCode.isBlank()) {
                selectedBoardCode = loaded.firstOrNull()?.shareCode.orEmpty()
            }
        }
    }

    val activeBoard = remember(boards, selectedBoardCode) {
        LiveBoardWidgetStore.resolveBoardForWidget(boards, selectedBoardCode)
    }
    val categoryOptions = remember(activeBoard) {
        activeBoard?.let { board ->
            LiveBoardWidgetStore.buildCategorySummaries(board).map { it.name }
        }.orEmpty()
    }

    LaunchedEffect(activeBoard?.shareCode, categoryOptions) {
        if (selectedCategory.isBlank() && customCategory.isBlank()) {
            selectedCategory = categoryOptions.firstOrNull() ?: "Supplies"
        }
    }

    fun handlePickedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        errorMessage = null
        scope.launch {
            isPreparing = true
            val encoded = withContext(Dispatchers.IO) {
                uris.take(20).mapNotNull { uri ->
                    val bmp = ImageUtils.decodeBitmapFromUri(context, uri, maxDimension = 1024) ?: return@mapNotNull null
                    val b64 = ImageUtils.encodeToBase64(bmp, maxWidth = 720, quality = 74, maxRawBytes = 150_000)
                    if (b64.isBlank()) return@mapNotNull null
                    val name = DeviceAlbumBrowser.queryDisplayName(context, uri).ifBlank { "Photo Note" }
                    val thumb = ImageUtils.decodeThumbnailFromBase64(b64, maxDimension = 200) ?: bmp
                    WidgetPickedPhoto(
                        id = UUID.randomUUID().toString(),
                        displayName = name,
                        base64 = b64,
                        preview = thumb
                    )
                }
            }
            pickedPhotos = (pickedPhotos + encoded).take(20)
            isPreparing = false
        }
    }

    val systemPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris -> handlePickedUris(uris) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> handlePickedUris(uris) }

    val nativeGalleryLauncher = rememberNativeGalleryPickerLauncher(
        maxSelection = 20
    ) { uris -> handlePickedUris(uris) }

    val resolvedCategory = customCategory.trim().ifEmpty {
        selectedCategory.trim().ifEmpty { "Supplies" }
    }
    val canSave = currentUser != null && activeBoard != null && pickedPhotos.isNotEmpty() && !isSaving && !isPreparing

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Add Photo to Live Board",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = activeBoard?.title ?: "Select a board below",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDone) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            if (isPreparing || isSaving) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (currentUser == null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Please sign in inside ShopKeep first to upload photos to a Live Board.",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            if (boards.size > 1) {
                Text(
                    text = "Live Board",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    boards.forEach { board ->
                        FilterChip(
                            selected = board.shareCode.equals(activeBoard?.shareCode, ignoreCase = true),
                            onClick = {
                                selectedBoardCode = board.shareCode
                                selectedCategory = ""
                            },
                            label = { Text(board.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }

            Text(
                text = "Category",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            if (categoryOptions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categoryOptions.forEach { cat ->
                        FilterChip(
                            selected = customCategory.isBlank() && selectedCategory.equals(cat, ignoreCase = true),
                            onClick = {
                                selectedCategory = cat
                                customCategory = ""
                            },
                            label = { Text(cat, maxLines = 1) }
                        )
                    }
                }
            }
            OutlinedTextField(
                value = customCategory,
                onValueChange = { customCategory = it },
                label = { Text("Or type new category") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("widget_add_new_category_input")
            )

            Text(
                text = "Pick Photo(s)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )

            if (galleryApps.isNotEmpty()) {
                val primaryApp = galleryApps.first()
                val iconBmp = remember(primaryApp.packageName) {
                    NativeGalleryPicker.loadAppIconBitmap(context, primaryApp.packageName)?.asImageBitmap()
                }
                FilledTonalButton(
                    onClick = {
                        NativeGalleryPicker.launchNativeGalleryPicker(
                            launcher = nativeGalleryLauncher,
                            app = primaryApp,
                            allowMultiple = true
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("widget_add_native_gallery_button")
                ) {
                    if (iconBmp != null) {
                        Image(
                            bitmap = iconBmp,
                            contentDescription = primaryApp.label,
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Icon(Icons.Rounded.PhotoAlbum, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Open ${primaryApp.label} (Albums)")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        systemPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("widget_add_gallery_button")
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Gallery")
                }
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("image/*")) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("widget_add_files_button")
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Search Files")
                }
            }

            if (pickedPhotos.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pickedPhotos.forEach { photo ->
                        Box(modifier = Modifier.size(84.dp)) {
                            Image(
                                bitmap = photo.preview.asImageBitmap(),
                                contentDescription = photo.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Box(
                                contentAlignment = Alignment.TopEnd,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .padding(4.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, Color.White),
                                    onClick = { pickedPhotos = pickedPhotos.filterNot { it.id == photo.id } },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Remove photo",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = sharedNameInput,
                onValueChange = { sharedNameInput = it },
                label = { Text("Display / Shared Name (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = priceInput,
                    onValueChange = { priceInput = it },
                    label = { Text("Price (optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            errorMessage?.let { msg ->
                Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    onClick = onDone,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val board = activeBoard ?: return@Button
                        if (pickedPhotos.isEmpty() || currentUser == null) return@Button
                        scope.launch {
                            isSaving = true
                            errorMessage = null
                            val now = System.currentTimeMillis()
                            val newItems = pickedPhotos.mapIndexed { idx, p ->
                                SharedChecklistItem(
                                    id = UUID.randomUUID().toString(),
                                    title = p.displayName.ifBlank { "Photo Note" },
                                    sharedName = sharedNameInput.trim(),
                                    price = priceInput.trim(),
                                    category = resolvedCategory,
                                    notes = notesInput.trim(),
                                    imageBase64 = p.base64,
                                    addedByUid = currentUser.uid,
                                    addedByName = currentUser.displayName ?: "Shop Owner",
                                    createdAt = now + idx,
                                    updatedAt = now + idx
                                )
                            }
                            val repo = TaskRepository.create(context.applicationContext)
                            val result = repo.addSharedPhotoNotes(board.shareCode, newItems)
                            result.onSuccess {
                                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                    LiveBoardWidgetStore.saveWidgetConfig(
                                        context,
                                        appWidgetId,
                                        board.shareCode,
                                        resolvedCategory
                                    )
                                }
                                LiveBoardWidgetStore.appendItemsLocallyAndNotify(
                                    context.applicationContext,
                                    board.shareCode,
                                    newItems
                                )
                                isSaving = false
                                onDone()
                            }.onFailure { t ->
                                isSaving = false
                                errorMessage = t.localizedMessage ?: "Failed to upload photo(s). Please try again."
                            }
                        }
                    },
                    enabled = canSave,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("widget_save_photos_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(6.dp))
                    } else {
                        Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("Upload (${pickedPhotos.size})")
                }
            }
        }
    }
}
