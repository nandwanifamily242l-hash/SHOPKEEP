package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.data.model.CategorySortHelper
import com.example.data.model.HouseholdTask
import com.example.data.model.SharedChecklist
import com.example.data.model.SharedChecklistItem
import com.example.data.model.TaskPriority
import com.example.data.repository.TaskRepository
import com.example.ui.components.ImageUtils
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

const val WIDGET_ALL_CATEGORIES = "__ALL__"
const val WIDGET_THUMB_MAX_DIM = 220

data class WidgetNoteSnapshot(
    val id: String,
    val title: String,
    val body: String,
    val isPinned: Boolean,
    val isCompleted: Boolean,
    val updatedAt: Long
)

data class WidgetItemSnapshot(
    val id: String,
    val title: String,
    val category: String,
    val badge: String,
    val createdAt: Long,
    val thumbFileName: String
)

data class WidgetBoardSnapshot(
    val shareCode: String,
    val title: String,
    val hideItemName: Boolean,
    val declaredCategories: List<String>,
    val items: List<WidgetItemSnapshot>,
    val updatedAt: Long
)

data class WidgetCategorySummary(
    val name: String,
    val count: Int
)

sealed class WidgetListRow {
    data class CategoryHeader(
        val category: String,
        val count: Int
    ) : WidgetListRow()

    data class PhotoPair(
        val left: WidgetItemSnapshot,
        val right: WidgetItemSnapshot?
    ) : WidgetListRow()
}

data class WidgetInstanceConfig(
    val boardCode: String = "",
    val selectedCategory: String = WIDGET_ALL_CATEGORIES
)

object LiveBoardWidgetStore {
    private const val PREFS_NAME = "shopkeep_live_board_widget_prefs"
    private const val CACHE_DIR_NAME = "widget_live_boards"
    private const val THUMBS_DIR_NAME = "thumbs"
    private const val SNAPSHOT_FILE_NAME = "snapshot.json"
    private const val NOTES_FILE_NAME = "notes.json"
    private const val MAX_ITEMS_PER_BOARD = 120
    private const val MAX_NOTES = 80

    private val lock = Any()

    // Pure-JVM helpers (covered by unit tests)
    internal fun resolveAdjacentIndex(current: Int, size: Int, delta: Int): Int {
        if (size <= 0) return 0
        val safeCurrent = current.coerceIn(0, size - 1)
        return ((safeCurrent + delta) % size + size) % size
    }

    internal fun sortNotesForWidget(notes: List<WidgetNoteSnapshot>): List<WidgetNoteSnapshot> {
        return notes.sortedWith(
            compareByDescending<WidgetNoteSnapshot> { it.isPinned }
                .thenBy { it.isCompleted }
                .thenByDescending { it.updatedAt }
        )
    }

    internal fun fromHouseholdTask(task: HouseholdTask): WidgetNoteSnapshot {
        val cleanTitle = task.title.trim().ifBlank {
            task.description.lineSequence().firstOrNull()?.trim()?.take(60).orEmpty()
                .ifBlank { "Shop Note" }
        }
        return WidgetNoteSnapshot(
            id = task.id,
            title = cleanTitle,
            body = task.description.trim(),
            isPinned = task.priorityEnum() == TaskPriority.URGENT_IMPORTANT,
            isCompleted = task.isCompleted,
            updatedAt = maxOf(task.updatedAt, task.createdAt)
        )
    }

    internal fun formatNoteCounter(index: Int, total: Int): String {
        if (total <= 0) return ""
        val safeIndex = index.coerceIn(0, total - 1)
        return "${safeIndex + 1}/$total"
    }

    internal fun formatNoteSnippet(note: WidgetNoteSnapshot): String {
        return note.body
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    internal fun formatNoteSubtitle(note: WidgetNoteSnapshot): String {
        val snippet = formatNoteSnippet(note)
        if (snippet.isNotBlank() && !snippet.equals(note.title, ignoreCase = true)) {
            return snippet.uppercase()
        }
        return when {
            note.isCompleted -> "DONE"
            note.isPinned -> "PINNED"
            else -> "SHOP NOTE"
        }
    }

    sealed class WidgetNoteStripItem {
        data class NoteCard(val note: WidgetNoteSnapshot) : WidgetNoteStripItem()
        data object AddButton : WidgetNoteStripItem()
    }

    /**
     * Orders active notes first (pinned, then newest), inserts the inline "+ Add" card
     * right at the end of active notes BEFORE completed notes, then lists completed notes.
     */
    internal fun buildNoteStripItems(notes: List<WidgetNoteSnapshot>): List<WidgetNoteStripItem> {
        val sorted = sortNotesForWidget(notes)
        val active = sorted.filter { !it.isCompleted }.map { WidgetNoteStripItem.NoteCard(it) }
        val completed = sorted.filter { it.isCompleted }.map { WidgetNoteStripItem.NoteCard(it) }
        return active + WidgetNoteStripItem.AddButton + completed
    }

    internal fun visibleNoteSlotCount(minWidthDp: Int): Int = when {
        minWidthDp >= 470 -> 5
        minWidthDp >= 350 -> 4
        else -> 3
    }

    /**
     * Advances the horizontal note window by roughly one row while clamping to the end so
     * the visible row stays full, wrapping back to 0 past the end (and to the last page before 0).
     */
    internal fun resolveNoteRowOffset(
        currentOffset: Int,
        deltaPages: Int,
        totalItems: Int,
        visibleSlots: Int
    ): Int {
        val safeSlots = visibleSlots.coerceAtLeast(1)
        val maxOffset = (totalItems - safeSlots).coerceAtLeast(0)
        if (maxOffset == 0) return 0
        val safeCurrent = currentOffset.coerceIn(0, maxOffset)
        return when {
            deltaPages > 0 -> {
                if (safeCurrent >= maxOffset) 0
                else (safeCurrent + safeSlots).coerceAtMost(maxOffset)
            }
            deltaPages < 0 -> {
                if (safeCurrent <= 0) maxOffset
                else (safeCurrent - safeSlots).coerceAtLeast(0)
            }
            else -> safeCurrent
        }
    }

    internal fun buildCategorySummaries(board: WidgetBoardSnapshot): List<WidgetCategorySummary> {
        val countsByLower = LinkedHashMap<String, Pair<String, Int>>()
        board.declaredCategories.forEach { raw ->
            val clean = raw.trim()
            if (clean.isNotEmpty()) {
                val key = clean.lowercase()
                if (!countsByLower.containsKey(key)) {
                    countsByLower[key] = clean to 0
                }
            }
        }
        board.items.forEach { item ->
            val clean = item.category.trim().ifBlank { "Supplies" }
            val key = clean.lowercase()
            val prev = countsByLower[key]
            countsByLower[key] = (prev?.first ?: clean) to ((prev?.second ?: 0) + 1)
        }
        return countsByLower.values
            .map { WidgetCategorySummary(name = it.first, count = it.second) }
            .sortedWith { a, b ->
                val aHas = if (a.count > 0) 0 else 1
                val bHas = if (b.count > 0) 0 else 1
                if (aHas != bHas) aHas.compareTo(bHas)
                else CategorySortHelper.compareNaturally(a.name, b.name)
            }
    }

    internal fun buildWidgetRows(
        board: WidgetBoardSnapshot,
        selectedCategory: String
    ): List<WidgetListRow> {
        val rows = mutableListOf<WidgetListRow>()
        val isAll = selectedCategory.isBlank() || selectedCategory == WIDGET_ALL_CATEGORIES
        val comparator = Comparator<WidgetItemSnapshot> { a, b ->
            val cmp = CategorySortHelper.compareNaturally(a.title, b.title)
            if (cmp != 0) cmp else b.createdAt.compareTo(a.createdAt)
        }

        if (isAll) {
            val grouped = board.items.groupBy { it.category.trim().ifBlank { "Supplies" } }
            val orderedCategories = grouped.keys.sortedWith { a, b ->
                CategorySortHelper.compareNaturally(a, b)
            }
            orderedCategories.forEach { cat ->
                val catItems = grouped[cat].orEmpty().sortedWith(comparator)
                if (catItems.isNotEmpty()) {
                    rows.add(WidgetListRow.CategoryHeader(category = cat, count = catItems.size))
                    catItems.chunked(2).forEach { pair ->
                        rows.add(WidgetListRow.PhotoPair(left = pair[0], right = pair.getOrNull(1)))
                    }
                }
            }
        } else {
            val filtered = board.items
                .filter { it.category.trim().equals(selectedCategory.trim(), ignoreCase = true) }
                .sortedWith(comparator)
            filtered.chunked(2).forEach { pair ->
                rows.add(WidgetListRow.PhotoPair(left = pair[0], right = pair.getOrNull(1)))
            }
        }
        return rows
    }

    internal fun buildItemBadge(item: SharedChecklistItem): String {
        val pcs = item.piecesLeft.trim()
        if (pcs.isNotEmpty()) return "$pcs pcs"
        val price = item.price.trim()
        if (price.isNotEmpty()) return if (price.startsWith("₹")) price else "₹$price"
        val extraCount = item.allImagesBase64().size
        return if (extraCount > 1) "+${extraCount - 1}" else ""
    }

    // Per-widget instance configuration
    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getWidgetConfig(context: Context, appWidgetId: Int): WidgetInstanceConfig {
        val sp = prefs(context)
        val boardCode = sp.getString("board_$appWidgetId", "").orEmpty().trim().uppercase()
        val category = sp.getString("cat_$appWidgetId", WIDGET_ALL_CATEGORIES)
            ?.ifBlank { WIDGET_ALL_CATEGORIES }
            ?: WIDGET_ALL_CATEGORIES
        return WidgetInstanceConfig(boardCode = boardCode, selectedCategory = category)
    }

    fun saveWidgetConfig(context: Context, appWidgetId: Int, boardCode: String, category: String) {
        prefs(context).edit()
            .putString("board_$appWidgetId", boardCode.trim().uppercase())
            .putString("cat_$appWidgetId", category.ifBlank { WIDGET_ALL_CATEGORIES })
            .apply()
    }

    fun getNoteIndex(context: Context, appWidgetId: Int): Int {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return 0
        return prefs(context).getInt("note_idx_$appWidgetId", 0).coerceAtLeast(0)
    }

    fun saveNoteIndex(context: Context, appWidgetId: Int, index: Int) {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        prefs(context).edit()
            .putInt("note_idx_$appWidgetId", index.coerceAtLeast(0))
            .apply()
    }

    fun deleteWidgetConfig(context: Context, appWidgetId: Int) {
        prefs(context).edit()
            .remove("board_$appWidgetId")
            .remove("cat_$appWidgetId")
            .remove("note_idx_$appWidgetId")
            .apply()
    }

    private fun cacheDir(context: Context): File =
        File(context.applicationContext.filesDir, CACHE_DIR_NAME).apply { mkdirs() }

    private fun thumbsDir(context: Context, shareCode: String): File =
        File(File(cacheDir(context), THUMBS_DIR_NAME), shareCode.trim().uppercase()).apply { mkdirs() }

    private fun snapshotFile(context: Context): File =
        File(cacheDir(context), SNAPSHOT_FILE_NAME)

    private fun notesFile(context: Context): File =
        File(cacheDir(context), NOTES_FILE_NAME)

    fun loadNotes(context: Context): List<WidgetNoteSnapshot> = synchronized(lock) {
        val file = notesFile(context)
        if (!file.exists()) return emptyList()
        return runCatching {
            val root = JSONObject(file.readText())
            val arr = root.optJSONArray("notes") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val title = obj.optString("title")
                    val body = obj.optString("body")
                    if (title.isBlank() && body.isBlank()) continue
                    add(
                        WidgetNoteSnapshot(
                            id = id,
                            title = title.ifBlank { "Shop Note" },
                            body = body,
                            isPinned = obj.optBoolean("isPinned", false),
                            isCompleted = obj.optBoolean("isCompleted", false),
                            updatedAt = obj.optLong("updatedAt", 0L)
                        )
                    )
                }
            }.let(::sortNotesForWidget)
        }.getOrDefault(emptyList())
    }

    private fun writeNotesLocked(context: Context, notes: List<WidgetNoteSnapshot>) {
        val sorted = sortNotesForWidget(notes).take(MAX_NOTES)
        val arr = JSONArray()
        sorted.forEach { note ->
            arr.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("title", note.title)
                    put("body", note.body)
                    put("isPinned", note.isPinned)
                    put("isCompleted", note.isCompleted)
                    put("updatedAt", note.updatedAt)
                }
            )
        }
        val root = JSONObject().apply {
            put("notes", arr)
            put("syncedAt", System.currentTimeMillis())
        }
        val tmp = File(cacheDir(context), "$NOTES_FILE_NAME.tmp")
        tmp.writeText(root.toString())
        tmp.renameTo(notesFile(context))
    }

    fun syncNotesToDisk(context: Context, tasks: List<HouseholdTask>) = synchronized(lock) {
        val notes = tasks
            .filter { !it.isDeleted }
            .map(::fromHouseholdTask)
        writeNotesLocked(context, notes)
    }

    suspend fun prependNoteLocallyAndNotify(
        context: Context,
        note: WidgetNoteSnapshot,
        triggerWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    ) = withContext(Dispatchers.IO) {
        val targetIndex = synchronized(lock) {
            val current = loadNotes(context).filterNot { it.id.isNotBlank() && it.id == note.id }
            val merged = sortNotesForWidget(listOf(note) + current)
            writeNotesLocked(context, merged)
            merged.indexOfFirst { it.id == note.id }.coerceAtLeast(0)
        }
        if (triggerWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            saveNoteIndex(context, triggerWidgetId, targetIndex)
        }
        LiveBoardWidgetProvider.refreshAllWidgetsFromCache(context)
    }

    fun loadSnapshots(context: Context): List<WidgetBoardSnapshot> = synchronized(lock) {
        val file = snapshotFile(context)
        if (!file.exists()) return emptyList()
        return runCatching {
            val root = JSONObject(file.readText())
            val arr = root.optJSONArray("boards") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val catsArr = obj.optJSONArray("categories") ?: JSONArray()
                    val cats = buildList {
                        for (c in 0 until catsArr.length()) {
                            catsArr.optString(c)?.takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                    val itemsArr = obj.optJSONArray("items") ?: JSONArray()
                    val items = buildList {
                        for (j in 0 until itemsArr.length()) {
                            val itemObj = itemsArr.optJSONObject(j) ?: continue
                            add(
                                WidgetItemSnapshot(
                                    id = itemObj.optString("id"),
                                    title = itemObj.optString("title"),
                                    category = itemObj.optString("category", "Supplies"),
                                    badge = itemObj.optString("badge"),
                                    createdAt = itemObj.optLong("createdAt", 0L),
                                    thumbFileName = itemObj.optString("thumb")
                                )
                            )
                        }
                    }
                    add(
                        WidgetBoardSnapshot(
                            shareCode = obj.optString("shareCode"),
                            title = obj.optString("title").ifBlank { "Live Board" },
                            hideItemName = obj.optBoolean("hideItemName", true),
                            declaredCategories = cats,
                            items = items,
                            updatedAt = obj.optLong("updatedAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun resolveBoardForWidget(
        boards: List<WidgetBoardSnapshot>,
        preferredBoardCode: String
    ): WidgetBoardSnapshot? {
        if (boards.isEmpty()) return null
        if (preferredBoardCode.isNotBlank()) {
            boards.firstOrNull { it.shareCode.equals(preferredBoardCode, ignoreCase = true) }?.let { return it }
        }
        return boards.firstOrNull { it.items.isNotEmpty() } ?: boards.first()
    }

    fun decodeWidgetThumbnail(context: Context, shareCode: String, thumbFileName: String): Bitmap? {
        if (shareCode.isBlank() || thumbFileName.isBlank()) return null
        val file = File(thumbsDir(context, shareCode), thumbFileName)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sampleSize = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / sampleSize > WIDGET_THUMB_MAX_DIM * 2) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    fun clearAll(context: Context) = synchronized(lock) {
        runCatching { cacheDir(context).deleteRecursively() }
    }

    fun saveSingleItemThumbnail(
        context: Context,
        shareCode: String,
        itemId: String,
        base64: String
    ): String {
        if (base64.isBlank()) return ""
        val cleanId = itemId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64)
        val fileName = "$cleanId.jpg"
        val dir = thumbsDir(context, shareCode)
        val outFile = File(dir, fileName)
        if (outFile.exists() && outFile.length() > 100L) {
            return fileName
        }
        val decoded = if (com.example.data.remote.ImageKitService.isImageUrl(base64)) {
            kotlinx.coroutines.runBlocking {
                com.example.data.remote.ImageKitService.downloadBitmapCached(
                    context = context.applicationContext,
                    rawUrl = base64,
                    maxDimension = WIDGET_THUMB_MAX_DIM,
                    preferRgb565 = true
                )
            }
        } else {
            ImageUtils.decodeThumbnailFromBase64(base64, maxDimension = WIDGET_THUMB_MAX_DIM)
        } ?: return ""
        return runCatching {
            FileOutputStream(outFile).use { fos ->
                decoded.compress(Bitmap.CompressFormat.JPEG, 72, fos)
            }
            fileName
        }.getOrDefault("")
    }

    fun syncBoardsToDisk(
        context: Context,
        boards: List<SharedChecklist>,
        itemsByCode: Map<String, List<SharedChecklistItem>>
    ) = synchronized(lock) {
        val validBoards = boards
            .filter { it.shareCode.isNotBlank() }
            .distinctBy { it.shareCode.trim().uppercase() }
            .sortedWith { a, b ->
                val cmp = a.sortOrder.compareTo(b.sortOrder)
                if (cmp != 0) cmp else CategorySortHelper.compareNaturally(a.title, b.title)
            }

        val activeCodes = HashSet<String>()
        val boardsJson = JSONArray()
        validBoards.forEach { board ->
            val code = board.shareCode.trim().uppercase()
            activeCodes.add(code)
            val rawItems = itemsByCode[code]
                ?: itemsByCode.entries.firstOrNull { it.key.equals(code, ignoreCase = true) }?.value
                ?: emptyList()
            val photoItems = rawItems
                .filter { it.imageBase64.isNotBlank() || it.extraImagesBase64.any(String::isNotBlank) }
                .sortedByDescending { maxOf(it.updatedAt, it.createdAt) }
                .take(MAX_ITEMS_PER_BOARD)

            val keepThumbFiles = HashSet<String>()
            val itemsJson = JSONArray()
            photoItems.forEach { item ->
                val primaryB64 = item.allImagesBase64().firstOrNull().orEmpty()
                val thumbName = saveSingleItemThumbnail(context, code, item.id, primaryB64)
                if (thumbName.isNotBlank()) keepThumbFiles.add(thumbName)
                itemsJson.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("title", item.displayTitle(hideItemName = board.hideItemName))
                        put("category", item.category.trim().ifBlank { "Supplies" })
                        put("badge", buildItemBadge(item))
                        put("createdAt", item.createdAt)
                        put("thumb", thumbName)
                    }
                )
            }

            // Cleanup removed thumbnails for this board
            runCatching {
                thumbsDir(context, code).listFiles()?.forEach { file ->
                    if (file.name !in keepThumbFiles) file.delete()
                }
            }

            val catsJson = JSONArray()
            board.categories.forEach { cat ->
                if (cat.isNotBlank()) catsJson.put(cat.trim())
            }
            boardsJson.put(
                JSONObject().apply {
                    put("shareCode", code)
                    put("title", board.title.trim().ifBlank { code })
                    put("hideItemName", board.hideItemName)
                    put("categories", catsJson)
                    put("items", itemsJson)
                    put("updatedAt", board.updatedAt)
                }
            )
        }

        // Cleanup directories of removed boards
        runCatching {
            File(cacheDir(context), THUMBS_DIR_NAME).listFiles()?.forEach { dir ->
                if (dir.name !in activeCodes) dir.deleteRecursively()
            }
        }

        val root = JSONObject().apply {
            put("boards", boardsJson)
            put("syncedAt", System.currentTimeMillis())
        }
        val tmp = File(cacheDir(context), "$SNAPSHOT_FILE_NAME.tmp")
        tmp.writeText(root.toString())
        tmp.renameTo(snapshotFile(context))
    }

    suspend fun appendItemsLocallyAndNotify(
        context: Context,
        shareCode: String,
        newItems: List<SharedChecklistItem>
    ) = withContext(Dispatchers.IO) {
        val code = shareCode.trim().uppercase()
        synchronized(lock) {
            val current = loadSnapshots(context).toMutableList()
            val idx = current.indexOfFirst { it.shareCode.equals(code, ignoreCase = true) }
            if (idx >= 0) {
                val board = current[idx]
                val added = newItems.map { item ->
                    val primary = item.allImagesBase64().firstOrNull().orEmpty()
                    val thumb = saveSingleItemThumbnail(context, code, item.id, primary)
                    WidgetItemSnapshot(
                        id = item.id,
                        title = item.displayTitle(hideItemName = board.hideItemName),
                        category = item.category.trim().ifBlank { "Supplies" },
                        badge = buildItemBadge(item),
                        createdAt = item.createdAt,
                        thumbFileName = thumb
                    )
                }
                val mergedItems = (added + board.items).distinctBy { it.id }.take(MAX_ITEMS_PER_BOARD)
                val mergedCats = (board.declaredCategories + added.map { it.category })
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                current[idx] = board.copy(
                    declaredCategories = mergedCats,
                    items = mergedItems,
                    updatedAt = System.currentTimeMillis()
                )
                val boardsJson = JSONArray()
                current.forEach { b ->
                    val itemsArr = JSONArray()
                    b.items.forEach { it ->
                        itemsArr.put(
                            JSONObject().apply {
                                put("id", it.id)
                                put("title", it.title)
                                put("category", it.category)
                                put("badge", it.badge)
                                put("createdAt", it.createdAt)
                                put("thumb", it.thumbFileName)
                            }
                        )
                    }
                    val catsArr = JSONArray()
                    b.declaredCategories.forEach { catsArr.put(it) }
                    boardsJson.put(
                        JSONObject().apply {
                            put("shareCode", b.shareCode)
                            put("title", b.title)
                            put("hideItemName", b.hideItemName)
                            put("categories", catsArr)
                            put("items", itemsArr)
                            put("updatedAt", b.updatedAt)
                        }
                    )
                }
                val root = JSONObject().apply {
                    put("boards", boardsJson)
                    put("syncedAt", System.currentTimeMillis())
                }
                val tmp = File(cacheDir(context), "$SNAPSHOT_FILE_NAME.tmp")
                tmp.writeText(root.toString())
                tmp.renameTo(snapshotFile(context))
            }
        }
        LiveBoardWidgetProvider.refreshAllWidgetsFromCache(context)
    }

    suspend fun refreshFromFirestore(context: Context, forceServer: Boolean = false) =
        withContext(Dispatchers.IO) {
            val user = FirebaseAuth.getInstance().currentUser ?: return@withContext
            val repo = TaskRepository.create(context.applicationContext)
            repo.fetchTasksOnce(forceServer = forceServer).getOrNull()?.let { tasks ->
                syncNotesToDisk(context.applicationContext, tasks)
            }
            val boards = repo.fetchMySharedChecklistsOnce(user.uid, forceServer = forceServer)
                .getOrNull() ?: return@withContext
            val itemsMap = repo.fetchAllSharedBoardItems(boards, forceServer = forceServer)
                .getOrDefault(emptyMap())
            syncBoardsToDisk(context.applicationContext, boards, itemsMap)
        }
}
