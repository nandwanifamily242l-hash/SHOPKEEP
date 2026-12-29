package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.AreaPhoto
import com.example.data.model.BillArticlePhoto
import com.example.data.model.BillCategory
import com.example.data.model.CategorySortHelper
import com.example.data.model.ChecklistCategory
import com.example.data.model.ChecklistItem
import com.example.data.model.DEFAULT_SHARED_BOARD_CATEGORIES
import com.example.data.model.DefaultSharedCategoryHelper
import com.example.data.model.GalleryUploadRecord
import com.example.data.model.HouseArea
import com.example.data.model.HouseholdHabit
import com.example.data.model.HouseholdTask
import com.example.data.model.MAX_SHARED_BILL_ALLOWED_EMAILS
import com.example.data.model.SharedBillBundle
import com.example.data.model.SharedBillLink
import com.example.data.model.SharedChecklist
import com.example.data.model.SharedChecklistItem
import com.example.data.model.ShopBill
import com.example.data.model.isValidEmailAddress
import com.example.data.model.normalizeEmailAddress
import com.example.data.model.piecesLeftHistoryToMaps
import com.example.data.model.resolvePiecesLeftHistory
import com.example.ui.components.ImageUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

private const val REPO_TAG = "ShopKeepRepo"

class TaskRepository(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val appContext: Context? = null
) {

    private val localPhotosRefreshTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    private val localChecklistRefreshTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    private val localSharedItemsRefreshTrigger = MutableSharedFlow<String>(extraBufferCapacity = 16)
    private val localBillsRefreshTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 8)

    private fun isQuotaOrOfflineError(t: Throwable?): Boolean {
        var cur = t
        while (cur != null && cur !is CancellationException) {
            if (cur is FirebaseFirestoreException) {
                if (cur.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ||
                    cur.code == FirebaseFirestoreException.Code.UNAVAILABLE
                ) {
                    return true
                }
            }
            val msg = cur.message.orEmpty()
            if (msg.contains("quota", ignoreCase = true) ||
                msg.contains("resource_exhausted", ignoreCase = true)
            ) {
                return true
            }
            cur = cur.cause
        }
        return false
    }

    private fun cachePrefs() =
        appContext?.getSharedPreferences("shopkeep_query_watermarks", Context.MODE_PRIVATE)

    private fun getWatermark(uid: String, key: String): Long =
        cachePrefs()?.getLong("${uid}_$key", 0L) ?: 0L

    private fun setWatermark(uid: String, key: String, value: Long) {
        cachePrefs()?.edit()?.putLong("${uid}_$key", value)?.apply()
    }

    private fun getKnownEmptyFlag(uid: String, key: String): Boolean =
        cachePrefs()?.getBoolean("${uid}_${key}_empty", false) ?: false

    private fun setKnownEmptyFlag(uid: String, key: String, empty: Boolean) {
        cachePrefs()?.edit()?.putBoolean("${uid}_${key}_empty", empty)?.apply()
    }

    private suspend fun Query.getPreferringNonEmptyCache(): QuerySnapshot {
        if (appContext != null) {
            val cached = runCatching { get(Source.CACHE).await() }.getOrNull()
            if (cached != null && !cached.isEmpty) {
                return cached
            }
        }
        return get(Source.DEFAULT).await()
    }

    private suspend fun DocumentReference.getPreferringCache(): DocumentSnapshot {
        if (appContext != null) {
            val cached = runCatching { get(Source.CACHE).await() }.getOrNull()
            if (cached != null && cached.exists()) {
                return cached
            }
        }
        return get(Source.DEFAULT).await()
    }

    private inline fun <reified T : Any> DocumentSnapshot.toObjectSafe(): T? =
        runCatching { toObject(T::class.java) }
            .onFailure { e ->
                Log.e(REPO_TAG, "Skipping malformed ${T::class.java.simpleName} doc id=$id", e)
            }
            .getOrNull()

    companion object {
        const val PUBLIC_DEFAULT_BOARD_ID = "PUBLIC_DEFAULT"
        private const val FIRESTORE_CACHE_SIZE_BYTES = 512L * 1024L * 1024L

        fun create(context: Context): TaskRepository {
            val appCtx = context.applicationContext
            val databaseId = appCtx.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            runCatching {
                val settings = FirebaseFirestoreSettings.Builder(db.firestoreSettings)
                    .setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder()
                            .setSizeBytes(FIRESTORE_CACHE_SIZE_BYTES)
                            .build()
                    )
                    .build()
                db.firestoreSettings = settings
            }
            return TaskRepository(
                firestore = db,
                auth = FirebaseAuth.getInstance(),
                appContext = appCtx
            )
        }
    }

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in")

    private fun userDoc(uid: String = requireUid()) = firestore.collection("users").document(uid)
    private fun tasksCol(uid: String = requireUid()) = userDoc(uid).collection("tasks")
    private fun areasCol(uid: String = requireUid()) = userDoc(uid).collection("areas")
    private fun habitsCol(uid: String = requireUid()) = userDoc(uid).collection("habits")
    private fun photosCol(uid: String = requireUid()) = userDoc(uid).collection("photos")
    private fun galleryUploadsCol(uid: String = requireUid()) = userDoc(uid).collection("gallery_uploads")
    private fun checklistItemsCol(uid: String = requireUid()) = userDoc(uid).collection("checklist_items")
    private fun checklistCatsCol(uid: String = requireUid()) = userDoc(uid).collection("checklist_categories")
    private fun billsCol(uid: String = requireUid()) = userDoc(uid).collection("bills")
    private fun billArticlesCol(uid: String = requireUid(), billId: String) = billsCol(uid).document(billId).collection("articles")
    private fun billCategoriesCol(uid: String = requireUid()) = userDoc(uid).collection("bill_categories")
    private fun sharedChecklistsCol() = firestore.collection("shared_checklists")
    private fun sharedBillsCol() = firestore.collection("shared_bills")

    suspend fun syncUserProfile(): Result<Unit> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
        val now = System.currentTimeMillis()
        val lastSynced = getWatermark(user.uid, "profile_synced_at")
        if (appContext != null && lastSynced > 0L && (now - lastSynced) < 12L * 60L * 60L * 1000L) {
            return@runCatching
        }
        userDoc(user.uid).set(
            mapOf(
                "uid" to user.uid,
                "displayName" to (user.displayName ?: "Shop Owner"),
                "email" to (user.email ?: ""),
                "updatedAt" to now
            ),
            SetOptions.merge()
        ).await()
        setWatermark(user.uid, "profile_synced_at", now)
    }

    // --- TASKS ---
    fun observeTasks(): Flow<List<HouseholdTask>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            close(IllegalStateException("Unauthenticated"))
            return@callbackFlow
        }
        var hasEmitted = false
        val listener = tasksCol(uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (hasEmitted && isQuotaOrOfflineError(error)) {
                        Log.w(REPO_TAG, "Tasks listener paused (${error.code}); keeping cached data")
                        return@addSnapshotListener
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObjectSafe<HouseholdTask>()?.copy(id = doc.id)
                } ?: emptyList()
                hasEmitted = true
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun upsertTask(task: HouseholdTask): Result<String> = runCatching {
        val uid = requireUid()
        val id = task.id.ifBlank { UUID.randomUUID().toString() }
        val now = System.currentTimeMillis()
        val safeCreatedAt = if (task.id.isBlank() || task.createdAt <= 0L) now else task.createdAt
        val payload = hashMapOf<String, Any>(
            "title" to task.title.trim().ifBlank { "Shop Task" }.take(200),
            "description" to task.description.trim(),
            "category" to task.category.trim().ifBlank { "Restock" }.take(100),
            "areaId" to task.areaId,
            "priority" to task.priority,
            "isCompleted" to task.isCompleted,
            "isDeleted" to task.isDeleted,
            "repeatRule" to task.repeatRule,
            "mediaUris" to task.mediaUris,
            "createdAt" to safeCreatedAt,
            "updatedAt" to now,
            "userId" to uid
        ).apply {
            task.dueDateMillis?.let { put("dueDateMillis", it) }
            task.reminderTimeMillis?.let { put("reminderTimeMillis", it) }
        }
        try {
            tasksCol(uid).document(id).set(payload).await()
        } catch (t: Throwable) {
            FirestoreError.logFirestoreError(t, OperationType.WRITE, "users/$uid/tasks/$id")
            throw t
        }
        id
    }

    suspend fun getTaskById(taskId: String): Result<HouseholdTask?> = runCatching {
        val uid = requireUid()
        val snap = tasksCol(uid).document(taskId).getPreferringCache()
        snap.toObjectSafe<HouseholdTask>()?.copy(id = snap.id)
    }

    suspend fun fetchTasksOnce(forceServer: Boolean = false): Result<List<HouseholdTask>> = runCatching {
        val uid = requireUid()
        val query = tasksCol(uid).orderBy("createdAt", Query.Direction.DESCENDING)
        val snap = if (forceServer) {
            query.get(Source.DEFAULT).await()
        } else {
            query.getPreferringNonEmptyCache()
        }
        snap.documents.mapNotNull { doc ->
            doc.toObjectSafe<HouseholdTask>()?.copy(id = doc.id)
        }
    }

    suspend fun deleteTask(taskId: String, permanent: Boolean = false): Result<Unit> = runCatching {
        val uid = requireUid()
        try {
            if (permanent) {
                tasksCol(uid).document(taskId).delete().await()
            } else {
                tasksCol(uid).document(taskId).update(
                    mapOf("isDeleted" to true, "updatedAt" to System.currentTimeMillis())
                ).await()
            }
        } catch (t: Throwable) {
            FirestoreError.logFirestoreError(
                t,
                if (permanent) OperationType.DELETE else OperationType.UPDATE,
                "users/$uid/tasks/$taskId"
            )
            throw t
        }
    }

    suspend fun restoreTask(taskId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        try {
            tasksCol(uid).document(taskId).update(
                mapOf("isDeleted" to false, "updatedAt" to System.currentTimeMillis())
            ).await()
        } catch (t: Throwable) {
            FirestoreError.logFirestoreError(t, OperationType.UPDATE, "users/$uid/tasks/$taskId")
            throw t
        }
    }

    // --- SHOP ZONES / AREAS ---
    fun observeAreas(): Flow<List<HouseArea>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            close(IllegalStateException("Unauthenticated"))
            return@callbackFlow
        }
        var hasEmitted = false
        val listener = areasCol(uid)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (hasEmitted && isQuotaOrOfflineError(error)) {
                        Log.w(REPO_TAG, "Areas listener paused (${error.code}); keeping cached data")
                        return@addSnapshotListener
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObjectSafe<HouseArea>()?.copy(id = doc.id)
                } ?: emptyList()
                hasEmitted = true
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun upsertArea(area: HouseArea): Result<String> = runCatching {
        val uid = requireUid()
        val id = area.id.ifBlank { UUID.randomUUID().toString() }
        val payload = mapOf(
            "name" to area.name.trim().ifBlank { "Shop Zone" }.take(100),
            "iconName" to area.iconName,
            "description" to area.description.trim(),
            "createdAt" to if (area.id.isBlank()) System.currentTimeMillis() else area.createdAt,
            "userId" to uid
        )
        areasCol(uid).document(id).set(payload).await()
        id
    }

    suspend fun deleteArea(areaId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        areasCol(uid).document(areaId).delete().await()
    }

    // --- SHOP ROUTINES / HABITS ---
    fun observeHabits(): Flow<List<HouseholdHabit>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            close(IllegalStateException("Unauthenticated"))
            return@callbackFlow
        }
        var hasEmitted = false
        val listener = habitsCol(uid)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (hasEmitted && isQuotaOrOfflineError(error)) {
                        Log.w(REPO_TAG, "Habits listener paused (${error.code}); keeping cached data")
                        return@addSnapshotListener
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObjectSafe<HouseholdHabit>()?.copy(id = doc.id)
                } ?: emptyList()
                hasEmitted = true
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun upsertHabit(habit: HouseholdHabit): Result<String> = runCatching {
        val uid = requireUid()
        val id = habit.id.ifBlank { UUID.randomUUID().toString() }
        val payload = mapOf(
            "title" to habit.title.trim().ifBlank { "Shop Routine" }.take(150),
            "frequency" to habit.frequency,
            "category" to habit.category.trim().ifBlank { "Opening & Closing" }.take(100),
            "streakCount" to habit.streakCount.coerceAtLeast(0),
            "completedDates" to habit.completedDates,
            "createdAt" to if (habit.id.isBlank()) System.currentTimeMillis() else habit.createdAt,
            "userId" to uid
        )
        habitsCol(uid).document(id).set(payload).await()
        id
    }

    suspend fun deleteHabit(habitId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        habitsCol(uid).document(habitId).delete().await()
    }

    // --- SHOP PHOTOS ---
    fun observePhotos(): Flow<List<AreaPhoto>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            close(IllegalStateException("Unauthenticated"))
            return@callbackFlow
        }
        if (appContext == null) {
            val listener = photosCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }
                    val list = snapshot?.documents?.mapNotNull { doc ->
                        doc.toObjectSafe<AreaPhoto>()?.copy(id = doc.id)
                    } ?: emptyList()
                    trySend(list)
                }
            awaitClose { listener.remove() }
            return@callbackFlow
        }

        val currentMap = LinkedHashMap<String, AreaPhoto>()
        val cacheSnap = runCatching {
            photosCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get(Source.CACHE)
                .await()
        }.getOrNull()
        cacheSnap?.documents?.forEach { doc ->
            doc.toObjectSafe<AreaPhoto>()?.copy(id = doc.id)?.let { item ->
                currentMap[doc.id] = item
            }
        }

        var watermark = getWatermark(uid, "photos_watermark")
        val nowCutoff = System.currentTimeMillis() + 60_000L
        if (watermark > nowCutoff) {
            watermark = currentMap.values
                .mapNotNull { it.updatedAt.takeIf { ts -> ts in 1L..nowCutoff } }
                .maxOrNull()
                ?: System.currentTimeMillis()
            setWatermark(uid, "photos_watermark", watermark)
        }
        if (watermark <= 0L) {
            if (currentMap.isNotEmpty()) {
                watermark = currentMap.values.maxOf {
                    if (it.updatedAt in 1L..nowCutoff) it.updatedAt else minOf(it.createdAt, nowCutoff)
                }.coerceAtLeast(1L)
                setWatermark(uid, "photos_watermark", watermark)
            } else {
                val initialSnap = runCatching {
                    photosCol(uid)
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .get(Source.DEFAULT)
                        .await()
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    close(err)
                }.getOrNull() ?: return@callbackFlow
                initialSnap.documents.forEach { doc ->
                    doc.toObjectSafe<AreaPhoto>()?.copy(id = doc.id)?.let { item ->
                        currentMap[doc.id] = item
                    }
                }
                watermark = (currentMap.values.maxOfOrNull {
                    if (it.updatedAt in 1L..nowCutoff) it.updatedAt else minOf(it.createdAt, nowCutoff)
                } ?: System.currentTimeMillis()).coerceAtLeast(1L)
                setWatermark(uid, "photos_watermark", watermark)
            }
        }

        trySend(currentMap.values.sortedByDescending { it.createdAt })

        val refreshJob = launch {
            localPhotosRefreshTrigger.collect {
                val refreshedSnap = runCatching {
                    photosCol(uid)
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .get(Source.CACHE)
                        .await()
                }.getOrNull()
                if (refreshedSnap != null) {
                    currentMap.clear()
                    refreshedSnap.documents.forEach { doc ->
                        doc.toObjectSafe<AreaPhoto>()?.copy(id = doc.id)?.let { item ->
                            currentMap[doc.id] = item
                        }
                    }
                    trySend(currentMap.values.sortedByDescending { it.createdAt })
                }
            }
        }

        val listener = photosCol(uid)
            .whereGreaterThan("updatedAt", watermark)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (currentMap.isNotEmpty() && isQuotaOrOfflineError(error)) {
                        Log.w(REPO_TAG, "Photos delta listener paused (${error.code}); keeping ${currentMap.size} cached photos")
                        return@addSnapshotListener
                    }
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.isEmpty) {
                    var maxSeen = watermark
                    snapshot.documents.forEach { doc ->
                        val item = doc.toObjectSafe<AreaPhoto>()?.copy(id = doc.id)
                        if (item != null) {
                            currentMap[doc.id] = item
                            maxSeen = maxOf(maxSeen, item.updatedAt, item.createdAt)
                        }
                    }
                    if (maxSeen > watermark) {
                        watermark = maxSeen
                        setWatermark(uid, "photos_watermark", watermark)
                    }
                    trySend(currentMap.values.sortedByDescending { it.createdAt })
                }
            }
        awaitClose {
            refreshJob.cancel()
            listener.remove()
        }
    }

    suspend fun getCachedAreaPhotosSnapshot(): List<AreaPhoto> {
        val uid = auth.currentUser?.uid ?: return emptyList()
        return runCatching {
            photosCol(uid)
                .get(Source.CACHE)
                .await()
                .documents
                .mapNotNull { doc -> doc.toObjectSafe<AreaPhoto>()?.copy(id = doc.id) }
        }.getOrDefault(emptyList())
    }

    suspend fun getAllPhotosForSyncLookup(): List<AreaPhoto> {
        val uid = auth.currentUser?.uid ?: return emptyList()
        val cached = getCachedAreaPhotosSnapshot()
        if (cached.isNotEmpty()) return cached
        return runCatching {
            val snap = photosCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get(Source.DEFAULT)
                .await()
            val nowCutoff = System.currentTimeMillis() + 60_000L
            val list = snap.documents.mapNotNull { doc -> doc.toObjectSafe<AreaPhoto>()?.copy(id = doc.id) }
            val maxTs = list.maxOfOrNull {
                if (it.updatedAt in 1L..nowCutoff) it.updatedAt else minOf(it.createdAt, nowCutoff)
            } ?: System.currentTimeMillis()
            if (list.isNotEmpty()) {
                setWatermark(uid, "photos_watermark", maxTs.coerceAtLeast(1L))
                localPhotosRefreshTrigger.tryEmit(Unit)
            }
            list
        }.getOrDefault(emptyList())
    }

    suspend fun getGalleryUploadRecordsSnapshot(): List<GalleryUploadRecord> {
        val uid = auth.currentUser?.uid ?: return emptyList()
        val nowCutoff = System.currentTimeMillis() + 60_000L
        var watermark = getWatermark(uid, "gallery_uploads_watermark")
        if (watermark > nowCutoff) watermark = 0L
        val cached = if (appContext != null) {
            runCatching {
                galleryUploadsCol(uid).get(Source.CACHE).await()
            }.getOrNull()
        } else null
        return runCatching {
            if (watermark > 0L && cached != null && !cached.isEmpty) {
                val delta = runCatching {
                    galleryUploadsCol(uid)
                        .whereGreaterThan("updatedAt", watermark)
                        .get(Source.DEFAULT)
                        .await()
                }.getOrNull()
                if (delta != null && !delta.isEmpty) {
                    val maxTs = delta.documents.mapNotNull { doc ->
                        doc.toObjectSafe<GalleryUploadRecord>()?.let { rec ->
                            if (rec.updatedAt in 1L..nowCutoff) rec.updatedAt else minOf(rec.uploadedAt, nowCutoff)
                        }
                    }.maxOrNull() ?: watermark
                    setWatermark(uid, "gallery_uploads_watermark", maxOf(watermark, maxTs).coerceAtLeast(1L))
                }
                galleryUploadsCol(uid)
                    .get(Source.CACHE)
                    .await()
                    .documents
                    .mapNotNull { doc -> doc.toObjectSafe<GalleryUploadRecord>()?.copy(id = doc.id) }
            } else {
                val snap = galleryUploadsCol(uid).get(Source.DEFAULT).await()
                val list = snap.documents.mapNotNull { doc ->
                    doc.toObjectSafe<GalleryUploadRecord>()?.copy(id = doc.id)
                }
                val maxTs = list.maxOfOrNull { rec ->
                    if (rec.updatedAt in 1L..nowCutoff) rec.updatedAt else minOf(rec.uploadedAt, nowCutoff)
                } ?: System.currentTimeMillis()
                setWatermark(uid, "gallery_uploads_watermark", maxTs.coerceAtLeast(1L))
                list
            }
        }.getOrElse {
            cached?.documents?.mapNotNull { doc ->
                doc.toObjectSafe<GalleryUploadRecord>()?.copy(id = doc.id)
            } ?: emptyList()
        }
    }

    private fun resolveGalleryRecordDocId(uid: String, record: GalleryUploadRecord): String =
        when {
            record.id.isNotBlank() -> record.id
            record.fileHash.isNotBlank() -> "gfile_${record.fileHash.take(40)}"
            record.imageHash.isNotBlank() -> "gimg_${record.imageHash.take(40)}"
            record.sourceUri.isNotBlank() -> "guri_${UUID.nameUUIDFromBytes("${uid}_${record.sourceUri}".toByteArray())}"
            record.photoId.isNotBlank() -> "gphoto_${record.photoId.take(64)}"
            else -> "grec_${UUID.randomUUID()}"
        }

    private fun galleryRecordPayload(uid: String, record: GalleryUploadRecord, now: Long): Map<String, Any> {
        val uploadedTs = if (record.uploadedAt > 0L) record.uploadedAt else now
        val updatedTs = maxOf(now, record.updatedAt + 1L)
        return mapOf(
            "photoId" to record.photoId.trim(),
            "sourceUri" to record.sourceUri.trim().take(1000),
            "sourceName" to record.sourceName.trim().take(300),
            "albumName" to record.albumName.trim().take(200),
            "treeUri" to record.treeUri.trim().take(1000),
            "fileHash" to record.fileHash.trim().take(128),
            "imageHash" to record.imageHash.trim().take(128),
            "sizeBytes" to record.sizeBytes,
            "lastModified" to record.lastModified,
            "uploadedAt" to uploadedTs,
            "updatedAt" to updatedTs,
            "userId" to uid
        )
    }

    suspend fun upsertGalleryUploadRecord(record: GalleryUploadRecord): Result<String> {
        return try {
            val uid = requireUid()
            val id = resolveGalleryRecordDocId(uid, record)
            val now = System.currentTimeMillis()
            val payload = galleryRecordPayload(uid, record, now)
            galleryUploadsCol(uid).document(id).set(payload).await()
            val prevWm = getWatermark(uid, "gallery_uploads_watermark")
            if (prevWm <= 0L) {
                setWatermark(uid, "gallery_uploads_watermark", now.coerceAtLeast(1L))
            }
            Result.success(id)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun upsertGalleryUploadRecordsBatch(records: List<GalleryUploadRecord>): Result<Int> {
        return try {
            val uid = requireUid()
            if (records.isEmpty()) return Result.success(0)
            val now = System.currentTimeMillis()
            var count = 0
            val uniqueById = LinkedHashMap<String, GalleryUploadRecord>()
            records.forEach { rec ->
                val id = resolveGalleryRecordDocId(uid, rec)
                uniqueById[id] = rec
            }
            uniqueById.entries.chunked(300).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { (id, rec) ->
                    batch.set(
                        galleryUploadsCol(uid).document(id),
                        galleryRecordPayload(uid, rec, now)
                    )
                    count++
                }
                batch.commit().await()
            }
            val prevWm = getWatermark(uid, "gallery_uploads_watermark")
            if (prevWm <= 0L) {
                setWatermark(uid, "gallery_uploads_watermark", now.coerceAtLeast(1L))
            }
            Result.success(count)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun refreshPhotosFromCloud(): Result<Int> = runCatching {
        val uid = requireUid()
        val watermark = getWatermark(uid, "photos_watermark")
        val cachedSnap = if (appContext != null) {
            runCatching { photosCol(uid).get(Source.CACHE).await() }.getOrNull()
        } else null
        if (watermark > 0L && cachedSnap != null && !cachedSnap.isEmpty) {
            val deltaSnap = photosCol(uid)
                .whereGreaterThan("updatedAt", watermark)
                .get(Source.DEFAULT)
                .await()
            val maxNewTs = deltaSnap.documents.mapNotNull { doc ->
                doc.toObjectSafe<AreaPhoto>()?.let { maxOf(it.updatedAt, it.createdAt) }
            }.maxOrNull() ?: watermark
            setWatermark(uid, "photos_watermark", maxOf(watermark, maxNewTs).coerceAtLeast(1L))
            localPhotosRefreshTrigger.tryEmit(Unit)
            runCatching { photosCol(uid).get(Source.CACHE).await().size() }.getOrElse { cachedSnap.size() }
        } else {
            val snap = photosCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get(Source.DEFAULT)
                .await()
            val maxTs = snap.documents.mapNotNull { doc ->
                doc.toObjectSafe<AreaPhoto>()?.let { maxOf(it.updatedAt, it.createdAt) }
            }.maxOrNull() ?: System.currentTimeMillis()
            setWatermark(uid, "photos_watermark", maxTs.coerceAtLeast(1L))
            localPhotosRefreshTrigger.tryEmit(Unit)
            snap.size()
        }
    }

    suspend fun upsertPhoto(photo: AreaPhoto): Result<String> {
        return try {
            val uid = requireUid()
            val id = photo.id.ifBlank { UUID.randomUUID().toString() }
            val now = System.currentTimeMillis()
            val safeUpdatedAt = maxOf(now, photo.updatedAt + 1L)
            val safeCreatedAt = if (photo.id.isBlank() || photo.createdAt <= 0L) now else photo.createdAt
            val allImgs = photo.allImagesBase64()
            val rawPrimary = allImgs.firstOrNull().orEmpty()
            val primaryImg = com.example.data.remote.ImageKitService.uploadIfConfigured(
                rawBase64OrUrl = rawPrimary,
                folder = "/shopkeep/photos",
                fileNamePrefix = "photo_${id.take(8)}"
            )
            val extraImgs = com.example.data.remote.ImageKitService.uploadBatchIfConfigured(
                items = allImgs.drop(1),
                folder = "/shopkeep/photos",
                fileNamePrefix = "photo_${id.take(8)}_e"
            )
            val resolvedSourceUri = photo.sourceUri.trim().ifBlank {
                photo.imageUri.trim().takeIf { it.startsWith("content://") }.orEmpty()
            }
            val resolvedImageHash = photo.sourceImageHash.trim().ifBlank {
                if (primaryImg.isNotBlank()) ImageUtils.sha256Hex(primaryImg) else ""
            }
            val payload = mapOf(
                "title" to photo.title.trim().ifBlank { "Shop Photo" }.take(200),
                "sharedName" to photo.sharedName.trim().take(200),
                "partyName" to photo.partyName.trim(),
                "price" to photo.price.trim(),
                "purchase" to photo.purchase.trim(),
                "category" to photo.category.trim().ifBlank { "Display Shelves" }.take(100),
                "tags" to photo.tags.trim(),
                "notes" to photo.notes.trim(),
                "piecesLeft" to photo.piecesLeft.trim(),
                "piecesLeftDate" to photo.piecesLeftDate.trim(),
                "piecesLeftHistory" to piecesLeftHistoryToMaps(
                    resolvePiecesLeftHistory(photo.piecesLeftHistory, photo.piecesLeft, photo.piecesLeftDate)
                ),
                "imageUri" to photo.imageUri,
                "imageBase64" to primaryImg,
                "extraImagesBase64" to extraImgs,
                "mediaType" to photo.mediaType,
                "sourceUri" to resolvedSourceUri.take(1000),
                "sourceName" to photo.sourceName.trim().take(300),
                "sourceFileHash" to photo.sourceFileHash.trim().take(128),
                "sourceImageHash" to resolvedImageHash.take(128),
                "sourceSizeBytes" to photo.sourceSizeBytes,
                "sourceLastModified" to photo.sourceLastModified,
                "createdAt" to safeCreatedAt,
                "updatedAt" to safeUpdatedAt,
                "userId" to uid
            )
            try {
                photosCol(uid).document(id).set(payload).await()
                localPhotosRefreshTrigger.tryEmit(Unit)
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                FirestoreError.logFirestoreError(t, OperationType.WRITE, "users/$uid/photos/$id")
                throw t
            }
            Result.success(id)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun addAreaPhotos(photos: List<AreaPhoto>): Result<Int> {
        return try {
            val uid = requireUid()
            if (photos.isEmpty()) return Result.success(0)
            val baseTime = System.currentTimeMillis()
            var savedCount = 0
            photos.chunked(5).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { photo ->
                    val id = photo.id.ifBlank { UUID.randomUUID().toString() }
                    val ts = baseTime + savedCount
                    val allImgs = photo.allImagesBase64()
                    val primaryImg = allImgs.firstOrNull().orEmpty()
                    val extraImgs = allImgs.drop(1)
                    val resolvedSourceUri = photo.sourceUri.trim().ifBlank {
                        photo.imageUri.trim().takeIf { it.startsWith("content://") }.orEmpty()
                    }
                    val resolvedImageHash = photo.sourceImageHash.trim().ifBlank {
                        if (primaryImg.isNotBlank()) ImageUtils.sha256Hex(primaryImg) else ""
                    }
                    val payload = mapOf(
                        "title" to photo.title.trim().ifBlank { "Shop Photo" }.take(200),
                        "sharedName" to photo.sharedName.trim().take(200),
                        "partyName" to photo.partyName.trim(),
                        "price" to photo.price.trim(),
                        "purchase" to photo.purchase.trim(),
                        "category" to photo.category.trim().ifBlank { "Display Shelves" }.take(100),
                        "tags" to photo.tags.trim(),
                        "notes" to photo.notes.trim(),
                        "piecesLeft" to photo.piecesLeft.trim(),
                        "piecesLeftDate" to photo.piecesLeftDate.trim(),
                        "piecesLeftHistory" to piecesLeftHistoryToMaps(
                            resolvePiecesLeftHistory(photo.piecesLeftHistory, photo.piecesLeft, photo.piecesLeftDate)
                        ),
                        "imageUri" to photo.imageUri,
                        "imageBase64" to primaryImg,
                        "extraImagesBase64" to extraImgs,
                        "mediaType" to photo.mediaType,
                        "sourceUri" to resolvedSourceUri.take(1000),
                        "sourceName" to photo.sourceName.trim().take(300),
                        "sourceFileHash" to photo.sourceFileHash.trim().take(128),
                        "sourceImageHash" to resolvedImageHash.take(128),
                        "sourceSizeBytes" to photo.sourceSizeBytes,
                        "sourceLastModified" to photo.sourceLastModified,
                        "createdAt" to ts,
                        "updatedAt" to ts,
                        "userId" to uid
                    )
                    batch.set(photosCol(uid).document(id), payload)
                    savedCount++
                }
                try {
                    batch.commit().await()
                } catch (t: Throwable) {
                    if (t is kotlinx.coroutines.CancellationException) throw t
                    FirestoreError.logFirestoreError(t, OperationType.WRITE, "users/$uid/photos")
                    throw t
                }
            }
            localPhotosRefreshTrigger.tryEmit(Unit)
            Result.success(savedCount)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun deletePhoto(photoId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        try {
            photosCol(uid).document(photoId).delete().await()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            FirestoreError.logFirestoreError(t, OperationType.DELETE, "users/$uid/photos/$photoId")
            throw t
        }
        localPhotosRefreshTrigger.tryEmit(Unit)
    }

    suspend fun renamePhotoCategory(oldName: String, newName: String): Result<Unit> = runCatching {
        val uid = requireUid()
        val trimmedOld = oldName.trim()
        val trimmedNew = newName.trim().take(100)
        require(trimmedNew.isNotEmpty()) { "Category name cannot be empty" }
        val allPhotos = photosCol(uid).getPreferringNonEmptyCache()
        val matching = allPhotos.documents.filter { doc ->
            doc.getString("category")?.trim()?.equals(trimmedOld, ignoreCase = true) == true
        }
        val now = System.currentTimeMillis()
        try {
            matching.chunked(350).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc ->
                    val safeTitle = doc.getString("title")?.trim()?.takeIf { it.isNotEmpty() }?.take(200)
                    val created = doc.getLong("createdAt")
                    val docUid = doc.getString("userId")
                    if (safeTitle == null || (doc.getString("title")?.length ?: 0) > 200 || created == null || docUid != uid) {
                        batch.set(
                            doc.reference,
                            mapOf(
                                "title" to (safeTitle ?: "Shop Photo"),
                                "category" to trimmedNew,
                                "createdAt" to (created ?: now),
                                "updatedAt" to now,
                                "userId" to uid
                            ),
                            SetOptions.merge()
                        )
                    } else {
                        batch.update(doc.reference, mapOf("category" to trimmedNew, "updatedAt" to now))
                    }
                }
                batch.commit().await()
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            FirestoreError.logFirestoreError(t, OperationType.UPDATE, "users/$uid/photos")
            throw t
        }
        localPhotosRefreshTrigger.tryEmit(Unit)
    }

    suspend fun deletePhotosInCategory(categoryName: String): Result<Int> = runCatching {
        val uid = requireUid()
        val trimmed = categoryName.trim()
        require(trimmed.isNotEmpty()) { "Category name cannot be empty" }
        val allPhotos = photosCol(uid).getPreferringNonEmptyCache()
        val matching = allPhotos.documents.filter { doc ->
            doc.getString("category")?.trim()?.equals(trimmed, ignoreCase = true) == true
        }
        try {
            matching.chunked(350).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc ->
                    batch.delete(doc.reference)
                }
                batch.commit().await()
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            FirestoreError.logFirestoreError(t, OperationType.DELETE, "users/$uid/photos")
            throw t
        }
        localPhotosRefreshTrigger.tryEmit(Unit)
        matching.size
    }

    // --- PERSONAL CHECKLIST ITEMS & CATEGORIES ---
    fun observeChecklistItems(): Flow<List<ChecklistItem>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            close(IllegalStateException("Unauthenticated"))
            return@callbackFlow
        }
        if (appContext == null) {
            val listener = checklistItemsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }
                    val list = snapshot?.documents?.mapNotNull { doc ->
                        doc.toObjectSafe<ChecklistItem>()?.copy(id = doc.id)
                    } ?: emptyList()
                    trySend(list)
                }
            awaitClose { listener.remove() }
            return@callbackFlow
        }

        val currentMap = LinkedHashMap<String, ChecklistItem>()
        val cacheSnap = runCatching {
            checklistItemsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get(Source.CACHE)
                .await()
        }.getOrNull()
        cacheSnap?.documents?.forEach { doc ->
            doc.toObjectSafe<ChecklistItem>()?.copy(id = doc.id)?.let { item ->
                currentMap[doc.id] = item
            }
        }

        var watermark = getWatermark(uid, "checklist_watermark")
        if (watermark <= 0L) {
            if (currentMap.isNotEmpty()) {
                watermark = currentMap.values.maxOf { maxOf(it.updatedAt, it.createdAt) }.coerceAtLeast(1L)
                setWatermark(uid, "checklist_watermark", watermark)
            } else {
                val initialSnap = runCatching {
                    checklistItemsCol(uid)
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .get(Source.DEFAULT)
                        .await()
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    close(err)
                }.getOrNull() ?: return@callbackFlow
                initialSnap.documents.forEach { doc ->
                    doc.toObjectSafe<ChecklistItem>()?.copy(id = doc.id)?.let { item ->
                        currentMap[doc.id] = item
                    }
                }
                watermark = (currentMap.values.maxOfOrNull { maxOf(it.updatedAt, it.createdAt) }
                    ?: System.currentTimeMillis()).coerceAtLeast(1L)
                setWatermark(uid, "checklist_watermark", watermark)
            }
        }

        trySend(currentMap.values.sortedByDescending { it.createdAt })

        val refreshJob = launch {
            localChecklistRefreshTrigger.collect {
                val refreshedSnap = runCatching {
                    checklistItemsCol(uid)
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .get(Source.CACHE)
                        .await()
                }.getOrNull()
                if (refreshedSnap != null) {
                    currentMap.clear()
                    refreshedSnap.documents.forEach { doc ->
                        doc.toObjectSafe<ChecklistItem>()?.copy(id = doc.id)?.let { item ->
                            currentMap[doc.id] = item
                        }
                    }
                    trySend(currentMap.values.sortedByDescending { it.createdAt })
                }
            }
        }

        val listener = checklistItemsCol(uid)
            .whereGreaterThan("updatedAt", watermark)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (currentMap.isNotEmpty() && isQuotaOrOfflineError(error)) {
                        Log.w(REPO_TAG, "Checklist delta listener paused (${error.code}); keeping ${currentMap.size} cached items")
                        return@addSnapshotListener
                    }
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.isEmpty) {
                    var maxSeen = watermark
                    snapshot.documents.forEach { doc ->
                        val item = doc.toObjectSafe<ChecklistItem>()?.copy(id = doc.id)
                        if (item != null) {
                            currentMap[doc.id] = item
                            maxSeen = maxOf(maxSeen, item.updatedAt, item.createdAt)
                        }
                    }
                    if (maxSeen > watermark) {
                        watermark = maxSeen
                        setWatermark(uid, "checklist_watermark", watermark)
                    }
                    trySend(currentMap.values.sortedByDescending { it.createdAt })
                }
            }
        awaitClose {
            refreshJob.cancel()
            listener.remove()
        }
    }

    suspend fun refreshChecklistFromCloud(): Result<Int> = runCatching {
        val uid = requireUid()
        val watermark = getWatermark(uid, "checklist_watermark")
        val cachedSnap = if (appContext != null) {
            runCatching { checklistItemsCol(uid).get(Source.CACHE).await() }.getOrNull()
        } else null
        if (watermark > 0L && cachedSnap != null && !cachedSnap.isEmpty) {
            val deltaSnap = checklistItemsCol(uid)
                .whereGreaterThan("updatedAt", watermark)
                .get(Source.DEFAULT)
                .await()
            val maxNewTs = deltaSnap.documents.mapNotNull { doc ->
                doc.toObjectSafe<ChecklistItem>()?.let { maxOf(it.updatedAt, it.createdAt) }
            }.maxOrNull() ?: watermark
            setWatermark(uid, "checklist_watermark", maxOf(watermark, maxNewTs).coerceAtLeast(1L))
            localChecklistRefreshTrigger.tryEmit(Unit)
            runCatching { checklistItemsCol(uid).get(Source.CACHE).await().size() }.getOrElse { cachedSnap.size() }
        } else {
            val snap = checklistItemsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get(Source.DEFAULT)
                .await()
            val maxTs = snap.documents.mapNotNull { doc ->
                doc.toObjectSafe<ChecklistItem>()?.let { maxOf(it.updatedAt, it.createdAt) }
            }.maxOrNull() ?: System.currentTimeMillis()
            setWatermark(uid, "checklist_watermark", maxTs.coerceAtLeast(1L))
            localChecklistRefreshTrigger.tryEmit(Unit)
            snap.size()
        }
    }

    suspend fun upsertChecklistItem(item: ChecklistItem): Result<String> = runCatching {
        val uid = requireUid()
        val id = item.id.ifBlank { UUID.randomUUID().toString() }
        val now = System.currentTimeMillis()
        val safeUpdatedAt = maxOf(now, item.updatedAt + 1L)
        val allImgs = item.allImagesBase64()
        val primaryImg = com.example.data.remote.ImageKitService.uploadIfConfigured(
            rawBase64OrUrl = allImgs.firstOrNull().orEmpty(),
            folder = "/shopkeep/checklist",
            fileNamePrefix = "chk_${id.take(8)}"
        )
        val extraImgs = com.example.data.remote.ImageKitService.uploadBatchIfConfigured(
            items = allImgs.drop(1),
            folder = "/shopkeep/checklist",
            fileNamePrefix = "chk_${id.take(8)}_e"
        )
        val payload = mapOf(
            "title" to item.title.trim().ifBlank { if (primaryImg.isNotBlank()) "Photo Note" else "Stock Item" }.take(200),
            "sharedName" to item.sharedName.trim().take(200),
            "partyName" to item.partyName.trim(),
            "price" to item.price.trim(),
            "purchase" to item.purchase.trim(),
            "quantity" to item.quantity.trim(),
            "category" to item.category.trim().ifBlank { "General Stock" }.take(100),
            "tags" to item.tags.trim(),
            "notes" to item.notes.trim(),
            "piecesLeft" to item.piecesLeft.trim(),
            "piecesLeftDate" to item.piecesLeftDate.trim(),
            "piecesLeftHistory" to piecesLeftHistoryToMaps(
                resolvePiecesLeftHistory(item.piecesLeftHistory, item.piecesLeft, item.piecesLeftDate)
            ),
            "isChecked" to item.isChecked,
            "isDeleted" to item.isDeleted,
            "imageBase64" to primaryImg,
            "extraImagesBase64" to extraImgs,
            "orderIndex" to item.orderIndex,
            "createdAt" to if (item.id.isBlank() || item.createdAt <= 0L) now else item.createdAt,
            "updatedAt" to safeUpdatedAt,
            "userId" to uid
        )
        checklistItemsCol(uid).document(id).set(payload).await()
        localChecklistRefreshTrigger.tryEmit(Unit)
        id
    }

    suspend fun addChecklistPhotoNotes(items: List<ChecklistItem>): Result<Int> = runCatching {
        val uid = requireUid()
        if (items.isEmpty()) return@runCatching 0
        val baseTime = System.currentTimeMillis()
        var savedCount = 0
        items.chunked(5).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { item ->
                val id = item.id.ifBlank { UUID.randomUUID().toString() }
                val ts = baseTime + savedCount
                val allImgs = item.allImagesBase64()
                val primaryImg = com.example.data.remote.ImageKitService.uploadIfConfigured(
                    rawBase64OrUrl = allImgs.firstOrNull().orEmpty(),
                    folder = "/shopkeep/checklist",
                    fileNamePrefix = "chk_${id.take(8)}"
                )
                val extraImgs = com.example.data.remote.ImageKitService.uploadBatchIfConfigured(
                    items = allImgs.drop(1),
                    folder = "/shopkeep/checklist",
                    fileNamePrefix = "chk_${id.take(8)}_e"
                )
                val payload = mapOf(
                    "title" to item.title.trim().ifBlank { "Photo Note" }.take(200),
                    "sharedName" to item.sharedName.trim().take(200),
                    "partyName" to item.partyName.trim(),
                    "price" to item.price.trim(),
                    "purchase" to item.purchase.trim(),
                    "quantity" to item.quantity.trim(),
                    "category" to item.category.trim().ifBlank { "General Stock" }.take(100),
                    "tags" to item.tags.trim(),
                    "notes" to item.notes.trim(),
                    "piecesLeft" to item.piecesLeft.trim(),
                    "piecesLeftDate" to item.piecesLeftDate.trim(),
                    "piecesLeftHistory" to piecesLeftHistoryToMaps(
                        resolvePiecesLeftHistory(item.piecesLeftHistory, item.piecesLeft, item.piecesLeftDate)
                    ),
                    "isChecked" to item.isChecked,
                    "isDeleted" to false,
                    "imageBase64" to primaryImg,
                    "extraImagesBase64" to extraImgs,
                    "orderIndex" to item.orderIndex,
                    "createdAt" to ts,
                    "updatedAt" to ts,
                    "userId" to uid
                )
                batch.set(checklistItemsCol(uid).document(id), payload)
                savedCount++
            }
            batch.commit().await()
        }
        localChecklistRefreshTrigger.tryEmit(Unit)
        savedCount
    }

    suspend fun deleteChecklistItem(itemId: String, permanent: Boolean = false): Result<Unit> = runCatching {
        val uid = requireUid()
        if (permanent) {
            checklistItemsCol(uid).document(itemId).delete().await()
            localChecklistRefreshTrigger.tryEmit(Unit)
        } else {
            checklistItemsCol(uid).document(itemId).update(
                mapOf("isDeleted" to true, "updatedAt" to System.currentTimeMillis())
            ).await()
        }
    }

    suspend fun restoreChecklistItem(itemId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        checklistItemsCol(uid).document(itemId).update(
            mapOf("isDeleted" to false, "updatedAt" to System.currentTimeMillis())
        ).await()
    }

    suspend fun toggleChecklistItemChecked(itemId: String, isChecked: Boolean): Result<Unit> = runCatching {
        val uid = requireUid()
        val now = System.currentTimeMillis()
        checklistItemsCol(uid).document(itemId).update(
            mapOf("isChecked" to isChecked, "updatedAt" to now)
        ).await()
        localChecklistRefreshTrigger.tryEmit(Unit)
    }

    suspend fun reorderPersonalChecklistItems(orderedItemIds: List<String>): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleanedIds = orderedItemIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanedIds.isEmpty()) return@runCatching
        val now = System.currentTimeMillis()
        cleanedIds.withIndex().chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { (idx, id) ->
                batch.update(
                    checklistItemsCol(uid).document(id),
                    mapOf("orderIndex" to idx + 1, "updatedAt" to now)
                )
            }
            batch.commit().await()
        }
    }

    fun observeChecklistCategories(): Flow<List<ChecklistCategory>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            close(IllegalStateException("Unauthenticated"))
            return@callbackFlow
        }
        var hasEmitted = false
        val listener = checklistCatsCol(uid)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (hasEmitted && isQuotaOrOfflineError(error)) {
                        Log.w(REPO_TAG, "Checklist categories listener paused (${error.code}); keeping cached data")
                        return@addSnapshotListener
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObjectSafe<ChecklistCategory>()?.copy(id = doc.id)
                } ?: emptyList()
                hasEmitted = true
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun upsertChecklistCategory(category: ChecklistCategory): Result<String> = runCatching {
        val uid = requireUid()
        val trimmed = category.name.trim().take(100)
        require(trimmed.isNotEmpty()) { "Category name cannot be empty" }
        val id = category.id.ifBlank { categoryKey(trimmed) }
        val payload = mapOf(
            "name" to trimmed,
            "isHidden" to category.isHidden,
            "sortOrder" to category.sortOrder,
            "createdAt" to if (category.id.isBlank()) System.currentTimeMillis() else category.createdAt,
            "userId" to uid
        )
        checklistCatsCol(uid).document(id).set(payload, SetOptions.merge()).await()
        if (!category.isHidden) {
            runCatching {
                checklistCatsCol(uid).document("hidden_${categoryKey(trimmed)}").delete().await()
            }
        }
        id
    }

    suspend fun renameChecklistCategory(
        oldName: String,
        newName: String,
        isDefaultCategory: Boolean
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val trimmedOld = oldName.trim()
        val trimmedNew = newName.trim().take(100)
        require(trimmedNew.isNotEmpty()) { "Category name cannot be empty" }

        val allItemsSnap = checklistItemsCol(uid).getPreferringNonEmptyCache()
        val matchingItems = allItemsSnap.documents.filter { doc ->
            doc.getString("category")?.trim()?.equals(trimmedOld, ignoreCase = true) == true
        }
        val allCatsSnap = checklistCatsCol(uid).getPreferringNonEmptyCache()
        val matchingCats = allCatsSnap.documents.filter { doc ->
            val catName = doc.getString("name")?.trim() ?: ""
            val isHiddenFlag = doc.getBoolean("isHidden") == true
            !isHiddenFlag && catName.equals(trimmedOld, ignoreCase = true)
        }

        val now = System.currentTimeMillis()
        try {
            matchingItems.chunked(350).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc ->
                    val rawTitle = doc.getString("title")?.trim().orEmpty()
                    val created = doc.getLong("createdAt")
                    val docUid = doc.getString("userId")
                    val isChecked = doc.getBoolean("isChecked")
                    val isDeleted = doc.getBoolean("isDeleted")
                    if (rawTitle.isEmpty() || rawTitle.length > 200 || created == null || docUid != uid || isChecked == null || isDeleted == null) {
                        batch.set(
                            doc.reference,
                            mapOf(
                                "title" to rawTitle.ifBlank { "Stock Item" }.take(200),
                                "category" to trimmedNew,
                                "isChecked" to (isChecked ?: false),
                                "isDeleted" to (isDeleted ?: false),
                                "createdAt" to (created ?: now),
                                "updatedAt" to now,
                                "userId" to uid
                            ),
                            SetOptions.merge()
                        )
                    } else {
                        batch.update(doc.reference, mapOf("category" to trimmedNew, "updatedAt" to now))
                    }
                }
                batch.commit().await()
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            FirestoreError.logFirestoreError(t, OperationType.UPDATE, "users/$uid/checklist_items")
            throw t
        }

        val catBatch = firestore.batch()
        matchingCats.forEach { doc ->
            catBatch.delete(doc.reference)
        }
        // Clear any old hidden marker for the target category name so it stays visible
        catBatch.delete(checklistCatsCol(uid).document("hidden_${categoryKey(trimmedNew)}"))

        if (isDefaultCategory && !trimmedOld.equals(trimmedNew, ignoreCase = true)) {
            val hiddenOldRef = checklistCatsCol(uid).document("hidden_${categoryKey(trimmedOld)}")
            catBatch.set(
                hiddenOldRef,
                mapOf(
                    "name" to trimmedOld,
                    "isHidden" to true,
                    "sortOrder" to 0,
                    "createdAt" to now,
                    "userId" to uid
                )
            )
        }

        val newCatRef = checklistCatsCol(uid).document(categoryKey(trimmedNew))
        catBatch.set(
            newCatRef,
            mapOf(
                "name" to trimmedNew,
                "isHidden" to false,
                "sortOrder" to 0,
                "createdAt" to now,
                "userId" to uid
            )
        )
        catBatch.commit().await()
    }

    suspend fun deleteChecklistCategory(
        categoryName: String,
        isDefaultCategory: Boolean,
        moveItemsTo: String? = null
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val trimmed = categoryName.trim().take(100)
        require(trimmed.isNotEmpty()) { "Category name cannot be empty" }

        val allItemsSnap = checklistItemsCol(uid).getPreferringNonEmptyCache()
        val matchingItems = allItemsSnap.documents.filter { doc ->
            doc.getString("category")?.trim()?.equals(trimmed, ignoreCase = true) == true &&
                doc.getBoolean("isDeleted") != true
        }
        val now = System.currentTimeMillis()
        val targetCategory = moveItemsTo?.trim()?.take(100)?.takeIf { it.isNotEmpty() }

        matchingItems.chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { doc ->
                if (targetCategory != null) {
                    batch.update(doc.reference, mapOf("category" to targetCategory, "updatedAt" to now))
                } else {
                    batch.update(doc.reference, mapOf("isDeleted" to true, "updatedAt" to now))
                }
            }
            batch.commit().await()
        }

        val allCatsSnap = checklistCatsCol(uid).getPreferringNonEmptyCache()
        val matchingCats = allCatsSnap.documents.filter { doc ->
            doc.getString("name")?.trim()?.equals(trimmed, ignoreCase = true) == true &&
                doc.getBoolean("isHidden") != true
        }

        val catBatch = firestore.batch()
        matchingCats.forEach { doc -> catBatch.delete(doc.reference) }
        if (isDefaultCategory) {
            catBatch.set(
                checklistCatsCol(uid).document("hidden_${categoryKey(trimmed)}"),
                mapOf(
                    "name" to trimmed,
                    "isHidden" to true,
                    "sortOrder" to 0,
                    "createdAt" to now,
                    "userId" to uid
                )
            )
        }
        if (targetCategory != null) {
            catBatch.delete(checklistCatsCol(uid).document("hidden_${categoryKey(targetCategory)}"))
        }
        catBatch.commit().await()
    }

    suspend fun moveChecklistItemsCategory(
        itemIds: List<String>,
        targetCategory: String,
        unmarkAfterMove: Boolean = false
    ): Result<Int> = runCatching {
        val uid = requireUid()
        val cleanIds = itemIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val trimmedTarget = targetCategory.trim().take(100)
        require(trimmedTarget.isNotEmpty()) { "Category name cannot be empty" }
        if (cleanIds.isEmpty()) return@runCatching 0

        val now = System.currentTimeMillis()
        val updates = mutableMapOf<String, Any>(
            "category" to trimmedTarget,
            "updatedAt" to now
        )
        if (unmarkAfterMove) {
            updates["isChecked"] = false
        }

        cleanIds.chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { id ->
                batch.update(checklistItemsCol(uid).document(id), updates)
            }
            batch.commit().await()
        }

        val catDocRef = checklistCatsCol(uid).document(categoryKey(trimmedTarget))
        runCatching {
            catDocRef.set(
                mapOf(
                    "name" to trimmedTarget,
                    "isHidden" to false,
                    "createdAt" to now,
                    "userId" to uid
                ),
                SetOptions.merge()
            ).await()
            checklistCatsCol(uid).document("hidden_${categoryKey(trimmedTarget)}").delete().await()
        }
        cleanIds.size
    }

    suspend fun moveChecklistItemsToPhotosAlbum(
        items: List<ChecklistItem>,
        targetAlbum: String
    ): Result<Int> = runCatching {
        val uid = requireUid()
        val cleanAlbum = targetAlbum.trim().take(100)
        require(cleanAlbum.isNotEmpty()) { "Album name cannot be empty" }
        val photoItems = items.filter { it.id.isNotBlank() && it.allImagesBase64().isNotEmpty() }.distinctBy { it.id }
        if (photoItems.isEmpty()) return@runCatching 0

        val now = System.currentTimeMillis()
        val areaPhotos = photoItems.mapIndexed { idx, item ->
            val allImgs = item.allImagesBase64()
            val primaryImg = allImgs.firstOrNull().orEmpty()
            val qtyPrefix = item.quantity.trim()
                .takeIf { it.isNotEmpty() && !item.notes.contains("Qty:", ignoreCase = true) }
                ?.let { "Qty: $it" }
            val mergedNotes = listOfNotNull(
                qtyPrefix,
                item.notes.trim().takeIf { it.isNotEmpty() }
            ).joinToString(" • ")
            AreaPhoto(
                id = UUID.randomUUID().toString(),
                title = item.title.trim().ifBlank { "Shop Photo" }.take(200),
                sharedName = item.sharedName.trim().take(200),
                partyName = item.partyName.trim(),
                price = item.price.trim(),
                purchase = item.purchase.trim(),
                category = cleanAlbum,
                tags = item.tags.trim(),
                notes = mergedNotes,
                piecesLeft = item.piecesLeft.trim(),
                piecesLeftDate = item.piecesLeftDate.trim(),
                piecesLeftHistory = resolvePiecesLeftHistory(
                    item.piecesLeftHistory,
                    item.piecesLeft,
                    item.piecesLeftDate
                ),
                imageUri = "",
                imageBase64 = primaryImg,
                extraImagesBase64 = allImgs.drop(1),
                sourceImageHash = if (primaryImg.isNotBlank()) ImageUtils.sha256Hex(primaryImg) else "",
                createdAt = now + idx,
                updatedAt = now + idx,
                userId = uid
            )
        }

        // Write to Photos collection first, then remove from Checklist only if destination write succeeds
        addAreaPhotos(areaPhotos).getOrThrow()

        photoItems.chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { item ->
                batch.delete(checklistItemsCol(uid).document(item.id))
            }
            batch.commit().await()
        }
        localChecklistRefreshTrigger.tryEmit(Unit)
        photoItems.size
    }

    suspend fun movePhotosToChecklistCategory(
        photos: List<AreaPhoto>,
        targetCategory: String
    ): Result<Int> = runCatching {
        val uid = requireUid()
        val cleanCat = targetCategory.trim().take(100)
        require(cleanCat.isNotEmpty()) { "Category name cannot be empty" }
        val validPhotos = photos.filter { it.id.isNotBlank() && it.allImagesBase64().isNotEmpty() }.distinctBy { it.id }
        if (validPhotos.isEmpty()) return@runCatching 0

        val now = System.currentTimeMillis()
        val checklistItems = validPhotos.mapIndexed { idx, photo ->
            val allImgs = photo.allImagesBase64()
            ChecklistItem(
                id = UUID.randomUUID().toString(),
                title = photo.title.trim().ifBlank { "Photo Note" }.take(200),
                sharedName = photo.sharedName.trim().take(200),
                partyName = photo.partyName.trim(),
                price = photo.price.trim(),
                purchase = photo.purchase.trim(),
                quantity = "",
                category = cleanCat,
                tags = photo.tags.trim(),
                notes = photo.notes.trim(),
                piecesLeft = photo.piecesLeft.trim(),
                piecesLeftDate = photo.piecesLeftDate.trim(),
                piecesLeftHistory = resolvePiecesLeftHistory(
                    photo.piecesLeftHistory,
                    photo.piecesLeft,
                    photo.piecesLeftDate
                ),
                isChecked = false,
                isDeleted = false,
                imageBase64 = allImgs.firstOrNull().orEmpty(),
                extraImagesBase64 = allImgs.drop(1),
                createdAt = now + idx,
                updatedAt = now + idx,
                userId = uid
            )
        }

        // Write to Checklist collection first, ensure category exists/visible, then delete from Photos
        addChecklistPhotoNotes(checklistItems).getOrThrow()

        runCatching {
            checklistCatsCol(uid).document(categoryKey(cleanCat)).set(
                mapOf(
                    "name" to cleanCat,
                    "isHidden" to false,
                    "createdAt" to now,
                    "userId" to uid
                ),
                SetOptions.merge()
            ).await()
            checklistCatsCol(uid).document("hidden_${categoryKey(cleanCat)}").delete().await()
        }

        validPhotos.chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { photo ->
                batch.delete(photosCol(uid).document(photo.id))
            }
            batch.commit().await()
        }
        localPhotosRefreshTrigger.tryEmit(Unit)
        validPhotos.size
    }

    suspend fun movePhotosToAlbum(
        photoIds: List<String>,
        targetAlbum: String
    ): Result<Int> = runCatching {
        val uid = requireUid()
        val cleanIds = photoIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val cleanAlbum = targetAlbum.trim().take(100)
        require(cleanAlbum.isNotEmpty()) { "Album name cannot be empty" }
        if (cleanIds.isEmpty()) return@runCatching 0

        val now = System.currentTimeMillis()
        cleanIds.chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { id ->
                batch.update(
                    photosCol(uid).document(id),
                    mapOf("category" to cleanAlbum, "updatedAt" to now)
                )
            }
            batch.commit().await()
        }
        localPhotosRefreshTrigger.tryEmit(Unit)
        cleanIds.size
    }

    suspend fun unmarkChecklistItems(itemIds: List<String>): Result<Int> = runCatching {
        val uid = requireUid()
        val cleanIds = itemIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) return@runCatching 0

        val now = System.currentTimeMillis()
        val updates = mapOf<String, Any>(
            "isChecked" to false,
            "updatedAt" to now
        )
        cleanIds.chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { id ->
                batch.update(checklistItemsCol(uid).document(id), updates)
            }
            batch.commit().await()
        }
        cleanIds.size
    }

    suspend fun reorderPersonalCategories(orderedNames: List<String>): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleaned = orderedNames
            .map { it.trim().take(100) }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
        if (cleaned.isEmpty()) return@runCatching
        val existingSnap = checklistCatsCol(uid).getPreferringNonEmptyCache()
        val createdAtByDocId = existingSnap.documents.associate { doc ->
            doc.id to (doc.getLong("createdAt") ?: System.currentTimeMillis())
        }
        val now = System.currentTimeMillis()
        try {
            cleaned.withIndex().chunked(350).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { (idx, name) ->
                    val docId = categoryKey(name)
                    val docRef = checklistCatsCol(uid).document(docId)
                    batch.set(
                        docRef,
                        mapOf(
                            "name" to name,
                            "isHidden" to false,
                            "sortOrder" to idx + 1,
                            "createdAt" to (createdAtByDocId[docId] ?: now),
                            "userId" to uid
                        ),
                        SetOptions.merge()
                    )
                }
                batch.commit().await()
            }
            userDoc(uid).set(
                mapOf(
                    "uid" to uid,
                    "updatedAt" to now
                ),
                SetOptions.merge()
            ).await()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            FirestoreError.logFirestoreError(t, OperationType.WRITE, "users/$uid/checklist_categories")
            throw t
        }
    }

    // --- SHARED COLLABORATIVE CHECKLISTS ---
    fun observeMySharedChecklists(): Flow<List<SharedChecklist>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            close(IllegalStateException("Unauthenticated"))
            return@callbackFlow
        }
        var hasEmitted = false
        val listener = sharedChecklistsCol()
            .whereArrayContains("memberIds", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (hasEmitted && isQuotaOrOfflineError(error)) {
                        Log.w(REPO_TAG, "Shared checklists listener paused (${error.code}); keeping cached data")
                        return@addSnapshotListener
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObjectSafe<SharedChecklist>()?.copy(id = doc.id)
                }?.filter {
                    it.id != PUBLIC_DEFAULT_BOARD_ID && it.shareCode != PUBLIC_DEFAULT_BOARD_ID
                }?.sortedWith(
                    compareBy<SharedChecklist> { if (it.sortOrder > 0) it.sortOrder else Int.MAX_VALUE }
                        .thenComparator { a, b -> CategorySortHelper.compareNaturally(a.title, b.title) }
                        .thenByDescending { it.updatedAt }
                ) ?: emptyList()
                hasEmitted = true
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun fetchMySharedChecklistsOnce(
        uid: String,
        forceServer: Boolean = false
    ): Result<List<SharedChecklist>> = runCatching {
        val source = if (forceServer) Source.DEFAULT else Source.CACHE
        val query = sharedChecklistsCol().whereArrayContains("memberIds", uid)
        val snap = if (forceServer) {
            query.get(source).await()
        } else {
            query.getPreferringNonEmptyCache()
        }
        snap.documents.mapNotNull { doc ->
            doc.toObjectSafe<SharedChecklist>()?.copy(id = doc.id)
        }.filter {
            it.id != PUBLIC_DEFAULT_BOARD_ID && it.shareCode != PUBLIC_DEFAULT_BOARD_ID
        }.sortedWith(
            compareBy<SharedChecklist> { if (it.sortOrder > 0) it.sortOrder else Int.MAX_VALUE }
                .thenComparator { a, b -> CategorySortHelper.compareNaturally(a.title, b.title) }
                .thenByDescending { it.updatedAt }
        )
    }

    fun observeSharedChecklist(shareCode: String): Flow<SharedChecklist?> = callbackFlow {
        val normalized = shareCode.trim().uppercase()
        if (normalized.isEmpty()) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val docRef = sharedChecklistsCol().document(normalized)
        var hasEmitted = false
        if (appContext != null) {
            val cached = runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
            if (cached != null && cached.exists()) {
                cached.toObjectSafe<SharedChecklist>()?.copy(id = cached.id)?.let {
                    hasEmitted = true
                    trySend(it)
                }
            }
        }
        val listener = docRef
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (hasEmitted && isQuotaOrOfflineError(error)) {
                        Log.w(REPO_TAG, "Shared board listener paused for $normalized (${error.code}); keeping cached board")
                        return@addSnapshotListener
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val board = snapshot?.toObjectSafe<SharedChecklist>()?.copy(id = snapshot.id)
                hasEmitted = true
                trySend(board)
            }
        awaitClose { listener.remove() }
    }

    fun observeSharedChecklistItems(shareCode: String): Flow<List<SharedChecklistItem>> = callbackFlow {
        val normalized = shareCode.trim().uppercase()
        if (normalized.isEmpty()) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val uid = auth.currentUser?.uid ?: "anon"
        if (appContext == null) {
            val listener = sharedChecklistsCol().document(normalized)
                .collection("items")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }
                    val items = snapshot?.documents?.mapNotNull { doc ->
                        doc.toObjectSafe<SharedChecklistItem>()?.copy(id = doc.id)
                    }?.filter { !it.isDeleted } ?: emptyList()
                    trySend(items)
                }
            awaitClose { listener.remove() }
            return@callbackFlow
        }

        val itemsCol = sharedChecklistsCol().document(normalized).collection("items")
        val wmKey = "shared_items_wm_$normalized"
        val currentMap = LinkedHashMap<String, SharedChecklistItem>()
        val cacheSnap = runCatching {
            itemsCol.orderBy("createdAt", Query.Direction.DESCENDING)
                .get(Source.CACHE)
                .await()
        }.getOrNull()
        cacheSnap?.documents?.forEach { doc ->
            doc.toObjectSafe<SharedChecklistItem>()?.copy(id = doc.id)?.let { item ->
                currentMap[doc.id] = item
            }
        }

        var watermark = getWatermark(uid, wmKey)
        if (watermark <= 0L) {
            if (currentMap.isNotEmpty()) {
                watermark = currentMap.values.maxOf { maxOf(it.updatedAt, it.createdAt) }.coerceAtLeast(1L)
                setWatermark(uid, wmKey, watermark)
                setKnownEmptyFlag(uid, wmKey, false)
            } else {
                val initialSnap = runCatching {
                    itemsCol.orderBy("createdAt", Query.Direction.DESCENDING)
                        .get(Source.DEFAULT)
                        .await()
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    close(err)
                }.getOrNull() ?: return@callbackFlow
                initialSnap.documents.forEach { doc ->
                    doc.toObjectSafe<SharedChecklistItem>()?.copy(id = doc.id)?.let { item ->
                        currentMap[doc.id] = item
                    }
                }
                watermark = (currentMap.values.maxOfOrNull { maxOf(it.updatedAt, it.createdAt) }
                    ?: System.currentTimeMillis()).coerceAtLeast(1L)
                setWatermark(uid, wmKey, watermark)
                setKnownEmptyFlag(uid, wmKey, initialSnap.isEmpty)
            }
        }

        trySend(currentMap.values.filter { !it.isDeleted }.sortedByDescending { it.createdAt })

        val refreshJob = launch {
            localSharedItemsRefreshTrigger.collect { changedCode ->
                if (changedCode == normalized) {
                    val refreshedSnap = runCatching {
                        itemsCol.orderBy("createdAt", Query.Direction.DESCENDING)
                            .get(Source.CACHE)
                            .await()
                    }.getOrNull()
                    if (refreshedSnap != null) {
                        currentMap.clear()
                        refreshedSnap.documents.forEach { doc ->
                            doc.toObjectSafe<SharedChecklistItem>()?.copy(id = doc.id)?.let { item ->
                                currentMap[doc.id] = item
                            }
                        }
                        trySend(currentMap.values.filter { !it.isDeleted }.sortedByDescending { it.createdAt })
                    }
                }
            }
        }

        val listener = itemsCol
            .whereGreaterThan("updatedAt", watermark)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (currentMap.isNotEmpty() && isQuotaOrOfflineError(error)) {
                        Log.w(REPO_TAG, "Shared items delta listener paused (${error.code}); keeping ${currentMap.size} cached items")
                        return@addSnapshotListener
                    }
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.isEmpty) {
                    var maxSeen = watermark
                    snapshot.documents.forEach { doc ->
                        val item = doc.toObjectSafe<SharedChecklistItem>()?.copy(id = doc.id)
                        if (item != null) {
                            currentMap[doc.id] = item
                            maxSeen = maxOf(maxSeen, item.updatedAt, item.createdAt)
                        }
                    }
                    if (maxSeen > watermark) {
                        watermark = maxSeen
                        setWatermark(uid, wmKey, watermark)
                    }
                    setKnownEmptyFlag(uid, wmKey, false)
                    trySend(currentMap.values.filter { !it.isDeleted }.sortedByDescending { it.createdAt })
                }
            }
        awaitClose {
            refreshJob.cancel()
            listener.remove()
        }
    }

    private fun monotonicSharedTimestamp(uid: String, shareCode: String, minFloor: Long = 0L): Long {
        val normalized = shareCode.trim().uppercase()
        val wmKey = "shared_items_wm_$normalized"
        val existingWm = if (uid.isNotBlank()) getWatermark(uid, wmKey) else 0L
        val next = maxOf(System.currentTimeMillis(), existingWm + 1L, minFloor + 1L)
        if (uid.isNotBlank()) {
            setWatermark(uid, wmKey, next)
        }
        return next
    }

    /**
     * Builds a tiny soft-delete tombstone that satisfies firestore.rules isValidSharedItem()
     * while wiping bulky photo/text payloads. Propagates via updatedAt delta listeners in 1 read
     * per device instead of bumping lastRemovedAt and forcing a full-board re-read.
     */
    private fun buildSharedItemTombstone(
        now: Long,
        existingCreatedAt: Long = 0L
    ): Map<String, Any> = mapOf(
        "title" to "_deleted",
        "sharedName" to "",
        "partyName" to "",
        "price" to "",
        "purchase" to "",
        "quantity" to "",
        "category" to "_deleted",
        "tags" to "",
        "notes" to "",
        "piecesLeft" to "",
        "piecesLeftDate" to "",
        "piecesLeftHistory" to emptyList<Map<String, Any>>(),
        "isChecked" to false,
        "isDeleted" to true,
        "imageBase64" to "",
        "extraImagesBase64" to emptyList<String>(),
        "createdAt" to if (existingCreatedAt > 0L) existingCreatedAt else now,
        "updatedAt" to now
    )

    suspend fun refreshSharedBoardFromCloud(
        shareCode: String,
        forceFullSync: Boolean = false
    ): Result<Int> = runCatching {
        val uid = auth.currentUser?.uid ?: "anon"
        val normalized = shareCode.trim().uppercase()
        require(normalized.isNotBlank()) { "Share code cannot be blank" }
        val boardRef = sharedChecklistsCol().document(normalized)
        val itemsCol = boardRef.collection("items")
        val wmKey = "shared_items_wm_$normalized"
        val removedWmKey = "shared_items_removed_$normalized"
        val boardSnap = runCatching {
            boardRef.get(if (forceFullSync) Source.SERVER else Source.DEFAULT).await()
        }.getOrNull()
        val serverRemovedAt = boardSnap?.getLong("lastRemovedAt") ?: 0L
        val localRemovedAt = if (uid.isNotBlank()) getWatermark(uid, removedWmKey) else 0L
        val needsFullSync = forceFullSync || (serverRemovedAt > 0L && serverRemovedAt > localRemovedAt)

        val watermark = getWatermark(uid, wmKey)
        val cachedSnap = if (appContext != null) {
            runCatching { itemsCol.get(Source.CACHE).await() }.getOrNull()
        } else null
        if (!needsFullSync && watermark > 0L && cachedSnap != null && !cachedSnap.isEmpty) {
            val deltaSnap = itemsCol
                .whereGreaterThan("updatedAt", watermark)
                .get(Source.DEFAULT)
                .await()
            val maxNewTs = deltaSnap.documents.mapNotNull { doc ->
                doc.toObjectSafe<SharedChecklistItem>()?.let { maxOf(it.updatedAt, it.createdAt) }
            }.maxOrNull() ?: watermark
            setWatermark(uid, wmKey, maxOf(watermark, maxNewTs).coerceAtLeast(1L))
            setKnownEmptyFlag(uid, wmKey, false)
            localSharedItemsRefreshTrigger.tryEmit(normalized)
            runCatching {
                itemsCol.get(Source.CACHE).await().documents.count { it.getBoolean("isDeleted") != true }
            }.getOrElse { cachedSnap.documents.count { it.getBoolean("isDeleted") != true } }
        } else {
            val source = if (forceFullSync || needsFullSync) Source.SERVER else Source.DEFAULT
            val snap = itemsCol
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get(source)
                .await()
            val maxTs = snap.documents.mapNotNull { doc ->
                doc.toObjectSafe<SharedChecklistItem>()?.let { maxOf(it.updatedAt, it.createdAt) }
            }.maxOrNull() ?: System.currentTimeMillis()
            if (uid.isNotBlank()) {
                setWatermark(uid, wmKey, maxTs.coerceAtLeast(1L))
                setKnownEmptyFlag(uid, wmKey, snap.isEmpty)
                if (serverRemovedAt > 0L) {
                    setWatermark(uid, removedWmKey, serverRemovedAt)
                }
            }
            localSharedItemsRefreshTrigger.tryEmit(normalized)
            snap.documents.count { it.getBoolean("isDeleted") != true }
        }
    }

    suspend fun createSharedChecklist(
        title: String,
        initialCategories: List<String> = DEFAULT_SHARED_BOARD_CATEGORIES,
        isPublicEditable: Boolean = true
    ): Result<String> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
        val code = "SHOP-" + UUID.randomUUID().toString().take(6).uppercase()
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().ifBlank { "Shared Shop List" }.take(120)
        val cleanCategories = DefaultSharedCategoryHelper.normalize(initialCategories)
        val payload = mapOf(
            "shareCode" to code,
            "title" to cleanTitle,
            "ownerId" to user.uid,
            "ownerName" to (user.displayName ?: "Shop Owner"),
            "memberIds" to listOf(user.uid),
            "categories" to cleanCategories,
            "isPublicEditable" to isPublicEditable,
            "hideItemName" to true,
            "sortOrder" to 0,
            "createdAt" to now,
            "updatedAt" to now
        )
        sharedChecklistsCol().document(code).set(payload).await()
        setPublicDefaultBoard(code, cleanTitle, isPublicEditable)
        code
    }

    private fun canWriteBoardSnapshot(
        snap: com.google.firebase.firestore.DocumentSnapshot,
        uid: String
    ): Boolean {
        if (!snap.exists()) return true
        val ownerId = snap.getString("ownerId").orEmpty()
        if (ownerId == uid) return true
        val members = (snap.get("memberIds") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
        return uid in members
    }

    suspend fun setPublicDefaultBoard(
        shareCode: String,
        title: String,
        isPublicEditable: Boolean = true
    ): Result<Unit> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
        val code = shareCode.trim().uppercase()
        require(code.isNotBlank()) { "Share code cannot be blank" }
        val now = System.currentTimeMillis()
        val safeTitle = title.trim().ifBlank { "Shop Stock Checklist" }.take(120)
        val pointerRef = sharedChecklistsCol().document(PUBLIC_DEFAULT_BOARD_ID)
        val existingSnap = pointerRef.getPreferringCache()
        if (existingSnap.exists()) {
            if (!canWriteBoardSnapshot(existingSnap, user.uid)) {
                throw IllegalStateException(
                    "The global public directory belongs to another owner account. Share this board's direct link (?checklist=$code) instead."
                )
            }
            pointerRef.update(
                mapOf(
                    "activeShareCode" to code,
                    "title" to safeTitle,
                    "isPublicEditable" to isPublicEditable,
                    "updatedAt" to now
                )
            ).await()
        } else {
            val payload = mapOf(
                "shareCode" to PUBLIC_DEFAULT_BOARD_ID,
                "activeShareCode" to code,
                "title" to safeTitle,
                "ownerId" to user.uid,
                "ownerName" to (user.displayName ?: "Shop Owner"),
                "memberIds" to listOf(user.uid),
                "isPublicEditable" to isPublicEditable,
                "createdAt" to now,
                "updatedAt" to now
            )
            pointerRef.set(payload).await()
        }
    }

    suspend fun setSharedBoardPublicEditable(
        shareCode: String,
        isPublicEditable: Boolean
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val code = shareCode.trim().uppercase()
        val now = System.currentTimeMillis()
        sharedChecklistsCol().document(code).update(
            mapOf("isPublicEditable" to isPublicEditable, "updatedAt" to now)
        ).await()
        val pointerRef = sharedChecklistsCol().document(PUBLIC_DEFAULT_BOARD_ID)
        val pointerSnap = pointerRef.getPreferringCache()
        if (pointerSnap.exists() &&
            pointerSnap.getString("activeShareCode") == code &&
            canWriteBoardSnapshot(pointerSnap, uid)
        ) {
            runCatching {
                pointerRef.update(
                    mapOf("isPublicEditable" to isPublicEditable, "updatedAt" to now)
                ).await()
            }
        }
    }

    suspend fun setSharedBoardHideItemName(
        shareCode: String,
        hideItemName: Boolean
    ): Result<Unit> = runCatching {
        requireUid()
        val code = shareCode.trim().uppercase()
        val now = System.currentTimeMillis()
        sharedChecklistsCol().document(code).update(
            mapOf("hideItemName" to hideItemName, "updatedAt" to now)
        ).await()
    }

    suspend fun publishPersonalChecklistToPublicBoard(
        items: List<ChecklistItem>,
        title: String = "Shop Stock Checklist",
        orderedCategories: List<String> = emptyList(),
        fallbackCategories: List<String> = DEFAULT_SHARED_BOARD_CATEGORIES
    ): Result<String> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
        val uidSlug = user.uid.replace(Regex("[^A-Za-z0-9]"), "").take(6).uppercase().ifBlank { "PUBLIC" }
        var code = "SHOP-$uidSlug"
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().ifBlank { "Shop Stock Checklist" }.take(120)
        val activeItems = items.filter { !it.isDeleted }
        val baseCategories = DefaultSharedCategoryHelper.normalize(
            orderedCategories + activeItems.map { it.category }
        )
        val categories = if (baseCategories.isNotEmpty()) {
            baseCategories
        } else {
            DefaultSharedCategoryHelper.normalize(fallbackCategories)
        }

        var boardRef = sharedChecklistsCol().document(code)
        var existingBoard = boardRef.get().await()
        if (existingBoard.exists() && !canWriteBoardSnapshot(existingBoard, user.uid)) {
            code = "SHOP-" + UUID.randomUUID().toString().take(6).uppercase()
            boardRef = sharedChecklistsCol().document(code)
            existingBoard = boardRef.get().await()
        }
        if (existingBoard.exists()) {
            val updates = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "categories" to categories,
                "isPublicEditable" to true,
                "updatedAt" to now
            )
            if (!existingBoard.contains("hideItemName")) {
                updates["hideItemName"] = true
            }
            boardRef.update(updates).await()
        } else {
            val payload = mapOf(
                "shareCode" to code,
                "title" to cleanTitle,
                "ownerId" to user.uid,
                "ownerName" to (user.displayName ?: "Shop Owner"),
                "memberIds" to listOf(user.uid),
                "categories" to categories,
                "isPublicEditable" to true,
                "hideItemName" to true,
                "createdAt" to now,
                "updatedAt" to now
            )
            boardRef.set(payload).await()
        }

        if (activeItems.isNotEmpty()) {
            activeItems.chunked(5).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { item ->
                    val itemId = item.id.ifBlank { UUID.randomUUID().toString() }
                    val itemRef = boardRef.collection("items").document(itemId)
                    val allImgs = item.allImagesBase64()
                    val primaryImg = allImgs.firstOrNull().orEmpty()
                    val extraImgs = allImgs.drop(1)
                    batch.set(
                        itemRef,
                        mapOf(
                            "title" to item.title.trim().ifBlank { if (primaryImg.isNotBlank()) "Photo Note" else "Stock Item" }.take(200),
                            "sharedName" to item.sharedName.trim().take(200),
                            "partyName" to item.partyName.trim(),
                            "price" to item.price.trim(),
                            "purchase" to "",
                            "quantity" to item.quantity.trim(),
                            "category" to item.category.trim().ifBlank { "General Stock" }.take(100),
                            "tags" to item.tags.trim(),
                            "notes" to item.notes.trim(),
                            "piecesLeft" to item.piecesLeft.trim(),
                            "piecesLeftDate" to item.piecesLeftDate.trim(),
                            "piecesLeftHistory" to piecesLeftHistoryToMaps(
                                resolvePiecesLeftHistory(item.piecesLeftHistory, item.piecesLeft, item.piecesLeftDate)
                            ),
                            "isChecked" to item.isChecked,
                            "imageBase64" to primaryImg,
                            "extraImagesBase64" to extraImgs,
                            "orderIndex" to item.orderIndex,
                            "addedByUid" to user.uid,
                            "addedByName" to (user.displayName ?: "Shop Owner"),
                            "createdAt" to item.createdAt,
                            "updatedAt" to now
                        )
                    )
                }
                batch.commit().await()
            }
        }

        setPublicDefaultBoard(code, cleanTitle, isPublicEditable = true)
        code
    }

    suspend fun joinSharedChecklist(rawCodeOrUrl: String): Result<SharedChecklist> = runCatching {
        val uid = requireUid()
        var code = extractShareCode(rawCodeOrUrl)
        require(code.isNotBlank()) { "Invalid share code or link" }
        if (code == PUBLIC_DEFAULT_BOARD_ID) {
            val pointerSnap = sharedChecklistsCol().document(PUBLIC_DEFAULT_BOARD_ID).get().await()
            val activeCode = pointerSnap.getString("activeShareCode")?.trim()?.uppercase().orEmpty()
            if (activeCode.isBlank()) {
                throw NoSuchElementException("No public live board has been published yet")
            }
            code = activeCode
        }
        val docRef = sharedChecklistsCol().document(code)
        val snap = docRef.get().await()
        val board = snap.toObjectSafe<SharedChecklist>()?.copy(id = snap.id)
            ?: throw NoSuchElementException("Shared checklist '$code' not found")
        val isMemberOrOwner = board.ownerId == uid || board.memberIds.contains(uid)
        if (!isMemberOrOwner && board.isPublicEditable) {
            runCatching {
                docRef.update(
                    mapOf(
                        "memberIds" to FieldValue.arrayUnion(uid),
                        "updatedAt" to System.currentTimeMillis()
                    )
                ).await()
            }
        }
        board
    }

    private suspend fun resolveTargetBoardCode(rawCode: String): String {
        val code = rawCode.trim().uppercase()
        require(code.isNotBlank()) { "Share board code cannot be blank" }
        if (code != PUBLIC_DEFAULT_BOARD_ID) return code
        val pointerSnap = sharedChecklistsCol().document(PUBLIC_DEFAULT_BOARD_ID).getPreferringCache()
        val activeCode = pointerSnap.getString("activeShareCode")?.trim()?.uppercase().orEmpty()
        if (activeCode.isBlank()) {
            throw NoSuchElementException("No public live board has been published yet")
        }
        return activeCode
    }

    private suspend fun ensureBoardMembershipForWrite(
        boardRef: com.google.firebase.firestore.DocumentReference,
        uid: String,
        allowPublicAutoJoin: Boolean = true
    ) {
        if (appContext != null) {
            val cached = runCatching { boardRef.get(Source.CACHE).await() }.getOrNull()
            if (cached != null && cached.exists()) {
                val cachedOwner = cached.getString("ownerId").orEmpty()
                val cachedMembers = (cached.get("memberIds") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
                if (cachedOwner == uid || uid in cachedMembers) return
            }
        }
        val snap = boardRef.get().await()
        if (!snap.exists()) {
            throw NoSuchElementException("Shared checklist '${boardRef.id}' not found")
        }
        val ownerId = snap.getString("ownerId").orEmpty()
        val members = (snap.get("memberIds") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
        if (ownerId == uid || uid in members) return
        val isPublicEditable = snap.getBoolean("isPublicEditable") != false
        if (!allowPublicAutoJoin || !isPublicEditable) {
            throw SecurityException(
                "Only board members can modify '${snap.getString("title") ?: boardRef.id}' (restricted to owner/members)."
            )
        }
        try {
            boardRef.update(
                mapOf(
                    "memberIds" to FieldValue.arrayUnion(uid),
                    "updatedAt" to System.currentTimeMillis()
                )
            ).await()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            FirestoreError.logFirestoreError(t, OperationType.UPDATE, "shared_checklists/${boardRef.id}")
            val fsEx = (t as? FirebaseFirestoreException) ?: (t.cause as? FirebaseFirestoreException)
            if (fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                throw SecurityException(
                    "Board '${snap.getString("title") ?: boardRef.id}' could not be joined for editing — ask the board owner to grant access.",
                    t
                )
            }
            throw t
        }
    }

    suspend fun upsertSharedItem(shareCode: String, item: SharedChecklistItem): Result<String> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
        val code = resolveTargetBoardCode(shareCode)
        val id = item.id.ifBlank { UUID.randomUUID().toString() }
        val boardRef = sharedChecklistsCol().document(code)
        ensureBoardMembershipForWrite(boardRef, user.uid)
        val itemRef = boardRef.collection("items").document(id)
        val cachedItemUpdatedAt = if (item.id.isNotBlank() && appContext != null) {
            runCatching { itemRef.get(Source.CACHE).await().getLong("updatedAt") ?: 0L }.getOrDefault(0L)
        } else 0L
        val now = monotonicSharedTimestamp(user.uid, code, maxOf(item.updatedAt, cachedItemUpdatedAt))
        val allImgs = item.allImagesBase64()
        val primaryImg = com.example.data.remote.ImageKitService.uploadIfConfigured(
            rawBase64OrUrl = allImgs.firstOrNull().orEmpty(),
            folder = "/shopkeep/boards/$code",
            fileNamePrefix = "brd_${id.take(8)}"
        )
        val extraImgs = com.example.data.remote.ImageKitService.uploadBatchIfConfigured(
            items = allImgs.drop(1),
            folder = "/shopkeep/boards/$code",
            fileNamePrefix = "brd_${id.take(8)}_e"
        )
        val payload = mapOf(
            "title" to item.title.trim().ifBlank { if (primaryImg.isNotBlank()) "Photo Note" else "Stock Item" }.take(200),
            "sharedName" to item.sharedName.trim().take(200),
            "partyName" to item.partyName.trim(),
            "price" to item.price.trim(),
            "purchase" to item.purchase.trim(),
            "quantity" to item.quantity.trim(),
            "category" to item.category.trim().ifBlank { "Supplies" }.take(100),
            "tags" to item.tags.trim(),
            "notes" to item.notes.trim(),
            "piecesLeft" to item.piecesLeft.trim(),
            "piecesLeftDate" to item.piecesLeftDate.trim(),
            "piecesLeftHistory" to piecesLeftHistoryToMaps(
                resolvePiecesLeftHistory(item.piecesLeftHistory, item.piecesLeft, item.piecesLeftDate)
            ),
            "isChecked" to item.isChecked,
            "imageBase64" to primaryImg,
            "extraImagesBase64" to extraImgs,
            "orderIndex" to item.orderIndex,
            "addedByUid" to (item.addedByUid.ifBlank { user.uid }),
            "addedByName" to (item.addedByName.ifBlank { user.displayName ?: "Staff" }),
            "createdAt" to if (item.id.isBlank()) now else item.createdAt,
            "updatedAt" to now
        )
        itemRef.set(payload).await()
        localSharedItemsRefreshTrigger.tryEmit(code)
        runCatching { boardRef.update("updatedAt", now).await() }
        id
    }

    suspend fun addSharedPhotoNotes(shareCode: String, items: List<SharedChecklistItem>): Result<Int> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
        val code = resolveTargetBoardCode(shareCode)
        if (items.isEmpty()) return@runCatching 0
        val baseTime = monotonicSharedTimestamp(user.uid, code)
        val boardRef = sharedChecklistsCol().document(code)
        ensureBoardMembershipForWrite(boardRef, user.uid)
        var savedCount = 0
        items.chunked(5).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { item ->
                val id = item.id.ifBlank { UUID.randomUUID().toString() }
                val ts = baseTime + savedCount
                val allImgs = item.allImagesBase64()
                val primaryImg = com.example.data.remote.ImageKitService.uploadIfConfigured(
                    rawBase64OrUrl = allImgs.firstOrNull().orEmpty(),
                    folder = "/shopkeep/boards/$code",
                    fileNamePrefix = "brd_${id.take(8)}"
                )
                val extraImgs = com.example.data.remote.ImageKitService.uploadBatchIfConfigured(
                    items = allImgs.drop(1),
                    folder = "/shopkeep/boards/$code",
                    fileNamePrefix = "brd_${id.take(8)}_e"
                )
                val payload = mapOf(
                    "title" to item.title.trim().ifBlank { "Photo Note" }.take(200),
                    "sharedName" to item.sharedName.trim().take(200),
                    "partyName" to item.partyName.trim(),
                    "price" to item.price.trim(),
                    "purchase" to item.purchase.trim(),
                    "quantity" to item.quantity.trim(),
                    "category" to item.category.trim().ifBlank { "Supplies" }.take(100),
                    "tags" to item.tags.trim(),
                    "notes" to item.notes.trim(),
                    "piecesLeft" to item.piecesLeft.trim(),
                    "piecesLeftDate" to item.piecesLeftDate.trim(),
                    "piecesLeftHistory" to piecesLeftHistoryToMaps(
                        resolvePiecesLeftHistory(item.piecesLeftHistory, item.piecesLeft, item.piecesLeftDate)
                    ),
                    "isChecked" to item.isChecked,
                    "imageBase64" to primaryImg,
                    "extraImagesBase64" to extraImgs,
                    "orderIndex" to item.orderIndex,
                    "addedByUid" to user.uid,
                    "addedByName" to (user.displayName ?: "Shop Owner"),
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
                batch.set(boardRef.collection("items").document(id), payload)
                savedCount++
            }
            batch.commit().await()
        }
        val finalTs = baseTime + savedCount
        setWatermark(user.uid, "shared_items_wm_$code", finalTs)
        setKnownEmptyFlag(user.uid, "shared_items_wm_$code", false)
        localSharedItemsRefreshTrigger.tryEmit(code)
        val distinctCategories = items
            .map { it.category.trim().ifBlank { "Supplies" }.take(100) }
            .distinctBy { it.lowercase() }
        val boardUpdates = mutableMapOf<String, Any>(
            "updatedAt" to finalTs
        )
        if (distinctCategories.isNotEmpty()) {
            boardUpdates["categories"] = FieldValue.arrayUnion(*distinctCategories.toTypedArray())
        }
        runCatching { boardRef.update(boardUpdates).await() }
        savedCount
    }

    suspend fun fetchAllSharedBoardItems(
        boards: List<SharedChecklist>,
        forceServer: Boolean = false
    ): Result<Map<String, List<SharedChecklistItem>>> = runCatching {
        val uid = auth.currentUser?.uid.orEmpty()
        val validBoards = boards
            .map { it.copy(shareCode = it.shareCode.trim().uppercase()) }
            .filter { it.shareCode.isNotBlank() && it.shareCode != PUBLIC_DEFAULT_BOARD_ID }
            .distinctBy { it.shareCode }
        if (validBoards.isEmpty()) return@runCatching emptyMap()

        coroutineScope {
            validBoards.map { board ->
                val code = board.shareCode
                async {
                    val items = runCatching {
                        val query = sharedChecklistsCol()
                            .document(code)
                            .collection("items")
                        val wmKey = "board_items_$code"
                        val cachedTs = if (uid.isNotBlank()) getWatermark(uid, "${wmKey}_ts") else 0L
                        val knownEmpty = uid.isNotBlank() && getKnownEmptyFlag(uid, wmKey)
                        val cachedSnap = if (appContext != null) {
                            runCatching { query.get(Source.CACHE).await() }.getOrNull()
                        } else null
                        val cachedItems = cachedSnap?.documents?.mapNotNull { doc ->
                            doc.toObjectSafe<SharedChecklistItem>()?.copy(id = doc.id)
                        }.orEmpty()
                        val cacheValid = !forceServer && cachedSnap != null && (
                            (board.updatedAt > 0L && cachedTs == board.updatedAt && (cachedItems.isNotEmpty() || knownEmpty)) ||
                                (cachedTs == 0L && cachedItems.isNotEmpty())
                            )
                        val rawItems = if (cacheValid) {
                            cachedItems
                        } else if (cachedItems.isNotEmpty()) {
                            val maxCachedItemTs = cachedItems.maxOf { maxOf(it.updatedAt, it.createdAt) }
                            val itemWm = if (uid.isNotBlank()) getWatermark(uid, "${wmKey}_item_wm") else 0L
                            val deltaCutoff = maxOf(itemWm, maxCachedItemTs, if (cachedTs > 0L) cachedTs else 0L)
                            if (deltaCutoff > 0L) {
                                val deltaSnap = runCatching {
                                    query.whereGreaterThan("updatedAt", deltaCutoff)
                                        .get(Source.DEFAULT)
                                        .await()
                                }.getOrElse { err ->
                                    if (isQuotaOrOfflineError(err)) null else throw err
                                }
                                if (deltaSnap == null) {
                                    cachedItems
                                } else {
                                    val merged = LinkedHashMap<String, SharedChecklistItem>(cachedItems.size + deltaSnap.size())
                                    cachedItems.forEach { merged[it.id] = it }
                                    var maxDeltaTs = deltaCutoff
                                    deltaSnap.documents.forEach { doc ->
                                        doc.toObjectSafe<SharedChecklistItem>()?.copy(id = doc.id)?.let { item ->
                                            merged[doc.id] = item
                                            maxDeltaTs = maxOf(maxDeltaTs, item.updatedAt, item.createdAt)
                                        }
                                    }
                                    if (uid.isNotBlank()) {
                                        setWatermark(uid, "${wmKey}_item_wm", maxDeltaTs.coerceAtLeast(1L))
                                        if (board.updatedAt > 0L) {
                                            setWatermark(uid, "${wmKey}_ts", board.updatedAt)
                                        }
                                        setKnownEmptyFlag(uid, wmKey, merged.isEmpty())
                                    }
                                    merged.values.toList()
                                }
                            } else {
                                val fullSnap = runCatching { query.get(Source.DEFAULT).await() }
                                    .getOrElse { err ->
                                        if (isQuotaOrOfflineError(err)) cachedSnap!! else throw err
                                    }
                                val fullItems = fullSnap.documents.mapNotNull { doc ->
                                    doc.toObjectSafe<SharedChecklistItem>()?.copy(id = doc.id)
                                }
                                if (uid.isNotBlank()) {
                                    val maxItemTs = fullItems.maxOfOrNull { maxOf(it.updatedAt, it.createdAt) } ?: 0L
                                    if (maxItemTs > 0L) setWatermark(uid, "${wmKey}_item_wm", maxItemTs)
                                    if (board.updatedAt > 0L) setWatermark(uid, "${wmKey}_ts", board.updatedAt)
                                    setKnownEmptyFlag(uid, wmKey, fullItems.isEmpty())
                                }
                                fullItems
                            }
                        } else {
                            val snap = runCatching { query.get(Source.DEFAULT).await() }
                                .getOrElse { err ->
                                    if (!forceServer && cachedSnap != null && isQuotaOrOfflineError(err)) {
                                        cachedSnap
                                    } else {
                                        throw err
                                    }
                                }
                            val fetched = snap.documents.mapNotNull { doc ->
                                doc.toObjectSafe<SharedChecklistItem>()?.copy(id = doc.id)
                            }
                            if (uid.isNotBlank()) {
                                val maxItemTs = fetched.maxOfOrNull { maxOf(it.updatedAt, it.createdAt) } ?: 0L
                                if (maxItemTs > 0L) setWatermark(uid, "${wmKey}_item_wm", maxItemTs)
                                if (board.updatedAt > 0L) setWatermark(uid, "${wmKey}_ts", board.updatedAt)
                                setKnownEmptyFlag(uid, wmKey, fetched.isEmpty())
                            }
                            fetched
                        }
                        rawItems.filter { !it.isDeleted }
                    }.getOrElse { emptyList() }
                    code to items
                }
            }.awaitAll().toMap()
        }
    }

    suspend fun toggleSharedItemChecked(
        shareCode: String,
        itemId: String,
        isChecked: Boolean
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val code = resolveTargetBoardCode(shareCode)
        val boardRef = sharedChecklistsCol().document(code)
        val itemRef = boardRef.collection("items").document(itemId)
        val cachedItemUpdatedAt = if (appContext != null) {
            runCatching { itemRef.get(Source.CACHE).await().getLong("updatedAt") ?: 0L }.getOrDefault(0L)
        } else 0L
        val now = monotonicSharedTimestamp(uid, code, cachedItemUpdatedAt)
        val updates = mapOf(
            "isChecked" to isChecked,
            "updatedAt" to now
        )
        try {
            itemRef.update(updates).await()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val fsEx = (t as? FirebaseFirestoreException) ?: (t.cause as? FirebaseFirestoreException)
            if (fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                ensureBoardMembershipForWrite(boardRef, uid)
                itemRef.update(updates).await()
            } else {
                FirestoreError.logFirestoreError(t, OperationType.UPDATE, "shared_checklists/$code/items/$itemId")
                throw t
            }
        }
        localSharedItemsRefreshTrigger.tryEmit(code)
    }

    suspend fun deleteSharedItem(shareCode: String, itemId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        val code = resolveTargetBoardCode(shareCode)
        val boardRef = sharedChecklistsCol().document(code)
        val itemRef = boardRef.collection("items").document(itemId)
        ensureBoardMembershipForWrite(boardRef, uid)
        val cachedSnap = if (appContext != null) {
            runCatching { itemRef.get(Source.CACHE).await() }.getOrNull()
        } else null
        val existingCreatedAt = cachedSnap?.getLong("createdAt") ?: 0L
        val cachedUpdatedAt = cachedSnap?.getLong("updatedAt") ?: 0L
        val now = monotonicSharedTimestamp(uid, code, cachedUpdatedAt)
        try {
            itemRef.set(buildSharedItemTombstone(now, existingCreatedAt)).await()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            FirestoreError.logFirestoreError(t, OperationType.DELETE, "shared_checklists/$code/items/$itemId")
            throw t
        }
        localSharedItemsRefreshTrigger.tryEmit(code)
        runCatching {
            boardRef.update("updatedAt", now).await()
        }
    }

    suspend fun moveSharedItemsCategory(
        shareCode: String,
        itemIds: List<String>,
        targetCategory: String,
        unmarkAfterMove: Boolean = false
    ): Result<Int> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
        val code = resolveTargetBoardCode(shareCode)
        val cleanIds = itemIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val trimmedTarget = targetCategory.trim().take(100)
        require(trimmedTarget.isNotEmpty()) { "Category name cannot be empty" }
        if (cleanIds.isEmpty()) return@runCatching 0

        val boardRef = sharedChecklistsCol().document(code)
        ensureBoardMembershipForWrite(boardRef, user.uid)

        val now = monotonicSharedTimestamp(user.uid, code)
        val updates = mutableMapOf<String, Any>(
            "category" to trimmedTarget,
            "updatedAt" to now
        )
        if (unmarkAfterMove) {
            updates["isChecked"] = false
        }

        cleanIds.chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { id ->
                batch.update(boardRef.collection("items").document(id), updates)
            }
            batch.commit().await()
        }
        localSharedItemsRefreshTrigger.tryEmit(code)
        runCatching {
            boardRef.update(
                mapOf(
                    "categories" to FieldValue.arrayUnion(trimmedTarget),
                    "updatedAt" to now
                )
            ).await()
        }
        cleanIds.size
    }

    suspend fun moveSharedItemsToBoard(
        sourceShareCode: String,
        targetShareCode: String,
        items: List<SharedChecklistItem>,
        targetCategory: String? = null,
        unmarkAfterMove: Boolean = false
    ): Result<Int> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
        val sourceCode = resolveTargetBoardCode(sourceShareCode)
        val targetCode = resolveTargetBoardCode(targetShareCode)
        require(sourceCode != targetCode) { "Choose a different Live Board to move photos" }
        val validItems = items.filter { it.id.isNotBlank() }.distinctBy { it.id }
        if (validItems.isEmpty()) return@runCatching 0

        val sourceBoardRef = sharedChecklistsCol().document(sourceCode)
        val targetBoardRef = sharedChecklistsCol().document(targetCode)
        ensureBoardMembershipForWrite(sourceBoardRef, user.uid)
        ensureBoardMembershipForWrite(targetBoardRef, user.uid)

        val cleanOverrideCat = targetCategory?.trim()?.take(100)?.takeIf { it.isNotEmpty() }
        val baseTime = monotonicSharedTimestamp(user.uid, targetCode)
        var movedCount = 0
        val targetCategoriesAdded = mutableSetOf<String>()

        try {
            // 1) Write copies to destination board first in chunks of 5 (safe for base64 payload limits)
            validItems.chunked(5).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { item ->
                    val newId = UUID.randomUUID().toString()
                    val ts = baseTime + movedCount
                    val allImgs = item.allImagesBase64()
                    val primaryImg = allImgs.firstOrNull().orEmpty()
                    val extraImgs = allImgs.drop(1)
                    val resolvedCategory = (cleanOverrideCat ?: item.category.trim())
                        .ifBlank { "Supplies" }
                        .take(100)
                    targetCategoriesAdded += resolvedCategory
                    val resolvedTitle = item.title.trim()
                        .ifBlank { if (primaryImg.isNotBlank()) "Photo Note" else "Stock Item" }
                        .take(200)
                    val payload = mapOf(
                        "title" to resolvedTitle,
                        "sharedName" to item.sharedName.trim().take(200),
                        "partyName" to item.partyName.trim(),
                        "price" to item.price.trim(),
                        "purchase" to item.purchase.trim(),
                        "quantity" to item.quantity.trim(),
                        "category" to resolvedCategory,
                        "tags" to item.tags.trim(),
                        "notes" to item.notes.trim(),
                        "piecesLeft" to item.piecesLeft.trim(),
                        "piecesLeftDate" to item.piecesLeftDate.trim(),
                        "piecesLeftHistory" to piecesLeftHistoryToMaps(
                            resolvePiecesLeftHistory(item.piecesLeftHistory, item.piecesLeft, item.piecesLeftDate)
                        ),
                        "isChecked" to if (unmarkAfterMove) false else item.isChecked,
                        "imageBase64" to primaryImg,
                        "extraImagesBase64" to extraImgs,
                        "orderIndex" to item.orderIndex,
                        "addedByUid" to item.addedByUid.ifBlank { user.uid },
                        "addedByName" to item.addedByName.ifBlank { user.displayName ?: "Shop Owner" },
                        "createdAt" to if (item.createdAt > 0L) item.createdAt else ts,
                        "updatedAt" to ts
                    )
                    batch.set(targetBoardRef.collection("items").document(newId), payload)
                    movedCount++
                }
                batch.commit().await()
            }

            // 2) Soft-delete from source board only after destination writes succeed (1 read per device)
            val sourceBaseTs = monotonicSharedTimestamp(user.uid, sourceCode)
            var sourceWriteOffset = 0L
            validItems.chunked(350).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { item ->
                    val delTs = sourceBaseTs + sourceWriteOffset++
                    batch.set(
                        sourceBoardRef.collection("items").document(item.id),
                        buildSharedItemTombstone(delTs, item.createdAt)
                    )
                }
                batch.commit().await()
            }
            val finalSourceTs = maxOf(sourceBaseTs, sourceBaseTs + sourceWriteOffset - 1L)
            setWatermark(user.uid, "shared_items_wm_$sourceCode", finalSourceTs)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            FirestoreError.logFirestoreError(
                t,
                OperationType.WRITE,
                "shared_checklists/$sourceCode->shared_checklists/$targetCode"
            )
            throw t
        }

        val targetNow = baseTime + movedCount
        setWatermark(user.uid, "shared_items_wm_$targetCode", targetNow)
        setKnownEmptyFlag(user.uid, "shared_items_wm_$targetCode", false)
        val sourceNow = getWatermark(user.uid, "shared_items_wm_$sourceCode").coerceAtLeast(System.currentTimeMillis())

        val targetUpdates = mutableMapOf<String, Any>("updatedAt" to targetNow)
        val distinctAddedCats = targetCategoriesAdded.distinctBy { it.lowercase() }
        if (distinctAddedCats.isNotEmpty()) {
            targetUpdates["categories"] = FieldValue.arrayUnion(*distinctAddedCats.toTypedArray())
        }
        runCatching { targetBoardRef.update(targetUpdates).await() }
        runCatching { sourceBoardRef.update("updatedAt", sourceNow).await() }
        localSharedItemsRefreshTrigger.tryEmit(sourceCode)
        localSharedItemsRefreshTrigger.tryEmit(targetCode)
        movedCount
    }

    suspend fun unmarkSharedItems(shareCode: String, itemIds: List<String>): Result<Int> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
        val code = resolveTargetBoardCode(shareCode)
        val cleanIds = itemIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) return@runCatching 0

        val boardRef = sharedChecklistsCol().document(code)
        ensureBoardMembershipForWrite(boardRef, user.uid)

        val now = monotonicSharedTimestamp(user.uid, code)
        val updates = mapOf<String, Any>(
            "isChecked" to false,
            "updatedAt" to now
        )
        cleanIds.chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { id ->
                batch.update(boardRef.collection("items").document(id), updates)
            }
            batch.commit().await()
        }
        localSharedItemsRefreshTrigger.tryEmit(code)
        runCatching { boardRef.update("updatedAt", now).await() }
        cleanIds.size
    }

    suspend fun reorderSharedChecklistItems(shareCode: String, orderedItemIds: List<String>): Result<Unit> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
        val code = resolveTargetBoardCode(shareCode)
        val cleanedIds = orderedItemIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanedIds.isEmpty()) return@runCatching
        val boardRef = sharedChecklistsCol().document(code)
        ensureBoardMembershipForWrite(boardRef, user.uid)
        val now = monotonicSharedTimestamp(user.uid, code)
        cleanedIds.withIndex().chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { (idx, id) ->
                batch.update(
                    boardRef.collection("items").document(id),
                    mapOf("orderIndex" to idx + 1, "updatedAt" to now)
                )
            }
            batch.commit().await()
        }
        localSharedItemsRefreshTrigger.tryEmit(code)
        runCatching { boardRef.update("updatedAt", now).await() }
    }

    suspend fun renameSharedCategory(
        shareCode: String,
        oldName: String,
        newName: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val code = resolveTargetBoardCode(shareCode)
        val trimmedOld = oldName.trim()
        val trimmedNew = newName.trim().take(100)
        require(trimmedNew.isNotEmpty()) { "Category name cannot be empty" }
        val boardRef = sharedChecklistsCol().document(code)
        ensureBoardMembershipForWrite(boardRef, uid)
        val boardSnap = boardRef.getPreferringCache()
        val board = boardSnap.toObjectSafe<SharedChecklist>()
            ?: throw NoSuchElementException("Shared checklist not found")
        val updatedCats = board.categories
            .map { if (it.trim().equals(trimmedOld, ignoreCase = true)) trimmedNew else it.trim() }
            .let { if (it.none { c -> c.equals(trimmedNew, ignoreCase = true) }) it + trimmedNew else it }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
        val allItemsSnap = boardRef.collection("items").getPreferringNonEmptyCache()
        val matchingItems = allItemsSnap.documents.filter { doc ->
            doc.getString("category")?.trim()?.equals(trimmedOld, ignoreCase = true) == true
        }
        val now = monotonicSharedTimestamp(uid, code)
        try {
            boardRef.update(mapOf("categories" to updatedCats, "updatedAt" to now)).await()
            matchingItems.chunked(350).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc ->
                    val rawTitle = doc.getString("title")?.trim().orEmpty()
                    val created = doc.getLong("createdAt")
                    val isChecked = doc.getBoolean("isChecked")
                    if (rawTitle.isEmpty() || rawTitle.length > 200 || created == null || isChecked == null) {
                        batch.set(
                            doc.reference,
                            mapOf(
                                "title" to rawTitle.ifBlank { "Stock Item" }.take(200),
                                "category" to trimmedNew,
                                "isChecked" to (isChecked ?: false),
                                "createdAt" to (created ?: now),
                                "updatedAt" to now
                            ),
                            SetOptions.merge()
                        )
                    } else {
                        batch.update(doc.reference, mapOf("category" to trimmedNew, "updatedAt" to now))
                    }
                }
                batch.commit().await()
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            FirestoreError.logFirestoreError(t, OperationType.UPDATE, "shared_checklists/$code")
            throw t
        }
        localSharedItemsRefreshTrigger.tryEmit(code)
    }

    suspend fun deleteSharedCategory(
        shareCode: String,
        categoryName: String,
        moveItemsTo: String? = null
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val code = resolveTargetBoardCode(shareCode)
        val trimmed = categoryName.trim()
        require(trimmed.isNotEmpty()) { "Category name cannot be empty" }
        val boardRef = sharedChecklistsCol().document(code)
        ensureBoardMembershipForWrite(boardRef, uid)
        val boardSnap = boardRef.getPreferringCache()
        val board = boardSnap.toObjectSafe<SharedChecklist>()
            ?: throw NoSuchElementException("Shared checklist not found")
        val targetCategory = moveItemsTo?.trim()?.take(100)?.takeIf { it.isNotEmpty() }
        val updatedCats = board.categories
            .filterNot { it.trim().equals(trimmed, ignoreCase = true) }
            .let { list ->
                if (targetCategory != null && list.none { it.equals(targetCategory, ignoreCase = true) }) {
                    list + targetCategory
                } else {
                    list
                }
            }
            .distinctBy { it.lowercase() }

        val allItemsSnap = boardRef.collection("items").getPreferringNonEmptyCache()
        val matchingItems = allItemsSnap.documents.filter { doc ->
            doc.getBoolean("isDeleted") != true &&
                doc.getString("category")?.trim()?.equals(trimmed, ignoreCase = true) == true
        }
        val now = monotonicSharedTimestamp(uid, code)
        try {
            val boardUpdateMap = mutableMapOf<String, Any>(
                "categories" to updatedCats,
                "updatedAt" to now
            )
            boardRef.update(boardUpdateMap).await()
            matchingItems.chunked(350).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc ->
                    val created = doc.getLong("createdAt")
                    if (targetCategory != null) {
                        val rawTitle = doc.getString("title")?.trim().orEmpty()
                        val isChecked = doc.getBoolean("isChecked")
                        if (rawTitle.isEmpty() || rawTitle.length > 200 || created == null || isChecked == null) {
                            batch.set(
                                doc.reference,
                                mapOf(
                                    "title" to rawTitle.ifBlank { "Stock Item" }.take(200),
                                    "category" to targetCategory,
                                    "isChecked" to (isChecked ?: false),
                                    "createdAt" to (created ?: now),
                                    "updatedAt" to now
                                ),
                                SetOptions.merge()
                            )
                        } else {
                            batch.update(doc.reference, mapOf("category" to targetCategory, "updatedAt" to now))
                        }
                    } else {
                        batch.set(doc.reference, buildSharedItemTombstone(now, created ?: 0L))
                    }
                }
                batch.commit().await()
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            FirestoreError.logFirestoreError(t, OperationType.UPDATE, "shared_checklists/$code")
            throw t
        }
        localSharedItemsRefreshTrigger.tryEmit(code)
    }

    suspend fun updateSharedCategories(shareCode: String, categories: List<String>): Result<Unit> = runCatching {
        val uid = requireUid()
        val code = resolveTargetBoardCode(shareCode)
        val boardRef = sharedChecklistsCol().document(code)
        ensureBoardMembershipForWrite(boardRef, uid)
        val cleaned = categories.map { it.trim().take(100) }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        try {
            boardRef.update(
                mapOf("categories" to cleaned, "updatedAt" to System.currentTimeMillis())
            ).await()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            FirestoreError.logFirestoreError(t, OperationType.UPDATE, "shared_checklists/$code")
            throw t
        }
    }

    suspend fun renameSharedChecklist(shareCode: String, newTitle: String): Result<Unit> = runCatching {
        val uid = requireUid()
        val code = resolveTargetBoardCode(shareCode)
        val cleanTitle = newTitle.trim().take(120)
        require(code.isNotBlank() && cleanTitle.isNotEmpty()) { "Board name cannot be empty" }
        val boardRef = sharedChecklistsCol().document(code)
        ensureBoardMembershipForWrite(boardRef, uid)
        val now = System.currentTimeMillis()
        try {
            boardRef.update(
                mapOf("title" to cleanTitle, "updatedAt" to now)
            ).await()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            FirestoreError.logFirestoreError(t, OperationType.UPDATE, "shared_checklists/$code")
            throw t
        }
        cachePrefs()?.edit()?.remove("${uid}_public_dir_sig")?.apply()
        val pointerRef = sharedChecklistsCol().document(PUBLIC_DEFAULT_BOARD_ID)
        val pointerSnap = pointerRef.getPreferringCache()
        if (pointerSnap.exists() && canWriteBoardSnapshot(pointerSnap, uid)) {
            val updates = mutableMapOf<String, Any>("updatedAt" to now)
            if (pointerSnap.getString("activeShareCode").orEmpty().trim().uppercase() == code) {
                updates["title"] = cleanTitle
            }
            val rawDir = pointerSnap.get("boardsDirectory") as? List<*>
            if (rawDir != null) {
                val updatedDir = rawDir.mapNotNull { entry ->
                    val map = entry as? Map<*, *> ?: return@mapNotNull null
                    val entryCode = map["shareCode"]?.toString()?.trim()?.uppercase().orEmpty()
                    if (entryCode.isEmpty()) return@mapNotNull null
                    val entryTitle = if (entryCode == code) {
                        cleanTitle
                    } else {
                        map["title"]?.toString()?.trim().orEmpty().ifBlank { "Shop Checklist" }
                    }
                    val sortOrder = (map["sortOrder"] as? Number)?.toInt() ?: 0
                    mapOf(
                        "shareCode" to entryCode,
                        "title" to entryTitle.take(120),
                        "sortOrder" to sortOrder
                    )
                }
                if (updatedDir.isNotEmpty()) {
                    updates["boardsDirectory"] = updatedDir
                }
            }
            if (updates.size > 1) {
                runCatching { pointerRef.update(updates).await() }
            }
        }
    }

    suspend fun deleteSharedChecklist(shareCode: String): Result<Unit> = runCatching {
        val uid = requireUid()
        val code = shareCode.trim().uppercase()
        require(code.isNotBlank()) { "Invalid board code" }
        val boardRef = sharedChecklistsCol().document(code)
        val boardSnap = boardRef.get().await()
        val ownerId = boardSnap.getString("ownerId").orEmpty()
        try {
            if (ownerId == uid) {
                val itemDocs = boardRef.collection("items").get().await().documents
                itemDocs.chunked(350).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { doc -> batch.delete(doc.reference) }
                    batch.commit().await()
                }
                boardRef.delete().await()
                cachePrefs()?.edit()?.remove("${uid}_public_dir_sig")?.apply()
                val pointerRef = sharedChecklistsCol().document(PUBLIC_DEFAULT_BOARD_ID)
                val pointerSnap = pointerRef.get().await()
                if (pointerSnap.exists() && canWriteBoardSnapshot(pointerSnap, uid)) {
                    if (pointerSnap.getString("activeShareCode") == code) {
                        runCatching { pointerRef.delete().await() }
                    } else {
                        val rawDir = pointerSnap.get("boardsDirectory") as? List<*>
                        if (rawDir != null) {
                            val filteredDir = rawDir.mapNotNull { entry ->
                                val map = entry as? Map<*, *> ?: return@mapNotNull null
                                val entryCode = map["shareCode"]?.toString()?.trim()?.uppercase().orEmpty()
                                if (entryCode.isEmpty() || entryCode == code) return@mapNotNull null
                                val entryTitle = map["title"]?.toString()?.trim().orEmpty().ifBlank { "Shop Checklist" }
                                val sortOrder = (map["sortOrder"] as? Number)?.toInt() ?: 0
                                mapOf(
                                    "shareCode" to entryCode,
                                    "title" to entryTitle.take(120),
                                    "sortOrder" to sortOrder
                                )
                            }
                            runCatching {
                                pointerRef.update(
                                    mapOf(
                                        "boardsDirectory" to filteredDir,
                                        "updatedAt" to System.currentTimeMillis()
                                    )
                                ).await()
                            }
                        }
                    }
                }
            } else {
                boardRef.update(
                    mapOf(
                        "memberIds" to FieldValue.arrayRemove(uid),
                        "updatedAt" to System.currentTimeMillis()
                    )
                ).await()
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            FirestoreError.logFirestoreError(t, OperationType.DELETE, "shared_checklists/$code")
            throw t
        }
    }

    suspend fun reorderSharedChecklists(orderedShareCodes: List<String>): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleanedCodes = orderedShareCodes
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() && it != PUBLIC_DEFAULT_BOARD_ID }
            .distinct()
        if (cleanedCodes.isEmpty()) return@runCatching
        try {
            cleanedCodes.withIndex().chunked(350).forEach { chunk ->
                val batch = firestore.batch()
                var hasWrites = false
                chunk.forEach { (idx, code) ->
                    val boardRef = sharedChecklistsCol().document(code)
                    val snap = runCatching { boardRef.getPreferringCache() }.getOrNull()
                    if (snap != null && snap.exists() && canWriteBoardSnapshot(snap, uid)) {
                        batch.update(boardRef, "sortOrder", idx + 1)
                        hasWrites = true
                    }
                }
                if (hasWrites) {
                    batch.commit().await()
                }
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            FirestoreError.logFirestoreError(t, OperationType.UPDATE, "shared_checklists")
            throw t
        }
    }

    suspend fun syncPublicBoardsDirectory(boards: List<SharedChecklist>): Result<Unit> = runCatching {
        val user = auth.currentUser ?: return@runCatching
        val filtered = boards.filter {
            it.id != PUBLIC_DEFAULT_BOARD_ID &&
                it.shareCode != PUBLIC_DEFAULT_BOARD_ID &&
                it.shareCode.isNotBlank()
        }
        val directoryPayload = filtered.map { board ->
            mapOf(
                "shareCode" to board.shareCode.trim().uppercase(),
                "title" to board.title.trim().ifBlank { "Shop Checklist" }.take(120),
                "sortOrder" to board.sortOrder
            )
        }
        val desiredDir = filtered.map {
            Triple(
                it.shareCode.trim().uppercase(),
                it.title.trim().ifBlank { "Shop Checklist" }.take(120),
                it.sortOrder
            )
        }
        val dirSig = desiredDir.joinToString("|") { "${it.first}:${it.second}:${it.third}" }
        val sigKey = "${user.uid}_public_dir_sig"
        if (dirSig.isNotEmpty() && cachePrefs()?.getString(sigKey, null) == dirSig) {
            return@runCatching
        }

        val pointerRef = sharedChecklistsCol().document(PUBLIC_DEFAULT_BOARD_ID)
        val snap = pointerRef.get().await()
        val now = System.currentTimeMillis()
        if (!snap.exists()) {
            val first = filtered.firstOrNull() ?: return@runCatching
            pointerRef.set(
                mapOf(
                    "shareCode" to PUBLIC_DEFAULT_BOARD_ID,
                    "activeShareCode" to first.shareCode.trim().uppercase(),
                    "title" to first.title.trim().ifBlank { "Shop Stock Checklist" }.take(120),
                    "ownerId" to user.uid,
                    "ownerName" to (user.displayName ?: "Shop Owner"),
                    "memberIds" to listOf(user.uid),
                    "isPublicEditable" to first.isPublicEditable,
                    "boardsDirectory" to directoryPayload,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            ).await()
            cachePrefs()?.edit()?.putString(sigKey, dirSig)?.apply()
            return@runCatching
        }

        if (!canWriteBoardSnapshot(snap, user.uid)) {
            return@runCatching
        }

        val currentActive = snap.getString("activeShareCode").orEmpty().trim().uppercase()
        val activeExists = currentActive.isNotEmpty() &&
            filtered.any { it.shareCode.equals(currentActive, ignoreCase = true) }
        val existingDir = (snap.get("boardsDirectory") as? List<*>)?.mapNotNull { raw ->
            val m = raw as? Map<*, *> ?: return@mapNotNull null
            Triple(
                m["shareCode"]?.toString()?.trim()?.uppercase().orEmpty(),
                m["title"]?.toString()?.trim().orEmpty(),
                (m["sortOrder"] as? Number)?.toInt() ?: 0
            )
        } ?: emptyList()

        if (existingDir == desiredDir && (activeExists || filtered.isEmpty())) {
            cachePrefs()?.edit()?.putString(sigKey, dirSig)?.apply()
            return@runCatching
        }

        val updates = mutableMapOf<String, Any>(
            "boardsDirectory" to directoryPayload,
            "updatedAt" to now
        )
        if (!activeExists && filtered.isNotEmpty()) {
            val fallback = filtered.first()
            updates["activeShareCode"] = fallback.shareCode.trim().uppercase()
            updates["title"] = fallback.title.trim().ifBlank { "Shop Stock Checklist" }.take(120)
            updates["isPublicEditable"] = fallback.isPublicEditable
        }
        pointerRef.update(updates).await()
        cachePrefs()?.edit()?.putString(sigKey, dirSig)?.apply()
    }

    private fun categoryKey(name: String): String =
        name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "cat_${System.currentTimeMillis()}" }

    fun extractShareCode(input: String): String {
        val trimmed = input.trim()
        val queryMatch = Regex("[?&#](?:checklist|board)=([^&#]+)", RegexOption.IGNORE_CASE).find(trimmed)
        if (queryMatch != null) {
            val raw = queryMatch.groupValues[1]
            val urlDecoded = runCatching { java.net.URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
            val decoded = urlDecoded.trim().trim('/').uppercase()
            if (decoded.isNotEmpty()) return decoded
        }
        val bareQueryMatch = Regex("^(?:checklist|board)=([^&#]+)", RegexOption.IGNORE_CASE).find(trimmed)
        if (bareQueryMatch != null) {
            val raw = bareQueryMatch.groupValues[1]
            val urlDecoded = runCatching { java.net.URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
            val decoded = urlDecoded.trim().trim('/').uppercase()
            if (decoded.isNotEmpty()) return decoded
        }
        val pathMatch = Regex("/checklist/([^/?#]+)", RegexOption.IGNORE_CASE).find(trimmed)
        if (pathMatch != null) {
            val raw = pathMatch.groupValues[1]
            val urlDecoded = runCatching { java.net.URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
            val decoded = urlDecoded.trim().uppercase()
            if (decoded.isNotEmpty()) return decoded
        }
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return PUBLIC_DEFAULT_BOARD_ID
        }
        return trimmed.uppercase()
    }

    // --- BILLS & BILL ARTICLE THUMBNAILS ---
    fun observeBills(): Flow<List<ShopBill>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            close(IllegalStateException("Unauthenticated"))
            return@callbackFlow
        }
        if (appContext == null) {
            val listener = billsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }
                    val list = snapshot?.documents?.mapNotNull { doc ->
                        doc.toObjectSafe<ShopBill>()?.copy(id = doc.id)
                    } ?: emptyList()
                    trySend(list)
                }
            awaitClose { listener.remove() }
            return@callbackFlow
        }

        val currentMap = LinkedHashMap<String, ShopBill>()
        val cacheSnap = runCatching {
            billsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get(Source.CACHE)
                .await()
        }.getOrNull()
        cacheSnap?.documents?.forEach { doc ->
            doc.toObjectSafe<ShopBill>()?.copy(id = doc.id)?.let { item ->
                currentMap[doc.id] = item
            }
        }

        var watermark = getWatermark(uid, "bills_watermark")
        if (watermark <= 0L) {
            if (currentMap.isNotEmpty()) {
                watermark = currentMap.values.maxOf { maxOf(it.updatedAt, it.createdAt) }.coerceAtLeast(1L)
                setWatermark(uid, "bills_watermark", watermark)
            } else {
                val initialSnap = runCatching {
                    billsCol(uid)
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .get(Source.DEFAULT)
                        .await()
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    close(err)
                }.getOrNull() ?: return@callbackFlow
                initialSnap.documents.forEach { doc ->
                    doc.toObjectSafe<ShopBill>()?.copy(id = doc.id)?.let { item ->
                        currentMap[doc.id] = item
                    }
                }
                watermark = (currentMap.values.maxOfOrNull { maxOf(it.updatedAt, it.createdAt) }
                    ?: System.currentTimeMillis()).coerceAtLeast(1L)
                setWatermark(uid, "bills_watermark", watermark)
            }
        }

        trySend(currentMap.values.sortedByDescending { it.createdAt })

        val refreshJob = launch {
            localBillsRefreshTrigger.collect {
                val refreshedSnap = runCatching {
                    billsCol(uid)
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .get(Source.CACHE)
                        .await()
                }.getOrNull()
                if (refreshedSnap != null) {
                    currentMap.clear()
                    refreshedSnap.documents.forEach { doc ->
                        doc.toObjectSafe<ShopBill>()?.copy(id = doc.id)?.let { item ->
                            currentMap[doc.id] = item
                        }
                    }
                    trySend(currentMap.values.sortedByDescending { it.createdAt })
                }
            }
        }

        val listener = billsCol(uid)
            .whereGreaterThan("updatedAt", watermark)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (currentMap.isNotEmpty() && isQuotaOrOfflineError(error)) {
                        Log.w(REPO_TAG, "Bills delta listener paused (${error.code}); keeping ${currentMap.size} cached bills")
                        return@addSnapshotListener
                    }
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.isEmpty) {
                    var maxSeen = watermark
                    snapshot.documents.forEach { doc ->
                        val item = doc.toObjectSafe<ShopBill>()?.copy(id = doc.id)
                        if (item != null) {
                            currentMap[doc.id] = item
                            maxSeen = maxOf(maxSeen, item.updatedAt, item.createdAt)
                        }
                    }
                    if (maxSeen > watermark) {
                        watermark = maxSeen
                        setWatermark(uid, "bills_watermark", watermark)
                    }
                    trySend(currentMap.values.sortedByDescending { it.createdAt })
                }
            }
        awaitClose {
            refreshJob.cancel()
            listener.remove()
        }
    }

    suspend fun refreshBillsFromCloud(): Result<Int> = runCatching {
        val uid = requireUid()
        val watermark = getWatermark(uid, "bills_watermark")
        val cachedSnap = if (appContext != null) {
            runCatching { billsCol(uid).get(Source.CACHE).await() }.getOrNull()
        } else null
        if (watermark > 0L && cachedSnap != null && !cachedSnap.isEmpty) {
            val deltaSnap = billsCol(uid)
                .whereGreaterThan("updatedAt", watermark)
                .get(Source.DEFAULT)
                .await()
            val maxNewTs = deltaSnap.documents.mapNotNull { doc ->
                doc.toObjectSafe<ShopBill>()?.let { maxOf(it.updatedAt, it.createdAt) }
            }.maxOrNull() ?: watermark
            setWatermark(uid, "bills_watermark", maxOf(watermark, maxNewTs).coerceAtLeast(1L))
            localBillsRefreshTrigger.tryEmit(Unit)
            runCatching { billsCol(uid).get(Source.CACHE).await().size() }.getOrElse { cachedSnap.size() }
        } else {
            val snap = billsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get(Source.DEFAULT)
                .await()
            val maxTs = snap.documents.mapNotNull { doc ->
                doc.toObjectSafe<ShopBill>()?.let { maxOf(it.updatedAt, it.createdAt) }
            }.maxOrNull() ?: System.currentTimeMillis()
            setWatermark(uid, "bills_watermark", maxTs.coerceAtLeast(1L))
            localBillsRefreshTrigger.tryEmit(Unit)
            snap.size()
        }
    }

    suspend fun fetchAllBillArticles(
        bills: List<ShopBill>,
        forceServer: Boolean = false
    ): Result<Map<String, List<BillArticlePhoto>>> = runCatching {
        val uid = requireUid()
        if (bills.isEmpty()) return@runCatching emptyMap()
        val sortComparator = Comparator<BillArticlePhoto> { a, b ->
            val oa = if (a.sortOrder > 0) a.sortOrder else Int.MAX_VALUE
            val ob = if (b.sortOrder > 0) b.sortOrder else Int.MAX_VALUE
            val orderCmp = oa.compareTo(ob)
            if (orderCmp != 0) return@Comparator orderCmp
            val titleCmp = CategorySortHelper.compareNaturally(a.title, b.title)
            if (titleCmp != 0) titleCmp else a.createdAt.compareTo(b.createdAt)
        }
        coroutineScope {
            val results = bills.map { bill ->
                async {
                    val outcome = runCatching {
                        val articlesCol = billArticlesCol(uid, bill.id)
                        val query = articlesCol.orderBy("createdAt", Query.Direction.ASCENDING)
                        val wmKey = "bill_art_${bill.id}"
                        val cachedTs = getWatermark(uid, "${wmKey}_ts")
                        val knownEmpty = getKnownEmptyFlag(uid, wmKey)
                        val cachedSnap = if (appContext != null) {
                            runCatching { query.get(Source.CACHE).await() }.getOrNull()
                        } else null
                        val cachedArticles = cachedSnap?.documents?.mapNotNull { doc ->
                            doc.toObjectSafe<BillArticlePhoto>()?.copy(id = doc.id, billId = bill.id)
                        }.orEmpty()
                        val cacheValid = !forceServer && cachedSnap != null && (
                            (bill.updatedAt > 0L && cachedTs == bill.updatedAt && (cachedArticles.isNotEmpty() || knownEmpty)) ||
                                (cachedTs == 0L && cachedArticles.isNotEmpty())
                            )
                        val articlesList = if (cacheValid) {
                            cachedArticles
                        } else if (cachedArticles.isNotEmpty()) {
                            val maxCachedItemTs = cachedArticles.maxOf { maxOf(it.updatedAt, it.createdAt) }
                            val itemWm = getWatermark(uid, "${wmKey}_item_wm")
                            val deltaCutoff = maxOf(itemWm, maxCachedItemTs, if (cachedTs > 0L) cachedTs else 0L)
                            if (deltaCutoff > 0L) {
                                val deltaSnap = runCatching {
                                    articlesCol.whereGreaterThan("updatedAt", deltaCutoff)
                                        .get(Source.DEFAULT)
                                        .await()
                                }.getOrElse { err ->
                                    if (isQuotaOrOfflineError(err)) null else throw err
                                }
                                if (deltaSnap == null) {
                                    cachedArticles
                                } else {
                                    val merged = LinkedHashMap<String, BillArticlePhoto>(cachedArticles.size + deltaSnap.size())
                                    cachedArticles.forEach { merged[it.id] = it }
                                    var maxDeltaTs = deltaCutoff
                                    deltaSnap.documents.forEach { doc ->
                                        doc.toObjectSafe<BillArticlePhoto>()?.copy(id = doc.id, billId = bill.id)?.let { item ->
                                            merged[doc.id] = item
                                            maxDeltaTs = maxOf(maxDeltaTs, item.updatedAt, item.createdAt)
                                        }
                                    }
                                    setWatermark(uid, "${wmKey}_item_wm", maxDeltaTs.coerceAtLeast(1L))
                                    if (bill.updatedAt > 0L) {
                                        setWatermark(uid, "${wmKey}_ts", bill.updatedAt)
                                    }
                                    setKnownEmptyFlag(uid, wmKey, merged.isEmpty())
                                    merged.values.toList()
                                }
                            } else {
                                val fullSnap = runCatching { query.get(Source.DEFAULT).await() }
                                    .getOrElse { err ->
                                        if (isQuotaOrOfflineError(err)) cachedSnap!! else throw err
                                    }
                                val fullItems = fullSnap.documents.mapNotNull { doc ->
                                    doc.toObjectSafe<BillArticlePhoto>()?.copy(id = doc.id, billId = bill.id)
                                }
                                val maxItemTs = fullItems.maxOfOrNull { maxOf(it.updatedAt, it.createdAt) } ?: 0L
                                if (maxItemTs > 0L) setWatermark(uid, "${wmKey}_item_wm", maxItemTs)
                                if (bill.updatedAt > 0L) setWatermark(uid, "${wmKey}_ts", bill.updatedAt)
                                setKnownEmptyFlag(uid, wmKey, fullItems.isEmpty())
                                fullItems
                            }
                        } else {
                            val snap = runCatching { query.get(Source.DEFAULT).await() }
                                .getOrElse { err ->
                                    if (!forceServer && cachedSnap != null && isQuotaOrOfflineError(err)) {
                                        cachedSnap
                                    } else {
                                        throw err
                                    }
                                }
                            val fetched = snap.documents.mapNotNull { doc ->
                                doc.toObjectSafe<BillArticlePhoto>()?.copy(id = doc.id, billId = bill.id)
                            }
                            val maxItemTs = fetched.maxOfOrNull { maxOf(it.updatedAt, it.createdAt) } ?: 0L
                            if (maxItemTs > 0L) setWatermark(uid, "${wmKey}_item_wm", maxItemTs)
                            if (bill.updatedAt > 0L) setWatermark(uid, "${wmKey}_ts", bill.updatedAt)
                            setKnownEmptyFlag(uid, wmKey, fetched.isEmpty())
                            fetched
                        }
                        articlesList.sortedWith(sortComparator)
                    }
                    bill.id to outcome
                }
            }.awaitAll()
            val succeeded = results.mapNotNull { (billId, outcome) ->
                outcome.getOrNull()?.let { billId to it }
            }.toMap()
            if (succeeded.isEmpty() && results.isNotEmpty()) {
                val firstErr = results.firstNotNullOfOrNull { it.second.exceptionOrNull() }
                if (firstErr != null) throw firstErr
            }
            succeeded
        }
    }

    suspend fun upsertBill(bill: ShopBill): Result<String> = runCatching {
        val uid = requireUid()
        val id = bill.id.ifBlank { UUID.randomUUID().toString() }
        val now = System.currentTimeMillis()
        val cleanCategory = bill.category.trim().ifBlank { "Suits" }
        val resolvedTitle = bill.title.trim().ifBlank {
            bill.partyName.trim().ifBlank { "$cleanCategory Bill" }
        }
        val payload = mapOf(
            "title" to resolvedTitle.take(200),
            "partyName" to bill.partyName.trim(),
            "category" to cleanCategory.take(100),
            "billNumber" to bill.billNumber.trim(),
            "billDate" to bill.billDate.trim(),
            "totalAmount" to bill.totalAmount.trim(),
            "tags" to bill.tags.trim(),
            "notes" to bill.notes.trim(),
            "billImageBase64" to com.example.data.remote.ImageKitService.uploadIfConfigured(
                rawBase64OrUrl = bill.billImageBase64,
                folder = "/shopkeep/bills",
                fileNamePrefix = "bill_${id.take(8)}"
            ),
            "createdAt" to if (bill.id.isBlank()) now else bill.createdAt,
            "updatedAt" to now,
            "userId" to uid
        )
        billsCol(uid).document(id).set(payload).await()
        id
    }

    suspend fun migratePhotosToImageKit(
        onProgress: (com.example.data.remote.PhotoMigrationProgress) -> Unit
    ): Result<com.example.data.remote.PhotoMigrationResult> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Please sign in first."))
        return com.example.data.remote.ImageKitMigrator.migrateAllUserPhotos(
            firestore = firestore,
            uid = uid,
            onProgress = onProgress
        )
    }

    suspend fun addBillArticles(billId: String, articles: List<BillArticlePhoto>): Result<List<BillArticlePhoto>> = runCatching {
        val uid = requireUid()
        require(billId.isNotBlank()) { "Bill ID cannot be blank" }
        if (articles.isEmpty()) return@runCatching emptyList()
        val baseTime = System.currentTimeMillis()
        val saved = mutableListOf<BillArticlePhoto>()

        val batches = mutableListOf<List<BillArticlePhoto>>()
        val currentBatch = mutableListOf<BillArticlePhoto>()
        var currentBatchChars = 0
        val maxBatchChars = 550_000
        val maxDocsPerBatch = 15

        articles.forEach { article ->
            val articleChars = article.allImagesBase64().sumOf { it.length } + 2_048
            if (
                currentBatch.isNotEmpty() &&
                (currentBatch.size >= maxDocsPerBatch || currentBatchChars + articleChars > maxBatchChars)
            ) {
                batches.add(currentBatch.toList())
                currentBatch.clear()
                currentBatchChars = 0
            }
            currentBatch.add(article)
            currentBatchChars += articleChars
        }
        if (currentBatch.isNotEmpty()) {
            batches.add(currentBatch.toList())
        }

        batches.forEach { chunk ->
            val batch = firestore.batch()
            val pendingInChunk = mutableListOf<BillArticlePhoto>()
            chunk.forEach { article ->
                val id = article.id.ifBlank { UUID.randomUUID().toString() }
                val ts = baseTime + saved.size + pendingInChunk.size
                val cleanCat = article.category.trim().ifBlank { "Suits" }
                val cleanTitle = article.title.trim().ifBlank {
                    if (article.isBillPage) "Bill Page" else "Article ${saved.size + pendingInChunk.size + 1}"
                }.take(200)
                val resolvedHist = resolvePiecesLeftHistory(
                    article.piecesLeftHistory,
                    article.piecesLeft,
                    article.piecesLeftDate
                )
                val allImgs = article.allImagesBase64()
                val primaryImg = com.example.data.remote.ImageKitService.uploadIfConfigured(
                    rawBase64OrUrl = allImgs.firstOrNull().orEmpty(),
                    folder = "/shopkeep/bills/${billId.take(12)}",
                    fileNamePrefix = "art_${id.take(8)}"
                )
                val extraImgs = com.example.data.remote.ImageKitService.uploadBatchIfConfigured(
                    items = allImgs.drop(1),
                    folder = "/shopkeep/bills/${billId.take(12)}",
                    fileNamePrefix = "art_${id.take(8)}_e"
                )
                val payload = mapOf(
                    "billId" to billId,
                    "title" to cleanTitle,
                    "partyName" to article.partyName.trim(),
                    "price" to article.price.trim(),
                    "quantity" to article.quantity.trim(),
                    "purchase" to article.purchase.trim(),
                    "profitPercentage" to article.profitPercentage.trim(),
                    "category" to cleanCat.take(100),
                    "tags" to article.tags.trim(),
                    "notes" to article.notes.trim(),
                    "piecesLeft" to article.piecesLeft.trim(),
                    "piecesLeftDate" to article.piecesLeftDate.trim(),
                    "piecesLeftHistory" to piecesLeftHistoryToMaps(resolvedHist),
                    "imageBase64" to primaryImg,
                    "extraImagesBase64" to extraImgs,
                    "sortOrder" to article.sortOrder,
                    "isBillPage" to article.isBillPage,
                    "createdAt" to ts,
                    "updatedAt" to ts,
                    "userId" to uid
                )
                batch.set(billArticlesCol(uid, billId).document(id), payload)
                pendingInChunk.add(
                    article.copy(
                        id = id,
                        billId = billId,
                        title = cleanTitle,
                        quantity = article.quantity.trim(),
                        profitPercentage = article.profitPercentage.trim(),
                        piecesLeft = article.piecesLeft.trim(),
                        piecesLeftDate = article.piecesLeftDate.trim(),
                        piecesLeftHistory = resolvedHist,
                        imageBase64 = primaryImg,
                        extraImagesBase64 = extraImgs,
                        category = cleanCat,
                        createdAt = ts,
                        updatedAt = ts,
                        userId = uid
                    )
                )
            }
            batch.commit().await()
            saved.addAll(pendingInChunk)
        }
        runCatching {
            billsCol(uid).document(billId).update("updatedAt", baseTime + saved.size).await()
        }
        saved
    }

    suspend fun upsertBillArticle(billId: String, article: BillArticlePhoto): Result<BillArticlePhoto> = runCatching {
        val uid = requireUid()
        require(billId.isNotBlank()) { "Bill ID cannot be blank" }
        val id = article.id.ifBlank { UUID.randomUUID().toString() }
        val now = System.currentTimeMillis()
        val cleanCat = article.category.trim().ifBlank { "Suits" }
        val cleanTitle = article.title.trim().ifBlank {
            if (article.isBillPage) "Bill Page" else "Article Photo"
        }.take(200)
        val created = if (article.id.isBlank()) now else article.createdAt
        val resolvedHist = resolvePiecesLeftHistory(
            article.piecesLeftHistory,
            article.piecesLeft,
            article.piecesLeftDate
        )
        val allImgs = article.allImagesBase64()
        val primaryImg = com.example.data.remote.ImageKitService.uploadIfConfigured(
            rawBase64OrUrl = allImgs.firstOrNull().orEmpty(),
            folder = "/shopkeep/bills/${billId.take(12)}",
            fileNamePrefix = "art_${id.take(8)}"
        )
        val extraImgs = com.example.data.remote.ImageKitService.uploadBatchIfConfigured(
            items = allImgs.drop(1),
            folder = "/shopkeep/bills/${billId.take(12)}",
            fileNamePrefix = "art_${id.take(8)}_e"
        )
        val payload = mapOf(
            "billId" to billId,
            "title" to cleanTitle,
            "partyName" to article.partyName.trim(),
            "price" to article.price.trim(),
            "quantity" to article.quantity.trim(),
            "purchase" to article.purchase.trim(),
            "profitPercentage" to article.profitPercentage.trim(),
            "category" to cleanCat.take(100),
            "tags" to article.tags.trim(),
            "notes" to article.notes.trim(),
            "piecesLeft" to article.piecesLeft.trim(),
            "piecesLeftDate" to article.piecesLeftDate.trim(),
            "piecesLeftHistory" to piecesLeftHistoryToMaps(resolvedHist),
            "imageBase64" to primaryImg,
            "extraImagesBase64" to extraImgs,
            "sortOrder" to article.sortOrder,
            "isBillPage" to article.isBillPage,
            "createdAt" to created,
            "updatedAt" to now,
            "userId" to uid
        )
        billArticlesCol(uid, billId).document(id).set(payload).await()
        billsCol(uid).document(billId).update("updatedAt", now).await()
        article.copy(
            id = id,
            billId = billId,
            title = cleanTitle,
            quantity = article.quantity.trim(),
            profitPercentage = article.profitPercentage.trim(),
            piecesLeft = article.piecesLeft.trim(),
            piecesLeftDate = article.piecesLeftDate.trim(),
            piecesLeftHistory = resolvedHist,
            imageBase64 = primaryImg,
            extraImagesBase64 = extraImgs,
            category = cleanCat,
            createdAt = created,
            updatedAt = now,
            userId = uid
        )
    }

    suspend fun reorderBillArticles(billId: String, orderedArticleIds: List<String>): Result<Unit> = runCatching {
        val uid = requireUid()
        require(billId.isNotBlank()) { "Bill ID cannot be blank" }
        val cleanedIds = orderedArticleIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanedIds.isEmpty()) return@runCatching
        val now = System.currentTimeMillis()
        cleanedIds.withIndex().chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { (idx, articleId) ->
                batch.update(
                    billArticlesCol(uid, billId).document(articleId),
                    mapOf("sortOrder" to (idx + 1), "updatedAt" to now)
                )
            }
            batch.commit().await()
        }
        billsCol(uid).document(billId).update("updatedAt", now).await()
    }

    suspend fun deleteBillArticle(billId: String, articleId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        billArticlesCol(uid, billId).document(articleId).delete().await()
        billsCol(uid).document(billId).update("updatedAt", System.currentTimeMillis()).await()
    }

    suspend fun deleteBill(billId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        val articleDocs = billArticlesCol(uid, billId).get().await().documents
        articleDocs.chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { doc -> batch.delete(doc.reference) }
            batch.commit().await()
        }
        billsCol(uid).document(billId).delete().await()
        localBillsRefreshTrigger.tryEmit(Unit)
    }

    // --- BILL CATEGORIES ---
    fun observeBillCategories(): Flow<List<BillCategory>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            close(IllegalStateException("Unauthenticated"))
            return@callbackFlow
        }
        var hasEmitted = false
        val listener = billCategoriesCol(uid)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (hasEmitted && isQuotaOrOfflineError(error)) {
                        Log.w(REPO_TAG, "Bill categories listener paused (${error.code}); keeping cached data")
                        return@addSnapshotListener
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObjectSafe<BillCategory>()?.copy(id = doc.id)
                } ?: emptyList()
                hasEmitted = true
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun upsertBillCategory(category: BillCategory): Result<String> = runCatching {
        val uid = requireUid()
        val trimmed = category.name.trim().take(100)
        require(trimmed.isNotEmpty()) { "Category name cannot be empty" }
        val id = category.id.ifBlank { categoryKey(trimmed) }
        val payload = mapOf(
            "name" to trimmed,
            "isHidden" to category.isHidden,
            "sortOrder" to category.sortOrder,
            "createdAt" to if (category.id.isBlank()) System.currentTimeMillis() else category.createdAt,
            "userId" to uid
        )
        billCategoriesCol(uid).document(id).set(payload, SetOptions.merge()).await()
        if (!category.isHidden) {
            runCatching {
                billCategoriesCol(uid).document("hidden_${categoryKey(trimmed)}").delete().await()
            }
        }
        id
    }

    suspend fun moveBillToCategory(billId: String, newCategory: String): Result<Unit> = runCatching {
        val uid = requireUid()
        val trimmedNew = newCategory.trim()
        require(billId.isNotBlank() && trimmedNew.isNotEmpty()) { "Bill ID and category cannot be blank" }
        val billRef = billsCol(uid).document(billId)
        val snap = billRef.getPreferringCache()
        val oldCategory = snap.getString("category")?.trim().orEmpty()
        val now = System.currentTimeMillis()
        billRef.update(mapOf("category" to trimmedNew.take(100), "updatedAt" to now)).await()

        val articleDocs = billArticlesCol(uid, billId).getPreferringNonEmptyCache().documents
        val matchingArticles = articleDocs.filter { doc ->
            val artCat = doc.getString("category")?.trim().orEmpty()
            artCat.isEmpty() || (oldCategory.isNotEmpty() && artCat.equals(oldCategory, ignoreCase = true))
        }
        matchingArticles.chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { doc ->
                batch.update(doc.reference, mapOf("category" to trimmedNew.take(100), "updatedAt" to now))
            }
            batch.commit().await()
        }
        runCatching {
            billCategoriesCol(uid).document("hidden_${categoryKey(trimmedNew)}").delete().await()
        }
    }

    suspend fun renameBillCategory(
        oldName: String,
        newName: String,
        isDefaultCategory: Boolean
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val trimmedOld = oldName.trim()
        val trimmedNew = newName.trim().take(100)
        require(trimmedNew.isNotEmpty()) { "Category name cannot be empty" }

        val allBillsSnap = billsCol(uid).getPreferringNonEmptyCache()
        val matchingBills = allBillsSnap.documents.filter { doc ->
            doc.getString("category")?.trim()?.equals(trimmedOld, ignoreCase = true) == true
        }
        val allCatsSnap = billCategoriesCol(uid).getPreferringNonEmptyCache()
        val matchingCats = allCatsSnap.documents.filter { doc ->
            val catName = doc.getString("name")?.trim() ?: ""
            val isHiddenFlag = doc.getBoolean("isHidden") == true
            !isHiddenFlag && catName.equals(trimmedOld, ignoreCase = true)
        }

        val now = System.currentTimeMillis()
        matchingBills.chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { doc ->
                batch.update(doc.reference, mapOf("category" to trimmedNew.take(100), "updatedAt" to now))
            }
            batch.commit().await()
        }
        matchingBills.forEach { billDoc ->
            val artDocs = billArticlesCol(uid, billDoc.id).getPreferringNonEmptyCache().documents.filter { artDoc ->
                artDoc.getString("category")?.trim()?.equals(trimmedOld, ignoreCase = true) == true
            }
            artDocs.chunked(350).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { artDoc ->
                    batch.update(artDoc.reference, mapOf("category" to trimmedNew.take(100), "updatedAt" to now))
                }
                batch.commit().await()
            }
        }

        val catBatch = firestore.batch()
        matchingCats.forEach { doc ->
            catBatch.delete(doc.reference)
        }
        catBatch.delete(billCategoriesCol(uid).document("hidden_${categoryKey(trimmedNew)}"))

        if (isDefaultCategory && !trimmedOld.equals(trimmedNew, ignoreCase = true)) {
            val hiddenOldRef = billCategoriesCol(uid).document("hidden_${categoryKey(trimmedOld)}")
            catBatch.set(
                hiddenOldRef,
                mapOf(
                    "name" to trimmedOld,
                    "isHidden" to true,
                    "sortOrder" to 0,
                    "createdAt" to now,
                    "userId" to uid
                )
            )
        }

        val newCatRef = billCategoriesCol(uid).document(categoryKey(trimmedNew))
        catBatch.set(
            newCatRef,
            mapOf(
                "name" to trimmedNew,
                "isHidden" to false,
                "sortOrder" to 0,
                "createdAt" to now,
                "userId" to uid
            )
        )
        catBatch.commit().await()
    }

    suspend fun deleteBillCategory(
        categoryName: String,
        isDefaultCategory: Boolean,
        moveBillsTo: String? = null
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val trimmed = categoryName.trim()
        require(trimmed.isNotEmpty()) { "Category name cannot be empty" }

        val allBillsSnap = billsCol(uid).getPreferringNonEmptyCache()
        val matchingBills = allBillsSnap.documents.filter { doc ->
            doc.getString("category")?.trim()?.equals(trimmed, ignoreCase = true) == true
        }
        val now = System.currentTimeMillis()
        val targetCategory = moveBillsTo?.trim()?.takeIf { it.isNotEmpty() }

        if (targetCategory != null) {
            matchingBills.chunked(350).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc ->
                    batch.update(doc.reference, mapOf("category" to targetCategory.take(100), "updatedAt" to now))
                }
                batch.commit().await()
            }
            matchingBills.forEach { billDoc ->
                val artDocs = billArticlesCol(uid, billDoc.id).getPreferringNonEmptyCache().documents.filter { artDoc ->
                    artDoc.getString("category")?.trim()?.equals(trimmed, ignoreCase = true) == true
                }
                artDocs.chunked(350).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { artDoc ->
                        batch.update(artDoc.reference, mapOf("category" to targetCategory.take(100), "updatedAt" to now))
                    }
                    batch.commit().await()
                }
            }
        } else {
            matchingBills.forEach { billDoc ->
                deleteBill(billDoc.id).getOrThrow()
            }
        }

        val allCatsSnap = billCategoriesCol(uid).getPreferringNonEmptyCache()
        val matchingCats = allCatsSnap.documents.filter { doc ->
            doc.getString("name")?.trim()?.equals(trimmed, ignoreCase = true) == true &&
                doc.getBoolean("isHidden") != true
        }

        val catBatch = firestore.batch()
        matchingCats.forEach { doc -> catBatch.delete(doc.reference) }
        if (isDefaultCategory) {
            catBatch.set(
                billCategoriesCol(uid).document("hidden_${categoryKey(trimmed)}"),
                mapOf(
                    "name" to trimmed,
                    "isHidden" to true,
                    "sortOrder" to 0,
                    "createdAt" to now,
                    "userId" to uid
                )
            )
        }
        if (targetCategory != null) {
            catBatch.delete(billCategoriesCol(uid).document("hidden_${categoryKey(targetCategory)}"))
        }
        catBatch.commit().await()
    }

    suspend fun reorderBillCategories(orderedNames: List<String>): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleaned = orderedNames
            .map { it.trim().take(100) }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
        if (cleaned.isEmpty()) return@runCatching
        val existingSnap = billCategoriesCol(uid).getPreferringNonEmptyCache()
        val createdAtByDocId = existingSnap.documents.associate { doc ->
            doc.id to (doc.getLong("createdAt") ?: System.currentTimeMillis())
        }
        val now = System.currentTimeMillis()
        cleaned.withIndex().chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { (idx, name) ->
                val docId = categoryKey(name)
                val docRef = billCategoriesCol(uid).document(docId)
                batch.set(
                    docRef,
                    mapOf(
                        "name" to name,
                        "isHidden" to false,
                        "sortOrder" to idx + 1,
                        "createdAt" to (createdAtByDocId[docId] ?: now),
                        "userId" to uid
                    ),
                    SetOptions.merge()
                )
            }
            batch.commit().await()
        }
    }

    // --- BILL PARTY ORGANIZATION / CLUBBING ---
    suspend fun assignBillParty(billId: String, newPartyName: String): Result<Unit> = runCatching {
        val uid = requireUid()
        require(billId.isNotBlank()) { "Bill ID cannot be blank" }
        val trimmedParty = newPartyName.trim().take(150)
        val billRef = billsCol(uid).document(billId)
        val snap = billRef.getPreferringCache()
        val oldParty = snap.getString("partyName")?.trim().orEmpty()
        val now = System.currentTimeMillis()
        billRef.update(mapOf("partyName" to trimmedParty, "updatedAt" to now)).await()

        val articleDocs = billArticlesCol(uid, billId).getPreferringNonEmptyCache().documents
        val matchingArticles = articleDocs.filter { doc ->
            val artParty = doc.getString("partyName")?.trim().orEmpty()
            artParty.isEmpty() || (oldParty.isNotEmpty() && artParty.equals(oldParty, ignoreCase = true))
        }
        matchingArticles.chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { doc ->
                batch.update(doc.reference, mapOf("partyName" to trimmedParty, "updatedAt" to now))
            }
            batch.commit().await()
        }
    }

    suspend fun renameOrMergeBillParty(
        oldPartyName: String,
        newPartyName: String,
        scopeCategory: String? = null
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val trimmedOld = oldPartyName.trim()
        val trimmedNew = newPartyName.trim().take(150)
        require(trimmedOld.isNotEmpty() && trimmedNew.isNotEmpty()) { "Party names cannot be blank" }

        val cleanScope = scopeCategory?.trim()?.takeIf { it.isNotEmpty() && !it.equals("All", ignoreCase = true) }
        val allBillsSnap = billsCol(uid).getPreferringNonEmptyCache()
        val matchingBills = allBillsSnap.documents.filter { doc ->
            val partyMatches = doc.getString("partyName")?.trim()?.equals(trimmedOld, ignoreCase = true) == true
            val categoryMatches = cleanScope == null ||
                doc.getString("category")?.trim()?.equals(cleanScope, ignoreCase = true) == true
            partyMatches && categoryMatches
        }

        val now = System.currentTimeMillis()
        matchingBills.chunked(350).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { doc ->
                batch.update(doc.reference, mapOf("partyName" to trimmedNew, "updatedAt" to now))
            }
            batch.commit().await()
        }
        matchingBills.forEach { billDoc ->
            val artDocs = billArticlesCol(uid, billDoc.id).getPreferringNonEmptyCache().documents.filter { artDoc ->
                val artParty = artDoc.getString("partyName")?.trim().orEmpty()
                artParty.isEmpty() || artParty.equals(trimmedOld, ignoreCase = true)
            }
            artDocs.chunked(350).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { artDoc ->
                    batch.update(artDoc.reference, mapOf("partyName" to trimmedNew, "updatedAt" to now))
                }
                batch.commit().await()
            }
        }
    }

    // --- EMAIL-RESTRICTED SHARED BILLS TAB ---
    fun extractBillShareCode(input: String): String {
        val trimmed = input.trim()
        if (trimmed.contains("bills=", ignoreCase = true)) {
            val idx = trimmed.indexOf("bills=", ignoreCase = true)
            val after = trimmed.substring(idx + 6).substringBefore("&").substringBefore("#")
            val decoded = java.net.URLDecoder.decode(after, "UTF-8").trim().trim('/').uppercase()
            if (decoded.isNotEmpty()) return decoded
        }
        if (trimmed.contains("/bills/", ignoreCase = true)) {
            val lower = trimmed.lowercase()
            val idx = lower.indexOf("/bills/")
            val after = trimmed.substring(idx + 7).substringBefore("?").substringBefore("#").substringBefore("/")
            val decoded = java.net.URLDecoder.decode(after, "UTF-8").trim().uppercase()
            if (decoded.isNotEmpty()) return decoded
        }
        return trimmed.uppercase()
    }

    fun observeMySharedBillLinks(): Flow<List<SharedBillLink>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            close(IllegalStateException("Unauthenticated"))
            return@callbackFlow
        }
        var hasEmittedMine = false
        val listener = sharedBillsCol()
            .whereEqualTo("ownerId", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (hasEmittedMine && isQuotaOrOfflineError(error)) {
                        Log.w(REPO_TAG, "My shared bill links listener paused (${error.code}); keeping cached data")
                        return@addSnapshotListener
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObjectSafe<SharedBillLink>()?.copy(id = doc.id)
                }?.sortedWith(
                    Comparator<SharedBillLink> { a, b ->
                        val cmp = CategorySortHelper.compareNaturally(a.title, b.title)
                        if (cmp != 0) cmp else b.updatedAt.compareTo(a.updatedAt)
                    }
                ) ?: emptyList()
                hasEmittedMine = true
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun observeSharedWithMeBillLinks(): Flow<List<SharedBillLink>> = callbackFlow {
        val emailLower = auth.currentUser?.email?.let { normalizeEmailAddress(it) }.orEmpty()
        if (emailLower.isBlank()) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        var hasEmittedIncoming = false
        val listener = sharedBillsCol()
            .whereArrayContains("allowedEmails", emailLower)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (hasEmittedIncoming && isQuotaOrOfflineError(error)) {
                        Log.w(REPO_TAG, "Incoming shared bill links listener paused (${error.code}); keeping cached data")
                        return@addSnapshotListener
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObjectSafe<SharedBillLink>()?.copy(id = doc.id)
                }?.sortedWith(
                    Comparator<SharedBillLink> { a, b ->
                        val cmp = CategorySortHelper.compareNaturally(a.title, b.title)
                        if (cmp != 0) cmp else b.updatedAt.compareTo(a.updatedAt)
                    }
                ) ?: emptyList()
                hasEmittedIncoming = true
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun publishOrUpdateSharedBillLink(
        existingShareCode: String? = null,
        title: String,
        allowedEmails: List<String>,
        categoryFilter: String = "All",
        partyFilter: String = "All",
        bills: List<ShopBill>,
        articlesByBillId: Map<String, List<BillArticlePhoto>>
    ): Result<SharedBillLink> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("User must be signed in")
        val cleanEmails = allowedEmails
            .map { normalizeEmailAddress(it) }
            .filter { isValidEmailAddress(it) }
            .distinct()
            .take(MAX_SHARED_BILL_ALLOWED_EMAILS)

        val cleanTitle = title.trim().ifBlank { "My Shop Bills" }.take(120)
        val cleanCat = categoryFilter.trim().ifBlank { "All" }.take(100)
        val cleanParty = partyFilter.trim().ifBlank { "All" }.take(150)
        val code = existingShareCode?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
            ?: ("BILLS-" + UUID.randomUUID().toString().take(6).uppercase())

        val filteredBills = bills
            .filter { b -> cleanCat.equals("All", ignoreCase = true) || b.category.trim().equals(cleanCat, ignoreCase = true) }
            .filter { b -> cleanParty.equals("All", ignoreCase = true) || b.partyName.trim().equals(cleanParty, ignoreCase = true) }

        val matchedArticles = filteredBills.flatMap { bill ->
            articlesByBillId[bill.id].orEmpty().map { art ->
                art.copy(billId = bill.id)
            }
        }

        val boardRef = sharedBillsCol().document(code)
        val existingSnap = runCatching { boardRef.get().await() }.getOrNull()
        val now = System.currentTimeMillis()
        val createdAt = existingSnap?.getLong("createdAt") ?: now
        val sortOrder = existingSnap?.getLong("sortOrder")?.toInt() ?: 0
        val ownerEmailLower = user.email?.let { normalizeEmailAddress(it) }.orEmpty()

        val boardPayload = mapOf(
            "shareCode" to code,
            "title" to cleanTitle,
            "ownerId" to user.uid,
            "ownerName" to (user.displayName ?: "Shop Owner"),
            "ownerEmail" to ownerEmailLower,
            "allowedEmails" to cleanEmails,
            "categoryFilter" to cleanCat,
            "partyFilter" to cleanParty,
            "billCount" to filteredBills.size,
            "articleCount" to matchedArticles.size,
            "sortOrder" to sortOrder,
            "createdAt" to createdAt,
            "updatedAt" to now
        )
        boardRef.set(boardPayload).await()

        val desiredBillIds = filteredBills.map { it.id.ifBlank { UUID.randomUUID().toString() } }
        val billIdLookup = filteredBills.zip(desiredBillIds).associate { (b, id) -> b.id to id }

        val existingBillDocs = boardRef.collection("bills")
            .whereEqualTo("ownerId", user.uid)
            .get()
            .await()
            .documents
        val desiredBillIdSet = desiredBillIds.toSet()
        existingBillDocs
            .filter { it.id !in desiredBillIdSet }
            .chunked(300)
            .forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }

        filteredBills.zip(desiredBillIds).chunked(4).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { (bill, billDocId) ->
                val payload = mapOf(
                    "ownerId" to user.uid,
                    "allowedEmails" to cleanEmails,
                    "title" to bill.title.trim().ifBlank {
                        bill.partyName.trim().ifBlank { "${bill.category.ifBlank { "Suits" }} Bill" }
                    }.take(200),
                    "partyName" to bill.partyName.trim(),
                    "category" to bill.category.trim().ifBlank { "Suits" }.take(100),
                    "billNumber" to bill.billNumber.trim(),
                    "billDate" to bill.billDate.trim(),
                    "totalAmount" to bill.totalAmount.trim(),
                    "tags" to bill.tags.trim(),
                    "notes" to bill.notes.trim(),
                    "billImageBase64" to bill.billImageBase64,
                    "createdAt" to bill.createdAt,
                    "updatedAt" to now,
                    "userId" to user.uid
                )
                batch.set(boardRef.collection("bills").document(billDocId), payload)
            }
            batch.commit().await()
        }

        val preparedArticles = matchedArticles.map { art ->
            val artId = art.id.ifBlank { UUID.randomUUID().toString() }
            val resolvedBillId = billIdLookup[art.billId] ?: art.billId
            artId to art.copy(billId = resolvedBillId)
        }
        val desiredArticleIdSet = preparedArticles.map { it.first }.toSet()
        val existingArticleDocs = boardRef.collection("articles")
            .whereEqualTo("ownerId", user.uid)
            .get()
            .await()
            .documents
        existingArticleDocs
            .filter { it.id !in desiredArticleIdSet }
            .chunked(300)
            .forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }

        preparedArticles.chunked(5).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { (artId, art) ->
                val allImgs = art.allImagesBase64()
                val primaryImg = allImgs.firstOrNull().orEmpty()
                val extraImgs = allImgs.drop(1)
                val payload = mapOf(
                    "ownerId" to user.uid,
                    "allowedEmails" to cleanEmails,
                    "billId" to art.billId,
                    "title" to art.title.trim().ifBlank { "Article" }.take(200),
                    "partyName" to art.partyName.trim(),
                    "price" to art.price.trim(),
                    "quantity" to art.quantity.trim(),
                    "purchase" to art.purchase.trim(),
                    "profitPercentage" to art.profitPercentage.trim(),
                    "category" to art.category.trim().ifBlank { "Suits" }.take(100),
                    "tags" to art.tags.trim(),
                    "notes" to art.notes.trim(),
                    "piecesLeft" to art.piecesLeft.trim(),
                    "piecesLeftDate" to art.piecesLeftDate.trim(),
                    "piecesLeftHistory" to piecesLeftHistoryToMaps(
                        resolvePiecesLeftHistory(art.piecesLeftHistory, art.piecesLeft, art.piecesLeftDate)
                    ),
                    "imageBase64" to primaryImg,
                    "extraImagesBase64" to extraImgs,
                    "sortOrder" to art.sortOrder,
                    "isBillPage" to art.isBillPage,
                    "createdAt" to art.createdAt,
                    "updatedAt" to now,
                    "userId" to user.uid
                )
                batch.set(boardRef.collection("articles").document(artId), payload)
            }
            batch.commit().await()
        }

        SharedBillLink(
            id = code,
            shareCode = code,
            title = cleanTitle,
            ownerId = user.uid,
            ownerName = user.displayName ?: "Shop Owner",
            ownerEmail = ownerEmailLower,
            allowedEmails = cleanEmails,
            categoryFilter = cleanCat,
            partyFilter = cleanParty,
            billCount = filteredBills.size,
            articleCount = matchedArticles.size,
            sortOrder = sortOrder,
            createdAt = createdAt,
            updatedAt = now
        )
    }

    suspend fun updateSharedBillAllowedEmails(
        shareCode: String,
        allowedEmails: List<String>
    ): Result<List<String>> = runCatching {
        val uid = requireUid()
        val code = shareCode.trim().uppercase()
        require(code.isNotBlank()) { "Share code cannot be blank" }
        val cleanEmails = allowedEmails
            .map { normalizeEmailAddress(it) }
            .filter { isValidEmailAddress(it) }
            .distinct()
            .take(MAX_SHARED_BILL_ALLOWED_EMAILS)

        val now = System.currentTimeMillis()
        val boardRef = sharedBillsCol().document(code)
        boardRef.update(
            mapOf(
                "allowedEmails" to cleanEmails,
                "updatedAt" to now
            )
        ).await()

        val billDocs = boardRef.collection("bills").whereEqualTo("ownerId", uid).get().await().documents
        billDocs.chunked(250).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { doc ->
                batch.update(doc.reference, mapOf("allowedEmails" to cleanEmails, "updatedAt" to now))
            }
            batch.commit().await()
        }

        val articleDocs = boardRef.collection("articles").whereEqualTo("ownerId", uid).get().await().documents
        articleDocs.chunked(250).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { doc ->
                batch.update(doc.reference, mapOf("allowedEmails" to cleanEmails, "updatedAt" to now))
            }
            batch.commit().await()
        }
        cleanEmails
    }

    suspend fun deleteSharedBillLink(shareCode: String): Result<Unit> = runCatching {
        val uid = requireUid()
        val code = shareCode.trim().uppercase()
        require(code.isNotBlank()) { "Share code cannot be blank" }
        val boardRef = sharedBillsCol().document(code)

        val articleDocs = boardRef.collection("articles").whereEqualTo("ownerId", uid).get().await().documents
        articleDocs.chunked(300).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { doc -> batch.delete(doc.reference) }
            batch.commit().await()
        }

        val billDocs = boardRef.collection("bills").whereEqualTo("ownerId", uid).get().await().documents
        billDocs.chunked(300).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { doc -> batch.delete(doc.reference) }
            batch.commit().await()
        }

        boardRef.delete().await()
    }

    suspend fun fetchSharedBillBundle(
        rawCodeOrUrl: String,
        forceServer: Boolean = false
    ): Result<SharedBillBundle> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Please sign in with Google to view this private Bills link")
        val code = extractBillShareCode(rawCodeOrUrl)
        require(code.isNotBlank()) { "Invalid Bills share code or link" }
        val emailLower = user.email?.let { normalizeEmailAddress(it) }.orEmpty()

        val boardRef = sharedBillsCol().document(code)
        val snap = try {
            boardRef.get(Source.DEFAULT).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                throw SecurityException(
                    "Access denied: ${emailLower.ifBlank { "your Google account" }} is not authorized to view this Bills link."
                )
            }
            if (!forceServer && appContext != null && isQuotaOrOfflineError(e)) {
                runCatching { boardRef.get(Source.CACHE).await() }.getOrNull() ?: throw e
            } else {
                throw e
            }
        }

        if (!snap.exists()) {
            throw NoSuchElementException("Shared Bills link '$code' was not found")
        }

        val link = snap.toObjectSafe<SharedBillLink>()?.copy(id = snap.id)
            ?: throw IllegalStateException("Malformed shared bills link")

        val isOwner = link.ownerId == user.uid
        if (!isOwner && emailLower.isBlank()) {
            throw SecurityException("A verified Google email address is required to access this link.")
        }

        val billsQuery = if (isOwner) {
            boardRef.collection("bills").whereEqualTo("ownerId", user.uid)
        } else {
            boardRef.collection("bills").whereArrayContains("allowedEmails", emailLower)
        }
        val articlesQuery = if (isOwner) {
            boardRef.collection("articles").whereEqualTo("ownerId", user.uid)
        } else {
            boardRef.collection("articles").whereArrayContains("allowedEmails", emailLower)
        }

        val wmKey = "shared_bill_$code"
        val cachedTs = getWatermark(user.uid, "${wmKey}_ts")
        val billsKnownEmpty = getKnownEmptyFlag(user.uid, "${wmKey}_bills")
        val articlesKnownEmpty = getKnownEmptyFlag(user.uid, "${wmKey}_articles")
        val canCheckCache = !forceServer && appContext != null && link.updatedAt > 0L && cachedTs == link.updatedAt

        coroutineScope {
            try {
                val billsDeferred = async {
                    val cached = if (!forceServer && appContext != null) {
                        runCatching { billsQuery.get(Source.CACHE).await() }.getOrNull()
                    } else null
                    val snapResult = if (canCheckCache && cached != null && (!cached.isEmpty || billsKnownEmpty)) {
                        cached
                    } else {
                        runCatching { billsQuery.get(Source.DEFAULT).await() }.getOrElse { err ->
                            if (!forceServer && cached != null && (!cached.isEmpty || billsKnownEmpty) && isQuotaOrOfflineError(err)) {
                                cached
                            } else {
                                throw err
                            }
                        }
                    }
                    snapResult to snapResult.documents.mapNotNull { doc ->
                        doc.toObjectSafe<ShopBill>()?.copy(id = doc.id)
                    }.sortedByDescending { it.createdAt }
                }
                val articlesDeferred = async {
                    val cached = if (!forceServer && appContext != null) {
                        runCatching { articlesQuery.get(Source.CACHE).await() }.getOrNull()
                    } else null
                    val snapResult = if (canCheckCache && cached != null && (!cached.isEmpty || articlesKnownEmpty)) {
                        cached
                    } else {
                        runCatching { articlesQuery.get(Source.DEFAULT).await() }.getOrElse { err ->
                            if (!forceServer && cached != null && (!cached.isEmpty || articlesKnownEmpty) && isQuotaOrOfflineError(err)) {
                                cached
                            } else {
                                throw err
                            }
                        }
                    }
                    snapResult to snapResult.documents.mapNotNull { doc ->
                        doc.toObjectSafe<BillArticlePhoto>()?.copy(id = doc.id)
                    }.sortedWith(
                        Comparator<BillArticlePhoto> { a, b ->
                            val oa = if (a.sortOrder > 0) a.sortOrder else Int.MAX_VALUE
                            val ob = if (b.sortOrder > 0) b.sortOrder else Int.MAX_VALUE
                            val orderCmp = oa.compareTo(ob)
                            if (orderCmp != 0) return@Comparator orderCmp
                            val titleCmp = CategorySortHelper.compareNaturally(a.title, b.title)
                            if (titleCmp != 0) titleCmp else a.createdAt.compareTo(b.createdAt)
                        }
                    )
                }
                val (billsSnap, bills) = billsDeferred.await()
                val (articlesSnap, articlesList) = articlesDeferred.await()
                if (link.updatedAt > 0L) {
                    setWatermark(user.uid, "${wmKey}_ts", link.updatedAt)
                    setKnownEmptyFlag(user.uid, "${wmKey}_bills", billsSnap.isEmpty)
                    setKnownEmptyFlag(user.uid, "${wmKey}_articles", articlesSnap.isEmpty)
                }
                val articles = articlesList.groupBy { it.billId }
                SharedBillBundle(
                    link = link,
                    bills = bills,
                    articlesByBillId = articles
                )
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    throw SecurityException(
                        "Access denied: ${emailLower.ifBlank { "your Google account" }} is not authorized to view all bills in this link."
                    )
                }
                throw e
            }
        }
    }

    // --- GLOBAL METADATA OPTION RENAMES (PARTY NAME & TAGS) ---
    suspend fun renamePartyNameAcrossRecords(
        oldParty: String,
        newParty: String,
        sharedCodes: List<String> = emptyList()
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val trimmedOld = oldParty.trim()
        val trimmedNew = newParty.trim().take(150)
        require(trimmedOld.isNotEmpty() && trimmedNew.isNotEmpty()) { "Party name cannot be empty" }
        val now = System.currentTimeMillis()

        suspend fun updateMatchingDocs(docs: List<DocumentSnapshot>, isPersonal: Boolean, pathHint: String) {
            val matching = docs.filter { doc ->
                doc.getString("partyName")?.trim()?.equals(trimmedOld, ignoreCase = true) == true
            }
            try {
                matching.chunked(350).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { doc ->
                        val updates = mutableMapOf<String, Any>(
                            "partyName" to trimmedNew,
                            "updatedAt" to now
                        )
                        if (isPersonal && doc.getString("userId") != uid) {
                            updates["userId"] = uid
                        }
                        if (isPersonal && doc.getLong("createdAt") == null) {
                            updates["createdAt"] = now
                        }
                        if (isPersonal && doc.getString("title").isNullOrBlank()) {
                            updates["title"] = "Record"
                        }
                        if (isPersonal && doc.getString("category").isNullOrBlank()) {
                            updates["category"] = "General"
                        }
                        batch.set(doc.reference, updates, SetOptions.merge())
                    }
                    batch.commit().await()
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                FirestoreError.logFirestoreError(t, OperationType.UPDATE, pathHint)
                throw t
            }
        }

        updateMatchingDocs(checklistItemsCol(uid).getPreferringNonEmptyCache().documents, true, "users/$uid/checklist_items")
        updateMatchingDocs(photosCol(uid).getPreferringNonEmptyCache().documents, true, "users/$uid/photos")

        val billDocs = billsCol(uid).getPreferringNonEmptyCache().documents
        updateMatchingDocs(billDocs, true, "users/$uid/bills")
        billDocs.forEach { billDoc ->
            updateMatchingDocs(
                billArticlesCol(uid, billDoc.id).getPreferringNonEmptyCache().documents,
                true,
                "users/$uid/bills/${billDoc.id}/articles"
            )
        }

        sharedCodes
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() && it != PUBLIC_DEFAULT_BOARD_ID }
            .distinct()
            .forEach { code ->
                runCatching {
                    updateMatchingDocs(
                        sharedChecklistsCol().document(code).collection("items").getPreferringNonEmptyCache().documents,
                        false,
                        "shared_checklists/$code/items"
                    )
                }
            }
    }

    suspend fun renameTagAcrossRecords(
        oldTag: String,
        newTag: String,
        sharedCodes: List<String> = emptyList()
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val trimmedOld = oldTag.trim()
        val trimmedNew = newTag.trim().take(100)
        require(trimmedOld.isNotEmpty() && trimmedNew.isNotEmpty()) { "Tag cannot be empty" }
        val now = System.currentTimeMillis()

        fun replaceTagInCsv(rawTags: String?): String? {
            val tokens = (rawTags ?: "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (tokens.none { it.equals(trimmedOld, ignoreCase = true) }) return null
            return tokens
                .map { if (it.equals(trimmedOld, ignoreCase = true)) trimmedNew else it }
                .distinctBy { it.lowercase() }
                .joinToString(", ")
        }

        suspend fun updateMatchingDocs(docs: List<DocumentSnapshot>, isPersonal: Boolean, pathHint: String) {
            val updates = docs.mapNotNull { doc ->
                replaceTagInCsv(doc.getString("tags"))?.let { doc to it }
            }
            try {
                updates.chunked(350).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { (doc, nextTags) ->
                        val payload = mutableMapOf<String, Any>(
                            "tags" to nextTags,
                            "updatedAt" to now
                        )
                        if (isPersonal && doc.getString("userId") != uid) {
                            payload["userId"] = uid
                        }
                        if (isPersonal && doc.getLong("createdAt") == null) {
                            payload["createdAt"] = now
                        }
                        if (isPersonal && doc.getString("title").isNullOrBlank()) {
                            payload["title"] = "Record"
                        }
                        if (isPersonal && doc.getString("category").isNullOrBlank()) {
                            payload["category"] = "General"
                        }
                        batch.set(doc.reference, payload, SetOptions.merge())
                    }
                    batch.commit().await()
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                FirestoreError.logFirestoreError(t, OperationType.UPDATE, pathHint)
                throw t
            }
        }

        updateMatchingDocs(checklistItemsCol(uid).getPreferringNonEmptyCache().documents, true, "users/$uid/checklist_items")
        updateMatchingDocs(photosCol(uid).getPreferringNonEmptyCache().documents, true, "users/$uid/photos")

        val billDocs = billsCol(uid).getPreferringNonEmptyCache().documents
        updateMatchingDocs(billDocs, true, "users/$uid/bills")
        billDocs.forEach { billDoc ->
            updateMatchingDocs(
                billArticlesCol(uid, billDoc.id).getPreferringNonEmptyCache().documents,
                true,
                "users/$uid/bills/${billDoc.id}/articles"
            )
        }

        sharedCodes
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() && it != PUBLIC_DEFAULT_BOARD_ID }
            .distinct()
            .forEach { code ->
                runCatching {
                    updateMatchingDocs(
                        sharedChecklistsCol().document(code).collection("items").getPreferringNonEmptyCache().documents,
                        false,
                        "shared_checklists/$code/items"
                    )
                }
            }
    }
}
