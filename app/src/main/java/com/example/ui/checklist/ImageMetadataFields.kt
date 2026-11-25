package com.example.ui.checklist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.computeProfitPercentage
import com.example.data.model.resolveDisplayProfitPercentage

data class ImageMetadataDraft(
    val name: String = "",
    val partyName: String = "",
    val price: String = "",
    val purchase: String = "",
    val profitPercentage: String = "",
    val category: String = "",
    val tags: String = "",
    val notes: String = "",
    val quantity: String = ""
)

fun buildCompactPhotoSubtitle(
    partyName: String = "",
    price: String = "",
    purchase: String = "",
    profitPercentage: String = "",
    tags: String = "",
    quantity: String = "",
    notes: String = ""
): String {
    val parts = mutableListOf<String>()
    if (partyName.isNotBlank()) parts.add(partyName.trim())
    if (price.isNotBlank()) parts.add("Price: ${price.trim()}")
    if (quantity.isNotBlank()) parts.add("Qty: ${quantity.trim()}")
    if (purchase.isNotBlank()) parts.add("Pur: ${purchase.trim()}")
    val resolvedProfit = resolveDisplayProfitPercentage(profitPercentage, price, purchase)
    if (resolvedProfit.isNotBlank()) parts.add("Profit: $resolvedProfit")
    if (tags.isNotBlank()) parts.add("#${tags.trim()}")
    if (notes.isNotBlank()) parts.add(notes.trim())
    return parts.joinToString(" • ")
}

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
    nameLabel: String = "1. Name",
    quantity: String = "",
    onQuantityChange: ((String) -> Unit)? = null,
    profitPercentage: String = "",
    onProfitPercentageChange: ((String) -> Unit)? = null,
    nameTestTag: String = "photo_title_input",
    categoryTestTag: String = "photo_category_input"
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text(nameLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag(nameTestTag)
        )
        OutlinedTextField(
            value = partyName,
            onValueChange = onPartyNameChange,
            label = { Text("2. Party Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("photo_party_name_input")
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
        OutlinedTextField(
            value = category,
            onValueChange = onCategoryChange,
            label = { Text("5. Category") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag(categoryTestTag)
        )
        OutlinedTextField(
            value = tags,
            onValueChange = onTagsChange,
            label = { Text("6. Tags") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("photo_tags_input")
        )
        OutlinedTextField(
            value = notes,
            onValueChange = onNotesChange,
            label = { Text("7. Notes") },
            modifier = Modifier.fillMaxWidth().testTag("photo_notes_input")
        )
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
    modifier: Modifier = Modifier
) {
    val resolvedProfit = resolveDisplayProfitPercentage(profitPercentage, price, purchase)
    val rows = buildList {
        add("1. Name" to name.ifBlank { "—" })
        if (partyName.isNotBlank()) add("2. Party Name" to partyName)
        if (price.isNotBlank()) add("3. Price" to price)
        if (quantity.isNotBlank()) add("Quantity" to quantity)
        if (purchase.isNotBlank()) add("4. Purchase" to purchase)
        if (resolvedProfit.isNotBlank()) add("Profit Percentage" to resolvedProfit)
        if (category.isNotBlank()) add("5. Category" to category)
        if (tags.isNotBlank()) add("6. Tags" to tags)
        if (notes.isNotBlank()) add("7. Notes" to notes)
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier.fillMaxWidth()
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
}
