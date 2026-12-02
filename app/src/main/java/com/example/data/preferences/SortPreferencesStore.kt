package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ChecklistItemSortOption
import com.example.data.model.ChecklistSortOption
import com.example.ui.components.LibrarySortOrder
import com.example.ui.components.PhotoPickerSortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.sortPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "shopkeep_sort_preferences"
)

data class SortPreferences(
    val checklistSortOption: ChecklistSortOption = ChecklistSortOption.ALPHABETICAL_ASC,
    val sharedChecklistSortOption: ChecklistSortOption = ChecklistSortOption.ALPHABETICAL_ASC,
    val checklistItemSortOption: ChecklistItemSortOption = ChecklistItemSortOption.SAVED_ORDER,
    val sharedItemSortOption: ChecklistItemSortOption = ChecklistItemSortOption.SAVED_ORDER,
    val billCategorySortOption: ChecklistSortOption = ChecklistSortOption.CUSTOM_ORDER,
    val photoCategorySortOption: ChecklistSortOption = ChecklistSortOption.ALPHABETICAL_ASC,
    val librarySortOrder: LibrarySortOrder = LibrarySortOrder.NEWEST,
    val photoPickerSortOrder: PhotoPickerSortOrder = PhotoPickerSortOrder.NAME_ASC
)

class SortPreferencesStore(context: Context) {
    private val dataStore = context.applicationContext.sortPreferencesDataStore

    val sortPreferencesFlow: Flow<SortPreferences> = dataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            SortPreferences(
                checklistSortOption = parseEnum(
                    prefs[KEY_CHECKLIST_CATEGORY_SORT],
                    ChecklistSortOption.ALPHABETICAL_ASC
                ),
                sharedChecklistSortOption = parseEnum(
                    prefs[KEY_SHARED_CATEGORY_SORT],
                    ChecklistSortOption.ALPHABETICAL_ASC
                ),
                checklistItemSortOption = parseEnum(
                    prefs[KEY_CHECKLIST_ITEM_SORT],
                    ChecklistItemSortOption.SAVED_ORDER
                ),
                sharedItemSortOption = parseEnum(
                    prefs[KEY_SHARED_ITEM_SORT],
                    ChecklistItemSortOption.SAVED_ORDER
                ),
                billCategorySortOption = parseEnum(
                    prefs[KEY_BILL_CATEGORY_SORT],
                    ChecklistSortOption.CUSTOM_ORDER
                ),
                photoCategorySortOption = parseEnum(
                    prefs[KEY_PHOTO_CATEGORY_SORT],
                    ChecklistSortOption.ALPHABETICAL_ASC
                ),
                librarySortOrder = parseEnum(
                    prefs[KEY_LIBRARY_SORT],
                    LibrarySortOrder.NEWEST
                ),
                photoPickerSortOrder = parseEnum(
                    prefs[KEY_PICKER_SORT],
                    PhotoPickerSortOrder.NAME_ASC
                )
            )
        }

    suspend fun update(transform: (SortPreferences) -> SortPreferences) {
        dataStore.edit { prefs ->
            val current = SortPreferences(
                checklistSortOption = parseEnum(
                    prefs[KEY_CHECKLIST_CATEGORY_SORT],
                    ChecklistSortOption.ALPHABETICAL_ASC
                ),
                sharedChecklistSortOption = parseEnum(
                    prefs[KEY_SHARED_CATEGORY_SORT],
                    ChecklistSortOption.ALPHABETICAL_ASC
                ),
                checklistItemSortOption = parseEnum(
                    prefs[KEY_CHECKLIST_ITEM_SORT],
                    ChecklistItemSortOption.SAVED_ORDER
                ),
                sharedItemSortOption = parseEnum(
                    prefs[KEY_SHARED_ITEM_SORT],
                    ChecklistItemSortOption.SAVED_ORDER
                ),
                billCategorySortOption = parseEnum(
                    prefs[KEY_BILL_CATEGORY_SORT],
                    ChecklistSortOption.CUSTOM_ORDER
                ),
                photoCategorySortOption = parseEnum(
                    prefs[KEY_PHOTO_CATEGORY_SORT],
                    ChecklistSortOption.ALPHABETICAL_ASC
                ),
                librarySortOrder = parseEnum(
                    prefs[KEY_LIBRARY_SORT],
                    LibrarySortOrder.NEWEST
                ),
                photoPickerSortOrder = parseEnum(
                    prefs[KEY_PICKER_SORT],
                    PhotoPickerSortOrder.NAME_ASC
                )
            )
            val updated = transform(current)
            prefs[KEY_CHECKLIST_CATEGORY_SORT] = updated.checklistSortOption.name
            prefs[KEY_SHARED_CATEGORY_SORT] = updated.sharedChecklistSortOption.name
            prefs[KEY_CHECKLIST_ITEM_SORT] = updated.checklistItemSortOption.name
            prefs[KEY_SHARED_ITEM_SORT] = updated.sharedItemSortOption.name
            prefs[KEY_BILL_CATEGORY_SORT] = updated.billCategorySortOption.name
            prefs[KEY_PHOTO_CATEGORY_SORT] = updated.photoCategorySortOption.name
            prefs[KEY_LIBRARY_SORT] = updated.librarySortOrder.name
            prefs[KEY_PICKER_SORT] = updated.photoPickerSortOrder.name
        }
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }

    private companion object {
        val KEY_CHECKLIST_CATEGORY_SORT = stringPreferencesKey("checklist_category_sort")
        val KEY_SHARED_CATEGORY_SORT = stringPreferencesKey("shared_category_sort")
        val KEY_CHECKLIST_ITEM_SORT = stringPreferencesKey("checklist_item_sort")
        val KEY_SHARED_ITEM_SORT = stringPreferencesKey("shared_item_sort")
        val KEY_BILL_CATEGORY_SORT = stringPreferencesKey("bill_category_sort")
        val KEY_PHOTO_CATEGORY_SORT = stringPreferencesKey("photo_category_sort")
        val KEY_LIBRARY_SORT = stringPreferencesKey("library_sort")
        val KEY_PICKER_SORT = stringPreferencesKey("picker_sort")
    }
}
