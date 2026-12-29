package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.remote.ImageKitService
import com.example.data.remote.PhotoMigrationProgress
import com.example.data.remote.PhotoMigrationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class PhotoMigrationUiState(
    val isRunning: Boolean = false,
    val progress: PhotoMigrationProgress? = null,
    val result: PhotoMigrationResult? = null,
    val error: String? = null
)

private fun formatSavedSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
    return String.format(Locale.US, "%.2f MB", kb / 1024.0)
}

/**
 * Displays ImageKit CDN connection status and a one-tap tool to move existing
 * inline Base64 photos from Firestore to ImageKit.
 * Credentials are configured exclusively through the AI Studio Secrets panel.
 */
@Composable
fun ImageKitMigrationDialog(
    state: PhotoMigrationUiState,
    onStartMigration: () -> Unit,
    onClearResult: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isConfigured = ImageKitService.isConfigured()
    val host = ImageKitService.configuredEndpointHost()
    val authModeLabel = if (ImageKitService.isSignedAuthMode()) {
        "Signed upload endpoint"
    } else {
        "Direct key mode"
    }
    var cacheSizeBytes by remember { mutableLongStateOf(0L) }
    var isClearingCache by remember { mutableStateOf(false) }
    var cacheClearedMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        cacheSizeBytes = withContext(Dispatchers.IO) {
            ImageKitService.getDiskCacheSizeBytes(context)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!state.isRunning) onDismiss() },
        modifier = Modifier.testTag("imagekit_migration_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isConfigured) Icons.Rounded.CloudDone else Icons.Rounded.CloudUpload,
                    contentDescription = null,
                    tint = if (isConfigured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "ImageKit Photo Storage",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isConfigured) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isConfigured) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isConfigured) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                                contentDescription = null,
                                tint = if (isConfigured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isConfigured) "Connected to ImageKit" else "Setup needed in Secrets panel",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (isConfigured) {
                            Text(
                                text = buildString {
                                    if (host.isNotBlank()) append("Host: $host\n")
                                    append("Mode: $authModeLabel")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Add your keys in the AI Studio Secrets panel and rebuild:\n• IMAGEKIT_URL_ENDPOINT\n• IMAGEKIT_PRIVATE_KEY (personal APK — no auth endpoint needed)\n\nFor a shared APK, use IMAGEKIT_PUBLIC_KEY + IMAGEKIT_AUTH_ENDPOINT instead.\n\nUntil added, photos continue saving normally in Firestore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (isConfigured) {
                    Text(
                        text = "Moves your existing Firestore photos out to ImageKit CDN and replaces them with tiny links. Existing photos keep working seamlessly during and after the move.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (state.isRunning) {
                    val progress = state.progress
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (progress != null && progress.totalDocs > 0) {
                            LinearProgressIndicator(
                                progress = {
                                    (progress.processedDocs.toFloat() / progress.totalDocs.toFloat())
                                        .coerceIn(0f, 1f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .testTag("imagekit_migration_progress")
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .testTag("imagekit_migration_progress")
                            )
                        }
                        Text(
                            text = progress?.phase ?: "Preparing migration...",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium
                        )
                        if (progress != null && (progress.migratedPhotos > 0 || progress.failedPhotos > 0)) {
                            Text(
                                text = "Moved ${progress.migratedPhotos} • Saved ${formatSavedSize(progress.bytesSaved)}" +
                                    if (progress.failedPhotos > 0) " • Failed ${progress.failedPhotos}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                state.result?.let { result ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (result.migratedPhotos == 0 && result.failedPhotos == 0) {
                                    "All photos are already on ImageKit!"
                                } else {
                                    "Migration complete"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = buildString {
                                    append("Moved ${result.migratedPhotos} photo(s) across ${result.migratedDocs} record(s)")
                                    if (result.bytesSaved > 0L) {
                                        append("\nFirestore space freed: ~${formatSavedSize(result.bytesSaved)}")
                                    }
                                    if (result.skippedAlreadyUrl > 0) {
                                        append("\nAlready on CDN: ${result.skippedAlreadyUrl}")
                                    }
                                    if (result.failedPhotos > 0) {
                                        append("\nSkipped/failed: ${result.failedPhotos} (tap again to retry)")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                state.error?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("imagekit_cache_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Storage,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "On-device photo cache",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = formatSavedSize(cacheSizeBytes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.testTag("imagekit_cache_size_text")
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    if (!isClearingCache) {
                                        isClearingCache = true
                                        cacheClearedMessage = null
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                ImageKitService.clearDiskCache(context)
                                            }
                                            cacheSizeBytes = withContext(Dispatchers.IO) {
                                                ImageKitService.getDiskCacheSizeBytes(context)
                                            }
                                            cacheClearedMessage = "Photo cache cleared — thumbnails re-download as you view them."
                                            isClearingCache = false
                                        }
                                    }
                                },
                                enabled = !isClearingCache && !state.isRunning && cacheSizeBytes > 0L,
                                modifier = Modifier.testTag("imagekit_clear_cache_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Clear photo cache",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (isClearingCache) "Clearing..." else "Clear Cache")
                            }
                        }
                        Text(
                            text = cacheClearedMessage
                                ?: "Small compressed thumbnails kept on your phone for instant loading without using Firestore reads.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (isConfigured) {
                Button(
                    onClick = {
                        onClearResult()
                        onStartMigration()
                    },
                    enabled = !state.isRunning,
                    modifier = Modifier.testTag("imagekit_start_migration_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.isRunning) "Moving..." else "Move Existing Photos")
                }
            } else {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("imagekit_close_dialog_button")
                ) {
                    Text("Got it")
                }
            }
        },
        dismissButton = {
            if (isConfigured) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !state.isRunning,
                    modifier = Modifier.testTag("imagekit_cancel_dialog_button")
                ) {
                    Text("Close")
                }
            }
        }
    )
}
