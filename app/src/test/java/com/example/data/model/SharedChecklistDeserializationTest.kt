package com.example.data.model

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.util.CustomClassMapper
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class SharedChecklistDeserializationTest {

    @Test
    fun customClassMapper_deserializesSharedChecklistAndItem() {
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
        val boardRef = firestore.collection("shared_checklists").document("SHOP-123456")

        val boardMap = mapOf(
            "shareCode" to "SHOP-123456",
            "activeShareCode" to "",
            "title" to "My Shop Board",
            "ownerId" to "uid1",
            "ownerName" to "Owner",
            "memberIds" to listOf("uid1"),
            "categories" to listOf("Supplies"),
            "isPublicEditable" to false,
            "createdAt" to 1000L,
            "updatedAt" to 2000L
        )
        val board = CustomClassMapper.convertToCustomClass(boardMap, SharedChecklist::class.java, boardRef)
        assertThat(board.id).isEqualTo("SHOP-123456")
        assertThat(board.shareCode).isEqualTo("SHOP-123456")
        assertThat(board.isPublicEditable).isFalse()

        val itemRef = boardRef.collection("items").document("item_1")
        val itemMap = mapOf(
            "title" to "Tea",
            "partyName" to "Assam Traders",
            "price" to "450",
            "purchase" to "320",
            "quantity" to "2 boxes",
            "category" to "Beverages",
            "tags" to "premium,ctc",
            "notes" to "Front rack",
            "isChecked" to true,
            "imageBase64" to "abc123base64",
            "addedByUid" to "uid1",
            "addedByName" to "Owner",
            "createdAt" to 1000L,
            "updatedAt" to 2000L
        )
        val item = CustomClassMapper.convertToCustomClass(itemMap, SharedChecklistItem::class.java, itemRef)
        assertThat(item.id).isEqualTo("item_1")
        assertThat(item.title).isEqualTo("Tea")
        assertThat(item.partyName).isEqualTo("Assam Traders")
        assertThat(item.price).isEqualTo("450")
        assertThat(item.purchase).isEqualTo("320")
        assertThat(item.category).isEqualTo("Beverages")
        assertThat(item.tags).isEqualTo("premium,ctc")
        assertThat(item.notes).isEqualTo("Front rack")
        assertThat(item.isChecked).isTrue()
        assertThat(item.imageBase64).isEqualTo("abc123base64")

        val legacyItem = CustomClassMapper.convertToCustomClass(
            mapOf("title" to "Legacy Cup", "category" to "Supplies", "isChecked" to false),
            SharedChecklistItem::class.java,
            boardRef.collection("items").document("legacy_1")
        )
        assertThat(legacyItem.partyName).isEmpty()
        assertThat(legacyItem.price).isEmpty()
        assertThat(legacyItem.purchase).isEmpty()
        assertThat(legacyItem.tags).isEmpty()
    }

    @Test
    fun customClassMapper_deserializesAllPersonalShopModels() {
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
        val userDoc = firestore.collection("users").document("uid1")

        val task = CustomClassMapper.convertToCustomClass(
            mapOf(
                "title" to "Pay electric bill",
                "isCompleted" to true,
                "isDeleted" to false,
                "priority" to "URGENT_IMPORTANT",
                "createdAt" to 100L
            ),
            HouseholdTask::class.java,
            userDoc.collection("tasks").document("task1")
        )
        assertThat(task.id).isEqualTo("task1")
        assertThat(task.isCompleted).isTrue()

        val checklistItem = CustomClassMapper.convertToCustomClass(
            mapOf(
                "title" to "Whole Milk",
                "partyName" to "Amul Dairy",
                "price" to "64",
                "purchase" to "58",
                "quantity" to "4 crates",
                "category" to "Dairy & Cold",
                "tags" to "daily,fresh",
                "notes" to "Morning slot",
                "isChecked" to true,
                "isDeleted" to false,
                "imageBase64" to "img987"
            ),
            ChecklistItem::class.java,
            userDoc.collection("checklist_items").document("ci1")
        )
        assertThat(checklistItem.id).isEqualTo("ci1")
        assertThat(checklistItem.partyName).isEqualTo("Amul Dairy")
        assertThat(checklistItem.price).isEqualTo("64")
        assertThat(checklistItem.purchase).isEqualTo("58")
        assertThat(checklistItem.tags).isEqualTo("daily,fresh")
        assertThat(checklistItem.isChecked).isTrue()
        assertThat(checklistItem.imageBase64).isEqualTo("img987")

        val cat = CustomClassMapper.convertToCustomClass(
            mapOf("name" to "Spices", "isHidden" to true, "sortOrder" to 2),
            ChecklistCategory::class.java,
            userDoc.collection("checklist_categories").document("cat1")
        )
        assertThat(cat.id).isEqualTo("cat1")
        assertThat(cat.isHidden).isTrue()

        val area = CustomClassMapper.convertToCustomClass(
            mapOf("name" to "Front Counter", "description" to "POS terminal"),
            HouseArea::class.java,
            userDoc.collection("areas").document("area1")
        )
        assertThat(area.id).isEqualTo("area1")
        assertThat(area.name).isEqualTo("Front Counter")

        val habit = CustomClassMapper.convertToCustomClass(
            mapOf("title" to "Lock Back Door", "streakCount" to 5, "completedDates" to listOf("2026-11-18")),
            HouseholdHabit::class.java,
            userDoc.collection("habits").document("hab1")
        )
        assertThat(habit.id).isEqualTo("hab1")
        assertThat(habit.streakCount).isEqualTo(5)

        val photo = CustomClassMapper.convertToCustomClass(
            mapOf(
                "title" to "Shelf A",
                "partyName" to "Surat Mills",
                "price" to "1250",
                "purchase" to "900",
                "category" to "Display Shelves",
                "tags" to "bridal,new",
                "notes" to "Restock needed"
            ),
            AreaPhoto::class.java,
            userDoc.collection("photos").document("ph1")
        )
        assertThat(photo.id).isEqualTo("ph1")
        assertThat(photo.title).isEqualTo("Shelf A")
        assertThat(photo.partyName).isEqualTo("Surat Mills")
        assertThat(photo.price).isEqualTo("1250")
        assertThat(photo.purchase).isEqualTo("900")
        assertThat(photo.tags).isEqualTo("bridal,new")

        val bill = CustomClassMapper.convertToCustomClass(
            mapOf(
                "title" to "Diwali Sarees Lot",
                "partyName" to "Surat Silk House",
                "category" to "Sarees",
                "billNumber" to "INV-409",
                "billDate" to "21 Nov 2026",
                "totalAmount" to "42500",
                "tags" to "silk,festive",
                "notes" to "30 pcs",
                "billImageBase64" to "billimg123",
                "userId" to "uid1"
            ),
            ShopBill::class.java,
            userDoc.collection("bills").document("bill1")
        )
        assertThat(bill.id).isEqualTo("bill1")
        assertThat(bill.category).isEqualTo("Sarees")
        assertThat(bill.billNumber).isEqualTo("INV-409")
        assertThat(bill.totalAmount).isEqualTo("42500")
        assertThat(bill.billImageBase64).isEqualTo("billimg123")

        val article = CustomClassMapper.convertToCustomClass(
            mapOf(
                "billId" to "bill1",
                "title" to "Banarasi Red",
                "partyName" to "Surat Silk House",
                "price" to "2150",
                "purchase" to "1550",
                "profitPercentage" to "38.7%",
                "category" to "Sarees",
                "tags" to "bridal",
                "notes" to "Box 1",
                "imageBase64" to "artimg456",
                "isBillPage" to false,
                "userId" to "uid1"
            ),
            BillArticlePhoto::class.java,
            userDoc.collection("bills").document("bill1").collection("articles").document("art1")
        )
        assertThat(article.id).isEqualTo("art1")
        assertThat(article.billId).isEqualTo("bill1")
        assertThat(article.price).isEqualTo("2150")
        assertThat(article.purchase).isEqualTo("1550")
        assertThat(article.profitPercentage).isEqualTo("38.7%")
        assertThat(article.isBillPage).isFalse()
        assertThat(computeProfitPercentage("1500", "1000")).isEqualTo("50%")
        assertThat(computeProfitPercentage("₹2,150", "₹1,550")).isEqualTo("38.7%")

        val billCat = CustomClassMapper.convertToCustomClass(
            mapOf("name" to "Kurtis", "isHidden" to true, "sortOrder" to 4, "userId" to "uid1"),
            BillCategory::class.java,
            userDoc.collection("bill_categories").document("kurtis")
        )
        assertThat(billCat.id).isEqualTo("kurtis")
        assertThat(billCat.name).isEqualTo("Kurtis")
        assertThat(billCat.isHidden).isTrue()
        assertThat(billCat.sortOrder).isEqualTo(4)

        val sharedLinkRef = firestore.collection("shared_bills").document("BILLS-AB12CD")
        val sharedLink = CustomClassMapper.convertToCustomClass(
            mapOf(
                "shareCode" to "BILLS-AB12CD",
                "title" to "Festive Sarees & Suits",
                "ownerId" to "uid1",
                "ownerName" to "Owner",
                "ownerEmail" to "owner@gmail.com",
                "allowedEmails" to listOf("partner@gmail.com", "accountant@yahoo.com"),
                "categoryFilter" to "Sarees",
                "partyFilter" to "All",
                "billCount" to 12,
                "articleCount" to 45,
                "sortOrder" to 1,
                "createdAt" to 1000L,
                "updatedAt" to 2000L
            ),
            SharedBillLink::class.java,
            sharedLinkRef
        )
        assertThat(sharedLink.id).isEqualTo("BILLS-AB12CD")
        assertThat(sharedLink.shareCode).isEqualTo("BILLS-AB12CD")
        assertThat(sharedLink.ownerEmail).isEqualTo("owner@gmail.com")
        assertThat(sharedLink.allowedEmails).containsExactly("partner@gmail.com", "accountant@yahoo.com").inOrder()
        assertThat(sharedLink.categoryFilter).isEqualTo("Sarees")
        assertThat(sharedLink.billCount).isEqualTo(12)
        assertThat(sharedLink.articleCount).isEqualTo(45)
    }

    @Test
    fun parseAllowedEmails_normalizesDeduplicatesValidatesAndCapsAtFifty() {
        val (valid, invalid) = parseAllowedEmails(
            rawInput = "Partner@Gmail.com, staff@company.in\nnot-an-email; PARTNER@gmail.com   bad@domain",
            existing = listOf("Accountant@Gmail.com")
        )
        assertThat(valid).containsExactly(
            "accountant@gmail.com",
            "partner@gmail.com",
            "staff@company.in"
        ).inOrder()
        assertThat(invalid).containsExactly("not-an-email", "bad@domain").inOrder()

        val sixtyEmails = (1..60).joinToString(",") { "user$it@example.com" }
        val (capped, cappedInvalid) = parseAllowedEmails(sixtyEmails)
        assertThat(cappedInvalid).isEmpty()
        assertThat(capped).hasSize(MAX_SHARED_BILL_ALLOWED_EMAILS)
        assertThat(capped.first()).isEqualTo("user1@example.com")
        assertThat(capped.last()).isEqualTo("user50@example.com")
    }

    @Test
    fun extractBillShareCode_handlesWebUrlsDeepLinksAndRawCodes() {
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
        val repo = com.example.data.repository.TaskRepository(firestore)

        assertThat(repo.extractBillShareCode("https://nandwanifamily242l-hash.github.io/SHOPKEEP/?bills=bills-k9x2p1"))
            .isEqualTo("BILLS-K9X2P1")
        assertThat(repo.extractBillShareCode("https://shopkeep.app/bills/BILLS-QWERTY"))
            .isEqualTo("BILLS-QWERTY")
        assertThat(repo.extractBillShareCode("shopkeep://bills/bills-z1a2b3"))
            .isEqualTo("BILLS-Z1A2B3")
        assertThat(repo.extractBillShareCode("  bills-998877  "))
            .isEqualTo("BILLS-998877")
    }

    @Test
    fun piecesLeftHistory_deserializesAcrossAllModelsAndSupportsChronologicalTrackingAndEdits() {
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
        val userDoc = firestore.collection("users").document("uid1")

        val historyMaps = listOf(
            mapOf("id" to "h1", "date" to "1/11/2026", "piecesLeft" to "25", "recordedAt" to 1000L),
            mapOf("id" to "h2", "date" to "05/11/2026", "piecesLeft" to "20", "recordedAt" to 2000L)
        )

        val areaPhoto = CustomClassMapper.convertToCustomClass(
            mapOf("title" to "Rack", "piecesLeft" to "20", "piecesLeftDate" to "05/11/2026", "piecesLeftHistory" to historyMaps),
            AreaPhoto::class.java,
            userDoc.collection("photos").document("p1")
        )
        assertThat(areaPhoto.piecesLeftHistory).hasSize(2)
        assertThat(areaPhoto.piecesLeftHistory[0].date).isEqualTo("1/11/2026")
        assertThat(areaPhoto.piecesLeftHistory[0].piecesLeft).isEqualTo("25")

        val stockItem = CustomClassMapper.convertToCustomClass(
            mapOf("title" to "Kurti", "piecesLeftHistory" to historyMaps),
            ChecklistItem::class.java,
            userDoc.collection("checklist_items").document("c1")
        )
        assertThat(stockItem.piecesLeftHistory).hasSize(2)

        val sharedItem = CustomClassMapper.convertToCustomClass(
            mapOf("title" to "Suit", "piecesLeftHistory" to historyMaps),
            SharedChecklistItem::class.java,
            firestore.collection("shared_checklists").document("SHOP-123").collection("items").document("s1")
        )
        assertThat(sharedItem.piecesLeftHistory).hasSize(2)

        val billArticle = CustomClassMapper.convertToCustomClass(
            mapOf("title" to "Anarkali", "piecesLeftHistory" to historyMaps),
            BillArticlePhoto::class.java,
            userDoc.collection("bills").document("b1").collection("articles").document("a1")
        )
        assertThat(billArticle.piecesLeftHistory).hasSize(2)
        assertThat(billArticle.piecesLeftHistory[1].piecesLeft).isEqualTo("20")

        // Appending on Save avoids duplicates for identical latest entry and records changes
        val step1 = finalizePiecesLeftHistory(
            existingHistory = emptyList(),
            legacyPiecesLeft = "",
            legacyPiecesLeftDate = "",
            currentPiecesLeft = "25",
            currentPiecesLeftDate = "1/11/2026"
        )
        assertThat(step1).hasSize(1)
        val step1Repeat = finalizePiecesLeftHistory(step1, "", "", "25", "1/11/2026")
        assertThat(step1Repeat).hasSize(1)

        val step2 = finalizePiecesLeftHistory(step1Repeat, "", "", "20", "05/11/2026")
        assertThat(step2).hasSize(2)
        assertThat(latestPiecesSnapshot(step2)).isEqualTo("20" to "05/11/2026")

        // Editing an entry updates date/count in place
        val edited = upsertPiecesLeftHistoryEntry(
            history = step2,
            entryId = step2[0].id,
            newDate = "01/11/2026",
            newPiecesLeft = "24"
        )
        assertThat(edited[0].date).isEqualTo("01/11/2026")
        assertThat(edited[0].piecesLeft).isEqualTo("24")
        assertThat(edited).hasSize(2)

        // Deleting newest entry rolls latest snapshot back to the previous remaining entry
        val afterDelete = deletePiecesLeftHistoryEntry(edited, edited[1].id)
        assertThat(afterDelete).hasSize(1)
        assertThat(latestPiecesSnapshot(afterDelete)).isEqualTo("24" to "01/11/2026")

        // Serialization helper produces Firestore-friendly maps
        val serialized = piecesLeftHistoryToMaps(edited)
        assertThat(serialized).hasSize(2)
        assertThat(serialized[1]["piecesLeft"]).isEqualTo("20")
    }
}
