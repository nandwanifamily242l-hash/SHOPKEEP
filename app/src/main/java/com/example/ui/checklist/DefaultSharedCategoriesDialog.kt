package com.example.ui.checklist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun DefaultSharedCategoriesDialog(
    defaultCategories: List<String>,
    activeBoardTitle: String? = null,
    activeBoardCategories: List<String> = emptyList(),
    onAddCategory: (String) -> Unit,
    onRenameCategory: (oldName: String, newName: String) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onMoveCategory: (name: String, direction: Int) -> Unit,
    onSortAtoZ: () -> Unit,
    onResetDefaults: () -> Unit,
    onCopyFromActiveBoard: (() -> Unit)? = null,
    onApplyToActiveBoard: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var newCategoryInput by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Default Shared Categories",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "New Shared Live Boards automatically start with these categories.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newCategoryInput,
                        onValueChange = { newCategoryInput = it },
                        label = { Text("New default category") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("default_shared_category_input")
                    )
                    Button(
                        onClick = {
                            val trimmed = newCategoryInput.trim()
                            if (trimmed.isNotEmpty()) {
                                onAddCategory(trimmed)
                                newCategoryInput = ""
                            }
                        },
                        modifier = Modifier.testTag("add_default_shared_category_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (defaultCategories.size > 1) {
                        OutlinedButton(
                            onClick = onSortAtoZ,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sort_default_shared_categories_az_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("A → Z")
                        }
                    }
                    OutlinedButton(
                        onClick = onResetDefaults,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reset_default_shared_categories_button")
                    ) {
                        Icon(
                            Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                }

                if (defaultCategories.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No default categories set — new boards will start empty until you add categories.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        defaultCategories.forEachIndexed { index, cat ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${index + 1}. $cat",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (defaultCategories.size > 1) {
                                        IconButton(
                                            onClick = { onMoveCategory(cat, -1) },
                                            enabled = index > 0,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("move_default_cat_up_$cat")
                                        ) {
                                            Icon(
                                                Icons.Rounded.KeyboardArrowUp,
                                                contentDescription = "Move $cat up"
                                            )
                                        }
                                        IconButton(
                                            onClick = { onMoveCategory(cat, 1) },
                                            enabled = index < defaultCategories.lastIndex,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("move_default_cat_down_$cat")
                                        ) {
                                            Icon(
                                                Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = "Move $cat down"
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { renameTarget = cat },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("rename_default_cat_$cat")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Rename $cat",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteCategory(cat) },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("delete_default_cat_$cat")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Remove $cat",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!activeBoardTitle.isNullOrBlank() && (onApplyToActiveBoard != null || (onCopyFromActiveBoard != null && activeBoardCategories.isNotEmpty()))) {
                    HorizontalDivider()
                    Text(
                        text = "Current Board: $activeBoardTitle",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (onApplyToActiveBoard != null) {
                            OutlinedButton(
                                onClick = onApplyToActiveBoard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("apply_defaults_to_active_board_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Apply Defaults to This Board (keeps filled)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (onCopyFromActiveBoard != null && activeBoardCategories.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onCopyFromActiveBoard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("copy_active_board_to_defaults_button")
                            ) {
                                Icon(
                                    Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Copy Current Board Categories Here",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("default_shared_categories_done_button")
            ) {
                Text("Done")
            }
        }
    )

    renameTarget?.let { oldName ->
        var updatedName by remember(oldName) { mutableStateOf(oldName) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Default Category") },
            text = {
                OutlinedTextField(
                    value = updatedName,
                    onValueChange = { updatedName = it },
                    label = { Text("Category Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_default_category_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = updatedName.trim()
                        if (trimmed.isNotEmpty() && trimmed != oldName) {
                            onRenameCategory(oldName, trimmed)
                        }
                        renameTarget = null
                    },
                    modifier = Modifier.testTag("confirm_rename_default_category_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
