package com.example.ui.checklist

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.CropRotate
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.example.data.remote.ImageKitService
import com.example.ui.components.rememberSmartBitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ChecklistItem
import com.example.data.model.PiecesLeftEntry
import com.example.data.model.SharedChecklistItem
import com.example.ui.components.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class OrderedCategorySections<T>(
    val unmarkedPhotos: List<T>,
    val unmarkedText: List<T>,
    val markedText: List<T>,
    val markedPhotos: List<T>
) {
    val orderedText: List<T> get() = unmarkedText + markedText
}

fun orderPersonalCategoryItems(items: List<ChecklistItem>): OrderedCategorySections<ChecklistItem> =
    OrderedCategorySections(
        unmarkedPhotos = items.filter { it.imageBase64.isNotBlank() && !it.isChecked },
        unmarkedText = items.filter { it.imageBase64.isBlank() && !it.isChecked },
        markedText = items.filter { it.imageBase64.isBlank() && it.isChecked }.sortedBy { it.updatedAt },
        markedPhotos = items.filter { it.imageBase64.isNotBlank() && it.isChecked }.sortedBy { it.updatedAt }
    )

fun orderSharedCategoryItems(items: List<SharedChecklistItem>): OrderedCategorySections<SharedChecklistItem> =
    OrderedCategorySections(
        unmarkedPhotos = items.filter { it.imageBase64.isNotBlank() && !it.isChecked },
        unmarkedText = items.filter { it.imageBase64.isBlank() && !it.isChecked },
        markedText = items.filter { it.imageBase64.isBlank() && it.isChecked }.sortedBy { it.updatedAt },
        markedPhotos = items.filter { it.imageBase64.isNotBlank() && it.isChecked }.sortedBy { it.updatedAt }
    )

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChecklistPhotoNoteCard(
    itemId: String,
    title: String,
    quantity: String,
    notes: String,
    isSelected: Boolean,
    imageBase64: String,
    onToggleSelect: () -> Unit,
    onPreviewPhoto: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onMove: (() -> Unit)? = null,
    onLongSelect: (() -> Unit)? = null,
    extraImagesBase64: List<String> = emptyList(),
    partyName: String = "",
    price: String = "",
    purchase: String = "",
    profitPercentage: String = "",
    category: String = "",
    tags: String = "",
    piecesLeft: String = "",
    piecesLeftDate: String = "",
    extraBadge: String = "",
    moveContentDescription: String = "Move to another live board"
) {
    val totalPhotoCount = remember(imageBase64, extraImagesBase64) {
        (listOf(imageBase64) + extraImagesBase64).count { it.isNotBlank() }
    }
    val bitmap by rememberSmartBitmap(
        rawImage = imageBase64,
        maxDimension = 260,
        isThumbnail = true
    )

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            }
        ),
        modifier = modifier.testTag("photo_note_card_$itemId")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .combinedClickable(
                            onClick = { onPreviewPhoto() },
                            onLongClick = { onLongSelect?.invoke() }
                        )
                ) {
                val currentBitmap = bitmap
                if (currentBitmap != null) {
                    Image(
                        bitmap = currentBitmap.asImageBitmap(),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.BrokenImage,
                                contentDescription = "Photo unavailable",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Photo Note",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Subtle top scrim so the white top-left selection circle stays crisp on bright photos
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.38f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                    )
                }
                }

                // Top-left circular select / unselect toggle (48.dp touch target)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(48.dp)
                        .semantics {
                            contentDescription = if (isSelected) "Unselect photo note $title" else "Select photo note $title"
                        }
                        .clickable { onToggleSelect() }
                        .testTag("photo_select_circle_$itemId"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.Black.copy(alpha = 0.42f)
                        },
                        border = BorderStroke(1.5.dp, Color.White),
                        shadowElevation = 2.dp,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                if (totalPhotoCount > 1) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.68f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .testTag("photo_count_badge_$itemId")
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

            ImageFooterDetails(
                title = title.ifBlank { "Photo Note" },
                category = category,
                partyName = partyName,
                price = price,
                purchase = purchase,
                profitPercentage = profitPercentage,
                quantity = quantity,
                piecesLeft = piecesLeft,
                piecesLeftDate = piecesLeftDate,
                tags = tags,
                notes = notes,
                extraBadge = extraBadge,
                isSelected = isSelected,
                compact = true,
                footerTestTag = "photo_note_footer_$itemId",
                onBodyClick = onEdit,
                trailingActions = {
                    if (onMove != null) {
                        IconButton(
                            onClick = onMove,
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("move_photo_note_$itemId")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = moveContentDescription,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("edit_photo_note_$itemId")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit photo note",
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("delete_photo_note_$itemId")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete photo note",
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    }
}

@Composable
fun ProductPhotosEditorSection(
    photosBase64: List<String>,
    onCropPhotoAt: (index: Int, bitmap: Bitmap) -> Unit,
    onRemovePhotoAt: (index: Int) -> Unit,
    onAddMorePhotosClick: () -> Unit,
    modifier: Modifier = Modifier,
    cropButtonTag: String = "edit_dialog_crop_photo_button",
    addMoreButtonTag: String = "edit_dialog_add_more_photos_button",
    removeButtonTag: String = "edit_dialog_remove_photo_button"
) {
    val cleanPhotos = remember(photosBase64) { photosBase64.filter { it.isNotBlank() } }
    if (cleanPhotos.isEmpty()) {
        OutlinedButton(
            onClick = onAddMorePhotosClick,
            modifier = modifier.fillMaxWidth().testTag(addMoreButtonTag)
        ) {
            Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Attach Photo(s)")
        }
        return
    }

    var selectedIdx by remember(cleanPhotos.size) { mutableIntStateOf(0) }
    val safeIdx = selectedIdx.coerceIn(0, cleanPhotos.lastIndex)
    val selectedBase64 = cleanPhotos[safeIdx]
    val selectedBmp = rememberSmartBitmap(
        rawImage = selectedBase64,
        maxDimension = 0,
        isThumbnail = false
    ).value

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (selectedBmp != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Image(
                    bitmap = selectedBmp.asImageBitmap(),
                    contentDescription = "Product photo ${safeIdx + 1}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (cleanPhotos.size > 1) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = if (safeIdx == 0) "Cover • 1/${cleanPhotos.size}" else "${safeIdx + 1}/${cleanPhotos.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        if (cleanPhotos.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                cleanPhotos.forEachIndexed { idx, b64 ->
                    val thumbBmp = rememberSmartBitmap(
                        rawImage = b64,
                        maxDimension = 180,
                        isThumbnail = true
                    ).value
                    val isCurrent = idx == safeIdx
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(
                                width = if (isCurrent) 2.dp else 1.dp,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedIdx = idx }
                            .testTag("edit_dialog_photo_thumb_$idx")
                    ) {
                        if (thumbBmp != null) {
                            Image(
                                bitmap = thumbBmp.asImageBitmap(),
                                contentDescription = "Photo thumbnail ${idx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.68f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp)
                                .size(18.dp)
                                .clickable {
                                    onRemovePhotoAt(idx)
                                    if (selectedIdx >= cleanPhotos.size - 1) {
                                        selectedIdx = (cleanPhotos.size - 2).coerceAtLeast(0)
                                    }
                                }
                                .testTag("edit_dialog_remove_photo_at_$idx")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove photo ${idx + 1}",
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectedBmp != null) {
                OutlinedButton(
                    onClick = { onCropPhotoAt(safeIdx, selectedBmp) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag(cropButtonTag)
                ) {
                    Icon(Icons.Rounded.CropRotate, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Crop / Edit", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
            OutlinedButton(
                onClick = onAddMorePhotosClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag(addMoreButtonTag)
            ) {
                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Photos", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            TextButton(
                onClick = {
                    onRemovePhotoAt(safeIdx)
                    if (selectedIdx >= cleanPhotos.size - 1) {
                        selectedIdx = (cleanPhotos.size - 2).coerceAtLeast(0)
                    }
                },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                modifier = Modifier.testTag(removeButtonTag)
            ) {
                Text("Remove", maxLines = 1)
            }
        }
    }
}

@Composable
fun ChecklistPhotoNotePreviewDialog(
    title: String,
    quantity: String,
    notes: String,
    isSelected: Boolean,
    bitmap: Bitmap,
    onToggleSelect: () -> Unit,
    onOpenEditor: () -> Unit,
    onDismiss: () -> Unit,
    partyName: String = "",
    price: String = "",
    purchase: String = "",
    category: String = "",
    tags: String = "",
    piecesLeft: String = "",
    piecesLeftDate: String = "",
    piecesLeftHistory: List<PiecesLeftEntry> = emptyList(),
    onPiecesLeftHistoryChange: ((List<PiecesLeftEntry>) -> Unit)? = null,
    onEditDetails: (() -> Unit)? = null,
    extraImagesBase64: List<String> = emptyList(),
    onOpenEditorAtIndex: ((index: Int, bitmap: Bitmap) -> Unit)? = null,
    onAddMorePhotos: (() -> Unit)? = null,
    showSelectionToggle: Boolean = true,
    sharedName: String = "",
    showNameField: Boolean = true,
    onMoveToBoard: (() -> Unit)? = null,
    moveToBoardLabel: String = "Move to Another Live Board"
) {
    val allPhotosBase64 = remember(extraImagesBase64) {
        extraImagesBase64.filter { it.isNotBlank() }
    }
    var selectedPhotoIndex by remember(title, allPhotosBase64.size) { mutableIntStateOf(0) }
    val totalPhotos = 1 + allPhotosBase64.size
    val safeIndex = selectedPhotoIndex.coerceIn(0, (totalPhotos - 1).coerceAtLeast(0))
    val extraRaw = if (safeIndex > 0) allPhotosBase64[safeIndex - 1] else ""
    val extraBitmap by rememberSmartBitmap(
        rawImage = extraRaw,
        maxDimension = 0,
        isThumbnail = false
    )
    val activeBitmap = if (safeIndex == 0) bitmap else (extraBitmap ?: bitmap)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title.ifBlank { "Photo Note" },
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (totalPhotos > 1) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "${safeIndex + 1}/$totalPhotos photos",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 350.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        Image(
                            bitmap = activeBitmap.asImageBitmap(),
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (showSelectionToggle) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .size(48.dp)
                                    .clickable { onToggleSelect() }
                                    .testTag("preview_photo_select_circle"),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.45f),
                                    border = BorderStroke(2.dp, Color.White),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isSelected) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                        if (totalPhotos > 1) {
                            if (safeIndex > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .padding(6.dp)
                                        .size(32.dp)
                                        .clickable { selectedPhotoIndex = (safeIndex - 1).coerceAtLeast(0) }
                                        .testTag("preview_prev_photo_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous photo", tint = Color.White)
                                    }
                                }
                            }
                            if (safeIndex < totalPhotos - 1) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .padding(6.dp)
                                        .size(32.dp)
                                        .clickable { selectedPhotoIndex = (safeIndex + 1).coerceAtMost(totalPhotos - 1) }
                                        .testTag("preview_next_photo_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next photo", tint = Color.White)
                                    }
                                }
                            }
                        }
                    }

                    if (totalPhotos > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            repeat(totalPhotos) { idx ->
                                val extraThumbRaw = if (idx == 0) "" else allPhotosBase64[idx - 1]
                                val extraThumbBmp by rememberSmartBitmap(
                                    rawImage = extraThumbRaw,
                                    maxDimension = 160,
                                    isThumbnail = true
                                )
                                val thumbBmp = if (idx == 0) bitmap else extraThumbBmp
                                val isActive = idx == safeIndex
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(
                                            width = if (isActive) 2.dp else 1.dp,
                                            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { selectedPhotoIndex = idx }
                                        .testTag("preview_photo_thumb_$idx")
                                ) {
                                    if (thumbBmp != null) {
                                        Image(
                                            bitmap = thumbBmp.asImageBitmap(),
                                            contentDescription = "Photo ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ImageMetadataDetailCard(
                        name = title,
                        partyName = partyName,
                        price = price,
                        purchase = purchase,
                        category = category,
                        tags = tags,
                        notes = notes,
                        quantity = quantity,
                        piecesLeft = piecesLeft,
                        piecesLeftDate = piecesLeftDate,
                        piecesLeftHistory = piecesLeftHistory,
                        onPiecesLeftHistoryChange = onPiecesLeftHistoryChange,
                        sharedName = sharedName,
                        showNameField = showNameField
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (onOpenEditorAtIndex != null) {
                                    onOpenEditorAtIndex(safeIndex, activeBitmap)
                                } else {
                                    onOpenEditor()
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preview_crop_edit_button")
                        ) {
                            Icon(Icons.Rounded.CropRotate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Crop / Edit", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        if (onEditDetails != null) {
                            OutlinedButton(
                                onClick = onEditDetails,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("preview_edit_details_button")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit Info", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (onAddMorePhotos != null || showSelectionToggle) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (onAddMorePhotos != null) {
                                OutlinedButton(
                                    onClick = onAddMorePhotos,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("preview_add_more_photos_button")
                                ) {
                                    Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Photos", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (showSelectionToggle) {
                                Button(
                                    onClick = onToggleSelect,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("preview_toggle_select_button")
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isSelected) "Unselect" else "Select", maxLines = 1)
                                }
                            }
                        }
                    }
                    if (onMoveToBoard != null) {
                        OutlinedButton(
                            onClick = onMoveToBoard,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preview_move_to_board_button")
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(moveToBoardLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun <T> ResponsivePhotoGrid(
    items: List<T>,
    modifier: Modifier = Modifier,
    spacingDp: Int = 6,
    itemContent: @Composable (item: T, cardModifier: Modifier) -> Unit
) {
    if (items.isEmpty()) return
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = when {
            maxWidth < 480.dp -> 3
            maxWidth < 720.dp -> 4
            else -> 5
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacingDp.dp)
        ) {
            items.chunked(columns).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacingDp.dp)
                ) {
                    rowItems.forEach { item ->
                        itemContent(item, Modifier.weight(1f))
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun MoveToNamedGroupDialog(
    title: String,
    subtitle: String,
    existingGroups: List<String>,
    newGroupPlaceholder: String,
    confirmButtonLabel: String,
    onConfirm: (targetGroup: String) -> Unit,
    onDismiss: () -> Unit
) {
    var chosenGroup by remember(existingGroups) {
        mutableStateOf(existingGroups.firstOrNull().orEmpty())
    }
    var newGroupInput by remember { mutableStateOf("") }
    val resolvedTarget = newGroupInput.trim().ifEmpty { chosenGroup.trim() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (existingGroups.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 190.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        existingGroups.forEach { groupName ->
                            val isChosen = newGroupInput.isBlank() &&
                                chosenGroup.equals(groupName, ignoreCase = true)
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
                                        chosenGroup = groupName
                                        newGroupInput = ""
                                    }
                                    .testTag("move_target_group_$groupName")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = groupName,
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
                    value = newGroupInput,
                    onValueChange = { newGroupInput = it },
                    label = { Text(newGroupPlaceholder) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("move_target_new_group_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (resolvedTarget.isNotEmpty()) {
                        onConfirm(resolvedTarget)
                    }
                },
                enabled = resolvedTarget.isNotEmpty(),
                modifier = Modifier.testTag("confirm_move_target_group_button")
            ) {
                Text(confirmButtonLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
