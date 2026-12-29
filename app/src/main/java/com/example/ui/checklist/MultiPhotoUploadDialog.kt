package com.example.ui.checklist

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropRotate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PiecesLeftEntry
import com.example.data.model.computeProfitPercentage
import com.example.data.model.finalizePiecesLeftHistory
import com.example.data.model.latestPiecesSnapshot
import com.example.ui.components.ImageEditorDialog
import com.example.ui.components.ImageUtils

data class DraftMultiPhoto(
    val id: String,
    val base64: String,
    val cacheUri: String = "",
    val displayName: String = "",
    val sourceUri: String = "",
    val sourceFileHash: String = "",
    val sizeBytes: Long = 0L,
    val lastModified: Long = 0L
)

@Composable
fun MultiPhotoUploadDialog(
    title: String,
    photos: List<DraftMultiPhoto>,
    availableCategories: List<String>,
    initialCategory: String,
    showQuantityField: Boolean = true,
    showProfitPercentageField: Boolean = false,
    allowSeparateEntriesToggle: Boolean = true,
    defaultSaveAsSingleEntry: Boolean = false,
    onAddMoreClick: () -> Unit,
    onRemovePhoto: (String) -> Unit,
    onSaveAll: (baseTitle: String, quantity: String, category: String, notes: String) -> Unit = { _, _, _, _ -> },
    onDismiss: () -> Unit,
    onSaveMetadata: ((ImageMetadataDraft) -> Unit)? = null,
    onSaveMetadataWithMode: ((ImageMetadataDraft, saveAsSingleEntry: Boolean) -> Unit)? = null,
    onUpdatePhoto: ((photoId: String, updatedBase64: String) -> Unit)? = null,
    availableParties: List<String> = emptyList(),
    onAddParty: ((String) -> Unit)? = null,
    onEditParty: ((oldValue: String, newValue: String) -> Unit)? = null,
    availableTags: List<String> = emptyList(),
    onAddTag: ((String) -> Unit)? = null,
    onEditTag: ((oldValue: String, newValue: String) -> Unit)? = null,
    onAddCategory: ((String) -> Unit)? = null,
    onEditCategory: ((oldValue: String, newValue: String) -> Unit)? = null,
    showNameField: Boolean = true,
    showSharedNameField: Boolean = true
) {
    var baseTitle by remember { mutableStateOf("") }
    var sharedName by remember { mutableStateOf("") }
    var partyName by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var purchase by remember { mutableStateOf("") }
    var profitPercentage by remember { mutableStateOf("") }
    var profitEditedManually by remember { mutableStateOf(false) }
    var quantity by remember { mutableStateOf("") }
    var category by remember(initialCategory) { mutableStateOf(initialCategory) }
    var tags by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var piecesLeft by remember { mutableStateOf("") }
    var piecesLeftDate by remember { mutableStateOf("") }
    var piecesLeftHistory by remember { mutableStateOf<List<PiecesLeftEntry>>(emptyList()) }
    var editingPhotoTarget by remember { mutableStateOf<DraftMultiPhoto?>(null) }
    var saveAsSingleEntry by remember(allowSeparateEntriesToggle, defaultSaveAsSingleEntry) {
        mutableStateOf(if (allowSeparateEntriesToggle) defaultSaveAsSingleEntry else false)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "$title (${photos.size})",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    photos.chunked(3).forEachIndexed { rowIdx, rowPhotos ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowPhotos.forEachIndexed { colIdx, photo ->
                                val photoNum = rowIdx * 3 + colIdx + 1
                                val bmp: Bitmap? = remember(photo.base64) {
                                    ImageUtils.decodeThumbnailFromBase64(photo.base64, maxDimension = 240)
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(82.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .then(
                                            if (onUpdatePhoto != null && bmp != null) {
                                                Modifier.clickable { editingPhotoTarget = photo }
                                            } else {
                                                Modifier
                                            }
                                        )
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = photo.displayName.ifBlank { "Selected photo $photoNum" },
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    if (photos.size > 1) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.Black.copy(alpha = 0.65f),
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(4.dp)
                                        ) {
                                            Text(
                                                text = if (photoNum == 1 && saveAsSingleEntry) "Cover" else "$photoNum",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.65f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(22.dp)
                                            .clickable { onRemovePhoto(photo.id) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove photo",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    if (onUpdatePhoto != null && bmp != null) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(4.dp)
                                                .size(24.dp)
                                                .clickable { editingPhotoTarget = photo }
                                                .testTag("multi_photo_edit_${photo.id}")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CropRotate,
                                                    contentDescription = "Edit photo",
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            repeat(3 - rowPhotos.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    if (photos.isNotEmpty()) {
                        val hintText = when {
                            photos.size > 1 && !saveAsSingleEntry ->
                                "Each of the ${photos.size} photos will be saved as a separate product. Blank Name keeps each photo's name."
                            photos.size > 1 && saveAsSingleEntry ->
                                "All ${photos.size} photos will be saved inside 1 product. Tap any photo to crop or edit."
                            onUpdatePhoto != null ->
                                "Tap any photo above to crop, rotate, or mark up before saving."
                            else -> ""
                        }
                        if (hintText.isNotBlank()) {
                            Text(
                                text = hintText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (photos.size > 1) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = if (photos.size > 1) FontWeight.Medium else FontWeight.Normal
                            )
                        }
                    }
                    if (allowSeparateEntriesToggle && photos.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !saveAsSingleEntry,
                                onClick = { saveAsSingleEntry = false },
                                label = { Text("Separate (${photos.size} products)") },
                                modifier = Modifier.testTag("multi_photo_mode_separate")
                            )
                            FilterChip(
                                selected = saveAsSingleEntry,
                                onClick = { saveAsSingleEntry = true },
                                label = { Text("1 Product (${photos.size} photos)") },
                                modifier = Modifier.testTag("multi_photo_mode_single")
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onAddMoreClick,
                    modifier = Modifier.fillMaxWidth().testTag("multi_photo_add_more_button")
                ) {
                    Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add More Photos")
                }

                ImageMetadataFormFields(
                    name = baseTitle,
                    onNameChange = { baseTitle = it },
                    partyName = partyName,
                    onPartyNameChange = { partyName = it },
                    price = price,
                    onPriceChange = { newPrice ->
                        price = newPrice
                        if (showProfitPercentageField && !profitEditedManually) {
                            profitPercentage = computeProfitPercentage(newPrice, purchase)
                        }
                    },
                    purchase = purchase,
                    onPurchaseChange = { newPurchase ->
                        purchase = newPurchase
                        if (showProfitPercentageField && !profitEditedManually) {
                            profitPercentage = computeProfitPercentage(price, newPurchase)
                        }
                    },
                    category = category,
                    onCategoryChange = { category = it },
                    tags = tags,
                    onTagsChange = { tags = it },
                    notes = notes,
                    onNotesChange = { notes = it },
                    availableCategories = availableCategories,
                    availableParties = availableParties,
                    onAddParty = onAddParty,
                    onEditParty = onEditParty,
                    availableTags = availableTags,
                    onAddTag = onAddTag,
                    onEditTag = onEditTag,
                    onAddCategory = onAddCategory,
                    onEditCategory = onEditCategory,
                    nameLabel = if (photos.size > 1 && !saveAsSingleEntry) {
                        "1. Name (optional, blank keeps photo names)"
                    } else {
                        "1. Product Name (optional)"
                    },
                    quantity = quantity,
                    onQuantityChange = if (showQuantityField) {
                        { quantity = it }
                    } else {
                        null
                    },
                    profitPercentage = profitPercentage,
                    onProfitPercentageChange = if (showProfitPercentageField) {
                        { newProfit ->
                            profitPercentage = newProfit
                            profitEditedManually = newProfit.isNotBlank() &&
                                newProfit.trim() != computeProfitPercentage(price, purchase)
                        }
                    } else {
                        null
                    },
                    piecesLeft = piecesLeft,
                    onPiecesLeftChange = { piecesLeft = it },
                    piecesLeftDate = piecesLeftDate,
                    onPiecesLeftDateChange = { piecesLeftDate = it },
                    piecesLeftHistory = piecesLeftHistory,
                    onPiecesLeftHistoryChange = { piecesLeftHistory = it },
                    nameTestTag = "multi_photo_title_input",
                    categoryTestTag = "multi_photo_category_input",
                    sharedName = sharedName,
                    onSharedNameChange = if (showSharedNameField) {
                        { sharedName = it }
                    } else {
                        null
                    },
                    sharedNameLabel = if (showNameField) "Shared Name (for Shared Board)" else "1. Shared Name",
                    showNameField = showNameField
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val resolvedCategory = category.trim().ifBlank { initialCategory }
                    val finalizedHistory = finalizePiecesLeftHistory(
                        existingHistory = piecesLeftHistory,
                        legacyPiecesLeft = "",
                        legacyPiecesLeftDate = "",
                        currentPiecesLeft = piecesLeft,
                        currentPiecesLeftDate = piecesLeftDate,
                        todayDateProvider = ::formatTodayStockDate
                    )
                    val (snapPieces, snapDate) = latestPiecesSnapshot(finalizedHistory, piecesLeft, piecesLeftDate)
                    val draft = ImageMetadataDraft(
                        name = baseTitle,
                        sharedName = sharedName,
                        partyName = partyName,
                        price = price,
                        purchase = purchase,
                        profitPercentage = profitPercentage,
                        category = resolvedCategory,
                        tags = tags,
                        notes = notes,
                        quantity = quantity,
                        piecesLeft = snapPieces,
                        piecesLeftDate = snapDate,
                        piecesLeftHistory = finalizedHistory
                    )
                    when {
                        onSaveMetadataWithMode != null -> onSaveMetadataWithMode(draft, saveAsSingleEntry)
                        onSaveMetadata != null -> onSaveMetadata(draft)
                        else -> onSaveAll(baseTitle, quantity, resolvedCategory, notes)
                    }
                },
                enabled = photos.isNotEmpty(),
                modifier = Modifier.testTag("confirm_save_multi_photos_button")
            ) {
                val saveLabel = when {
                    photos.size <= 1 -> "Save Product"
                    saveAsSingleEntry -> "Save Product (${photos.size} photos)"
                    else -> "Save All (${photos.size})"
                }
                Text(saveLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    editingPhotoTarget?.let { target ->
        val targetBitmap = remember(target.base64) {
            ImageUtils.decodeBitmapFromBase64(target.base64)
        }
        if (targetBitmap != null) {
            ImageEditorDialog(
                sourceBitmap = targetBitmap,
                onDismiss = { editingPhotoTarget = null },
                onApply = { edited ->
                    val encoded = ImageUtils.encodeToBase64(edited, maxWidth = 720, quality = 74)
                    if (encoded.isNotBlank()) {
                        onUpdatePhoto?.invoke(target.id, encoded)
                    }
                    editingPhotoTarget = null
                }
            )
        } else {
            editingPhotoTarget = null
        }
    }
}
