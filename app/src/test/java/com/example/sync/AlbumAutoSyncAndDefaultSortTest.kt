package com.example.sync

import com.example.data.model.AreaPhoto
import com.example.data.model.BillArticlePhoto
import com.example.data.model.CategorySortHelper
import com.example.data.model.ChecklistItem
import com.example.data.model.ChecklistItemSortOption
import com.example.data.model.ChecklistSortOption
import com.example.data.model.SharedChecklist
import com.example.data.preferences.SortPreferences
import com.example.ui.components.DeviceAlbumBrowser
import com.example.ui.components.HtmlChecklistItem
import com.example.ui.components.PhotoPickerSortOrder
import com.example.ui.components.PickerPhotoItem
import com.example.ui.components.ShareUtils
import com.example.viewmodel.ShopKeepUiState
import com.example.viewmodel.TaskViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumAutoSyncAndDefaultSortTest {

    @Test
    fun albumSyncRule_defaultsSkipPreviouslyUploadedTrue() {
        val rule = AlbumSyncRule(
            treeUri = "content://com.android.externalstorage.documents/tree/primary%3ASarees",
            albumName = "Sarees"
        )
        assertTrue(rule.skipPreviouslyUploaded)
        assertTrue(rule.autoSyncEnabled)

        val toggledOff = rule.copy(skipPreviouslyUploaded = false)
        assertFalse(toggledOff.skipPreviouslyUploaded)

        val rules = listOf(
            AlbumSyncRule(treeUri = "content://tree/1", albumName = "10. Suits"),
            AlbumSyncRule(treeUri = "content://tree/2", albumName = "2. Sarees")
        )
        val sorted = AlbumAutoSyncManager.sortRulesAlphabetically(rules)
        assertEquals(listOf("2. Sarees", "10. Suits"), sorted.map { it.albumName })
    }

    @Test
    fun shouldSkipPreviouslyUploaded_skipsUrisFingerprintsAndCachedPhotos_whenEnabled_andAllowsWhenDisabled() {
        val treeUri = "content://com.android.externalstorage.documents/tree/primary%3ASarees"
        val uid = "user_1"
        val uriTracked = "$treeUri/document/101"
        val uriRenamedCopy = "$treeUri/document/999"
        val uriInCache = "$treeUri/document/303"
        val uriFresh = "$treeUri/document/404"

        val trackedFp = AlbumAutoSyncManager.buildFolderPhotoFingerprint(
            treeUri = treeUri,
            displayName = "Bridal 101",
            lastModified = 1700000000L,
            sizeBytes = 55123L
        )
        val cachedPhoto = AreaPhoto(
            id = AlbumAutoSyncManager.deterministicAutoSyncId(uid, uriInCache),
            title = "Cached Saree",
            imageUri = uriInCache
        )

        val ruleSkipOn = AlbumSyncRule(
            treeUri = treeUri,
            albumName = "Sarees",
            skipPreviouslyUploaded = true
        )

        // 1. Tracked by URI -> skipped when ON
        assertTrue(
            AlbumAutoSyncManager.shouldSkipPreviouslyUploaded(
                rule = ruleSkipOn,
                uriStr = uriTracked,
                displayName = "Tracked",
                lastModified = 1L,
                sizeBytes = 10L,
                syncedUris = setOf(uriTracked),
                syncedFingerprints = emptySet(),
                cachedIds = setOf(cachedPhoto.id),
                cachedImageUris = setOf(uriInCache),
                uid = uid
            )
        )

        // 2. Tracked by folder fingerprint even with new document URI -> skipped when ON
        assertTrue(
            AlbumAutoSyncManager.shouldSkipPreviouslyUploaded(
                rule = ruleSkipOn,
                uriStr = uriRenamedCopy,
                displayName = "Bridal 101",
                lastModified = 1700000000L,
                sizeBytes = 55123L,
                syncedUris = emptySet(),
                syncedFingerprints = setOf(trackedFp),
                cachedIds = setOf(cachedPhoto.id),
                cachedImageUris = setOf(uriInCache),
                uid = uid
            )
        )

        // 3. Present in Firestore cached photos -> skipped when ON
        assertTrue(
            AlbumAutoSyncManager.shouldSkipPreviouslyUploaded(
                rule = ruleSkipOn,
                uriStr = uriInCache,
                displayName = "Cached Saree",
                lastModified = 2L,
                sizeBytes = 20L,
                syncedUris = emptySet(),
                syncedFingerprints = emptySet(),
                cachedIds = setOf(cachedPhoto.id),
                cachedImageUris = setOf(uriInCache),
                uid = uid
            )
        )

        // 4. Fresh unseen photo -> NOT skipped
        assertFalse(
            AlbumAutoSyncManager.shouldSkipPreviouslyUploaded(
                rule = ruleSkipOn,
                uriStr = uriFresh,
                displayName = "Fresh Saree",
                lastModified = 3L,
                sizeBytes = 30L,
                syncedUris = setOf(uriTracked),
                syncedFingerprints = setOf(trackedFp),
                cachedIds = setOf(cachedPhoto.id),
                cachedImageUris = setOf(uriInCache),
                uid = uid
            )
        )

        // 5. Toggle OFF -> previously uploaded photos are allowed again
        val ruleSkipOff = ruleSkipOn.copy(skipPreviouslyUploaded = false)
        assertFalse(
            AlbumAutoSyncManager.shouldSkipPreviouslyUploaded(
                rule = ruleSkipOff,
                uriStr = uriTracked,
                displayName = "Tracked",
                lastModified = 1L,
                sizeBytes = 10L,
                syncedUris = setOf(uriTracked),
                syncedFingerprints = setOf(trackedFp),
                cachedIds = setOf(cachedPhoto.id),
                cachedImageUris = setOf(uriInCache),
                uid = uid
            )
        )
    }

    @Test
    fun defaultSortPreferencesAndUiState_areAlphabeticalAtoZEverywhere() {
        val prefs = SortPreferences()
        assertEquals(ChecklistSortOption.ALPHABETICAL_ASC, prefs.checklistSortOption)
        assertEquals(ChecklistSortOption.ALPHABETICAL_ASC, prefs.sharedChecklistSortOption)
        assertEquals(ChecklistSortOption.ALPHABETICAL_ASC, prefs.sharedBoardSortOption)
        assertEquals(ChecklistItemSortOption.NAME_ASC, prefs.checklistItemSortOption)
        assertEquals(ChecklistItemSortOption.NAME_ASC, prefs.sharedItemSortOption)
        assertEquals(ChecklistSortOption.ALPHABETICAL_ASC, prefs.billCategorySortOption)
        assertEquals(ChecklistItemSortOption.NAME_ASC, prefs.billArticleSortOption)
        assertEquals(ChecklistSortOption.ALPHABETICAL_ASC, prefs.photoCategorySortOption)
        assertEquals(PhotoPickerSortOrder.NAME_ASC, prefs.photoPickerSortOrder)

        val state = ShopKeepUiState()
        assertEquals(ChecklistSortOption.ALPHABETICAL_ASC, state.sharedBoardSortOption)
        assertEquals(ChecklistItemSortOption.NAME_ASC, state.billArticleSortOption)
    }

    @Test
    fun naturalAtoZSorting_appliesToAlbumsPickerPhotosBillArticlesAndExports() {
        val pickerPhotos = listOf(
            PickerPhotoItem(id = "1", displayName = "10. Zari", albumName = "10. Suits"),
            PickerPhotoItem(id = "2", displayName = "2. Silk", albumName = "2. Sarees"),
            PickerPhotoItem(id = "3", displayName = "1. Bridal", albumName = "1. Lehengas")
        )
        val sortedAlbums = DeviceAlbumBrowser.buildSortedAlbumSummaries(pickerPhotos)
        assertEquals(listOf("1. Lehengas", "2. Sarees", "10. Suits"), sortedAlbums.map { it.name })

        val sortedPicker = DeviceAlbumBrowser.filterAndSortPickerPhotos(
            photos = pickerPhotos,
            selectedAlbum = null,
            searchQuery = "",
            sortOrder = PhotoPickerSortOrder.NAME_ASC
        )
        assertEquals(listOf("1. Bridal", "2. Silk", "10. Zari"), sortedPicker.map { it.displayName })

        val billArticles = listOf(
            BillArticlePhoto(id = "a10", title = "10. Banarasi", sortOrder = 1, createdAt = 10L),
            BillArticlePhoto(id = "a2", title = "2. Organza", sortOrder = 2, createdAt = 20L),
            BillArticlePhoto(id = "a1", title = "1. Chiffon", sortOrder = 3, createdAt = 30L)
        )
        val sortedArticlesDefault = CategorySortHelper.sortItemsByOption(
            items = billArticles,
            sortOption = ChecklistItemSortOption.NAME_ASC,
            titleOf = { it.title },
            priceOf = { it.price },
            orderIndexOf = { it.sortOrder },
            createdAtOf = { it.createdAt }
        )
        assertEquals(listOf("1. Chiffon", "2. Organza", "10. Banarasi"), sortedArticlesDefault.map { it.title })

        val textExport = ShareUtils.buildPersonalChecklistText(
            listOf(
                ChecklistItem(id = "i1", title = "10. Kurtis", category = "10. Rack"),
                ChecklistItem(id = "i2", title = "2. Dupatta", category = "2. Shelf"),
                ChecklistItem(id = "i3", title = "1. Anarkali", category = "2. Shelf")
            )
        )
        val idxShelf = textExport.indexOf("[2. Shelf]")
        val idxRack = textExport.indexOf("[10. Rack]")
        assertTrue(idxShelf in 0 until idxRack)
        assertTrue(textExport.indexOf("1. Anarkali") < textExport.indexOf("2. Dupatta"))

        val html = ShareUtils.buildChecklistHtml(
            title = "Shop Board",
            sections = listOf(
                "Sarees" to listOf(
                    HtmlChecklistItem(
                        title = "Zebra",
                        sharedName = "10. Velvet Saree",
                        hideNameInExport = true,
                        isChecked = true,
                        imageBase64 = "aGVsbG8=",
                        updatedAt = 1L
                    ),
                    HtmlChecklistItem(
                        title = "Alpha",
                        sharedName = "2. Cotton Saree",
                        hideNameInExport = true,
                        isChecked = true,
                        imageBase64 = "aGVsbG8=",
                        updatedAt = 999L
                    )
                )
            )
        )
        assertTrue(
            "Marked items should sort A->Z rather than by updatedAt",
            html.indexOf("2. Cotton Saree") < html.indexOf("10. Velvet Saree")
        )

        val boards = listOf(
            SharedChecklist(shareCode = "C", title = "10. Godown"),
            SharedChecklist(shareCode = "A", title = "2. Front Counter")
        ).sortedWith { a, b -> CategorySortHelper.compareNaturally(a.title, b.title) }
        assertEquals(listOf("2. Front Counter", "10. Godown"), boards.map { it.title })
    }

    @Test
    fun resolveSyncCategory_prefersConnectedFolderOverSubfolder_andFingerprintsStayPerFolder() {
        val lowRangeRule = AlbumSyncRule(
            treeUri = "content://com.android.externalstorage.documents/tree/primary%3A1.LOW%20RANGE",
            albumName = "1.LOW RANGE",
            targetCategory = AlbumAutoSyncManager.USE_ALBUM_NAME_CATEGORY
        )
        assertEquals(
            "1.LOW RANGE",
            AlbumAutoSyncManager.resolveSyncCategory(lowRangeRule, photoAlbumName = "Cotton Subfolder")
        )

        val customCatRule = lowRangeRule.copy(targetCategory = "Budget Stock")
        assertEquals(
            "Budget Stock",
            AlbumAutoSyncManager.resolveSyncCategory(customCatRule, photoAlbumName = "1.LOW RANGE")
        )

        // Fingerprint uploaded in 4.HIGH RANGE SAREES must NOT skip 1.LOW RANGE,
        // while reconnecting 1.LOW RANGE under a new URI still skips 1.LOW RANGE's own photos.
        val highRangeAlbumFp = AlbumAutoSyncManager.buildAlbumPhotoFingerprint(
            albumName = "4.HIGH RANGE SAREES",
            displayName = "IMG_001",
            lastModified = 1700000100L,
            sizeBytes = 42000L
        )
        val lowRangeAlbumFp = AlbumAutoSyncManager.buildAlbumPhotoFingerprint(
            albumName = "1.LOW RANGE",
            displayName = "IMG_001",
            lastModified = 1700000100L,
            sizeBytes = 42000L
        )

        assertFalse(
            AlbumAutoSyncManager.shouldSkipPreviouslyUploaded(
                rule = lowRangeRule,
                uriStr = "${lowRangeRule.treeUri}/document/IMG_001.jpg",
                displayName = "IMG_001",
                lastModified = 1700000100L,
                sizeBytes = 42000L,
                syncedUris = emptySet(),
                syncedFingerprints = setOf(highRangeAlbumFp),
                cachedIds = emptySet(),
                cachedImageUris = emptySet(),
                uid = "user_1"
            )
        )
        assertTrue(
            AlbumAutoSyncManager.shouldSkipPreviouslyUploaded(
                rule = lowRangeRule,
                uriStr = "${lowRangeRule.treeUri}/document/IMG_001_copy.jpg",
                displayName = "IMG_001",
                lastModified = 1700000100L,
                sizeBytes = 42000L,
                syncedUris = emptySet(),
                syncedFingerprints = setOf(lowRangeAlbumFp),
                cachedIds = emptySet(),
                cachedImageUris = emptySet(),
                uid = "user_1"
            )
        )
    }

    @Test
    fun computeVisiblePhotoCategories_hidesRemovedDefaults_preservesActivePhotos_andSortsAtoZ() {
        val visible = TaskViewModel.computeVisiblePhotoCategories(
            defaultCategories = listOf("Counter & POS", "Display Shelves", "Supplier Deliveries"),
            customCategories = listOf("10. Bridal", "2.Med-1 Range"),
            hiddenCategories = listOf("Supplier Deliveries", "Counter & POS"),
            photos = listOf(
                AreaPhoto(id = "p1", title = "Saree 1", category = "1.Low Range")
            ),
            sortOption = ChecklistSortOption.ALPHABETICAL_ASC
        )
        assertEquals(
            listOf("1.Low Range", "2.Med-1 Range", "10. Bridal", "Display Shelves"),
            visible
        )
    }

    @Test
    fun compareNaturally_ordersZeroPrefixedCodesBeforeOnePrefixedCodes() {
        val titles = listOf(
            "12-ZP-14-MATESHWARI",
            "040-LYCRA(PARWALI)",
            "2-BORDER",
            "10-BADSHAH-195",
            "040-00.00.00",
            "12-ZP-14-CARAT",
            "00-LOW.",
            "040-BG BHAI FADD WALI"
        )
        val sorted = titles.sortedWith { a, b -> CategorySortHelper.compareNaturally(a, b) }
        assertEquals(
            listOf(
                "00-LOW.",
                "040-00.00.00",
                "040-BG BHAI FADD WALI",
                "040-LYCRA(PARWALI)",
                "2-BORDER",
                "10-BADSHAH-195",
                "12-ZP-14-CARAT",
                "12-ZP-14-MATESHWARI"
            ),
            sorted
        )
    }

    @Test
    fun renamedPhoneGalleryPhoto_skipsByFileOrImageHash_andPreservesUserEditedShopDetails() {
        val treeUri = "content://com.android.externalstorage.documents/tree/primary%3A4.HIGH%20RANGE"
        val rule = AlbumSyncRule(
            treeUri = treeUri,
            albumName = "4.HIGH RANGE SAREES",
            partyName = "Default Party",
            tags = "default",
            skipPreviouslyUploaded = true
        )
        val renamedUri = "$treeUri/document/44B-TANA_TAN_RENAMED.jpg"

        // Renamed file on phone changes both URI and displayName, but raw fileHash matches cloud ledger
        assertTrue(
            AlbumAutoSyncManager.shouldSkipPreviouslyUploaded(
                rule = rule,
                uriStr = renamedUri,
                displayName = "44B-TANA_TAN_RENAMED",
                lastModified = 1900000000L,
                sizeBytes = 64000L,
                syncedUris = emptySet(),
                syncedFingerprints = emptySet(),
                cachedIds = emptySet(),
                cachedImageUris = emptySet(),
                uid = "user_1",
                fileHash = "sha256_file_abc",
                knownFileHashes = setOf("sha256_file_abc")
            )
        )

        // Renamed file from legacy pre-hash upload still skips once encoded imageHash matches Firestore photo
        assertTrue(
            AlbumAutoSyncManager.shouldSkipPreviouslyUploaded(
                rule = rule,
                uriStr = renamedUri,
                displayName = "44B-TANA_TAN_RENAMED",
                lastModified = 1900000000L,
                sizeBytes = 64000L,
                syncedUris = emptySet(),
                syncedFingerprints = emptySet(),
                cachedIds = emptySet(),
                cachedImageUris = emptySet(),
                uid = "user_1",
                imageHash = "sha256_img_xyz",
                knownImageHashes = setOf("sha256_img_xyz")
            )
        )

        // If merged/re-synced for any reason, user's renamed title/price/party/notes are never overwritten
        val existingRenamed = AreaPhoto(
            id = "autosync_existing",
            title = "44B-TANA TAN(GULSHAN SAREES)-06.775.06.01.2026",
            sharedName = "44B Special",
            partyName = "Gulshan Sarees",
            price = "1450",
            purchase = "950",
            category = "4.HIGH RANGE SAREES",
            tags = "bridal, zari",
            notes = "Best seller shelf 2",
            imageUri = "$treeUri/document/IMG_001.jpg",
            imageBase64 = "existingBase64",
            createdAt = 1700000000L,
            updatedAt = 1700000500L,
            userId = "user_1"
        )
        val merged = AlbumAutoSyncManager.mergeAutoSyncedAreaPhotoPreservingEdits(
            existing = existingRenamed,
            deterministicId = "autosync_existing",
            uid = "user_1",
            fallbackTitle = "IMG_001",
            resolvedCategory = "4.HIGH RANGE SAREES",
            rule = rule,
            uriStr = "$treeUri/document/IMG_001.jpg",
            sourceName = "IMG_001",
            rawFileHash = "sha256_file_abc",
            encodedImageHash = "sha256_img_xyz",
            fittedBase64 = "newBase64",
            sizeBytes = 64000L,
            lastModified = 1700000000L,
            now = 1800000000L
        )
        assertEquals("44B-TANA TAN(GULSHAN SAREES)-06.775.06.01.2026", merged.title)
        assertEquals("44B Special", merged.sharedName)
        assertEquals("Gulshan Sarees", merged.partyName)
        assertEquals("1450", merged.price)
        assertEquals("950", merged.purchase)
        assertEquals("Best seller shelf 2", merged.notes)
        assertEquals("existingBase64", merged.imageBase64)
        assertEquals("sha256_file_abc", merged.sourceFileHash)
        assertEquals("sha256_img_xyz", merged.sourceImageHash)
    }
}
