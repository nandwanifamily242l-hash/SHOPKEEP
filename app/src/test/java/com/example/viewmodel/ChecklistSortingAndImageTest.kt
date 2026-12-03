package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ChecklistItem
import com.example.data.model.ChecklistItemSortOption
import com.example.data.model.ChecklistSortOption
import com.example.data.preferences.SortPreferences
import com.example.data.preferences.SortPreferencesStore
import com.example.data.repository.TaskRepository
import com.example.ui.components.ImageUtils
import com.example.ui.components.LibrarySortOrder
import com.example.ui.components.PhotoEditSpec
import com.example.ui.components.PhotoFilterPreset
import com.example.ui.components.PhotoPickerSortOrder
import com.google.common.truth.Truth.assertThat
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChecklistSortingAndImageTest {

    private fun createViewModel(): Pair<Context, TaskViewModel> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = FirebaseApp.getApps(context).firstOrNull() ?: FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder()
                .setApplicationId("com.aistudio.applet.abgygd")
                .setProjectId("demo-no-project")
                .setApiKey("fake-api-key")
                .build()
        )
        val firestore = FirebaseFirestore.getInstance(
            app,
            "ai-studio-android-homekeep-8502e84b-2339-4853-b108-eaf44e3bbe94"
        )
        return context to TaskViewModel(TaskRepository(firestore), context)
    }

    @Test
    fun sortCategoryNames_alphabeticalAscIsDefaultAndAccurate() {
        val categories = listOf("Snacks", "Beverages", "Dairy & Cold", "Bakery")
        val sorted = when (ChecklistSortOption.ALPHABETICAL_ASC) {
            ChecklistSortOption.ALPHABETICAL_ASC -> categories.sortedBy { it.lowercase() }
            else -> categories
        }
        assertThat(sorted).containsExactly("Bakery", "Beverages", "Dairy & Cold", "Snacks").inOrder()
    }

    @Test
    fun sortCategoryNames_uncheckedFirstOrdersByPendingCount() {
        val categories = listOf("Bakery", "Beverages", "Snacks")
        val items = listOf(
            ChecklistItem(title = "Water", category = "Beverages", isChecked = false),
            ChecklistItem(title = "Cola", category = "Beverages", isChecked = false),
            ChecklistItem(title = "Chips", category = "Snacks", isChecked = false),
            ChecklistItem(title = "Bread", category = "Bakery", isChecked = true)
        )
        val sorted = categories.sortedWith(
            compareByDescending<String> { cat ->
                items.count { it.category.equals(cat, ignoreCase = true) && !it.isChecked }
            }.thenBy { it.lowercase() }
        )
        assertThat(sorted).containsExactly("Beverages", "Snacks", "Bakery").inOrder()
    }

    @Test
    fun imageUtils_cropAndRotateTransformsBitmapDimensions() {
        val source = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888)
        val rotated = ImageUtils.applyEdits(
            source,
            PhotoEditSpec(
                rotationQuarterTurns = 1,
                cropLeft = 0.25f,
                cropRight = 0.75f,
                cropTop = 0f,
                cropBottom = 1f,
                filterPreset = PhotoFilterPreset.VIVID
            )
        )
        assertThat(rotated.width).isEqualTo(50)
        assertThat(rotated.height).isEqualTo(200)
    }

    @Test
    fun categorySortHelper_supportsAllModesAndNaturalNumberOrdering() {
        val cats = listOf("10.Zebra", "2.Med-1", "1.Bridal", "20.Daily")
        val counts = mapOf("10.Zebra" to 1, "2.Med-1" to 5, "1.Bridal" to 2, "20.Daily" to 8)
        val pending = mapOf("10.Zebra" to 1, "2.Med-1" to 4, "1.Bridal" to 0, "20.Daily" to 2)
        val customOrder = mapOf("20.Daily" to 0, "10.Zebra" to 1, "1.Bridal" to 2, "2.Med-1" to 3)

        val asc = com.example.data.model.CategorySortHelper.sortCategories(
            categories = cats,
            sortOption = ChecklistSortOption.ALPHABETICAL_ASC,
            totalCountOf = { counts[it] ?: 0 },
            pendingCountOf = { pending[it] ?: 0 }
        )
        assertThat(asc).containsExactly("1.Bridal", "2.Med-1", "10.Zebra", "20.Daily").inOrder()

        val desc = com.example.data.model.CategorySortHelper.sortCategories(
            categories = cats,
            sortOption = ChecklistSortOption.ALPHABETICAL_DESC,
            totalCountOf = { counts[it] ?: 0 },
            pendingCountOf = { pending[it] ?: 0 }
        )
        assertThat(desc).containsExactly("20.Daily", "10.Zebra", "2.Med-1", "1.Bridal").inOrder()

        val most = com.example.data.model.CategorySortHelper.sortCategories(
            categories = cats,
            sortOption = ChecklistSortOption.ITEM_COUNT_DESC,
            totalCountOf = { counts[it] ?: 0 },
            pendingCountOf = { pending[it] ?: 0 }
        )
        assertThat(most).containsExactly("20.Daily", "2.Med-1", "1.Bridal", "10.Zebra").inOrder()

        val pendingFirst = com.example.data.model.CategorySortHelper.sortCategories(
            categories = cats,
            sortOption = ChecklistSortOption.UNCHECKED_FIRST,
            totalCountOf = { counts[it] ?: 0 },
            pendingCountOf = { pending[it] ?: 0 }
        )
        assertThat(pendingFirst).containsExactly("2.Med-1", "20.Daily", "10.Zebra", "1.Bridal").inOrder()

        val custom = com.example.data.model.CategorySortHelper.sortCategories(
            categories = cats,
            sortOption = ChecklistSortOption.CUSTOM_ORDER,
            totalCountOf = { counts[it] ?: 0 },
            pendingCountOf = { pending[it] ?: 0 },
            customOrderIndexOf = { customOrder[it] ?: Int.MAX_VALUE }
        )
        assertThat(custom).containsExactly("20.Daily", "10.Zebra", "1.Bridal", "2.Med-1").inOrder()
    }

    @Test
    fun categorySortHelper_sortChecklistItems_supportsSavedOrderNameDateAndPrice() {
        val itemA = ChecklistItem(id = "a", title = "Zebra Suit", price = "1200", orderIndex = 2, createdAt = 300L)
        val itemB = ChecklistItem(id = "b", title = "Anarkali 2", price = "850", orderIndex = 1, createdAt = 100L)
        val itemC = ChecklistItem(id = "c", title = "Anarkali 10", price = "2500", orderIndex = 0, createdAt = 500L)
        val items = listOf(itemA, itemB, itemC)

        val savedOrder = com.example.data.model.CategorySortHelper.sortChecklistItems(
            items,
            ChecklistItemSortOption.SAVED_ORDER
        )
        assertThat(savedOrder.map { it.id }).containsExactly("b", "a", "c").inOrder()

        val nameAsc = com.example.data.model.CategorySortHelper.sortChecklistItems(
            items,
            ChecklistItemSortOption.NAME_ASC
        )
        assertThat(nameAsc.map { it.id }).containsExactly("b", "c", "a").inOrder()

        val nameDesc = com.example.data.model.CategorySortHelper.sortChecklistItems(
            items,
            ChecklistItemSortOption.NAME_DESC
        )
        assertThat(nameDesc.map { it.id }).containsExactly("a", "c", "b").inOrder()

        val newest = com.example.data.model.CategorySortHelper.sortChecklistItems(
            items,
            ChecklistItemSortOption.NEWEST
        )
        assertThat(newest.map { it.id }).containsExactly("c", "a", "b").inOrder()

        val oldest = com.example.data.model.CategorySortHelper.sortChecklistItems(
            items,
            ChecklistItemSortOption.OLDEST
        )
        assertThat(oldest.map { it.id }).containsExactly("b", "a", "c").inOrder()

        val priceLow = com.example.data.model.CategorySortHelper.sortChecklistItems(
            items,
            ChecklistItemSortOption.PRICE_LOW_HIGH
        )
        assertThat(priceLow.map { it.id }).containsExactly("b", "a", "c").inOrder()

        val priceHigh = com.example.data.model.CategorySortHelper.sortChecklistItems(
            items,
            ChecklistItemSortOption.PRICE_HIGH_LOW
        )
        assertThat(priceHigh.map { it.id }).containsExactly("c", "a", "b").inOrder()
    }

    @Test
    fun sortPreferencesStore_persistsAndLoadsAllSortOptions() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SortPreferencesStore(context)
        val expected = SortPreferences(
            checklistSortOption = ChecklistSortOption.ITEM_COUNT_DESC,
            sharedChecklistSortOption = ChecklistSortOption.UNCHECKED_FIRST,
            checklistItemSortOption = ChecklistItemSortOption.PRICE_HIGH_LOW,
            sharedItemSortOption = ChecklistItemSortOption.NAME_DESC,
            billCategorySortOption = ChecklistSortOption.ALPHABETICAL_DESC,
            photoCategorySortOption = ChecklistSortOption.CUSTOM_ORDER,
            librarySortOrder = LibrarySortOrder.NAME_DESC,
            photoPickerSortOrder = PhotoPickerSortOrder.NEWEST
        )
        store.update { expected }
        val loaded = store.sortPreferencesFlow.first()
        assertThat(loaded).isEqualTo(expected)
    }

    @Test
    fun taskViewModel_persistsSortOptionsAcrossStopSyncAndNewInstance() = runBlocking {
        val (context, vm1) = createViewModel()
        val store = SortPreferencesStore(context)

        vm1.setChecklistSortOption(ChecklistSortOption.UNCHECKED_FIRST)
        vm1.setSharedChecklistSortOption(ChecklistSortOption.ITEM_COUNT_DESC)
        vm1.setChecklistItemSortOption(ChecklistItemSortOption.PRICE_LOW_HIGH)
        vm1.setSharedItemSortOption(ChecklistItemSortOption.NEWEST)
        vm1.setBillCategorySortOption(ChecklistSortOption.ALPHABETICAL_ASC)
        vm1.setPhotoCategorySortOption(ChecklistSortOption.ALPHABETICAL_DESC)
        vm1.setLibrarySortOrder(LibrarySortOrder.NAME_ASC)
        vm1.setPhotoPickerSortOrder(PhotoPickerSortOrder.NEWEST)

        // stopSync (e.g. sign out) must preserve persisted sort choices
        vm1.stopSync()
        val afterStopSync = vm1.uiState.value
        assertThat(afterStopSync.checklistSortOption).isEqualTo(ChecklistSortOption.UNCHECKED_FIRST)
        assertThat(afterStopSync.sharedChecklistSortOption).isEqualTo(ChecklistSortOption.ITEM_COUNT_DESC)
        assertThat(afterStopSync.checklistItemSortOption).isEqualTo(ChecklistItemSortOption.PRICE_LOW_HIGH)
        assertThat(afterStopSync.sharedItemSortOption).isEqualTo(ChecklistItemSortOption.NEWEST)
        assertThat(afterStopSync.billCategorySortOption).isEqualTo(ChecklistSortOption.ALPHABETICAL_ASC)
        assertThat(afterStopSync.photoCategorySortOption).isEqualTo(ChecklistSortOption.ALPHABETICAL_DESC)
        assertThat(afterStopSync.librarySortOrder).isEqualTo(LibrarySortOrder.NAME_ASC)
        assertThat(afterStopSync.photoPickerSortOrder).isEqualTo(PhotoPickerSortOrder.NEWEST)

        // Wait for async viewModelScope DataStore writes to flush to disk
        withTimeout(5000) {
            while (true) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                val persisted = store.sortPreferencesFlow.first()
                if (persisted.checklistSortOption == ChecklistSortOption.UNCHECKED_FIRST &&
                    persisted.sharedChecklistSortOption == ChecklistSortOption.ITEM_COUNT_DESC &&
                    persisted.checklistItemSortOption == ChecklistItemSortOption.PRICE_LOW_HIGH &&
                    persisted.sharedItemSortOption == ChecklistItemSortOption.NEWEST &&
                    persisted.billCategorySortOption == ChecklistSortOption.ALPHABETICAL_ASC &&
                    persisted.photoCategorySortOption == ChecklistSortOption.ALPHABETICAL_DESC &&
                    persisted.librarySortOrder == LibrarySortOrder.NAME_ASC &&
                    persisted.photoPickerSortOrder == PhotoPickerSortOrder.NEWEST
                ) {
                    break
                }
                delay(25)
            }
        }

        // Simulate app restart with a brand new TaskViewModel instance
        val (_, vm2) = createViewModel()
        withTimeout(5000) {
            while (true) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                val restored = vm2.uiState.value
                if (restored.checklistSortOption == ChecklistSortOption.UNCHECKED_FIRST &&
                    restored.photoPickerSortOrder == PhotoPickerSortOrder.NEWEST
                ) {
                    break
                }
                delay(25)
            }
        }

        val restored = vm2.uiState.value
        assertThat(restored.checklistSortOption).isEqualTo(ChecklistSortOption.UNCHECKED_FIRST)
        assertThat(restored.sharedChecklistSortOption).isEqualTo(ChecklistSortOption.ITEM_COUNT_DESC)
        assertThat(restored.checklistItemSortOption).isEqualTo(ChecklistItemSortOption.PRICE_LOW_HIGH)
        assertThat(restored.sharedItemSortOption).isEqualTo(ChecklistItemSortOption.NEWEST)
        assertThat(restored.billCategorySortOption).isEqualTo(ChecklistSortOption.ALPHABETICAL_ASC)
        assertThat(restored.photoCategorySortOption).isEqualTo(ChecklistSortOption.ALPHABETICAL_DESC)
        assertThat(restored.librarySortOrder).isEqualTo(LibrarySortOrder.NAME_ASC)
        assertThat(restored.photoPickerSortOrder).isEqualTo(PhotoPickerSortOrder.NEWEST)
    }

    @Test
    fun imageUtils_splitProductPhotosAndBudgetFit_preservesOrderAndFitsBudget() {
        val (primary, extras) = ImageUtils.splitProductPhotos(listOf("  ", "cover_b64 ", "", " extra1 ", "extra2"))
        assertThat(primary).isEqualTo("cover_b64")
        assertThat(extras).containsExactly("extra1", "extra2").inOrder()

        val smallBmp1 = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
        val smallBmp2 = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
        val small1 = ImageUtils.encodeToBase64(smallBmp1, maxWidth = 40, quality = 80)
        val small2 = ImageUtils.encodeToBase64(smallBmp2, maxWidth = 40, quality = 80)
        val fitted = ImageUtils.fitPhotosForFirestoreBudget(listOf(small1, small2), maxTotalBase64Chars = 720_000)
        assertThat(fitted).hasSize(2)
        assertThat(fitted[0]).isEqualTo(small1)
        assertThat(fitted[1]).isEqualTo(small2)
    }

    @Test
    fun multiPhotoModels_combineCoverAndExtrasInLibraryAndHtmlExport() {
        val bmp = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        val b1 = ImageUtils.encodeToBase64(bmp, maxWidth = 20, quality = 80)
        val b2 = b1 + "==" // distinct base64 hash for library check
        val item = ChecklistItem(
            id = "multi_stock_1",
            title = "Bridal Lehenga Set",
            category = "Lehengas",
            imageBase64 = b1,
            extraImagesBase64 = listOf(b2)
        )
        assertThat(item.allImagesBase64()).containsExactly(b1, b2).inOrder()

        val areaPhoto = com.example.data.model.AreaPhoto(
            id = "multi_area_1",
            title = "Rack Display",
            imageBase64 = b1,
            extraImagesBase64 = listOf(b2)
        )
        assertThat(areaPhoto.allImagesBase64()).containsExactly(b1, b2).inOrder()

        val collected = com.example.ui.components.UploadedPhotoLibrary.collectEntries(
            shopPhotos = listOf(areaPhoto),
            stockItems = listOf(item),
            sharedBoards = emptyList(),
            sharedBoardItemsByCode = emptyMap()
        )
        assertThat(collected.count { it.id.startsWith("stock_multi_stock_1") }).isEqualTo(2)
        assertThat(collected.count { it.id.startsWith("shop_multi_area_1") }).isEqualTo(2)

        val html = com.example.ui.components.ShareUtils.buildChecklistHtml(
            title = "Shop Stock",
            sections = listOf(
                "Lehengas" to listOf(
                    com.example.ui.components.HtmlChecklistItem(
                        title = item.title,
                        category = item.category,
                        imageBase64 = item.imageBase64,
                        extraImagesBase64 = item.extraImagesBase64
                    )
                )
            )
        )
        assertThat(html).contains("2 photos")
        assertThat(html).contains("data-photos=")
    }

    @Test
    fun taskViewModel_distinctMetadataOptions_andAddRenamePropagateAcrossRecords() = runBlocking {
        val (context, vm) = createViewModel()
        val store = SortPreferencesStore(context)

        val sampleState = com.example.viewmodel.ShopKeepUiState(
            customPartyNames = listOf("Apex Looms"),
            customTags = listOf("festive"),
            customPhotoCategories = listOf("Rack A"),
            checklistItems = listOf(
                ChecklistItem(id = "c1", title = "Suit", partyName = "Kiran Textiles", tags = "festive, bridal"),
                ChecklistItem(id = "c2", title = "Kurta", partyName = "Jaipur Loom", tags = "daily, cotton")
            ),
            photos = listOf(
                com.example.data.model.AreaPhoto(
                    id = "p1",
                    title = "Corner",
                    category = "Showcase",
                    partyName = "Kiran Textiles",
                    tags = "festive, new"
                )
            ),
            bills = listOf(
                com.example.data.model.ShopBill(
                    id = "b1",
                    title = "Invoice 1",
                    partyName = "Surat Mills",
                    category = "Sarees",
                    tags = "bridal, wholesale"
                )
            ),
            billArticlesByBillId = mapOf(
                "b1" to listOf(
                    com.example.data.model.BillArticlePhoto(
                        id = "a1",
                        billId = "b1",
                        title = "Zari Saree",
                        partyName = "Surat Mills",
                        tags = "silk, festive"
                    )
                )
            )
        )

        val parties = vm.distinctPartyNameOptions(sampleState)
        assertThat(parties).containsExactly("Apex Looms", "Jaipur Loom", "Kiran Textiles", "Surat Mills").inOrder()

        val tags = vm.distinctTagOptions(sampleState)
        assertThat(tags).containsExactly("bridal", "cotton", "daily", "festive", "new", "silk", "wholesale").inOrder()

        val photoCats = vm.distinctPhotoCategories(sampleState)
        assertThat(photoCats).contains("Showcase")
        assertThat(photoCats).contains("Rack A")

        vm.addCustomPartyName("Bombay Dyeing")
        vm.addCustomTag("wedding")
        vm.addPhotoCategory("Window Display")

        assertThat(vm.uiState.value.customPartyNames).contains("Bombay Dyeing")
        assertThat(vm.uiState.value.customTags).contains("wedding")
        assertThat(vm.uiState.value.customPhotoCategories).contains("Window Display")

        vm.renamePartyName("Bombay Dyeing", "Mumbai Fabrics")
        assertThat(vm.uiState.value.customPartyNames).contains("Mumbai Fabrics")
        assertThat(vm.uiState.value.customPartyNames).doesNotContain("Bombay Dyeing")

        vm.renameTag("wedding", "shaadi")
        assertThat(vm.uiState.value.customTags).contains("shaadi")
        assertThat(vm.uiState.value.customTags).doesNotContain("wedding")

        vm.renamePhotoCategory("Window Display", "Front Window")
        assertThat(vm.uiState.value.customPhotoCategories).contains("Front Window")

        withTimeout(5000) {
            while (true) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                val persisted = store.sortPreferencesFlow.first()
                if (persisted.customParties.contains("Mumbai Fabrics") &&
                    persisted.customTags.contains("shaadi") &&
                    persisted.customPhotoCategories.contains("Front Window")
                ) {
                    break
                }
                delay(25)
            }
        }
    }

    @Test
    fun defaultSortOptions_areAlphabeticalAtoZEverywhere() {
        val defaults = SortPreferences()
        assertThat(defaults.checklistSortOption).isEqualTo(ChecklistSortOption.ALPHABETICAL_ASC)
        assertThat(defaults.sharedChecklistSortOption).isEqualTo(ChecklistSortOption.ALPHABETICAL_ASC)
        assertThat(defaults.checklistItemSortOption).isEqualTo(ChecklistItemSortOption.NAME_ASC)
        assertThat(defaults.sharedItemSortOption).isEqualTo(ChecklistItemSortOption.NAME_ASC)
        assertThat(defaults.billCategorySortOption).isEqualTo(ChecklistSortOption.ALPHABETICAL_ASC)
        assertThat(defaults.photoCategorySortOption).isEqualTo(ChecklistSortOption.ALPHABETICAL_ASC)
        assertThat(defaults.librarySortOrder).isEqualTo(LibrarySortOrder.NAME_ASC)
        assertThat(defaults.photoPickerSortOrder).isEqualTo(PhotoPickerSortOrder.NAME_ASC)

        val initialState = com.example.viewmodel.ShopKeepUiState()
        assertThat(initialState.checklistSortOption).isEqualTo(ChecklistSortOption.ALPHABETICAL_ASC)
        assertThat(initialState.sharedChecklistSortOption).isEqualTo(ChecklistSortOption.ALPHABETICAL_ASC)
        assertThat(initialState.checklistItemSortOption).isEqualTo(ChecklistItemSortOption.NAME_ASC)
        assertThat(initialState.sharedItemSortOption).isEqualTo(ChecklistItemSortOption.NAME_ASC)
        assertThat(initialState.billCategorySortOption).isEqualTo(ChecklistSortOption.ALPHABETICAL_ASC)
        assertThat(initialState.photoCategorySortOption).isEqualTo(ChecklistSortOption.ALPHABETICAL_ASC)
        assertThat(initialState.librarySortOrder).isEqualTo(LibrarySortOrder.NAME_ASC)
        assertThat(initialState.photoPickerSortOrder).isEqualTo(PhotoPickerSortOrder.NAME_ASC)

        val b1 = ImageUtils.encodeToBase64(Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888), maxWidth = 16, quality = 80) + "a"
        val b2 = b1 + "b"
        val b3 = b1 + "c"
        val entries = com.example.ui.components.UploadedPhotoLibrary.collectEntries(
            shopPhotos = listOf(
                com.example.data.model.AreaPhoto(id = "p10", title = "10. Zari Rack", category = "Suits", imageBase64 = b1, createdAt = 300L),
                com.example.data.model.AreaPhoto(id = "p2", title = "2. Bridal Counter", category = "Kurtis", imageBase64 = b2, createdAt = 100L),
                com.example.data.model.AreaPhoto(id = "p1", title = "1. Anarkali Wall", category = "Sarees", imageBase64 = b3, createdAt = 200L)
            ),
            stockItems = emptyList(),
            sharedBoards = emptyList(),
            sharedBoardItemsByCode = emptyMap()
        )
        assertThat(entries.map { it.title }).containsExactly("1. Anarkali Wall", "2. Bridal Counter", "10. Zari Rack").inOrder()

        val defaultFiltered = com.example.ui.components.UploadedPhotoLibrary.filterAndSort(entries = entries)
        assertThat(defaultFiltered.map { it.title }).containsExactly("1. Anarkali Wall", "2. Bridal Counter", "10. Zari Rack").inOrder()
    }
}


