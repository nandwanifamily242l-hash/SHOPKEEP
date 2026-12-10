package com.example.sync

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.model.AreaPhoto
import com.example.data.repository.FirestoreError
import com.example.data.repository.OperationType
import com.example.data.repository.TaskRepository
import com.example.ui.components.DeviceAlbumBrowser
import com.example.ui.components.ImageUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

data class AlbumSyncRule(
    val treeUri: String,
    val albumName: String,
    val targetCategory: String = AlbumAutoSyncManager.USE_ALBUM_NAME_CATEGORY,
    val partyName: String = "",
    val tags: String = "",
    val autoSyncEnabled: Boolean = true,
    val lastSyncedAt: Long = 0L,
    val lastUploadedCount: Int = 0,
    val totalUploadedCount: Int = 0
)

data class FolderInspectionInfo(
    val treeUri: String,
    val albumName: String,
    val existingPhotoCount: Int
)

data class AlbumSyncRunResult(
    val uploadedCount: Int = 0,
    val syncedAlbumNames: List<String> = emptyList(),
    val remainingPendingCount: Int = 0,
    val errorMessage: String? = null
)

object AlbumAutoSyncManager {
    private const val TAG = "ShopKeepAlbumSync"
    private const val PREFS_NAME = "shopkeep_album_auto_sync_prefs"
    private const val KEY_RULES_JSON = "album_sync_rules_json"
    private const val KEY_SYNCED_URIS_PREFIX = "synced_photo_uris_"
    private const val KEY_LAST_ERROR_PREFIX = "album_sync_last_error_"
    private const val WORK_NAME = "shopkeep_album_auto_sync_periodic"
    private const val MAX_UPLOADS_PER_RUN = 60

    const val USE_ALBUM_NAME_CATEGORY = "__USE_ALBUM_NAME__"

    private val syncMutex = Mutex()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun rulesKeyForUser(uid: String): String =
        if (uid.isBlank()) KEY_RULES_JSON else "${KEY_RULES_JSON}_$uid"

    private fun syncedSetKeyForUser(uid: String): String = "${KEY_SYNCED_URIS_PREFIX}${uid.ifBlank { "default" }}"

    private fun errorKeyForUser(uid: String): String = "${KEY_LAST_ERROR_PREFIX}${uid.ifBlank { "default" }}"

    fun getLastSyncError(context: Context, uid: String? = currentUserId()): String? {
        val targetUid = uid ?: return null
        return prefs(context).getString(errorKeyForUser(targetUid), null)?.takeIf { it.isNotBlank() }
    }

    private fun saveLastSyncError(context: Context, uid: String, errorMessage: String?) {
        val editor = prefs(context).edit()
        if (errorMessage.isNullOrBlank()) {
            editor.remove(errorKeyForUser(uid))
        } else {
            editor.putString(errorKeyForUser(uid), errorMessage.take(400))
        }
        editor.commit()
    }

    fun currentUserId(): String? = FirebaseAuth.getInstance().currentUser?.uid

    fun getRules(context: Context, uid: String? = currentUserId()): List<AlbumSyncRule> {
        val targetUid = uid ?: return emptyList()
        val raw = prefs(context).getString(rulesKeyForUser(targetUid), null)
            ?: prefs(context).getString(KEY_RULES_JSON, null)
            ?: return emptyList()
        return parseRulesJson(raw)
    }

    private fun saveRules(context: Context, uid: String, rules: List<AlbumSyncRule>) {
        val array = JSONArray()
        rules.forEach { rule ->
            array.put(
                JSONObject().apply {
                    put("treeUri", rule.treeUri)
                    put("albumName", rule.albumName)
                    put("targetCategory", rule.targetCategory)
                    put("partyName", rule.partyName)
                    put("tags", rule.tags)
                    put("autoSyncEnabled", rule.autoSyncEnabled)
                    put("lastSyncedAt", rule.lastSyncedAt)
                    put("lastUploadedCount", rule.lastUploadedCount)
                    put("totalUploadedCount", rule.totalUploadedCount)
                }
            )
        }
        prefs(context).edit()
            .putString(rulesKeyForUser(uid), array.toString())
            .apply()
        updateWorkSchedule(context, rules)
    }

    private fun parseRulesJson(raw: String): List<AlbumSyncRule> {
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val treeUri = obj.optString("treeUri").trim()
                    if (treeUri.isBlank()) continue
                    add(
                        AlbumSyncRule(
                            treeUri = treeUri,
                            albumName = obj.optString("albumName").ifBlank { "Phone Album" },
                            targetCategory = obj.optString("targetCategory").ifBlank { USE_ALBUM_NAME_CATEGORY },
                            partyName = obj.optString("partyName"),
                            tags = obj.optString("tags"),
                            autoSyncEnabled = obj.optBoolean("autoSyncEnabled", true),
                            lastSyncedAt = obj.optLong("lastSyncedAt", 0L),
                            lastUploadedCount = obj.optInt("lastUploadedCount", 0),
                            totalUploadedCount = obj.optInt("totalUploadedCount", 0)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getSyncedUris(context: Context, uid: String): MutableSet<String> {
        val stored = prefs(context).getStringSet(syncedSetKeyForUser(uid), emptySet()) ?: emptySet()
        return stored.toMutableSet()
    }

    private fun saveSyncedUris(context: Context, uid: String, uris: Set<String>) {
        prefs(context).edit()
            .putStringSet(syncedSetKeyForUser(uid), uris.toSet())
            .commit()
    }

    suspend fun inspectFolder(context: Context, treeUri: Uri): FolderInspectionInfo = withContext(Dispatchers.IO) {
        DeviceAlbumBrowser.savePersistedTreeUri(context, treeUri)
        val scanned = DeviceAlbumBrowser.scanLinkedFolders(context, listOf(treeUri), maxPhotos = 2000)
        val folderName = scanned.albums.firstOrNull()?.name
            ?.takeIf { it.isNotBlank() }
            ?: treeUri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')?.ifBlank { null }
            ?: "Phone Album"
        FolderInspectionInfo(
            treeUri = treeUri.toString(),
            albumName = folderName,
            existingPhotoCount = scanned.photos.size
        )
    }

    suspend fun addOrUpdateRule(
        context: Context,
        rule: AlbumSyncRule,
        uploadExistingPhotos: Boolean,
        uid: String? = currentUserId()
    ): List<AlbumSyncRule> = withContext(Dispatchers.IO) {
        val targetUid = uid ?: return@withContext emptyList()
        runCatching {
            DeviceAlbumBrowser.savePersistedTreeUri(context, Uri.parse(rule.treeUri))
        }
        if (!uploadExistingPhotos) {
            val scanned = DeviceAlbumBrowser.scanLinkedFolders(
                context = context,
                treeUris = listOf(Uri.parse(rule.treeUri)),
                maxPhotos = 2000
            )
            val synced = getSyncedUris(context, targetUid)
            scanned.photos.forEach { photo ->
                photo.uri?.toString()?.let { synced.add(it) }
            }
            saveSyncedUris(context, targetUid, synced)
        }
        val current = getRules(context, targetUid).toMutableList()
        val existingIdx = current.indexOfFirst { it.treeUri == rule.treeUri }
        if (existingIdx >= 0) {
            val prev = current[existingIdx]
            current[existingIdx] = rule.copy(
                lastSyncedAt = prev.lastSyncedAt,
                lastUploadedCount = prev.lastUploadedCount,
                totalUploadedCount = prev.totalUploadedCount
            )
        } else {
            current.add(rule)
        }
        saveRules(context, targetUid, current)
        current
    }

    fun removeRule(
        context: Context,
        treeUri: String,
        uid: String? = currentUserId()
    ): List<AlbumSyncRule> {
        val targetUid = uid ?: return emptyList()
        val updated = getRules(context, targetUid).filterNot { it.treeUri == treeUri }
        saveRules(context, targetUid, updated)
        return updated
    }

    fun updateWorkSchedule(context: Context, rules: List<AlbumSyncRule>? = null) {
        val activeRules = rules ?: getRules(context)
        val hasEnabled = activeRules.any { it.autoSyncEnabled }
        val workManager = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull()
            ?: return
        if (hasEnabled) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<AlbumAutoSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            workManager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        } else {
            workManager.cancelUniqueWork(WORK_NAME)
        }
    }

    suspend fun syncConnectedAlbums(
        context: Context,
        repository: TaskRepository,
        targetTreeUri: String? = null
    ): AlbumSyncRunResult = syncMutex.withLock {
        val uid = currentUserId() ?: return@withLock AlbumSyncRunResult()
        val rules = getRules(context, uid)
        if (rules.isEmpty()) return@withLock AlbumSyncRunResult()

        val activeRules = rules.filter { rule ->
            if (targetTreeUri != null) rule.treeUri == targetTreeUri else rule.autoSyncEnabled
        }
        if (activeRules.isEmpty()) return@withLock AlbumSyncRunResult()

        withContext(Dispatchers.IO) {
            val syncedUris = getSyncedUris(context, uid)
            val updatedRules = rules.toMutableList()
            var totalUploaded = 0
            var totalRemaining = 0
            val syncedAlbums = linkedSetOf<String>()
            var lastError: String? = null
            var abortSync = false
            var consecutiveFailures = 0

            for (rule in activeRules) {
                if (abortSync || totalUploaded >= MAX_UPLOADS_PER_RUN) {
                    break
                }
                val treeUri = runCatching { Uri.parse(rule.treeUri) }.getOrNull() ?: continue
                val scanned = DeviceAlbumBrowser.scanLinkedFolders(
                    context = context,
                    treeUris = listOf(treeUri),
                    maxPhotos = 2000
                )
                val unseen = scanned.photos
                    .filter { photo ->
                        val uriStr = photo.uri?.toString()
                        !uriStr.isNullOrBlank() && uriStr !in syncedUris
                    }
                    .sortedWith(
                        compareBy<com.example.ui.components.PickerPhotoItem> {
                            if (it.lastModified > 0L) it.lastModified else Long.MAX_VALUE
                        }.thenBy { it.displayName.lowercase() }
                    )

                if (unseen.isEmpty()) {
                    val idx = updatedRules.indexOfFirst { it.treeUri == rule.treeUri }
                    if (idx >= 0) {
                        updatedRules[idx] = updatedRules[idx].copy(
                            lastSyncedAt = System.currentTimeMillis(),
                            lastUploadedCount = 0
                        )
                    }
                    continue
                }

                var ruleUploaded = 0
                for (photo in unseen) {
                    if (abortSync) {
                        totalRemaining += 1
                        continue
                    }
                    if (totalUploaded >= MAX_UPLOADS_PER_RUN) {
                        totalRemaining += 1
                        continue
                    }
                    val photoUri = photo.uri ?: continue
                    val uriStr = photoUri.toString()
                    val bmp = ImageUtils.decodeBitmapFromUri(context, photoUri, maxDimension = 1024)
                    if (bmp == null) {
                        Log.w(TAG, "Skipping unreadable photo URI: $uriStr")
                        continue
                    }
                    val rawB64 = try {
                        ImageUtils.encodeToBase64(
                            bitmap = bmp,
                            maxWidth = 720,
                            quality = 66,
                            maxRawBytes = 140_000
                        )
                    } finally {
                        if (!bmp.isRecycled) bmp.recycle()
                    }
                    val fitted = ImageUtils.fitPhotosForFirestoreBudget(
                        listOf(rawB64),
                        maxTotalBase64Chars = 200_000
                    ).firstOrNull().orEmpty()
                    if (fitted.isBlank()) continue

                    val resolvedCategory = when {
                        rule.targetCategory.isBlank() || rule.targetCategory == USE_ALBUM_NAME_CATEGORY ->
                            photo.albumName.ifBlank { rule.albumName }.ifBlank { "Display Shelves" }
                        else -> rule.targetCategory.trim()
                    }
                    val resolvedTitle = photo.displayName.ifBlank { "${rule.albumName} Photo" }
                    val deterministicId = "autosync_${UUID.nameUUIDFromBytes("${uid}_$uriStr".toByteArray())}"
                    val createdTs = if (photo.lastModified > 0L) photo.lastModified else System.currentTimeMillis()
                    val areaPhoto = AreaPhoto(
                        id = deterministicId,
                        title = resolvedTitle.take(200),
                        partyName = rule.partyName.trim(),
                        category = resolvedCategory.take(100),
                        tags = rule.tags.trim(),
                        notes = "Auto-synced from ${rule.albumName}",
                        imageUri = uriStr,
                        imageBase64 = fitted,
                        mediaType = "IMAGE",
                        createdAt = createdTs,
                        updatedAt = System.currentTimeMillis(),
                        userId = uid
                    )
                    val saveResult = repository.upsertPhoto(areaPhoto)
                    if (saveResult.isSuccess) {
                        syncedUris.add(uriStr)
                        saveSyncedUris(context, uid, syncedUris)
                        ruleUploaded += 1
                        totalUploaded += 1
                        consecutiveFailures = 0
                        syncedAlbums.add(rule.albumName)
                    } else {
                        val err = saveResult.exceptionOrNull()
                        if (err is CancellationException) throw err
                        val parsedErr = err?.let {
                            FirestoreError.fromThrowable(
                                it,
                                OperationType.WRITE,
                                "users/$uid/photos/$deterministicId"
                            )
                        }
                        val fsCode = unwrapFirestoreCode(err)
                        lastError = parsedErr?.message ?: err?.message ?: "Cloud upload failed"
                        consecutiveFailures += 1
                        Log.w(TAG, "Auto-sync upload failed ($fsCode) for $uriStr", err)

                        val isFatalRuleOrAuth = fsCode == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                            fsCode == FirebaseFirestoreException.Code.UNAUTHENTICATED ||
                            fsCode == FirebaseFirestoreException.Code.FAILED_PRECONDITION ||
                            fsCode == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
                        if (isFatalRuleOrAuth || consecutiveFailures >= 2) {
                            abortSync = true
                        }
                    }
                }

                val idx = updatedRules.indexOfFirst { it.treeUri == rule.treeUri }
                if (idx >= 0) {
                    val prev = updatedRules[idx]
                    updatedRules[idx] = prev.copy(
                        lastSyncedAt = System.currentTimeMillis(),
                        lastUploadedCount = ruleUploaded,
                        totalUploadedCount = prev.totalUploadedCount + ruleUploaded
                    )
                }
            }

            saveRules(context, uid, updatedRules)
            saveLastSyncError(
                context = context,
                uid = uid,
                errorMessage = if (totalUploaded > 0 && lastError == null) null else lastError
            )
            AlbumSyncRunResult(
                uploadedCount = totalUploaded,
                syncedAlbumNames = syncedAlbums.toList(),
                remainingPendingCount = totalRemaining,
                errorMessage = lastError
            )
        }
    }

    private fun unwrapFirestoreCode(throwable: Throwable?): FirebaseFirestoreException.Code? {
        var current = throwable
        while (current != null && current !is CancellationException) {
            if (current is FirebaseFirestoreException) return current.code
            current = current.cause
        }
        return null
    }
}
