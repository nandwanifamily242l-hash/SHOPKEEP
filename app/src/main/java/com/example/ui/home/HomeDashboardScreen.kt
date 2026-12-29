package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.HouseholdTask
import com.example.data.model.TaskPriority
import com.example.viewmodel.ShopKeepUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    uiState: ShopKeepUiState,
    userDisplayName: String,
    onOpenChecklist: () -> Unit,
    onOpenLiveBoards: () -> Unit = onOpenChecklist,
    onOpenBills: () -> Unit = {},
    onOpenSheet: () -> Unit = {},
    onOpenPhotos: () -> Unit,
    onOpenMatrix: () -> Unit,
    onOpenAi: () -> Unit,
    onSaveNote: (id: String, title: String, body: String, isPinned: Boolean) -> Unit,
    onToggleNotePin: (HouseholdTask) -> Unit,
    onToggleNoteDone: (HouseholdTask) -> Unit,
    onDeleteNote: (String) -> Unit,
    onSaveZone: (String, String, String) -> Unit,
    onDeleteZone: (String) -> Unit
) {
    var showNoteDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<HouseholdTask?>(null) }
    var deleteNoteConfirmTarget by remember { mutableStateOf<HouseholdTask?>(null) }
    var notesSearchQuery by remember { mutableStateOf("") }

    val activeNotes = remember(uiState.tasks) {
        uiState.tasks
            .filter { !it.isDeleted }
            .sortedWith(
                compareByDescending<HouseholdTask> {
                    it.priorityEnum() == TaskPriority.URGENT_IMPORTANT
                }.thenBy {
                    it.isCompleted
                }.thenByDescending {
                    maxOf(it.updatedAt, it.createdAt)
                }
            )
    }

    val visibleNotes = remember(activeNotes, notesSearchQuery) {
        if (notesSearchQuery.isBlank()) {
            activeNotes
        } else {
            val q = notesSearchQuery.trim()
            activeNotes.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.description.contains(q, ignoreCase = true)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeNotes.isEmpty()) "Notes" else "Notes (${activeNotes.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Quick shop reminders, supplier follow-ups, & daily notes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            editingNote = null
                            showNoteDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("add_note_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Note")
                    }
                }

                if (activeNotes.size > 3) {
                    OutlinedTextField(
                        value = notesSearchQuery,
                        onValueChange = { notesSearchQuery = it },
                        placeholder = { Text("Search notes...") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            if (notesSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { notesSearchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_notes_search_input")
                    )
                }
            }
        }

        if (visibleNotes.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (notesSearchQuery.isBlank()) {
                                editingNote = null
                                showNoteDialog = true
                            }
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.StickyNote2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (notesSearchQuery.isBlank()) "No notes yet" else "No matching notes",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (notesSearchQuery.isBlank()) {
                                "Tap Add Note to jot down orders, supplier calls, prices, or reminders."
                            } else {
                                "Try a different keyword or clear the search box."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(visibleNotes, key = { it.id }) { note ->
                val isPinned = note.priorityEnum() == TaskPriority.URGENT_IMPORTANT
                val noteTimestamp = maxOf(note.updatedAt, note.createdAt)
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isPinned) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = if (isPinned) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    } else {
                        null
                    },
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            editingNote = note
                            showNoteDialog = true
                        }
                        .testTag("home_note_card_${note.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Checkbox(
                            checked = note.isCompleted,
                            onCheckedChange = { onToggleNoteDone(note) },
                            modifier = Modifier.testTag("home_note_check_${note.id}")
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(top = 6.dp, bottom = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = note.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                textDecoration = if (note.isCompleted) TextDecoration.LineThrough else null,
                                color = if (note.isCompleted) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (note.description.isNotBlank()) {
                                Text(
                                    text = note.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textDecoration = if (note.isCompleted) TextDecoration.LineThrough else null,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (noteTimestamp > 0L) {
                                Text(
                                    text = formatNoteDate(noteTimestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                )
                            }
                        }
                        IconButton(
                            onClick = { onToggleNotePin(note) },
                            modifier = Modifier.testTag("home_note_pin_${note.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = if (isPinned) "Unpin note" else "Pin note",
                                tint = if (isPinned) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { deleteNoteConfirmTarget = note },
                            modifier = Modifier.testTag("home_note_delete_${note.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Delete note",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        if (uiState.sharedChecklists.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenChecklist() }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${uiState.sharedChecklists.size} Live Shared Boards Active",
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tap Checklist -> Shared Boards to copy live Web URL for staff or suppliers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNoteDialog) {
        val sessionKey = editingNote?.id ?: "new_note"
        var noteTitle by remember(sessionKey) { mutableStateOf(editingNote?.title ?: "") }
        var noteBody by remember(sessionKey) { mutableStateOf(editingNote?.description ?: "") }
        var notePinned by remember(sessionKey) {
            mutableStateOf(editingNote?.priorityEnum() == TaskPriority.URGENT_IMPORTANT)
        }
        val canSave = noteTitle.trim().isNotEmpty() || noteBody.trim().isNotEmpty()

        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text(if (editingNote == null) "Add Note" else "Edit Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = noteTitle,
                        onValueChange = { noteTitle = it },
                        label = { Text("Title (optional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_title_input")
                    )
                    OutlinedTextField(
                        value = noteBody,
                        onValueChange = { noteBody = it },
                        label = { Text("Note details") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_body_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { notePinned = !notePinned }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = notePinned,
                            onCheckedChange = { notePinned = it },
                            modifier = Modifier.testTag("note_pinned_checkbox")
                        )
                        Text(
                            text = "Pin note to top",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (canSave) {
                            onSaveNote(
                                editingNote?.id ?: "",
                                noteTitle,
                                noteBody,
                                notePinned
                            )
                            showNoteDialog = false
                            editingNote = null
                        }
                    },
                    enabled = canSave,
                    modifier = Modifier.testTag("save_note_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (editingNote != null) {
                        TextButton(
                            onClick = {
                                deleteNoteConfirmTarget = editingNote
                                showNoteDialog = false
                            }
                        ) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") }
                }
            }
        )
    }

    deleteNoteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteNoteConfirmTarget = null },
            title = { Text("Delete Note?") },
            text = { Text("Delete \"${target.title}\"? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteNote(target.id)
                        deleteNoteConfirmTarget = null
                    },
                    modifier = Modifier.testTag("confirm_delete_note_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteNoteConfirmTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun formatNoteDate(millis: Long): String {
    return runCatching {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(millis))
    }.getOrDefault("")
}
