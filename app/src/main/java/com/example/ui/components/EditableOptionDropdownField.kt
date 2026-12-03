package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CategorySortHelper

fun parseCommaSeparatedTokens(raw: String): List<String> =
    raw.split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }

fun toggleCommaToken(raw: String, token: String): String {
    val cleanToken = token.trim()
    if (cleanToken.isEmpty()) return raw
    val existing = parseCommaSeparatedTokens(raw)
    val alreadyPresent = existing.any { it.equals(cleanToken, ignoreCase = true) }
    val next = if (alreadyPresent) {
        existing.filterNot { it.equals(cleanToken, ignoreCase = true) }
    } else {
        existing + cleanToken
    }
    return next.joinToString(", ")
}

fun appendCommaTokenIfMissing(raw: String, token: String): String {
    val cleanToken = token.trim()
    if (cleanToken.isEmpty()) return raw
    val existing = parseCommaSeparatedTokens(raw)
    return if (existing.any { it.equals(cleanToken, ignoreCase = true) }) {
        existing.joinToString(", ")
    } else {
        (existing + cleanToken).joinToString(", ")
    }
}

fun replaceCommaToken(raw: String, oldToken: String, newToken: String): String {
    val cleanOld = oldToken.trim()
    val cleanNew = newToken.trim()
    if (cleanOld.isEmpty() || cleanNew.isEmpty()) return raw
    val updated = parseCommaSeparatedTokens(raw)
        .map { if (it.equals(cleanOld, ignoreCase = true)) cleanNew else it }
        .distinctBy { it.lowercase() }
    return updated.joinToString(", ")
}

private fun sanitizeOptionTagSuffix(option: String): String =
    option.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "opt" }

@Composable
fun EditableOptionDropdownField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    entityLabel: String,
    options: List<String>,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    testTag: String = "",
    isMultiToken: Boolean = false,
    onAddOption: ((String) -> Unit)? = null,
    onEditOption: ((oldValue: String, newValue: String) -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var addDraftText by remember { mutableStateOf("") }
    var editingOption by remember { mutableStateOf<String?>(null) }
    var editDraftText by remember { mutableStateOf("") }

    val localAddedOptions = remember { mutableStateListOf<String>() }
    val localRenamedMap = remember { mutableStateMapOf<String, String>() }

    val mergedOptions = remember(
        options,
        localAddedOptions.size,
        localRenamedMap.size,
        value
    ) {
        val rawCombined = buildList {
            options.forEach { raw ->
                val clean = raw.trim()
                if (clean.isNotEmpty()) {
                    add(localRenamedMap[clean.lowercase()] ?: clean)
                }
            }
            localAddedOptions.forEach { raw ->
                val clean = raw.trim()
                if (clean.isNotEmpty()) {
                    add(localRenamedMap[clean.lowercase()] ?: clean)
                }
            }
        }
        rawCombined
            .distinctBy { it.lowercase() }
            .sortedWith { a, b -> CategorySortHelper.compareNaturally(a, b) }
    }

    val selectedTokens = remember(value, isMultiToken) {
        if (isMultiToken) {
            parseCommaSeparatedTokens(value)
        } else {
            listOfNotNull(value.trim().takeIf { it.isNotEmpty() })
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = placeholder?.let { hint -> { Text(hint) } },
            singleLine = true,
            trailingIcon = {
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = if (testTag.isNotBlank()) {
                        Modifier.testTag("${testTag}_dropdown_toggle")
                    } else {
                        Modifier
                    }
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ArrowDropUp else Icons.Rounded.ArrowDropDown,
                        contentDescription = if (expanded) "Hide $entityLabel options" else "Show $entityLabel options"
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier)
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 240.dp, max = 360.dp)
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Add new $entityLabel",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add new $entityLabel",
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                onClick = {
                    expanded = false
                    addDraftText = if (!isMultiToken &&
                        value.isNotBlank() &&
                        mergedOptions.none { it.equals(value.trim(), ignoreCase = true) }
                    ) {
                        value.trim()
                    } else {
                        ""
                    }
                    showAddDialog = true
                },
                modifier = if (testTag.isNotBlank()) {
                    Modifier.testTag("${testTag}_add_new")
                } else {
                    Modifier
                }
            )

            if (mergedOptions.isNotEmpty()) {
                HorizontalDivider()
                mergedOptions.forEach { option ->
                    val isSelected = selectedTokens.any { it.equals(option, ignoreCase = true) }
                    DropdownMenuItem(
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            null
                        },
                        text = {
                            Text(
                                text = option,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    expanded = false
                                    editingOption = option
                                    editDraftText = option
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .then(
                                        if (testTag.isNotBlank()) {
                                            Modifier.testTag("${testTag}_edit_${sanitizeOptionTagSuffix(option)}")
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit $option",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        onClick = {
                            if (isMultiToken) {
                                onValueChange(toggleCommaToken(value, option))
                            } else {
                                onValueChange(option)
                            }
                            expanded = false
                        },
                        modifier = if (testTag.isNotBlank()) {
                            Modifier.testTag("${testTag}_option_${sanitizeOptionTagSuffix(option)}")
                        } else {
                            Modifier
                        }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            modifier = if (testTag.isNotBlank()) Modifier.testTag("${testTag}_add_dialog") else Modifier,
            title = { Text("Add New $entityLabel", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = addDraftText,
                        onValueChange = { addDraftText = it },
                        label = { Text(entityLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (testTag.isNotBlank()) {
                                    Modifier.testTag("${testTag}_add_dialog_input")
                                } else {
                                    Modifier
                                }
                            )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = addDraftText.trim()
                        if (trimmed.isNotEmpty()) {
                            if (localAddedOptions.none { it.equals(trimmed, ignoreCase = true) }) {
                                localAddedOptions.add(trimmed)
                            }
                            onAddOption?.invoke(trimmed)
                            val nextValue = if (isMultiToken) {
                                appendCommaTokenIfMissing(value, trimmed)
                            } else {
                                trimmed
                            }
                            onValueChange(nextValue)
                            showAddDialog = false
                        }
                    },
                    enabled = addDraftText.isNotBlank(),
                    modifier = if (testTag.isNotBlank()) {
                        Modifier.testTag("${testTag}_add_dialog_confirm")
                    } else {
                        Modifier
                    }
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingOption?.let { oldVal ->
        AlertDialog(
            onDismissRequest = { editingOption = null },
            modifier = if (testTag.isNotBlank()) Modifier.testTag("${testTag}_edit_dialog") else Modifier,
            title = { Text("Edit $entityLabel", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editDraftText,
                        onValueChange = { editDraftText = it },
                        label = { Text(entityLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (testTag.isNotBlank()) {
                                    Modifier.testTag("${testTag}_edit_dialog_input")
                                } else {
                                    Modifier
                                }
                            )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = editDraftText.trim()
                        if (trimmed.isNotEmpty()) {
                            localRenamedMap[oldVal.lowercase()] = trimmed
                            val existingIdx = localAddedOptions.indexOfFirst {
                                it.equals(oldVal, ignoreCase = true)
                            }
                            if (existingIdx >= 0) {
                                localAddedOptions[existingIdx] = trimmed
                            } else if (localAddedOptions.none { it.equals(trimmed, ignoreCase = true) }) {
                                localAddedOptions.add(trimmed)
                            }
                            if (isMultiToken) {
                                val updatedTags = replaceCommaToken(value, oldVal, trimmed)
                                if (updatedTags != value) {
                                    onValueChange(updatedTags)
                                }
                            } else if (value.trim().equals(oldVal, ignoreCase = true)) {
                                onValueChange(trimmed)
                            }
                            if (!oldVal.equals(trimmed, ignoreCase = true)) {
                                onEditOption?.invoke(oldVal, trimmed)
                            }
                            editingOption = null
                        }
                    },
                    enabled = editDraftText.isNotBlank(),
                    modifier = if (testTag.isNotBlank()) {
                        Modifier.testTag("${testTag}_edit_dialog_confirm")
                    } else {
                        Modifier
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingOption = null }) { Text("Cancel") }
            }
        )
    }
}
