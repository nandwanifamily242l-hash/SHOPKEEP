package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.BillArticlePhoto
import com.example.data.model.ChecklistItem
import com.example.data.model.HouseArea
import com.example.data.model.HouseholdHabit
import com.example.data.model.HouseholdTask
import com.example.data.model.SharedChecklist
import com.example.data.model.SharedChecklistItem
import com.example.data.model.ShopBill
import com.example.data.repository.TaskRepository
import com.example.ui.bills.BillsScreen
import com.example.ui.checklist.ChecklistScreen
import com.example.ui.components.ShareLinkReadyDialog
import com.example.ui.habits.HabitsScreen
import com.example.ui.home.HomeDashboardScreen
import com.example.ui.photos.PhotosScreen
import com.example.ui.tasks.EisenhowerMatrixScreen
import com.example.ui.tasks.TasksScreen
import com.example.ui.theme.ShopKeepTheme
import com.example.viewmodel.ShopKeepUiState
import com.example.viewmodel.TaskViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScreenCompositionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun makeStateAndVm(): Pair<ShopKeepUiState, TaskViewModel> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = FirebaseApp.getApps(context).firstOrNull() ?: FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder()
                .setApplicationId("com.aistudio.applet.abgygd")
                .setProjectId("demo-no-project")
                .setApiKey("fake-api-key")
                .build()
        )
        val firestore = FirebaseFirestore.getInstance(app, "ai-studio-android-homekeep-8502e84b-2339-4853-b108-eaf44e3bbe94")
        val viewModel = TaskViewModel(TaskRepository(firestore), context)

        val sampleBoard = SharedChecklist(
            id = "SHOP-123456",
            shareCode = "SHOP-123456",
            title = "Main Shop Board",
            isPublicEditable = true
        )
        val sampleState = ShopKeepUiState(
            tasks = listOf(HouseholdTask(id = "t1", title = "Order Milk", category = "Restock")),
            areas = listOf(HouseArea(id = "a1", name = "Front Counter", description = "POS")),
            habits = listOf(HouseholdHabit(id = "h1", title = "Check Fridge Temp")),
            checklistItems = listOf(ChecklistItem(id = "c1", title = "Espresso Beans", quantity = "2 kg")),
            sharedChecklists = listOf(sampleBoard),
            activeSharedCode = "SHOP-123456",
            activeSharedBoard = sampleBoard,
            activeSharedItems = listOf(SharedChecklistItem(id = "s1", title = "Paper Cups", quantity = "5 sleeves"))
        )
        return sampleState to viewModel
    }

    @Test
    fun homeDashboard_composesCleanly() {
        val (state, _) = makeStateAndVm()
        composeRule.setContent {
            ShopKeepTheme {
                HomeDashboardScreen(
                    uiState = state,
                    userDisplayName = "Owner",
                    onOpenChecklist = {},
                    onOpenPhotos = {},
                    onOpenMatrix = {},
                    onOpenAi = {},
                    onSaveNote = { _, _, _, _ -> },
                    onToggleNotePin = {},
                    onToggleNoteDone = {},
                    onDeleteNote = {},
                    onSaveZone = { _, _, _ -> },
                    onDeleteZone = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_note_button").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_checklist_button").assertDoesNotExist()
        composeRule.onNodeWithTag("add_zone_button").assertDoesNotExist()
    }

    @Test
    fun checklistScreen_composesCleanly_andPhotoNoteTopLeftCircleTogglesSelection() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)

        val (baseState, vm) = makeStateAndVm()
        val photoItem1 = ChecklistItem(
            id = "photo1",
            title = "Front Fridge Photo",
            quantity = "Need 2 cases",
            category = "Beverages",
            isChecked = false,
            imageBase64 = encoded
        )
        val photoItem2 = ChecklistItem(
            id = "photo2",
            title = "Side Cooler Photo",
            quantity = "1 tray",
            category = "Beverages",
            isChecked = false,
            imageBase64 = encoded
        )
        val textItem = ChecklistItem(
            id = "text1",
            title = "Sparkling Water",
            quantity = "6 packs",
            category = "Beverages",
            isChecked = false
        )
        var selectedState by mutableStateOf(false)
        var clickCount = 0

        composeRule.setContent {
            ShopKeepTheme {
                val dynamicItems = listOf(
                    photoItem1.copy(isChecked = selectedState),
                    photoItem2,
                    textItem
                )
                ChecklistScreen(
                    uiState = baseState.copy(checklistItems = dynamicItems),
                    viewModel = vm
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_photo_note_button").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_categories_button").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_note_card_photo1").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_select_circle_photo1").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_select_circle_photo1").performClick()

        // Verify selected state renders summary + Unselect All button AND moves photo1 to bottom "Marked (1)" section
        selectedState = true
        clickCount++
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("unselect_all_photos_button").assertIsDisplayed()
        composeRule.onNodeWithText("Marked (1)").performScrollTo()
        composeRule.onNodeWithText("Marked (1)").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_note_card_photo1").assertExists()
        val markedLabelTop = composeRule.onNodeWithText("Marked (1)")
            .fetchSemanticsNode().boundsInRoot.top
        val textItemTop = composeRule.onNodeWithText("Sparkling Water")
            .fetchSemanticsNode().boundsInRoot.top
        org.junit.Assert.assertTrue(
            "Marked section ($markedLabelTop) must sit below text item ($textItemTop)",
            markedLabelTop > textItemTop
        )

        // Unmarking removes "Marked (1)" and moves photo1 back up alongside unmarked photo2
        selectedState = false
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Marked (1)").assertDoesNotExist()
        composeRule.onNodeWithTag("photo_note_card_photo1").performScrollTo()
        composeRule.onNodeWithTag("photo_note_card_photo1").assertIsDisplayed()
        val restoredPhotoTop = composeRule.onNodeWithTag("photo_note_card_photo1")
            .fetchSemanticsNode().boundsInRoot.top
        val photo2TopAfterRestore = composeRule.onNodeWithTag("photo_note_card_photo2")
            .fetchSemanticsNode().boundsInRoot.top
        org.junit.Assert.assertEquals(photo2TopAfterRestore, restoredPhotoTop, 1f)
        org.junit.Assert.assertEquals(1, clickCount)

        // Scroll back up to the compact header, open Edit Categories dialog and verify rename UI
        composeRule.onNodeWithTag("personal_checklist_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_categories_button").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_categories_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("manage_new_category_input").assertIsDisplayed()
        composeRule.onNodeWithTag("manage_rename_category_Beverages").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("manage_rename_input").assertIsDisplayed()
    }

    @Test
    fun categoryPhotoOrdering_movesMarkedPhotosToBottom() {
        val personal = com.example.ui.checklist.orderPersonalCategoryItems(
            listOf(
                ChecklistItem(id = "p1", title = "Photo A", isChecked = true, imageBase64 = "abc", updatedAt = 200L),
                ChecklistItem(id = "p2", title = "Photo B", isChecked = false, imageBase64 = "def", updatedAt = 50L),
                ChecklistItem(id = "t1", title = "Milk", isChecked = false),
                ChecklistItem(id = "p3", title = "Photo C", isChecked = true, imageBase64 = "ghi", updatedAt = 100L)
            )
        )
        org.junit.Assert.assertEquals(listOf("p2"), personal.unmarkedPhotos.map { it.id })
        org.junit.Assert.assertEquals(listOf("t1"), personal.orderedText.map { it.id })
        org.junit.Assert.assertEquals(listOf("p3", "p1"), personal.markedPhotos.map { it.id })

        val shared = com.example.ui.checklist.orderSharedCategoryItems(
            listOf(
                SharedChecklistItem(id = "sp1", title = "Shared A", isChecked = true, imageBase64 = "abc", updatedAt = 300L),
                SharedChecklistItem(id = "sp2", title = "Shared B", isChecked = false, imageBase64 = "def", updatedAt = 10L)
            )
        )
        org.junit.Assert.assertEquals(listOf("sp2"), shared.unmarkedPhotos.map { it.id })
        org.junit.Assert.assertEquals(listOf("sp1"), shared.markedPhotos.map { it.id })
    }

    @Test
    fun tasksAndMatrixAndPhotosAndHabitsAndShareDialog_composeCleanly() {
        val (state, vm) = makeStateAndVm()
        val targetBoard = state.activeSharedBoard!!
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val msg = com.example.ui.components.ShareUtils.buildSharedBoardShareMessage(
            context = ctx,
            board = targetBoard,
            items = state.activeSharedItems
        )
        org.junit.Assert.assertTrue(
            "Share message must include exact board code ?checklist=${targetBoard.shareCode}",
            msg.contains("?checklist=${targetBoard.shareCode}")
        )
        composeRule.setContent {
            ShopKeepTheme {
                TasksScreen(uiState = state, viewModel = vm)
                HabitsScreen(uiState = state, viewModel = vm)
                PhotosScreen(uiState = state, viewModel = vm)
                EisenhowerMatrixScreen(uiState = state, viewModel = vm)
                ShareLinkReadyDialog(
                    board = targetBoard,
                    items = state.activeSharedItems,
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("copy_web_url_button").assertIsDisplayed()
        composeRule.onNodeWithText(
            com.example.ui.components.ShareUtils.buildLiveWebUrl(ctx, targetBoard.shareCode)
        ).assertIsDisplayed()
    }

    @Test
    fun multiPhotoUploadDialog_andPhotosGrid_composeCleanly() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val drafts = listOf(
            com.example.ui.checklist.DraftMultiPhoto(id = "d1", base64 = encoded),
            com.example.ui.checklist.DraftMultiPhoto(id = "d2", base64 = encoded),
            com.example.ui.checklist.DraftMultiPhoto(id = "d3", base64 = encoded)
        )
        val (baseState, vm) = makeStateAndVm()
        val stateWithPhotos = baseState.copy(
            photos = listOf(
                com.example.data.model.AreaPhoto(id = "ap1", title = "Aisle 1", category = "Display Shelves", imageBase64 = encoded),
                com.example.data.model.AreaPhoto(id = "ap2", title = "Aisle 2", category = "Display Shelves", imageBase64 = encoded)
            )
        )

        composeRule.setContent {
            ShopKeepTheme {
                PhotosScreen(uiState = stateWithPhotos, viewModel = vm)
                com.example.ui.checklist.MultiPhotoUploadDialog(
                    title = "Add Photo Notes",
                    photos = drafts,
                    availableCategories = listOf("Beverages", "Snacks"),
                    initialCategory = "Beverages",
                    onAddMoreClick = {},
                    onRemovePhoto = {},
                    onSaveAll = { _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photos_grid").assertExists()
        composeRule.onNodeWithTag("multi_photo_add_more_button").assertIsDisplayed()
        composeRule.onNodeWithTag("multi_photo_category_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_save_multi_photos_button").assertIsDisplayed()
        composeRule.onNodeWithText("Save All (3)").assertIsDisplayed()
        composeRule.onNodeWithTag("multi_photo_mode_single").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save Product (3 photos)").assertIsDisplayed()
    }

    @Test
    fun deviceAlbumBrowser_sortsAlbumsAndPhotosAlphabetically_andFiltersByName() {
        val photos = listOf(
            com.example.ui.components.PickerPhotoItem(id = "1", displayName = "Zebra Gum", albumName = "Snacks", lastModified = 10L),
            com.example.ui.components.PickerPhotoItem(id = "2", displayName = "Apple Juice", albumName = "Beverages", lastModified = 30L),
            com.example.ui.components.PickerPhotoItem(id = "3", displayName = "Cola Can", albumName = "Beverages", lastModified = 20L),
            com.example.ui.components.PickerPhotoItem(id = "4", displayName = "Almond Milk", albumName = "Dairy", lastModified = 40L)
        )
        val albums = com.example.ui.components.DeviceAlbumBrowser.buildSortedAlbumSummaries(photos)
        org.junit.Assert.assertEquals(listOf("Beverages", "Dairy", "Snacks"), albums.map { it.name })

        val beveragesSorted = com.example.ui.components.DeviceAlbumBrowser.filterAndSortPickerPhotos(
            photos = photos,
            selectedAlbum = "Beverages",
            searchQuery = "",
            sortOrder = com.example.ui.components.PhotoPickerSortOrder.NAME_ASC
        )
        org.junit.Assert.assertEquals(listOf("Apple Juice", "Cola Can"), beveragesSorted.map { it.displayName })

        val searched = com.example.ui.components.DeviceAlbumBrowser.filterAndSortPickerPhotos(
            photos = photos,
            selectedAlbum = null,
            searchQuery = "cola",
            sortOrder = com.example.ui.components.PhotoPickerSortOrder.NAME_ASC
        )
        org.junit.Assert.assertEquals(listOf("Cola Can"), searched.map { it.displayName })
    }

    @Test
    fun smartPhotoSourceDialog_supportsSearchByName_andAlphabeticalAlbumSelection() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val savedPhotos = listOf(
            com.example.data.model.AreaPhoto(id = "p1", title = "Zebra Bar", category = "Snacks", imageBase64 = encoded),
            com.example.data.model.AreaPhoto(id = "p2", title = "Coke Zero", category = "Beverages", imageBase64 = encoded),
            com.example.data.model.AreaPhoto(id = "p3", title = "Apple Soda", category = "Beverages", imageBase64 = encoded)
        )
        var pickedCount = 0

        composeRule.setContent {
            ShopKeepTheme {
                com.example.ui.checklist.SmartPhotoSourceDialog(
                    savedAreaPhotos = savedPhotos,
                    onOpenFileSearchPicker = {},
                    onOpenGalleryPicker = {},
                    onLaunchLinkAlbumFolder = {},
                    onConfirmPickedPhotos = { pickedCount = it.size },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("picker_search_files_button").assertIsDisplayed()
        composeRule.onNodeWithTag("picker_gallery_button").assertIsDisplayed()
        composeRule.onNodeWithTag("picker_link_album_folder_button").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_picker_search_input").assertIsDisplayed()

        // Switch to Albums A-Z tab and verify Beverages appears before Snacks
        composeRule.onNodeWithTag("picker_tab_albums").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("album_row_Beverages").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("album_row_Snacks").performScrollTo().assertIsDisplayed()
        val bevTop = composeRule.onNodeWithTag("album_row_Beverages").fetchSemanticsNode().boundsInRoot.top
        val snacksTop = composeRule.onNodeWithTag("album_row_Snacks").fetchSemanticsNode().boundsInRoot.top
        org.junit.Assert.assertTrue("Beverages ($bevTop) must appear before Snacks ($snacksTop)", bevTop < snacksTop)

        // Tap Beverages album and verify Apple Soda appears before Coke Zero (alphabetical A-Z)
        composeRule.onNodeWithTag("album_row_Beverages").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("picker_photo_card_shop_p3").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("picker_photo_card_shop_p2").performScrollTo().assertIsDisplayed()
        val appleTop = composeRule.onNodeWithTag("picker_photo_card_shop_p3").fetchSemanticsNode().boundsInRoot.top
        val appleLeft = composeRule.onNodeWithTag("picker_photo_card_shop_p3").fetchSemanticsNode().boundsInRoot.left
        val cokeLeft = composeRule.onNodeWithTag("picker_photo_card_shop_p2").fetchSemanticsNode().boundsInRoot.left
        org.junit.Assert.assertTrue("Apple Soda must be placed first in alphabetical 2-col grid", appleLeft < cokeLeft && appleTop >= 0f)

        // Select a photo and confirm
        composeRule.onNodeWithTag("picker_photo_card_shop_p3").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_pick_selected_photos_button").performClick()
        org.junit.Assert.assertEquals(1, pickedCount)
    }

    @Test
    fun manageSharedBoardsDialog_supportsReorderRenameAndDelete() {
        var boards by mutableStateOf(
            listOf(
                SharedChecklist(id = "SHOP-A1", shareCode = "SHOP-A1", title = "Morning Counter", sortOrder = 1),
                SharedChecklist(id = "SHOP-B2", shareCode = "SHOP-B2", title = "Saree Stock", sortOrder = 2)
            )
        )
        var deletedCode: String? = null

        composeRule.setContent {
            ShopKeepTheme {
                com.example.ui.checklist.ManageSharedBoardsDialog(
                    boards = boards,
                    activeShareCode = "SHOP-A1",
                    onSelectBoard = {},
                    onCreateNewBoard = {},
                    onMoveBoard = { code, dir ->
                        val mutable = boards.toMutableList()
                        val idx = mutable.indexOfFirst { it.shareCode == code }
                        if (idx >= 0) {
                            val target = (idx + dir).coerceIn(0, mutable.lastIndex)
                            if (target != idx) {
                                val moved = mutable.removeAt(idx)
                                mutable.add(target, moved)
                                boards = mutable.mapIndexed { i, b -> b.copy(sortOrder = i + 1) }
                            }
                        }
                    },
                    onRenameBoard = { code, newTitle ->
                        boards = boards.map { if (it.shareCode == code) it.copy(title = newTitle) else it }
                    },
                    onDeleteBoard = { code ->
                        deletedCode = code
                        boards = boards.filterNot { it.shareCode == code }
                    },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("manage_board_row_SHOP-A1").assertIsDisplayed()
        composeRule.onNodeWithTag("manage_board_row_SHOP-B2").assertIsDisplayed()

        // Move SHOP-B2 up so it becomes #1 above SHOP-A1
        composeRule.onNodeWithTag("move_board_up_SHOP-B2").performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals(listOf("SHOP-B2", "SHOP-A1"), boards.map { it.shareCode })

        // Rename SHOP-B2
        composeRule.onNodeWithTag("rename_board_SHOP-B2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rename_board_input").performTextReplacement("Fancy Sarees")
        composeRule.onNodeWithTag("confirm_rename_board_button").performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals("Fancy Sarees", boards.first().title)

        // Delete SHOP-A1 with confirmation
        composeRule.onNodeWithTag("delete_board_SHOP-A1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_delete_board_button").performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals("SHOP-A1", deletedCode)
        org.junit.Assert.assertEquals(listOf("SHOP-B2"), boards.map { it.shareCode })
    }

    @Test
    fun htmlExport_embedsImagesInResponsiveGrid_andMovesMarkedPhotosToBottom() {
        val fakeB64Unmarked = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAAB"
        val fakeB64Marked = "R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7"
        val html = com.example.ui.components.ShareUtils.buildChecklistHtml(
            title = "Shop Stock Test",
            sections = listOf(
                "1.MED-1 RANGE" to listOf(
                    com.example.ui.components.HtmlChecklistItem(
                        title = "Saree Unmarked",
                        quantity = "2 pcs",
                        isChecked = false,
                        imageBase64 = fakeB64Unmarked
                    ),
                    com.example.ui.components.HtmlChecklistItem(
                        title = "Saree Marked",
                        quantity = "1 pc",
                        isChecked = true,
                        imageBase64 = fakeB64Marked,
                        updatedAt = 500L
                    ),
                    com.example.ui.components.HtmlChecklistItem(
                        title = "Tag Pins",
                        quantity = "1 box",
                        isChecked = false
                    )
                )
            )
        )
        org.junit.Assert.assertTrue(html.contains("src=\"data:image/jpeg;base64,$fakeB64Unmarked\""))
        org.junit.Assert.assertTrue(html.contains("src=\"data:image/jpeg;base64,$fakeB64Marked\""))
        org.junit.Assert.assertTrue(html.contains("Marked (1)"))
        val unmarkedIdx = html.indexOf("Saree Unmarked")
        val textIdx = html.indexOf("Tag Pins")
        val markedIdx = html.indexOf("Saree Marked")
        org.junit.Assert.assertTrue("Unmarked photo ($unmarkedIdx) should precede text ($textIdx)", unmarkedIdx < textIdx)
        org.junit.Assert.assertTrue("Text ($textIdx) should precede marked photo ($markedIdx)", textIdx < markedIdx)
    }

    @Test
    fun repositoryExtractShareCode_handlesLandingUrlsAndBoardQueryUrls() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = FirebaseApp.getApps(context).firstOrNull() ?: FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder()
                .setApplicationId("com.aistudio.applet.abgygd")
                .setProjectId("demo-no-project")
                .setApiKey("fake-api-key")
                .build()
        )
        val firestore = FirebaseFirestore.getInstance(app, "ai-studio-android-homekeep-8502e84b-2339-4853-b108-eaf44e3bbe94")
        val repo = TaskRepository(firestore)

        org.junit.Assert.assertEquals(
            "PUBLIC_DEFAULT",
            repo.extractShareCode("https://nandwanifamily242l-hash.github.io/SHOPKEEP/")
        )
        org.junit.Assert.assertEquals(
            "SHOP-QP9CN8",
            repo.extractShareCode("https://nandwanifamily242l-hash.github.io/SHOPKEEP/?checklist=SHOP-QP9CN8")
        )
        org.junit.Assert.assertEquals(
            "SHOP-ABC123",
            repo.extractShareCode("https://gen-lang-client-0080616262.web.app/checklist/shop-abc123")
        )
    }

    @Test
    fun uploadedPhotoLibrary_collectsDeduplicatesAndFiltersAcrossBoards() {
        val b64A = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
        val b64B = "R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7"
        val board1 = SharedChecklist(id = "SHOP-A1", shareCode = "SHOP-A1", title = "1.MONU SET")
        val board2 = SharedChecklist(id = "SHOP-B2", shareCode = "SHOP-B2", title = "2.YOGI SET")

        val entries = com.example.ui.components.UploadedPhotoLibrary.collectEntries(
            shopPhotos = listOf(
                com.example.data.model.AreaPhoto(
                    id = "ap1",
                    title = "Shop Photo",
                    category = "Display Shelves",
                    imageBase64 = b64A,
                    updatedAt = 100L
                )
            ),
            stockItems = listOf(
                ChecklistItem(
                    id = "st1",
                    title = "18-SUNFLOWER SAREE",
                    category = "1.MED-1",
                    imageBase64 = b64A,
                    updatedAt = 200L
                )
            ),
            sharedBoards = listOf(board1, board2),
            sharedBoardItemsByCode = mapOf(
                "SHOP-A1" to listOf(
                    SharedChecklistItem(
                        id = "ba1",
                        title = "18-SUNFLOWER SAREE",
                        category = "Bridal",
                        imageBase64 = b64A,
                        updatedAt = 300L
                    )
                ),
                "SHOP-B2" to listOf(
                    SharedChecklistItem(
                        id = "bb1",
                        title = "18-MITHILA GREEN",
                        category = "Silk",
                        imageBase64 = b64B,
                        updatedAt = 400L
                    )
                )
            )
        )
        org.junit.Assert.assertEquals(4, entries.size)

        val unique = com.example.ui.components.UploadedPhotoLibrary.deduplicateEntries(entries)
        org.junit.Assert.assertEquals(2, unique.size)
        val sunflower = unique.first { it.title == "18-SUNFLOWER SAREE" }
        org.junit.Assert.assertEquals(3, sunflower.usedInSources.size)

        val board2Only = com.example.ui.components.UploadedPhotoLibrary.filterAndSort(
            entries = entries,
            sourceFilterKey = "BOARD:SHOP-B2"
        )
        org.junit.Assert.assertEquals(listOf("18-MITHILA GREEN"), board2Only.map { it.title })

        val searched = com.example.ui.components.UploadedPhotoLibrary.filterAndSort(
            entries = entries,
            sourceFilterKey = com.example.ui.components.LibraryPhotoEntry.SOURCE_ALL,
            searchQuery = "mithila"
        )
        org.junit.Assert.assertEquals(listOf("18-MITHILA GREEN"), searched.map { it.title })
    }

    @Test
    fun uploadedPhotoLibraryDialog_selectsAndCopiesPhotoToTargetBoard() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val board1 = SharedChecklist(id = "SHOP-A1", shareCode = "SHOP-A1", title = "1.MONU SET")
        val board2 = SharedChecklist(id = "SHOP-B2", shareCode = "SHOP-B2", title = "2.YOGI SET")

        val entries = listOf(
            com.example.ui.components.LibraryPhotoEntry(
                id = "board_SHOP-A1_item1",
                title = "18-SUNFLOWER SAREE",
                category = "1.MED-1",
                imageBase64 = encoded,
                sourceType = com.example.ui.components.LibraryPhotoSourceType.SHARED_BOARD,
                sourceLabel = "1.MONU SET",
                sourceBoardCode = "SHOP-A1",
                timestamp = 500L
            )
        )

        var copiedBoardKey: String? = null
        var copiedCount = 0

        composeRule.setContent {
            ShopKeepTheme {
                com.example.ui.checklist.UploadedPhotoLibraryDialog(
                    entries = entries,
                    sharedBoards = listOf(board1, board2),
                    personalCategories = listOf("Beverages", "1.MED-1"),
                    photoCategories = listOf("Display Shelves"),
                    defaultTargetBoardKey = "SHOP-B2",
                    isLoadingLibrary = false,
                    onRefreshLibrary = {},
                    onCopyPhotosToBoard = { selected, boardKey, _, _ ->
                        copiedCount = selected.size
                        copiedBoardKey = boardKey
                    },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("uploaded_photo_library_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("library_photo_card_board_SHOP-A1_item1").assertIsDisplayed()
        composeRule.onNodeWithTag("library_photo_card_board_SHOP-A1_item1").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("library_use_in_board_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("target_board_SHOP-B2").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_use_library_photos_button").performClick()
        composeRule.waitForIdle()

        org.junit.Assert.assertEquals(1, copiedCount)
        org.junit.Assert.assertEquals("SHOP-B2", copiedBoardKey)
    }

    @Test
    fun manageCategoriesDialog_supportsSortOptionsAndCustomReorder() {
        var sortOption by mutableStateOf(com.example.data.model.ChecklistSortOption.ALPHABETICAL_ASC)
        var cats by mutableStateOf(listOf("Snacks", "Beverages", "Dairy"))
        val counts = mapOf("Snacks" to 5, "Beverages" to 2, "Dairy" to 8)

        fun sortedEntries(): List<com.example.ui.checklist.EditableCategoryEntry> {
            val ordered = com.example.data.model.CategorySortHelper.sortCategories(
                categories = cats,
                sortOption = sortOption,
                totalCountOf = { counts[it] ?: 0 },
                pendingCountOf = { counts[it] ?: 0 },
                customOrderIndexOf = { cats.indexOf(it) }
            )
            return ordered.map { com.example.ui.checklist.EditableCategoryEntry(it, counts[it] ?: 0) }
        }

        composeRule.setContent {
            ShopKeepTheme {
                com.example.ui.checklist.ManageCategoriesDialog(
                    title = "Edit Live Board Categories",
                    categories = sortedEntries(),
                    fallbackMoveTarget = "Supplies",
                    currentSortOption = sortOption,
                    onSelectSortOption = { sortOption = it },
                    onMoveCategory = { name, dir ->
                        val cur = com.example.data.model.CategorySortHelper.sortCategories(
                            categories = cats,
                            sortOption = sortOption,
                            totalCountOf = { counts[it] ?: 0 },
                            pendingCountOf = { counts[it] ?: 0 },
                            customOrderIndexOf = { cats.indexOf(it) }
                        ).toMutableList()
                        val idx = cur.indexOf(name)
                        val target = (idx + dir).coerceIn(0, cur.lastIndex)
                        if (idx >= 0 && target != idx) {
                            val moved = cur.removeAt(idx)
                            cur.add(target, moved)
                            cats = cur
                            sortOption = com.example.data.model.ChecklistSortOption.CUSTOM_ORDER
                        }
                    },
                    onAddCategory = {},
                    onRenameCategory = { _, _ -> },
                    onDeleteCategory = { _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        // Default A -> Z puts Beverages before Snacks
        composeRule.onNodeWithTag("manage_rename_category_Beverages").performScrollTo()
        val bevTopAsc = composeRule.onNodeWithTag("manage_rename_category_Beverages").fetchSemanticsNode().boundsInRoot.top
        composeRule.onNodeWithTag("manage_rename_category_Snacks").performScrollTo()
        val snacksTopAsc = composeRule.onNodeWithTag("manage_rename_category_Snacks").fetchSemanticsNode().boundsInRoot.top
        org.junit.Assert.assertTrue("Expected Beverages ($bevTopAsc) < Snacks ($snacksTopAsc)", bevTopAsc < snacksTopAsc)

        // Tap Z -> A chip inside Categories dialog
        composeRule.onNodeWithTag("manage_sort_ALPHABETICAL_DESC").performScrollTo().performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals(com.example.data.model.ChecklistSortOption.ALPHABETICAL_DESC, sortOption)
        composeRule.onNodeWithTag("manage_rename_category_Beverages").performScrollTo()
        val bevTopDesc = composeRule.onNodeWithTag("manage_rename_category_Beverages").fetchSemanticsNode().boundsInRoot.top
        composeRule.onNodeWithTag("manage_rename_category_Snacks").performScrollTo()
        val snacksTopDesc = composeRule.onNodeWithTag("manage_rename_category_Snacks").fetchSemanticsNode().boundsInRoot.top
        org.junit.Assert.assertTrue("Expected Snacks ($snacksTopDesc) < Beverages ($bevTopDesc)", snacksTopDesc < bevTopDesc)

        // Move Beverages up manually -> switches to CUSTOM_ORDER
        composeRule.onNodeWithTag("move_category_up_Beverages").performScrollTo().performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals(com.example.data.model.ChecklistSortOption.CUSTOM_ORDER, sortOption)
    }

    @Test
    fun imageMetadataFields_rendersAll7Fields_submitsDraft_andExportsHtmlAndLibrary() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val drafts = listOf(com.example.ui.checklist.DraftMultiPhoto(id = "d1", base64 = encoded))
        var capturedDraft: com.example.ui.checklist.ImageMetadataDraft? = null

        composeRule.setContent {
            ShopKeepTheme {
                com.example.ui.checklist.MultiPhotoUploadDialog(
                    title = "Add Photo Notes",
                    photos = drafts,
                    availableCategories = listOf("Sarees", "Suits"),
                    initialCategory = "Sarees",
                    onAddMoreClick = {},
                    onRemovePhoto = {},
                    onSaveMetadata = { capturedDraft = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("multi_photo_title_input").performScrollTo().performTextReplacement("Sunflower Saree")
        composeRule.onNodeWithTag("photo_party_name_input").performScrollTo().performTextReplacement("Kiran Tex")
        composeRule.onNodeWithTag("photo_price_input").performScrollTo().performTextReplacement("1850")
        composeRule.onNodeWithTag("photo_purchase_input").performScrollTo().performTextReplacement("1200")
        composeRule.onNodeWithTag("multi_photo_category_input").performScrollTo().performTextReplacement("1.MED-1")
        composeRule.onNodeWithTag("photo_tags_input").performScrollTo().performTextReplacement("festive,yellow")
        composeRule.onNodeWithTag("photo_notes_input").performScrollTo().performTextReplacement("Top shelf box 4")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("confirm_save_multi_photos_button").performClick()
        composeRule.waitForIdle()

        val saved = capturedDraft!!
        org.junit.Assert.assertEquals("Sunflower Saree", saved.name)
        org.junit.Assert.assertEquals("Kiran Tex", saved.partyName)
        org.junit.Assert.assertEquals("1850", saved.price)
        org.junit.Assert.assertEquals("1200", saved.purchase)
        org.junit.Assert.assertEquals("1.MED-1", saved.category)
        org.junit.Assert.assertEquals("festive,yellow", saved.tags)
        org.junit.Assert.assertEquals("Top shelf box 4", saved.notes)

        val entries = com.example.ui.components.UploadedPhotoLibrary.collectEntries(
            shopPhotos = emptyList(),
            stockItems = listOf(
                ChecklistItem(
                    id = "st_meta",
                    title = saved.name,
                    partyName = saved.partyName,
                    price = saved.price,
                    purchase = saved.purchase,
                    category = saved.category,
                    tags = saved.tags,
                    notes = saved.notes,
                    imageBase64 = encoded
                )
            ),
            sharedBoards = emptyList(),
            sharedBoardItemsByCode = emptyMap()
        )
        org.junit.Assert.assertEquals(
            1,
            com.example.ui.components.UploadedPhotoLibrary.filterAndSort(
                entries = entries,
                sourceFilterKey = com.example.ui.components.LibraryPhotoEntry.SOURCE_ALL,
                searchQuery = "Kiran"
            ).size
        )

        val html = com.example.ui.components.ShareUtils.buildChecklistHtml(
            title = "Metadata Export",
            sections = listOf(
                "1.MED-1" to listOf(
                    com.example.ui.components.HtmlChecklistItem(
                        title = saved.name,
                        partyName = saved.partyName,
                        price = saved.price,
                        purchase = saved.purchase,
                        category = saved.category,
                        tags = saved.tags,
                        notes = saved.notes,
                        imageBase64 = encoded
                    )
                )
            )
        )
        org.junit.Assert.assertTrue(html.contains("Kiran Tex"))
        org.junit.Assert.assertTrue(html.contains("1850"))
        org.junit.Assert.assertTrue(html.contains("1200"))
        org.junit.Assert.assertTrue(html.contains("festive,yellow"))
        org.junit.Assert.assertTrue(html.contains("data-party=\"Kiran Tex\""))
        org.junit.Assert.assertTrue(html.contains("data-price=\"1850\""))
        org.junit.Assert.assertTrue(html.contains("data-purchase=\"1200\""))
        org.junit.Assert.assertTrue(html.contains("data-category=\"1.MED-1\""))
        org.junit.Assert.assertTrue(html.contains("data-tags=\"festive,yellow\""))
        org.junit.Assert.assertTrue(html.contains("1. Name"))
        org.junit.Assert.assertTrue(html.contains("2. Party Name"))
        org.junit.Assert.assertTrue(html.contains("3. Price"))
        org.junit.Assert.assertTrue(html.contains("4. Purchase"))
        org.junit.Assert.assertTrue(html.contains("5. Category"))
        org.junit.Assert.assertTrue(html.contains("6. Tags"))
        org.junit.Assert.assertTrue(html.contains("7. Notes"))
    }

    @Test
    fun billsScreen_showsSuitSareePantShirtCategories_articleThumbnails_andUploadDialog() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val (baseState, vm) = makeStateAndVm()

        val suitBill = ShopBill(
            id = "bill_suit_1",
            title = "Anarkali Festive Bill",
            partyName = "Kiran Textiles",
            category = "Suits",
            billNumber = "INV-101",
            billDate = "21 Nov 2026",
            totalAmount = "18500",
            billImageBase64 = encoded
        )
        val sareeBill = ShopBill(
            id = "bill_saree_1",
            title = "Silk Saree Lot",
            partyName = "Surat Mills",
            category = "Sarees",
            billNumber = "INV-202",
            billDate = "21 Nov 2026",
            totalAmount = "24000",
            billImageBase64 = encoded
        )
        val suitArticles = listOf(
            BillArticlePhoto(
                id = "art_s1",
                billId = "bill_suit_1",
                title = "Yellow Organza Suit",
                partyName = "Kiran Textiles",
                price = "1650",
                purchase = "1100",
                category = "Suits",
                imageBase64 = encoded
            ),
            BillArticlePhoto(
                id = "art_s2",
                billId = "bill_suit_1",
                title = "Pink Velvet Suit",
                partyName = "Kiran Textiles",
                price = "1950",
                purchase = "1300",
                category = "Suits",
                imageBase64 = encoded
            )
        )

        val stateWithBills = baseState.copy(
            bills = listOf(suitBill, sareeBill),
            billArticlesByBillId = mapOf("bill_suit_1" to suitArticles)
        )

        composeRule.setContent {
            ShopKeepTheme {
                BillsScreen(uiState = stateWithBills, viewModel = vm)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bills_filter_All").assertIsDisplayed()
        composeRule.onNodeWithTag("bills_filter_Suits").assertIsDisplayed()
        composeRule.onNodeWithTag("bills_filter_Sarees").assertIsDisplayed()
        composeRule.onNodeWithTag("bills_filter_Pant-Shirts").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("bill_card_bill_suit_1").assertExists()
        composeRule.onNodeWithTag("bill_photo_thumb_bill_suit_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bill_articles_right_column_bill_suit_1", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("add_articles_to_bill_bill_suit_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bill_article_thumb_art_s1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bill_article_thumb_art_s2").performScrollTo().assertIsDisplayed()

        // Verify right-side vertical column placement: articles column is right of bill photo,
        // and art_s2 is stacked vertically below art_s1 in the same line
        val billPhotoBounds = composeRule.onNodeWithTag("bill_photo_thumb_bill_suit_1")
            .fetchSemanticsNode().boundsInRoot
        val rightColBounds = composeRule.onNodeWithTag("bill_articles_right_column_bill_suit_1", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val art1Bounds = composeRule.onNodeWithTag("bill_article_thumb_art_s1")
            .fetchSemanticsNode().boundsInRoot
        val art2Bounds = composeRule.onNodeWithTag("bill_article_thumb_art_s2")
            .fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue(
            "Right column (${rightColBounds.left}) must sit right of bill photo (${billPhotoBounds.right})",
            rightColBounds.left >= billPhotoBounds.right - 2f
        )
        org.junit.Assert.assertTrue(
            "Article 2 (${art2Bounds.top}) must stack vertically below Article 1 (${art1Bounds.bottom})",
            art2Bounds.top >= art1Bounds.bottom - 2f
        )
        org.junit.Assert.assertEquals(art1Bounds.left, art2Bounds.left, 2f)

        // Scroll back to bill photo, tap to open zoom dialog, zoom in, then close
        composeRule.onNodeWithTag("bill_photo_thumb_bill_suit_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bill_photo_zoom_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("1.0x").assertIsDisplayed()
        composeRule.onNodeWithTag("zoom_in_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1.5x").assertIsDisplayed()
        composeRule.onNodeWithTag("close_zoom_dialog_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bill_photo_zoom_dialog").assertDoesNotExist()

        // Filter to Sarees -> only Silk Saree Lot remains visible
        composeRule.onNodeWithTag("bills_filter_Sarees").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bill_card_bill_saree_1").assertIsDisplayed()
        composeRule.onNodeWithTag("bill_card_bill_suit_1").assertDoesNotExist()

        // Open Upload Bill & Articles dialog from FAB
        composeRule.onNodeWithTag("add_bill_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_edit_bill_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("bill_title_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("add_draft_articles_button").performScrollTo().assertIsDisplayed()

        // Verify UploadedPhotoLibrary collects Bill scan + Article thumbnails under BILLS source
        val libEntries = com.example.ui.components.UploadedPhotoLibrary.collectEntries(
            shopPhotos = emptyList(),
            stockItems = emptyList(),
            sharedBoards = emptyList(),
            sharedBoardItemsByCode = emptyMap(),
            bills = listOf(suitBill),
            billArticlesByBillId = mapOf("bill_suit_1" to suitArticles)
        )
        org.junit.Assert.assertEquals(3, libEntries.size)
        org.junit.Assert.assertTrue(
            libEntries.all { it.sourceType == com.example.ui.components.LibraryPhotoSourceType.BILLS }
        )
    }

    @Test
    fun billsScreen_organizesBillsIntoCategories_groupsMovesAndSortsCategories() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val (baseState, vm) = makeStateAndVm()

        val suitBill = ShopBill(
            id = "bill_suit_org",
            title = "Festive Suits Lot",
            partyName = "Kiran Textiles",
            category = "Suits",
            totalAmount = "18500",
            billImageBase64 = encoded
        )
        val sareeBill = ShopBill(
            id = "bill_saree_org",
            title = "Bridal Sarees Lot",
            partyName = "Surat Mills",
            category = "Sarees",
            totalAmount = "24000",
            billImageBase64 = encoded
        )
        val stateWithBills = baseState.copy(
            bills = listOf(suitBill, sareeBill),
            customBillCategories = listOf(
                com.example.data.model.BillCategory(
                    id = "kurtis",
                    name = "Kurtis",
                    isHidden = false,
                    sortOrder = 4
                )
            )
        )

        composeRule.setContent {
            ShopKeepTheme {
                BillsScreen(uiState = stateWithBills, viewModel = vm)
            }
        }
        composeRule.waitForIdle()

        // Custom category chip should appear alongside defaults
        composeRule.onNodeWithTag("bills_filter_Kurtis").performScrollTo().assertIsDisplayed()

        // Toggle Group by Category -> category folders appear with counts & "+ Add" buttons
        composeRule.onNodeWithTag("bills_group_toggle_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bills_list").performScrollToNode(hasTestTag("bill_category_section_Suits"))
        composeRule.onNodeWithTag("bill_category_section_Suits").assertIsDisplayed()
        composeRule.onNodeWithTag("bills_list").performScrollToNode(hasTestTag("bill_category_section_Sarees"))
        composeRule.onNodeWithTag("bill_category_section_Sarees").assertIsDisplayed()
        composeRule.onNodeWithTag("bills_list").performScrollToNode(hasTestTag("bill_category_section_Kurtis"))
        composeRule.onNodeWithTag("bill_category_section_Kurtis").assertIsDisplayed()
        composeRule.onNodeWithTag("add_bill_in_cat_Kurtis").assertIsDisplayed()

        // Scroll back to Suits header, collapse Suits folder -> bill inside hides, expand -> bill returns
        composeRule.onNodeWithTag("bills_list").performScrollToNode(hasTestTag("toggle_bill_category_Suits"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_bill_category_Suits").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bill_card_bill_suit_org").assertDoesNotExist()
        composeRule.onNodeWithTag("toggle_bill_category_Suits").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bills_list").performScrollToNode(hasTestTag("bill_card_bill_suit_org"))
        composeRule.onNodeWithTag("bill_card_bill_suit_org").assertIsDisplayed()

        // Quick Move-to-Category menu on bill card lists categories & New Category...
        composeRule.onNodeWithTag("move_bill_category_bill_suit_org").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("move_bill_bill_suit_org_to_Kurtis").assertIsDisplayed()
        composeRule.onNodeWithTag("move_bill_new_cat_bill_suit_org").assertIsDisplayed()
        composeRule.onNodeWithTag("move_bill_new_cat_bill_suit_org").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("move_bill_new_cat_input").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()

        // Open Organize Bill Categories dialog
        composeRule.onNodeWithTag("bills_manage_categories_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Organize Bill Categories").assertIsDisplayed()
        composeRule.onNodeWithTag("manage_new_category_input").assertIsDisplayed()
        composeRule.onNodeWithTag("manage_sort_ALPHABETICAL_ASC").assertIsDisplayed()
        composeRule.onNodeWithTag("manage_rename_category_Suits").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun billsScreen_clubsBillsByParty_underCategoriesAndFiltersAndRenamesParties() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val (baseState, vm) = makeStateAndVm()

        val suitBill1 = ShopBill(
            id = "b_suit_k1",
            title = "Festive Organza Suits",
            partyName = "Kiran Textiles",
            category = "Suits",
            totalAmount = "12000",
            billImageBase64 = encoded
        )
        val suitBill2 = ShopBill(
            id = "b_suit_k2",
            title = "Velvet Bridal Suits",
            partyName = "kiran textiles",
            category = "Suits",
            totalAmount = "8000",
            billImageBase64 = encoded
        )
        val suitBillRoyal = ShopBill(
            id = "b_suit_r1",
            title = "Cotton Daily Suits",
            partyName = "Royal Mills",
            category = "Suits",
            totalAmount = "9500",
            billImageBase64 = encoded
        )
        val sareeBill = ShopBill(
            id = "b_saree_1",
            title = "Banarasi Silk Sarees",
            partyName = "Surat Silk",
            category = "Sarees",
            totalAmount = "21000",
            billImageBase64 = encoded
        )

        val stateWithBills = baseState.copy(
            bills = listOf(suitBill1, suitBillRoyal, suitBill2, sareeBill),
            billArticlesByBillId = mapOf(
                "b_suit_k1" to listOf(
                    BillArticlePhoto(id = "a1", billId = "b_suit_k1", title = "Suit A", imageBase64 = encoded)
                )
            )
        )

        composeRule.setContent {
            ShopKeepTheme {
                BillsScreen(uiState = stateWithBills, viewModel = vm)
            }
        }
        composeRule.waitForIdle()

        // Filter to Suits category, then turn ON Club by Party
        composeRule.onNodeWithTag("bills_filter_Suits").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bills_club_party_toggle_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Both Kiran Textiles bills (case-insensitive) must club together under one header above Royal Mills
        composeRule.onNodeWithTag("bills_list").performScrollToNode(hasTestTag("party_club_section_kiran textiles"))
        composeRule.onNodeWithTag("party_club_section_kiran textiles").assertIsDisplayed()
        composeRule.onNodeWithText("2 bills • 1 article • Total 20000").assertIsDisplayed()
        composeRule.onNodeWithTag("bills_list").performScrollToNode(hasTestTag("bill_card_b_suit_k1"))
        composeRule.onNodeWithTag("bill_card_b_suit_k1").assertIsDisplayed()
        composeRule.onNodeWithTag("bills_list").performScrollToNode(hasTestTag("bill_card_b_suit_k2"))
        composeRule.onNodeWithTag("bill_card_b_suit_k2").assertIsDisplayed()

        // Royal Mills sits in its own club header under Suits; Surat Silk (Sarees) is excluded
        composeRule.onNodeWithTag("bills_list").performScrollToNode(hasTestTag("party_club_section_royal mills"))
        composeRule.onNodeWithTag("party_club_section_royal mills").assertIsDisplayed()
        composeRule.onNodeWithTag("party_club_section_surat silk").assertDoesNotExist()

        // Collapse Kiran Textiles party club -> its bills hide; expand -> return
        composeRule.onNodeWithTag("bills_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_party_club_kiran textiles").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bill_card_b_suit_k1").assertDoesNotExist()
        composeRule.onNodeWithTag("bill_card_b_suit_k2").assertDoesNotExist()
        composeRule.onNodeWithTag("toggle_party_club_kiran textiles").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bills_list").performScrollToNode(hasTestTag("bill_card_b_suit_k1"))
        composeRule.onNodeWithTag("bill_card_b_suit_k1").assertIsDisplayed()

        // Open Rename / Merge dialog from the party club header and verify merge target chip
        composeRule.onNodeWithTag("bills_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rename_party_club_kiran textiles").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rename_party_input").assertIsDisplayed()
        composeRule.onNodeWithTag("merge_into_party_Royal Mills").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()

        // Switch to All + turn ON Group by Category -> Party clubs nest inside Category folders
        composeRule.onNodeWithTag("bills_filter_All").performScrollTo().performClick()
        composeRule.onNodeWithTag("bills_group_toggle_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bills_list").performScrollToNode(hasTestTag("bill_category_section_Suits"))
        composeRule.onNodeWithTag("bill_category_section_Suits").assertIsDisplayed()
        composeRule.onNodeWithTag("bills_list").performScrollToNode(hasTestTag("party_club_section_suits_kiran textiles"))
        composeRule.onNodeWithTag("party_club_section_suits_kiran textiles").assertIsDisplayed()

        // Filter specifically to Royal Mills via Party dropdown -> Kiran club disappears, Royal Mills stays
        composeRule.onNodeWithTag("bills_party_filter_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("party_filter_item_Royal Mills").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bills_list").performScrollToNode(hasTestTag("bill_card_b_suit_r1"))
        composeRule.onNodeWithTag("bill_card_b_suit_r1").assertIsDisplayed()
        composeRule.onNodeWithTag("bill_card_b_suit_k1").assertDoesNotExist()
    }

    @Test
    fun billsScreen_reordersBillArticles_andPlacesQuantityBeforePurchasePrice() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val (baseState, vm) = makeStateAndVm()

        val bill = ShopBill(
            id = "bill_reorder_1",
            title = "Festive Suit Bill",
            partyName = "Kiran Textiles",
            category = "Suits",
            billImageBase64 = encoded
        )
        val art1 = BillArticlePhoto(
            id = "art_r1",
            billId = bill.id,
            title = "First Organza Suit",
            price = "1650",
            quantity = "6 pcs",
            purchase = "1100",
            category = "Suits",
            imageBase64 = encoded,
            sortOrder = 1
        )
        val art2 = BillArticlePhoto(
            id = "art_r2",
            billId = bill.id,
            title = "Second Velvet Suit",
            price = "1950",
            quantity = "4 sets",
            purchase = "1350",
            category = "Suits",
            imageBase64 = encoded,
            sortOrder = 2
        )
        val art3 = BillArticlePhoto(
            id = "art_r3",
            billId = bill.id,
            title = "Third Silk Suit",
            price = "2200",
            quantity = "2 pcs",
            purchase = "1500",
            category = "Suits",
            imageBase64 = encoded,
            sortOrder = 3
        )

        var draftArticles by mutableStateOf(
            listOf(
                com.example.ui.bills.DraftBillArticle(
                    localId = "draft_1",
                    title = "Draft One",
                    quantity = "5 pcs",
                    purchase = "900",
                    imageBase64 = encoded
                ),
                com.example.ui.bills.DraftBillArticle(
                    localId = "draft_2",
                    title = "Draft Two",
                    quantity = "3 pcs",
                    purchase = "1050",
                    imageBase64 = encoded
                )
            )
        )
        var showDraftDialog by mutableStateOf(false)

        val stateWithBills = baseState.copy(
            bills = listOf(bill),
            billArticlesByBillId = mapOf(bill.id to listOf(art1, art2, art3))
        )

        composeRule.setContent {
            ShopKeepTheme {
                BillsScreen(uiState = stateWithBills, viewModel = vm)
                if (showDraftDialog) {
                    com.example.ui.bills.AddOrEditBillDialog(
                        existingBill = null,
                        billImageBase64 = encoded,
                        draftArticles = draftArticles,
                        availableCategories = listOf("Suits", "Sarees"),
                        initialCategory = "Suits",
                        onPickBillPhotoClick = {},
                        onCropBillPhotoClick = {},
                        onZoomBillPhotoClick = {},
                        onRemoveBillPhotoClick = {},
                        onAddDraftArticlesClick = {},
                        onUpdateDraftArticle = {},
                        onMoveDraftArticle = { localId, dir ->
                            val idx = draftArticles.indexOfFirst { it.localId == localId }
                            val target = idx + dir
                            if (idx in draftArticles.indices && target in draftArticles.indices) {
                                val mutable = draftArticles.toMutableList()
                                val item = mutable.removeAt(idx)
                                mutable.add(target, item)
                                draftArticles = mutable
                            }
                        },
                        onCropDraftArticleClick = { _, _ -> },
                        onRemoveDraftArticle = {},
                        onSave = { _, _, _, _, _, _, _, _ -> },
                        onDismiss = { showDraftDialog = false }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // 1. Quantity displays on bill card article thumbnails
        composeRule.onNodeWithText("Qty: 6 pcs").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Qty: 4 sets").performScrollTo().assertIsDisplayed()

        // 2. Open ArticlePreviewDialog -> Edit Details and verify Quantity sits before Purchase Price
        composeRule.onNodeWithTag("bill_article_thumb_art_r1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("article_preview_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Qty: 6 pcs").assertExists()
        composeRule.onNodeWithTag("edit_article_metadata_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("photo_price_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("photo_quantity_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("photo_purchase_input").performScrollTo().assertIsDisplayed()
        val priceBounds = composeRule.onNodeWithTag("photo_price_input").fetchSemanticsNode().boundsInRoot
        val qtyBounds = composeRule.onNodeWithTag("photo_quantity_input").fetchSemanticsNode().boundsInRoot
        val purchaseBounds = composeRule.onNodeWithTag("photo_purchase_input").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue(
            "Quantity (${qtyBounds.top}) must appear after Price (${priceBounds.bottom})",
            qtyBounds.top >= priceBounds.bottom - 2f
        )
        org.junit.Assert.assertTrue(
            "Quantity (${qtyBounds.bottom}) must appear before Purchase Price (${purchaseBounds.top})",
            purchaseBounds.top >= qtyBounds.bottom - 2f
        )

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.waitForIdle()

        // 3. Reorder existing bill articles from bill card right column
        composeRule.onNodeWithTag("reorder_bill_articles_${bill.id}").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reorder_articles_dialog").assertIsDisplayed()

        val initialRow1Top = composeRule.onNodeWithTag("reorder_article_row_art_r1").fetchSemanticsNode().boundsInRoot.top
        val initialRow2Top = composeRule.onNodeWithTag("reorder_article_row_art_r2").fetchSemanticsNode().boundsInRoot.top
        org.junit.Assert.assertTrue(initialRow1Top < initialRow2Top)

        composeRule.onNodeWithTag("reorder_article_down_art_r1").performClick()
        composeRule.waitForIdle()

        val movedRow1Top = composeRule.onNodeWithTag("reorder_article_row_art_r1").fetchSemanticsNode().boundsInRoot.top
        val movedRow2Top = composeRule.onNodeWithTag("reorder_article_row_art_r2").fetchSemanticsNode().boundsInRoot.top
        org.junit.Assert.assertTrue(
            "art_r1 ($movedRow1Top) should now sit below art_r2 ($movedRow2Top)",
            movedRow2Top < movedRow1Top
        )

        composeRule.onNodeWithTag("confirm_reorder_articles_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reorder_articles_dialog").assertDoesNotExist()

        // 4. Verify draft article reordering in AddOrEditBillDialog
        showDraftDialog = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("move_draft_article_down_draft_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals(listOf("draft_2", "draft_1"), draftArticles.map { it.localId })
    }

    @Test
    fun billsScreen_showsUpTo15ArticlesOnOneScreen_andAllowsMoreThan5Articles() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val (baseState, vm) = makeStateAndVm()

        val bill = ShopBill(
            id = "bill_18_arts",
            title = "Mega Wholesale Suit Lot",
            partyName = "Laxmi Mills",
            category = "Suits",
            totalAmount = "45000",
            billImageBase64 = encoded
        )
        val eighteenArticles = (1..18).map { i ->
            BillArticlePhoto(
                id = "art_$i",
                billId = bill.id,
                title = "Article $i",
                price = "${1000 + i * 50}",
                quantity = "$i pcs",
                purchase = "${700 + i * 30}",
                category = "Suits",
                imageBase64 = encoded,
                sortOrder = i
            )
        }
        val eightDrafts = (1..8).map { i ->
            com.example.ui.bills.DraftBillArticle(
                localId = "d_$i",
                title = "Draft $i",
                quantity = "$i pcs",
                imageBase64 = encoded
            )
        }
        var showDraftDialog by mutableStateOf(false)

        val stateWithBills = baseState.copy(
            bills = listOf(bill),
            billArticlesByBillId = mapOf(bill.id to eighteenArticles)
        )

        composeRule.setContent {
            ShopKeepTheme {
                BillsScreen(uiState = stateWithBills, viewModel = vm)
                if (showDraftDialog) {
                    com.example.ui.bills.AddOrEditBillDialog(
                        existingBill = null,
                        billImageBase64 = encoded,
                        draftArticles = eightDrafts,
                        availableCategories = listOf("Suits", "Sarees"),
                        initialCategory = "Suits",
                        onPickBillPhotoClick = {},
                        onCropBillPhotoClick = {},
                        onZoomBillPhotoClick = {},
                        onRemoveBillPhotoClick = {},
                        onAddDraftArticlesClick = {},
                        onUpdateDraftArticle = {},
                        onCropDraftArticleClick = { _, _ -> },
                        onRemoveDraftArticle = {},
                        onSave = { _, _, _, _, _, _, _, _ -> },
                        onDismiss = { showDraftDialog = false }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Card displays articles 1..15 directly (3 in right column + 12 in 4-col grid below), and +3 more for 16..18
        composeRule.onNodeWithTag("bill_articles_grid_${bill.id}", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("bill_article_thumb_art_1").assertExists()
        composeRule.onNodeWithTag("bill_article_thumb_art_6").assertExists()
        composeRule.onNodeWithTag("bill_article_thumb_art_15").assertExists()
        composeRule.onNodeWithTag("bill_article_thumb_art_16").assertDoesNotExist()
        composeRule.onNodeWithTag("bill_articles_more_${bill.id}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("+3 more (View all 18)").assertIsDisplayed()

        // Tapping "+3 more" opens BillDetailDialog displaying all 18 in the multi-column grid
        composeRule.onNodeWithTag("bill_articles_more_${bill.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bill_detail_dialog").assertIsDisplayed()
        composeRule.onAllNodes(androidx.compose.ui.test.hasText("Articles (18)"))[1].assertIsDisplayed()
        composeRule.onNodeWithTag("detail_article_card_art_1").assertExists()
        composeRule.onNodeWithTag("detail_article_card_art_15").assertExists()
        composeRule.onNodeWithTag("detail_article_card_art_18").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Close").performClick()
        composeRule.waitForIdle()

        // Draft dialog supports > 5 draft articles cleanly with overflow grid
        showDraftDialog = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Articles (8)").assertIsDisplayed()
        composeRule.onNodeWithTag("draft_articles_grid", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("draft_article_item_d_8").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun billsScreen_showsProfitPercentageAfterPurchase_andAutoCalculatesFromPriceAndPurchase() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val (baseState, vm) = makeStateAndVm()

        val bill = ShopBill(
            id = "bill_profit_1",
            title = "Festive Suit Bill",
            partyName = "Kiran Textiles",
            category = "Suits",
            billImageBase64 = encoded
        )
        val article = BillArticlePhoto(
            id = "art_p1",
            billId = bill.id,
            title = "Embroidered Suit",
            price = "1500",
            quantity = "4 pcs",
            purchase = "1000",
            category = "Suits",
            imageBase64 = encoded,
            sortOrder = 1
        )

        val stateWithBills = baseState.copy(
            bills = listOf(bill),
            billArticlesByBillId = mapOf(bill.id to listOf(article))
        )

        composeRule.setContent {
            ShopKeepTheme {
                BillsScreen(uiState = stateWithBills, viewModel = vm)
            }
        }
        composeRule.waitForIdle()

        // 1. Bill card article thumbnail displays calculated Profit: 50%
        composeRule.onNodeWithText("Profit: 50%").performScrollTo().assertIsDisplayed()

        // 2. Open ArticlePreviewDialog and verify "Profit Percentage:" row appears in metadata detail card
        composeRule.onNodeWithTag("bill_article_thumb_art_p1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("article_preview_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Profit Percentage:").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("50%").assertExists()

        // 3. Open Edit Details -> verify Profit Percentage sits directly after 4. Purchase and before 5. Category
        composeRule.onNodeWithTag("edit_article_metadata_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("photo_purchase_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("photo_profit_percentage_input").performScrollTo().assertIsDisplayed()
        val purchaseBounds = composeRule.onNodeWithTag("photo_purchase_input").fetchSemanticsNode().boundsInRoot
        val profitBounds1 = composeRule.onNodeWithTag("photo_profit_percentage_input").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue(
            "Profit Percentage (${profitBounds1.top}) must appear after Purchase (${purchaseBounds.bottom})",
            profitBounds1.top >= purchaseBounds.bottom - 2f
        )

        composeRule.onNodeWithTag("photo_category_input").performScrollTo().assertIsDisplayed()
        val profitBounds2 = composeRule.onNodeWithTag("photo_profit_percentage_input").fetchSemanticsNode().boundsInRoot
        val categoryBounds = composeRule.onNodeWithTag("photo_category_input").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue(
            "Profit Percentage (${profitBounds2.bottom}) must appear before Category (${categoryBounds.top})",
            categoryBounds.top >= profitBounds2.bottom - 2f
        )

        // 4. Updating Purchase from 1000 to 1200 auto-recalculates Profit Percentage from 50% to 25%
        composeRule.onNodeWithTag("photo_purchase_input").performScrollTo().performTextReplacement("1200")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_profit_percentage_input").performScrollTo()
        composeRule.onNodeWithText("25%").assertExists()
    }

    @Test
    fun shareBillsLinkDialog_managesAllowedEmailsAndDisplaysRestrictedShareUrl() {
        val existingLink = com.example.data.model.SharedBillLink(
            id = "BILLS-99AA11",
            shareCode = "BILLS-99AA11",
            title = "Diwali Bills",
            ownerId = "owner_1",
            ownerName = "Nandwani Shop",
            ownerEmail = "owner@gmail.com",
            allowedEmails = listOf("buyer@gmail.com"),
            categoryFilter = "Sarees",
            billCount = 4,
            articleCount = 12
        )
        var publishedEmails: List<String> = emptyList()
        var deletedCode: String? = null
        var previewedCode: String? = null

        composeRule.setContent {
            ShopKeepTheme {
                com.example.ui.bills.ShareBillsLinkDialog(
                    mySharedLinks = listOf(existingLink),
                    availableCategories = listOf("Suits", "Sarees"),
                    totalBillsCount = 4,
                    onPublishOrUpdate = { _, _, emails, _ ->
                        publishedEmails = emails
                    },
                    onDeleteLink = { code -> deletedCode = code },
                    onPreviewInApp = { code -> previewedCode = code },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("share_bills_link_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("allowed_email_chip_buyer@gmail.com").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("share_bills_url_text").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("https://nandwanifamily242l-hash.github.io/SHOPKEEP/?bills=BILLS-99AA11")
            .performScrollTo()
            .assertIsDisplayed()

        // Entering an invalid email shows inline validation error
        composeRule.onNodeWithTag("share_bills_email_input").performScrollTo().performTextReplacement("invalid-email")
        composeRule.onNodeWithTag("share_bills_add_email_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("share_bills_email_error").performScrollTo().assertIsDisplayed()

        // Entering valid comma/space separated emails normalizes and adds chips
        composeRule.onNodeWithTag("share_bills_email_input")
            .performScrollTo()
            .performTextReplacement("Partner@Gmail.com, staff@shop.in")
        composeRule.onNodeWithTag("share_bills_add_email_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("allowed_email_chip_partner@gmail.com").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("allowed_email_chip_staff@shop.in").performScrollTo().assertIsDisplayed()

        // Publish passes normalized allowedEmails list
        composeRule.onNodeWithTag("share_bills_publish_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals(
            listOf("buyer@gmail.com", "partner@gmail.com", "staff@shop.in"),
            publishedEmails
        )

        // Preview in App button triggers callback with shareCode
        composeRule.onNodeWithTag("preview_bills_in_app_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals("BILLS-99AA11", previewedCode)

        // Delete button triggers confirmation and callback
        composeRule.onNodeWithTag("delete_bills_link_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_delete_bills_link_button").performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals("BILLS-99AA11", deletedCode)
    }

    @Test
    fun billsScreen_sharedViewerMode_displaysReadOnlyBillsAndHidesMutations() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val (baseState, vm) = makeStateAndVm()

        val sharedBill = ShopBill(
            id = "shared_bill_1",
            title = "Surat Silk Invoice",
            partyName = "Surat Silk House",
            category = "Sarees",
            billNumber = "INV-777",
            totalAmount = "14200",
            billImageBase64 = encoded
        )
        val sharedArticle = BillArticlePhoto(
            id = "shared_art_1",
            billId = sharedBill.id,
            title = "Zari Saree",
            quantity = "5 pcs",
            price = "1800",
            purchase = "1200",
            category = "Sarees",
            imageBase64 = encoded
        )
        val bundle = com.example.data.model.SharedBillBundle(
            link = com.example.data.model.SharedBillLink(
                id = "BILLS-VIEW11",
                shareCode = "BILLS-VIEW11",
                title = "Partner Bills View",
                ownerId = "other_owner",
                ownerName = "Main Shop",
                allowedEmails = listOf("partner@gmail.com")
            ),
            bills = listOf(sharedBill),
            articlesByBillId = mapOf(sharedBill.id to listOf(sharedArticle))
        )

        composeRule.setContent {
            ShopKeepTheme {
                BillsScreen(
                    uiState = baseState.copy(activeSharedBillBundle = bundle),
                    viewModel = vm
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("shared_bills_viewer_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("close_shared_bills_viewer_button").assertIsDisplayed()
        composeRule.onNodeWithTag("add_bill_fab").assertDoesNotExist()
        composeRule.onNodeWithTag("delete_bill_shared_bill_1").assertDoesNotExist()
        composeRule.onNodeWithTag("add_articles_to_bill_shared_bill_1").assertDoesNotExist()

        composeRule.onNodeWithTag("bill_card_shared_bill_1").performScrollTo().assertExists()
        composeRule.onNodeWithTag("bill_article_thumb_shared_art_1").performScrollTo().assertIsDisplayed()

        // Tapping article thumbnail opens read-only ArticlePreviewDialog without delete or edit controls
        composeRule.onNodeWithTag("bill_article_thumb_shared_art_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("article_preview_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("delete_article_button").assertDoesNotExist()
        composeRule.onNodeWithTag("edit_article_metadata_button").assertDoesNotExist()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.waitForIdle()

        // Tapping bill photo opens read-only ZoomableBillPhotoDialog without crop control
        composeRule.onNodeWithTag("bill_photo_thumb_shared_bill_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bill_photo_zoom_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("close_zoom_dialog_button").performClick()
        composeRule.waitForIdle()

        // Tapping bill card body (outside photo zoom box) opens read-only BillDetailDialog
        composeRule.onNodeWithText("Amount: 14200", useUnmergedTree = true)
            .performScrollTo()
            .performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bill_detail_dialog").assertExists()
        composeRule.onNodeWithTag("detail_article_card_shared_art_1").assertExists()
        composeRule.onNodeWithTag("detail_edit_bill_button").assertDoesNotExist()
        composeRule.onNodeWithTag("detail_add_articles_button").assertDoesNotExist()
        composeRule.onNodeWithTag("detail_reorder_articles_button").assertDoesNotExist()
    }

    @Test
    fun imageMetadataFormFields_tracksPiecesLeftAndAutoFillsTodayDate() {
        var piecesLeft by mutableStateOf("")
        var piecesLeftDate by mutableStateOf("")

        composeRule.setContent {
            ShopKeepTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(rememberScrollState())
                ) {
                    com.example.ui.checklist.ImageMetadataFormFields(
                        name = "Kurta Set",
                        onNameChange = {},
                        partyName = "Jaipur Loom",
                        onPartyNameChange = {},
                        price = "1500",
                        onPriceChange = {},
                        purchase = "1000",
                        onPurchaseChange = {},
                        category = "Suits",
                        onCategoryChange = {},
                        tags = "",
                        onTagsChange = {},
                        notes = "",
                        onNotesChange = {},
                        piecesLeft = piecesLeft,
                        onPiecesLeftChange = { piecesLeft = it },
                        piecesLeftDate = piecesLeftDate,
                        onPiecesLeftDateChange = { piecesLeftDate = it }
                    )
                    com.example.ui.checklist.ImageMetadataDetailCard(
                        name = "Kurta Set",
                        partyName = "Jaipur Loom",
                        price = "1500",
                        purchase = "1000",
                        category = "Suits",
                        tags = "",
                        notes = "",
                        piecesLeft = piecesLeft,
                        piecesLeftDate = piecesLeftDate
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val expectedToday = com.example.ui.checklist.formatTodayStockDate()
        composeRule.onNodeWithTag("photo_pieces_left_input").performScrollTo().performTextReplacement("7 pcs")
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals("7 pcs", piecesLeft)
        org.junit.Assert.assertEquals(expectedToday, piecesLeftDate)

        // Clear resets both pieces left & date
        composeRule.onNodeWithTag("photo_pieces_clear_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals("", piecesLeft)
        org.junit.Assert.assertEquals("", piecesLeftDate)

        // Custom date + pieces left render cleanly in detail card
        composeRule.onNodeWithTag("photo_pieces_left_date_input").performScrollTo().performTextReplacement("25 Nov 2026")
        composeRule.onNodeWithTag("photo_pieces_left_input").performScrollTo().performTextReplacement("4 pcs")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pieces Left:").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Stock Date:").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodes(androidx.compose.ui.test.hasText("4 pcs"))[1].assertExists()
        composeRule.onAllNodes(androidx.compose.ui.test.hasText("25 Nov 2026"))[1].assertExists()
    }

    @Test
    fun multiPhotoUploadDialog_capturesPiecesLeftAndDateInDraft() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val drafts = listOf(com.example.ui.checklist.DraftMultiPhoto(id = "m1", base64 = encoded))
        var capturedDraft: com.example.ui.checklist.ImageMetadataDraft? = null

        composeRule.setContent {
            ShopKeepTheme {
                com.example.ui.checklist.MultiPhotoUploadDialog(
                    title = "Add Photos",
                    photos = drafts,
                    availableCategories = listOf("Suits", "Sarees"),
                    initialCategory = "Suits",
                    onAddMoreClick = {},
                    onRemovePhoto = {},
                    onSaveMetadata = { capturedDraft = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("photo_pieces_left_date_input").performScrollTo().performTextReplacement("21 Nov 2026")
        composeRule.onNodeWithTag("photo_pieces_left_input").performScrollTo().performTextReplacement("9 pcs")
        composeRule.onNodeWithTag("confirm_save_multi_photos_button").performClick()
        composeRule.waitForIdle()

        org.junit.Assert.assertNotNull(capturedDraft)
        org.junit.Assert.assertEquals("9 pcs", capturedDraft?.piecesLeft)
        org.junit.Assert.assertEquals("21 Nov 2026", capturedDraft?.piecesLeftDate)
    }

    @Test
    fun uploadedPhotoLibrary_andHtmlExport_includePiecesLeftAndDate() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)

        val entries = com.example.ui.components.UploadedPhotoLibrary.collectEntries(
            shopPhotos = listOf(
                com.example.data.model.AreaPhoto(
                    id = "ap_stock",
                    title = "Silk Shawl",
                    piecesLeft = "7 pcs",
                    piecesLeftDate = "25 Nov 2026",
                    imageBase64 = encoded
                )
            ),
            stockItems = emptyList(),
            sharedBoards = emptyList(),
            sharedBoardItemsByCode = emptyMap()
        )
        org.junit.Assert.assertEquals(1, entries.size)
        org.junit.Assert.assertEquals("7 pcs", entries.first().piecesLeft)
        org.junit.Assert.assertEquals("25 Nov 2026", entries.first().piecesLeftDate)

        val filteredByDate = com.example.ui.components.UploadedPhotoLibrary.filterAndSort(
            entries = entries,
            sourceFilterKey = com.example.ui.components.LibraryPhotoEntry.SOURCE_ALL,
            searchQuery = "25 Nov",
            sortOrder = com.example.ui.components.LibrarySortOrder.NEWEST
        )
        org.junit.Assert.assertEquals(1, filteredByDate.size)

        val html = com.example.ui.components.ShareUtils.buildChecklistHtml(
            title = "Stock Snapshot",
            sections = listOf(
                "Shawls" to listOf(
                    com.example.ui.components.HtmlChecklistItem(
                        title = "Silk Shawl",
                        imageBase64 = encoded,
                        piecesLeft = "7 pcs",
                        piecesLeftDate = "25 Nov 2026"
                    )
                )
            )
        )
        org.junit.Assert.assertTrue(html.contains("Left: 7 pcs (25 Nov 2026)"))
        org.junit.Assert.assertTrue(html.contains("data-pieces-left=\"7 pcs\""))
        org.junit.Assert.assertTrue(html.contains("data-pieces-date=\"25 Nov 2026\""))
    }

    @Test
    fun billsScreen_displaysAndEditsPiecesLeftAndDateOnArticles() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val (baseState, vm) = makeStateAndVm()

        val bill = ShopBill(
            id = "bill_pieces_1",
            title = "Winter Stock Invoice",
            partyName = "Apex Textiles",
            category = "Suits",
            billImageBase64 = encoded
        )
        val article = BillArticlePhoto(
            id = "art_pieces_1",
            billId = bill.id,
            title = "Velvet Suit",
            price = "2200",
            quantity = "10 pcs",
            purchase = "1600",
            piecesLeft = "5 pcs",
            piecesLeftDate = "20 Nov 2026",
            category = "Suits",
            imageBase64 = encoded,
            sortOrder = 1
        )
        val stateWithBills = baseState.copy(
            bills = listOf(bill),
            billArticlesByBillId = mapOf(bill.id to listOf(article))
        )

        composeRule.setContent {
            ShopKeepTheme {
                BillsScreen(uiState = stateWithBills, viewModel = vm)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Left: 5 pcs (20 Nov 2026)").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("bill_article_thumb_art_pieces_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("article_preview_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Pieces Left:").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodes(androidx.compose.ui.test.hasText("5 pcs"))[0].assertExists()
        composeRule.onNodeWithText("Stock Date:").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodes(androidx.compose.ui.test.hasText("20 Nov 2026"))[0].assertExists()
        composeRule.onNodeWithTag("pieces_left_history_table").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("edit_article_metadata_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_pieces_left_input").performScrollTo().performTextReplacement("3 pcs")
        composeRule.onNodeWithTag("photo_pieces_left_date_input").performScrollTo().performTextReplacement("25 Nov 2026")
        composeRule.onNodeWithTag("confirm_save_article_metadata_button").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun photosScreen_displaysPiecesLeftSummaryAndOpensEditDialog() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val (baseState, vm) = makeStateAndVm()

        val photo = com.example.data.model.AreaPhoto(
            id = "ap_pieces_1",
            title = "Front Rack Saree",
            category = "Sarees",
            price = "1800",
            piecesLeft = "3 sets",
            piecesLeftDate = "24 Nov 2026",
            imageBase64 = encoded
        )

        composeRule.setContent {
            ShopKeepTheme {
                PhotosScreen(
                    uiState = baseState.copy(photos = listOf(photo)),
                    viewModel = vm
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Price: 1800 • Left: 3 sets (24 Nov 2026)")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag("edit_photo_metadata_ap_pieces_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_pieces_left_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("photo_pieces_left_date_input").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun imageMetadataFormFields_tracksMultiplePiecesLeftTableEntriesAndSupportsEditing() {
        var latestPieces = ""
        var latestDate = ""
        var latestHistory: List<com.example.data.model.PiecesLeftEntry> = emptyList()

        composeRule.setContent {
            ShopKeepTheme {
                var piecesLeft by remember { mutableStateOf("") }
                var piecesLeftDate by remember { mutableStateOf("") }
                var history by remember {
                    mutableStateOf<List<com.example.data.model.PiecesLeftEntry>>(emptyList())
                }
                latestPieces = piecesLeft
                latestDate = piecesLeftDate
                latestHistory = history

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    com.example.ui.checklist.ImageMetadataFormFields(
                        name = "Cotton Suit",
                        onNameChange = {},
                        partyName = "Raj Textiles",
                        onPartyNameChange = {},
                        price = "1500",
                        onPriceChange = {},
                        purchase = "1100",
                        onPurchaseChange = {},
                        category = "Suits",
                        onCategoryChange = {},
                        tags = "",
                        onTagsChange = {},
                        notes = "",
                        onNotesChange = {},
                        piecesLeft = piecesLeft,
                        onPiecesLeftChange = { piecesLeft = it },
                        piecesLeftDate = piecesLeftDate,
                        onPiecesLeftDateChange = { piecesLeftDate = it },
                        piecesLeftHistory = history,
                        onPiecesLeftHistoryChange = { history = it }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("photo_pieces_left_input").performScrollTo().performTextReplacement("25")
        composeRule.onNodeWithTag("photo_pieces_left_date_input").performScrollTo().performTextReplacement("1/11/2026")
        composeRule.onNodeWithTag("photo_pieces_add_entry_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("photo_pieces_left_input").performScrollTo().performTextReplacement("20")
        composeRule.onNodeWithTag("photo_pieces_left_date_input").performScrollTo().performTextReplacement("05/11/2026")
        composeRule.onNodeWithTag("photo_pieces_add_entry_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pieces_left_history_table").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("pieces_history_date_0").assertTextEquals("1/11/2026")
        composeRule.onNodeWithTag("pieces_history_count_0").assertTextEquals("25")
        composeRule.onNodeWithTag("pieces_history_date_1").assertTextEquals("05/11/2026")
        composeRule.onNodeWithTag("pieces_history_count_1").assertTextEquals("20")
        org.junit.Assert.assertEquals(2, latestHistory.size)

        composeRule.onNodeWithTag("edit_pieces_entry_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_pieces_entry_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_entry_date_input").performTextReplacement("06/11/2026")
        composeRule.onNodeWithTag("edit_entry_pieces_input").performTextReplacement("18")
        composeRule.onNodeWithTag("confirm_edit_pieces_entry_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pieces_history_date_1").assertTextEquals("06/11/2026")
        composeRule.onNodeWithTag("pieces_history_count_1").assertTextEquals("18")
        org.junit.Assert.assertEquals("18", latestPieces)
        org.junit.Assert.assertEquals("06/11/2026", latestDate)

        composeRule.onNodeWithTag("delete_pieces_entry_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals(1, latestHistory.size)
        composeRule.onNodeWithTag("pieces_history_date_0").assertTextEquals("06/11/2026")
        composeRule.onNodeWithTag("pieces_history_count_0").assertTextEquals("18")
    }

    @Test
    fun htmlExport_includesPiecesLeftHistoryTableAndJsonAttribute() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val history = listOf(
            com.example.data.model.PiecesLeftEntry(id = "e1", date = "1/11/2026", piecesLeft = "25", recordedAt = 100L),
            com.example.data.model.PiecesLeftEntry(id = "e2", date = "05/11/2026", piecesLeft = "20", recordedAt = 200L)
        )
        val html = com.example.ui.components.ShareUtils.buildChecklistHtml(
            title = "Stock History Export",
            sections = listOf(
                "Suits" to listOf(
                    com.example.ui.components.HtmlChecklistItem(
                        title = "Cotton Suit",
                        imageBase64 = encoded,
                        piecesLeft = "20",
                        piecesLeftDate = "05/11/2026",
                        piecesLeftHistory = history
                    )
                )
            )
        )
        org.junit.Assert.assertTrue(html.contains("data-pieces-history="))
        org.junit.Assert.assertTrue(html.contains("1\\/11\\/2026") || html.contains("1/11/2026"))
        org.junit.Assert.assertTrue(html.contains("05\\/11\\/2026") || html.contains("05/11/2026"))
        org.junit.Assert.assertTrue(html.contains("&quot;piecesLeft&quot;:&quot;25&quot;"))
        org.junit.Assert.assertTrue(html.contains("&quot;piecesLeft&quot;:&quot;20&quot;"))
        org.junit.Assert.assertTrue(html.contains("pieces-table"))
        org.junit.Assert.assertTrue(html.contains("Pieces Left History ("))
    }

    @Test
    fun checklistScreen_photoNoteEditButton_opensEditDialogWithCropAndReplaceButtons() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val (baseState, vm) = makeStateAndVm()

        val photoItem = ChecklistItem(
            id = "c_photo_1",
            title = "Silk Kurta",
            category = "Beverages",
            price = "1200",
            imageBase64 = encoded
        )

        composeRule.setContent {
            ShopKeepTheme {
                ChecklistScreen(
                    uiState = baseState.copy(checklistItems = listOf(photoItem)),
                    viewModel = vm
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("personal_checklist_list")
            .performScrollToNode(hasTestTag("edit_photo_note_c_photo_1"))
        composeRule.onNodeWithTag("edit_photo_note_c_photo_1").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Edit Stock Item").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_dialog_crop_photo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_dialog_add_more_photos_button").assertIsDisplayed()

        composeRule.onNodeWithTag("edit_dialog_crop_photo_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Edit Shop Photo").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_save_button").assertIsDisplayed()
    }

    @Test
    fun checklistPhotoNotePreviewDialog_displaysCropEditAndEditInfoWithoutScrolling() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(120, 120, android.graphics.Bitmap.Config.ARGB_8888)
        val history = listOf(
            com.example.data.model.PiecesLeftEntry(id = "e1", date = "01/11/2026", piecesLeft = "25", recordedAt = 100L),
            com.example.data.model.PiecesLeftEntry(id = "e2", date = "05/11/2026", piecesLeft = "20", recordedAt = 200L),
            com.example.data.model.PiecesLeftEntry(id = "e3", date = "10/11/2026", piecesLeft = "15", recordedAt = 300L)
        )
        var openedEditor = false
        var openedDetails = false

        composeRule.setContent {
            ShopKeepTheme {
                com.example.ui.checklist.ChecklistPhotoNotePreviewDialog(
                    title = "Velvet Bridal Suit",
                    quantity = "15 pcs",
                    notes = "Top shelf rack A, front display section with heavy embroidery",
                    isSelected = false,
                    bitmap = tinyBitmap,
                    onToggleSelect = {},
                    onOpenEditor = { openedEditor = true },
                    onDismiss = {},
                    partyName = "Apex Textiles",
                    price = "2400",
                    purchase = "1700",
                    category = "Suits",
                    tags = "bridal, velvet",
                    piecesLeft = "15",
                    piecesLeftDate = "10/11/2026",
                    piecesLeftHistory = history,
                    onEditDetails = { openedDetails = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("preview_crop_edit_button").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_edit_details_button").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_toggle_select_button").assertIsDisplayed()

        composeRule.onNodeWithTag("preview_edit_details_button").performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertTrue(openedDetails)

        composeRule.onNodeWithTag("preview_crop_edit_button").performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertTrue(openedEditor)
    }

    @Test
    fun multiPhotoUploadDialog_allowsEditingIndividualPhotosBeforeSaving() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(24, 24, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        var drafts by mutableStateOf(
            listOf(
                com.example.ui.checklist.DraftMultiPhoto(id = "m1", base64 = encoded, displayName = "Photo 1"),
                com.example.ui.checklist.DraftMultiPhoto(id = "m2", base64 = encoded, displayName = "Photo 2")
            )
        )
        var updatedPhotoId = ""

        composeRule.setContent {
            ShopKeepTheme {
                com.example.ui.checklist.MultiPhotoUploadDialog(
                    title = "Add Photo Notes",
                    photos = drafts,
                    availableCategories = listOf("Suits", "Sarees"),
                    initialCategory = "Suits",
                    onAddMoreClick = {},
                    onRemovePhoto = { id -> drafts = drafts.filterNot { it.id == id } },
                    onUpdatePhoto = { id, newB64 ->
                        updatedPhotoId = id
                        drafts = drafts.map { if (it.id == id) it.copy(base64 = newB64) else it }
                    },
                    onSaveMetadata = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("multi_photo_edit_m1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Edit Shop Photo").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_save_button").performClick()
        composeRule.waitForIdle()

        org.junit.Assert.assertEquals("m1", updatedPhotoId)
    }

    @Test
    fun checklistScreen_reorderCategoryItemsButton_opensDialogQuickSortsAndReorders() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val (baseState, vm) = makeStateAndVm()

        val photoZ = ChecklistItem(
            id = "p_z",
            title = "Zebra Drink",
            category = "Beverages",
            price = "500",
            imageBase64 = encoded,
            orderIndex = 1,
            createdAt = 100L
        )
        val photoA = ChecklistItem(
            id = "p_a",
            title = "Apple Fizz",
            category = "Beverages",
            price = "120",
            imageBase64 = encoded,
            orderIndex = 2,
            createdAt = 200L
        )

        composeRule.setContent {
            ShopKeepTheme {
                ChecklistScreen(
                    uiState = baseState.copy(checklistItems = listOf(photoZ, photoA)),
                    viewModel = vm
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("checklist_item_sort_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("personal_checklist_list")
            .performScrollToNode(hasTestTag("reorder_category_items_Beverages"))
        composeRule.onNodeWithTag("reorder_category_items_Beverages").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reorder_checklist_items_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_sort_asc_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // After A -> Z quick sort, Apple Fizz (p_a) is row #1 above Zebra Drink (p_z).
        val appleTop = composeRule.onNodeWithTag("reorder_checklist_row_p_a").fetchSemanticsNode().boundsInRoot.top
        val zebraTop = composeRule.onNodeWithTag("reorder_checklist_row_p_z").fetchSemanticsNode().boundsInRoot.top
        org.junit.Assert.assertTrue("Apple Fizz ($appleTop) should appear before Zebra Drink ($zebraTop)", appleTop < zebraTop)

        // Move Zebra Drink up manually back to #1
        composeRule.onNodeWithTag("reorder_checklist_item_up_p_z").performClick()
        composeRule.waitForIdle()
        val zebraTopAfterMove = composeRule.onNodeWithTag("reorder_checklist_row_p_z").fetchSemanticsNode().boundsInRoot.top
        val appleTopAfterMove = composeRule.onNodeWithTag("reorder_checklist_row_p_a").fetchSemanticsNode().boundsInRoot.top
        org.junit.Assert.assertTrue("Zebra Drink should move back above Apple Fizz", zebraTopAfterMove < appleTopAfterMove)

        composeRule.onNodeWithTag("confirm_save_checklist_order_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reorder_checklist_items_dialog").assertDoesNotExist()
    }

    @Test
    fun checklistScreen_multiPhotoProduct_showsBadgePreviewGalleryAndAddMoreButton() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(24, 24, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val (baseState, vm) = makeStateAndVm()
        val multiItem = ChecklistItem(
            id = "c_multi_1",
            title = "Bridal Gown",
            category = "Beverages",
            imageBase64 = encoded,
            extraImagesBase64 = listOf(encoded, encoded)
        )

        composeRule.setContent {
            ShopKeepTheme {
                ChecklistScreen(
                    uiState = baseState.copy(checklistItems = listOf(multiItem)),
                    viewModel = vm
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("personal_checklist_list")
            .performScrollToNode(hasTestTag("photo_count_badge_c_multi_1"))
        composeRule.onNodeWithTag("photo_count_badge_c_multi_1").assertIsDisplayed()

        // Open preview by clicking the photo card image area (photo_note_card_c_multi_1)
        composeRule.onNodeWithContentDescription("Bridal Gown").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("1/3 photos").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_next_photo_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2/3 photos").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_add_more_photos_button").assertIsDisplayed()
    }

    @Test
    fun photosScreen_multiPhotoCard_showsCountBadgeAddMoreOptionAndPreview() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(24, 24, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val (baseState, vm) = makeStateAndVm()
        val multiAreaPhoto = com.example.data.model.AreaPhoto(
            id = "ap_multi_1",
            title = "Festive Rack",
            category = "Display Shelves",
            imageBase64 = encoded,
            extraImagesBase64 = listOf(encoded)
        )

        composeRule.setContent {
            ShopKeepTheme {
                PhotosScreen(
                    uiState = baseState.copy(photos = listOf(multiAreaPhoto)),
                    viewModel = vm
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("area_photo_count_badge_ap_multi_1").assertIsDisplayed()
        composeRule.onNodeWithTag("add_more_photo_ap_multi_1").assertIsDisplayed()

        // Tap card image to open multi-photo preview with Add Photos option
        composeRule.onNodeWithTag("area_photo_image_ap_multi_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1/2 photos").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_add_more_photos_button").assertIsDisplayed()

        // Open Edit Info dialog from preview and verify Add Photos button inside metadata editor
        composeRule.onNodeWithTag("preview_edit_details_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Update Shop Photo").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_dialog_add_more_photos_button").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_dialog_crop_button").assertIsDisplayed()
    }

    @Test
    fun editableOptionDropdown_supportsSelectAddNewAndInlineEditForPartyCategoryAndTags() {
        var party by mutableStateOf("")
        var category by mutableStateOf("Suits")
        var tags by mutableStateOf("")
        var parties by mutableStateOf(listOf("Kiran Tex", "Surat Mills"))
        var categories by mutableStateOf(listOf("Suits", "Sarees"))
        var tagOptions by mutableStateOf(listOf("bridal", "festive"))

        val addedEvents = mutableListOf<String>()
        val renamedEvents = mutableListOf<String>()

        composeRule.setContent {
            ShopKeepTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    com.example.ui.checklist.ImageMetadataFormFields(
                        name = "Designer Lehenga",
                        onNameChange = {},
                        partyName = party,
                        onPartyNameChange = { party = it },
                        price = "3500",
                        onPriceChange = {},
                        purchase = "2200",
                        onPurchaseChange = {},
                        category = category,
                        onCategoryChange = { category = it },
                        tags = tags,
                        onTagsChange = { tags = it },
                        notes = "",
                        onNotesChange = {},
                        availableParties = parties,
                        onAddParty = { newParty ->
                            addedEvents.add("party:$newParty")
                            if (parties.none { it.equals(newParty, ignoreCase = true) }) {
                                parties = parties + newParty
                            }
                        },
                        onEditParty = { oldP, newP ->
                            renamedEvents.add("party:$oldP->$newP")
                            parties = parties.map { if (it.equals(oldP, ignoreCase = true)) newP else it }
                        },
                        availableCategories = categories,
                        onAddCategory = { newCat ->
                            addedEvents.add("cat:$newCat")
                            if (categories.none { it.equals(newCat, ignoreCase = true) }) {
                                categories = categories + newCat
                            }
                        },
                        onEditCategory = { oldC, newC ->
                            renamedEvents.add("cat:$oldC->$newC")
                            categories = categories.map { if (it.equals(oldC, ignoreCase = true)) newC else it }
                        },
                        availableTags = tagOptions,
                        onAddTag = { newTag ->
                            addedEvents.add("tag:$newTag")
                            if (tagOptions.none { it.equals(newTag, ignoreCase = true) }) {
                                tagOptions = tagOptions + newTag
                            }
                        },
                        onEditTag = { oldT, newT ->
                            renamedEvents.add("tag:$oldT->$newT")
                            tagOptions = tagOptions.map { if (it.equals(oldT, ignoreCase = true)) newT else it }
                        }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // 1) Party Name: open dropdown -> select -> add new -> edit existing
        composeRule.onNodeWithTag("photo_party_name_input_dropdown_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_party_name_input_add_new").assertExists()
        composeRule.onNodeWithTag("photo_party_name_input_option_kiran_tex").performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals("Kiran Tex", party)

        composeRule.onNodeWithTag("photo_party_name_input_dropdown_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_party_name_input_add_new").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_party_name_input_add_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_party_name_input_add_dialog_input").performTextReplacement("Apex Loom")
        composeRule.onNodeWithTag("photo_party_name_input_add_dialog_confirm").performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals("Apex Loom", party)
        org.junit.Assert.assertTrue(addedEvents.contains("party:Apex Loom"))

        composeRule.onNodeWithTag("photo_party_name_input_dropdown_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_party_name_input_edit_apex_loom").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_party_name_input_edit_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_party_name_input_edit_dialog_input").performTextReplacement("Apex Silks")
        composeRule.onNodeWithTag("photo_party_name_input_edit_dialog_confirm").performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals("Apex Silks", party)
        org.junit.Assert.assertTrue(renamedEvents.contains("party:Apex Loom->Apex Silks"))

        // 2) Category Name: open dropdown -> add new -> edit existing
        composeRule.onNodeWithTag("photo_category_input_dropdown_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_category_input_add_new").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_category_input_add_dialog_input").performTextReplacement("Bridal Sets")
        composeRule.onNodeWithTag("photo_category_input_add_dialog_confirm").performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals("Bridal Sets", category)
        org.junit.Assert.assertTrue(addedEvents.contains("cat:Bridal Sets"))

        composeRule.onNodeWithTag("photo_category_input_dropdown_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_category_input_edit_bridal_sets").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_category_input_edit_dialog_input").performTextReplacement("Royal Bridal")
        composeRule.onNodeWithTag("photo_category_input_edit_dialog_confirm").performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals("Royal Bridal", category)
        org.junit.Assert.assertTrue(renamedEvents.contains("cat:Bridal Sets->Royal Bridal"))

        // 3) Tags: open dropdown -> toggle multiple comma tags -> edit a tag token
        composeRule.onNodeWithTag("photo_tags_input_dropdown_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_tags_input_option_festive").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_tags_input_dropdown_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_tags_input_option_bridal").performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals("festive, bridal", tags)

        composeRule.onNodeWithTag("photo_tags_input_dropdown_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_tags_input_edit_festive").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_tags_input_edit_dialog_input").performTextReplacement("diwali")
        composeRule.onNodeWithTag("photo_tags_input_edit_dialog_confirm").performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals("diwali, bridal", tags)
        org.junit.Assert.assertTrue(renamedEvents.contains("tag:festive->diwali"))
    }

    @Test
    fun billsAddDialog_rendersDropdownsForCategoryPartyAndTags() {
        val (baseState, vm) = makeStateAndVm()
        val existingBill = ShopBill(
            id = "bill_dd_1",
            title = "Surat Silk Invoice",
            partyName = "Kiran Textiles",
            category = "Sarees",
            tags = "bridal"
        )

        composeRule.setContent {
            ShopKeepTheme {
                BillsScreen(
                    uiState = baseState.copy(bills = listOf(existingBill)),
                    viewModel = vm
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("add_bill_fab").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bill_category_input_dropdown_toggle").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bill_party_input_dropdown_toggle").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bill_tags_input_dropdown_toggle").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("bill_party_input_dropdown_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bill_party_input_add_new").assertExists()
        composeRule.onNodeWithTag("bill_party_input_option_kiran_textiles").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun checklistPhotoNoteCard_footerDisplaysAllMetadataFields() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)

        composeRule.setContent {
            ShopKeepTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    com.example.ui.checklist.ChecklistPhotoNoteCard(
                        itemId = "photo_footer_1",
                        title = "Organza Suit",
                        quantity = "6 sets",
                        notes = "Front mannequin display",
                        isSelected = false,
                        imageBase64 = encoded,
                        onToggleSelect = {},
                        onPreviewPhoto = {},
                        onEdit = {},
                        onDelete = {},
                        partyName = "Surat Mills",
                        price = "1500",
                        purchase = "1000",
                        category = "Suits",
                        tags = "partywear, organza",
                        piecesLeft = "4 sets",
                        piecesLeftDate = "02 Dec 2026"
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("photo_note_footer_photo_footer_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Organza Suit").assertIsDisplayed()
        composeRule.onNodeWithText("Suits").assertIsDisplayed()
        composeRule.onNodeWithText("Party: Surat Mills").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Price: 1500 • Qty: 6 sets • Pur: 1000 • Profit: 50% • Left: 4 sets (02 Dec 2026)"
        ).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("#partywear, organza").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Front mannequin display").performScrollTo().assertIsDisplayed()

        // Collapse footer -> hides metadata details while keeping title header
        composeRule.onNodeWithTag("photo_note_footer_photo_footer_1_toggle", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Organza Suit").assertIsDisplayed()
        composeRule.onNodeWithText("#partywear, organza").assertDoesNotExist()
        composeRule.onNodeWithText("Front mannequin display").assertDoesNotExist()

        // Expand footer -> restores metadata details
        composeRule.onNodeWithTag("photo_note_footer_photo_footer_1_toggle", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("#partywear, organza").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Front mannequin display").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun billsScreen_footersDisplayAllMetadataFieldsOnBillArticleAndZoomDialog() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)
        val (baseState, vm) = makeStateAndVm()

        val bill = ShopBill(
            id = "bill_footer_1",
            title = "Festive Stock Invoice",
            partyName = "Jaipur Looms",
            category = "Sarees",
            billNumber = "INV-402",
            billDate = "01 Dec 2026",
            totalAmount = "18500",
            tags = "festive, silk",
            notes = "Check border finish",
            billImageBase64 = encoded
        )
        val article = BillArticlePhoto(
            id = "art_footer_1",
            billId = bill.id,
            title = "Banarasi Silk Saree",
            partyName = "Jaipur Looms",
            price = "1500",
            quantity = "8 pcs",
            purchase = "1000",
            category = "Sarees",
            tags = "bridal",
            notes = "Top shelf rack 3",
            piecesLeft = "5 pcs",
            piecesLeftDate = "02 Dec 2026",
            imageBase64 = encoded,
            sortOrder = 1
        )

        composeRule.setContent {
            ShopKeepTheme {
                BillsScreen(
                    uiState = baseState.copy(
                        bills = listOf(bill),
                        billArticlesByBillId = mapOf(bill.id to listOf(article))
                    ),
                    viewModel = vm
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bill_photo_footer_bill_footer_1", useUnmergedTree = true).performScrollTo().assertExists()
        composeRule.onNodeWithText("#festive, silk", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Check border finish", useUnmergedTree = true).assertExists()

        // Collapse and expand bill photo footer
        composeRule.onNodeWithTag("bill_photo_footer_bill_footer_1_toggle", useUnmergedTree = true).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("#festive, silk", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("Check border finish", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("bill_photo_footer_bill_footer_1_toggle", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("#festive, silk", useUnmergedTree = true).assertExists()

        composeRule.onNodeWithTag("bill_article_footer_art_footer_1", useUnmergedTree = true).performScrollTo().assertExists()
        composeRule.onNodeWithText("Sarees • Party: Jaipur Looms", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("#bridal", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Top shelf rack 3", useUnmergedTree = true).assertExists()

        // Collapse and expand article thumbnail footer without opening article dialog
        composeRule.onNodeWithTag("bill_article_footer_art_footer_1_toggle", useUnmergedTree = true).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("#bridal", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("bill_article_footer_art_footer_1_toggle", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("#bridal", useUnmergedTree = true).assertExists()

        // Clicking bill photo opens zoom view with collapsible bottom metadata footer
        composeRule.onNodeWithTag("bill_photo_thumb_bill_footer_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("zoom_photo_footer").assertIsDisplayed()
        composeRule.onNode(
            androidx.compose.ui.test.hasAnyAncestor(hasTestTag("zoom_photo_footer")) and
                androidx.compose.ui.test.hasText("Party: Jaipur Looms"),
            useUnmergedTree = true
        ).assertExists()
        composeRule.onNode(
            androidx.compose.ui.test.hasAnyAncestor(hasTestTag("zoom_photo_footer")) and
                androidx.compose.ui.test.hasText("Amount: 18500"),
            useUnmergedTree = true
        ).assertExists()

        // Collapse and expand zoom dialog footer
        composeRule.onNodeWithTag("zoom_photo_footer_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            androidx.compose.ui.test.hasAnyAncestor(hasTestTag("zoom_photo_footer")) and
                androidx.compose.ui.test.hasText("Party: Jaipur Looms"),
            useUnmergedTree = true
        ).assertDoesNotExist()
        composeRule.onNodeWithTag("zoom_photo_footer_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            androidx.compose.ui.test.hasAnyAncestor(hasTestTag("zoom_photo_footer")) and
                androidx.compose.ui.test.hasText("Party: Jaipur Looms"),
            useUnmergedTree = true
        ).assertExists()
    }

    @Test
    fun htmlExport_rendersCompleteImageFooterDetails() {
        val tinyBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        val encoded = com.example.ui.components.ImageUtils.encodeToBase64(tinyBitmap)

        val html = com.example.ui.components.ShareUtils.buildChecklistHtml(
            title = "Catalog Export",
            sections = listOf(
                "Sarees" to listOf(
                    com.example.ui.components.HtmlChecklistItem(
                        title = "Banarasi Silk",
                        quantity = "4 pcs",
                        notes = "Keep boxed",
                        imageBase64 = encoded,
                        partyName = "Kashi Looms",
                        price = "1500",
                        purchase = "1000",
                        category = "Sarees",
                        tags = "wedding",
                        piecesLeft = "2 pcs",
                        piecesLeftDate = "02 Dec 2026"
                    )
                )
            )
        )
        org.junit.Assert.assertTrue(html.contains("photo-badge-cat"))
        org.junit.Assert.assertTrue(html.contains("Party: Kashi Looms"))
        org.junit.Assert.assertTrue(html.contains("Profit: 50%"))
        org.junit.Assert.assertTrue(html.contains("Left: 2 pcs (02 Dec 2026)"))
        org.junit.Assert.assertTrue(html.contains("#wedding"))
        org.junit.Assert.assertTrue(html.contains("Keep boxed"))
        org.junit.Assert.assertTrue(html.contains("photo-footer-toggle"))
        org.junit.Assert.assertTrue(html.contains("photo-footer-body"))
    }
}
