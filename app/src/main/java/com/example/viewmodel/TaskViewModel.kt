package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AreaPhoto
import com.example.data.model.BillArticlePhoto
import com.example.data.model.BillCategory
import com.example.data.model.CategorySortHelper
import com.example.data.model.ChecklistCategory
import com.example.data.model.ChecklistItem
import com.example.data.model.ChecklistItemSortOption
import com.example.data.model.ChecklistSortOption
import com.example.data.model.DEFAULT_BILL_CATEGORIES
import com.example.data.model.DEFAULT_SHARED_BOARD_CATEGORIES
import com.example.data.model.DefaultSharedCategoryHelper
import com.example.data.model.GalleryUploadRecord
import com.example.data.model.HouseArea
import com.example.data.model.HouseholdHabit
import com.example.data.model.HouseholdTask
import com.example.data.model.InventorySheetRow
import com.example.data.model.InventorySource
import com.example.data.model.PiecesLeftEntry
import com.example.data.model.SharedBillBundle
import com.example.data.model.SharedBillLink
import com.example.data.model.SharedChecklist
import com.example.data.model.SharedChecklistItem
import com.example.data.model.ShopBill
import com.example.data.model.TaskPriority
import com.example.data.model.computeProfitPercentage
import com.example.data.model.currentStockDateString
import com.example.data.model.finalizePiecesLeftHistory
import com.example.data.model.latestPiecesSnapshot
import com.example.data.model.resolvePiecesLeftHistory
import com.example.data.preferences.SortPreferences
import com.example.data.preferences.SortPreferencesStore
import com.example.data.repository.FirestoreError
import com.example.data.repository.OperationType
import com.example.data.repository.TaskRepository
import com.example.reminder.TaskReminderManager
import com.example.sync.AlbumAutoSyncManager
import com.example.sync.AlbumSyncRule
import com.example.ui.checklist.DraftMultiPhoto
import com.example.ui.components.ImageUtils
import com.example.ui.components.LibraryPhotoEntry
import com.example.ui.components.LibrarySortOrder
import com.example.ui.components.PhotoPickerSortOrder
import com.example.ui.components.UploadedPhotoLibrary
import com.example.ui.components.parseCommaSeparatedTokens
import com.example.ui.components.replaceCommaToken
import com.example.widget.LiveBoardWidgetProvider
import com.example.widget.LiveBoardWidgetStore
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class ShopKeepUiState(
    val isLoading: Boolean = false,
    val tasks: List<HouseholdTask> = emptyList(),
    val areas: List<HouseArea> = emptyList(),
    val habits: List<HouseholdHabit> = emptyList(),
    val photos: List<AreaPhoto> = emptyList(),
    val checklistItems: List<ChecklistItem> = emptyList(),
    val customCategories: List<ChecklistCategory> = emptyList(),
    val checklistSortOption: ChecklistSortOption = ChecklistSortOption.ALPHABETICAL_ASC,
    val sharedChecklistSortOption: ChecklistSortOption = ChecklistSortOption.ALPHABETICAL_ASC,
    val checklistItemSortOption: ChecklistItemSortOption = ChecklistItemSortOption.NAME_ASC,
    val sharedItemSortOption: ChecklistItemSortOption = ChecklistItemSortOption.NAME_ASC,
    val sharedChecklists: List<SharedChecklist> = emptyList(),
    val activeSharedCode: String? = null,
    val activeSharedBoard: SharedChecklist? = null,
    val activeSharedItems: List<SharedChecklistItem> = emptyList(),
    val sharedBoardItemsCache: Map<String, List<SharedChecklistItem>> = emptyMap(),
    val isLoadingLibrary: Boolean = false,
    val bills: List<ShopBill> = emptyList(),
    val billArticlesByBillId: Map<String, List<BillArticlePhoto>> = emptyMap(),
    val customBillCategories: List<BillCategory> = emptyList(),
    val billCategorySortOption: ChecklistSortOption = ChecklistSortOption.ALPHABETICAL_ASC,
    val photoCategorySortOption: ChecklistSortOption = ChecklistSortOption.ALPHABETICAL_ASC,
    val librarySortOrder: LibrarySortOrder = LibrarySortOrder.NAME_ASC,
    val photoPickerSortOrder: PhotoPickerSortOrder = PhotoPickerSortOrder.NAME_ASC,
    val customPartyNames: List<String> = emptyList(),
    val customTags: List<String> = emptyList(),
    val customPhotoCategories: List<String> = emptyList(),
    val hiddenPhotoCategories: List<String> = emptyList(),
    val sharedBoardSortOption: ChecklistSortOption = ChecklistSortOption.ALPHABETICAL_ASC,
    val billArticleSortOption: ChecklistItemSortOption = ChecklistItemSortOption.NAME_ASC,
    val inventoryLowStockThreshold: Int = 3,
    val defaultSharedCategories: List<String> = DEFAULT_SHARED_BOARD_CATEGORIES,
    val isLoadingBills: Boolean = false,
    val mySharedBillLinks: List<SharedBillLink> = emptyList(),
    val sharedWithMeBillLinks: List<SharedBillLink> = emptyList(),
    val activeSharedBillBundle: SharedBillBundle? = null,
    val isLoadingSharedBills: Boolean = false,
    val albumSyncRules: List<AlbumSyncRule> = emptyList(),
    val isSyncingAlbums: Boolean = false,
    val isRefreshingCloud: Boolean = false,
    val photoMigration: com.example.ui.components.PhotoMigrationUiState = com.example.ui.components.PhotoMigrationUiState(),
    val albumSyncError: String? = null,
    val pendingDeepLinkShareCode: String? = null,
    val pendingDeepLinkShareItemId: String? = null,
    val pendingDeepLinkBillShareCode: String? = null,
    val navigateToSharedTabEvent: Int = 0,
    val navigateToBillsTabEvent: Int = 0,
    val errorMessage: String? = null,
    val statusBanner: String? = null
)

private enum class SortFieldKey {
    CHECKLIST_CATEGORY,
    SHARED_CATEGORY,
    CHECKLIST_ITEM,
    SHARED_ITEM,
    BILL_CATEGORY,
    PHOTO_CATEGORY,
    LIBRARY_SORT,
    PICKER_SORT,
    CUSTOM_PARTIES,
    CUSTOM_TAGS,
    CUSTOM_PHOTO_CATEGORIES,
    HIDDEN_PHOTO_CATEGORIES,
    SHARED_BOARD,
    BILL_ARTICLE,
    INVENTORY_LOW_STOCK_THRESHOLD,
    DEFAULT_SHARED_CATEGORIES
}

class TaskViewModel(
    private val repository: TaskRepository,
    private val appContext: Context
) : ViewModel() {

    private val sortPreferencesStore = SortPreferencesStore(appContext.applicationContext)
    private var persistedSortPrefs = SortPreferences()
    private val touchedSortFields = mutableSetOf<SortFieldKey>()

    private val _uiState = MutableStateFlow(ShopKeepUiState())
    val uiState: StateFlow<ShopKeepUiState> = _uiState.asStateFlow()

    private var syncJobs: List<Job> = emptyList()
    private var sharedBoardJob: Job? = null
    private var sharedItemsJob: Job? = null
    private var widgetSyncJob: Job? = null
    private var widgetNotesSyncJob: Job? = null
    private var billArticlesJob: Job? = null
    private val activeBillArticleWriteIds = mutableSetOf<String>()
    private var currentAlbumSyncReportErrors: Boolean = false
    private var pendingAlbumSyncFollowUp: Boolean = false
    private var pendingAlbumSyncTreeUri: String? = null
    private var lastQuotaErrorBannerAtMs: Long = 0L
    private var lastSilentAutoSyncStartedAtMs: Long = 0L

    init {
        viewModelScope.launch {
            sortPreferencesStore.sortPreferencesFlow.collect { loaded ->
                val merged = SortPreferences(
                    checklistSortOption = if (SortFieldKey.CHECKLIST_CATEGORY in touchedSortFields) {
                        persistedSortPrefs.checklistSortOption
                    } else {
                        loaded.checklistSortOption
                    },
                    sharedChecklistSortOption = if (SortFieldKey.SHARED_CATEGORY in touchedSortFields) {
                        persistedSortPrefs.sharedChecklistSortOption
                    } else {
                        loaded.sharedChecklistSortOption
                    },
                    checklistItemSortOption = if (SortFieldKey.CHECKLIST_ITEM in touchedSortFields) {
                        persistedSortPrefs.checklistItemSortOption
                    } else {
                        loaded.checklistItemSortOption
                    },
                    sharedItemSortOption = if (SortFieldKey.SHARED_ITEM in touchedSortFields) {
                        persistedSortPrefs.sharedItemSortOption
                    } else {
                        loaded.sharedItemSortOption
                    },
                    billCategorySortOption = if (SortFieldKey.BILL_CATEGORY in touchedSortFields) {
                        persistedSortPrefs.billCategorySortOption
                    } else {
                        loaded.billCategorySortOption
                    },
                    photoCategorySortOption = if (SortFieldKey.PHOTO_CATEGORY in touchedSortFields) {
                        persistedSortPrefs.photoCategorySortOption
                    } else {
                        loaded.photoCategorySortOption
                    },
                    librarySortOrder = if (SortFieldKey.LIBRARY_SORT in touchedSortFields) {
                        persistedSortPrefs.librarySortOrder
                    } else {
                        loaded.librarySortOrder
                    },
                    photoPickerSortOrder = if (SortFieldKey.PICKER_SORT in touchedSortFields) {
                        persistedSortPrefs.photoPickerSortOrder
                    } else {
                        loaded.photoPickerSortOrder
                    },
                    customParties = if (SortFieldKey.CUSTOM_PARTIES in touchedSortFields) {
                        persistedSortPrefs.customParties
                    } else {
                        loaded.customParties
                    },
                    customTags = if (SortFieldKey.CUSTOM_TAGS in touchedSortFields) {
                        persistedSortPrefs.customTags
                    } else {
                        loaded.customTags
                    },
                    customPhotoCategories = if (SortFieldKey.CUSTOM_PHOTO_CATEGORIES in touchedSortFields) {
                        persistedSortPrefs.customPhotoCategories
                    } else {
                        loaded.customPhotoCategories
                    },
                    hiddenPhotoCategories = if (SortFieldKey.HIDDEN_PHOTO_CATEGORIES in touchedSortFields) {
                        persistedSortPrefs.hiddenPhotoCategories
                    } else {
                        loaded.hiddenPhotoCategories
                    },
                    sharedBoardSortOption = if (SortFieldKey.SHARED_BOARD in touchedSortFields) {
                        persistedSortPrefs.sharedBoardSortOption
                    } else {
                        loaded.sharedBoardSortOption
                    },
                    billArticleSortOption = if (SortFieldKey.BILL_ARTICLE in touchedSortFields) {
                        persistedSortPrefs.billArticleSortOption
                    } else {
                        loaded.billArticleSortOption
                    },
                    inventoryLowStockThreshold = if (SortFieldKey.INVENTORY_LOW_STOCK_THRESHOLD in touchedSortFields) {
                        persistedSortPrefs.inventoryLowStockThreshold
                    } else {
                        loaded.inventoryLowStockThreshold
                    },
                    defaultSharedCategories = if (SortFieldKey.DEFAULT_SHARED_CATEGORIES in touchedSortFields) {
                        persistedSortPrefs.defaultSharedCategories
                    } else {
                        loaded.defaultSharedCategories
                    },
                    hasCustomDefaultSharedCategories = if (SortFieldKey.DEFAULT_SHARED_CATEGORIES in touchedSortFields) {
                        persistedSortPrefs.hasCustomDefaultSharedCategories
                    } else {
                        loaded.hasCustomDefaultSharedCategories
                    }
                )
                persistedSortPrefs = merged
                _uiState.update { state -> applySortPrefsToState(state, merged) }
            }
        }
    }

    private fun applySortPrefsToState(state: ShopKeepUiState, prefs: SortPreferences): ShopKeepUiState =
        state.copy(
            checklistSortOption = prefs.checklistSortOption,
            sharedChecklistSortOption = prefs.sharedChecklistSortOption,
            checklistItemSortOption = prefs.checklistItemSortOption,
            sharedItemSortOption = prefs.sharedItemSortOption,
            billCategorySortOption = prefs.billCategorySortOption,
            photoCategorySortOption = prefs.photoCategorySortOption,
            librarySortOrder = prefs.librarySortOrder,
            photoPickerSortOrder = prefs.photoPickerSortOrder,
            customPartyNames = prefs.customParties,
            customTags = prefs.customTags,
            customPhotoCategories = prefs.customPhotoCategories,
            hiddenPhotoCategories = prefs.hiddenPhotoCategories,
            sharedBoardSortOption = prefs.sharedBoardSortOption,
            billArticleSortOption = prefs.billArticleSortOption,
            inventoryLowStockThreshold = prefs.inventoryLowStockThreshold,
            defaultSharedCategories = prefs.defaultSharedCategories
        )

    private fun updateSortPreference(
        key: SortFieldKey,
        transform: (SortPreferences) -> SortPreferences
    ) {
        touchedSortFields.add(key)
        persistedSortPrefs = transform(persistedSortPrefs)
        _uiState.update { state -> applySortPrefsToState(state, persistedSortPrefs) }
        viewModelScope.launch {
            sortPreferencesStore.update(transform)
        }
    }

    val defaultChecklistCategories = listOf(
        "Beverages",
        "Cleaning Supplies",
        "Counter & Packaging",
        "Dairy & Cold",
        "Dry Goods & Snacks",
        "General Stock"
    )

    val defaultPhotoCategories = listOf(
        "Counter & POS",
        "Display Shelves",
        "Invoices & Bills",
        "Stockroom",
        "Supplier Deliveries"
    )

    val defaultBillCategories = DEFAULT_BILL_CATEGORIES

    fun startSyncForCurrentUser() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        stopSync()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            repository.syncUserProfile()
        }

        val jobs = listOf(
            viewModelScope.launch {
                repository.observeTasks()
                    .catch { handleFlowError(it, "users/$uid/tasks", "Shop Notes") }
                    .collect { tasks ->
                        _uiState.update { it.copy(tasks = tasks, isLoading = false) }
                        scheduleWidgetNotesSync()
                    }
            },
            viewModelScope.launch {
                repository.observeAreas()
                    .catch { handleFlowError(it, "users/$uid/areas", "Shop Zones") }
                    .collect { areas ->
                        _uiState.update { it.copy(areas = areas) }
                    }
            },
            viewModelScope.launch {
                repository.observePhotos()
                    .catch { handleFlowError(it, "users/$uid/photos", "Shop Photos") }
                    .collect { photos ->
                        _uiState.update { it.copy(photos = photos) }
                    }
            },
            viewModelScope.launch {
                repository.observeChecklistItems()
                    .catch { handleFlowError(it, "users/$uid/checklist_items", "Stock Checklist") }
                    .collect { items ->
                        _uiState.update { it.copy(checklistItems = items) }
                    }
            },
            viewModelScope.launch {
                repository.observeChecklistCategories()
                    .catch { handleFlowError(it, "users/$uid/checklist_categories", "Checklist Categories") }
                    .collect { cats ->
                        _uiState.update { it.copy(customCategories = cats) }
                    }
            },
            viewModelScope.launch {
                repository.observeMySharedChecklists()
                    .catch { handleFlowError(it, "shared_checklists", "Shared Boards") }
                    .collect { boards ->
                        val activeCode = _uiState.value.activeSharedCode
                        val activeStillExists = activeCode != null &&
                            boards.any { it.shareCode.equals(activeCode, ignoreCase = true) }
                        val orderedBoards = sortedSharedBoards(boards, _uiState.value.sharedBoardSortOption)
                        _uiState.update { it.copy(sharedChecklists = boards) }
                        if (!activeStillExists && orderedBoards.isNotEmpty()) {
                            selectSharedChecklist(orderedBoards.first().shareCode)
                        } else if (!activeStillExists && boards.isEmpty()) {
                            selectSharedChecklist(null)
                        }
                        viewModelScope.launch {
                            repository.syncPublicBoardsDirectory(boards)
                        }
                        scheduleWidgetSnapshotSync()
                    }
            },
            viewModelScope.launch {
                repository.observeBills()
                    .catch { handleFlowError(it, "users/$uid/bills", "Bills") }
                    .collect { bills ->
                        _uiState.update { it.copy(bills = bills) }
                    }
            },
            viewModelScope.launch {
                repository.observeBillCategories()
                    .catch { handleFlowError(it, "users/$uid/bill_categories", "Bill Categories") }
                    .collect { cats ->
                        _uiState.update { it.copy(customBillCategories = cats) }
                    }
            },
            viewModelScope.launch {
                repository.observeMySharedBillLinks()
                    .catch { handleFlowError(it, "shared_bills", "Shared Bills") }
                    .collect { links ->
                        _uiState.update { it.copy(mySharedBillLinks = links) }
                    }
            },
            viewModelScope.launch {
                repository.observeSharedWithMeBillLinks()
                    .catch { /* Non-fatal if user email claim absent */ }
                    .collect { incoming ->
                        _uiState.update { it.copy(sharedWithMeBillLinks = incoming) }
                    }
            }
        )
        syncJobs = jobs

        _uiState.value.pendingDeepLinkShareCode?.let { pendingCode ->
            _uiState.update { it.copy(pendingDeepLinkShareCode = null) }
            joinSharedChecklist(pendingCode)
        }
        _uiState.value.pendingDeepLinkBillShareCode?.let { pendingBillCode ->
            _uiState.update { it.copy(pendingDeepLinkBillShareCode = null) }
            openSharedBillLink(pendingBillCode)
        }
        val savedRules = AlbumAutoSyncManager.getRules(appContext, uid)
        val savedSyncError = AlbumAutoSyncManager.getLastSyncError(appContext, uid)
        _uiState.update {
            it.copy(
                albumSyncRules = savedRules,
                albumSyncError = savedSyncError
            )
        }
        AlbumAutoSyncManager.updateWorkSchedule(appContext, savedRules)
        if (savedRules.any { it.autoSyncEnabled }) {
            runAlbumAutoSync(silent = true)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopSync()
    }

    fun stopSync() {
        syncJobs.forEach { it.cancel() }
        syncJobs = emptyList()
        sharedBoardJob?.cancel()
        sharedItemsJob?.cancel()
        widgetSyncJob?.cancel()
        widgetSyncJob = null
        widgetNotesSyncJob?.cancel()
        widgetNotesSyncJob = null
        billArticlesJob?.cancel()
        billArticlesJob = null
        activeBillArticleWriteIds.clear()
        currentAlbumSyncReportErrors = false
        pendingAlbumSyncFollowUp = false
        pendingAlbumSyncTreeUri = null
        _uiState.value = applySortPrefsToState(ShopKeepUiState(), persistedSortPrefs)
    }

    private fun scheduleWidgetSnapshotSync() {
        widgetSyncJob?.cancel()
        widgetSyncJob = viewModelScope.launch(Dispatchers.IO) {
            delay(600)
            val state = _uiState.value
            val boards = state.sharedChecklists
            val itemsMap = state.sharedBoardItemsCache.toMutableMap()
            val activeCode = state.activeSharedCode?.trim()?.uppercase()
            if (!activeCode.isNullOrBlank()) {
                itemsMap[activeCode] = state.activeSharedItems
            }
            runCatching {
                LiveBoardWidgetStore.syncBoardsToDisk(appContext, boards, itemsMap)
                LiveBoardWidgetProvider.refreshAllWidgetsFromCache(appContext)
            }
        }
    }

    private fun scheduleWidgetNotesSync() {
        widgetNotesSyncJob?.cancel()
        widgetNotesSyncJob = viewModelScope.launch(Dispatchers.IO) {
            delay(450)
            val tasks = _uiState.value.tasks
            runCatching {
                LiveBoardWidgetStore.syncNotesToDisk(appContext, tasks)
                LiveBoardWidgetProvider.refreshAllWidgetsFromCache(appContext)
            }
        }
    }

    fun setPendingDeepLinkCode(rawCodeOrUrl: String?, itemId: String? = null) {
        if (rawCodeOrUrl.isNullOrBlank()) return
        val extracted = repository.extractShareCode(rawCodeOrUrl)
        if (extracted.isBlank()) return
        val cleanItemId = itemId?.trim()?.takeIf { it.isNotEmpty() }
        if (FirebaseAuth.getInstance().currentUser != null) {
            if (cleanItemId != null) {
                _uiState.update { it.copy(pendingDeepLinkShareItemId = cleanItemId) }
            }
            joinSharedChecklist(extracted)
        } else {
            _uiState.update {
                it.copy(
                    pendingDeepLinkShareCode = extracted,
                    pendingDeepLinkShareItemId = cleanItemId
                )
            }
        }
    }

    fun consumePendingDeepLinkItemId() {
        _uiState.update { it.copy(pendingDeepLinkShareItemId = null) }
    }

    fun setPendingDeepLinkBillCode(rawCodeOrUrl: String?) {
        if (rawCodeOrUrl.isNullOrBlank()) return
        val extracted = repository.extractBillShareCode(rawCodeOrUrl)
        if (extracted.isBlank()) return
        if (FirebaseAuth.getInstance().currentUser != null) {
            openSharedBillLink(extracted)
        } else {
            _uiState.update { it.copy(pendingDeepLinkBillShareCode = extracted) }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusBanner = null) }
    }

    fun consumeSharedTabNavigation() {
        _uiState.update { it.copy(navigateToSharedTabEvent = 0) }
    }

    fun consumeBillsTabNavigation() {
        _uiState.update { it.copy(navigateToBillsTabEvent = 0) }
    }

    private fun reportActionError(
        throwable: Throwable,
        pathHint: String,
        operationType: OperationType = OperationType.WRITE
    ) {
        if (FirebaseAuth.getInstance().currentUser == null) return
        val err = FirestoreError.fromThrowable(throwable, operationType, pathHint)
        _uiState.update { it.copy(errorMessage = err.message) }
    }

    private fun handleFlowError(
        throwable: Throwable,
        pathHint: String? = null,
        @Suppress("UNUSED_PARAMETER") label: String? = null
    ) {
        if (FirebaseAuth.getInstance().currentUser == null) {
            _uiState.update { it.copy(isLoading = false) }
            return
        }
        val err = FirestoreError.fromThrowable(throwable, OperationType.LIST, pathHint)
        if (err is FirestoreError.QuotaExceeded) {
            val now = System.currentTimeMillis()
            if (now - lastQuotaErrorBannerAtMs < 30_000L) {
                _uiState.update { it.copy(isLoading = false) }
                return
            }
            lastQuotaErrorBannerAtMs = now
        }
        _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
    }

    // --- TASKS ---
    fun saveTask(
        id: String = "",
        title: String,
        description: String,
        category: String,
        areaId: String,
        priority: TaskPriority,
        dueDateMillis: Long?,
        reminderTimeMillis: Long?,
        repeatRule: String = "NONE",
        mediaUris: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            val existing = _uiState.value.tasks.firstOrNull { it.id == id }
            val task = (existing ?: HouseholdTask()).copy(
                id = id,
                title = title,
                description = description,
                category = category,
                areaId = areaId,
                priority = priority.name,
                dueDateMillis = dueDateMillis,
                reminderTimeMillis = reminderTimeMillis,
                repeatRule = repeatRule,
                mediaUris = mediaUris
            )
            repository.upsertTask(task)
                .onSuccess { savedId ->
                    if (reminderTimeMillis != null && !task.isCompleted) {
                        TaskReminderManager.scheduleReminder(
                            context = appContext,
                            taskId = savedId,
                            title = title,
                            description = description,
                            triggerAtMillis = reminderTimeMillis
                        )
                    } else {
                        TaskReminderManager.cancelReminder(appContext, savedId)
                    }
                    _uiState.update { it.copy(statusBanner = "Shop task saved") }
                }
                .onFailure { t ->
                    reportActionError(t, "users/self/tasks")
                }
        }
    }

    fun saveNote(
        id: String = "",
        title: String,
        body: String,
        isPinned: Boolean = false
    ) {
        val cleanBody = body.trim()
        val cleanTitle = title.trim().ifBlank {
            cleanBody.lineSequence().firstOrNull()?.trim()?.take(60)?.ifBlank { "Shop Note" } ?: "Shop Note"
        }
        if (cleanBody.isBlank() && title.trim().isBlank()) return
        viewModelScope.launch {
            val existing = _uiState.value.tasks.firstOrNull { it.id == id }
            val note = (existing ?: HouseholdTask()).copy(
                id = id,
                title = cleanTitle.take(200),
                description = cleanBody,
                category = if (existing != null && existing.category.isNotBlank()) existing.category else "Note",
                priority = if (isPinned) {
                    TaskPriority.URGENT_IMPORTANT.name
                } else {
                    TaskPriority.NOT_URGENT_IMPORTANT.name
                }
            )
            repository.upsertTask(note)
                .onSuccess {
                    _uiState.update { it.copy(statusBanner = "Note saved") }
                }
                .onFailure { t ->
                    reportActionError(t, "users/self/tasks")
                }
        }
    }

    fun toggleNotePin(note: HouseholdTask) {
        val nextPriority = if (note.priorityEnum() == TaskPriority.URGENT_IMPORTANT) {
            TaskPriority.NOT_URGENT_IMPORTANT.name
        } else {
            TaskPriority.URGENT_IMPORTANT.name
        }
        viewModelScope.launch {
            repository.upsertTask(note.copy(priority = nextPriority))
                .onFailure { t ->
                    reportActionError(t, "users/self/tasks")
                }
        }
    }

    fun toggleTaskCompletion(task: HouseholdTask) {
        viewModelScope.launch {
            val updated = task.copy(isCompleted = !task.isCompleted)
            repository.upsertTask(updated).onSuccess {
                if (updated.isCompleted) {
                    TaskReminderManager.cancelReminder(appContext, task.id)
                }
            }.onFailure { t ->
                reportActionError(t, "users/self/tasks")
            }
        }
    }

    fun updateTaskPriority(task: HouseholdTask, priority: TaskPriority) {
        viewModelScope.launch {
            repository.upsertTask(task.copy(priority = priority.name))
                .onFailure { t ->
                    reportActionError(t, "users/self/tasks")
                }
        }
    }

    fun deleteTask(taskId: String, permanent: Boolean = false) {
        viewModelScope.launch {
            TaskReminderManager.cancelReminder(appContext, taskId)
            repository.deleteTask(taskId, permanent)
                .onFailure { t ->
                    reportActionError(t, "users/self/tasks")
                }
        }
    }

    fun restoreTask(taskId: String) {
        viewModelScope.launch {
            repository.restoreTask(taskId)
                .onSuccess { _uiState.update { it.copy(statusBanner = "Task restored") } }
                .onFailure { t ->
                    reportActionError(t, "users/self/tasks")
                }
        }
    }

    // --- ZONES / AREAS ---
    fun saveArea(id: String = "", name: String, description: String, iconName: String = "Storefront") {
        viewModelScope.launch {
            val existing = _uiState.value.areas.firstOrNull { it.id == id }
            val area = (existing ?: HouseArea()).copy(
                id = id,
                name = name,
                description = description,
                iconName = iconName
            )
            repository.upsertArea(area)
                .onSuccess { _uiState.update { it.copy(statusBanner = "Shop zone saved") } }
                .onFailure { t ->
                    reportActionError(t, "users/self/areas")
                }
        }
    }

    fun deleteArea(areaId: String) {
        viewModelScope.launch {
            repository.deleteArea(areaId)
                .onFailure { t ->
                    reportActionError(t, "users/self/areas")
                }
        }
    }

    // --- ROUTINES / HABITS ---
    fun saveHabit(id: String = "", title: String, frequency: String, category: String) {
        viewModelScope.launch {
            val existing = _uiState.value.habits.firstOrNull { it.id == id }
            val habit = (existing ?: HouseholdHabit()).copy(
                id = id,
                title = title,
                frequency = frequency,
                category = category
            )
            repository.upsertHabit(habit)
                .onSuccess { _uiState.update { it.copy(statusBanner = "Routine saved") } }
                .onFailure { t ->
                    reportActionError(t, "users/self/habits")
                }
        }
    }

    fun toggleHabitToday(habit: HouseholdHabit) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val updatedDates = if (today in habit.completedDates) {
            habit.completedDates - today
        } else {
            habit.completedDates + today
        }
        val newStreak = if (today in updatedDates) {
            maxOf(habit.streakCount + 1, updatedDates.size)
        } else {
            (habit.streakCount - 1).coerceAtLeast(0)
        }
        viewModelScope.launch {
            repository.upsertHabit(
                habit.copy(completedDates = updatedDates, streakCount = newStreak)
            ).onFailure { t ->
                reportActionError(t, "users/self/habits")
            }
        }
    }

    fun deleteHabit(habitId: String) {
        viewModelScope.launch {
            repository.deleteHabit(habitId)
                .onFailure { t ->
                    reportActionError(t, "users/self/habits")
                }
        }
    }

    // --- SHOP PHOTOS ---
    fun savePhoto(
        id: String = "",
        title: String,
        category: String,
        notes: String,
        imageUri: String,
        imageBase64: String,
        mediaType: String = "IMAGE",
        partyName: String = "",
        price: String = "",
        purchase: String = "",
        tags: String = "",
        piecesLeft: String = "",
        piecesLeftDate: String = "",
        piecesLeftHistory: List<PiecesLeftEntry>? = null,
        extraImagesBase64: List<String>? = null,
        sharedName: String? = null,
        sourceUri: String = "",
        sourceName: String = "",
        sourceFileHash: String = "",
        sourceSizeBytes: Long = 0L,
        sourceLastModified: Long = 0L
    ) {
        viewModelScope.launch {
            val existing = _uiState.value.photos.firstOrNull { it.id == id }
            val rawPhotos = listOf(imageBase64) + (extraImagesBase64 ?: existing?.extraImagesBase64.orEmpty())
            val fittedPhotos = withContext(Dispatchers.Default) {
                ImageUtils.fitPhotosForFirestoreBudget(rawPhotos)
            }
            val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(fittedPhotos)
            val resolvedSourceUri = sourceUri.trim()
                .ifBlank { existing?.sourceUri?.trim().orEmpty() }
                .ifBlank { imageUri.trim().takeIf { it.startsWith("content://") }.orEmpty() }
                .ifBlank { existing?.imageUri?.trim()?.takeIf { it.startsWith("content://") }.orEmpty() }
            val resolvedSourceName = sourceName.trim()
                .ifBlank { existing?.sourceName?.trim().orEmpty() }
            val resolvedSourceFileHash = sourceFileHash.trim()
                .ifBlank { existing?.sourceFileHash?.trim().orEmpty() }
            val resolvedSourceImageHash = existing?.sourceImageHash?.trim().orEmpty().ifBlank {
                if (primaryImg.isNotBlank()) ImageUtils.sha256Hex(primaryImg) else ""
            }
            val resolvedSourceSize = if (sourceSizeBytes > 0L) sourceSizeBytes else (existing?.sourceSizeBytes ?: 0L)
            val resolvedSourceModified = if (sourceLastModified > 0L) sourceLastModified else (existing?.sourceLastModified ?: 0L)
            val finalizedHistory = finalizePiecesLeftHistory(
                existingHistory = piecesLeftHistory ?: existing?.piecesLeftHistory.orEmpty(),
                legacyPiecesLeft = if (piecesLeftHistory == null) existing?.piecesLeft.orEmpty() else "",
                legacyPiecesLeftDate = if (piecesLeftHistory == null) existing?.piecesLeftDate.orEmpty() else "",
                currentPiecesLeft = piecesLeft,
                currentPiecesLeftDate = piecesLeftDate
            )
            val (snapPieces, snapDate) = latestPiecesSnapshot(finalizedHistory, piecesLeft, piecesLeftDate)
            val now = System.currentTimeMillis()
            val resolvedId = id.ifBlank { UUID.randomUUID().toString() }
            val photo = (existing ?: AreaPhoto()).copy(
                id = resolvedId,
                title = title.trim().ifBlank { "Shop Photo" }.take(200),
                sharedName = (sharedName ?: existing?.sharedName.orEmpty()).trim().take(200),
                partyName = partyName.trim(),
                price = price.trim(),
                purchase = purchase.trim(),
                category = category.trim().ifBlank { "Display Shelves" }.take(100),
                tags = tags.trim(),
                notes = notes.trim(),
                piecesLeft = snapPieces,
                piecesLeftDate = snapDate,
                piecesLeftHistory = finalizedHistory,
                imageUri = imageUri,
                imageBase64 = primaryImg,
                extraImagesBase64 = extraImgs,
                mediaType = mediaType,
                sourceUri = resolvedSourceUri,
                sourceName = resolvedSourceName,
                sourceFileHash = resolvedSourceFileHash,
                sourceImageHash = resolvedSourceImageHash,
                sourceSizeBytes = resolvedSourceSize,
                sourceLastModified = resolvedSourceModified,
                createdAt = if (existing == null || existing.createdAt <= 0L) now else existing.createdAt,
                updatedAt = maxOf(now, (existing?.updatedAt ?: 0L) + 1L)
            )
            val previousPhotos = _uiState.value.photos
            _uiState.update { state ->
                val updatedPhotos = if (state.photos.any { it.id == resolvedId }) {
                    state.photos.map { if (it.id == resolvedId) photo else it }
                } else {
                    listOf(photo) + state.photos
                }
                val banner = if (fittedPhotos.size > 1) {
                    "Saved entry with ${fittedPhotos.size} photos"
                } else {
                    "Photo saved"
                }
                state.copy(photos = updatedPhotos, statusBanner = banner)
            }
            repository.upsertPhoto(photo)
                .onSuccess { savedId ->
                    val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
                    val shouldWriteLedger = (existing == null || sourceUri.isNotBlank() || sourceFileHash.isNotBlank()) &&
                        (resolvedSourceUri.isNotBlank() || resolvedSourceFileHash.isNotBlank() || resolvedSourceImageHash.isNotBlank())
                    if (uid.isNotBlank() && shouldWriteLedger) {
                        val rec = GalleryUploadRecord(
                            photoId = savedId,
                            sourceUri = resolvedSourceUri,
                            sourceName = resolvedSourceName.ifBlank { photo.title },
                            fileHash = resolvedSourceFileHash,
                            imageHash = resolvedSourceImageHash,
                            sizeBytes = resolvedSourceSize,
                            lastModified = resolvedSourceModified,
                            uploadedAt = now,
                            updatedAt = now,
                            userId = uid
                        )
                        withContext(Dispatchers.IO) {
                            AlbumAutoSyncManager.recordUploadedGallerySources(appContext, uid, listOf(rec))
                            repository.upsertGalleryUploadRecord(rec)
                        }
                    }
                }
                .onFailure { t ->
                    _uiState.update { state ->
                        if (existing != null) {
                            state.copy(photos = state.photos.map { if (it.id == resolvedId) existing else it })
                        } else {
                            state.copy(photos = previousPhotos)
                        }
                    }
                    reportActionError(t, "users/self/photos/$resolvedId", OperationType.WRITE)
                }
        }
    }

    fun saveMultipleAreaPhotos(
        encodedPhotos: List<Pair<String, String>>,
        baseTitle: String,
        category: String,
        notes: String = "",
        photoTitles: List<String> = emptyList(),
        partyName: String = "",
        price: String = "",
        purchase: String = "",
        tags: String = "",
        piecesLeft: String = "",
        piecesLeftDate: String = "",
        piecesLeftHistory: List<PiecesLeftEntry>? = null,
        sharedName: String = "",
        saveAsSingleEntry: Boolean = false,
        sourceEntries: List<DraftMultiPhoto> = emptyList()
    ) {
        val validEntries = encodedPhotos.filter { it.second.isNotBlank() }
        if (validEntries.isEmpty()) return
        val cleanCategory = category.trim().ifBlank { "Display Shelves" }
        val cleanBaseTitle = baseTitle.trim()
        val cleanSharedName = sharedName.trim()
        val finalizedHistory = finalizePiecesLeftHistory(
            existingHistory = piecesLeftHistory.orEmpty(),
            legacyPiecesLeft = "",
            legacyPiecesLeftDate = "",
            currentPiecesLeft = piecesLeft,
            currentPiecesLeftDate = piecesLeftDate
        )
        val (snapPieces, snapDate) = latestPiecesSnapshot(finalizedHistory, piecesLeft, piecesLeftDate)
        viewModelScope.launch {
            val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
            val now = System.currentTimeMillis()
            if (saveAsSingleEntry || validEntries.size == 1) {
                val resolvedTitle = cleanBaseTitle.ifBlank {
                    photoTitles.firstOrNull { it.isNotBlank() }?.trim().orEmpty().ifBlank { "Shop Photo" }
                }
                val fitted = withContext(Dispatchers.Default) {
                    ImageUtils.fitPhotosForFirestoreBudget(validEntries.map { it.second })
                }
                val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(fitted)
                val primaryMeta = sourceEntries.firstOrNull()
                val primarySourceUri = primaryMeta?.sourceUri?.trim().orEmpty()
                val primaryFileHash = primaryMeta?.sourceFileHash?.trim().orEmpty()
                val primaryImgHash = if (primaryImg.isNotBlank()) ImageUtils.sha256Hex(primaryImg) else ""
                val newId = UUID.randomUUID().toString()
                val model = AreaPhoto(
                    id = newId,
                    title = resolvedTitle,
                    sharedName = cleanSharedName,
                    partyName = partyName.trim(),
                    price = price.trim(),
                    purchase = purchase.trim(),
                    category = cleanCategory,
                    tags = tags.trim(),
                    notes = notes.trim(),
                    piecesLeft = snapPieces,
                    piecesLeftDate = snapDate,
                    piecesLeftHistory = finalizedHistory,
                    imageUri = primarySourceUri.ifBlank { validEntries.firstOrNull()?.first.orEmpty() },
                    imageBase64 = primaryImg,
                    extraImagesBase64 = extraImgs,
                    sourceUri = primarySourceUri,
                    sourceName = primaryMeta?.displayName?.trim().orEmpty(),
                    sourceFileHash = primaryFileHash,
                    sourceImageHash = primaryImgHash,
                    sourceSizeBytes = primaryMeta?.sizeBytes ?: 0L,
                    sourceLastModified = primaryMeta?.lastModified ?: 0L
                )
                repository.addAreaPhotos(listOf(model))
                    .onSuccess {
                        if (uid.isNotBlank()) {
                            val ledgerEntries = sourceEntries.mapIndexedNotNull { idx, entry ->
                                val imgB64 = fitted.getOrNull(idx) ?: entry.base64
                                val iHash = if (imgB64.isNotBlank()) ImageUtils.sha256Hex(imgB64) else ""
                                if (entry.sourceUri.isBlank() && entry.sourceFileHash.isBlank() && iHash.isBlank()) {
                                    null
                                } else {
                                    GalleryUploadRecord(
                                        photoId = newId,
                                        sourceUri = entry.sourceUri.trim(),
                                        sourceName = entry.displayName.trim(),
                                        fileHash = entry.sourceFileHash.trim(),
                                        imageHash = iHash,
                                        sizeBytes = entry.sizeBytes,
                                        lastModified = entry.lastModified,
                                        uploadedAt = now,
                                        updatedAt = now,
                                        userId = uid
                                    )
                                }
                            }
                            if (ledgerEntries.isNotEmpty()) {
                                withContext(Dispatchers.IO) {
                                    AlbumAutoSyncManager.recordUploadedGallerySources(appContext, uid, ledgerEntries)
                                    repository.upsertGalleryUploadRecordsBatch(ledgerEntries)
                                }
                            }
                        }
                        val msg = if (fitted.size > 1) {
                            "1 product with ${fitted.size} photos saved under \"$cleanCategory\""
                        } else {
                            "Photo saved under \"$cleanCategory\""
                        }
                        _uiState.update { it.copy(statusBanner = msg) }
                    }
                    .onFailure { t ->
                        reportActionError(t, "users/photos", OperationType.WRITE)
                    }
            } else {
                val models = withContext(Dispatchers.Default) {
                    validEntries.mapIndexed { idx, (uri, rawBase64) ->
                        val perPhotoName = photoTitles.getOrNull(idx)?.trim().orEmpty()
                        val resolvedTitle = when {
                            cleanBaseTitle.isNotBlank() -> "$cleanBaseTitle ${idx + 1}"
                            perPhotoName.isNotBlank() -> perPhotoName
                            else -> "Shop Photo ${idx + 1}"
                        }
                        val resolvedSharedName = if (cleanSharedName.isNotBlank()) {
                            "$cleanSharedName ${idx + 1}"
                        } else {
                            ""
                        }
                        val fittedSingle = ImageUtils.fitPhotosForFirestoreBudget(listOf(rawBase64))
                            .firstOrNull()
                            .orEmpty()
                            .ifBlank { rawBase64 }
                        val meta = sourceEntries.getOrNull(idx)
                        val srcUri = meta?.sourceUri?.trim().orEmpty()
                        val srcFileHash = meta?.sourceFileHash?.trim().orEmpty()
                        val srcImgHash = if (fittedSingle.isNotBlank()) ImageUtils.sha256Hex(fittedSingle) else ""
                        AreaPhoto(
                            id = UUID.randomUUID().toString(),
                            title = resolvedTitle,
                            sharedName = resolvedSharedName,
                            partyName = partyName.trim(),
                            price = price.trim(),
                            purchase = purchase.trim(),
                            category = cleanCategory,
                            tags = tags.trim(),
                            notes = notes.trim(),
                            piecesLeft = snapPieces,
                            piecesLeftDate = snapDate,
                            piecesLeftHistory = finalizedHistory,
                            imageUri = srcUri.ifBlank { uri },
                            imageBase64 = fittedSingle,
                            sourceUri = srcUri,
                            sourceName = meta?.displayName?.trim().orEmpty().ifBlank { perPhotoName },
                            sourceFileHash = srcFileHash,
                            sourceImageHash = srcImgHash,
                            sourceSizeBytes = meta?.sizeBytes ?: 0L,
                            sourceLastModified = meta?.lastModified ?: 0L
                        )
                    }
                }
                repository.addAreaPhotos(models)
                    .onSuccess { count ->
                        if (uid.isNotBlank()) {
                            val ledgerEntries = models.mapNotNull { model ->
                                if (model.sourceUri.isBlank() && model.sourceFileHash.isBlank() && model.sourceImageHash.isBlank()) {
                                    null
                                } else {
                                    GalleryUploadRecord(
                                        photoId = model.id,
                                        sourceUri = model.sourceUri,
                                        sourceName = model.sourceName.ifBlank { model.title },
                                        fileHash = model.sourceFileHash,
                                        imageHash = model.sourceImageHash,
                                        sizeBytes = model.sourceSizeBytes,
                                        lastModified = model.sourceLastModified,
                                        uploadedAt = now,
                                        updatedAt = now,
                                        userId = uid
                                    )
                                }
                            }
                            if (ledgerEntries.isNotEmpty()) {
                                withContext(Dispatchers.IO) {
                                    AlbumAutoSyncManager.recordUploadedGallerySources(appContext, uid, ledgerEntries)
                                    repository.upsertGalleryUploadRecordsBatch(ledgerEntries)
                                }
                            }
                        }
                        _uiState.update {
                            it.copy(statusBanner = "$count separate products saved under \"$cleanCategory\"")
                        }
                    }
                    .onFailure { t ->
                        reportActionError(t, "users/photos", OperationType.WRITE)
                    }
            }
        }
    }

    fun deletePhoto(photoId: String) {
        viewModelScope.launch {
            repository.deletePhoto(photoId)
                .onFailure { t ->
                    reportActionError(t, "users/photos/$photoId", OperationType.DELETE)
                }
        }
    }

    fun addPhotoCategory(name: String) {
        val trimmed = name.trim().take(100)
        if (trimmed.isEmpty()) return
        updateSortPreference(SortFieldKey.CUSTOM_PHOTO_CATEGORIES) { prefs ->
            prefs.copy(
                customPhotoCategories = cleanDistinctOptions(prefs.customPhotoCategories + trimmed),
                hiddenPhotoCategories = prefs.hiddenPhotoCategories.filterNot { it.equals(trimmed, ignoreCase = true) }
            )
        }
        touchedSortFields.add(SortFieldKey.HIDDEN_PHOTO_CATEGORIES)
        _uiState.update { it.copy(statusBanner = "Category \"$trimmed\" added") }
    }

    fun renamePhotoCategory(oldName: String, newName: String) {
        val trimmedOld = oldName.trim()
        val trimmedNew = newName.trim().take(100)
        if (trimmedOld.isEmpty() || trimmedNew.isEmpty() || trimmedOld == trimmedNew) return
        val isOldDefault = defaultPhotoCategories.any { it.equals(trimmedOld, ignoreCase = true) }
        updateSortPreference(SortFieldKey.CUSTOM_PHOTO_CATEGORIES) { prefs ->
            val updatedCustom = prefs.customPhotoCategories
                .filterNot { it.equals(trimmedOld, ignoreCase = true) }
                .plus(trimmedNew)
            val updatedHidden = prefs.hiddenPhotoCategories
                .filterNot { it.equals(trimmedNew, ignoreCase = true) }
                .let { list ->
                    if (isOldDefault && !trimmedOld.equals(trimmedNew, ignoreCase = true)) {
                        list + trimmedOld
                    } else {
                        list
                    }
                }
            prefs.copy(
                customPhotoCategories = cleanDistinctOptions(updatedCustom),
                hiddenPhotoCategories = cleanDistinctOptions(updatedHidden)
            )
        }
        touchedSortFields.add(SortFieldKey.HIDDEN_PHOTO_CATEGORIES)
        _uiState.update { state ->
            state.copy(
                photos = state.photos.map { photo ->
                    if (photo.category.trim().equals(trimmedOld, ignoreCase = true)) {
                        photo.copy(category = trimmedNew)
                    } else photo
                },
                statusBanner = "Category renamed to \"$trimmedNew\""
            )
        }
        if (FirebaseAuth.getInstance().currentUser != null) {
            viewModelScope.launch {
                repository.renamePhotoCategory(trimmedOld, trimmedNew)
                    .onFailure { t ->
                        reportActionError(t, "users/photos", OperationType.UPDATE)
                    }
            }
        }
    }

    fun deletePhotoCategory(categoryName: String, movePhotosTo: String? = null) {
        val trimmed = categoryName.trim()
        if (trimmed.isEmpty()) return
        val moveTarget = movePhotosTo?.trim()?.takeIf { it.isNotEmpty() }
        val isDefault = defaultPhotoCategories.any { it.equals(trimmed, ignoreCase = true) }

        updateSortPreference(SortFieldKey.CUSTOM_PHOTO_CATEGORIES) { prefs ->
            val updatedCustom = prefs.customPhotoCategories
                .filterNot { it.equals(trimmed, ignoreCase = true) }
                .let { list ->
                    if (moveTarget != null) list + moveTarget else list
                }
            val updatedHidden = prefs.hiddenPhotoCategories
                .filterNot { moveTarget != null && it.equals(moveTarget, ignoreCase = true) }
                .let { list ->
                    if (isDefault && (moveTarget == null || !moveTarget.equals(trimmed, ignoreCase = true))) {
                        list + trimmed
                    } else {
                        list
                    }
                }
            prefs.copy(
                customPhotoCategories = cleanDistinctOptions(updatedCustom),
                hiddenPhotoCategories = cleanDistinctOptions(updatedHidden)
            )
        }
        touchedSortFields.add(SortFieldKey.HIDDEN_PHOTO_CATEGORIES)

        _uiState.update { state ->
            val nextPhotos = if (moveTarget != null) {
                state.photos.map { photo ->
                    if (photo.category.trim().equals(trimmed, ignoreCase = true)) {
                        photo.copy(category = moveTarget)
                    } else photo
                }
            } else {
                state.photos.filterNot { photo ->
                    photo.category.trim().equals(trimmed, ignoreCase = true)
                }
            }
            val msg = if (moveTarget != null) {
                "Removed \"$trimmed\" (photos moved to \"$moveTarget\")"
            } else {
                "Photo category \"$trimmed\" removed"
            }
            state.copy(photos = nextPhotos, statusBanner = msg)
        }

        if (FirebaseAuth.getInstance().currentUser != null) {
            viewModelScope.launch {
                val result = if (moveTarget != null) {
                    repository.renamePhotoCategory(trimmed, moveTarget)
                } else {
                    repository.deletePhotosInCategory(trimmed).map { Unit }
                }
                result.onFailure { t ->
                    reportActionError(t, "users/photos", OperationType.UPDATE)
                }
            }
        }
    }

    // --- PERSONAL CHECKLISTS + CATEGORY SORTING & RENAMING ---
    fun setChecklistSortOption(option: ChecklistSortOption) {
        updateSortPreference(SortFieldKey.CHECKLIST_CATEGORY) { it.copy(checklistSortOption = option) }
    }

    fun setChecklistItemSortOption(option: ChecklistItemSortOption) {
        updateSortPreference(SortFieldKey.CHECKLIST_ITEM) { it.copy(checklistItemSortOption = option) }
    }

    fun setPhotoCategorySortOption(option: ChecklistSortOption) {
        updateSortPreference(SortFieldKey.PHOTO_CATEGORY) { it.copy(photoCategorySortOption = option) }
    }

    fun setLibrarySortOrder(order: LibrarySortOrder) {
        updateSortPreference(SortFieldKey.LIBRARY_SORT) { it.copy(librarySortOrder = order) }
    }

    fun setPhotoPickerSortOrder(order: PhotoPickerSortOrder) {
        updateSortPreference(SortFieldKey.PICKER_SORT) { it.copy(photoPickerSortOrder = order) }
    }

    fun setSharedBoardSortOption(option: ChecklistSortOption) {
        updateSortPreference(SortFieldKey.SHARED_BOARD) { it.copy(sharedBoardSortOption = option) }
    }

    fun setBillArticleSortOption(option: ChecklistItemSortOption) {
        updateSortPreference(SortFieldKey.BILL_ARTICLE) { it.copy(billArticleSortOption = option) }
    }

    fun sortedSharedBoards(
        boards: List<SharedChecklist> = _uiState.value.sharedChecklists,
        sortOption: ChecklistSortOption = _uiState.value.sharedBoardSortOption
    ): List<SharedChecklist> = when (sortOption) {
        ChecklistSortOption.CUSTOM_ORDER -> boards.sortedWith(
            compareBy<SharedChecklist> { if (it.sortOrder > 0) it.sortOrder else Int.MAX_VALUE }
                .thenComparator { a, b -> CategorySortHelper.compareNaturally(a.title, b.title) }
        )
        ChecklistSortOption.ALPHABETICAL_DESC -> boards.sortedWith { a, b ->
            val cmp = CategorySortHelper.compareNaturally(b.title, a.title)
            if (cmp != 0) cmp else b.updatedAt.compareTo(a.updatedAt)
        }
        else -> boards.sortedWith { a, b ->
            val cmp = CategorySortHelper.compareNaturally(a.title, b.title)
            if (cmp != 0) cmp else b.updatedAt.compareTo(a.updatedAt)
        }
    }

    fun reorderPersonalCategoryItems(categoryName: String, orderedItems: List<ChecklistItem>) {
        if (orderedItems.isEmpty()) return
        val orderById = orderedItems.withIndex().associate { (idx, item) -> item.id to (idx + 1) }
        val now = System.currentTimeMillis()
        updateSortPreference(SortFieldKey.CHECKLIST_ITEM) {
            it.copy(checklistItemSortOption = ChecklistItemSortOption.SAVED_ORDER)
        }
        _uiState.update { state ->
            state.copy(
                checklistItemSortOption = ChecklistItemSortOption.SAVED_ORDER,
                checklistItems = state.checklistItems.map { item ->
                    val nextOrder = orderById[item.id]
                    if (nextOrder != null) item.copy(orderIndex = nextOrder, updatedAt = now) else item
                }
            )
        }
        viewModelScope.launch {
            repository.reorderPersonalChecklistItems(orderedItems.map { it.id })
                .onSuccess {
                    _uiState.update { it.copy(statusBanner = "Saved item order in \"$categoryName\"") }
                }
                .onFailure { t ->
                    reportActionError(t, "users/checklist_items", OperationType.UPDATE)
                }
        }
    }

    private fun nextPersonalOrderBase(category: String): Int {
        val maxExisting = _uiState.value.checklistItems
            .filter { !it.isDeleted && it.category.equals(category.trim(), ignoreCase = true) }
            .maxOfOrNull { it.orderIndex } ?: 0
        return if (maxExisting > 0) maxExisting + 1 else 0
    }

    fun visibleChecklistCategories(): List<String> {
        val custom = _uiState.value.customCategories
        val hiddenNames = custom.filter { it.isHidden }.map { it.name }.toSet()
        val activeCustomNames = custom.filter { !it.isHidden }.map { it.name }
        val itemCategoryNames = _uiState.value.checklistItems
            .filter { !it.isDeleted }
            .map { it.category }

        val combined = (defaultChecklistCategories.filter { it !in hiddenNames } + activeCustomNames + itemCategoryNames)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.getDefault()) }

        return sortCategoryNames(
            categories = combined,
            items = _uiState.value.checklistItems.filter { !it.isDeleted },
            sortOption = _uiState.value.checklistSortOption
        )
    }

    fun sortCategoryNames(
        categories: List<String>,
        items: List<ChecklistItem>,
        sortOption: ChecklistSortOption
    ): List<String> {
        val customOrderMap = _uiState.value.customCategories
            .filter { !it.isHidden && it.sortOrder > 0 }
            .associate { it.name.trim().lowercase(Locale.getDefault()) to it.sortOrder }
        return CategorySortHelper.sortCategories(
            categories = categories,
            sortOption = sortOption,
            totalCountOf = { cat -> items.count { it.category.equals(cat, ignoreCase = true) } },
            pendingCountOf = { cat -> items.count { it.category.equals(cat, ignoreCase = true) && !it.isChecked } },
            customOrderIndexOf = { cat -> customOrderMap[cat.trim().lowercase(Locale.getDefault())] ?: Int.MAX_VALUE }
        )
    }

    fun movePersonalCategory(categoryName: String, direction: Int) {
        val current = visibleChecklistCategories().toMutableList()
        val idx = current.indexOfFirst { it.equals(categoryName.trim(), ignoreCase = true) }
        if (idx == -1) return
        val target = (idx + direction).coerceIn(0, current.lastIndex)
        if (target == idx) return
        val moved = current.removeAt(idx)
        current.add(target, moved)

        val orderByKey = current.withIndex().associate { (i, name) -> name.lowercase() to (i + 1) }
        updateSortPreference(SortFieldKey.CHECKLIST_CATEGORY) {
            it.copy(checklistSortOption = ChecklistSortOption.CUSTOM_ORDER)
        }
        _uiState.update { state ->
            val existingByLower = state.customCategories.associateBy { it.name.trim().lowercase() }
            val updatedCats = current.mapIndexed { i, name ->
                val prev = existingByLower[name.lowercase()]
                (prev ?: ChecklistCategory(name = name, isHidden = false)).copy(sortOrder = i + 1)
            } + state.customCategories.filter { it.isHidden }
            state.copy(
                checklistSortOption = ChecklistSortOption.CUSTOM_ORDER,
                customCategories = updatedCats
            )
        }
        viewModelScope.launch {
            repository.reorderPersonalCategories(current)
                .onFailure { t ->
                    reportActionError(t, "users/checklist_categories", OperationType.UPDATE)
                }
        }
        val _unused = orderByKey
    }

    fun addChecklistCategory(name: String) {
        val trimmed = name.trim().take(100)
        if (trimmed.isEmpty()) return
        _uiState.update { state ->
            val exists = state.customCategories.any {
                !it.isHidden && it.name.equals(trimmed, ignoreCase = true)
            }
            if (exists) state else state.copy(
                customCategories = state.customCategories.filterNot {
                    it.isHidden && it.name.equals(trimmed, ignoreCase = true)
                } + ChecklistCategory(name = trimmed, isHidden = false),
                statusBanner = "Category \"$trimmed\" added"
            )
        }
        if (FirebaseAuth.getInstance().currentUser != null) {
            viewModelScope.launch {
                repository.upsertChecklistCategory(ChecklistCategory(name = trimmed, isHidden = false))
                    .onFailure { t ->
                        reportActionError(t, "users/checklist_categories", OperationType.WRITE)
                    }
            }
        }
    }

    fun renameChecklistCategory(oldName: String, newName: String) {
        val trimmedOld = oldName.trim()
        val trimmed = newName.trim().take(100)
        if (trimmed.isEmpty() || trimmed == trimmedOld) return
        val isDefault = defaultChecklistCategories.any { it.equals(trimmedOld, ignoreCase = true) }
        _uiState.update { state ->
            val updatedCats = state.customCategories
                .filterNot { it.isHidden && it.name.equals(trimmed, ignoreCase = true) }
                .map { cat ->
                    if (!cat.isHidden && cat.name.trim().equals(trimmedOld, ignoreCase = true)) {
                        cat.copy(name = trimmed)
                    } else cat
                }
                .let { list ->
                    if (list.none { !it.isHidden && it.name.equals(trimmed, ignoreCase = true) }) {
                        list + ChecklistCategory(name = trimmed, isHidden = false)
                    } else list
                }
                .let { list ->
                    if (isDefault && !trimmedOld.equals(trimmed, ignoreCase = true) &&
                        list.none { it.isHidden && it.name.equals(trimmedOld, ignoreCase = true) }
                    ) {
                        list + ChecklistCategory(name = trimmedOld, isHidden = true)
                    } else list
                }
            state.copy(
                customCategories = updatedCats,
                checklistItems = state.checklistItems.map { item ->
                    if (item.category.trim().equals(trimmedOld, ignoreCase = true)) {
                        item.copy(category = trimmed)
                    } else item
                },
                statusBanner = "Category renamed to \"$trimmed\""
            )
        }
        if (FirebaseAuth.getInstance().currentUser != null) {
            viewModelScope.launch {
                repository.renameChecklistCategory(trimmedOld, trimmed, isDefault)
                    .onFailure { t ->
                        reportActionError(t, "users/checklist_items", OperationType.UPDATE)
                    }
            }
        }
    }

    fun deleteChecklistCategory(categoryName: String, moveItemsTo: String? = null) {
        val trimmed = categoryName.trim()
        if (trimmed.isEmpty()) return
        val isDefault = defaultChecklistCategories.any { it.equals(trimmed, ignoreCase = true) }
        viewModelScope.launch {
            repository.deleteChecklistCategory(trimmed, isDefault, moveItemsTo)
                .onSuccess {
                    val msg = if (moveItemsTo != null) {
                        "Removed \"$trimmed\" (items moved to \"$moveItemsTo\")"
                    } else {
                        "Category \"$trimmed\" removed"
                    }
                    _uiState.update { it.copy(statusBanner = msg) }
                }
                .onFailure { t ->
                    reportActionError(t, "users/checklist_items", OperationType.UPDATE)
                }
        }
    }

    fun saveChecklistItem(
        id: String = "",
        title: String,
        quantity: String,
        category: String,
        notes: String = "",
        imageBase64: String? = null,
        partyName: String = "",
        price: String = "",
        purchase: String = "",
        tags: String = "",
        piecesLeft: String = "",
        piecesLeftDate: String = "",
        piecesLeftHistory: List<PiecesLeftEntry>? = null,
        extraImagesBase64: List<String>? = null,
        sharedName: String? = null
    ) {
        viewModelScope.launch {
            val existing = _uiState.value.checklistItems.firstOrNull { it.id == id }
            val rawPhotos = if (extraImagesBase64 != null) {
                listOfNotNull(imageBase64) + extraImagesBase64
            } else {
                listOf(imageBase64 ?: existing?.imageBase64 ?: "") + existing?.extraImagesBase64.orEmpty()
            }
            val fittedPhotos = withContext(Dispatchers.Default) {
                ImageUtils.fitPhotosForFirestoreBudget(rawPhotos)
            }
            val (resolvedPhoto, resolvedExtras) = ImageUtils.splitProductPhotos(fittedPhotos)
            val resolvedSharedName = (sharedName ?: existing?.sharedName.orEmpty()).trim()
            val resolvedTitle = title.trim().ifBlank {
                if (resolvedPhoto.isNotBlank()) "Photo Note" else resolvedSharedName
            }
            if (resolvedTitle.isBlank()) return@launch
            val finalizedHistory = finalizePiecesLeftHistory(
                existingHistory = piecesLeftHistory ?: existing?.piecesLeftHistory.orEmpty(),
                legacyPiecesLeft = if (piecesLeftHistory == null) existing?.piecesLeft.orEmpty() else "",
                legacyPiecesLeftDate = if (piecesLeftHistory == null) existing?.piecesLeftDate.orEmpty() else "",
                currentPiecesLeft = piecesLeft,
                currentPiecesLeftDate = piecesLeftDate
            )
            val (snapPieces, snapDate) = latestPiecesSnapshot(finalizedHistory, piecesLeft, piecesLeftDate)
            val now = System.currentTimeMillis()
            val resolvedId = id.ifBlank { UUID.randomUUID().toString() }
            val resolvedOrderIndex = existing?.orderIndex ?: nextPersonalOrderBase(category)
            val item = (existing ?: ChecklistItem()).copy(
                id = resolvedId,
                title = resolvedTitle,
                sharedName = resolvedSharedName,
                partyName = partyName.trim(),
                price = price.trim(),
                purchase = purchase.trim(),
                quantity = quantity.trim(),
                category = category.trim().ifBlank { "General Stock" }.take(100),
                tags = tags.trim(),
                notes = notes.trim(),
                piecesLeft = snapPieces,
                piecesLeftDate = snapDate,
                piecesLeftHistory = finalizedHistory,
                imageBase64 = resolvedPhoto,
                extraImagesBase64 = resolvedExtras,
                orderIndex = resolvedOrderIndex,
                createdAt = if (existing == null || existing.createdAt <= 0L) now else existing.createdAt,
                updatedAt = maxOf(now, (existing?.updatedAt ?: 0L) + 1L)
            )
            val previousItems = _uiState.value.checklistItems
            _uiState.update { state ->
                val updatedItems = if (state.checklistItems.any { it.id == resolvedId }) {
                    state.checklistItems.map { if (it.id == resolvedId) item else it }
                } else {
                    listOf(item) + state.checklistItems
                }
                val banner = when {
                    fittedPhotos.size > 1 -> "Product saved with ${fittedPhotos.size} photos under \"$category\""
                    resolvedPhoto.isNotBlank() -> "Photo note saved under \"$category\""
                    else -> state.statusBanner
                }
                state.copy(checklistItems = updatedItems, statusBanner = banner)
            }
            repository.upsertChecklistItem(item)
                .onFailure { t ->
                    _uiState.update { state ->
                        if (existing != null) {
                            state.copy(checklistItems = state.checklistItems.map { if (it.id == resolvedId) existing else it })
                        } else {
                            state.copy(checklistItems = previousItems)
                        }
                    }
                    reportActionError(t, "users/self/checklist_items/$resolvedId")
                }
        }
    }

    fun saveMultipleChecklistPhotos(
        photosBase64: List<String>,
        baseTitle: String,
        quantity: String,
        category: String,
        notes: String = "",
        photoTitles: List<String> = emptyList(),
        partyName: String = "",
        price: String = "",
        purchase: String = "",
        tags: String = "",
        piecesLeft: String = "",
        piecesLeftDate: String = "",
        piecesLeftHistory: List<PiecesLeftEntry>? = null,
        sharedName: String = "",
        saveAsSingleEntry: Boolean = false
    ) {
        val validPhotos = photosBase64.map { it.trim() }.filter { it.isNotBlank() }
        if (validPhotos.isEmpty()) return
        val cleanCategory = category.trim().ifBlank { "General Stock" }
        val cleanBaseTitle = baseTitle.trim()
        val cleanSharedName = sharedName.trim()
        val finalizedHistory = finalizePiecesLeftHistory(
            existingHistory = piecesLeftHistory.orEmpty(),
            legacyPiecesLeft = "",
            legacyPiecesLeftDate = "",
            currentPiecesLeft = piecesLeft,
            currentPiecesLeftDate = piecesLeftDate
        )
        val (snapPieces, snapDate) = latestPiecesSnapshot(finalizedHistory, piecesLeft, piecesLeftDate)
        val baseOrder = nextPersonalOrderBase(cleanCategory)
        viewModelScope.launch {
            if (saveAsSingleEntry || validPhotos.size == 1) {
                val resolvedTitle = cleanBaseTitle.ifBlank {
                    photoTitles.firstOrNull { it.isNotBlank() }?.trim().orEmpty().ifBlank { "Photo Note" }
                }
                val fitted = withContext(Dispatchers.Default) {
                    ImageUtils.fitPhotosForFirestoreBudget(validPhotos)
                }
                val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(fitted)
                val singleProduct = ChecklistItem(
                    title = resolvedTitle,
                    sharedName = cleanSharedName,
                    partyName = partyName.trim(),
                    price = price.trim(),
                    purchase = purchase.trim(),
                    quantity = quantity.trim(),
                    category = cleanCategory,
                    tags = tags.trim(),
                    notes = notes.trim(),
                    piecesLeft = snapPieces,
                    piecesLeftDate = snapDate,
                    piecesLeftHistory = finalizedHistory,
                    imageBase64 = primaryImg,
                    extraImagesBase64 = extraImgs,
                    orderIndex = if (baseOrder > 0) baseOrder else 0
                )
                repository.addChecklistPhotoNotes(listOf(singleProduct))
                    .onSuccess {
                        val banner = if (fitted.size > 1) {
                            "1 product with ${fitted.size} photos added to \"$cleanCategory\""
                        } else {
                            "1 photo note added to \"$cleanCategory\""
                        }
                        _uiState.update { it.copy(statusBanner = banner) }
                    }
                    .onFailure { t ->
                        reportActionError(t, "users/self/checklist_items")
                    }
            } else {
                val items = withContext(Dispatchers.Default) {
                    validPhotos.mapIndexed { idx, rawBase64 ->
                        val perPhotoName = photoTitles.getOrNull(idx)?.trim().orEmpty()
                        val resolvedTitle = when {
                            cleanBaseTitle.isNotBlank() -> "$cleanBaseTitle ${idx + 1}"
                            perPhotoName.isNotBlank() -> perPhotoName
                            else -> "Photo Note ${idx + 1}"
                        }
                        val resolvedSharedName = if (cleanSharedName.isNotBlank()) {
                            "$cleanSharedName ${idx + 1}"
                        } else {
                            ""
                        }
                        val fittedSingle = ImageUtils.fitPhotosForFirestoreBudget(listOf(rawBase64))
                            .firstOrNull()
                            .orEmpty()
                            .ifBlank { rawBase64 }
                        ChecklistItem(
                            title = resolvedTitle,
                            sharedName = resolvedSharedName,
                            partyName = partyName.trim(),
                            price = price.trim(),
                            purchase = purchase.trim(),
                            quantity = quantity.trim(),
                            category = cleanCategory,
                            tags = tags.trim(),
                            notes = notes.trim(),
                            piecesLeft = snapPieces,
                            piecesLeftDate = snapDate,
                            piecesLeftHistory = finalizedHistory,
                            imageBase64 = fittedSingle,
                            orderIndex = if (baseOrder > 0) baseOrder + idx else 0
                        )
                    }
                }
                repository.addChecklistPhotoNotes(items)
                    .onSuccess { count ->
                        _uiState.update {
                            it.copy(statusBanner = "$count separate products added to \"$cleanCategory\"")
                        }
                    }
                    .onFailure { t ->
                        reportActionError(t, "users/self/checklist_items")
                    }
            }
        }
    }

    fun unselectAllChecklistPhotos() {
        val targetIds = _uiState.value.checklistItems
            .filter { !it.isDeleted && it.imageBase64.isNotBlank() && it.isChecked }
            .map { it.id }
        if (targetIds.isEmpty()) return
        val targetSet = targetIds.toSet()
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            state.copy(
                checklistItems = state.checklistItems.map { item ->
                    if (item.id in targetSet) item.copy(isChecked = false, updatedAt = now) else item
                }
            )
        }
        viewModelScope.launch {
            repository.unmarkChecklistItems(targetIds)
                .onFailure { t ->
                    reportActionError(t, "users/self/checklist_items", OperationType.UPDATE)
                }
        }
    }

    fun toggleChecklistItem(item: ChecklistItem) {
        val nextChecked = !item.isChecked
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            state.copy(
                checklistItems = state.checklistItems.map {
                    if (it.id == item.id) it.copy(isChecked = nextChecked, updatedAt = now) else it
                }
            )
        }
        viewModelScope.launch {
            repository.toggleChecklistItemChecked(item.id, nextChecked)
                .onFailure { t ->
                    _uiState.update { state ->
                        state.copy(
                            checklistItems = state.checklistItems.map {
                                if (it.id == item.id) it.copy(isChecked = item.isChecked) else it
                            }
                        )
                    }
                    reportActionError(t, "users/self/checklist_items", OperationType.UPDATE)
                }
        }
    }

    fun unmarkAllInChecklistCategory(category: String, itemIds: List<String>? = null) {
        val cleanCat = category.trim()
        val idFilter = itemIds?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()
        val targetIds = _uiState.value.checklistItems
            .filter { item ->
                !item.isDeleted &&
                    item.isChecked &&
                    item.category.equals(cleanCat, ignoreCase = true) &&
                    (idFilter == null || item.id in idFilter)
            }
            .map { it.id }
        if (targetIds.isEmpty()) return

        val targetSet = targetIds.toSet()
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            state.copy(
                checklistItems = state.checklistItems.map { item ->
                    if (item.id in targetSet) {
                        item.copy(isChecked = false, updatedAt = now)
                    } else {
                        item
                    }
                },
                statusBanner = "Unmarked ${targetIds.size} item(s) in \"$cleanCat\""
            )
        }
        viewModelScope.launch {
            repository.unmarkChecklistItems(targetIds)
                .onFailure { t ->
                    reportActionError(t, "users/self/checklist_items")
                }
        }
    }

    fun moveChecklistItemsCategory(
        itemIds: List<String>,
        targetCategory: String,
        unmarkAfterMove: Boolean = false
    ) {
        val cleanIds = itemIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val cleanCat = targetCategory.trim().take(100)
        if (cleanIds.isEmpty() || cleanCat.isEmpty()) return

        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val hasCategory = state.customCategories.any {
                it.name.trim().equals(cleanCat, ignoreCase = true) && !it.isHidden
            }
            val updatedCats = if (hasCategory) {
                state.customCategories.map {
                    if (it.name.trim().equals(cleanCat, ignoreCase = true)) it.copy(isHidden = false) else it
                }
            } else {
                state.customCategories + ChecklistCategory(
                    id = cleanCat.lowercase(),
                    name = cleanCat,
                    isHidden = false,
                    createdAt = now
                )
            }
            state.copy(
                checklistItems = state.checklistItems.map { item ->
                    if (item.id in cleanIds) {
                        item.copy(
                            category = cleanCat,
                            isChecked = if (unmarkAfterMove) false else item.isChecked,
                            updatedAt = now
                        )
                    } else {
                        item
                    }
                },
                customCategories = updatedCats,
                statusBanner = "Moved ${cleanIds.size} item(s) to \"$cleanCat\""
            )
        }
        viewModelScope.launch {
            repository.moveChecklistItemsCategory(cleanIds.toList(), cleanCat, unmarkAfterMove)
                .onFailure { t ->
                    reportActionError(t, "users/self/checklist_items")
                }
        }
    }

    fun moveChecklistPhotosToPhotosAlbum(
        itemIds: List<String>,
        targetAlbum: String
    ) {
        val cleanIds = itemIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val cleanAlbum = targetAlbum.trim().take(100)
        if (cleanIds.isEmpty() || cleanAlbum.isEmpty()) return

        val snapshotItems = _uiState.value.checklistItems
        val itemsToMove = snapshotItems.filter {
            it.id in cleanIds && !it.isDeleted && it.allImagesBase64().isNotEmpty()
        }
        if (itemsToMove.isEmpty()) {
            _uiState.update { it.copy(statusBanner = "Select checklist items that have photos to move") }
            return
        }

        // Ensure the target album (new or existing) is registered and visible in Photos tab
        updateSortPreference(SortFieldKey.CUSTOM_PHOTO_CATEGORIES) { prefs ->
            prefs.copy(
                customPhotoCategories = cleanDistinctOptions(prefs.customPhotoCategories + cleanAlbum),
                hiddenPhotoCategories = prefs.hiddenPhotoCategories.filterNot { it.equals(cleanAlbum, ignoreCase = true) }
            )
        }
        touchedSortFields.add(SortFieldKey.HIDDEN_PHOTO_CATEGORIES)

        val moveIdSet = itemsToMove.map { it.id }.toSet()
        _uiState.update { state ->
            state.copy(
                checklistItems = state.checklistItems.filterNot { it.id in moveIdSet },
                statusBanner = "Moving ${itemsToMove.size} photo(s) to Photos • \"$cleanAlbum\"..."
            )
        }

        viewModelScope.launch {
            repository.moveChecklistItemsToPhotosAlbum(itemsToMove, cleanAlbum)
                .onSuccess { count ->
                    _uiState.update { state ->
                        state.copy(statusBanner = "Moved $count photo(s) to Photos • \"$cleanAlbum\"")
                    }
                }
                .onFailure { t ->
                    _uiState.update { state ->
                        state.copy(checklistItems = snapshotItems)
                    }
                    reportActionError(t, "users/self/photos")
                }
        }
    }

    fun movePhotosToChecklistCategory(
        photoIds: List<String>,
        targetCategory: String
    ) {
        val cleanIds = photoIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val cleanCat = targetCategory.trim().take(100)
        if (cleanIds.isEmpty() || cleanCat.isEmpty()) return

        val snapshotPhotos = _uiState.value.photos
        val photosToMove = snapshotPhotos.filter {
            it.id in cleanIds && it.allImagesBase64().isNotEmpty()
        }
        if (photosToMove.isEmpty()) return

        val now = System.currentTimeMillis()
        val moveIdSet = photosToMove.map { it.id }.toSet()
        _uiState.update { state ->
            val hasCategory = state.customCategories.any {
                it.name.trim().equals(cleanCat, ignoreCase = true) && !it.isHidden
            }
            val updatedCats = if (hasCategory) {
                state.customCategories.map {
                    if (it.name.trim().equals(cleanCat, ignoreCase = true)) it.copy(isHidden = false) else it
                }
            } else {
                state.customCategories + ChecklistCategory(
                    id = cleanCat.lowercase(),
                    name = cleanCat,
                    isHidden = false,
                    createdAt = now
                )
            }
            state.copy(
                photos = state.photos.filterNot { it.id in moveIdSet },
                customCategories = updatedCats,
                statusBanner = "Moving ${photosToMove.size} photo(s) to Checklist • \"$cleanCat\"..."
            )
        }

        viewModelScope.launch {
            repository.movePhotosToChecklistCategory(photosToMove, cleanCat)
                .onSuccess { count ->
                    _uiState.update { state ->
                        state.copy(statusBanner = "Moved $count photo(s) to Checklist • \"$cleanCat\"")
                    }
                }
                .onFailure { t ->
                    _uiState.update { state ->
                        state.copy(photos = snapshotPhotos)
                    }
                    reportActionError(t, "users/self/checklist_items")
                }
        }
    }

    fun movePhotosToAlbum(
        photoIds: List<String>,
        targetAlbum: String
    ) {
        val cleanIds = photoIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val cleanAlbum = targetAlbum.trim().take(100)
        if (cleanIds.isEmpty() || cleanAlbum.isEmpty()) return

        val snapshotPhotos = _uiState.value.photos
        updateSortPreference(SortFieldKey.CUSTOM_PHOTO_CATEGORIES) { prefs ->
            prefs.copy(
                customPhotoCategories = cleanDistinctOptions(prefs.customPhotoCategories + cleanAlbum),
                hiddenPhotoCategories = prefs.hiddenPhotoCategories.filterNot { it.equals(cleanAlbum, ignoreCase = true) }
            )
        }
        touchedSortFields.add(SortFieldKey.HIDDEN_PHOTO_CATEGORIES)

        val now = System.currentTimeMillis()
        _uiState.update { state ->
            state.copy(
                photos = state.photos.map { photo ->
                    if (photo.id in cleanIds) photo.copy(category = cleanAlbum, updatedAt = now) else photo
                },
                statusBanner = "Moved ${cleanIds.size} photo(s) to album \"$cleanAlbum\""
            )
        }

        viewModelScope.launch {
            repository.movePhotosToAlbum(cleanIds.toList(), cleanAlbum)
                .onFailure { t ->
                    _uiState.update { it.copy(photos = snapshotPhotos) }
                    reportActionError(t, "users/self/photos")
                }
        }
    }

    fun deleteChecklistItem(itemId: String, permanent: Boolean = false) {
        viewModelScope.launch {
            repository.deleteChecklistItem(itemId, permanent)
                .onFailure { t ->
                    reportActionError(t, "users/self/checklist_items")
                }
        }
    }

    fun restoreChecklistItem(itemId: String) {
        viewModelScope.launch {
            repository.restoreChecklistItem(itemId)
                .onFailure { t ->
                    reportActionError(t, "users/self/checklist_items")
                }
        }
    }

    // --- SHARED REAL-TIME CHECKLISTS ---
    fun createSharedChecklist(
        title: String,
        initialCategories: List<String>? = null,
        onCreated: (String) -> Unit = {}
    ) {
        val categoriesToUse = DefaultSharedCategoryHelper.normalize(
            initialCategories ?: _uiState.value.defaultSharedCategories
        )
        viewModelScope.launch {
            repository.createSharedChecklist(title, initialCategories = categoriesToUse)
                .onSuccess { code ->
                    selectSharedChecklist(code)
                    _uiState.update { it.copy(statusBanner = "Public live board $code ready to share") }
                    onCreated(code)
                }
                .onFailure { t ->
                    reportActionError(t, "shared_checklists", OperationType.CREATE)
                }
        }
    }

    fun publishPersonalListToPublicBoard(
        title: String = "Shop Stock Checklist",
        onReady: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.publishPersonalChecklistToPublicBoard(
                items = _uiState.value.checklistItems,
                title = title,
                orderedCategories = visibleChecklistCategories(),
                fallbackCategories = _uiState.value.defaultSharedCategories
            )
                .onSuccess { code ->
                    selectSharedChecklist(code)
                    _uiState.update { it.copy(statusBanner = "Public live link is ready!") }
                    onReady(code)
                }
                .onFailure { t ->
                    reportActionError(t, "shared_checklists", OperationType.WRITE)
                }
        }
    }

    fun toggleSharedBoardPublicEditable(shareCode: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setSharedBoardPublicEditable(shareCode, enabled)
                .onSuccess {
                    val msg = if (enabled) {
                        "Public mark/unmark ON — visitors can view & check items only"
                    } else {
                        "Strictly view-only — sign-in required even to mark items"
                    }
                    _uiState.update { it.copy(statusBanner = msg) }
                }
                .onFailure { t ->
                    reportActionError(t, "shared_checklists/$shareCode", OperationType.UPDATE)
                }
        }
    }

    fun toggleSharedBoardHideItemName(shareCode: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setSharedBoardHideItemName(shareCode, enabled)
                .onSuccess {
                    val msg = if (enabled) {
                        "Original \"1. Name\" hidden — Shared Board shows Shared Name only"
                    } else {
                        "Original \"1. Name\" is visible on this Shared Board"
                    }
                    _uiState.update { it.copy(statusBanner = msg) }
                }
                .onFailure { t ->
                    reportActionError(t, "shared_checklists/$shareCode", OperationType.UPDATE)
                }
        }
    }

    fun setBoardAsPublicDefault(board: SharedChecklist) {
        viewModelScope.launch {
            repository.setPublicDefaultBoard(board.shareCode, board.title, board.isPublicEditable)
                .onSuccess {
                    _uiState.update { it.copy(statusBanner = "\"${board.title}\" set as your main Public Link") }
                }
                .onFailure { t ->
                    reportActionError(t, "shared_checklists/${board.shareCode}", OperationType.UPDATE)
                }
        }
    }

    fun joinSharedChecklist(codeOrUrl: String) {
        viewModelScope.launch {
            repository.joinSharedChecklist(codeOrUrl)
                .onSuccess { board ->
                    selectSharedChecklist(board.shareCode)
                    _uiState.update {
                        it.copy(
                            statusBanner = "Opened shared board: ${board.title}",
                            navigateToSharedTabEvent = it.navigateToSharedTabEvent + 1
                        )
                    }
                }
                .onFailure { t ->
                    reportActionError(t, "shared_checklists/$codeOrUrl", OperationType.GET)
                }
        }
    }

    fun selectSharedChecklist(shareCode: String?) {
        sharedBoardJob?.cancel()
        sharedItemsJob?.cancel()
        if (shareCode.isNullOrBlank()) {
            _uiState.update { it.copy(activeSharedCode = null, activeSharedBoard = null, activeSharedItems = emptyList()) }
            return
        }
        val code = shareCode.trim().uppercase()
        val matched = _uiState.value.sharedChecklists.firstOrNull { it.shareCode.equals(code, ignoreCase = true) }
        val boardChanged = !_uiState.value.activeSharedCode.equals(code, ignoreCase = true)
        _uiState.update { state ->
            state.copy(
                activeSharedCode = code,
                activeSharedBoard = matched ?: if (boardChanged) null else state.activeSharedBoard,
                activeSharedItems = if (boardChanged) emptyList() else state.activeSharedItems
            )
        }
        sharedBoardJob = viewModelScope.launch {
            repository.observeSharedChecklist(code)
                .catch { handleFlowError(it, "shared_checklists/$code", "Shared Board $code") }
                .collect { board ->
                    _uiState.update { it.copy(activeSharedBoard = board) }
                }
        }
        sharedItemsJob = viewModelScope.launch {
            repository.observeSharedChecklistItems(code)
                .catch { handleFlowError(it, "shared_checklists/$code/items", "Shared Board $code") }
                .collect { items ->
                    _uiState.update { state ->
                        state.copy(
                            activeSharedItems = items,
                            sharedBoardItemsCache = state.sharedBoardItemsCache + (code to items)
                        )
                    }
                    scheduleWidgetSnapshotSync()
                }
        }
    }

    fun loadAllBoardsForPhotoLibrary(force: Boolean = false, forceServer: Boolean = false) {
        if (FirebaseAuth.getInstance().currentUser == null) return
        val boards = _uiState.value.sharedChecklists
        if (boards.isEmpty()) return
        val activeCode = _uiState.value.activeSharedCode?.trim()?.uppercase()
        val boardsToFetch = if (force) {
            boards
        } else {
            val currentCache = _uiState.value.sharedBoardItemsCache
            boards.filter { board ->
                val code = board.shareCode.trim().uppercase()
                code != activeCode && !currentCache.containsKey(code)
            }
        }
        if (boardsToFetch.isEmpty()) return
        if (_uiState.value.isLoadingLibrary) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingLibrary = true) }
            repository.fetchAllSharedBoardItems(boardsToFetch, forceServer = forceServer)
                .onSuccess { fetchedMap ->
                    _uiState.update { state ->
                        val curActiveCode = state.activeSharedCode?.trim()?.uppercase()
                        val merged = state.sharedBoardItemsCache.toMutableMap()
                        merged.putAll(fetchedMap)
                        if (!curActiveCode.isNullOrBlank()) {
                            merged[curActiveCode] = state.activeSharedItems
                        }
                        state.copy(
                            sharedBoardItemsCache = merged,
                            isLoadingLibrary = false
                        )
                    }
                    scheduleWidgetSnapshotSync()
                }
                .onFailure {
                    _uiState.update { it.copy(isLoadingLibrary = false) }
                }
        }
    }

    fun refreshCloudData(includeLibrary: Boolean = true) {
        if (FirebaseAuth.getInstance().currentUser == null) return
        if (_uiState.value.isRefreshingCloud) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingCloud = true) }
            val photosRes = repository.refreshPhotosFromCloud()
            val itemsRes = repository.refreshChecklistFromCloud()
            val billsRes = repository.refreshBillsFromCloud()
            _uiState.value.activeSharedCode?.takeIf { it.isNotBlank() }?.let { code ->
                repository.refreshSharedBoardFromCloud(code)
            }
            if (includeLibrary) {
                loadAllBoardsForPhotoLibrary(force = true, forceServer = false)
                loadAllBillArticles(force = true, forceServer = false)
            }
            val firstErrorPair = listOfNotNull(
                photosRes.exceptionOrNull()?.let { it to "users/photos" },
                itemsRes.exceptionOrNull()?.let { it to "users/checklist_items" },
                billsRes.exceptionOrNull()?.let { it to "users/bills" }
            ).firstOrNull()
            if (firstErrorPair != null) {
                val (firstError, errPath) = firstErrorPair
                _uiState.update {
                    it.copy(
                        isRefreshingCloud = false,
                        errorMessage = FirestoreError.fromThrowable(firstError, OperationType.LIST, errPath).message
                    )
                }
            } else {
                val pCount = photosRes.getOrDefault(0)
                val iCount = itemsRes.getOrDefault(0)
                _uiState.update {
                    it.copy(
                        isRefreshingCloud = false,
                        statusBanner = "Cloud synced ($pCount photos, $iCount stock items)"
                    )
                }
            }
        }
    }

    fun startImageKitMigration() {
        if (_uiState.value.photoMigration.isRunning) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    photoMigration = com.example.ui.components.PhotoMigrationUiState(
                        isRunning = true,
                        progress = com.example.data.remote.PhotoMigrationProgress(phase = "Scanning photos...")
                    )
                )
            }
            val result = repository.migratePhotosToImageKit { progress ->
                _uiState.update { state ->
                    state.copy(
                        photoMigration = state.photoMigration.copy(
                            isRunning = true,
                            progress = progress
                        )
                    )
                }
            }
            result.onSuccess { summary ->
                _uiState.update {
                    it.copy(
                        photoMigration = com.example.ui.components.PhotoMigrationUiState(
                            isRunning = false,
                            result = summary
                        ),
                        statusBanner = if (summary.migratedPhotos > 0) {
                            "Moved ${summary.migratedPhotos} photo(s) to ImageKit CDN"
                        } else {
                            "All photos are already using ImageKit"
                        }
                    )
                }
                scheduleWidgetSnapshotSync()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        photoMigration = com.example.ui.components.PhotoMigrationUiState(
                            isRunning = false,
                            error = err.message ?: "Migration failed. Please try again."
                        )
                    )
                }
            }
        }
    }

    fun clearImageKitMigrationResult() {
        _uiState.update {
            it.copy(
                photoMigration = com.example.ui.components.PhotoMigrationUiState(
                    isRunning = it.photoMigration.isRunning,
                    progress = it.photoMigration.progress
                )
            )
        }
    }

    fun refreshActiveSharedBoard() {
        val code = _uiState.value.activeSharedCode?.trim()?.takeIf { it.isNotBlank() } ?: return
        if (_uiState.value.isRefreshingCloud) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingCloud = true) }
            repository.refreshSharedBoardFromCloud(code, forceFullSync = false)
                .onSuccess { count ->
                    _uiState.update {
                        it.copy(
                            isRefreshingCloud = false,
                            statusBanner = "Synced shared board ($count items)"
                        )
                    }
                }
                .onFailure { t ->
                    _uiState.update { it.copy(isRefreshingCloud = false) }
                    reportActionError(t, "shared_checklists/$code/items", OperationType.LIST)
                }
        }
    }

    fun copyLibraryPhotosToTarget(
        entries: List<LibraryPhotoEntry>,
        targetBoardKey: String,
        overrideCategory: String? = null,
        customNotes: String = ""
    ) {
        if (entries.isEmpty()) return
        val cleanOverrideCategory = overrideCategory?.trim()?.takeIf { it.isNotEmpty() }
        val cleanCustomNotes = customNotes.trim()

        viewModelScope.launch {
            when (targetBoardKey) {
                UploadedPhotoLibrary.TARGET_PERSONAL_STOCK -> {
                    val items = entries.map { entry ->
                        val resolvedHistory = resolvePiecesLeftHistory(
                            entry.piecesLeftHistory,
                            entry.piecesLeft,
                            entry.piecesLeftDate
                        )
                        ChecklistItem(
                            title = entry.title.trim().ifBlank { "Photo Note" },
                            sharedName = entry.sharedName.trim(),
                            partyName = entry.partyName.trim(),
                            price = entry.price.trim(),
                            purchase = entry.purchase.trim(),
                            quantity = entry.quantity.trim(),
                            category = cleanOverrideCategory ?: entry.category.ifBlank { "General Stock" },
                            tags = entry.tags.trim(),
                            notes = cleanCustomNotes.ifBlank { entry.notes.trim() },
                            piecesLeft = entry.piecesLeft.trim(),
                            piecesLeftDate = entry.piecesLeftDate.trim(),
                            piecesLeftHistory = resolvedHistory,
                            imageBase64 = entry.imageBase64
                        )
                    }
                    repository.addChecklistPhotoNotes(items)
                        .onSuccess { count ->
                            val catNote = cleanOverrideCategory?.let { " • \"$it\"" } ?: ""
                            _uiState.update { it.copy(statusBanner = "Added $count library photo(s) to My Stock Lists$catNote") }
                        }
                        .onFailure { t ->
                            reportActionError(t, "users/self/checklist_items")
                        }
                }

                UploadedPhotoLibrary.TARGET_SHOP_PHOTOS -> {
                    val areaPhotos = entries.map { entry ->
                        val resolvedHistory = resolvePiecesLeftHistory(
                            entry.piecesLeftHistory,
                            entry.piecesLeft,
                            entry.piecesLeftDate
                        )
                        AreaPhoto(
                            title = entry.title.trim().ifBlank { "Shop Photo" },
                            sharedName = entry.sharedName.trim(),
                            partyName = entry.partyName.trim(),
                            price = entry.price.trim(),
                            purchase = entry.purchase.trim(),
                            category = cleanOverrideCategory ?: entry.category.ifBlank { "Display Shelves" },
                            tags = entry.tags.trim(),
                            notes = cleanCustomNotes.ifBlank { entry.notes.trim() },
                            piecesLeft = entry.piecesLeft.trim(),
                            piecesLeftDate = entry.piecesLeftDate.trim(),
                            piecesLeftHistory = resolvedHistory,
                            imageUri = "",
                            imageBase64 = entry.imageBase64
                        )
                    }
                    repository.addAreaPhotos(areaPhotos)
                        .onSuccess { count ->
                            _uiState.update { it.copy(statusBanner = "Saved $count library photo(s) to Shop Photos") }
                        }
                        .onFailure { t ->
                            reportActionError(t, "users/self/photos")
                        }
                }

                else -> {
                    val code = targetBoardKey.trim().uppercase()
                    val boardTitle = _uiState.value.sharedChecklists
                        .firstOrNull { it.shareCode.equals(code, ignoreCase = true) }
                        ?.title
                        ?.ifBlank { code }
                        ?: code
                    val sharedItems = entries.map { entry ->
                        val resolvedHistory = resolvePiecesLeftHistory(
                            entry.piecesLeftHistory,
                            entry.piecesLeft,
                            entry.piecesLeftDate
                        )
                        SharedChecklistItem(
                            title = entry.title.trim().ifBlank { "Photo Note" },
                            sharedName = entry.sharedName.trim(),
                            partyName = entry.partyName.trim(),
                            price = entry.price.trim(),
                            purchase = entry.purchase.trim(),
                            quantity = entry.quantity.trim(),
                            category = cleanOverrideCategory ?: entry.category.ifBlank { "Supplies" },
                            tags = entry.tags.trim(),
                            notes = cleanCustomNotes.ifBlank { entry.notes.trim() },
                            piecesLeft = entry.piecesLeft.trim(),
                            piecesLeftDate = entry.piecesLeftDate.trim(),
                            piecesLeftHistory = resolvedHistory,
                            imageBase64 = entry.imageBase64
                        )
                    }
                    repository.addSharedPhotoNotes(code, sharedItems)
                        .onSuccess { count ->
                            _uiState.update { state ->
                                val existing = state.sharedBoardItemsCache[code].orEmpty()
                                state.copy(
                                    sharedBoardItemsCache = state.sharedBoardItemsCache + (code to (sharedItems + existing)),
                                    statusBanner = "Added $count library photo(s) to \"$boardTitle\""
                                )
                            }
                        }
                        .onFailure { t ->
                            reportActionError(t, "shared_checklists/$code/items", OperationType.WRITE)
                        }
                }
            }
        }
    }

    fun saveSharedItem(
        id: String = "",
        title: String,
        quantity: String,
        category: String,
        notes: String = "",
        imageBase64: String? = null,
        partyName: String = "",
        price: String = "",
        purchase: String = "",
        tags: String = "",
        piecesLeft: String = "",
        piecesLeftDate: String = "",
        piecesLeftHistory: List<PiecesLeftEntry>? = null,
        extraImagesBase64: List<String>? = null,
        sharedName: String? = null
    ) {
        val code = _uiState.value.activeSharedCode ?: return
        viewModelScope.launch {
            val existing = _uiState.value.activeSharedItems.firstOrNull { it.id == id }
            val rawPhotos = if (extraImagesBase64 != null) {
                listOfNotNull(imageBase64) + extraImagesBase64
            } else {
                listOf(imageBase64 ?: existing?.imageBase64 ?: "") + existing?.extraImagesBase64.orEmpty()
            }
            val fittedPhotos = withContext(Dispatchers.Default) {
                ImageUtils.fitPhotosForFirestoreBudget(rawPhotos)
            }
            val (resolvedPhoto, resolvedExtras) = ImageUtils.splitProductPhotos(fittedPhotos)
            val resolvedSharedName = (sharedName ?: existing?.sharedName.orEmpty()).trim()
            val resolvedTitle = title.trim().ifBlank {
                if (resolvedPhoto.isNotBlank()) "Photo Note" else resolvedSharedName.ifBlank { existing?.title.orEmpty() }
            }
            if (resolvedTitle.isBlank()) return@launch
            val finalizedHistory = finalizePiecesLeftHistory(
                existingHistory = piecesLeftHistory ?: existing?.piecesLeftHistory.orEmpty(),
                legacyPiecesLeft = if (piecesLeftHistory == null) existing?.piecesLeft.orEmpty() else "",
                legacyPiecesLeftDate = if (piecesLeftHistory == null) existing?.piecesLeftDate.orEmpty() else "",
                currentPiecesLeft = piecesLeft,
                currentPiecesLeftDate = piecesLeftDate
            )
            val (snapPieces, snapDate) = latestPiecesSnapshot(finalizedHistory, piecesLeft, piecesLeftDate)
            val resolvedOrderIndex = existing?.orderIndex ?: nextSharedOrderBase(category)
            val item = (existing ?: SharedChecklistItem()).copy(
                id = id,
                title = resolvedTitle,
                sharedName = resolvedSharedName,
                partyName = partyName,
                price = price,
                purchase = purchase,
                quantity = quantity,
                category = category,
                tags = tags,
                notes = notes,
                piecesLeft = snapPieces,
                piecesLeftDate = snapDate,
                piecesLeftHistory = finalizedHistory,
                imageBase64 = resolvedPhoto,
                extraImagesBase64 = resolvedExtras,
                orderIndex = resolvedOrderIndex
            )
            repository.upsertSharedItem(code, item)
                .onSuccess {
                    if (fittedPhotos.size > 1) {
                        _uiState.update { it.copy(statusBanner = "Product (${fittedPhotos.size} photos) synced to live board") }
                    } else if (resolvedPhoto.isNotBlank()) {
                        _uiState.update { it.copy(statusBanner = "Photo note synced to live board") }
                    }
                }
                .onFailure { t ->
                    reportActionError(t, "shared_checklists/$code/items", OperationType.WRITE)
                }
        }
    }

    fun saveMultipleSharedPhotos(
        photosBase64: List<String>,
        baseTitle: String,
        quantity: String,
        category: String,
        notes: String = "",
        photoTitles: List<String> = emptyList(),
        partyName: String = "",
        price: String = "",
        purchase: String = "",
        tags: String = "",
        piecesLeft: String = "",
        piecesLeftDate: String = "",
        piecesLeftHistory: List<PiecesLeftEntry>? = null,
        sharedName: String = "",
        saveAsSingleEntry: Boolean = false
    ) {
        val code = _uiState.value.activeSharedCode ?: return
        val validPhotos = photosBase64.map { it.trim() }.filter { it.isNotBlank() }
        if (validPhotos.isEmpty()) return
        val cleanCategory = category.trim().ifBlank {
            _uiState.value.activeSharedBoard?.categories?.firstOrNull()
                ?: _uiState.value.defaultSharedCategories.firstOrNull()
                ?: "General"
        }
        val cleanBaseTitle = baseTitle.trim()
        val cleanSharedName = sharedName.trim()
        val finalizedHistory = finalizePiecesLeftHistory(
            existingHistory = piecesLeftHistory.orEmpty(),
            legacyPiecesLeft = "",
            legacyPiecesLeftDate = "",
            currentPiecesLeft = piecesLeft,
            currentPiecesLeftDate = piecesLeftDate
        )
        val (snapPieces, snapDate) = latestPiecesSnapshot(finalizedHistory, piecesLeft, piecesLeftDate)
        val baseOrder = nextSharedOrderBase(cleanCategory)
        viewModelScope.launch {
            if (saveAsSingleEntry || validPhotos.size == 1) {
                val resolvedTitle = cleanBaseTitle.ifBlank {
                    photoTitles.firstOrNull { it.isNotBlank() }?.trim().orEmpty().ifBlank { "Photo Note" }
                }
                val fitted = withContext(Dispatchers.Default) {
                    ImageUtils.fitPhotosForFirestoreBudget(validPhotos)
                }
                val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(fitted)
                val singleProduct = SharedChecklistItem(
                    title = resolvedTitle,
                    sharedName = cleanSharedName,
                    partyName = partyName.trim(),
                    price = price.trim(),
                    purchase = purchase.trim(),
                    quantity = quantity.trim(),
                    category = cleanCategory,
                    tags = tags.trim(),
                    notes = notes.trim(),
                    piecesLeft = snapPieces,
                    piecesLeftDate = snapDate,
                    piecesLeftHistory = finalizedHistory,
                    imageBase64 = primaryImg,
                    extraImagesBase64 = extraImgs,
                    orderIndex = if (baseOrder > 0) baseOrder else 0
                )
                repository.addSharedPhotoNotes(code, listOf(singleProduct))
                    .onSuccess {
                        val banner = if (fitted.size > 1) {
                            "1 product with ${fitted.size} photos synced to live board"
                        } else {
                            "1 photo note synced to live board"
                        }
                        _uiState.update { it.copy(statusBanner = banner) }
                    }
                    .onFailure { t ->
                        reportActionError(t, "shared_checklists/$code/items", OperationType.WRITE)
                    }
            } else {
                val items = withContext(Dispatchers.Default) {
                    validPhotos.mapIndexed { idx, rawBase64 ->
                        val perPhotoName = photoTitles.getOrNull(idx)?.trim().orEmpty()
                        val resolvedTitle = when {
                            cleanBaseTitle.isNotBlank() -> "$cleanBaseTitle ${idx + 1}"
                            perPhotoName.isNotBlank() -> perPhotoName
                            else -> "Photo Note ${idx + 1}"
                        }
                        val resolvedSharedName = if (cleanSharedName.isNotBlank()) {
                            "$cleanSharedName ${idx + 1}"
                        } else {
                            ""
                        }
                        val fittedSingle = ImageUtils.fitPhotosForFirestoreBudget(listOf(rawBase64))
                            .firstOrNull()
                            .orEmpty()
                            .ifBlank { rawBase64 }
                        SharedChecklistItem(
                            title = resolvedTitle,
                            sharedName = resolvedSharedName,
                            partyName = partyName.trim(),
                            price = price.trim(),
                            purchase = purchase.trim(),
                            quantity = quantity.trim(),
                            category = cleanCategory,
                            tags = tags.trim(),
                            notes = notes.trim(),
                            piecesLeft = snapPieces,
                            piecesLeftDate = snapDate,
                            piecesLeftHistory = finalizedHistory,
                            imageBase64 = fittedSingle,
                            orderIndex = if (baseOrder > 0) baseOrder + idx else 0
                        )
                    }
                }
                repository.addSharedPhotoNotes(code, items)
                    .onSuccess { count ->
                        _uiState.update {
                            it.copy(statusBanner = "$count separate products synced to live board")
                        }
                    }
                    .onFailure { t ->
                        reportActionError(t, "shared_checklists/$code/items", OperationType.WRITE)
                    }
            }
        }
    }

    fun unselectAllSharedPhotos() {
        val code = _uiState.value.activeSharedCode?.trim()?.uppercase() ?: return
        val targetIds = _uiState.value.activeSharedItems
            .filter { it.imageBase64.isNotBlank() && it.isChecked }
            .map { it.id }
        if (targetIds.isEmpty()) return
        val targetSet = targetIds.toSet()
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val updatedItems = state.activeSharedItems.map { item ->
                if (item.id in targetSet) item.copy(isChecked = false, updatedAt = now) else item
            }
            state.copy(
                activeSharedItems = updatedItems,
                sharedBoardItemsCache = state.sharedBoardItemsCache + (code to updatedItems)
            )
        }
        viewModelScope.launch {
            repository.unmarkSharedItems(code, targetIds)
                .onFailure { t ->
                    reportActionError(t, "shared_checklists/$code/items", OperationType.UPDATE)
                }
        }
    }

    fun toggleSharedItem(item: SharedChecklistItem) {
        val code = _uiState.value.activeSharedCode?.trim()?.uppercase() ?: return
        val nextChecked = !item.isChecked
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val updatedItems = state.activeSharedItems.map {
                if (it.id == item.id) it.copy(isChecked = nextChecked, updatedAt = now) else it
            }
            state.copy(
                activeSharedItems = updatedItems,
                sharedBoardItemsCache = state.sharedBoardItemsCache + (code to updatedItems)
            )
        }
        viewModelScope.launch {
            repository.toggleSharedItemChecked(code, item.id, nextChecked)
                .onFailure { t ->
                    _uiState.update { state ->
                        val revertedItems = state.activeSharedItems.map {
                            if (it.id == item.id) it.copy(isChecked = item.isChecked) else it
                        }
                        state.copy(
                            activeSharedItems = revertedItems,
                            sharedBoardItemsCache = state.sharedBoardItemsCache + (code to revertedItems)
                        )
                    }
                    reportActionError(t, "shared_checklists/$code/items", OperationType.UPDATE)
                }
        }
    }

    fun unmarkAllInSharedCategory(category: String, itemIds: List<String>? = null) {
        val code = _uiState.value.activeSharedCode?.trim()?.uppercase() ?: return
        val cleanCat = category.trim()
        val idFilter = itemIds?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()
        val targetIds = _uiState.value.activeSharedItems
            .filter { item ->
                item.isChecked &&
                    item.category.equals(cleanCat, ignoreCase = true) &&
                    (idFilter == null || item.id in idFilter)
            }
            .map { it.id }
        if (targetIds.isEmpty()) return

        val targetSet = targetIds.toSet()
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val updatedItems = state.activeSharedItems.map { item ->
                if (item.id in targetSet) {
                    item.copy(isChecked = false, updatedAt = now)
                } else {
                    item
                }
            }
            state.copy(
                activeSharedItems = updatedItems,
                sharedBoardItemsCache = state.sharedBoardItemsCache + (code to updatedItems),
                statusBanner = "Unmarked ${targetIds.size} item(s) in \"$cleanCat\""
            )
        }
        viewModelScope.launch {
            repository.unmarkSharedItems(code, targetIds)
                .onFailure { t ->
                    reportActionError(t, "shared_checklists/$code/items", OperationType.UPDATE)
                }
        }
    }

    fun moveSharedItemsCategory(
        itemIds: List<String>,
        targetCategory: String,
        unmarkAfterMove: Boolean = false
    ) {
        val code = _uiState.value.activeSharedCode?.trim()?.uppercase() ?: return
        val cleanIds = itemIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val cleanCat = targetCategory.trim().take(100)
        if (cleanIds.isEmpty() || cleanCat.isEmpty()) return

        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val updatedItems = state.activeSharedItems.map { item ->
                if (item.id in cleanIds) {
                    item.copy(
                        category = cleanCat,
                        isChecked = if (unmarkAfterMove) false else item.isChecked,
                        updatedAt = now
                    )
                } else {
                    item
                }
            }
            val updatedBoard = state.activeSharedBoard?.let { board ->
                val nextCats = (board.categories + cleanCat)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                board.copy(categories = nextCats, updatedAt = now)
            }
            state.copy(
                activeSharedBoard = updatedBoard,
                activeSharedItems = updatedItems,
                sharedBoardItemsCache = state.sharedBoardItemsCache + (code to updatedItems),
                statusBanner = "Moved ${cleanIds.size} item(s) to \"$cleanCat\""
            )
        }
        viewModelScope.launch {
            repository.moveSharedItemsCategory(code, cleanIds.toList(), cleanCat, unmarkAfterMove)
                .onFailure { t ->
                    reportActionError(t, "shared_checklists/$code/items", OperationType.UPDATE)
                }
        }
    }

    fun moveSharedItemsToBoard(
        itemIds: List<String>,
        targetBoardCode: String,
        targetCategory: String? = null,
        unmarkAfterMove: Boolean = false
    ) {
        val sourceCode = _uiState.value.activeSharedCode?.trim()?.uppercase() ?: return
        val destCode = targetBoardCode.trim().uppercase()
        if (destCode.isEmpty() || destCode == sourceCode) return

        val cleanIds = itemIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (cleanIds.isEmpty()) return

        val snapshotItems = _uiState.value.activeSharedItems
        val itemsToMove = snapshotItems.filter { it.id in cleanIds }
        if (itemsToMove.isEmpty()) return

        val cleanTargetCat = targetCategory?.trim()?.take(100)?.takeIf { it.isNotEmpty() }
        val destBoard = _uiState.value.sharedChecklists.firstOrNull {
            it.shareCode.equals(destCode, ignoreCase = true)
        }
        val destTitle = destBoard?.title?.ifBlank { destCode } ?: destCode
        val now = System.currentTimeMillis()
        val movedPreviewCopies = itemsToMove.map { item ->
            item.copy(
                category = cleanTargetCat ?: item.category.ifBlank { "Supplies" },
                isChecked = if (unmarkAfterMove) false else item.isChecked,
                updatedAt = now
            )
        }

        _uiState.update { state ->
            val remainingSource = state.activeSharedItems.filterNot { it.id in cleanIds }
            val existingDestCache = state.sharedBoardItemsCache[destCode].orEmpty()
            val addedCats = movedPreviewCopies.map { it.category }.distinctBy { it.lowercase() }
            val updatedBoards = state.sharedChecklists.map { board ->
                if (board.shareCode.equals(destCode, ignoreCase = true)) {
                    board.copy(
                        categories = (board.categories + addedCats)
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .distinctBy { it.lowercase() },
                        updatedAt = now
                    )
                } else {
                    board
                }
            }
            state.copy(
                sharedChecklists = updatedBoards,
                activeSharedItems = remainingSource,
                sharedBoardItemsCache = state.sharedBoardItemsCache +
                    (sourceCode to remainingSource) +
                    (destCode to (movedPreviewCopies + existingDestCache)),
                statusBanner = "Moving ${itemsToMove.size} item(s) to \"$destTitle\"..."
            )
        }

        viewModelScope.launch {
            repository.moveSharedItemsToBoard(
                sourceShareCode = sourceCode,
                targetShareCode = destCode,
                items = itemsToMove,
                targetCategory = cleanTargetCat,
                unmarkAfterMove = unmarkAfterMove
            ).onSuccess { count ->
                _uiState.update { state ->
                    state.copy(statusBanner = "Moved $count item(s) to \"$destTitle\"")
                }
            }.onFailure { t ->
                _uiState.update { state ->
                    val restored = if (state.activeSharedCode.equals(sourceCode, ignoreCase = true)) {
                        snapshotItems
                    } else {
                        state.activeSharedItems
                    }
                    state.copy(
                        activeSharedItems = restored,
                        sharedBoardItemsCache = state.sharedBoardItemsCache + (sourceCode to snapshotItems)
                    )
                }
                reportActionError(t, "shared_checklists/$destCode/items", OperationType.WRITE)
            }
        }
    }

    fun createSharedBoardAndMoveItems(
        newBoardTitle: String,
        itemIds: List<String>,
        targetCategory: String? = null,
        unmarkAfterMove: Boolean = false
    ) {
        val cleanTitle = newBoardTitle.trim().take(120)
        val sourceCode = _uiState.value.activeSharedCode?.trim()?.uppercase() ?: return
        val cleanIds = itemIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (cleanTitle.isEmpty() || cleanIds.isEmpty()) return

        val snapshotItems = _uiState.value.activeSharedItems
        val itemsToMove = snapshotItems.filter { it.id in cleanIds }
        if (itemsToMove.isEmpty()) return

        val cleanTargetCat = targetCategory?.trim()?.take(100)?.takeIf { it.isNotEmpty() }
        val initialCats = DefaultSharedCategoryHelper.normalize(
            _uiState.value.defaultSharedCategories + listOfNotNull(cleanTargetCat) + itemsToMove.map { it.category }
        )

        viewModelScope.launch {
            repository.createSharedChecklist(cleanTitle, initialCategories = initialCats)
                .onSuccess { newCode ->
                    val now = System.currentTimeMillis()
                    val movedCopies = itemsToMove.map { item ->
                        item.copy(
                            category = cleanTargetCat ?: item.category.ifBlank { "Supplies" },
                            isChecked = if (unmarkAfterMove) false else item.isChecked,
                            updatedAt = now
                        )
                    }
                    _uiState.update { state ->
                        val remainingSource = state.activeSharedItems.filterNot { it.id in cleanIds }
                        state.copy(
                            activeSharedItems = remainingSource,
                            sharedBoardItemsCache = state.sharedBoardItemsCache +
                                (sourceCode to remainingSource) +
                                (newCode to movedCopies)
                        )
                    }
                    repository.moveSharedItemsToBoard(
                        sourceShareCode = sourceCode,
                        targetShareCode = newCode,
                        items = itemsToMove,
                        targetCategory = cleanTargetCat,
                        unmarkAfterMove = unmarkAfterMove
                    ).onSuccess { count ->
                        _uiState.update {
                            it.copy(statusBanner = "Moved $count item(s) to new board \"$cleanTitle\"")
                        }
                    }.onFailure { t ->
                        _uiState.update { state ->
                            val restored = if (state.activeSharedCode.equals(sourceCode, ignoreCase = true)) {
                                snapshotItems
                            } else {
                                state.activeSharedItems
                            }
                            state.copy(
                                activeSharedItems = restored,
                                sharedBoardItemsCache = state.sharedBoardItemsCache + (sourceCode to snapshotItems)
                            )
                        }
                        reportActionError(t, "shared_checklists/$newCode/items", OperationType.WRITE)
                    }
                }
                .onFailure { t ->
                    reportActionError(t, "shared_checklists", OperationType.CREATE)
                }
        }
    }

    fun deleteSharedItem(itemId: String) {
        val code = _uiState.value.activeSharedCode ?: return
        viewModelScope.launch {
            repository.deleteSharedItem(code, itemId)
                .onFailure { t ->
                    reportActionError(t, "shared_checklists/$code/items/$itemId", OperationType.DELETE)
                }
        }
    }

    fun renameSharedCategory(oldName: String, newName: String) {
        val code = _uiState.value.activeSharedCode ?: return
        val trimmedOld = oldName.trim()
        val trimmedNew = newName.trim().take(100)
        if (trimmedNew.isEmpty() || trimmedOld == trimmedNew) return
        _uiState.update { state ->
            val currentBoard = state.activeSharedBoard
            val updatedBoard = currentBoard?.copy(
                categories = currentBoard.categories
                    .map { if (it.trim().equals(trimmedOld, ignoreCase = true)) trimmedNew else it.trim() }
                    .let { if (it.none { c -> c.equals(trimmedNew, ignoreCase = true) }) it + trimmedNew else it }
                    .distinctBy { it.lowercase() }
            )
            state.copy(
                activeSharedBoard = updatedBoard,
                activeSharedItems = state.activeSharedItems.map { item ->
                    if (item.category.trim().equals(trimmedOld, ignoreCase = true)) {
                        item.copy(category = trimmedNew)
                    } else item
                },
                statusBanner = "Shared category renamed to \"$trimmedNew\""
            )
        }
        if (FirebaseAuth.getInstance().currentUser != null) {
            viewModelScope.launch {
                repository.renameSharedCategory(code, trimmedOld, trimmedNew)
                    .onFailure { t ->
                        reportActionError(t, "shared_checklists/$code", OperationType.UPDATE)
                    }
            }
        }
    }

    fun addSharedCategory(name: String) {
        val code = _uiState.value.activeSharedCode ?: return
        val board = _uiState.value.activeSharedBoard ?: return
        val trimmed = name.trim().take(100)
        if (trimmed.isEmpty()) return
        val nextCats = (board.categories + trimmed)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
        _uiState.update { state ->
            state.copy(
                activeSharedBoard = state.activeSharedBoard?.copy(categories = nextCats),
                statusBanner = "Shared category \"$trimmed\" added"
            )
        }
        if (FirebaseAuth.getInstance().currentUser != null) {
            viewModelScope.launch {
                repository.updateSharedCategories(code, nextCats)
                    .onFailure { t ->
                        reportActionError(t, "shared_checklists/$code", OperationType.UPDATE)
                    }
            }
        }
    }

    fun setSharedChecklistSortOption(option: ChecklistSortOption) {
        updateSortPreference(SortFieldKey.SHARED_CATEGORY) { it.copy(sharedChecklistSortOption = option) }
        val code = _uiState.value.activeSharedCode ?: return
        val board = _uiState.value.activeSharedBoard ?: return
        if (option == ChecklistSortOption.CUSTOM_ORDER) return
        val sortedCats = visibleSharedCategories()
        if (sortedCats.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                activeSharedBoard = state.activeSharedBoard?.let { current ->
                    if (current.shareCode.equals(code, ignoreCase = true)) current.copy(categories = sortedCats) else current
                }
            )
        }
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid != null && (board.ownerId == uid || board.memberIds.contains(uid))) {
            viewModelScope.launch {
                repository.updateSharedCategories(code, sortedCats)
            }
        }
    }

    fun setSharedItemSortOption(option: ChecklistItemSortOption) {
        updateSortPreference(SortFieldKey.SHARED_ITEM) { it.copy(sharedItemSortOption = option) }
    }

    private fun nextSharedOrderBase(category: String): Int {
        val maxExisting = _uiState.value.activeSharedItems
            .filter { it.category.equals(category.trim(), ignoreCase = true) }
            .maxOfOrNull { it.orderIndex } ?: 0
        return if (maxExisting > 0) maxExisting + 1 else 0
    }

    fun reorderSharedCategoryItems(categoryName: String, orderedItems: List<SharedChecklistItem>) {
        val code = _uiState.value.activeSharedCode ?: return
        if (orderedItems.isEmpty()) return
        val orderById = orderedItems.withIndex().associate { (idx, item) -> item.id to (idx + 1) }
        val now = System.currentTimeMillis()
        updateSortPreference(SortFieldKey.SHARED_ITEM) {
            it.copy(sharedItemSortOption = ChecklistItemSortOption.SAVED_ORDER)
        }
        _uiState.update { state ->
            state.copy(
                sharedItemSortOption = ChecklistItemSortOption.SAVED_ORDER,
                activeSharedItems = state.activeSharedItems.map { item ->
                    val nextOrder = orderById[item.id]
                    if (nextOrder != null) item.copy(orderIndex = nextOrder, updatedAt = now) else item
                }
            )
        }
        viewModelScope.launch {
            repository.reorderSharedChecklistItems(code, orderedItems.map { it.id })
                .onSuccess {
                    _uiState.update { it.copy(statusBanner = "Saved item order in \"$categoryName\"") }
                }
                .onFailure { t ->
                    reportActionError(t, "shared_checklists/$code/items", OperationType.UPDATE)
                }
        }
    }

    fun visibleSharedCategories(): List<String> {
        val board = _uiState.value.activeSharedBoard
        val items = _uiState.value.activeSharedItems
        val combined = ((board?.categories ?: emptyList()) + items.map { it.category })
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.getDefault()) }
        val customOrderMap = (board?.categories ?: emptyList())
            .map { it.trim().lowercase(Locale.getDefault()) }
            .withIndex()
            .associate { (idx, name) -> name to idx }
        return CategorySortHelper.sortCategories(
            categories = combined,
            sortOption = _uiState.value.sharedChecklistSortOption,
            totalCountOf = { cat -> items.count { it.category.equals(cat, ignoreCase = true) } },
            pendingCountOf = { cat -> items.count { it.category.equals(cat, ignoreCase = true) && !it.isChecked } },
            customOrderIndexOf = { cat -> customOrderMap[cat.trim().lowercase(Locale.getDefault())] ?: Int.MAX_VALUE }
        )
    }

    fun moveSharedCategory(categoryName: String, direction: Int) {
        val code = _uiState.value.activeSharedCode ?: return
        val board = _uiState.value.activeSharedBoard ?: return
        val current = visibleSharedCategories().toMutableList()
        val idx = current.indexOfFirst { it.equals(categoryName.trim(), ignoreCase = true) }
        if (idx == -1) return
        val target = (idx + direction).coerceIn(0, current.lastIndex)
        if (target == idx) return
        val moved = current.removeAt(idx)
        current.add(target, moved)

        updateSortPreference(SortFieldKey.SHARED_CATEGORY) {
            it.copy(sharedChecklistSortOption = ChecklistSortOption.CUSTOM_ORDER)
        }
        _uiState.update { state ->
            state.copy(
                sharedChecklistSortOption = ChecklistSortOption.CUSTOM_ORDER,
                activeSharedBoard = board.copy(categories = current)
            )
        }
        viewModelScope.launch {
            repository.updateSharedCategories(code, current)
                .onFailure { t ->
                    reportActionError(t, "shared_checklists/$code", OperationType.UPDATE)
                }
        }
    }

    fun deleteSharedCategory(categoryName: String, moveItemsTo: String? = null) {
        val code = _uiState.value.activeSharedCode ?: return
        val trimmed = categoryName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.deleteSharedCategory(code, trimmed, moveItemsTo)
                .onSuccess {
                    val msg = if (moveItemsTo != null) {
                        "Removed \"$trimmed\" (items moved to \"$moveItemsTo\")"
                    } else {
                        "Shared category \"$trimmed\" removed"
                    }
                    _uiState.update { it.copy(statusBanner = msg) }
                }
                .onFailure { t ->
                    reportActionError(t, "shared_checklists/$code", OperationType.UPDATE)
                }
        }
    }

    fun setDefaultSharedCategories(
        categories: List<String>,
        statusMessage: String? = "Default Live Board categories saved"
    ) {
        val cleaned = DefaultSharedCategoryHelper.normalize(categories)
        updateSortPreference(SortFieldKey.DEFAULT_SHARED_CATEGORIES) {
            it.copy(
                defaultSharedCategories = cleaned,
                hasCustomDefaultSharedCategories = true
            )
        }
        if (!statusMessage.isNullOrBlank()) {
            _uiState.update { it.copy(statusBanner = statusMessage) }
        }
    }

    fun addDefaultSharedCategory(name: String) {
        val next = DefaultSharedCategoryHelper.add(_uiState.value.defaultSharedCategories, name)
        setDefaultSharedCategories(next, statusMessage = "Default category \"${name.trim()}\" added")
    }

    fun renameDefaultSharedCategory(oldName: String, newName: String) {
        val next = DefaultSharedCategoryHelper.rename(_uiState.value.defaultSharedCategories, oldName, newName)
        setDefaultSharedCategories(next, statusMessage = "Default category renamed to \"${newName.trim()}\"")
    }

    fun deleteDefaultSharedCategory(name: String) {
        val next = DefaultSharedCategoryHelper.remove(_uiState.value.defaultSharedCategories, name)
        setDefaultSharedCategories(next, statusMessage = "Default category \"${name.trim()}\" removed")
    }

    fun moveDefaultSharedCategory(name: String, direction: Int) {
        val next = DefaultSharedCategoryHelper.move(_uiState.value.defaultSharedCategories, name, direction)
        setDefaultSharedCategories(next, statusMessage = null)
    }

    fun sortDefaultSharedCategoriesAtoZ() {
        val next = DefaultSharedCategoryHelper.normalize(_uiState.value.defaultSharedCategories)
            .sortedWith { a, b -> CategorySortHelper.compareNaturally(a, b) }
        setDefaultSharedCategories(next, statusMessage = "Default categories sorted A → Z")
    }

    fun resetDefaultSharedCategories() {
        updateSortPreference(SortFieldKey.DEFAULT_SHARED_CATEGORIES) {
            it.copy(
                defaultSharedCategories = DEFAULT_SHARED_BOARD_CATEGORIES,
                hasCustomDefaultSharedCategories = false
            )
        }
        _uiState.update { it.copy(statusBanner = "Reset default Live Board categories") }
    }

    fun saveActiveBoardCategoriesAsDefault() {
        val boardCategories = visibleSharedCategories()
        setDefaultSharedCategories(
            boardCategories,
            statusMessage = "Saved current board categories as default (${boardCategories.size})"
        )
    }

    fun applyDefaultCategoriesToActiveBoard(replaceEmptyCategories: Boolean = true) {
        val code = _uiState.value.activeSharedCode ?: return
        val board = _uiState.value.activeSharedBoard ?: return
        val itemCategoriesLower = _uiState.value.activeSharedItems
            .map { it.category.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()
        val updatedCats = DefaultSharedCategoryHelper.applyDefaultsToBoardCategories(
            currentBoardCategories = visibleSharedCategories(),
            categoriesWithItemsLower = itemCategoriesLower,
            newDefaults = _uiState.value.defaultSharedCategories,
            replaceEmptyCategories = replaceEmptyCategories
        )
        _uiState.update { state ->
            state.copy(
                activeSharedBoard = board.copy(categories = updatedCats),
                sharedChecklists = state.sharedChecklists.map { b ->
                    if (b.shareCode.equals(code, ignoreCase = true)) b.copy(categories = updatedCats) else b
                },
                statusBanner = "Applied default categories to \"${board.title}\""
            )
        }
        if (FirebaseAuth.getInstance().currentUser != null) {
            viewModelScope.launch {
                repository.updateSharedCategories(code, updatedCats)
                    .onFailure { t ->
                        reportActionError(t, "shared_checklists/$code", OperationType.UPDATE)
                    }
            }
        }
    }

    fun renameSharedBoard(shareCode: String, newTitle: String) {
        val code = shareCode.trim().uppercase()
        val cleanTitle = newTitle.trim().take(120)
        if (code.isBlank() || cleanTitle.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                sharedChecklists = state.sharedChecklists.map { board ->
                    if (board.shareCode.equals(code, ignoreCase = true)) board.copy(title = cleanTitle) else board
                },
                activeSharedBoard = if (state.activeSharedBoard?.shareCode.equals(code, ignoreCase = true)) {
                    state.activeSharedBoard?.copy(title = cleanTitle)
                } else {
                    state.activeSharedBoard
                }
            )
        }
        viewModelScope.launch {
            repository.renameSharedChecklist(code, cleanTitle)
                .onSuccess {
                    _uiState.update { it.copy(statusBanner = "Board renamed to \"$cleanTitle\"") }
                }
                .onFailure { t ->
                    reportActionError(t, "shared_checklists/$code", OperationType.UPDATE)
                }
        }
    }

    fun deleteSharedBoard(shareCode: String) {
        val code = shareCode.trim().uppercase()
        if (code.isBlank()) return
        val remaining = _uiState.value.sharedChecklists.filterNot {
            it.shareCode.equals(code, ignoreCase = true)
        }
        val wasActive = _uiState.value.activeSharedCode.equals(code, ignoreCase = true)
        _uiState.update { it.copy(sharedChecklists = remaining) }
        if (wasActive) {
            selectSharedChecklist(remaining.firstOrNull()?.shareCode)
        }
        viewModelScope.launch {
            repository.deleteSharedChecklist(code)
                .onSuccess {
                    _uiState.update { it.copy(statusBanner = "Live board removed") }
                }
                .onFailure { t ->
                    reportActionError(t, "shared_checklists/$code", OperationType.DELETE)
                }
        }
    }

    fun moveSharedBoard(shareCode: String, direction: Int) {
        val currentList = sortedSharedBoards(_uiState.value.sharedChecklists, _uiState.value.sharedBoardSortOption)
            .toMutableList()
        val index = currentList.indexOfFirst { it.shareCode.equals(shareCode, ignoreCase = true) }
        if (index == -1) return
        val targetIndex = (index + direction).coerceIn(0, currentList.lastIndex)
        if (targetIndex == index) return
        val moved = currentList.removeAt(index)
        currentList.add(targetIndex, moved)
        val reindexed = currentList.mapIndexed { idx, board ->
            board.copy(sortOrder = idx + 1)
        }
        updateSortPreference(SortFieldKey.SHARED_BOARD) {
            it.copy(sharedBoardSortOption = ChecklistSortOption.CUSTOM_ORDER)
        }
        _uiState.update {
            it.copy(
                sharedChecklists = reindexed,
                sharedBoardSortOption = ChecklistSortOption.CUSTOM_ORDER
            )
        }
        viewModelScope.launch {
            repository.reorderSharedChecklists(reindexed.map { it.shareCode })
                .onSuccess {
                    repository.syncPublicBoardsDirectory(reindexed)
                }
                .onFailure { t ->
                    reportActionError(t, "shared_checklists", OperationType.UPDATE)
                }
        }
    }

    // --- BILLS & BILL ARTICLE THUMBNAILS ---
    fun loadAllBillArticles(
        bills: List<ShopBill> = _uiState.value.bills,
        force: Boolean = false,
        forceServer: Boolean = false
    ) {
        if (FirebaseAuth.getInstance().currentUser == null) return
        if (bills.isEmpty()) {
            billArticlesJob?.cancel()
            _uiState.update {
                it.copy(
                    billArticlesByBillId = emptyMap(),
                    isLoadingBills = activeBillArticleWriteIds.isNotEmpty()
                )
            }
            return
        }
        val stateSnapshot = _uiState.value
        val billsToFetch = if (force) {
            bills.filter { it.id !in activeBillArticleWriteIds }
        } else {
            bills.filter {
                it.id !in activeBillArticleWriteIds &&
                    !stateSnapshot.billArticlesByBillId.containsKey(it.id)
            }
        }
        if (billsToFetch.isEmpty()) {
            val validIds = bills.map { it.id }.toSet()
            _uiState.update { state ->
                val pruned = state.billArticlesByBillId.filterKeys {
                    it in validIds || it in activeBillArticleWriteIds
                }
                state.copy(
                    billArticlesByBillId = pruned,
                    isLoadingBills = activeBillArticleWriteIds.isNotEmpty()
                )
            }
            return
        }
        billArticlesJob?.cancel()
        billArticlesJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingBills = true) }
            repository.fetchAllBillArticles(billsToFetch, forceServer = forceServer)
                .onSuccess { fetched ->
                    _uiState.update { state ->
                        val merged = state.billArticlesByBillId.toMutableMap()
                        val validIds = state.bills.map { it.id }.toSet()
                        merged.keys.retainAll { it in validIds || it in activeBillArticleWriteIds }
                        fetched.forEach { (billId, list) ->
                            if (billId !in activeBillArticleWriteIds) {
                                val existing = state.billArticlesByBillId[billId]
                                if (force || existing.isNullOrEmpty() || list.isNotEmpty()) {
                                    merged[billId] = list
                                }
                            }
                        }
                        state.copy(
                            billArticlesByBillId = merged,
                            isLoadingBills = activeBillArticleWriteIds.isNotEmpty()
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(isLoadingBills = activeBillArticleWriteIds.isNotEmpty())
                    }
                }
        }
    }

    private fun prepareArticlesForFirestoreUpload(
        billId: String,
        articles: List<BillArticlePhoto>,
        defaultPartyName: String,
        defaultCategory: String,
        baseSort: Int
    ): List<BillArticlePhoto> {
        val expanded = mutableListOf<BillArticlePhoto>()
        articles.forEachIndexed { rawIdx, art ->
            val resolvedParty = art.partyName.ifBlank { defaultPartyName }
            val resolvedCat = art.category.ifBlank { defaultCategory }
            val baseTitle = art.title.trim().ifBlank {
                if (art.isBillPage) "Bill Page ${rawIdx + 1}" else "Article ${rawIdx + 1}"
            }
            val groups = ImageUtils.splitIntoBudgetedGroups(
                photos = art.allImagesBase64(),
                maxPhotosPerGroup = 10,
                maxTotalBase64Chars = 620_000
            )
            if (groups.isEmpty()) {
                expanded.add(
                    art.copy(
                        billId = billId,
                        partyName = resolvedParty,
                        category = resolvedCat,
                        title = baseTitle
                    )
                )
            } else {
                groups.forEachIndexed { groupIdx, groupImgs ->
                    val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(groupImgs)
                    val partTitle = if (groups.size > 1) {
                        "$baseTitle (${groupIdx + 1}/${groups.size})"
                    } else {
                        baseTitle
                    }
                    expanded.add(
                        art.copy(
                            billId = billId,
                            partyName = resolvedParty,
                            category = resolvedCat,
                            title = partTitle,
                            imageBase64 = primaryImg,
                            extraImagesBase64 = extraImgs
                        )
                    )
                }
            }
        }
        return expanded.map { art ->
            val order = if (expanded.size == articles.size && art.sortOrder > 0) {
                art.sortOrder
            } else {
                0
            }
            art.copy(sortOrder = order)
        }
    }

    fun saveBillWithArticles(
        billId: String = "",
        title: String,
        partyName: String,
        category: String,
        billNumber: String,
        billDate: String,
        totalAmount: String,
        tags: String,
        notes: String,
        billImageBase64: String,
        newArticles: List<BillArticlePhoto> = emptyList(),
        onSaved: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val resolvedBillId = billId.ifBlank { UUID.randomUUID().toString() }
            activeBillArticleWriteIds.add(resolvedBillId)
            _uiState.update { it.copy(isLoadingBills = true) }
            try {
                val existing = _uiState.value.bills.firstOrNull { it.id == resolvedBillId }
                val cleanCategory = category.trim().ifBlank { "Suits" }
                val resolvedTitle = title.trim().ifBlank {
                    if (billNumber.isNotBlank()) "Bill #${billNumber.trim()}"
                    else partyName.trim().ifBlank { "$cleanCategory Bill" }
                }
                val fittedBillImg = withContext(Dispatchers.Default) {
                    if (billImageBase64.isBlank()) {
                        ""
                    } else {
                        ImageUtils.fitPhotosForFirestoreBudget(
                            listOf(billImageBase64),
                            maxTotalBase64Chars = 650_000
                        ).firstOrNull().orEmpty()
                    }
                }
                val bill = (existing ?: ShopBill()).copy(
                    id = resolvedBillId,
                    title = resolvedTitle,
                    partyName = partyName.trim(),
                    category = cleanCategory,
                    billNumber = billNumber.trim(),
                    billDate = billDate.trim(),
                    totalAmount = totalAmount.trim(),
                    tags = tags.trim(),
                    notes = notes.trim(),
                    billImageBase64 = fittedBillImg
                )
                repository.upsertBill(bill)
                    .onSuccess { savedBillId ->
                        if (newArticles.isNotEmpty()) {
                            val existingList = _uiState.value.billArticlesByBillId[savedBillId].orEmpty()
                            val baseSort = maxOf(existingList.maxOfOrNull { it.sortOrder } ?: 0, existingList.size)
                            val prepared = withContext(Dispatchers.Default) {
                                prepareArticlesForFirestoreUpload(
                                    billId = savedBillId,
                                    articles = newArticles,
                                    defaultPartyName = partyName.trim(),
                                    defaultCategory = cleanCategory,
                                    baseSort = baseSort
                                )
                            }
                            repository.addBillArticles(savedBillId, prepared)
                                .onSuccess { addedArticles ->
                                    _uiState.update { state ->
                                        val prev = state.billArticlesByBillId[savedBillId].orEmpty()
                                        state.copy(
                                            billArticlesByBillId = state.billArticlesByBillId + (savedBillId to (prev + addedArticles)),
                                            statusBanner = "Bill & ${addedArticles.size} article photo(s) saved"
                                        )
                                    }
                                }
                                .onFailure { t ->
                                    reportActionError(t, "users/self/bills/$savedBillId/articles")
                                }
                        } else {
                            _uiState.update { it.copy(statusBanner = "Bill saved under \"$cleanCategory\"") }
                        }
                        onSaved(savedBillId)
                    }
                    .onFailure { t ->
                        reportActionError(t, "users/self/bills")
                    }
            } finally {
                activeBillArticleWriteIds.remove(resolvedBillId)
                _uiState.update { it.copy(isLoadingBills = activeBillArticleWriteIds.isNotEmpty()) }
            }
        }
    }

    fun addArticlesToBill(
        billId: String,
        articles: List<BillArticlePhoto>,
        onDone: () -> Unit = {}
    ) {
        if (billId.isBlank() || articles.isEmpty()) return
        val parentBill = _uiState.value.bills.firstOrNull { it.id == billId }
        val existingList = _uiState.value.billArticlesByBillId[billId].orEmpty()
        val baseSort = maxOf(existingList.maxOfOrNull { it.sortOrder } ?: 0, existingList.size)
        viewModelScope.launch {
            activeBillArticleWriteIds.add(billId)
            _uiState.update { it.copy(isLoadingBills = true) }
            try {
                val prepared = withContext(Dispatchers.Default) {
                    prepareArticlesForFirestoreUpload(
                        billId = billId,
                        articles = articles,
                        defaultPartyName = parentBill?.partyName.orEmpty(),
                        defaultCategory = parentBill?.category ?: "Suits",
                        baseSort = baseSort
                    )
                }
                repository.addBillArticles(billId, prepared)
                    .onSuccess { saved ->
                        _uiState.update { state ->
                            val prev = state.billArticlesByBillId[billId].orEmpty()
                            state.copy(
                                billArticlesByBillId = state.billArticlesByBillId + (billId to (prev + saved)),
                                statusBanner = "Added ${saved.size} article(s) to bill"
                            )
                        }
                        onDone()
                    }
                    .onFailure { t ->
                        reportActionError(t, "users/self/bills/$billId/articles")
                    }
            } finally {
                activeBillArticleWriteIds.remove(billId)
                _uiState.update { it.copy(isLoadingBills = activeBillArticleWriteIds.isNotEmpty()) }
            }
        }
    }

    fun reorderBillArticles(billId: String, orderedArticles: List<BillArticlePhoto>) {
        if (billId.isBlank() || orderedArticles.isEmpty()) return
        val updatedList = orderedArticles.mapIndexed { idx, art ->
            art.copy(billId = billId, sortOrder = idx + 1)
        }
        updateSortPreference(SortFieldKey.BILL_ARTICLE) {
            it.copy(billArticleSortOption = ChecklistItemSortOption.SAVED_ORDER)
        }
        _uiState.update { state ->
            state.copy(
                billArticlesByBillId = state.billArticlesByBillId + (billId to updatedList),
                billArticleSortOption = ChecklistItemSortOption.SAVED_ORDER,
                statusBanner = "Article order updated"
            )
        }
        viewModelScope.launch {
            repository.reorderBillArticles(billId, updatedList.map { it.id })
                .onFailure { t ->
                    reportActionError(t, "users/self/bills/$billId/articles")
                }
        }
    }

    fun upsertBillArticle(billId: String, article: BillArticlePhoto) {
        if (billId.isBlank()) return
        viewModelScope.launch {
            activeBillArticleWriteIds.add(billId)
            _uiState.update { it.copy(isLoadingBills = true) }
            try {
                val fittedArticle = withContext(Dispatchers.Default) {
                    val fitted = ImageUtils.fitPhotosForFirestoreBudget(article.allImagesBase64())
                    val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(fitted)
                    article.copy(
                        billId = billId,
                        imageBase64 = primaryImg,
                        extraImagesBase64 = extraImgs
                    )
                }
                repository.upsertBillArticle(billId, fittedArticle)
                    .onSuccess { saved ->
                        _uiState.update { state ->
                            val prev = state.billArticlesByBillId[billId].orEmpty()
                            val exists = prev.any { it.id == saved.id }
                            val updatedList = if (exists) {
                                prev.map { if (it.id == saved.id) saved else it }
                            } else {
                                prev + saved
                            }
                            state.copy(
                                billArticlesByBillId = state.billArticlesByBillId + (billId to updatedList),
                                statusBanner = "Article details updated"
                            )
                        }
                    }
                    .onFailure { t ->
                        reportActionError(t, "users/self/bills/$billId/articles")
                    }
            } finally {
                activeBillArticleWriteIds.remove(billId)
                _uiState.update { it.copy(isLoadingBills = activeBillArticleWriteIds.isNotEmpty()) }
            }
        }
    }

    fun deleteBillArticle(billId: String, articleId: String) {
        if (billId.isBlank() || articleId.isBlank()) return
        viewModelScope.launch {
            activeBillArticleWriteIds.add(billId)
            try {
                repository.deleteBillArticle(billId, articleId)
                    .onSuccess {
                        _uiState.update { state ->
                            val prev = state.billArticlesByBillId[billId].orEmpty()
                            state.copy(
                                billArticlesByBillId = state.billArticlesByBillId + (billId to prev.filterNot { it.id == articleId }),
                                statusBanner = "Article removed from bill"
                            )
                        }
                    }
                    .onFailure { t ->
                        reportActionError(t, "users/self/bills/$billId/articles")
                    }
            } finally {
                activeBillArticleWriteIds.remove(billId)
            }
        }
    }

    fun deleteBill(billId: String) {
        if (billId.isBlank()) return
        viewModelScope.launch {
            repository.deleteBill(billId)
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            billArticlesByBillId = state.billArticlesByBillId - billId,
                            statusBanner = "Bill deleted"
                        )
                    }
                }
                .onFailure { t ->
                    reportActionError(t, "users/self/bills/$billId")
                }
        }
    }

    // --- BILL CATEGORY ORGANIZATION ---
    fun setBillCategorySortOption(option: ChecklistSortOption) {
        updateSortPreference(SortFieldKey.BILL_CATEGORY) { it.copy(billCategorySortOption = option) }
    }

    fun visibleBillCategories(state: ShopKeepUiState = _uiState.value): List<String> {
        val custom = state.customBillCategories
        val hiddenNames = custom.filter { it.isHidden }
            .map { it.name.trim().lowercase(Locale.getDefault()) }
            .toSet()
        val activeCustomNames = custom.filter { !it.isHidden }.map { it.name }
        val billCategoryNames = state.bills.map { it.category }

        val combined = (defaultBillCategories.filter {
            it.trim().lowercase(Locale.getDefault()) !in hiddenNames
        } + activeCustomNames + billCategoryNames)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.getDefault()) }

        val explicitOrderMap = custom
            .filter { !it.isHidden && it.sortOrder > 0 }
            .associate { it.name.trim().lowercase(Locale.getDefault()) to it.sortOrder }

        val hasExplicitOrder = explicitOrderMap.isNotEmpty()
        return CategorySortHelper.sortCategories(
            categories = combined,
            sortOption = state.billCategorySortOption,
            totalCountOf = { cat -> state.bills.count { it.category.equals(cat, ignoreCase = true) } },
            pendingCountOf = { cat -> state.bills.count { it.category.equals(cat, ignoreCase = true) } },
            customOrderIndexOf = { cat ->
                val key = cat.trim().lowercase(Locale.getDefault())
                explicitOrderMap[key] ?: run {
                    val defaultIdx = defaultBillCategories.indexOfFirst { it.equals(cat, ignoreCase = true) }
                    if (defaultIdx >= 0) {
                        if (hasExplicitOrder) 10_000 + defaultIdx else defaultIdx + 1
                    } else {
                        20_000
                    }
                }
            }
        )
    }

    fun moveBillCategory(categoryName: String, direction: Int) {
        val current = visibleBillCategories().toMutableList()
        val idx = current.indexOfFirst { it.equals(categoryName.trim(), ignoreCase = true) }
        if (idx == -1) return
        val target = (idx + direction).coerceIn(0, current.lastIndex)
        if (target == idx) return
        val moved = current.removeAt(idx)
        current.add(target, moved)

        updateSortPreference(SortFieldKey.BILL_CATEGORY) {
            it.copy(billCategorySortOption = ChecklistSortOption.CUSTOM_ORDER)
        }
        _uiState.update { state ->
            val existingByLower = state.customBillCategories.associateBy { it.name.trim().lowercase() }
            val updatedCats = current.mapIndexed { i, name ->
                val prev = existingByLower[name.lowercase()]
                (prev ?: BillCategory(name = name, isHidden = false)).copy(sortOrder = i + 1)
            } + state.customBillCategories.filter { it.isHidden }
            state.copy(
                billCategorySortOption = ChecklistSortOption.CUSTOM_ORDER,
                customBillCategories = updatedCats
            )
        }
        viewModelScope.launch {
            repository.reorderBillCategories(current)
                .onFailure { t ->
                    reportActionError(t, "users/self/bill_categories")
                }
        }
    }

    fun addBillCategory(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        _uiState.update { state ->
            val exists = state.customBillCategories.any {
                !it.isHidden && it.name.equals(trimmed, ignoreCase = true)
            }
            if (exists) state else state.copy(
                customBillCategories = state.customBillCategories.filterNot {
                    it.isHidden && it.name.equals(trimmed, ignoreCase = true)
                } + BillCategory(name = trimmed, isHidden = false)
            )
        }
        viewModelScope.launch {
            repository.upsertBillCategory(BillCategory(name = trimmed, isHidden = false))
                .onSuccess { _uiState.update { it.copy(statusBanner = "Bill category \"$trimmed\" added") } }
                .onFailure { t ->
                    reportActionError(t, "users/self/bill_categories")
                }
        }
    }

    fun renameBillCategory(oldName: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || trimmed == oldName.trim()) return
        val isDefault = defaultBillCategories.any { it.equals(oldName.trim(), ignoreCase = true) }
        viewModelScope.launch {
            repository.renameBillCategory(oldName, trimmed, isDefault)
                .onSuccess {
                    _uiState.update { state ->
                        val updatedMap = state.billArticlesByBillId.mapValues { (_, list) ->
                            list.map { art ->
                                if (art.category.equals(oldName.trim(), ignoreCase = true)) {
                                    art.copy(category = trimmed)
                                } else art
                            }
                        }
                        state.copy(
                            billArticlesByBillId = updatedMap,
                            statusBanner = "Bill category renamed to \"$trimmed\""
                        )
                    }
                }
                .onFailure { t ->
                    reportActionError(t, "users/self/bill_categories")
                }
        }
    }

    fun deleteBillCategory(categoryName: String, moveBillsTo: String? = null) {
        val trimmed = categoryName.trim()
        if (trimmed.isEmpty()) return
        val isDefault = defaultBillCategories.any { it.equals(trimmed, ignoreCase = true) }
        viewModelScope.launch {
            repository.deleteBillCategory(trimmed, isDefault, moveBillsTo)
                .onSuccess {
                    val msg = if (moveBillsTo != null) {
                        "Removed \"$trimmed\" (bills moved to \"$moveBillsTo\")"
                    } else {
                        "Bill category \"$trimmed\" removed"
                    }
                    _uiState.update { it.copy(statusBanner = msg) }
                }
                .onFailure { t ->
                    reportActionError(t, "users/self/bill_categories")
                }
        }
    }

    fun moveBillToCategory(billId: String, targetCategory: String) {
        val trimmedTarget = targetCategory.trim()
        if (billId.isBlank() || trimmedTarget.isEmpty()) return
        val prevBill = _uiState.value.bills.firstOrNull { it.id == billId }
        val prevCat = prevBill?.category.orEmpty()
        _uiState.update { state ->
            val updatedBills = state.bills.map { b ->
                if (b.id == billId) b.copy(category = trimmedTarget) else b
            }
            val updatedArts = state.billArticlesByBillId[billId]?.map { art ->
                if (art.category.isBlank() || art.category.equals(prevCat, ignoreCase = true)) {
                    art.copy(category = trimmedTarget)
                } else art
            }
            state.copy(
                bills = updatedBills,
                billArticlesByBillId = if (updatedArts != null) {
                    state.billArticlesByBillId + (billId to updatedArts)
                } else {
                    state.billArticlesByBillId
                },
                statusBanner = "Moved bill to \"$trimmedTarget\""
            )
        }
        viewModelScope.launch {
            repository.moveBillToCategory(billId, trimmedTarget)
                .onFailure { t ->
                    reportActionError(t, "users/self/bills/$billId")
                }
        }
    }

    // --- BILL PARTY ORGANIZATION / CLUBBING ---
    fun distinctBillParties(
        state: ShopKeepUiState = _uiState.value,
        categoryFilter: String = "All"
    ): List<String> {
        val cleanCat = categoryFilter.trim()
        val scopedBills = if (cleanCat.isEmpty() || cleanCat.equals("All", ignoreCase = true)) {
            state.bills
        } else {
            state.bills.filter { it.category.trim().equals(cleanCat, ignoreCase = true) }
        }
        return scopedBills
            .map { it.partyName.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.getDefault()) }
            .sortedWith { a, b -> CategorySortHelper.compareNaturally(a, b) }
    }

    fun assignBillParty(billId: String, newPartyName: String) {
        if (billId.isBlank()) return
        val trimmedParty = newPartyName.trim()
        val prevBill = _uiState.value.bills.firstOrNull { it.id == billId }
        val prevParty = prevBill?.partyName?.trim().orEmpty()
        _uiState.update { state ->
            val updatedBills = state.bills.map { b ->
                if (b.id == billId) b.copy(partyName = trimmedParty) else b
            }
            val updatedArts = state.billArticlesByBillId[billId]?.map { art ->
                if (art.partyName.isBlank() || (prevParty.isNotEmpty() && art.partyName.trim().equals(prevParty, ignoreCase = true))) {
                    art.copy(partyName = trimmedParty)
                } else art
            }
            state.copy(
                bills = updatedBills,
                billArticlesByBillId = if (updatedArts != null) {
                    state.billArticlesByBillId + (billId to updatedArts)
                } else {
                    state.billArticlesByBillId
                },
                statusBanner = if (trimmedParty.isNotEmpty()) {
                    "Clubbed bill under \"$trimmedParty\""
                } else {
                    "Removed party from bill"
                }
            )
        }
        viewModelScope.launch {
            repository.assignBillParty(billId, trimmedParty)
                .onFailure { t ->
                    reportActionError(t, "users/self/bills/$billId")
                }
        }
    }

    fun renameOrMergeBillParty(
        oldPartyName: String,
        newPartyName: String,
        scopeCategory: String? = null
    ) {
        val trimmedOld = oldPartyName.trim()
        val trimmedNew = newPartyName.trim()
        if (trimmedOld.isEmpty() || trimmedNew.isEmpty()) return
        val cleanScope = scopeCategory?.trim()?.takeIf { it.isNotEmpty() && !it.equals("All", ignoreCase = true) }

        _uiState.update { state ->
            val matchedBillIds = mutableSetOf<String>()
            val updatedBills = state.bills.map { bill ->
                val partyMatches = bill.partyName.trim().equals(trimmedOld, ignoreCase = true)
                val catMatches = cleanScope == null || bill.category.trim().equals(cleanScope, ignoreCase = true)
                if (partyMatches && catMatches) {
                    matchedBillIds.add(bill.id)
                    bill.copy(partyName = trimmedNew)
                } else {
                    bill
                }
            }
            val updatedArtsMap = state.billArticlesByBillId.mapValues { (bId, list) ->
                if (bId in matchedBillIds) {
                    list.map { art ->
                        if (art.partyName.isBlank() || art.partyName.trim().equals(trimmedOld, ignoreCase = true)) {
                            art.copy(partyName = trimmedNew)
                        } else art
                    }
                } else {
                    list
                }
            }
            state.copy(
                bills = updatedBills,
                billArticlesByBillId = updatedArtsMap,
                statusBanner = "Clubbed \"$trimmedOld\" bills under \"$trimmedNew\""
            )
        }

        viewModelScope.launch {
            repository.renameOrMergeBillParty(trimmedOld, trimmedNew, cleanScope)
                .onFailure { t ->
                    reportActionError(t, "users/self/bills")
                }
        }
    }

    // --- EMAIL-RESTRICTED SHARED BILLS LINKS ---
    fun publishOrUpdateSharedBillLink(
        existingShareCode: String? = null,
        title: String,
        allowedEmails: List<String>,
        categoryFilter: String = "All",
        partyFilter: String = "All",
        onReady: (SharedBillLink) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSharedBills = true) }
            val state = _uiState.value
            repository.publishOrUpdateSharedBillLink(
                existingShareCode = existingShareCode,
                title = title,
                allowedEmails = allowedEmails,
                categoryFilter = categoryFilter,
                partyFilter = partyFilter,
                bills = state.bills,
                articlesByBillId = state.billArticlesByBillId
            ).onSuccess { link ->
                _uiState.update { cur ->
                    val existingIdx = cur.mySharedBillLinks.indexOfFirst {
                        it.shareCode.equals(link.shareCode, ignoreCase = true)
                    }
                    val updatedList = if (existingIdx >= 0) {
                        cur.mySharedBillLinks.map {
                            if (it.shareCode.equals(link.shareCode, ignoreCase = true)) link else it
                        }
                    } else {
                        listOf(link) + cur.mySharedBillLinks
                    }
                    val emailSummary = if (link.allowedEmails.isEmpty()) {
                        "only you (no invited emails yet)"
                    } else {
                        "${link.allowedEmails.size} allowed email(s)"
                    }
                    cur.copy(
                        isLoadingSharedBills = false,
                        mySharedBillLinks = updatedList,
                        statusBanner = "Bills link ready — restricted to $emailSummary"
                    )
                }
                onReady(link)
            }.onFailure { t ->
                _uiState.update { it.copy(isLoadingSharedBills = false) }
                reportActionError(t, "shared_bills")
            }
        }
    }

    fun updateSharedBillAllowedEmails(
        shareCode: String,
        allowedEmails: List<String>,
        onUpdated: (List<String>) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSharedBills = true) }
            repository.updateSharedBillAllowedEmails(shareCode, allowedEmails)
                .onSuccess { cleanEmails ->
                    _uiState.update { cur ->
                        val updatedList = cur.mySharedBillLinks.map { link ->
                            if (link.shareCode.equals(shareCode, ignoreCase = true)) {
                                link.copy(allowedEmails = cleanEmails, updatedAt = System.currentTimeMillis())
                            } else link
                        }
                        cur.copy(
                            isLoadingSharedBills = false,
                            mySharedBillLinks = updatedList,
                            statusBanner = "Allowed emails updated (${cleanEmails.size})"
                        )
                    }
                    onUpdated(cleanEmails)
                }
                .onFailure { t ->
                    _uiState.update { it.copy(isLoadingSharedBills = false) }
                    reportActionError(t, "shared_bills/$shareCode")
                }
        }
    }

    fun syncExistingSharedBillLink(link: SharedBillLink, onSynced: (SharedBillLink) -> Unit = {}) {
        publishOrUpdateSharedBillLink(
            existingShareCode = link.shareCode,
            title = link.title,
            allowedEmails = link.allowedEmails,
            categoryFilter = link.categoryFilter,
            partyFilter = link.partyFilter,
            onReady = onSynced
        )
    }

    fun deleteSharedBillLink(shareCode: String) {
        val code = shareCode.trim().uppercase()
        if (code.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSharedBills = true) }
            repository.deleteSharedBillLink(code)
                .onSuccess {
                    _uiState.update { cur ->
                        val stillViewingDeleted = cur.activeSharedBillBundle?.link?.shareCode.equals(code, ignoreCase = true)
                        cur.copy(
                            isLoadingSharedBills = false,
                            mySharedBillLinks = cur.mySharedBillLinks.filterNot {
                                it.shareCode.equals(code, ignoreCase = true)
                            },
                            activeSharedBillBundle = if (stillViewingDeleted) null else cur.activeSharedBillBundle,
                            statusBanner = "Shared Bills link deleted"
                        )
                    }
                }
                .onFailure { t ->
                    _uiState.update { it.copy(isLoadingSharedBills = false) }
                    reportActionError(t, "shared_bills/$code")
                }
        }
    }

    fun openSharedBillLink(rawCodeOrUrl: String, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingSharedBills = true,
                    navigateToBillsTabEvent = it.navigateToBillsTabEvent + 1
                )
            }
            repository.fetchSharedBillBundle(rawCodeOrUrl, forceServer = forceRefresh)
                .onSuccess { bundle ->
                    _uiState.update { cur ->
                        cur.copy(
                            isLoadingSharedBills = false,
                            activeSharedBillBundle = bundle,
                            statusBanner = "Opened shared bills: ${bundle.link.title}"
                        )
                    }
                }
                .onFailure { t ->
                    val message = when (t) {
                        is SecurityException, is IllegalStateException, is NoSuchElementException ->
                            t.message ?: "Access denied"
                        else -> FirestoreError.fromThrowable(t, OperationType.GET, "shared_bills").message
                    }
                    _uiState.update {
                        it.copy(
                            isLoadingSharedBills = false,
                            errorMessage = message
                        )
                    }
                }
        }
    }

    fun closeSharedBillViewer() {
        _uiState.update { it.copy(activeSharedBillBundle = null) }
    }

    // --- GLOBAL METADATA DROPDOWN OPTIONS (PARTY NAME, TAGS, PHOTO CATEGORIES) ---
    private fun cleanDistinctOptions(raw: List<String>): List<String> =
        raw.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.getDefault()) }
            .sortedWith { a, b -> CategorySortHelper.compareNaturally(a, b) }

    fun distinctPartyNameOptions(state: ShopKeepUiState = _uiState.value): List<String> {
        val collected = buildList {
            addAll(state.customPartyNames)
            state.checklistItems.forEach { add(it.partyName) }
            state.activeSharedItems.forEach { add(it.partyName) }
            state.sharedBoardItemsCache.values.flatten().forEach { add(it.partyName) }
            state.photos.forEach { add(it.partyName) }
            state.bills.forEach { add(it.partyName) }
            state.billArticlesByBillId.values.flatten().forEach { add(it.partyName) }
        }
        return cleanDistinctOptions(collected)
    }

    fun distinctTagOptions(state: ShopKeepUiState = _uiState.value): List<String> {
        val collected = buildList {
            addAll(state.customTags)
            state.checklistItems.forEach { addAll(parseCommaSeparatedTokens(it.tags)) }
            state.activeSharedItems.forEach { addAll(parseCommaSeparatedTokens(it.tags)) }
            state.sharedBoardItemsCache.values.flatten().forEach { addAll(parseCommaSeparatedTokens(it.tags)) }
            state.photos.forEach { addAll(parseCommaSeparatedTokens(it.tags)) }
            state.bills.forEach { addAll(parseCommaSeparatedTokens(it.tags)) }
            state.billArticlesByBillId.values.flatten().forEach { addAll(parseCommaSeparatedTokens(it.tags)) }
        }
        return cleanDistinctOptions(collected)
    }

    fun distinctPhotoCategories(state: ShopKeepUiState = _uiState.value): List<String> =
        computeVisiblePhotoCategories(
            defaultCategories = defaultPhotoCategories,
            customCategories = state.customPhotoCategories,
            hiddenCategories = state.hiddenPhotoCategories,
            photos = state.photos,
            sortOption = state.photoCategorySortOption
        )

    companion object {
        private const val SILENT_AUTO_SYNC_COOLDOWN_MS = 5L * 60L * 1000L

        internal fun computeVisiblePhotoCategories(
            defaultCategories: List<String>,
            customCategories: List<String>,
            hiddenCategories: List<String>,
            photos: List<AreaPhoto>,
            sortOption: ChecklistSortOption = ChecklistSortOption.ALPHABETICAL_ASC
        ): List<String> {
            val hiddenKeys = hiddenCategories
                .map { it.trim().lowercase(Locale.getDefault()) }
                .filter { it.isNotEmpty() }
                .toSet()
            val visibleDefaultsAndCustom = (defaultCategories + customCategories)
                .map { it.trim() }
                .filter { it.isNotEmpty() && it.lowercase(Locale.getDefault()) !in hiddenKeys }
            val photoCategories = photos
                .map { it.category.trim() }
                .filter { it.isNotEmpty() }
            val rawCats = (visibleDefaultsAndCustom + photoCategories)
                .distinctBy { it.lowercase(Locale.getDefault()) }
            return CategorySortHelper.sortCategories(
                categories = rawCats,
                sortOption = sortOption,
                totalCountOf = { cat -> photos.count { it.category.equals(cat, ignoreCase = true) } },
                pendingCountOf = { cat -> photos.count { it.category.equals(cat, ignoreCase = true) } }
            )
        }
    }

    fun addCustomPartyName(name: String) {
        val trimmed = name.trim().take(150)
        if (trimmed.isEmpty()) return
        updateSortPreference(SortFieldKey.CUSTOM_PARTIES) { prefs ->
            prefs.copy(customParties = cleanDistinctOptions(prefs.customParties + trimmed))
        }
        _uiState.update { it.copy(statusBanner = "Party \"$trimmed\" added") }
    }

    fun renamePartyName(oldName: String, newName: String) {
        val trimmedOld = oldName.trim()
        val trimmedNew = newName.trim().take(150)
        if (trimmedOld.isEmpty() || trimmedNew.isEmpty() || trimmedOld == trimmedNew) return

        updateSortPreference(SortFieldKey.CUSTOM_PARTIES) { prefs ->
            val updated = prefs.customParties
                .map { if (it.equals(trimmedOld, ignoreCase = true)) trimmedNew else it }
                .plus(trimmedNew)
            prefs.copy(customParties = cleanDistinctOptions(updated))
        }

        _uiState.update { state ->
            state.copy(
                checklistItems = state.checklistItems.map { item ->
                    if (item.partyName.trim().equals(trimmedOld, ignoreCase = true)) {
                        item.copy(partyName = trimmedNew)
                    } else item
                },
                activeSharedItems = state.activeSharedItems.map { item ->
                    if (item.partyName.trim().equals(trimmedOld, ignoreCase = true)) {
                        item.copy(partyName = trimmedNew)
                    } else item
                },
                sharedBoardItemsCache = state.sharedBoardItemsCache.mapValues { (_, list) ->
                    list.map { item ->
                        if (item.partyName.trim().equals(trimmedOld, ignoreCase = true)) {
                            item.copy(partyName = trimmedNew)
                        } else item
                    }
                },
                photos = state.photos.map { photo ->
                    if (photo.partyName.trim().equals(trimmedOld, ignoreCase = true)) {
                        photo.copy(partyName = trimmedNew)
                    } else photo
                },
                bills = state.bills.map { bill ->
                    if (bill.partyName.trim().equals(trimmedOld, ignoreCase = true)) {
                        bill.copy(partyName = trimmedNew)
                    } else bill
                },
                billArticlesByBillId = state.billArticlesByBillId.mapValues { (_, list) ->
                    list.map { art ->
                        if (art.partyName.trim().equals(trimmedOld, ignoreCase = true)) {
                            art.copy(partyName = trimmedNew)
                        } else art
                    }
                },
                statusBanner = "Party renamed to \"$trimmedNew\""
            )
        }

        if (FirebaseAuth.getInstance().currentUser != null) {
            val sharedCodes = (_uiState.value.sharedChecklists.map { it.shareCode } +
                listOfNotNull(_uiState.value.activeSharedCode)).distinct()
            viewModelScope.launch {
                repository.renamePartyNameAcrossRecords(trimmedOld, trimmedNew, sharedCodes)
                    .onFailure { t ->
                        reportActionError(t, "users/photos", OperationType.UPDATE)
                    }
            }
        }
    }

    fun addCustomTag(tag: String) {
        val trimmed = tag.trim().take(100)
        if (trimmed.isEmpty()) return
        updateSortPreference(SortFieldKey.CUSTOM_TAGS) { prefs ->
            prefs.copy(customTags = cleanDistinctOptions(prefs.customTags + trimmed))
        }
        _uiState.update { it.copy(statusBanner = "Tag \"$trimmed\" added") }
    }

    fun renameTag(oldTag: String, newTag: String) {
        val trimmedOld = oldTag.trim()
        val trimmedNew = newTag.trim().take(100)
        if (trimmedOld.isEmpty() || trimmedNew.isEmpty() || trimmedOld == trimmedNew) return

        updateSortPreference(SortFieldKey.CUSTOM_TAGS) { prefs ->
            val updated = prefs.customTags
                .map { if (it.equals(trimmedOld, ignoreCase = true)) trimmedNew else it }
                .plus(trimmedNew)
            prefs.copy(customTags = cleanDistinctOptions(updated))
        }

        _uiState.update { state ->
            state.copy(
                checklistItems = state.checklistItems.map { item ->
                    val nextTags = replaceCommaToken(item.tags, trimmedOld, trimmedNew)
                    if (nextTags != item.tags) item.copy(tags = nextTags) else item
                },
                activeSharedItems = state.activeSharedItems.map { item ->
                    val nextTags = replaceCommaToken(item.tags, trimmedOld, trimmedNew)
                    if (nextTags != item.tags) item.copy(tags = nextTags) else item
                },
                sharedBoardItemsCache = state.sharedBoardItemsCache.mapValues { (_, list) ->
                    list.map { item ->
                        val nextTags = replaceCommaToken(item.tags, trimmedOld, trimmedNew)
                        if (nextTags != item.tags) item.copy(tags = nextTags) else item
                    }
                },
                photos = state.photos.map { photo ->
                    val nextTags = replaceCommaToken(photo.tags, trimmedOld, trimmedNew)
                    if (nextTags != photo.tags) photo.copy(tags = nextTags) else photo
                },
                bills = state.bills.map { bill ->
                    val nextTags = replaceCommaToken(bill.tags, trimmedOld, trimmedNew)
                    if (nextTags != bill.tags) bill.copy(tags = nextTags) else bill
                },
                billArticlesByBillId = state.billArticlesByBillId.mapValues { (_, list) ->
                    list.map { art ->
                        val nextTags = replaceCommaToken(art.tags, trimmedOld, trimmedNew)
                        if (nextTags != art.tags) art.copy(tags = nextTags) else art
                    }
                },
                statusBanner = "Tag renamed to \"$trimmedNew\""
            )
        }

        if (FirebaseAuth.getInstance().currentUser != null) {
            val sharedCodes = (_uiState.value.sharedChecklists.map { it.shareCode } +
                listOfNotNull(_uiState.value.activeSharedCode)).distinct()
            viewModelScope.launch {
                repository.renameTagAcrossRecords(trimmedOld, trimmedNew, sharedCodes)
                    .onFailure { t ->
                        reportActionError(t, "users/photos", OperationType.UPDATE)
                    }
            }
        }
    }

    // --- CONNECTED PHONE ALBUM AUTO-SYNC ---
    fun refreshAlbumSyncRules() {
        val rules = AlbumAutoSyncManager.getRules(appContext)
        val lastErr = AlbumAutoSyncManager.getLastSyncError(appContext)
        _uiState.update { it.copy(albumSyncRules = rules, albumSyncError = lastErr) }
    }

    fun connectAlbumForAutoSync(
        treeUri: String,
        albumName: String,
        targetCategory: String,
        partyName: String = "",
        tags: String = "",
        autoSyncEnabled: Boolean = true,
        uploadExistingPhotos: Boolean = false,
        skipPreviouslyUploaded: Boolean = true
    ) {
        if (treeUri.isBlank()) return
        viewModelScope.launch {
            val cleanCat = targetCategory.trim().ifBlank { AlbumAutoSyncManager.USE_ALBUM_NAME_CATEGORY }
            val rule = AlbumSyncRule(
                treeUri = treeUri,
                albumName = albumName.trim().ifBlank { "Phone Album" },
                targetCategory = cleanCat,
                partyName = partyName.trim(),
                tags = tags.trim(),
                autoSyncEnabled = autoSyncEnabled,
                skipPreviouslyUploaded = skipPreviouslyUploaded
            )
            val updatedRules = AlbumAutoSyncManager.addOrUpdateRule(
                context = appContext,
                rule = rule,
                uploadExistingPhotos = uploadExistingPhotos
            )
            _uiState.update {
                it.copy(
                    albumSyncRules = updatedRules,
                    statusBanner = if (uploadExistingPhotos) {
                        "Connected \"${rule.albumName}\" — syncing photos..."
                    } else {
                        "Connected \"${rule.albumName}\" — new photos will auto-upload"
                    }
                )
            }
            if (uploadExistingPhotos) {
                runAlbumAutoSync(targetTreeUri = treeUri, silent = false)
            }
        }
    }

    fun toggleAlbumAutoSync(treeUri: String, enabled: Boolean) {
        val existing = AlbumAutoSyncManager.getRules(appContext).firstOrNull { it.treeUri == treeUri } ?: return
        viewModelScope.launch {
            val updated = AlbumAutoSyncManager.addOrUpdateRule(
                context = appContext,
                rule = existing.copy(autoSyncEnabled = enabled),
                uploadExistingPhotos = true
            )
            _uiState.update {
                it.copy(
                    albumSyncRules = updated,
                    statusBanner = if (enabled) {
                        "Auto-sync enabled for \"${existing.albumName}\""
                    } else {
                        "Auto-sync paused for \"${existing.albumName}\""
                    }
                )
            }
            if (enabled) {
                runAlbumAutoSync(targetTreeUri = treeUri, silent = true)
            }
        }
    }

    fun toggleAlbumSkipPreviouslyUploaded(treeUri: String, skip: Boolean) {
        val existing = AlbumAutoSyncManager.getRules(appContext).firstOrNull { it.treeUri == treeUri } ?: return
        val updated = AlbumAutoSyncManager.toggleSkipPreviouslyUploaded(
            context = appContext,
            treeUri = treeUri,
            skip = skip
        )
        _uiState.update {
            it.copy(
                albumSyncRules = updated,
                statusBanner = if (skip) {
                    "\"${existing.albumName}\": Skipping previously uploaded photos"
                } else {
                    "\"${existing.albumName}\": Will re-upload previously uploaded photos on sync"
                }
            )
        }
    }

    fun removeAlbumSyncRule(treeUri: String) {
        val updated = AlbumAutoSyncManager.removeRule(appContext, treeUri)
        _uiState.update {
            it.copy(
                albumSyncRules = updated,
                statusBanner = "Disconnected album auto-sync"
            )
        }
    }

    fun runAlbumAutoSync(targetTreeUri: String? = null, silent: Boolean = false) {
        if (FirebaseAuth.getInstance().currentUser == null) return
        val rules = AlbumAutoSyncManager.getRules(appContext)
        if (rules.isEmpty()) return
        if (targetTreeUri == null && rules.none { it.autoSyncEnabled }) return
        if (silent && targetTreeUri == null) {
            val now = System.currentTimeMillis()
            if (now - lastSilentAutoSyncStartedAtMs < SILENT_AUTO_SYNC_COOLDOWN_MS) return
        }
        if (_uiState.value.isSyncingAlbums) {
            if (!silent) {
                currentAlbumSyncReportErrors = true
            }
            if (targetTreeUri != null) {
                pendingAlbumSyncFollowUp = true
                pendingAlbumSyncTreeUri = targetTreeUri
            } else if (!silent) {
                pendingAlbumSyncFollowUp = true
                pendingAlbumSyncTreeUri = null
            }
            return
        }

        if (silent && targetTreeUri == null) {
            lastSilentAutoSyncStartedAtMs = System.currentTimeMillis()
        }
        currentAlbumSyncReportErrors = !silent
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingAlbums = true) }
            var runFollowUp = false
            var followUpTreeUri: String? = null
            var followUpSilent = true
            try {
                val result = AlbumAutoSyncManager.syncConnectedAlbums(
                    context = appContext,
                    repository = repository,
                    targetTreeUri = targetTreeUri
                )
                val latestRules = AlbumAutoSyncManager.getRules(appContext)
                val shouldReportFeedback = currentAlbumSyncReportErrors || !silent
                _uiState.update { state ->
                    val banner = when {
                        result.uploadedCount > 0 -> {
                            val label = result.syncedAlbumNames.take(2).joinToString(", ").ifBlank { "album" }
                            val moreSuffix = if (result.remainingPendingCount > 0) {
                                " (${result.remainingPendingCount} more queued)"
                            } else ""
                            "Auto-uploaded ${result.uploadedCount} new photo(s) from $label$moreSuffix"
                        }
                        shouldReportFeedback && result.errorMessage == null -> {
                            if (result.skippedCount > 0) {
                                "All connected albums up to date (${result.skippedCount} uploaded pic(s) remembered)"
                            } else {
                                "All connected albums are up to date"
                            }
                        }
                        else -> state.statusBanner
                    }
                    val nextSnackbarError = if (result.errorMessage != null && shouldReportFeedback) {
                        result.errorMessage
                    } else {
                        state.errorMessage
                    }
                    state.copy(
                        albumSyncRules = latestRules,
                        isSyncingAlbums = false,
                        albumSyncError = result.errorMessage,
                        statusBanner = banner,
                        errorMessage = nextSnackbarError
                    )
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                val msg = FirestoreError.fromThrowable(t, OperationType.WRITE, "users/self/photos").message
                val shouldReportFeedback = currentAlbumSyncReportErrors || !silent
                _uiState.update {
                    it.copy(
                        isSyncingAlbums = false,
                        albumSyncError = msg,
                        errorMessage = if (shouldReportFeedback) msg else it.errorMessage
                    )
                }
            } finally {
                if (pendingAlbumSyncFollowUp) {
                    runFollowUp = true
                    followUpTreeUri = pendingAlbumSyncTreeUri
                    followUpSilent = !currentAlbumSyncReportErrors
                }
                pendingAlbumSyncFollowUp = false
                pendingAlbumSyncTreeUri = null
                currentAlbumSyncReportErrors = false
            }
            if (runFollowUp) {
                runAlbumAutoSync(targetTreeUri = followUpTreeUri, silent = followUpSilent)
            }
        }
    }

    // --- INVENTORY SHEET ---
    fun setInventoryLowStockThreshold(threshold: Int) {
        val clean = threshold.coerceIn(1, 500)
        updateSortPreference(SortFieldKey.INVENTORY_LOW_STOCK_THRESHOLD) { prefs ->
            prefs.copy(inventoryLowStockThreshold = clean)
        }
        _uiState.update { it.copy(statusBanner = "Low stock alert set to $clean pc(s)") }
    }

    fun saveInventorySheetRow(
        row: InventorySheetRow,
        title: String,
        sharedName: String,
        category: String,
        partyName: String,
        costPriceRaw: String,
        sellingPriceRaw: String,
        piecesBoughtRaw: String,
        piecesLeftRaw: String,
        piecesLeftDate: String,
        piecesLeftHistory: List<PiecesLeftEntry>,
        tags: String,
        notes: String
    ) {
        val cleanTitle = title.trim().ifBlank { row.displayTitle }
        val cleanShared = sharedName.trim()
        val cleanCategory = category.trim().ifBlank { row.category.ifBlank { "General Stock" } }
        val cleanParty = partyName.trim()
        val cleanCost = costPriceRaw.trim()
        val cleanSell = sellingPriceRaw.trim()
        val cleanBought = piecesBoughtRaw.trim()
        val cleanLeft = piecesLeftRaw.trim()
        val resolvedDate = piecesLeftDate.trim().ifBlank {
            if (cleanLeft.isNotBlank()) currentStockDateString() else ""
        }
        val finalizedHistory = finalizePiecesLeftHistory(
            existingHistory = piecesLeftHistory,
            legacyPiecesLeft = row.leftRaw,
            legacyPiecesLeftDate = row.lastStockDate,
            currentPiecesLeft = cleanLeft,
            currentPiecesLeftDate = resolvedDate
        )
        val (snapPieces, snapDate) = latestPiecesSnapshot(finalizedHistory, cleanLeft, resolvedDate)

        when (row.source) {
            InventorySource.CHECKLIST -> {
                saveChecklistItem(
                    id = row.itemId,
                    title = cleanTitle,
                    quantity = cleanBought,
                    category = cleanCategory,
                    notes = notes.trim(),
                    partyName = cleanParty,
                    price = cleanSell,
                    purchase = cleanCost,
                    tags = tags.trim(),
                    piecesLeft = snapPieces,
                    piecesLeftDate = snapDate,
                    piecesLeftHistory = finalizedHistory,
                    sharedName = cleanShared
                )
            }
            InventorySource.BILL_ARTICLE -> {
                val existing = _uiState.value.billArticlesByBillId[row.containerId]
                    ?.firstOrNull { it.id == row.itemId } ?: return
                val updatedProfit = computeProfitPercentage(cleanSell, cleanCost)
                    .ifBlank { existing.profitPercentage }
                val updated = existing.copy(
                    title = cleanTitle,
                    partyName = cleanParty,
                    category = cleanCategory,
                    purchase = cleanCost,
                    price = cleanSell,
                    profitPercentage = updatedProfit,
                    quantity = cleanBought,
                    piecesLeft = snapPieces,
                    piecesLeftDate = snapDate,
                    piecesLeftHistory = finalizedHistory,
                    tags = tags.trim(),
                    notes = notes.trim(),
                    updatedAt = System.currentTimeMillis()
                )
                upsertBillArticle(row.containerId, updated)
            }
            InventorySource.SHARED_BOARD -> {
                val code = row.containerId.trim().uppercase()
                if (code.isBlank()) return
                val existing = _uiState.value.sharedBoardItemsCache[code]
                    ?.firstOrNull { it.id == row.itemId }
                    ?: _uiState.value.activeSharedItems.firstOrNull { it.id == row.itemId }
                    ?: return
                val now = System.currentTimeMillis()
                val updated = existing.copy(
                    title = cleanTitle,
                    sharedName = cleanShared,
                    partyName = cleanParty,
                    category = cleanCategory,
                    purchase = cleanCost,
                    price = cleanSell,
                    quantity = cleanBought,
                    piecesLeft = snapPieces,
                    piecesLeftDate = snapDate,
                    piecesLeftHistory = finalizedHistory,
                    tags = tags.trim(),
                    notes = notes.trim(),
                    updatedAt = now
                )
                _uiState.update { state ->
                    val cacheList = state.sharedBoardItemsCache[code].orEmpty().map {
                        if (it.id == updated.id) updated else it
                    }
                    val activeMatches = state.activeSharedCode?.trim()?.uppercase() == code
                    state.copy(
                        sharedBoardItemsCache = state.sharedBoardItemsCache + (code to cacheList),
                        activeSharedItems = if (activeMatches) {
                            state.activeSharedItems.map { if (it.id == updated.id) updated else it }
                        } else {
                            state.activeSharedItems
                        },
                        statusBanner = "Stock sheet updated"
                    )
                }
                viewModelScope.launch {
                    repository.upsertSharedItem(code, updated)
                        .onFailure { t ->
                            reportActionError(t, "shared_checklists/$code/items")
                        }
                }
            }
            InventorySource.PHOTO -> {
                val existing = _uiState.value.photos.firstOrNull { it.id == row.itemId } ?: return
                savePhoto(
                    id = existing.id,
                    title = cleanTitle,
                    category = cleanCategory,
                    notes = notes.trim(),
                    imageUri = existing.imageUri,
                    imageBase64 = existing.imageBase64,
                    mediaType = existing.mediaType,
                    partyName = cleanParty,
                    price = cleanSell,
                    purchase = cleanCost,
                    tags = tags.trim(),
                    piecesLeft = snapPieces,
                    piecesLeftDate = snapDate,
                    piecesLeftHistory = finalizedHistory,
                    extraImagesBase64 = existing.extraImagesBase64,
                    sharedName = cleanShared
                )
            }
        }
    }

    fun adjustInventoryPiecesLeft(row: InventorySheetRow, delta: Int) {
        val currentCount = row.piecesLeft ?: row.piecesBought ?: 0
        val nextCount = (currentCount + delta).coerceAtLeast(0)
        val today = currentStockDateString()
        saveInventorySheetRow(
            row = row,
            title = row.title,
            sharedName = row.sharedName,
            category = row.category,
            partyName = row.partyName,
            costPriceRaw = row.costRaw,
            sellingPriceRaw = row.sellingRaw,
            piecesBoughtRaw = row.boughtRaw,
            piecesLeftRaw = nextCount.toString(),
            piecesLeftDate = today,
            piecesLeftHistory = row.piecesLeftHistory,
            tags = row.tags,
            notes = row.notes
        )
    }

    fun addNewInventorySheetItem(
        targetSource: InventorySource,
        targetContainerId: String,
        title: String,
        sharedName: String,
        category: String,
        partyName: String,
        costPriceRaw: String,
        sellingPriceRaw: String,
        piecesBoughtRaw: String,
        piecesLeftRaw: String,
        tags: String,
        notes: String
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return
        val cleanLeft = piecesLeftRaw.trim().ifBlank { piecesBoughtRaw.trim() }
        val today = if (cleanLeft.isNotBlank()) currentStockDateString() else ""
        val initialHistory = if (cleanLeft.isNotBlank()) {
            listOf(
                PiecesLeftEntry(
                    id = UUID.randomUUID().toString(),
                    date = today,
                    piecesLeft = cleanLeft,
                    recordedAt = System.currentTimeMillis()
                )
            )
        } else {
            emptyList()
        }

        when (targetSource) {
            InventorySource.BILL_ARTICLE -> {
                val billId = targetContainerId.ifBlank { _uiState.value.bills.firstOrNull()?.id.orEmpty() }
                if (billId.isBlank()) {
                    saveChecklistItem(
                        title = cleanTitle,
                        quantity = piecesBoughtRaw.trim(),
                        category = category.trim().ifBlank { "General Stock" },
                        notes = notes.trim(),
                        partyName = partyName.trim(),
                        price = sellingPriceRaw.trim(),
                        purchase = costPriceRaw.trim(),
                        tags = tags.trim(),
                        piecesLeft = cleanLeft,
                        piecesLeftDate = today,
                        piecesLeftHistory = initialHistory,
                        sharedName = sharedName.trim()
                    )
                    return
                }
                val existingList = _uiState.value.billArticlesByBillId[billId].orEmpty()
                val article = BillArticlePhoto(
                    billId = billId,
                    title = cleanTitle,
                    partyName = partyName.trim(),
                    price = sellingPriceRaw.trim(),
                    quantity = piecesBoughtRaw.trim(),
                    purchase = costPriceRaw.trim(),
                    profitPercentage = computeProfitPercentage(sellingPriceRaw.trim(), costPriceRaw.trim()),
                    category = category.trim().ifBlank { "Suits" },
                    tags = tags.trim(),
                    notes = notes.trim(),
                    piecesLeft = cleanLeft,
                    piecesLeftDate = today,
                    piecesLeftHistory = initialHistory,
                    sortOrder = existingList.size + 1,
                    isBillPage = false
                )
                upsertBillArticle(billId, article)
            }
            InventorySource.SHARED_BOARD -> {
                val code = targetContainerId.trim().uppercase()
                    .ifBlank { _uiState.value.activeSharedCode.orEmpty() }
                if (code.isBlank()) {
                    saveChecklistItem(
                        title = cleanTitle,
                        quantity = piecesBoughtRaw.trim(),
                        category = category.trim().ifBlank { "General Stock" },
                        notes = notes.trim(),
                        partyName = partyName.trim(),
                        price = sellingPriceRaw.trim(),
                        purchase = costPriceRaw.trim(),
                        tags = tags.trim(),
                        piecesLeft = cleanLeft,
                        piecesLeftDate = today,
                        piecesLeftHistory = initialHistory,
                        sharedName = sharedName.trim()
                    )
                    return
                }
                val newItem = SharedChecklistItem(
                    title = cleanTitle,
                    sharedName = sharedName.trim(),
                    partyName = partyName.trim(),
                    price = sellingPriceRaw.trim(),
                    purchase = costPriceRaw.trim(),
                    quantity = piecesBoughtRaw.trim(),
                    category = category.trim().ifBlank {
                        _uiState.value.defaultSharedCategories.firstOrNull() ?: "General"
                    },
                    tags = tags.trim(),
                    notes = notes.trim(),
                    piecesLeft = cleanLeft,
                    piecesLeftDate = today,
                    piecesLeftHistory = initialHistory,
                    orderIndex = (_uiState.value.sharedBoardItemsCache[code]?.size ?: 0) + 1
                )
                viewModelScope.launch {
                    repository.upsertSharedItem(code, newItem)
                        .onSuccess { newId ->
                            val savedItem = newItem.copy(id = newId)
                            _uiState.update { state ->
                                val prev = state.sharedBoardItemsCache[code].orEmpty()
                                val updatedCache = (prev + savedItem).distinctBy { it.id }
                                val activeMatches = state.activeSharedCode?.trim()?.uppercase() == code
                                state.copy(
                                    sharedBoardItemsCache = state.sharedBoardItemsCache + (code to updatedCache),
                                    activeSharedItems = if (activeMatches) updatedCache else state.activeSharedItems,
                                    statusBanner = "Added \"$cleanTitle\" to board"
                                )
                            }
                        }
                        .onFailure { t ->
                            reportActionError(t, "shared_checklists/$code/items")
                        }
                }
            }
            InventorySource.CHECKLIST, InventorySource.PHOTO -> {
                saveChecklistItem(
                    title = cleanTitle,
                    quantity = piecesBoughtRaw.trim(),
                    category = category.trim().ifBlank { "General Stock" },
                    notes = notes.trim(),
                    partyName = partyName.trim(),
                    price = sellingPriceRaw.trim(),
                    purchase = costPriceRaw.trim(),
                    tags = tags.trim(),
                    piecesLeft = cleanLeft,
                    piecesLeftDate = today,
                    piecesLeftHistory = initialHistory,
                    sharedName = sharedName.trim()
                )
            }
        }
    }

    fun deleteInventorySheetRow(row: InventorySheetRow) {
        when (row.source) {
            InventorySource.CHECKLIST -> deleteChecklistItem(row.itemId, permanent = false)
            InventorySource.BILL_ARTICLE -> deleteBillArticle(row.containerId, row.itemId)
            InventorySource.SHARED_BOARD -> {
                val code = row.containerId.trim().uppercase()
                if (code.isBlank()) return
                _uiState.update { state ->
                    val nextCache = state.sharedBoardItemsCache[code].orEmpty().filterNot { it.id == row.itemId }
                    val activeMatches = state.activeSharedCode?.trim()?.uppercase() == code
                    state.copy(
                        sharedBoardItemsCache = state.sharedBoardItemsCache + (code to nextCache),
                        activeSharedItems = if (activeMatches) {
                            state.activeSharedItems.filterNot { it.id == row.itemId }
                        } else {
                            state.activeSharedItems
                        },
                        statusBanner = "Removed \"${row.displayTitle}\""
                    )
                }
                viewModelScope.launch {
                    repository.deleteSharedItem(code, row.itemId)
                        .onFailure { t ->
                            reportActionError(t, "shared_checklists/$code/items/${row.itemId}", OperationType.DELETE)
                        }
                }
            }
            InventorySource.PHOTO -> deletePhoto(row.itemId)
        }
    }

    class Factory(
        private val repository: TaskRepository,
        private val context: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TaskViewModel(repository, context.applicationContext) as T
        }
    }
}
