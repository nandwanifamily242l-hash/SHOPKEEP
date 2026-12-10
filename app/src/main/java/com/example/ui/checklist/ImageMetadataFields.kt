package com.example.ui.checklist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PiecesLeftEntry
import com.example.data.model.appendPiecesLeftEntryIfChanged
import com.example.data.model.computeProfitPercentage
import com.example.data.model.deletePiecesLeftHistoryEntry
import com.example.data.model.latestPiecesSnapshot
import com.example.data.model.resolveDisplayProfitPercentage
import com.example.data.model.resolvePiecesLeftHistory
import com.example.data.model.upsertPiecesLeftHistoryEntry
import com.example.ui.components.EditableOptionDropdownField
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

data class ImageMetadataDraft(
    val name: String = "",
    val sharedName: String = "",
    val partyName: String = "",
    val price: String = "",
    val purchase: String = "",
    val profitPercentage: String = "",
    val category: String = "",
    val tags: String = "",
    val notes: String = "",
    val quantity: String = "",
    val piecesLeft: String = "",
    val piecesLeftDate: String = "",
    val piecesLeftHistory: List<PiecesLeftEntry> = emptyList()
)

fun formatTodayStockDate(): String =
    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())

fun formatStockDateFromMillis(millis: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    formatter.timeZone = TimeZone.getTimeZone("UTC")
    return formatter.format(Date(millis))
}

fun formatPiecesLeftSummary(
    piecesLeft: String,
    piecesLeftDate: String
): String {
    val qty = piecesLeft.trim()
    val date = piecesLeftDate.trim()
    return when {
        qty.isNotBlank() && date.isNotBlank() -> "Left: $qty ($date)"
        qty.isNotBlank() -> "Left: $qty"
        date.isNotBlank() -> "Date: $date"
        else -> ""
    }
}

fun buildCompactPhotoSubtitle(
    partyName: String = "",
    price: String = "",
    purchase: String = "",
    profitPercentage: String = "",
    tags: String = "",
    quantity: String = "",
    notes: String = "",
    piecesLeft: String = "",
    piecesLeftDate: String = ""
): String {
    val parts = mutableListOf<String>()
    if (partyName.isNotBlank()) parts.add(partyName.trim())
    if (price.isNotBlank()) parts.add("Price: ${price.trim()}")
    if (quantity.isNotBlank()) parts.add("Qty: ${quantity.trim()}")
    if (purchase.isNotBlank()) parts.add("Pur: ${purchase.trim()}")
    val resolvedProfit = resolveDisplayProfitPercentage(profitPercentage, price, purchase)
    if (resolvedProfit.isNotBlank()) parts.add("Profit: $resolvedProfit")
    val piecesSummary = formatPiecesLeftSummary(piecesLeft, piecesLeftDate)
    if (piecesSummary.isNotBlank()) parts.add(piecesSummary)
    if (tags.isNotBlank()) parts.add("#${tags.trim()}")
    if (notes.isNotBlank()) parts.add(notes.trim())
    return parts.joinToString(" • ")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImageFooterDetails(
    title: String,
    modifier: Modifier = Modifier,
    category: String = "",
    partyName: String = "",
    price: String = "",
    purchase: String = "",
    profitPercentage: String = "",
    quantity: String = "",
    piecesLeft: String = "",
    piecesLeftDate: String = "",
    tags: String = "",
    notes: String = "",
    extraBadge: String = "",
    isSelected: Boolean = false,
    compact: Boolean = false,
    separateMetricLines: Boolean = false,
    collapsible: Boolean = true,
    initiallyExpanded: Boolean = true,
    footerTestTag: String = "",
    onBodyClick: (() -> Unit)? = null,
    trailingActions: (@Composable () -> Unit)? = null
) {
    val resolvedProfit = resolveDisplayProfitPercentage(profitPercentage, price, purchase)
    val piecesSummary = formatPiecesLeftSummary(piecesLeft, piecesLeftDate)
    val metricsLine = if (separateMetricLines) {
        ""
    } else {
        buildCompactPhotoSubtitle(
            price = price,
            quantity = quantity,
            purchase = purchase,
            profitPercentage = resolvedProfit,
            piecesLeft = piecesLeft,
            piecesLeftDate = piecesLeftDate
        )
    }
    val hasMetricDetails = if (separateMetricLines) {
        quantity.isNotBlank() ||
            price.isNotBlank() ||
            purchase.isNotBlank() ||
            resolvedProfit.isNotBlank() ||
            piecesSummary.isNotBlank()
    } else {
        metricsLine.isNotBlank()
    }
    val hasCollapsibleDetails = category.isNotBlank() ||
        partyName.isNotBlank() ||
        extraBadge.isNotBlank() ||
        hasMetricDetails ||
        tags.isNotBlank() ||
        notes.isNotBlank() ||
        trailingActions != null

    var isExpanded by rememberSaveable(initiallyExpanded) { mutableStateOf(initiallyExpanded) }
    val showExpandedBody = !collapsible || !hasCollapsibleDetails || isExpanded

    val containerModifier = modifier
        .fillMaxWidth()
        .then(if (footerTestTag.isNotBlank()) Modifier.testTag(footerTestTag) else Modifier)

    val bodyStyle = if (compact) {
        MaterialTheme.typography.labelSmall.copy(
            fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp),
            lineHeight = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp)
        )
    } else {
        MaterialTheme.typography.labelSmall
    }

    Column(
        modifier = containerModifier
            .background(
                if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLowest
                }
            )
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) 5.dp else 9.dp,
                    vertical = if (compact) 4.dp else 7.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 4.dp)
        ) {
            val headerToggleModifier = if (collapsible && hasCollapsibleDetails) {
                Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .then(
                        if (footerTestTag.isNotBlank()) Modifier.testTag("${footerTestTag}_toggle")
                        else Modifier
                    )
            } else {
                Modifier.fillMaxWidth()
            }
            Row(
                modifier = headerToggleModifier,
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title.ifBlank { "Photo Note" },
                    style = if (compact) bodyStyle else MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (showExpandedBody) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.weight(1f)
                )
                if (collapsible && hasCollapsibleDetails) {
                    Icon(
                        imageVector = if (isExpanded) {
                            Icons.Rounded.KeyboardArrowUp
                        } else {
                            Icons.Rounded.KeyboardArrowDown
                        },
                        contentDescription = if (isExpanded) "Collapse footer" else "Expand footer",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(if (compact) 16.dp else 20.dp)
                    )
                }
            }

            if (hasCollapsibleDetails) {
                AnimatedVisibility(
                    visible = showExpandedBody,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (onBodyClick != null) Modifier.clickable { onBodyClick() }
                                else Modifier
                            ),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 4.dp)
                    ) {
                        if (category.isNotBlank() || partyName.isNotBlank() || extraBadge.isNotBlank()) {
                            if (compact) {
                                val badgeSummary = listOfNotNull(
                                    category.trim().takeIf { it.isNotEmpty() },
                                    partyName.trim().takeIf { it.isNotEmpty() }?.let { "Party: $it" },
                                    extraBadge.trim().takeIf { it.isNotEmpty() }
                                ).joinToString(" • ")
                                if (badgeSummary.isNotBlank()) {
                                    Text(
                                        text = badgeSummary,
                                        style = bodyStyle,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            } else {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (category.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        ) {
                                            Text(
                                                text = category.trim(),
                                                style = bodyStyle,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (partyName.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                                        ) {
                                            Text(
                                                text = "Party: ${partyName.trim()}",
                                                style = bodyStyle,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (extraBadge.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                        ) {
                                            Text(
                                                text = extraBadge.trim(),
                                                style = bodyStyle,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (separateMetricLines) {
                            if (quantity.isNotBlank()) {
                                Text(
                                    text = "Qty: ${quantity.trim()}",
                                    style = bodyStyle,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            val pricePurLine = listOfNotNull(
                                price.trim().takeIf { it.isNotEmpty() }?.let { "Price: $it" },
                                purchase.trim().takeIf { it.isNotEmpty() }?.let { "Pur: $it" }
                            ).joinToString(" • ")
                            if (pricePurLine.isNotBlank()) {
                                Text(
                                    text = pricePurLine,
                                    style = bodyStyle,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (resolvedProfit.isNotBlank()) {
                                Text(
                                    text = "Profit: $resolvedProfit",
                                    style = bodyStyle,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            if (piecesSummary.isNotBlank()) {
                                Text(
                                    text = piecesSummary,
                                    style = bodyStyle,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        } else if (metricsLine.isNotBlank()) {
                            Text(
                                text = metricsLine,
                                style = bodyStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (tags.isNotBlank()) {
                            Text(
                                text = "#${tags.trim()}",
                                style = bodyStyle,
                                fontWeight = FontWeight.Medium,
                                maxLines = if (compact) 1 else Int.MAX_VALUE,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        if (notes.isNotBlank()) {
                            Text(
                                text = notes.trim(),
                                style = bodyStyle,
                                maxLines = if (compact) 2 else Int.MAX_VALUE,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (trailingActions != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                trailingActions()
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ImageMetadataFormFields(
    name: String,
    onNameChange: (String) -> Unit,
    partyName: String,
    onPartyNameChange: (String) -> Unit,
    price: String,
    onPriceChange: (String) -> Unit,
    purchase: String,
    onPurchaseChange: (String) -> Unit,
    category: String,
    onCategoryChange: (String) -> Unit,
    tags: String,
    onTagsChange: (String) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
    availableCategories: List<String> = emptyList(),
    availableParties: List<String> = emptyList(),
    onAddParty: ((String) -> Unit)? = null,
    onEditParty: ((oldValue: String, newValue: String) -> Unit)? = null,
    availableTags: List<String> = emptyList(),
    onAddTag: ((String) -> Unit)? = null,
    onEditTag: ((oldValue: String, newValue: String) -> Unit)? = null,
    onAddCategory: ((String) -> Unit)? = null,
    onEditCategory: ((oldValue: String, newValue: String) -> Unit)? = null,
    nameLabel: String = "1. Name",
    quantity: String = "",
    onQuantityChange: ((String) -> Unit)? = null,
    profitPercentage: String = "",
    onProfitPercentageChange: ((String) -> Unit)? = null,
    piecesLeft: String = "",
    onPiecesLeftChange: ((String) -> Unit)? = null,
    piecesLeftDate: String = "",
    onPiecesLeftDateChange: ((String) -> Unit)? = null,
    piecesLeftHistory: List<PiecesLeftEntry> = emptyList(),
    onPiecesLeftHistoryChange: ((List<PiecesLeftEntry>) -> Unit)? = null,
    nameTestTag: String = "photo_title_input",
    categoryTestTag: String = "photo_category_input",
    sharedName: String = "",
    onSharedNameChange: ((String) -> Unit)? = null,
    sharedNameLabel: String = "Shared Name (for Shared Board)",
    showNameField: Boolean = true,
    sharedNameTestTag: String = "photo_shared_name_input"
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var dateManuallyCleared by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showNameField) {
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                label = { Text(nameLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag(nameTestTag)
            )
        }
        if (onSharedNameChange != null) {
            OutlinedTextField(
                value = sharedName,
                onValueChange = onSharedNameChange,
                label = { Text(sharedNameLabel) },
                placeholder = { Text("Enter name to show in Shared Board") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag(sharedNameTestTag)
            )
        }
        EditableOptionDropdownField(
            value = partyName,
            onValueChange = onPartyNameChange,
            label = "2. Party Name",
            entityLabel = "Party Name",
            options = availableParties,
            testTag = "photo_party_name_input",
            isMultiToken = false,
            onAddOption = onAddParty,
            onEditOption = onEditParty
        )
        OutlinedTextField(
            value = price,
            onValueChange = onPriceChange,
            label = { Text("3. Price") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("photo_price_input")
        )
        if (onQuantityChange != null) {
            OutlinedTextField(
                value = quantity,
                onValueChange = onQuantityChange,
                label = { Text("Quantity (e.g. 6 pcs, 2 sets)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("photo_quantity_input")
            )
        }
        OutlinedTextField(
            value = purchase,
            onValueChange = onPurchaseChange,
            label = { Text("4. Purchase") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("photo_purchase_input")
        )
        if (onProfitPercentageChange != null) {
            val autoCalculated = computeProfitPercentage(price, purchase)
            OutlinedTextField(
                value = profitPercentage,
                onValueChange = onProfitPercentageChange,
                label = { Text("Profit Percentage (e.g. 25%)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("photo_profit_percentage_input")
            )
            if (autoCalculated.isNotBlank() && profitPercentage.trim() != autoCalculated) {
                Text(
                    text = "Calculated from Price & Purchase: $autoCalculated (tap to apply)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clickable { onProfitPercentageChange(autoCalculated) }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("apply_calculated_profit_button")
                )
            }
        }
        if (availableCategories.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableCategories.forEach { catOption ->
                    FilterChip(
                        selected = category.equals(catOption, ignoreCase = true),
                        onClick = { onCategoryChange(catOption) },
                        label = { Text(catOption) }
                    )
                }
            }
        }
        EditableOptionDropdownField(
            value = category,
            onValueChange = onCategoryChange,
            label = "5. Category",
            entityLabel = "Category",
            options = availableCategories,
            testTag = categoryTestTag,
            isMultiToken = false,
            onAddOption = onAddCategory,
            onEditOption = onEditCategory
        )
        EditableOptionDropdownField(
            value = tags,
            onValueChange = onTagsChange,
            label = "6. Tags",
            entityLabel = "Tag",
            placeholder = "Select or type comma-separated tags",
            options = availableTags,
            testTag = "photo_tags_input",
            isMultiToken = true,
            onAddOption = onAddTag,
            onEditOption = onEditTag
        )
        OutlinedTextField(
            value = notes,
            onValueChange = onNotesChange,
            label = { Text("7. Notes") },
            modifier = Modifier.fillMaxWidth().testTag("photo_notes_input")
        )
        if (onPiecesLeftChange != null || onPiecesLeftDateChange != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onPiecesLeftChange != null) {
                    OutlinedTextField(
                        value = piecesLeft,
                        onValueChange = { newValue ->
                            onPiecesLeftChange(newValue)
                            if (piecesLeft.isBlank() &&
                                newValue.isNotBlank() &&
                                piecesLeftDate.isBlank() &&
                                !dateManuallyCleared &&
                                onPiecesLeftDateChange != null
                            ) {
                                onPiecesLeftDateChange(formatTodayStockDate())
                            }
                        },
                        label = { Text("Pieces Left") },
                        placeholder = { Text("e.g. 25") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("photo_pieces_left_input")
                    )
                }
                if (onPiecesLeftDateChange != null) {
                    OutlinedTextField(
                        value = piecesLeftDate,
                        onValueChange = { newDate ->
                            dateManuallyCleared = newDate.isBlank()
                            onPiecesLeftDateChange(newDate)
                        },
                        label = { Text("Stock Date") },
                        placeholder = { Text("e.g. 05/11/2026") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier.testTag("photo_date_picker_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = "Pick stock date"
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("photo_pieces_left_date_input")
                    )
                }
            }
            if (onPiecesLeftDateChange != null) {
                val todayDate = remember { formatTodayStockDate() }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = piecesLeftDate.trim() == todayDate,
                        onClick = {
                            dateManuallyCleared = false
                            onPiecesLeftDateChange(todayDate)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Today,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Today ($todayDate)") },
                        modifier = Modifier.testTag("photo_date_today_chip")
                    )
                    if (onPiecesLeftHistoryChange != null) {
                        FilledTonalButton(
                            onClick = {
                                val resolvedDate = piecesLeftDate.trim().ifBlank {
                                    todayDate.also {
                                        dateManuallyCleared = false
                                        onPiecesLeftDateChange(it)
                                    }
                                }
                                val updated = appendPiecesLeftEntryIfChanged(
                                    history = piecesLeftHistory,
                                    piecesLeft = piecesLeft,
                                    piecesLeftDate = resolvedDate,
                                    todayDateProvider = ::formatTodayStockDate
                                )
                                onPiecesLeftHistoryChange(updated)
                            },
                            enabled = piecesLeft.isNotBlank() || piecesLeftDate.isNotBlank(),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("photo_pieces_add_entry_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add to Table", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (piecesLeft.isNotBlank() || piecesLeftDate.isNotBlank()) {
                        TextButton(
                            onClick = {
                                dateManuallyCleared = true
                                onPiecesLeftChange?.invoke("")
                                onPiecesLeftDateChange("")
                            },
                            modifier = Modifier.testTag("photo_pieces_clear_button")
                        ) {
                            Text("Clear")
                        }
                    }
                }
            }
            if (piecesLeftHistory.isNotEmpty()) {
                PiecesLeftHistoryTable(
                    entries = piecesLeftHistory,
                    onHistoryChange = if (onPiecesLeftHistoryChange != null) {
                        { updated ->
                            onPiecesLeftHistoryChange(updated)
                            val (latestPieces, latestDate) = latestPiecesSnapshot(updated)
                            onPiecesLeftChange?.invoke(latestPieces)
                            onPiecesLeftDateChange?.invoke(latestDate)
                        }
                    } else {
                        null
                    }
                )
            }
        }
    }

    if (showDatePicker && onPiecesLeftDateChange != null) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dateManuallyCleared = false
                            onPiecesLeftDateChange(formatStockDateFromMillis(millis))
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun PiecesLeftHistoryTable(
    entries: List<PiecesLeftEntry>,
    onHistoryChange: ((List<PiecesLeftEntry>) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var editingEntry by remember { mutableStateOf<PiecesLeftEntry?>(null) }
    var addingNewEntry by remember { mutableStateOf(false) }
    val cleanEntries = remember(entries) { resolvePiecesLeftHistory(entries) }

    if (cleanEntries.isEmpty() && onHistoryChange == null) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pieces_left_history_table"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Pieces Left History (${cleanEntries.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (onHistoryChange != null) {
                TextButton(
                    onClick = { addingNewEntry = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("add_pieces_history_row_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Row", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (cleanEntries.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No stock count entries yet. Add a date and pieces left to start tracking.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Date",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1.1f)
                        )
                        Text(
                            text = "Pieces Left",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(0.9f)
                        )
                        if (onHistoryChange != null) {
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(76.dp)
                            )
                        }
                    }

                    cleanEntries.forEachIndexed { index, entry ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                        val rowBg = if (index % 2 == 1) {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .padding(
                                    start = 12.dp,
                                    end = if (onHistoryChange != null) 4.dp else 12.dp,
                                    top = if (onHistoryChange != null) 4.dp else 8.dp,
                                    bottom = if (onHistoryChange != null) 4.dp else 8.dp
                                )
                                .testTag("pieces_history_row_$index"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = entry.date.ifBlank { "—" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1.1f)
                                    .testTag("pieces_history_date_$index")
                            )
                            Text(
                                text = entry.piecesLeft.ifBlank { "—" },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(0.9f)
                                    .testTag("pieces_history_count_$index")
                            )
                            if (onHistoryChange != null) {
                                Row(
                                    modifier = Modifier.width(76.dp),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { editingEntry = entry },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("edit_pieces_entry_$index")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit pieces entry ${entry.date}",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onHistoryChange(deletePiecesLeftHistoryEntry(cleanEntries, entry.id))
                                        },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("delete_pieces_entry_$index")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Delete pieces entry ${entry.date}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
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

    if (onHistoryChange != null) {
        editingEntry?.let { target ->
            EditPiecesLeftEntryDialog(
                dialogTitle = "Edit Stock Entry",
                initialDate = target.date,
                initialPiecesLeft = target.piecesLeft,
                onConfirm = { newDate, newPieces ->
                    val updated = upsertPiecesLeftHistoryEntry(
                        history = cleanEntries,
                        entryId = target.id,
                        newDate = newDate,
                        newPiecesLeft = newPieces,
                        todayDateProvider = ::formatTodayStockDate
                    )
                    onHistoryChange(updated)
                    editingEntry = null
                },
                onDismiss = { editingEntry = null }
            )
        }

        if (addingNewEntry) {
            EditPiecesLeftEntryDialog(
                dialogTitle = "Add Stock Entry",
                initialDate = formatTodayStockDate(),
                initialPiecesLeft = "",
                onConfirm = { newDate, newPieces ->
                    val updated = upsertPiecesLeftHistoryEntry(
                        history = cleanEntries,
                        entryId = UUID.randomUUID().toString(),
                        newDate = newDate,
                        newPiecesLeft = newPieces,
                        todayDateProvider = ::formatTodayStockDate
                    )
                    onHistoryChange(updated)
                    addingNewEntry = false
                },
                onDismiss = { addingNewEntry = false }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditPiecesLeftEntryDialog(
    dialogTitle: String,
    initialDate: String,
    initialPiecesLeft: String,
    onConfirm: (date: String, piecesLeft: String) -> Unit,
    onDismiss: () -> Unit
) {
    var entryDate by remember(initialDate) { mutableStateOf(initialDate) }
    var entryPieces by remember(initialPiecesLeft) { mutableStateOf(initialPiecesLeft) }
    var showPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("edit_pieces_entry_dialog"),
        title = { Text(dialogTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = entryDate,
                    onValueChange = { entryDate = it },
                    label = { Text("Date") },
                    placeholder = { Text("e.g. 05/11/2026") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = { showPicker = true },
                            modifier = Modifier.testTag("edit_entry_date_picker_button")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = "Pick entry date")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_entry_date_input")
                )
                OutlinedTextField(
                    value = entryPieces,
                    onValueChange = { entryPieces = it },
                    label = { Text("Pieces Left") },
                    placeholder = { Text("e.g. 20") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_entry_pieces_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(entryDate.trim(), entryPieces.trim()) },
                enabled = entryDate.isNotBlank() || entryPieces.isNotBlank(),
                modifier = Modifier.testTag("confirm_edit_pieces_entry_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showPicker) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            entryDate = formatStockDateFromMillis(millis)
                        }
                        showPicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
fun ImageMetadataDetailCard(
    name: String,
    partyName: String,
    price: String,
    purchase: String,
    category: String,
    tags: String,
    notes: String,
    quantity: String = "",
    profitPercentage: String = "",
    piecesLeft: String = "",
    piecesLeftDate: String = "",
    piecesLeftHistory: List<PiecesLeftEntry> = emptyList(),
    onPiecesLeftHistoryChange: ((List<PiecesLeftEntry>) -> Unit)? = null,
    modifier: Modifier = Modifier,
    sharedName: String = "",
    showNameField: Boolean = true,
    sharedNameLabel: String = "Shared Name"
) {
    val resolvedProfit = resolveDisplayProfitPercentage(profitPercentage, price, purchase)
    val effectiveHistory = remember(piecesLeftHistory, piecesLeft, piecesLeftDate) {
        resolvePiecesLeftHistory(piecesLeftHistory, piecesLeft, piecesLeftDate)
    }
    val (displayPieces, displayDate) = remember(effectiveHistory, piecesLeft, piecesLeftDate) {
        latestPiecesSnapshot(effectiveHistory, piecesLeft, piecesLeftDate)
    }
    val rows = buildList {
        if (showNameField) {
            add("1. Name" to name.ifBlank { "—" })
        }
        if (sharedName.isNotBlank()) {
            add(sharedNameLabel to sharedName)
        } else if (!showNameField) {
            add(sharedNameLabel to "—")
        }
        if (partyName.isNotBlank()) add("2. Party Name" to partyName)
        if (price.isNotBlank()) add("3. Price" to price)
        if (quantity.isNotBlank()) add("Quantity" to quantity)
        if (purchase.isNotBlank()) add("4. Purchase" to purchase)
        if (resolvedProfit.isNotBlank()) add("Profit Percentage" to resolvedProfit)
        if (category.isNotBlank()) add("5. Category" to category)
        if (tags.isNotBlank()) add("6. Tags" to tags)
        if (notes.isNotBlank()) add("7. Notes" to notes)
        if (displayPieces.isNotBlank()) add("Pieces Left" to displayPieces)
        if (displayDate.isNotBlank()) add("Stock Date" to displayDate)
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rows.forEach { (label, value) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
            }
        }
        if (effectiveHistory.isNotEmpty() || onPiecesLeftHistoryChange != null) {
            PiecesLeftHistoryTable(
                entries = effectiveHistory,
                onHistoryChange = onPiecesLeftHistoryChange
            )
        }
    }
}
