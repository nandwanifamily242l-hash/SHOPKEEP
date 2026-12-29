package com.example.widget

import android.appwidget.AppWidgetManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.HouseholdTask
import com.example.data.model.TaskPriority
import com.example.data.repository.TaskRepository
import com.example.ui.theme.ShopKeepTheme
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import java.util.UUID

class WidgetAddNoteActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setContent {
            ShopKeepTheme {
                WidgetAddNoteScreen(
                    appWidgetId = appWidgetId,
                    onDone = { finish() }
                )
            }
        }
    }
}

@Composable
private fun WidgetAddNoteScreen(
    appWidgetId: Int,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentUser = remember {
        runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    }

    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }
    var isPinned by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val canSave = (noteTitle.trim().isNotEmpty() || noteBody.trim().isNotEmpty()) && !isSaving

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.StickyNote2,
                            contentDescription = "Quick note",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(10.dp)
                                .size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Add Shop Note",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Appears right on your widget & Home tab",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDone,
                        modifier = Modifier.testTag("widget_add_note_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close"
                        )
                    }
                }

                if (currentUser == null) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Sign in required",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Open ShopKeep and sign in first so your notes stay synced safely.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Button(
                                onClick = onDone,
                                modifier = Modifier.testTag("widget_add_note_signed_out_ok")
                            ) {
                                Text("Close")
                            }
                        }
                    }
                } else {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = noteTitle,
                                onValueChange = {
                                    noteTitle = it
                                    errorMessage = null
                                },
                                label = { Text("Title (optional)") },
                                placeholder = { Text("e.g., Call supplier, Restock silks...") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("widget_note_title_input")
                            )

                            OutlinedTextField(
                                value = noteBody,
                                onValueChange = {
                                    noteBody = it
                                    errorMessage = null
                                },
                                label = { Text("Note details") },
                                placeholder = { Text("Write your reminder or follow-up...") },
                                minLines = 4,
                                maxLines = 8,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("widget_note_body_input")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !isSaving) { isPinned = !isPinned }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isPinned,
                                    onCheckedChange = { if (!isSaving) isPinned = it },
                                    modifier = Modifier.testTag("widget_note_pin_checkbox")
                                )
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = "Pin note",
                                    tint = if (isPinned) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Pin note to top",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isPinned) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }

                            errorMessage?.let { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("widget_note_error_text")
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDone,
                            enabled = !isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("widget_note_cancel_button")
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val cleanBody = noteBody.trim()
                                val cleanTitle = noteTitle.trim().ifBlank {
                                    cleanBody.lineSequence().firstOrNull()?.trim()?.take(60)
                                        ?.ifBlank { "Shop Note" } ?: "Shop Note"
                                }
                                if (cleanTitle.isBlank() && cleanBody.isBlank()) return@Button
                                isSaving = true
                                errorMessage = null
                                scope.launch {
                                    val now = System.currentTimeMillis()
                                    val noteId = UUID.randomUUID().toString()
                                    val task = HouseholdTask(
                                        id = noteId,
                                        title = cleanTitle.take(200),
                                        description = cleanBody,
                                        category = "Note",
                                        priority = if (isPinned) {
                                            TaskPriority.URGENT_IMPORTANT.name
                                        } else {
                                            TaskPriority.NOT_URGENT_IMPORTANT.name
                                        },
                                        createdAt = now,
                                        updatedAt = now
                                    )
                                    val repo = TaskRepository.create(context.applicationContext)
                                    repo.upsertTask(task)
                                        .onSuccess { savedId ->
                                            val snapshot = LiveBoardWidgetStore.fromHouseholdTask(
                                                task.copy(id = savedId)
                                            )
                                            LiveBoardWidgetStore.prependNoteLocallyAndNotify(
                                                context = context.applicationContext,
                                                note = snapshot,
                                                triggerWidgetId = appWidgetId
                                            )
                                            onDone()
                                        }
                                        .onFailure { t ->
                                            isSaving = false
                                            errorMessage = t.message?.take(120)
                                                ?: "Could not save note. Please try again."
                                        }
                                }
                            },
                            enabled = canSave,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("widget_note_save_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(if (isSaving) "Saving..." else "Save Note")
                        }
                    }
                }
            }
        }
    }
}
