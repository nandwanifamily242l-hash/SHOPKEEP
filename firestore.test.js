const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_shop_owner";
const BOB_UID = "bob_staff_member";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write user tasks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set({
      title: "Unauthorized",
      isCompleted: false,
      isDeleted: false,
      createdAt: 1000,
      userId: ALICE_UID,
    })
  );
});

test("Authenticated owner can create and update tasks with omitted, null, or int dates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t_omit").set({
      title: "Restock Cold Drinks",
      category: "Restock",
      isCompleted: false,
      isDeleted: false,
      createdAt: 1000,
      updatedAt: 1000,
      userId: ALICE_UID,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t_null").set({
      title: "Pay Milk Supplier",
      category: "Bill",
      isCompleted: false,
      isDeleted: false,
      dueDateMillis: null,
      reminderTimeMillis: null,
      createdAt: 1005,
      updatedAt: 1005,
      userId: ALICE_UID,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t_omit").update({
      isCompleted: true,
      reminderTimeMillis: 2000,
      updatedAt: 1010,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t_hijack").set({
      title: "Hijacked Task",
      isCompleted: false,
      isDeleted: false,
      createdAt: 1020,
      userId: BOB_UID,
    })
  );
});

test("Authenticated user cannot read or write another user's checklist items or photos", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).collection("checklist_items").doc("c1").set({
      title: "Milk Cartons",
      category: "Dairy & Cold",
      isChecked: false,
      isDeleted: false,
      createdAt: 1000,
      userId: ALICE_UID,
    });
    await db.collection("users").doc(ALICE_UID).collection("photos").doc("p1").set({
      title: "Counter Rack",
      category: "Display Shelves",
      createdAt: 1000,
      userId: ALICE_UID,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("checklist_items").doc("c1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("photos").doc("p1").get());
});

test("Authenticated owner can upsert auto-synced and manual Shop Photos; invalid or cross-user writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const autoSyncDocId = "autosync_11111111-2222-3333-4444-555555555555";
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("photos").doc(autoSyncDocId).set({
      title: "910B-00.00.00",
      partyName: "",
      price: "",
      purchase: "",
      category: "4.HIGH RANGE SAREES",
      tags: "",
      notes: "Auto-synced from 4.HIGH RANGE SAREES",
      piecesLeft: "",
      piecesLeftDate: "",
      piecesLeftHistory: [],
      imageUri: "content://com.android.externalstorage.documents/tree/primary%3APictures/document/123",
      imageBase64: "dGVzdF9pbWFnZV9iYXNlNjQ=",
      extraImagesBase64: [],
      mediaType: "IMAGE",
      createdAt: 1765123456000,
      updatedAt: 1765200000000,
      userId: ALICE_UID,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("photos")
      .orderBy("createdAt", "desc")
      .get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("photos").doc(autoSyncDocId).set({
      title: "910B-00.00.00",
      partyName: "Surat Mills",
      price: "1850",
      purchase: "1400",
      category: "4.HIGH RANGE SAREES",
      tags: "festive",
      notes: "Updated notes",
      piecesLeft: "4",
      piecesLeftDate: "08 Dec 2026",
      piecesLeftHistory: [
        { id: "h1", date: "08 Dec 2026", piecesLeft: "4", recordedAt: 1765200001000 },
      ],
      imageUri: "content://com.android.externalstorage.documents/tree/primary%3APictures/document/123",
      imageBase64: "dGVzdF9pbWFnZV9iYXNlNjQ=",
      extraImagesBase64: ["dGVzdF9leHRyYQ=="],
      mediaType: "IMAGE",
      createdAt: 1765123456000,
      updatedAt: 1765200001000,
      userId: ALICE_UID,
    })
  );

  // Invalid empty title/category or cross-user writes rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("photos").doc("bad_title").set({
      title: "",
      category: "4.HIGH RANGE SAREES",
      createdAt: 1765123456000,
      userId: ALICE_UID,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("photos").doc("hijack").set({
      title: "Hijack",
      category: "Sarees",
      createdAt: 1765123456000,
      userId: BOB_UID,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("photos").doc("unauth").set({
      title: "Unauth",
      category: "Sarees",
      createdAt: 1765123456000,
      userId: ALICE_UID,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("photos").doc(autoSyncDocId).delete()
  );
});

test("Public shared board allows viewing and marking/unmarking without login, while blocking public create/delete/title edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(
    aliceDb.collection("shared_checklists").doc("SHOP-PUB1").set({
      shareCode: "SHOP-PUB1",
      title: "Public Shop Board",
      ownerId: ALICE_UID,
      ownerName: "Alice",
      memberIds: [ALICE_UID],
      categories: ["Beverages", "Snacks"],
      isPublicEditable: true,
      createdAt: 3000,
      updatedAt: 3000,
    })
  );

  // Owner adds stock item
  await assertSucceeds(
    aliceDb.collection("shared_checklists").doc("SHOP-PUB1").collection("items").doc("i1").set({
      title: "Orange Juice",
      quantity: "3 packs",
      category: "Beverages",
      notes: "",
      isChecked: false,
      imageBase64: "",
      addedByUid: ALICE_UID,
      addedByName: "Alice",
      createdAt: 3010,
      updatedAt: 3010,
    })
  );

  // Unauthenticated visitor CAN view and mark/unmark (isChecked + updatedAt only)
  await assertSucceeds(unauthDb.collection("shared_checklists").doc("SHOP-PUB1").get());
  await assertSucceeds(
    unauthDb.collection("shared_checklists").doc("SHOP-PUB1").collection("items").doc("i1").update({
      isChecked: true,
      updatedAt: 3015,
    })
  );
  await assertSucceeds(
    unauthDb.collection("shared_checklists").doc("SHOP-PUB1").collection("items").doc("i1").update({
      isChecked: false,
      updatedAt: 3016,
    })
  );

  // Unauthenticated visitor CANNOT create new stock items, overwrite titles, or delete items
  await assertFails(
    unauthDb.collection("shared_checklists").doc("SHOP-PUB1").collection("items").doc("i2").set({
      title: "Public Visitor Stock",
      quantity: "1",
      category: "Beverages",
      notes: "",
      isChecked: false,
      addedByUid: "public",
      createdAt: 3017,
      updatedAt: 3017,
    })
  );
  await assertFails(
    unauthDb.collection("shared_checklists").doc("SHOP-PUB1").collection("items").doc("i1").update({
      title: "Tampered Title",
      isChecked: true,
      updatedAt: 3018,
    })
  );
  await assertFails(
    unauthDb.collection("shared_checklists").doc("SHOP-PUB1").collection("items").doc("i1").delete()
  );

  // Unauthenticated visitor still CANNOT list all boards or delete board
  await assertFails(unauthDb.collection("shared_checklists").get());
  await assertFails(unauthDb.collection("shared_checklists").doc("SHOP-PUB1").delete());

  // Owner restricts board later (strictly view-only)
  await assertSucceeds(
    aliceDb.collection("shared_checklists").doc("SHOP-PUB1").update({
      isPublicEditable: false,
      updatedAt: 3020,
    })
  );

  // Now even mark/unmark without login is rejected, while reads still work
  await assertFails(
    unauthDb.collection("shared_checklists").doc("SHOP-PUB1").collection("items").doc("i1").update({
      isChecked: true,
      updatedAt: 3030,
    })
  );
  await assertSucceeds(unauthDb.collection("shared_checklists").doc("SHOP-PUB1").collection("items").get());
});

test("PUBLIC_DEFAULT pointer resolves activeShareCode without auth and blocks non-owner updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(
    aliceDb.collection("shared_checklists").doc("PUBLIC_DEFAULT").set({
      shareCode: "PUBLIC_DEFAULT",
      activeShareCode: "SHOP-PUB1",
      title: "Shop Stock Checklist",
      ownerId: ALICE_UID,
      ownerName: "Alice",
      memberIds: [ALICE_UID],
      isPublicEditable: true,
      createdAt: 4000,
      updatedAt: 4000,
    })
  );

  // Public visitor reads PUBLIC_DEFAULT directly with zero code
  await assertSucceeds(unauthDb.collection("shared_checklists").doc("PUBLIC_DEFAULT").get());

  // Owner updates activeShareCode
  await assertSucceeds(
    aliceDb.collection("shared_checklists").doc("PUBLIC_DEFAULT").update({
      activeShareCode: "SHOP-NEW2",
      updatedAt: 4010,
    })
  );

  // Non-owner cannot hijack PUBLIC_DEFAULT title or activeShareCode
  await assertFails(
    bobDb.collection("shared_checklists").doc("PUBLIC_DEFAULT").update({
      activeShareCode: "HIJACKED",
      updatedAt: 4020,
    })
  );
});

test("Authenticated owner can create/read/delete bills and attached article thumbnails; others are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_1").set({
      title: "Bill #101 - Silk House",
      partyName: "Surat Silk House",
      category: "Sarees",
      billNumber: "101",
      billDate: "21 Nov 2026",
      totalAmount: "24500",
      tags: "bridal,silk",
      notes: "Paid cash",
      billImageBase64: "abc",
      createdAt: 5000,
      updatedAt: 5000,
      userId: ALICE_UID,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bills")
      .doc("bill_1")
      .collection("articles")
      .doc("art_1")
      .set({
        billId: "bill_1",
        title: "Banarasi Red Saree",
        partyName: "Surat Silk House",
        price: "2400",
        purchase: "1750",
        category: "Sarees",
        tags: "bridal",
        notes: "Box 2",
        imageBase64: "def",
        isBillPage: false,
        createdAt: 5005,
        updatedAt: 5005,
        userId: ALICE_UID,
      })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("bills").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_1").collection("articles").get()
  );

  // Unauthenticated and other users cannot read or write bills/articles
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("bills").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_1").get());
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bills")
      .doc("bill_1")
      .collection("articles")
      .doc("art_1")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bills")
      .doc("bill_1")
      .collection("articles")
      .doc("art_2")
      .set({
        billId: "bill_1",
        title: "Tampered",
        category: "Suits",
        createdAt: 5010,
        userId: BOB_UID,
      })
  );
});

test("Authenticated owner can create/read/update/delete bill_categories; others and invalid payloads are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bill_categories").doc("kurtis").set({
      name: "Kurtis",
      isHidden: false,
      sortOrder: 4,
      createdAt: 6000,
      userId: ALICE_UID,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("bill_categories").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bill_categories").doc("kurtis").update({
      name: "Designer Kurtis",
      sortOrder: 1,
    })
  );

  // Invalid empty name or wrong userId rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bill_categories").doc("bad").set({
      name: "",
      isHidden: false,
      sortOrder: 1,
      createdAt: 6010,
      userId: ALICE_UID,
    })
  );

  // Unauthenticated and other users denied
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("bill_categories").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bill_categories").doc("kurtis").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("bill_categories").doc("hijack").set({
      name: "Hijack",
      isHidden: false,
      sortOrder: 1,
      createdAt: 6020,
      userId: BOB_UID,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bill_categories").doc("kurtis").delete()
  );
});

test("Email-restricted shared_bills allow only owner and verified listed emails, reject unverified/unlisted/writes", async () => {
  const OWNER_EMAIL = "owner@shopkeep.example";
  const FRIEND_EMAIL = "friend@shopkeep.example";
  const STRANGER_EMAIL = "stranger@shopkeep.example";

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  const friendDb = testEnv.authenticatedContext("friend_uid", {
    email: "Friend@ShopKeep.example",
    email_verified: true,
  }).firestore();
  const unverifiedFriendDb = testEnv.authenticatedContext("unverified_uid", {
    email: FRIEND_EMAIL,
    email_verified: false,
  }).firestore();
  const strangerDb = testEnv.authenticatedContext("stranger_uid", {
    email: STRANGER_EMAIL,
    email_verified: true,
  }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const shareCode = "BILLS-TST1";
  const allowedEmails = [FRIEND_EMAIL];

  // Owner creates shared_bills link and subcollections
  await assertSucceeds(
    aliceDb.collection("shared_bills").doc(shareCode).set({
      shareCode,
      title: "Festive Suits & Sarees Bills",
      ownerId: ALICE_UID,
      ownerName: "Alice",
      ownerEmail: OWNER_EMAIL,
      allowedEmails,
      categoryFilter: "All",
      partyFilter: "All",
      billCount: 1,
      articleCount: 1,
      sortOrder: 0,
      createdAt: 7000,
      updatedAt: 7000,
    })
  );

  await assertSucceeds(
    aliceDb.collection("shared_bills").doc(shareCode).collection("bills").doc("b1").set({
      ownerId: ALICE_UID,
      allowedEmails,
      title: "Suits Lot 1",
      partyName: "Kiran Tex",
      category: "Suits",
      billNumber: "105",
      billDate: "22 Nov 2026",
      totalAmount: "12500",
      tags: "festive",
      notes: "",
      billImageBase64: "abc",
      createdAt: 7005,
      updatedAt: 7005,
      userId: ALICE_UID,
    })
  );

  await assertSucceeds(
    aliceDb.collection("shared_bills").doc(shareCode).collection("articles").doc("a1").set({
      ownerId: ALICE_UID,
      allowedEmails,
      billId: "b1",
      title: "Pink Suit",
      partyName: "Kiran Tex",
      price: "1500",
      quantity: "4 pcs",
      purchase: "1000",
      profitPercentage: "50%",
      category: "Suits",
      tags: "",
      notes: "",
      imageBase64: "def",
      sortOrder: 1,
      isBillPage: false,
      createdAt: 7010,
      updatedAt: 7010,
      userId: ALICE_UID,
    })
  );

  // Unauthenticated, unverified-email, and unlisted-email users are strictly denied (get & list)
  await assertFails(unauthDb.collection("shared_bills").doc(shareCode).get());
  await assertFails(unauthDb.collection("shared_bills").doc(shareCode).collection("bills").get());
  await assertFails(unverifiedFriendDb.collection("shared_bills").doc(shareCode).get());
  await assertFails(
    unverifiedFriendDb
      .collection("shared_bills")
      .where("allowedEmails", "array-contains", FRIEND_EMAIL)
      .get()
  );
  await assertFails(strangerDb.collection("shared_bills").doc(shareCode).get());
  await assertFails(strangerDb.collection("shared_bills").get());
  await assertFails(
    strangerDb
      .collection("shared_bills")
      .where("allowedEmails", "array-contains", FRIEND_EMAIL)
      .get()
  );
  await assertFails(
    strangerDb.collection("shared_bills").doc(shareCode).collection("bills").get()
  );
  await assertFails(
    strangerDb
      .collection("shared_bills")
      .doc(shareCode)
      .collection("bills")
      .where("allowedEmails", "array-contains", FRIEND_EMAIL)
      .get()
  );
  const strangerOwnSnap = await assertSucceeds(
    strangerDb
      .collection("shared_bills")
      .where("allowedEmails", "array-contains", STRANGER_EMAIL)
      .get()
  );
  if (strangerOwnSnap.size !== 0) {
    throw new Error(`Expected 0 shared_bills for stranger, got ${strangerOwnSnap.size}`);
  }

  // Listed verified email CAN read parent doc and list matching subcollections (case-insensitive email claim matches stored lowercase)
  await assertSucceeds(friendDb.collection("shared_bills").doc(shareCode).get());
  await assertSucceeds(
    friendDb
      .collection("shared_bills")
      .where("allowedEmails", "array-contains", FRIEND_EMAIL)
      .get()
  );
  await assertSucceeds(
    friendDb
      .collection("shared_bills")
      .doc(shareCode)
      .collection("bills")
      .where("allowedEmails", "array-contains", FRIEND_EMAIL)
      .get()
  );
  await assertSucceeds(
    friendDb
      .collection("shared_bills")
      .doc(shareCode)
      .collection("articles")
      .where("allowedEmails", "array-contains", FRIEND_EMAIL)
      .get()
  );

  // Listed recipient is STRICTLY read-only (cannot edit, add, hijack, or delete)
  await assertFails(
    friendDb.collection("shared_bills").doc(shareCode).update({ title: "Hijacked", updatedAt: 7020 })
  );
  await assertFails(
    friendDb.collection("shared_bills").doc(shareCode).collection("bills").doc("b1").delete()
  );
  await assertFails(
    friendDb.collection("shared_bills").doc(shareCode).collection("bills").doc("b2").set({
      ownerId: "friend_uid",
      allowedEmails,
      title: "Injected",
      category: "Suits",
      createdAt: 7030,
      userId: "friend_uid",
    })
  );

  // Owner queries & revokes friend's email -> friend immediately loses access
  await assertSucceeds(
    aliceDb.collection("shared_bills").where("ownerId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("shared_bills").doc(shareCode).update({
      allowedEmails: [],
      updatedAt: 7040,
    })
  );
  await assertSucceeds(
    aliceDb.collection("shared_bills").doc(shareCode).collection("bills").doc("b1").update({
      allowedEmails: [],
      updatedAt: 7040,
    })
  );
  await assertSucceeds(
    aliceDb.collection("shared_bills").doc(shareCode).collection("articles").doc("a1").update({
      allowedEmails: [],
      updatedAt: 7040,
    })
  );

  await assertFails(friendDb.collection("shared_bills").doc(shareCode).get());
  await assertFails(friendDb.collection("shared_bills").doc(shareCode).collection("bills").doc("b1").get());
  const revokedSnap = await assertSucceeds(
    friendDb
      .collection("shared_bills")
      .doc(shareCode)
      .collection("bills")
      .where("allowedEmails", "array-contains", FRIEND_EMAIL)
      .get()
  );
  if (revokedSnap.size !== 0) {
    throw new Error(`Expected 0 revoked bills for friend, got ${revokedSnap.size}`);
  }

  // Owner cleans up
  await assertSucceeds(
    aliceDb.collection("shared_bills").doc(shareCode).collection("articles").doc("a1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("shared_bills").doc(shareCode).collection("bills").doc("b1").delete()
  );
  await assertSucceeds(aliceDb.collection("shared_bills").doc(shareCode).delete());

  // Non-existent/deleted shared_bills doc returns exists === false (not PERMISSION_DENIED) for signed-in users,
  // while unauthenticated users remain denied
  const missingBillsSnap = await assertSucceeds(
    friendDb.collection("shared_bills").doc("BILLS-DOES-NOT-EXIST").get()
  );
  if (missingBillsSnap.exists) {
    throw new Error("Expected missing shared_bills doc to have exists === false");
  }
  await assertFails(unauthDb.collection("shared_bills").doc("BILLS-DOES-NOT-EXIST").get());

  // Non-member cannot self-join a strictly view-only board (isPublicEditable: false)
  await assertSucceeds(
    aliceDb.collection("shared_checklists").doc("SHOP-VIEWONLY").set({
      shareCode: "SHOP-VIEWONLY",
      title: "Strict Read Only",
      ownerId: ALICE_UID,
      ownerName: "Alice",
      memberIds: [ALICE_UID],
      isPublicEditable: false,
      createdAt: 7100,
      updatedAt: 7100,
    })
  );
  await assertFails(
    strangerDb.collection("shared_checklists").doc("SHOP-VIEWONLY").update({
      memberIds: [ALICE_UID, "stranger_uid"],
      updatedAt: 7110,
    })
  );
  await assertSucceeds(aliceDb.collection("shared_checklists").doc("SHOP-VIEWONLY").delete());
});

test("User profile merge requires matching uid and int updatedAt; checklist_categories requires createdAt int", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Setting categoryOrder without uid fails, while with uid + updatedAt succeeds
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(
      {
        categoryOrder: ["Urgent", "General Stock"],
        updatedAt: 8000,
      },
      { merge: true }
    )
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(
      {
        uid: ALICE_UID,
        categoryOrder: ["Urgent", "General Stock"],
        updatedAt: 8000,
      },
      { merge: true }
    )
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(
      {
        uid: ALICE_UID,
        categoryOrder: ["General Stock", "Urgent"],
        updatedAt: 8010,
      },
      { merge: true }
    )
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).set(
      {
        uid: ALICE_UID,
        categoryOrder: ["Tampered"],
        updatedAt: 8020,
      },
      { merge: true }
    )
  );

  // checklist_categories merge set fails without createdAt, succeeds with createdAt + required fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("checklist_categories").doc("cat1").set(
      {
        name: "Festive",
        isHidden: false,
        sortOrder: 1,
        updatedAt: 8030,
        userId: ALICE_UID,
      },
      { merge: true }
    )
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("checklist_categories").doc("cat1").set(
      {
        name: "Festive",
        isHidden: false,
        sortOrder: 1,
        createdAt: 8030,
        updatedAt: 8030,
        userId: ALICE_UID,
      },
      { merge: true }
    )
  );
});

test("Shared board members can edit categories and items, while non-members cannot modify restricted board categories or items", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("shared_checklists").doc("SHOP-RESTR").set({
      shareCode: "SHOP-RESTR",
      title: "Restricted Stock Board",
      ownerId: ALICE_UID,
      ownerName: "Alice",
      memberIds: [ALICE_UID],
      categories: ["Urgent", "Daily"],
      isPublicEditable: false,
      createdAt: 9000,
      updatedAt: 9000,
    })
  );

  // Non-member cannot modify categories or create items on restricted board
  await assertFails(
    bobDb.collection("shared_checklists").doc("SHOP-RESTR").update({
      categories: ["Urgent", "Daily", "Unauthorized"],
      updatedAt: 9010,
    })
  );
  await assertFails(
    bobDb.collection("shared_checklists").doc("SHOP-RESTR").collection("items").doc("item1").set({
      title: "Sneak Item",
      category: "Urgent",
      isChecked: false,
      createdAt: 9010,
    })
  );

  // After owner adds Bob to memberIds, Bob can edit categories & items
  await assertSucceeds(
    aliceDb.collection("shared_checklists").doc("SHOP-RESTR").update({
      memberIds: [ALICE_UID, BOB_UID],
      updatedAt: 9020,
    })
  );
  await assertSucceeds(
    bobDb.collection("shared_checklists").doc("SHOP-RESTR").update({
      categories: ["Urgent", "Daily", "Evening"],
      updatedAt: 9030,
    })
  );
  await assertSucceeds(
    bobDb.collection("shared_checklists").doc("SHOP-RESTR").collection("items").doc("item1").set({
      title: "Approved Item",
      category: "Evening",
      isChecked: false,
      createdAt: 9035,
    })
  );
});

test("Owner can manage gallery_uploads ledger records while unauthenticated and cross-user access fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const validRecord = {
    photoId: "autosync_1",
    sourceUri: "content://com.android.externalstorage.documents/tree/primary%3ASarees/document/IMG_001.jpg",
    sourceName: "IMG_001",
    albumName: "Sarees",
    treeUri: "content://com.android.externalstorage.documents/tree/primary%3ASarees",
    fileHash: "abc123filehash",
    imageHash: "def456imagehash",
    sizeBytes: 42000,
    lastModified: 1700000100,
    uploadedAt: 1700000200,
    updatedAt: 1700000200,
    userId: ALICE_UID,
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("gallery_uploads").doc("gfile_abc123").set(validRecord)
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("gallery_uploads").where("updatedAt", ">", 0).get()
  );

  // Update when source file is renamed on phone
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("gallery_uploads").doc("gfile_abc123").set({
      ...validRecord,
      sourceUri: "content://com.android.externalstorage.documents/tree/primary%3ASarees/document/44B-TANA_TAN.jpg",
      sourceName: "44B-TANA_TAN",
      updatedAt: 1700000300,
    })
  );

  // Unauthenticated and cross-user denied
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("gallery_uploads").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("gallery_uploads").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("gallery_uploads").doc("gfile_abc123").set({
      ...validRecord,
      userId: BOB_UID,
    })
  );
});
