package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.ChecklistItem
import com.example.data.model.HouseholdTask
import com.example.data.model.SharedChecklistItem
import com.google.common.truth.Truth.assertThat
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import kotlin.test.assertFailsWith

class TaskRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun upsertTask_authenticatedOwner_createsAndObservesTask() = runBlocking<Unit> {
        signInTestUser(ALICE_EMAIL)
        val repo = TaskRepository(firestore, auth)

        val taskId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.upsertTask(
                HouseholdTask(
                    title = "Restock Milk Crates",
                    category = "Restock",
                    dueDateMillis = null,
                    reminderTimeMillis = null
                )
            ).getOrThrow()
        }
        assertThat(taskId).isNotEmpty()

        val observed = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeTasks().first { list -> list.any { it.id == taskId } }
        }
        val saved = observed.first { it.id == taskId }
        assertThat(saved.title).isEqualTo("Restock Milk Crates")
        assertThat(saved.dueDateMillis).isNull()
        assertThat(saved.reminderTimeMillis).isNull()

        val reminderAt = System.currentTimeMillis() + 600_000L
        withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.upsertTask(saved.copy(isCompleted = true, reminderTimeMillis = reminderAt)).getOrThrow()
        }
        val updated = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeTasks().first { list -> list.any { it.id == taskId && it.isCompleted } }
        }
        assertThat(updated.first { it.id == taskId }.reminderTimeMillis).isEqualTo(reminderAt)
    }

    @Test
    fun renameChecklistCategory_updatesItemsAndCategories() = runBlocking<Unit> {
        signInTestUser(ALICE_EMAIL)
        val repo = TaskRepository(firestore, auth)

        val itemId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.upsertChecklistItem(
                ChecklistItem(title = "Sparkling Water", quantity = "24", category = "Beverages")
            ).getOrThrow()
        }

        withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.renameChecklistCategory("Beverages", "Cold Drinks", isDefaultCategory = true).getOrThrow()
        }

        val updatedItems = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeChecklistItems().first { list ->
                list.any { it.id == itemId && it.category == "Cold Drinks" }
            }
        }
        assertThat(updatedItems.first { it.id == itemId }.category).isEqualTo("Cold Drinks")
    }

    @Test
    fun sharedChecklist_collaboratorCanJoinAddItemAndRenameCategory() = runBlocking<Unit> {
        signInTestUser(ALICE_EMAIL)
        val aliceRepo = TaskRepository(firestore, auth)
        val shareCode = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.createSharedChecklist("Shop Opening List").getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        val bobRepo = TaskRepository(firestore, auth)
        val joined = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.joinSharedChecklist("https://gen-lang-client-0080616262.web.app/?checklist=$shareCode").getOrThrow()
        }
        assertThat(joined.shareCode).isEqualTo(shareCode)

        val itemId = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.upsertSharedItem(
                shareCode,
                SharedChecklistItem(title = "Receipt Paper Rolls", quantity = "5 boxes", category = "Supplies")
            ).getOrThrow()
        }
        assertThat(itemId).isNotEmpty()

        withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.renameSharedCategory(shareCode, "Supplies", "POS Supplies").getOrThrow()
        }

        val items = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeSharedChecklistItems(shareCode).first { list ->
                list.any { it.id == itemId && it.category == "POS Supplies" }
            }
        }
        assertThat(items).hasSize(1)
    }

    @Test
    fun getTaskById_crossUserAccess_failsWithPermissionDenied() = runBlocking<Unit> {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = TaskRepository(firestore, auth)
        val taskId = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.upsertTask(HouseholdTask(title = "Alice Cash Count")).getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        val bobErr = assertFailsWith<Exception> {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("users").document(aliceUid)
                    .collection("tasks").document(taskId)
                    .get()
                    .let { com.google.android.gms.tasks.Tasks.await(it) }
            }
        }
        val fsErr = checkNotNull(bobErr.unwrapFirestoreException()) { "Expected FirebaseFirestoreException, got $bobErr" }
        assertThat(fsErr.code).isEqualTo(FirebaseFirestoreException.Code.PERMISSION_DENIED)
    }

    @Test
    fun observeTasks_unauthenticatedUser_fails() = runBlocking<Unit> {
        auth.signOut()
        val repo = TaskRepository(firestore, auth)
        assertFailsWith<Exception> {
            withTimeout(FLOW_TIMEOUT_MS) {
                repo.observeTasks().first()
            }
        }
    }

    @Test
    fun addProduct_withLongTitleOrCategory_succeedsWithoutPermissionDenied() = runBlocking<Unit> {
        signInTestUser(ALICE_EMAIL)
        val repo = TaskRepository(firestore, auth)
        val longTitle = "P".repeat(260)
        val longCategory = "C".repeat(140)

        val itemId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.upsertChecklistItem(
                ChecklistItem(title = longTitle, category = longCategory)
            ).getOrThrow()
        }
        assertThat(itemId).isNotEmpty()

        val boardCode = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.createSharedChecklist("B".repeat(160)).getOrThrow()
        }
        val sharedItemId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.upsertSharedItem(
                boardCode,
                SharedChecklistItem(title = longTitle, category = longCategory)
            ).getOrThrow()
        }
        assertThat(sharedItemId).isNotEmpty()
    }

    @Test
    fun upsertSharedItem_publicBoard_collaboratorWithoutPriorJoin_succeeds() = runBlocking<Unit> {
        signInTestUser(ALICE_EMAIL)
        val aliceRepo = TaskRepository(firestore, auth)
        val shareCode = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.createSharedChecklist("Public Stock Board", isPublicEditable = true).getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        val bobRepo = TaskRepository(firestore, auth)
        val itemId = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.upsertSharedItem(
                shareCode,
                SharedChecklistItem(title = "Phone Added Suit", category = "Suits")
            ).getOrThrow()
        }
        assertThat(itemId).isNotEmpty()
    }

    @Test
    fun reorderPersonalAndSharedChecklistItems_persistsOrderIndexInFirestore() = runBlocking<Unit> {
        signInTestUser(ALICE_EMAIL)
        val repo = TaskRepository(firestore, auth)

        val p1 = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.upsertChecklistItem(ChecklistItem(title = "First Photo", category = "Beverages")).getOrThrow()
        }
        val p2 = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.upsertChecklistItem(ChecklistItem(title = "Second Photo", category = "Beverages")).getOrThrow()
        }
        withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.reorderPersonalChecklistItems(listOf(p2, p1)).getOrThrow()
        }
        val personalObserved = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeChecklistItems().first { list ->
                list.any { it.id == p2 && it.orderIndex == 1 } &&
                    list.any { it.id == p1 && it.orderIndex == 2 }
            }
        }
        assertThat(personalObserved.first { it.id == p2 }.orderIndex).isEqualTo(1)
        assertThat(personalObserved.first { it.id == p1 }.orderIndex).isEqualTo(2)

        val shareCode = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.createSharedChecklist("Ordered Board", isPublicEditable = true).getOrThrow()
        }
        val s1 = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.upsertSharedItem(shareCode, SharedChecklistItem(title = "Shared A", category = "Suits")).getOrThrow()
        }
        val s2 = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.upsertSharedItem(shareCode, SharedChecklistItem(title = "Shared B", category = "Suits")).getOrThrow()
        }
        withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.reorderSharedChecklistItems(shareCode, listOf(s2, s1)).getOrThrow()
        }
        val sharedObserved = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeSharedChecklistItems(shareCode).first { list ->
                list.any { it.id == s2 && it.orderIndex == 1 } &&
                    list.any { it.id == s1 && it.orderIndex == 2 }
            }
        }
        assertThat(sharedObserved.first { it.id == s2 }.orderIndex).isEqualTo(1)
        assertThat(sharedObserved.first { it.id == s1 }.orderIndex).isEqualTo(2)
    }

    @Test
    fun firestoreError_distinguishesSignedOutFromSignedInPermissionDenied() = runBlocking<Unit> {
        auth.signOut()
        val unauthErr = FirestoreError.fromThrowable(
            FirebaseFirestoreException("Denied", FirebaseFirestoreException.Code.PERMISSION_DENIED)
        )
        assertThat(unauthErr).isInstanceOf(FirestoreError.Unauthenticated::class.java)

        signInTestUser(ALICE_EMAIL)
        val permErr = FirestoreError.fromThrowable(
            FirebaseFirestoreException("Denied", FirebaseFirestoreException.Code.PERMISSION_DENIED)
        )
        assertThat(permErr).isInstanceOf(FirestoreError.PermissionDenied::class.java)
        assertThat(permErr.message).contains(ALICE_EMAIL)
    }

    @Test
    fun multiPhotoEntries_persistCoverAndExtrasAsSingleDocumentInFirestore() = runBlocking<Unit> {
        signInTestUser(ALICE_EMAIL)
        val repo = TaskRepository(firestore, auth)

        val checklistId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.upsertChecklistItem(
                ChecklistItem(
                    title = "Silk Kurta Set",
                    category = "Suits",
                    imageBase64 = "cover_stock",
                    extraImagesBase64 = listOf("extra_stock_1", "extra_stock_2")
                )
            ).getOrThrow()
        }
        val personalItems = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeChecklistItems().first { list -> list.any { it.id == checklistId } }
        }
        assertThat(personalItems.count { it.title == "Silk Kurta Set" }).isEqualTo(1)
        val savedStock = personalItems.first { it.id == checklistId }
        assertThat(savedStock.allImagesBase64()).containsExactly("cover_stock", "extra_stock_1", "extra_stock_2").inOrder()

        val photoId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.upsertPhoto(
                com.example.data.model.AreaPhoto(
                    title = "Corner Shelf",
                    category = "Display Shelves",
                    imageBase64 = "cover_shop",
                    extraImagesBase64 = listOf("extra_shop_1")
                )
            ).getOrThrow()
        }
        val savedPhotos = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observePhotos().first { list -> list.any { it.id == photoId } }
        }
        assertThat(savedPhotos.count { it.title == "Corner Shelf" }).isEqualTo(1)
        assertThat(savedPhotos.first { it.id == photoId }.allImagesBase64())
            .containsExactly("cover_shop", "extra_shop_1")
            .inOrder()

        val shareCode = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.createSharedChecklist("Multi Photo Board", isPublicEditable = true).getOrThrow()
        }
        val sharedId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.upsertSharedItem(
                shareCode,
                SharedChecklistItem(
                    title = "Board Lehenga",
                    category = "Lehengas",
                    imageBase64 = "cover_shared",
                    extraImagesBase64 = listOf("extra_shared_1", "extra_shared_2")
                )
            ).getOrThrow()
        }
        val sharedItems = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeSharedChecklistItems(shareCode).first { list -> list.any { it.id == sharedId } }
        }
        assertThat(sharedItems.count { it.title == "Board Lehenga" }).isEqualTo(1)
        assertThat(sharedItems.first { it.id == sharedId }.allImagesBase64())
            .containsExactly("cover_shared", "extra_shared_1", "extra_shared_2")
            .inOrder()
    }

    @Test
    fun publishPersonalChecklistToPublicBoard_preservesOrderedCategories() = runBlocking<Unit> {
        signInTestUser(ALICE_EMAIL)
        val repo = TaskRepository(firestore, auth)

        val items = listOf(
            ChecklistItem(id = "i1", title = "Soda", category = "Beverages"),
            ChecklistItem(id = "i2", title = "Suit", category = "Suits"),
            ChecklistItem(id = "i3", title = "Kurti", category = "Kurtis")
        )
        val ordered = listOf("Suits", "Kurtis", "Beverages")
        val code = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.publishPersonalChecklistToPublicBoard(
                items = items,
                title = "Album Sorted Board",
                orderedCategories = ordered
            ).getOrThrow()
        }

        val board = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeSharedChecklist(code).first { it != null && it.categories.isNotEmpty() }
        }!!
        assertThat(board.categories.take(3)).containsExactly("Suits", "Kurtis", "Beverages").inOrder()
    }

    @Test
    fun publishPersonalChecklistToPublicBoard_secondOwner_succeedsWhenPublicDefaultOwnedByAnotherUser() = runBlocking<Unit> {
        signInTestUser(ALICE_EMAIL)
        val aliceRepo = TaskRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.publishPersonalChecklistToPublicBoard(
                items = listOf(ChecklistItem(id = "a1", title = "Tea", category = "Beverages")),
                title = "Alice Public Board"
            ).getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        val bobRepo = TaskRepository(firestore, auth)
        val bobCode = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.publishPersonalChecklistToPublicBoard(
                items = listOf(ChecklistItem(id = "b1", title = "Suit", category = "Suits")),
                title = "Bob Public Board"
            ).getOrThrow()
        }
        assertThat(bobCode).isNotEmpty()

        val bobBoard = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeSharedChecklist(bobCode).first { it != null }
        }
        assertThat(bobBoard?.title).isEqualTo("Bob Public Board")
    }

    @Test
    fun joinSharedChecklist_viewOnlyBoard_succeedsReadOnlyWithoutPermissionDenied() = runBlocking<Unit> {
        signInTestUser(ALICE_EMAIL)
        val aliceRepo = TaskRepository(firestore, auth)
        val shareCode = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.createSharedChecklist("View Only Stock", isPublicEditable = false).getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        val bobRepo = TaskRepository(firestore, auth)
        val joined = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.joinSharedChecklist("https://nandwanifamily242l-hash.github.io/SHOPKEEP/?checklist=$shareCode").getOrThrow()
        }
        assertThat(joined.shareCode).isEqualTo(shareCode)
        assertThat(joined.isPublicEditable).isFalse()
    }

    @Test
    fun extractShareCode_parsesEncodedAndCaseInsensitiveChecklistLinks() {
        val repo = TaskRepository(firestore, auth)
        assertThat(repo.extractShareCode("https://nandwanifamily242l-hash.github.io/SHOPKEEP/?CHECKLIST=shop-12ab%2F")).isEqualTo("SHOP-12AB")
        assertThat(repo.extractShareCode("https://nandwanifamily242l-hash.github.io/SHOPKEEP/?board=shop-99xy&v=2")).isEqualTo("SHOP-99XY")
        assertThat(repo.extractShareCode("https://nandwanifamily242l-hash.github.io/SHOPKEEP/")).isEqualTo(TaskRepository.PUBLIC_DEFAULT_BOARD_ID)
    }

    private companion object {
        const val ALICE_EMAIL = "alice_owner@shopkeep.test"
        const val BOB_EMAIL = "bob_staff@shopkeep.test"
        const val DEFAULT_TIMEOUT_MS = 5000L
        const val FLOW_TIMEOUT_MS = 3000L
    }
}
