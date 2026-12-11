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
import com.example.data.model.HouseArea
import com.example.data.model.HouseholdHabit
import com.example.data.model.HouseholdTask
import com.example.data.model.PiecesLeftEntry
import com.example.data.model.SharedBillBundle
import com.example.data.model.SharedBillLink
import com.example.data.model.SharedChecklist
import com.example.data.model.SharedChecklistItem
import com.example.data.model.ShopBill
import com.example.data.model.TaskPriority
import com.example.data.model.finalizePiecesLeftHistory
import com.example.data.model.latestPiecesSnapshot
import com.example.data.model.resolvePiecesLeftHistory
import com.example.data.preferences.SortPreferences
import com.example.data.preferences.SortPreferencesStore
import com.example.data.repository.FirestoreError
import com.example.data.repository.TaskRepository
import com.example.reminder.TaskReminderManager
import com.example.sync.AlbumAutoSyncManager
import com.example.sync.AlbumSyncRule
import com.example.ui.components.ImageUtils
import com.example.ui.components.LibraryPhotoEntry
import com.example.ui.components.LibrarySortOrder
import com.example.ui.components.PhotoPickerSortOrder
import com.example.ui.components.UploadedPhotoLibrary
import com.example.ui.components.parseCommaSeparatedTokens
import com.example.ui.components.replaceCommaToken
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
    val isLoadingBills: Boolean = false,
    val mySharedBillLinks: List<SharedBillLink> = emptyList(),
    val sharedWithMeBillLinks: List<SharedBillLink> = emptyList(),
    val activeSharedBillBundle: SharedBillBundle? = null,
    val isLoadingSharedBills: Boolean = false,
    val albumSyncRules: List<AlbumSyncRule> = emptyList(),
    val isSyncingAlbums: Boolean = false,
    val isRefreshingCloud: Boolean = false,
    val albumSyncError: String? = null,
    val pendingDeepLinkShareCode: String? = null,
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
    BILL_ARTICLE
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
    private var billArticlesJob: Job? = null
    private val activeBillArticleWriteIds = mutableSetOf<String>()
    private var currentAlbumSyncReportErrors: Boolean = false
    private var pendingAlbumSyncFollowUp: Boolean = false
    private var pendingAlbumSyncTreeUri: String? = null
    private var lastQuotaErrorBannerAtMs: Long = 0L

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
            billArticleSortOption = prefs.billArticleSortOption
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
                    .catch { handleFlowError(it) }
                    .collect { tasks ->
                        _uiState.update { it.copy(tasks = tasks, isLoading = false) }
                    }
            },
            viewModelScope.launch {
                repository.observeAreas()
                    .catch { handleFlowError(it) }
                    .collect { areas ->
                        _uiState.update { it.copy(areas = areas) }
                    }
            },
            viewModelScope.launch {
                repository.observeHabits()
                    .catch { handleFlowError(it) }
                    .collect { habits ->
                        _uiState.update { it.copy(habits = habits) }
                    }
            },
            viewModelScope.launch {
                repository.observePhotos()
                    .catch { handleFlowError(it) }
                    .collect { photos ->
                        _uiState.update { it.copy(photos = photos) }
                    }
            },
            viewModelScope.launch {
                repository.observeChecklistItems()
                    .catch { handleFlowError(it) }
                    .collect { items ->
                        _uiState.update { it.copy(checklistItems = items) }
                    }
            },
            viewModelScope.launch {
                repository.observeChecklistCategories()
                    .catch { handleFlowError(it) }
                    .collect { cats ->
                        _uiState.update { it.copy(customCategories = cats) }
                    }
            },
            viewModelScope.launch {
                repository.observeMySharedChecklists()
                    .catch { handleFlowError(it) }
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
                        loadAllBoardsForPhotoLibrary(force = false)
                        viewModelScope.launch {
                            repository.syncPublicBoardsDirectory(boards)
                        }
                    }
            },
            viewModelScope.launch {
                repository.observeBills()
                    .catch { handleFlowError(it) }
                    .collect { bills ->
                        _uiState.update { it.copy(bills = bills) }
                        loadAllBillArticles(bills, force = false)
                    }
            },
            viewModelScope.launch {
                repository.observeBillCategories()
                    .catch { handleFlowError(it) }
                    .collect { cats ->
                        _uiState.update { it.copy(customBillCategories = cats) }
                    }
            },
            viewModelScope.launch {
                repository.observeMySharedBillLinks()
                    .catch { handleFlowError(it) }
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

    fun stopSync() {
        syncJobs.forEach { it.cancel() }
        syncJobs = emptyList()
        sharedBoardJob?.cancel()
        sharedItemsJob?.cancel()
        billArticlesJob?.cancel()
        billArticlesJob = null
        activeBillArticleWriteIds.clear()
        currentAlbumSyncReportErrors = false
        pendingAlbumSyncFollowUp = false
        pendingAlbumSyncTreeUri = null
        _uiState.value = applySortPrefsToState(ShopKeepUiState(), persistedSortPrefs)
    }

    fun setPendingDeepLinkCode(rawCodeOrUrl: String?) {
        if (rawCodeOrUrl.isNullOrBlank()) return
        val extracted = repository.extractShareCode(rawCodeOrUrl)
        if (extracted.isBlank()) return
        if (FirebaseAuth.getInstance().currentUser != null) {
            joinSharedChecklist(extracted)
        } else {
            _uiState.update { it.copy(pendingDeepLinkShareCode = extracted) }
        }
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

    private fun handleFlowError(throwable: Throwable) {
        val err = FirestoreError.fromThrowable(throwable)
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
            }
        }
    }

    fun updateTaskPriority(task: HouseholdTask, priority: TaskPriority) {
        viewModelScope.launch {
            repository.upsertTask(task.copy(priority = priority.name))
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
                }
        }
    }

    fun deleteTask(taskId: String, permanent: Boolean = false) {
        viewModelScope.launch {
            TaskReminderManager.cancelReminder(appContext, taskId)
            repository.deleteTask(taskId, permanent)
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
                }
        }
    }

    fun restoreTask(taskId: String) {
        viewModelScope.launch {
            repository.restoreTask(taskId)
                .onSuccess { _uiState.update { it.copy(statusBanner = "Task restored") } }
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
                }
        }
    }

    fun deleteArea(areaId: String) {
        viewModelScope.launch {
            repository.deleteArea(areaId)
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
            }
        }
    }

    fun deleteHabit(habitId: String) {
        viewModelScope.launch {
            repository.deleteHabit(habitId)
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
        sharedName: String? = null
    ) {
        viewModelScope.launch {
            val existing = _uiState.value.photos.firstOrNull { it.id == id }
            val rawPhotos = listOf(imageBase64) + (extraImagesBase64 ?: existing?.extraImagesBase64.orEmpty())
            val fittedPhotos = withContext(Dispatchers.Default) {
                ImageUtils.fitPhotosForFirestoreBudget(rawPhotos)
            }
            val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(fittedPhotos)
            val finalizedHistory = finalizePiecesLeftHistory(
                existingHistory = piecesLeftHistory ?: existing?.piecesLeftHistory.orEmpty(),
                legacyPiecesLeft = if (piecesLeftHistory == null) existing?.piecesLeft.orEmpty() else "",
                legacyPiecesLeftDate = if (piecesLeftHistory == null) existing?.piecesLeftDate.orEmpty() else "",
                currentPiecesLeft = piecesLeft,
                currentPiecesLeftDate = piecesLeftDate
            )
            val (snapPieces, snapDate) = latestPiecesSnapshot(finalizedHistory, piecesLeft, piecesLeftDate)
            val photo = (existing ?: AreaPhoto()).copy(
                id = id,
                title = title,
                sharedName = (sharedName ?: existing?.sharedName.orEmpty()).trim(),
                partyName = partyName,
                price = price,
                purchase = purchase,
                category = category,
                tags = tags,
                notes = notes,
                piecesLeft = snapPieces,
                piecesLeftDate = snapDate,
                piecesLeftHistory = finalizedHistory,
                imageUri = imageUri,
                imageBase64 = primaryImg,
                extraImagesBase64 = extraImgs,
                mediaType = mediaType
            )
            repository.upsertPhoto(photo)
                .onSuccess {
                    val banner = if (fittedPhotos.size > 1) {
                        "Saved entry with ${fittedPhotos.size} photos"
                    } else {
                        "Photo saved"
                    }
                    _uiState.update { it.copy(statusBanner = banner) }
                }
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
        sharedName: String = ""
    ) {
        val validEntries = encodedPhotos.filter { it.second.isNotBlank() }
        if (validEntries.isEmpty()) return
        val cleanCategory = category.trim().ifBlank { "Display Shelves" }
        val resolvedTitle = baseTitle.trim().ifBlank {
            photoTitles.firstOrNull { it.isNotBlank() }?.trim().orEmpty().ifBlank { "Shop Photo" }
        }
        val finalizedHistory = finalizePiecesLeftHistory(
            existingHistory = piecesLeftHistory.orEmpty(),
            legacyPiecesLeft = "",
            legacyPiecesLeftDate = "",
            currentPiecesLeft = piecesLeft,
            currentPiecesLeftDate = piecesLeftDate
        )
        val (snapPieces, snapDate) = latestPiecesSnapshot(finalizedHistory, piecesLeft, piecesLeftDate)
        viewModelScope.launch {
            val fitted = withContext(Dispatchers.Default) {
                ImageUtils.fitPhotosForFirestoreBudget(validEntries.map { it.second })
            }
            val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(fitted)
            val model = AreaPhoto(
                title = resolvedTitle,
                sharedName = sharedName.trim(),
                partyName = partyName.trim(),
                price = price.trim(),
                purchase = purchase.trim(),
                category = cleanCategory,
                tags = tags.trim(),
                notes = notes.trim(),
                piecesLeft = snapPieces,
                piecesLeftDate = snapDate,
                piecesLeftHistory = finalizedHistory,
                imageUri = validEntries.firstOrNull()?.first.orEmpty(),
                imageBase64 = primaryImg,
                extraImagesBase64 = extraImgs
            )
            repository.addAreaPhotos(listOf(model))
                .onSuccess {
                    val msg = if (fitted.size > 1) {
                        "1 entry with ${fitted.size} photos saved under \"$cleanCategory\""
                    } else {
                        "Photo saved under \"$cleanCategory\""
                    }
                    _uiState.update { it.copy(statusBanner = msg) }
                }
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
                }
        }
    }

    fun deletePhoto(photoId: String) {
        viewModelScope.launch {
            repository.deletePhoto(photoId)
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                        _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                        _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                        _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
            val resolvedOrderIndex = existing?.orderIndex ?: nextPersonalOrderBase(category)
            val item = (existing ?: ChecklistItem()).copy(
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
            repository.upsertChecklistItem(item)
                .onSuccess {
                    if (fittedPhotos.size > 1) {
                        _uiState.update { it.copy(statusBanner = "Product saved with ${fittedPhotos.size} photos under \"$category\"") }
                    } else if (resolvedPhoto.isNotBlank()) {
                        _uiState.update { it.copy(statusBanner = "Photo note saved under \"$category\"") }
                    }
                }
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
        sharedName: String = ""
    ) {
        val validPhotos = photosBase64.map { it.trim() }.filter { it.isNotBlank() }
        if (validPhotos.isEmpty()) return
        val cleanCategory = category.trim().ifBlank { "General Stock" }
        val resolvedTitle = baseTitle.trim().ifBlank {
            photoTitles.firstOrNull { it.isNotBlank() }?.trim().orEmpty().ifBlank { "Photo Note" }
        }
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
            val fitted = withContext(Dispatchers.Default) {
                ImageUtils.fitPhotosForFirestoreBudget(validPhotos)
            }
            val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(fitted)
            val singleProduct = ChecklistItem(
                title = resolvedTitle,
                sharedName = sharedName.trim(),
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
                }
        }
    }

    fun unselectAllChecklistPhotos() {
        viewModelScope.launch {
            val selectedPhotos = _uiState.value.checklistItems.filter {
                !it.isDeleted && it.imageBase64.isNotBlank() && it.isChecked
            }
            selectedPhotos.forEach { item ->
                repository.upsertChecklistItem(item.copy(isChecked = false))
                    .onFailure { t ->
                        _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
                    }
            }
        }
    }

    fun toggleChecklistItem(item: ChecklistItem) {
        viewModelScope.launch {
            repository.upsertChecklistItem(item.copy(isChecked = !item.isChecked))
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
                }
        }
    }

    fun deleteChecklistItem(itemId: String, permanent: Boolean = false) {
        viewModelScope.launch {
            repository.deleteChecklistItem(itemId, permanent)
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
                }
        }
    }

    fun restoreChecklistItem(itemId: String) {
        viewModelScope.launch {
            repository.restoreChecklistItem(itemId)
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
                }
        }
    }

    // --- SHARED REAL-TIME CHECKLISTS ---
    fun createSharedChecklist(title: String, onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.createSharedChecklist(title)
                .onSuccess { code ->
                    selectSharedChecklist(code)
                    _uiState.update { it.copy(statusBanner = "Public live board $code ready to share") }
                    onCreated(code)
                }
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                orderedCategories = visibleChecklistCategories()
            )
                .onSuccess { code ->
                    selectSharedChecklist(code)
                    _uiState.update { it.copy(statusBanner = "Public live link is ready!") }
                    onReady(code)
                }
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                .catch { handleFlowError(it) }
                .collect { board ->
                    _uiState.update { it.copy(activeSharedBoard = board) }
                }
        }
        sharedItemsJob = viewModelScope.launch {
            repository.observeSharedChecklistItems(code)
                .catch { handleFlowError(it) }
                .collect { items ->
                    _uiState.update { state ->
                        state.copy(
                            activeSharedItems = items,
                            sharedBoardItemsCache = state.sharedBoardItemsCache + (code to items)
                        )
                    }
                }
        }
    }

    fun loadAllBoardsForPhotoLibrary(force: Boolean = false) {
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
            repository.fetchAllSharedBoardItems(boardsToFetch, forceServer = force)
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
                loadAllBoardsForPhotoLibrary(force = true)
                loadAllBillArticles(force = true)
            }
            val firstError = photosRes.exceptionOrNull()
                ?: itemsRes.exceptionOrNull()
                ?: billsRes.exceptionOrNull()
            if (firstError != null) {
                _uiState.update {
                    it.copy(
                        isRefreshingCloud = false,
                        errorMessage = FirestoreError.fromThrowable(firstError).message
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

    fun refreshActiveSharedBoard() {
        val code = _uiState.value.activeSharedCode?.trim()?.takeIf { it.isNotBlank() } ?: return
        if (_uiState.value.isRefreshingCloud) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingCloud = true) }
            repository.refreshSharedBoardFromCloud(code)
                .onSuccess { count ->
                    _uiState.update {
                        it.copy(
                            isRefreshingCloud = false,
                            statusBanner = "Synced shared board ($count items)"
                        )
                    }
                }
                .onFailure { t ->
                    _uiState.update {
                        it.copy(
                            isRefreshingCloud = false,
                            errorMessage = FirestoreError.fromThrowable(t).message
                        )
                    }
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
                            _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                            _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                            _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
        sharedName: String = ""
    ) {
        val code = _uiState.value.activeSharedCode ?: return
        val validPhotos = photosBase64.map { it.trim() }.filter { it.isNotBlank() }
        if (validPhotos.isEmpty()) return
        val cleanCategory = category.trim().ifBlank { "Supplies" }
        val resolvedTitle = baseTitle.trim().ifBlank {
            photoTitles.firstOrNull { it.isNotBlank() }?.trim().orEmpty().ifBlank { "Photo Note" }
        }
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
            val fitted = withContext(Dispatchers.Default) {
                ImageUtils.fitPhotosForFirestoreBudget(validPhotos)
            }
            val (primaryImg, extraImgs) = ImageUtils.splitProductPhotos(fitted)
            val singleProduct = SharedChecklistItem(
                title = resolvedTitle,
                sharedName = sharedName.trim(),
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
                }
        }
    }

    fun unselectAllSharedPhotos() {
        val code = _uiState.value.activeSharedCode ?: return
        viewModelScope.launch {
            val selectedPhotos = _uiState.value.activeSharedItems.filter {
                it.imageBase64.isNotBlank() && it.isChecked
            }
            selectedPhotos.forEach { item ->
                repository.upsertSharedItem(code, item.copy(isChecked = false))
                    .onFailure { t ->
                        _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
                    }
            }
        }
    }

    fun toggleSharedItem(item: SharedChecklistItem) {
        val code = _uiState.value.activeSharedCode ?: return
        viewModelScope.launch {
            repository.upsertSharedItem(code, item.copy(isChecked = !item.isChecked))
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
                }
        }
    }

    fun deleteSharedItem(itemId: String) {
        val code = _uiState.value.activeSharedCode ?: return
        viewModelScope.launch {
            repository.deleteSharedItem(code, itemId)
                .onFailure { t ->
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                        _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                        _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
                }
        }
    }

    // --- BILLS & BILL ARTICLE THUMBNAILS ---
    fun loadAllBillArticles(bills: List<ShopBill> = _uiState.value.bills, force: Boolean = false) {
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
            repository.fetchAllBillArticles(billsToFetch, forceServer = force)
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
                                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
                                }
                        } else {
                            _uiState.update { it.copy(statusBanner = "Bill saved under \"$cleanCategory\"") }
                        }
                        onSaved(savedBillId)
                    }
                    .onFailure { t ->
                        _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                        _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                        _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                        _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                    _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                _uiState.update {
                    it.copy(
                        isLoadingSharedBills = false,
                        errorMessage = FirestoreError.fromThrowable(t).message
                    )
                }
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
                    _uiState.update {
                        it.copy(
                            isLoadingSharedBills = false,
                            errorMessage = FirestoreError.fromThrowable(t).message
                        )
                    }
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
                    _uiState.update {
                        it.copy(
                            isLoadingSharedBills = false,
                            errorMessage = FirestoreError.fromThrowable(t).message
                        )
                    }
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
                        else -> FirestoreError.fromThrowable(t).message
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
                        _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                        _uiState.update { it.copy(errorMessage = FirestoreError.fromThrowable(t).message) }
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
                        shouldReportFeedback && result.errorMessage == null -> "All connected albums are up to date"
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
                val msg = FirestoreError.fromThrowable(t).message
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
