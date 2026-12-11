package com.example.ui.photos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.sync.AlbumAutoSyncManager
import com.example.sync.AlbumSyncRule
import com.example.sync.FolderInspectionInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ConnectedAlbumsAutoSyncDialog(
    rules: List<AlbumSyncRule>,
    unconfiguredPersistedFolders: List<FolderInspectionInfo>,
    isSyncing: Boolean,
    syncError: String? = null,
    onConnectNewAlbumClick: () -> Unit,
    onQuickConfigureExistingFolder: (FolderInspectionInfo) -> Unit,
    onToggleAutoSync: (treeUri: String, enabled: Boolean) -> Unit,
    onToggleSkipPreviouslyUploaded: (treeUri: String, skip: Boolean) -> Unit,
    onSyncAllNow: () -> Unit,
    onSyncSingleAlbum: (treeUri: String) -> Unit,
    onRemoveRule: (treeUri: String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("album_autosync_manager_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Rounded.CloudSync,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text("Album Auto-Sync", fontWeight = FontWeight.Bold)
                    Text(
                        text = "Auto-upload new photos added to phone albums",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                if (isSyncing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                if (!syncError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("album_sync_dialog_error_banner")
                    ) {
                        Text(
                            text = "Last sync failed: $syncError",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Any new photo you save into a connected album uploads automatically when you open ShopKeep and every 15 minutes in the background while online.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (rules.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No phone albums connected for auto-sync yet. Tap \"Connect Phone Album\" below to pick a folder like Camera, WhatsApp Images, or a Sarees folder.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    rules.forEach { rule ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("album_sync_rule_${rule.albumName}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rule.albumName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val catLabel = if (rule.targetCategory == AlbumAutoSyncManager.USE_ALBUM_NAME_CATEGORY) {
                                            "Category: ${rule.albumName}"
                                        } else {
                                            "Category: ${rule.targetCategory}"
                                        }
                                        val syncMeta = buildString {
                                            append(catLabel)
                                            if (rule.totalUploadedCount > 0) {
                                                append(" • ${rule.totalUploadedCount} uploaded")
                                            }
                                            if (rule.lastSyncedAt > 0L) {
                                                val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
                                                append(" • ${fmt.format(Date(rule.lastSyncedAt))}")
                                            }
                                        }
                                        Text(
                                            text = syncMeta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = rule.autoSyncEnabled,
                                        onCheckedChange = { enabled ->
                                            onToggleAutoSync(rule.treeUri, enabled)
                                        },
                                        modifier = Modifier.testTag("toggle_album_sync_${rule.albumName}")
                                    )
                                }
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = "Skip previously uploaded",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = if (rule.skipPreviouslyUploaded) {
                                                "Won't re-upload pics already uploaded before"
                                            } else {
                                                "Will include previously uploaded pics on next sync"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = rule.skipPreviouslyUploaded,
                                        onCheckedChange = { skip ->
                                            onToggleSkipPreviouslyUploaded(rule.treeUri, skip)
                                        },
                                        modifier = Modifier.testTag("toggle_skip_uploaded_${rule.albumName}")
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = { onSyncSingleAlbum(rule.treeUri) },
                                        enabled = !isSyncing
                                    ) {
                                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Check Now")
                                    }
                                    IconButton(
                                        onClick = { onRemoveRule(rule.treeUri) },
                                        modifier = Modifier.testTag("remove_album_sync_${rule.albumName}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Disconnect ${rule.albumName}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (unconfiguredPersistedFolders.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = "Already Linked Folders",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    unconfiguredPersistedFolders.forEach { folder ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.albumName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${folder.existingPhotoCount} photo(s) in folder",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onQuickConfigureExistingFolder(folder) }
                                ) {
                                    Text("Enable Sync")
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onConnectNewAlbumClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("connect_phone_album_button")
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Connect Phone Album")
                }
            }
        },
        confirmButton = {
            if (rules.isNotEmpty()) {
                Button(
                    onClick = onSyncAllNow,
                    enabled = !isSyncing,
                    modifier = Modifier.testTag("sync_all_albums_now_button")
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isSyncing) "Syncing..." else "Sync All Now")
                }
            } else {
                Button(
                    onClick = onConnectNewAlbumClick,
                    modifier = Modifier.testTag("connect_phone_album_primary_button")
                ) {
                    Text("Pick Folder")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun ConfigureAlbumAutoSyncDialog(
    folderInfo: FolderInspectionInfo,
    availableCategories: List<String>,
    onConfirm: (
        targetCategory: String,
        partyName: String,
        tags: String,
        autoSyncEnabled: Boolean,
        uploadExistingPhotos: Boolean,
        skipPreviouslyUploaded: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCategory by remember(folderInfo.treeUri) {
        mutableStateOf(AlbumAutoSyncManager.USE_ALBUM_NAME_CATEGORY)
    }
    var partyName by remember(folderInfo.treeUri) { mutableStateOf("") }
    var tags by remember(folderInfo.treeUri) { mutableStateOf("") }
    var autoSyncEnabled by remember(folderInfo.treeUri) { mutableStateOf(true) }
    var uploadExistingPhotos by remember(folderInfo.treeUri) { mutableStateOf(false) }
    var skipPreviouslyUploaded by remember(folderInfo.treeUri) { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("configure_album_autosync_dialog"),
        title = {
            Column {
                Text("Connect \"${folderInfo.albumName}\"", fontWeight = FontWeight.Bold)
                Text(
                    text = "${folderInfo.existingPhotoCount} photo(s) found in this album",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Save uploaded photos under category:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == AlbumAutoSyncManager.USE_ALBUM_NAME_CATEGORY,
                        onClick = { selectedCategory = AlbumAutoSyncManager.USE_ALBUM_NAME_CATEGORY },
                        label = { Text("Folder (${folderInfo.albumName})") }
                    )
                    availableCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                OutlinedTextField(
                    value = partyName,
                    onValueChange = { partyName = it },
                    label = { Text("Default Party / Supplier (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("Default Tags (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (folderInfo.existingPhotoCount > 0) {
                    Text(
                        text = "What about the ${folderInfo.existingPhotoCount} photo(s) already in this album?",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { uploadExistingPhotos = false },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = !uploadExistingPhotos,
                                onClick = { uploadExistingPhotos = false }
                            )
                            Text(
                                text = "Only future NEW photos added from now",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { uploadExistingPhotos = true },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = uploadExistingPhotos,
                                onClick = { uploadExistingPhotos = true }
                            )
                            Text(
                                text = "Upload existing (${folderInfo.existingPhotoCount}) + future new photos",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-upload new photos",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Syncs on app open & every 15 min online",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoSyncEnabled,
                        onCheckedChange = { autoSyncEnabled = it }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Skip previously uploaded photos",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (skipPreviouslyUploaded) {
                                "Default ON — never re-uploads pics already uploaded from this folder"
                            } else {
                                "OFF — re-uploads all photos on sync"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = skipPreviouslyUploaded,
                        onCheckedChange = { skipPreviouslyUploaded = it },
                        modifier = Modifier.testTag("configure_skip_uploaded_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        selectedCategory,
                        partyName,
                        tags,
                        autoSyncEnabled,
                        uploadExistingPhotos,
                        skipPreviouslyUploaded
                    )
                },
                modifier = Modifier.testTag("confirm_connect_album_autosync_button")
            ) {
                Text("Connect Album")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
