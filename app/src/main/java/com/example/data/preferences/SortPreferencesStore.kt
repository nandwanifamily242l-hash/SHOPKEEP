package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CategorySortHelper
import com.example.data.model.ChecklistItemSortOption
import com.example.data.model.ChecklistSortOption
import com.example.data.model.DEFAULT_SHARED_BOARD_CATEGORIES
import com.example.data.model.DefaultSharedCategoryHelper
import com.example.ui.components.LibrarySortOrder
import com.example.ui.components.PhotoPickerSortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import java.io.IOException

private val Context.sortPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "shopkeep_sort_preferences"
)

data class SortPreferences(
    val checklistSortOption: ChecklistSortOption = ChecklistSortOption.ALPHABETICAL_ASC,
    val sharedChecklistSortOption: ChecklistSortOption = ChecklistSortOption.ALPHABETICAL_ASC,
    val checklistItemSortOption: ChecklistItemSortOption = ChecklistItemSortOption.NAME_ASC,
    val sharedItemSortOption: ChecklistItemSortOption = ChecklistItemSortOption.NAME_ASC,
    val billCategorySortOption: ChecklistSortOption = ChecklistSortOption.ALPHABETICAL_ASC,
    val photoCategorySortOption: ChecklistSortOption = ChecklistSortOption.ALPHABETICAL_ASC,
    val librarySortOrder: LibrarySortOrder = LibrarySortOrder.NAME_ASC,
    val photoPickerSortOrder: PhotoPickerSortOrder = PhotoPickerSortOrder.NAME_ASC,
    val customParties: List<String> = emptyList(),
    val customTags: List<String> = emptyList(),
    val customPhotoCategories: List<String> = emptyList(),
    val hiddenPhotoCategories: List<String> = emptyList(),
    val sharedBoardSortOption: ChecklistSortOption = ChecklistSortOption.ALPHABETICAL_ASC,
    val billArticleSortOption: ChecklistItemSortOption = ChecklistItemSortOption.NAME_ASC,
    val inventoryLowStockThreshold: Int = 3,
    val defaultSharedCategories: List<String> = DEFAULT_SHARED_BOARD_CATEGORIES,
    val hasCustomDefaultSharedCategories: Boolean = false
)

class SortPreferencesStore(context: Context) {
    private val dataStore = context.applicationContext.sortPreferencesDataStore

    val sortPreferencesFlow: Flow<SortPreferences> = dataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs -> readFromPreferences(prefs) }

    suspend fun update(transform: (SortPreferences) -> SortPreferences) {
        dataStore.edit { prefs ->
            val current = readFromPreferences(prefs)
            val updated = transform(current)
            prefs[KEY_CHECKLIST_CATEGORY_SORT] = updated.checklistSortOption.name
            prefs[KEY_SHARED_CATEGORY_SORT] = updated.sharedChecklistSortOption.name
            prefs[KEY_CHECKLIST_ITEM_SORT] = updated.checklistItemSortOption.name
            prefs[KEY_SHARED_ITEM_SORT] = updated.sharedItemSortOption.name
            prefs[KEY_BILL_CATEGORY_SORT] = updated.billCategorySortOption.name
            prefs[KEY_PHOTO_CATEGORY_SORT] = updated.photoCategorySortOption.name
            prefs[KEY_LIBRARY_SORT] = updated.librarySortOrder.name
            prefs[KEY_PICKER_SORT] = updated.photoPickerSortOrder.name
            prefs[KEY_CUSTOM_PARTIES] = cleanOptions(updated.customParties).toSet()
            prefs[KEY_CUSTOM_TAGS] = cleanOptions(updated.customTags).toSet()
            prefs[KEY_CUSTOM_PHOTO_CATEGORIES] = cleanOptions(updated.customPhotoCategories).toSet()
            prefs[KEY_HIDDEN_PHOTO_CATEGORIES] = cleanOptions(updated.hiddenPhotoCategories).toSet()
            prefs[KEY_SHARED_BOARD_SORT] = updated.sharedBoardSortOption.name
            prefs[KEY_BILL_ARTICLE_SORT] = updated.billArticleSortOption.name
            prefs[KEY_INVENTORY_LOW_STOCK_THRESHOLD] = updated.inventoryLowStockThreshold.coerceIn(1, 500)
            val normalizedDefaults = DefaultSharedCategoryHelper.normalize(updated.defaultSharedCategories)
            prefs[KEY_HAS_CUSTOM_DEFAULT_SHARED_CATEGORIES] = updated.hasCustomDefaultSharedCategories
            prefs[KEY_DEFAULT_SHARED_CATEGORIES_JSON] = encodeOrderedList(
                if (updated.hasCustomDefaultSharedCategories) normalizedDefaults else DEFAULT_SHARED_BOARD_CATEGORIES
            )
        }
    }

    private fun readFromPreferences(prefs: Preferences): SortPreferences {
        val hasCustomDefaults = prefs[KEY_HAS_CUSTOM_DEFAULT_SHARED_CATEGORIES] ?: false
        val parsedDefaults = if (hasCustomDefaults) {
            decodeOrderedList(prefs[KEY_DEFAULT_SHARED_CATEGORIES_JSON])
        } else {
            DEFAULT_SHARED_BOARD_CATEGORIES
        }
        return SortPreferences(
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
                ChecklistItemSortOption.NAME_ASC
            ),
            sharedItemSortOption = parseEnum(
                prefs[KEY_SHARED_ITEM_SORT],
                ChecklistItemSortOption.NAME_ASC
            ),
            billCategorySortOption = parseEnum(
                prefs[KEY_BILL_CATEGORY_SORT],
                ChecklistSortOption.ALPHABETICAL_ASC
            ),
            photoCategorySortOption = parseEnum(
                prefs[KEY_PHOTO_CATEGORY_SORT],
                ChecklistSortOption.ALPHABETICAL_ASC
            ),
            librarySortOrder = parseEnum(
                prefs[KEY_LIBRARY_SORT],
                LibrarySortOrder.NAME_ASC
            ),
            photoPickerSortOrder = parseEnum(
                prefs[KEY_PICKER_SORT],
                PhotoPickerSortOrder.NAME_ASC
            ),
            customParties = cleanOptions(prefs[KEY_CUSTOM_PARTIES]?.toList().orEmpty()),
            customTags = cleanOptions(prefs[KEY_CUSTOM_TAGS]?.toList().orEmpty()),
            customPhotoCategories = cleanOptions(prefs[KEY_CUSTOM_PHOTO_CATEGORIES]?.toList().orEmpty()),
            hiddenPhotoCategories = cleanOptions(prefs[KEY_HIDDEN_PHOTO_CATEGORIES]?.toList().orEmpty()),
            sharedBoardSortOption = parseEnum(
                prefs[KEY_SHARED_BOARD_SORT],
                ChecklistSortOption.ALPHABETICAL_ASC
            ),
            billArticleSortOption = parseEnum(
                prefs[KEY_BILL_ARTICLE_SORT],
                ChecklistItemSortOption.NAME_ASC
            ),
            inventoryLowStockThreshold = (prefs[KEY_INVENTORY_LOW_STOCK_THRESHOLD] ?: 3).coerceIn(1, 500),
            defaultSharedCategories = parsedDefaults,
            hasCustomDefaultSharedCategories = hasCustomDefaults
        )
    }

    private fun encodeOrderedList(list: List<String>): String {
        val arr = JSONArray()
        DefaultSharedCategoryHelper.normalize(list).forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeOrderedList(rawJson: String?): List<String> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            val result = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val value = arr.optString(i).trim()
                if (value.isNotEmpty()) result.add(value)
            }
            DefaultSharedCategoryHelper.normalize(result)
        }.getOrElse { emptyList() }
    }

    private fun cleanOptions(raw: List<String>): List<String> =
        raw.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedWith { a, b -> CategorySortHelper.compareNaturally(a, b) }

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
        val KEY_CUSTOM_PARTIES = stringSetPreferencesKey("custom_parties")
        val KEY_CUSTOM_TAGS = stringSetPreferencesKey("custom_tags")
        val KEY_CUSTOM_PHOTO_CATEGORIES = stringSetPreferencesKey("custom_photo_categories")
        val KEY_HIDDEN_PHOTO_CATEGORIES = stringSetPreferencesKey("hidden_photo_categories")
        val KEY_SHARED_BOARD_SORT = stringPreferencesKey("shared_board_sort")
        val KEY_BILL_ARTICLE_SORT = stringPreferencesKey("bill_article_sort")
        val KEY_INVENTORY_LOW_STOCK_THRESHOLD = intPreferencesKey("inventory_low_stock_threshold")
        val KEY_DEFAULT_SHARED_CATEGORIES_JSON = stringPreferencesKey("default_shared_categories_json")
        val KEY_HAS_CUSTOM_DEFAULT_SHARED_CATEGORIES = booleanPreferencesKey("has_custom_default_shared_categories")
    }
}
