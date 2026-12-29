package com.example.ui.bills

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.CropRotate
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BillArticlePhoto
import com.example.data.model.PiecesLeftEntry
import com.example.data.model.ShopBill
import com.example.data.model.computeProfitPercentage
import com.example.data.model.finalizePiecesLeftHistory
import com.example.data.model.latestPiecesSnapshot
import com.example.data.model.resolveDisplayProfitPercentage
import com.example.data.model.resolvePiecesLeftHistory
import com.example.ui.checklist.ImageFooterDetails
import com.example.ui.checklist.ImageMetadataDetailCard
import com.example.ui.checklist.ImageMetadataDraft
import com.example.ui.components.EditableOptionDropdownField
import com.example.ui.checklist.ImageMetadataFormFields
import com.example.ui.checklist.ProductPhotosEditorSection
import com.example.ui.checklist.formatPiecesLeftSummary
import com.example.ui.components.ImageUtils
import com.example.ui.components.rememberSmartBitmap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class DraftBillArticle(
    val localId: String,
    val title: String = "",
    val partyName: String = "",
    val price: String = "",
    val quantity: String = "",
    val purchase: String = "",
    val profitPercentage: String = "",
    val category: String = "Suits",
    val tags: String = "",
    val notes: String = "",
    val piecesLeft: String = "",
    val piecesLeftDate: String = "",
    val piecesLeftHistory: List<PiecesLeftEntry> = emptyList(),
    val imageBase64: String
)

@Composable
fun ZoomableBillPhotoDialog(
    title: String,
    subtitle: String = "",
    bitmap: Bitmap,
    footerDetails: List<Pair<String, String>> = emptyList(),
    onCropClick: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    fun clampScale(value: Float) = value.coerceIn(1f, 5f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color.Black,
            modifier = Modifier
                .fillMaxSize()
                .testTag("bill_photo_zoom_dialog")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.2f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = clampScale(scale * zoom)
                                val nextOffset = if (newScale <= 1.02f) {
                                    Offset.Zero
                                } else {
                                    val maxOffsetX = (size.width * (newScale - 1f)) / 2f
                                    val maxOffsetY = (size.height * (newScale - 1f)) / 2f
                                    Offset(
                                        x = (offset.x + pan.x).coerceIn(-maxOffsetX, maxOffsetX),
                                        y = (offset.y + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                                    )
                                }
                                scale = newScale
                                offset = nextOffset
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = title.ifBlank { "Zoomed bill photo" },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    )
                }

                // Top header bar
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title.ifBlank { "Bill Photo" },
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle.ifBlank { "Pinch or double-tap to zoom" },
                                color = Color.White.copy(alpha = 0.78f),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (onCropClick != null) {
                            IconButton(
                                onClick = onCropClick,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.CropRotate,
                                    contentDescription = "Crop or edit bill photo",
                                    tint = Color.White
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("close_zoom_dialog_button")
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close zoom view",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Bottom footer details + zoom controls (+, -, 1x reset)
                val visibleFooterDetails = remember(footerDetails) {
                    footerDetails.filter { it.first.isNotBlank() && it.second.isNotBlank() }
                }
                var isZoomFooterExpanded by remember(visibleFooterDetails) { mutableStateOf(true) }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (visibleFooterDetails.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Black.copy(alpha = 0.74f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("zoom_photo_footer")
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { isZoomFooterExpanded = !isZoomFooterExpanded }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                        .testTag("zoom_photo_footer_toggle"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Details (${visibleFooterDetails.size})",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        imageVector = if (isZoomFooterExpanded) {
                                            Icons.Rounded.KeyboardArrowDown
                                        } else {
                                            Icons.Rounded.KeyboardArrowUp
                                        },
                                        contentDescription = if (isZoomFooterExpanded) {
                                            "Collapse details footer"
                                        } else {
                                            "Expand details footer"
                                        },
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                AnimatedVisibility(
                                    visible = isZoomFooterExpanded,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 112.dp)
                                            .verticalScroll(rememberScrollState())
                                            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        visibleFooterDetails.forEach { (label, value) ->
                                            Text(
                                                text = "$label: $value",
                                                color = Color.White.copy(alpha = 0.92f),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    val next = clampScale(scale - 0.5f)
                                    scale = next
                                    if (next <= 1.02f) offset = Offset.Zero
                                },
                                enabled = scale > 1.02f,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("zoom_out_button")
                            ) {
                                Icon(
                                    Icons.Rounded.ZoomOut,
                                    contentDescription = "Zoom out",
                                    tint = if (scale > 1.02f) Color.White else Color.White.copy(alpha = 0.35f)
                                )
                            }
                            Text(
                                text = "${((scale * 10f).roundToInt() / 10f)}x",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp)
                                    .testTag("zoom_scale_label")
                            )
                            IconButton(
                                onClick = { scale = clampScale(scale + 0.5f) },
                                enabled = scale < 5f,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("zoom_in_button")
                            ) {
                                Icon(
                                    Icons.Rounded.ZoomIn,
                                    contentDescription = "Zoom in",
                                    tint = if (scale < 5f) Color.White else Color.White.copy(alpha = 0.35f)
                                )
                            }
                            IconButton(
                                onClick = {
                                    scale = 1f
                                    offset = Offset.Zero
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("zoom_reset_button")
                            ) {
                                Icon(
                                    Icons.Rounded.CenterFocusStrong,
                                    contentDescription = "Reset zoom",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddOrEditBillDialog(
    existingBill: ShopBill?,
    billImageBase64: String,
    draftArticles: List<DraftBillArticle>,
    availableCategories: List<String>,
    initialCategory: String,
    availableParties: List<String> = emptyList(),
    initialPartyName: String = "",
    availableTags: List<String> = emptyList(),
    onAddCategory: ((String) -> Unit)? = null,
    onEditCategory: ((oldValue: String, newValue: String) -> Unit)? = null,
    onAddParty: ((String) -> Unit)? = null,
    onEditParty: ((oldValue: String, newValue: String) -> Unit)? = null,
    onAddTag: ((String) -> Unit)? = null,
    onEditTag: ((oldValue: String, newValue: String) -> Unit)? = null,
    existingArticlesCount: Int = 0,
    onPickBillPhotoClick: () -> Unit,
    onCropBillPhotoClick: (Bitmap) -> Unit,
    onZoomBillPhotoClick: (Bitmap) -> Unit,
    onRemoveBillPhotoClick: () -> Unit,
    onAddDraftArticlesClick: () -> Unit,
    onUpdateDraftArticle: (DraftBillArticle) -> Unit,
    onMoveDraftArticle: (localId: String, direction: Int) -> Unit = { _, _ -> },
    onCropDraftArticleClick: (DraftBillArticle, Bitmap) -> Unit,
    onRemoveDraftArticle: (String) -> Unit,
    onSave: (
        title: String,
        partyName: String,
        category: String,
        billNumber: String,
        billDate: String,
        totalAmount: String,
        tags: String,
        notes: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val defaultDate = remember {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
    }
    var title by remember(existingBill?.id) { mutableStateOf(existingBill?.title ?: "") }
    var partyName by remember(existingBill?.id, initialPartyName) {
        mutableStateOf(existingBill?.partyName?.ifBlank { initialPartyName } ?: initialPartyName)
    }
    var category by remember(existingBill?.id, initialCategory) {
        mutableStateOf(existingBill?.category?.ifBlank { initialCategory } ?: initialCategory)
    }
    var billNumber by remember(existingBill?.id) { mutableStateOf(existingBill?.billNumber ?: "") }
    var billDate by remember(existingBill?.id) {
        mutableStateOf(existingBill?.billDate?.ifBlank { defaultDate } ?: defaultDate)
    }
    var totalAmount by remember(existingBill?.id) { mutableStateOf(existingBill?.totalAmount ?: "") }
    var tags by remember(existingBill?.id) { mutableStateOf(existingBill?.tags ?: "") }
    var notes by remember(existingBill?.id) { mutableStateOf(existingBill?.notes ?: "") }

    var editingDraftArticle by remember { mutableStateOf<DraftBillArticle?>(null) }

    val billBitmap = rememberSmartBitmap(
        rawImage = billImageBase64,
        maxDimension = 0,
        isThumbnail = false
    ).value

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("add_edit_bill_dialog"),
        title = {
            Text(
                text = if (existingBill == null) "Upload Bill & Articles" else "Edit Bill",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top Split: Bill Photo (Left) | Article Pics Vertical Column (Right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Bill Photo",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(136.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable {
                                        if (billBitmap != null) {
                                            onZoomBillPhotoClick(billBitmap)
                                        } else {
                                            onPickBillPhotoClick()
                                        }
                                    }
                                    .testTag("bill_photo_picker_box")
                            ) {
                                if (billBitmap != null) {
                                    Image(
                                        bitmap = billBitmap.asImageBitmap(),
                                        contentDescription = "Bill photo preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.AddAPhoto,
                                            contentDescription = "Add bill photo",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Tap to Add Bill Photo",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (billBitmap != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.ZoomIn,
                                            contentDescription = "Zoom bill photo",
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
                            }
                        }

                        OutlinedButton(
                            onClick = onPickBillPhotoClick,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pick_bill_photo_button")
                        ) {
                            Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (billBitmap == null) "Pick Bill Photo" else "Change Bill")
                        }
                        if (billBitmap != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { onCropBillPhotoClick(billBitmap) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.CropRotate, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Crop", style = MaterialTheme.typography.labelSmall)
                                }
                                TextButton(
                                    onClick = onRemoveBillPhotoClick,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Remove", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    // Right side: Vertical single-line column of attached Article Pics
                    Column(
                        modifier = Modifier
                            .width(86.dp)
                            .testTag("draft_articles_section"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Articles (${draftArticles.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clickable { onAddDraftArticlesClick() }
                                .testTag("add_draft_articles_button")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Rounded.AddAPhoto,
                                    contentDescription = "Add article photos",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "+ Articles",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        val rightDraftArticles = draftArticles.take(3)
                        rightDraftArticles.forEachIndexed { idx, article ->
                            DraftArticleThumbnailCell(
                                article = article,
                                canMoveUp = idx > 0,
                                canMoveDown = idx < draftArticles.lastIndex,
                                showMoveControls = draftArticles.size > 1,
                                onEdit = { editingDraftArticle = article },
                                onMove = { dir -> onMoveDraftArticle(article.localId, dir) },
                                onRemove = { onRemoveDraftArticle(article.localId) },
                                thumbHeightDp = 64
                            )
                        }
                    }
                }

                if (draftArticles.size > 3) {
                    val remainingDrafts = draftArticles.drop(3)
                    Text(
                        text = "More Draft Articles (${remainingDrafts.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("draft_articles_grid"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        remainingDrafts.chunked(3).forEachIndexed { rowIdx, rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowItems.forEachIndexed { colIdx, article ->
                                    val globalIdx = 3 + (rowIdx * 3) + colIdx
                                    Box(modifier = Modifier.weight(1f)) {
                                        DraftArticleThumbnailCell(
                                            article = article,
                                            canMoveUp = globalIdx > 0,
                                            canMoveDown = globalIdx < draftArticles.lastIndex,
                                            showMoveControls = draftArticles.size > 1,
                                            onEdit = { editingDraftArticle = article },
                                            onMove = { dir -> onMoveDraftArticle(article.localId, dir) },
                                            onRemove = { onRemoveDraftArticle(article.localId) },
                                            thumbHeightDp = 56
                                        )
                                    }
                                }
                                repeat(3 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                if (existingBill != null && existingArticlesCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "$existingArticlesCount existing article(s) saved • Tap + Articles to attach more",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Text(
                    text = "Bill Category",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableCategories.forEach { catOption ->
                        FilterChip(
                            selected = category.equals(catOption, ignoreCase = true),
                            onClick = { category = catOption },
                            label = { Text(catOption) },
                            modifier = Modifier.testTag("bill_dialog_cat_${catOption}")
                        )
                    }
                }

                EditableOptionDropdownField(
                    value = category,
                    onValueChange = { category = it },
                    label = "Category (Suits, Sarees, Pant-Shirts, ...)",
                    entityLabel = "Category",
                    options = availableCategories,
                    testTag = "bill_category_input",
                    isMultiToken = false,
                    onAddOption = onAddCategory,
                    onEditOption = onEditCategory
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Bill Title / Lot Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bill_title_input")
                )

                EditableOptionDropdownField(
                    value = partyName,
                    onValueChange = { partyName = it },
                    label = "Party / Supplier Name",
                    entityLabel = "Party Name",
                    options = availableParties,
                    testTag = "bill_party_input",
                    isMultiToken = false,
                    onAddOption = onAddParty,
                    onEditOption = onEditParty
                )

                if (availableParties.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        availableParties.forEach { partyOption ->
                            FilterChip(
                                selected = partyName.trim().equals(partyOption, ignoreCase = true),
                                onClick = { partyName = partyOption },
                                label = { Text(partyOption) },
                                modifier = Modifier.testTag("bill_dialog_party_$partyOption")
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = billNumber,
                        onValueChange = { billNumber = it },
                        label = { Text("Bill No.") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bill_number_input")
                    )
                    OutlinedTextField(
                        value = billDate,
                        onValueChange = { billDate = it },
                        label = { Text("Bill Date") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bill_date_input")
                    )
                }

                OutlinedTextField(
                    value = totalAmount,
                    onValueChange = { totalAmount = it },
                    label = { Text("Total Amount") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bill_amount_input")
                )

                EditableOptionDropdownField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = "Tags (comma separated)",
                    entityLabel = "Tag",
                    placeholder = "Select or type comma-separated tags",
                    options = availableTags,
                    testTag = "bill_tags_input",
                    isMultiToken = true,
                    onAddOption = onAddTag,
                    onEditOption = onEditTag
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bill_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        title,
                        partyName,
                        category,
                        billNumber,
                        billDate,
                        totalAmount,
                        tags,
                        notes
                    )
                },
                enabled = title.isNotBlank() ||
                    partyName.isNotBlank() ||
                    billNumber.isNotBlank() ||
                    billImageBase64.isNotBlank() ||
                    draftArticles.isNotEmpty(),
                modifier = Modifier.testTag("confirm_save_bill_button")
            ) {
                Text(if (existingBill == null) "Save Bill" else "Update Bill")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    editingDraftArticle?.let { target ->
        val bmp = rememberSmartBitmap(
            rawImage = target.imageBase64,
            maxDimension = 0,
            isThumbnail = false
        ).value
        ArticleMetadataEditDialog(
            dialogTitle = "Edit Article Details",
            bitmap = bmp,
            initialName = target.title,
            initialPartyName = target.partyName.ifBlank { partyName },
            initialPrice = target.price,
            initialQuantity = target.quantity,
            initialPurchase = target.purchase,
            initialProfitPercentage = target.profitPercentage,
            initialCategory = target.category.ifBlank { category },
            initialTags = target.tags,
            initialNotes = target.notes,
            initialPiecesLeft = target.piecesLeft,
            initialPiecesLeftDate = target.piecesLeftDate,
            initialPiecesLeftHistory = target.piecesLeftHistory,
            availableCategories = availableCategories,
            availableParties = availableParties,
            onAddParty = onAddParty,
            onEditParty = onEditParty,
            availableTags = availableTags,
            onAddTag = onAddTag,
            onEditTag = onEditTag,
            onAddCategory = onAddCategory,
            onEditCategory = onEditCategory,
            onCropClick = bmp?.let { resolvedBmp ->
                {
                    onCropDraftArticleClick(target, resolvedBmp)
                    editingDraftArticle = null
                }
            },
            onSave = { meta, _ ->
                onUpdateDraftArticle(
                    target.copy(
                        title = meta.name,
                        partyName = meta.partyName,
                        price = meta.price,
                        quantity = meta.quantity,
                        purchase = meta.purchase,
                        profitPercentage = meta.profitPercentage,
                        category = meta.category,
                        tags = meta.tags,
                        notes = meta.notes,
                        piecesLeft = meta.piecesLeft,
                        piecesLeftDate = meta.piecesLeftDate,
                        piecesLeftHistory = meta.piecesLeftHistory
                    )
                )
                editingDraftArticle = null
            },
            onDismiss = { editingDraftArticle = null }
        )
    }
}

@Composable
private fun DraftArticleThumbnailCell(
    article: DraftBillArticle,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    showMoveControls: Boolean,
    onEdit: () -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    thumbHeightDp: Int = 64
) {
    val thumbBmp = rememberSmartBitmap(
        rawImage = article.imageBase64,
        maxDimension = 240,
        isThumbnail = true
    ).value
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
            .testTag("draft_article_item_${article.localId}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(thumbHeightDp.dp)
        ) {
            if (thumbBmp != null) {
                Image(
                    bitmap = thumbBmp.asImageBitmap(),
                    contentDescription = article.title.ifBlank { "Article thumbnail" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(10.dp))
                )
            }
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(20.dp)
                    .clickable { onRemove() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Remove article",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
        Text(
            text = article.title.ifBlank { "Tap details" },
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (article.quantity.isNotBlank()) {
            Text(
                text = "Qty: ${article.quantity}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        val resolvedProfit = resolveDisplayProfitPercentage(
            explicitProfit = article.profitPercentage,
            price = article.price,
            purchase = article.purchase
        )
        if (resolvedProfit.isNotBlank()) {
            Text(
                text = "Profit: $resolvedProfit",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        val piecesSummary = formatPiecesLeftSummary(article.piecesLeft, article.piecesLeftDate)
        if (piecesSummary.isNotBlank()) {
            Text(
                text = piecesSummary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showMoveControls) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onMove(-1) },
                    enabled = canMoveUp,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("move_draft_article_up_${article.localId}")
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Move article up",
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = { onMove(1) },
                    enabled = canMoveDown,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("move_draft_article_down_${article.localId}")
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Move article down",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun BillDetailDialog(
    bill: ShopBill,
    articles: List<BillArticlePhoto>,
    availableCategories: List<String> = emptyList(),
    onMoveToCategory: ((String) -> Unit)? = null,
    availableParties: List<String> = emptyList(),
    onAssignParty: ((String) -> Unit)? = null,
    onEditBill: () -> Unit,
    onZoomBillPhoto: (Bitmap) -> Unit,
    onCropBillPhoto: (Bitmap) -> Unit,
    onAddArticlesClick: () -> Unit,
    onReorderArticlesClick: (() -> Unit)? = null,
    onClickArticle: (BillArticlePhoto) -> Unit,
    isReadOnly: Boolean = false,
    onDismiss: () -> Unit
) {
    val billBitmap = rememberSmartBitmap(
        rawImage = bill.billImageBase64,
        maxDimension = 800,
        isThumbnail = false
    ).value
    var showMoveMenu by remember { mutableStateOf(false) }
    var showPartyMenu by remember { mutableStateOf(false) }
    val gridColumns = if (articles.size > 6) 4 else 3

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 760.dp)
                .testTag("bill_detail_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = bill.title.ifBlank { "Bill Details" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        if (!isReadOnly && onMoveToCategory != null && availableCategories.isNotEmpty()) {
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .clickable { showMoveMenu = true }
                                        .testTag("detail_move_bill_category_${bill.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = bill.category.ifBlank { "Suits" },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Icon(
                                            Icons.Rounded.ArrowDropDown,
                                            contentDescription = "Change bill category",
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showMoveMenu,
                                    onDismissRequest = { showMoveMenu = false }
                                ) {
                                    availableCategories.forEach { catOption ->
                                        val isCurrent = bill.category.equals(catOption, ignoreCase = true)
                                        DropdownMenuItem(
                                            text = { Text(catOption) },
                                            leadingIcon = if (isCurrent) {
                                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            onClick = {
                                                showMoveMenu = false
                                                if (!isCurrent) onMoveToCategory(catOption)
                                            }
                                        )
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = bill.category.ifBlank { "Suits" },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (!isReadOnly && onAssignParty != null && availableParties.isNotEmpty()) {
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    modifier = Modifier
                                        .clickable { showPartyMenu = true }
                                        .testTag("detail_assign_bill_party_${bill.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 7.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Storefront,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = bill.partyName.ifBlank { "Assign Party" },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                        Icon(
                                            Icons.Rounded.ArrowDropDown,
                                            contentDescription = "Change bill party",
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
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
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        val sub = listOfNotNull(
                            bill.billNumber.takeIf { it.isNotBlank() }?.let { "#$it" },
                            bill.billDate.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (sub.isNotBlank()) {
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Compact Bill Photo + Metadata Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    if (billBitmap != null) {
                        Column(
                            modifier = Modifier
                                .width(116.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { onZoomBillPhoto(billBitmap) }
                                    .testTag("detail_bill_photo_box")
                            ) {
                                Image(
                                    bitmap = billBitmap.asImageBitmap(),
                                    contentDescription = bill.title.ifBlank { "Bill photo" },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.Black.copy(alpha = 0.68f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .clickable { onZoomBillPhoto(billBitmap) }
                                        .testTag("detail_zoom_bill_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.ZoomIn,
                                            contentDescription = "Zoom bill photo",
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "Zoom",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                                if (!isReadOnly) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .clickable { onCropBillPhoto(billBitmap) }
                                    ) {
                                        Icon(
                                            Icons.Rounded.CropRotate,
                                            contentDescription = "Crop bill photo",
                                            modifier = Modifier
                                                .padding(4.dp)
                                                .size(13.dp)
                                        )
                                    }
                                }
                            }
                            val billThumbCaption = listOfNotNull(
                                bill.billNumber.takeIf { it.isNotBlank() }?.let { "#$it" },
                                bill.totalAmount.takeIf { it.isNotBlank() }?.let { "Amt: $it" }
                            ).joinToString(" • ")
                            if (billThumbCaption.isNotBlank()) {
                                var isThumbFooterExpanded by remember(bill.id) { mutableStateOf(true) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { isThumbFooterExpanded = !isThumbFooterExpanded }
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                        .testTag("detail_bill_photo_footer_toggle"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isThumbFooterExpanded) "Bill Info" else "Details",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = if (isThumbFooterExpanded) {
                                            Icons.Rounded.KeyboardArrowUp
                                        } else {
                                            Icons.Rounded.KeyboardArrowDown
                                        },
                                        contentDescription = if (isThumbFooterExpanded) "Collapse bill caption" else "Expand bill caption",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                AnimatedVisibility(visible = isThumbFooterExpanded) {
                                    Text(
                                        text = billThumbCaption,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 4.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .width(116.dp)
                                .height(84.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(4.dp))
                                Text("No bill pic", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(max = 108.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(8.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (bill.partyName.isNotBlank()) DetailInfoRow("Party", bill.partyName)
                            if (bill.totalAmount.isNotBlank()) DetailInfoRow("Amount", bill.totalAmount)
                            if (bill.billNumber.isNotBlank()) DetailInfoRow("Bill No.", bill.billNumber)
                            if (bill.billDate.isNotBlank()) DetailInfoRow("Date", bill.billDate)
                            if (bill.tags.isNotBlank()) DetailInfoRow("Tags", bill.tags)
                            if (bill.notes.isNotBlank()) DetailInfoRow("Notes", bill.notes)
                        }
                    }
                }

                // Articles Header + Add Pics + Reorder Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Articles (${articles.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    if (!isReadOnly && onReorderArticlesClick != null && articles.size > 1) {
                        OutlinedButton(
                            onClick = onReorderArticlesClick,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("detail_reorder_articles_button")
                        ) {
                            Icon(
                                Icons.Rounded.SwapVert,
                                contentDescription = "Reorder article images",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Reorder", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (!isReadOnly) {
                        Button(
                            onClick = onAddArticlesClick,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("detail_add_articles_button")
                        ) {
                            Icon(
                                Icons.Rounded.AddAPhoto,
                                contentDescription = "Add article photos",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("+ Add Pics", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                // Multi-column Article Grid (shows up to 15+ article thumbnails clearly on one screen)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 430.dp)
                        .verticalScroll(rememberScrollState())
                        .testTag("detail_articles_vertical_column"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (articles.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No article thumbnails added yet. Tap \"+ Add Pics\" above to attach articles.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        articles.chunked(gridColumns).forEach { rowArticles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowArticles.forEach { article ->
                                    val bmp = rememberSmartBitmap(
                                        rawImage = article.imageBase64,
                                        maxDimension = 240,
                                        isThumbnail = true
                                    ).value
                                    Card(
                                        shape = RoundedCornerShape(10.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onClickArticle(article) }
                                            .testTag("detail_article_card_${article.id}")
                                    ) {
                                        Column {
                                            if (bmp != null) {
                                                val photoCount = remember(article.imageBase64, article.extraImagesBase64) {
                                                    article.allImagesBase64().size
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(54.dp)
                                                ) {
                                                    Image(
                                                        bitmap = bmp.asImageBitmap(),
                                                        contentDescription = article.title,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                    if (photoCount > 1) {
                                                        Surface(
                                                            shape = RoundedCornerShape(6.dp),
                                                            color = Color.Black.copy(alpha = 0.68f),
                                                            modifier = Modifier
                                                                .align(Alignment.BottomEnd)
                                                                .padding(3.dp)
                                                        ) {
                                                            Text(
                                                                text = "$photoCount",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = Color.White,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                            )
                                                        }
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
                                                footerTestTag = "detail_article_footer_${article.id}"
                                            )
                                        }
                                    }
                                }
                                repeat(gridColumns - rowArticles.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // Footer Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isReadOnly) {
                        TextButton(
                            onClick = onEditBill,
                            modifier = Modifier.testTag("detail_edit_bill_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit Bill")
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Button(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun ArticlePreviewDialog(
    article: BillArticlePhoto,
    availableCategories: List<String>,
    availableParties: List<String> = emptyList(),
    onAddParty: ((String) -> Unit)? = null,
    onEditParty: ((oldValue: String, newValue: String) -> Unit)? = null,
    availableTags: List<String> = emptyList(),
    onAddTag: ((String) -> Unit)? = null,
    onEditTag: ((oldValue: String, newValue: String) -> Unit)? = null,
    onAddCategory: ((String) -> Unit)? = null,
    onEditCategory: ((oldValue: String, newValue: String) -> Unit)? = null,
    onZoomPhoto: (Bitmap) -> Unit,
    onCropPhoto: (Bitmap) -> Unit,
    onCropPhotoAtIndex: ((index: Int, bitmap: Bitmap) -> Unit)? = null,
    onAddMorePhotos: (() -> Unit)? = null,
    onSaveUpdated: (BillArticlePhoto) -> Unit,
    onDelete: () -> Unit,
    isReadOnly: Boolean = false,
    onDismiss: () -> Unit
) {
    val allPhotosBase64 = remember(article.imageBase64, article.extraImagesBase64) {
        article.allImagesBase64()
    }
    var selectedPhotoIndex by remember(article.id, allPhotosBase64.size) { mutableIntStateOf(0) }
    val safeIndex = selectedPhotoIndex.coerceIn(0, (allPhotosBase64.size - 1).coerceAtLeast(0))
    val activeBase64 = allPhotosBase64.getOrNull(safeIndex) ?: article.imageBase64
    val bmp = rememberSmartBitmap(
        rawImage = activeBase64,
        maxDimension = 0,
        isThumbnail = false
    ).value
    var isEditing by remember(article.id) { mutableStateOf(false) }

    if (isEditing && !isReadOnly) {
        ArticleMetadataEditDialog(
            dialogTitle = "Edit Article Details",
            bitmap = bmp,
            photosBase64 = allPhotosBase64,
            initialName = article.title,
            initialPartyName = article.partyName,
            initialPrice = article.price,
            initialQuantity = article.quantity,
            initialPurchase = article.purchase,
            initialProfitPercentage = article.profitPercentage,
            initialCategory = article.category,
            initialTags = article.tags,
            initialNotes = article.notes,
            initialPiecesLeft = article.piecesLeft,
            initialPiecesLeftDate = article.piecesLeftDate,
            initialPiecesLeftHistory = article.piecesLeftHistory,
            availableCategories = availableCategories,
            availableParties = availableParties,
            onAddParty = onAddParty,
            onEditParty = onEditParty,
            availableTags = availableTags,
            onAddTag = onAddTag,
            onEditTag = onEditTag,
            onAddCategory = onAddCategory,
            onEditCategory = onEditCategory,
            onCropClick = if (bmp != null) {
                {
                    if (onCropPhotoAtIndex != null) onCropPhotoAtIndex(safeIndex, bmp) else onCropPhoto(bmp)
                }
            } else {
                null
            },
            onCropPhotoAtIndex = onCropPhotoAtIndex,
            onAddMorePhotosClick = onAddMorePhotos,
            onSave = { meta, updatedPhotos ->
                val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(
                    updatedPhotos.ifEmpty { allPhotosBase64 }
                )
                onSaveUpdated(
                    article.copy(
                        title = meta.name.ifBlank { "Article" },
                        partyName = meta.partyName,
                        price = meta.price,
                        quantity = meta.quantity,
                        purchase = meta.purchase,
                        profitPercentage = meta.profitPercentage,
                        category = meta.category.ifBlank { article.category },
                        tags = meta.tags,
                        notes = meta.notes,
                        piecesLeft = meta.piecesLeft,
                        piecesLeftDate = meta.piecesLeftDate,
                        piecesLeftHistory = meta.piecesLeftHistory,
                        imageBase64 = primaryImg,
                        extraImagesBase64 = extraImgs
                    )
                )
                isEditing = false
            },
            onDismiss = { isEditing = false }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("article_preview_dialog"),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = article.title.ifBlank { "Bill Article" },
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (allPhotosBase64.size > 1) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.padding(end = if (!isReadOnly) 4.dp else 0.dp)
                    ) {
                        Text(
                            text = "${safeIndex + 1}/${allPhotosBase64.size} photos",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (!isReadOnly) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_article_button")
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remove article from bill")
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (bmp != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onZoomPhoto(bmp) }
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = article.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 160.dp, max = 260.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        if (allPhotosBase64.size > 1) {
                            if (safeIndex > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .padding(6.dp)
                                        .size(32.dp)
                                        .clickable { selectedPhotoIndex = (safeIndex - 1).coerceAtLeast(0) }
                                        .testTag("article_preview_prev_photo")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous photo", tint = Color.White)
                                    }
                                }
                            }
                            if (safeIndex < allPhotosBase64.lastIndex) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .padding(6.dp)
                                        .size(32.dp)
                                        .clickable { selectedPhotoIndex = (safeIndex + 1).coerceAtMost(allPhotosBase64.lastIndex) }
                                        .testTag("article_preview_next_photo")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next photo", tint = Color.White)
                                    }
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom article", tint = Color.White, modifier = Modifier.size(14.dp))
                                Text("Zoom", color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                if (allPhotosBase64.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allPhotosBase64.forEachIndexed { idx, b64 ->
                            val thumbBmp = rememberSmartBitmap(
                                rawImage = b64,
                                maxDimension = 160,
                                isThumbnail = true
                            ).value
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
                                    .testTag("article_preview_thumb_$idx")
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
                if (!isReadOnly && onAddMorePhotos != null) {
                    OutlinedButton(
                        onClick = onAddMorePhotos,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("article_preview_add_more_photos_button")
                    ) {
                        Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add More Photos to Article")
                    }
                }
                ImageMetadataDetailCard(
                    name = article.title,
                    partyName = article.partyName,
                    price = article.price,
                    purchase = article.purchase,
                    profitPercentage = article.profitPercentage,
                    category = article.category,
                    tags = article.tags,
                    notes = article.notes,
                    quantity = article.quantity,
                    piecesLeft = article.piecesLeft,
                    piecesLeftDate = article.piecesLeftDate,
                    piecesLeftHistory = resolvePiecesLeftHistory(
                        article.piecesLeftHistory,
                        article.piecesLeft,
                        article.piecesLeftDate
                    ),
                    onPiecesLeftHistoryChange = if (!isReadOnly) {
                        { updated ->
                            val (snapPieces, snapDate) = latestPiecesSnapshot(updated)
                            onSaveUpdated(
                                article.copy(
                                    piecesLeft = snapPieces,
                                    piecesLeftDate = snapDate,
                                    piecesLeftHistory = updated
                                )
                            )
                        }
                    } else {
                        null
                    }
                )
            }
        },
        confirmButton = {
            if (!isReadOnly) {
                Button(
                    onClick = { isEditing = true },
                    modifier = Modifier.testTag("edit_article_metadata_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit Details")
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("Close")
                }
            }
        },
        dismissButton = {
            if (!isReadOnly) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (bmp != null) {
                        TextButton(
                            onClick = {
                                if (onCropPhotoAtIndex != null) onCropPhotoAtIndex(safeIndex, bmp) else onCropPhoto(bmp)
                            }
                        ) {
                            Icon(Icons.Rounded.CropRotate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Crop")
                        }
                    }
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
            }
        }
    )
}

@Composable
private fun ArticleMetadataEditDialog(
    dialogTitle: String,
    bitmap: Bitmap?,
    photosBase64: List<String> = emptyList(),
    initialName: String,
    initialPartyName: String,
    initialPrice: String,
    initialQuantity: String = "",
    initialPurchase: String,
    initialProfitPercentage: String = "",
    initialCategory: String,
    initialTags: String,
    initialNotes: String,
    initialPiecesLeft: String = "",
    initialPiecesLeftDate: String = "",
    initialPiecesLeftHistory: List<PiecesLeftEntry> = emptyList(),
    availableCategories: List<String>,
    availableParties: List<String> = emptyList(),
    onAddParty: ((String) -> Unit)? = null,
    onEditParty: ((oldValue: String, newValue: String) -> Unit)? = null,
    availableTags: List<String> = emptyList(),
    onAddTag: ((String) -> Unit)? = null,
    onEditTag: ((oldValue: String, newValue: String) -> Unit)? = null,
    onAddCategory: ((String) -> Unit)? = null,
    onEditCategory: ((oldValue: String, newValue: String) -> Unit)? = null,
    onCropClick: (() -> Unit)?,
    onCropPhotoAtIndex: ((index: Int, bitmap: Bitmap) -> Unit)? = null,
    onAddMorePhotosClick: (() -> Unit)? = null,
    onSave: (ImageMetadataDraft, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var partyName by remember { mutableStateOf(initialPartyName) }
    var price by remember { mutableStateOf(initialPrice) }
    var quantity by remember { mutableStateOf(initialQuantity) }
    var purchase by remember { mutableStateOf(initialPurchase) }
    var profitPercentage by remember {
        mutableStateOf(
            initialProfitPercentage.ifBlank {
                computeProfitPercentage(initialPrice, initialPurchase)
            }
        )
    }
    var profitEditedManually by remember {
        mutableStateOf(
            initialProfitPercentage.isNotBlank() &&
                initialProfitPercentage.trim() != computeProfitPercentage(initialPrice, initialPurchase)
        )
    }
    var category by remember { mutableStateOf(initialCategory) }
    var tags by remember { mutableStateOf(initialTags) }
    var notes by remember { mutableStateOf(initialNotes) }
    var piecesLeft by remember { mutableStateOf(initialPiecesLeft) }
    var piecesLeftDate by remember { mutableStateOf(initialPiecesLeftDate) }
    var piecesLeftHistory by remember(initialPiecesLeftHistory, initialPiecesLeft, initialPiecesLeftDate) {
        mutableStateOf(
            resolvePiecesLeftHistory(
                initialPiecesLeftHistory,
                initialPiecesLeft,
                initialPiecesLeftDate
            )
        )
    }
    var editablePhotos by remember(photosBase64) { mutableStateOf(photosBase64) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (editablePhotos.isNotEmpty() && onAddMorePhotosClick != null) {
                    ProductPhotosEditorSection(
                        photosBase64 = editablePhotos,
                        onCropPhotoAt = { idx, bmpToCrop ->
                            if (onCropPhotoAtIndex != null) {
                                onCropPhotoAtIndex(idx, bmpToCrop)
                            } else {
                                onCropClick?.invoke()
                            }
                        },
                        onRemovePhotoAt = { idx ->
                            if (editablePhotos.size > 1 && idx in editablePhotos.indices) {
                                editablePhotos = editablePhotos.toMutableList().also { it.removeAt(idx) }
                            }
                        },
                        onAddMorePhotosClick = onAddMorePhotosClick,
                        cropButtonTag = "article_edit_crop_button",
                        addMoreButtonTag = "article_edit_add_more_photos_button",
                        removeButtonTag = "article_edit_remove_photo_button"
                    )
                } else if (bitmap != null && onCropClick != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        OutlinedButton(onClick = onCropClick, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.CropRotate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Crop / Edit Photo")
                        }
                    }
                }
                ImageMetadataFormFields(
                    name = name,
                    onNameChange = { name = it },
                    partyName = partyName,
                    onPartyNameChange = { partyName = it },
                    price = price,
                    onPriceChange = { newPrice ->
                        price = newPrice
                        if (!profitEditedManually) {
                            profitPercentage = computeProfitPercentage(newPrice, purchase)
                        }
                    },
                    purchase = purchase,
                    onPurchaseChange = { newPurchase ->
                        purchase = newPurchase
                        if (!profitEditedManually) {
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
                    nameLabel = "1. Name (e.g. Anarkali Suit)",
                    quantity = quantity,
                    onQuantityChange = { quantity = it },
                    profitPercentage = profitPercentage,
                    onProfitPercentageChange = { newProfit ->
                        profitPercentage = newProfit
                        val autoVal = computeProfitPercentage(price, purchase)
                        profitEditedManually = newProfit.isNotBlank() && newProfit.trim() != autoVal
                    },
                    piecesLeft = piecesLeft,
                    onPiecesLeftChange = { piecesLeft = it },
                    piecesLeftDate = piecesLeftDate,
                    onPiecesLeftDateChange = { piecesLeftDate = it },
                    piecesLeftHistory = piecesLeftHistory,
                    onPiecesLeftHistoryChange = { piecesLeftHistory = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalHistory = finalizePiecesLeftHistory(
                        existingHistory = piecesLeftHistory,
                        legacyPiecesLeft = "",
                        legacyPiecesLeftDate = "",
                        currentPiecesLeft = piecesLeft,
                        currentPiecesLeftDate = piecesLeftDate
                    )
                    val (snapPieces, snapDate) = latestPiecesSnapshot(finalHistory, piecesLeft, piecesLeftDate)
                    onSave(
                        ImageMetadataDraft(
                            name = name.trim(),
                            partyName = partyName.trim(),
                            price = price.trim(),
                            purchase = purchase.trim(),
                            profitPercentage = profitPercentage.trim(),
                            category = category.trim(),
                            tags = tags.trim(),
                            notes = notes.trim(),
                            quantity = quantity.trim(),
                            piecesLeft = snapPieces,
                            piecesLeftDate = snapDate,
                            piecesLeftHistory = finalHistory
                        ),
                        editablePhotos
                    )
                },
                modifier = Modifier.testTag("confirm_save_article_metadata_button")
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
fun ReorderBillArticlesDialog(
    billTitle: String,
    articles: List<BillArticlePhoto>,
    onSaveOrder: (List<BillArticlePhoto>) -> Unit,
    onDismiss: () -> Unit
) {
    var orderedArticles by remember(articles) { mutableStateOf(articles) }

    fun moveItem(index: Int, direction: Int) {
        val target = index + direction
        if (index !in orderedArticles.indices || target !in orderedArticles.indices) return
        val mutable = orderedArticles.toMutableList()
        val moved = mutable.removeAt(index)
        mutable.add(target, moved)
        orderedArticles = mutable
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("reorder_articles_dialog"),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Reorder Article Images",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Arrange thumbnails for \"${billTitle.ifBlank { "Shop Bill" }}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                orderedArticles.forEachIndexed { idx, article ->
                    val bmp = rememberSmartBitmap(
                        rawImage = article.imageBase64,
                        maxDimension = 140,
                        isThumbnail = true
                    ).value
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reorder_article_row_${article.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = article.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = article.title.ifBlank { "Article ${idx + 1}" },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val resolvedProfit = resolveDisplayProfitPercentage(
                                    explicitProfit = article.profitPercentage,
                                    price = article.price,
                                    purchase = article.purchase
                                )
                                val sub = listOfNotNull(
                                    article.quantity.takeIf { it.isNotBlank() }?.let { "Qty: $it" },
                                    article.purchase.takeIf { it.isNotBlank() }?.let { "Pur: $it" },
                                    resolvedProfit.takeIf { it.isNotBlank() }?.let { "Profit: $it" },
                                    article.price.takeIf { it.isNotBlank() }?.let { "Price: $it" },
                                    formatPiecesLeftSummary(article.piecesLeft, article.piecesLeftDate).takeIf { it.isNotBlank() }
                                ).joinToString(" • ")
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = { moveItem(idx, -1) },
                                enabled = idx > 0,
                                modifier = Modifier.testTag("reorder_article_up_${article.id}")
                            ) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = "Move ${article.title.ifBlank { "article" }} up"
                                )
                            }
                            IconButton(
                                onClick = { moveItem(idx, 1) },
                                enabled = idx < orderedArticles.lastIndex,
                                modifier = Modifier.testTag("reorder_article_down_${article.id}")
                            ) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Move ${article.title.ifBlank { "article" }} down"
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveOrder(orderedArticles) },
                modifier = Modifier.testTag("confirm_reorder_articles_button")
            ) {
                Text("Save Order")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
