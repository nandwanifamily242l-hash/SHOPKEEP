package com.example.ui.checklist

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CategorySortHelper
import com.example.data.model.ChecklistItemSortOption
import com.example.ui.components.ImageUtils
import com.example.ui.components.rememberSmartBitmap

data class ReorderableChecklistEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val imageBase64: String,
    val price: String,
    val orderIndex: Int,
    val createdAt: Long,
    val isChecked: Boolean
)

@Composable
fun ReorderChecklistItemsDialog(
    categoryName: String,
    entries: List<ReorderableChecklistEntry>,
    onSaveOrder: (List<ReorderableChecklistEntry>) -> Unit,
    onDismiss: () -> Unit
) {
    var orderedEntries by remember(entries) { mutableStateOf(entries) }

    fun moveEntry(index: Int, direction: Int) {
        val target = index + direction
        if (index !in orderedEntries.indices || target !in orderedEntries.indices) return
        val mutable = orderedEntries.toMutableList()
        val moved = mutable.removeAt(index)
        mutable.add(target, moved)
        orderedEntries = mutable
    }

    fun applyQuickSort(option: ChecklistItemSortOption) {
        orderedEntries = CategorySortHelper.sortItemsByOption(
            items = orderedEntries,
            sortOption = option,
            titleOf = { it.title },
            priceOf = { it.price },
            orderIndexOf = { it.orderIndex },
            createdAtOf = { it.createdAt }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("reorder_checklist_items_dialog"),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Reorder & Sort Photos / Items",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "\"$categoryName\" • ${orderedEntries.size} item(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Quick Sort:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { applyQuickSort(ChecklistItemSortOption.NAME_ASC) },
                        label = { Text("A -> Z") },
                        modifier = Modifier.height(30.dp).testTag("quick_sort_asc_button")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { applyQuickSort(ChecklistItemSortOption.NAME_DESC) },
                        label = { Text("Z -> A") },
                        modifier = Modifier.height(30.dp).testTag("quick_sort_desc_button")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { applyQuickSort(ChecklistItemSortOption.NEWEST) },
                        label = { Text("Newest") },
                        modifier = Modifier.height(30.dp).testTag("quick_sort_newest_button")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { applyQuickSort(ChecklistItemSortOption.OLDEST) },
                        label = { Text("Oldest") },
                        modifier = Modifier.height(30.dp).testTag("quick_sort_oldest_button")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { applyQuickSort(ChecklistItemSortOption.PRICE_LOW_HIGH) },
                        label = { Text("Price Low -> High") },
                        modifier = Modifier.height(30.dp).testTag("quick_sort_price_asc_button")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { applyQuickSort(ChecklistItemSortOption.PRICE_HIGH_LOW) },
                        label = { Text("Price High -> Low") },
                        modifier = Modifier.height(30.dp).testTag("quick_sort_price_desc_button")
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            orderedEntries = orderedEntries.sortedWith(
                                compareByDescending<ReorderableChecklistEntry> { it.imageBase64.isNotBlank() }
                                    .thenComparator { a, b -> CategorySortHelper.compareNaturally(a.title, b.title) }
                            )
                        },
                        label = { Text("Photos First") },
                        modifier = Modifier.height(30.dp).testTag("quick_sort_photos_first_button")
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    orderedEntries.forEachIndexed { idx, entry ->
                        val bmp = rememberSmartBitmap(
                            rawImage = entry.imageBase64,
                            maxDimension = 140,
                            isThumbnail = true
                        ).value
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reorder_checklist_row_${entry.id}")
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
                                        contentDescription = entry.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.CheckBox,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.title.ifBlank { "Item ${idx + 1}" },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (entry.subtitle.isNotBlank()) {
                                        Text(
                                            text = entry.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { moveEntry(idx, -1) },
                                    enabled = idx > 0,
                                    modifier = Modifier.testTag("reorder_checklist_item_up_${entry.id}")
                                ) {
                                    Icon(
                                        Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "Move ${entry.title.ifBlank { "item" }} up"
                                    )
                                }
                                IconButton(
                                    onClick = { moveEntry(idx, 1) },
                                    enabled = idx < orderedEntries.lastIndex,
                                    modifier = Modifier.testTag("reorder_checklist_item_down_${entry.id}")
                                ) {
                                    Icon(
                                        Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Move ${entry.title.ifBlank { "item" }} down"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveOrder(orderedEntries) },
                modifier = Modifier.testTag("confirm_save_checklist_order_button")
            ) {
                Text("Save Order")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
