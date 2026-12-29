import { initializeApp } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signInWithRedirect,
  getRedirectResult,
  setPersistence,
  browserLocalPersistence,
  signOut,
  onAuthStateChanged
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-auth.js";
import {
  initializeFirestore,
  persistentLocalCache,
  persistentMultipleTabManager,
  CACHE_SIZE_UNLIMITED,
  doc,
  getDoc,
  getDocFromCache,
  getDocs,
  getDocsFromCache,
  collection,
  onSnapshot,
  setDoc,
  updateDoc,
  writeBatch,
  query,
  where,
  orderBy
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-firestore.js";

const firebaseConfig = {
  apiKey: "AIzaSyCx1exH2EGd5Bw4Uveude6aaDmnMj-9wVM",
  authDomain: "gen-lang-client-0080616262.firebaseapp.com",
  projectId: "gen-lang-client-0080616262",
  storageBucket: "gen-lang-client-0080616262.firebasestorage.app",
  messagingSenderId: "713438404659",
  appId: "1:713438404659:web:shopkeep"
};

const DATABASE_ID = "ai-studio-android-homekeep-8502e84b-2339-4853-b108-eaf44e3bbe94";
const PUBLIC_DEFAULT_DOC = "PUBLIC_DEFAULT";
const KNOWN_BOARDS_STORAGE_KEY = "shopkeep_known_boards_v1";
const WEB_WM_PREFIX = "shopkeep_web_wm_v1_";
const WEB_REMOVED_PREFIX = "shopkeep_web_removed_v1_";
const BOARD_META_PREFIX = "shopkeep_web_board_meta_v1_";
const PUBLIC_DIR_STORAGE_KEY = "shopkeep_web_public_dir_v1";
const PUBLIC_DIR_CHECKED_AT_KEY = "shopkeep_web_public_dir_checked_at_v1";
const OWNED_BOARDS_PREFIX = "shopkeep_web_owned_boards_v1_";
const OWNED_BOARDS_CHECKED_PREFIX = "shopkeep_web_owned_checked_v1_";
const DIRECTORY_SYNC_TTL_MS = 10 * 60 * 1000;

const app = initializeApp(firebaseConfig);
const auth = getAuth(app);
let db;
try {
  db = initializeFirestore(
    app,
    {
      experimentalForceLongPolling: true,
      localCache: persistentLocalCache({
        tabManager: persistentMultipleTabManager(),
        cacheSizeBytes: CACHE_SIZE_UNLIMITED
      })
    },
    DATABASE_ID
  );
} catch {
  try {
    db = initializeFirestore(
      app,
      {
        experimentalForceLongPolling: true,
        localCache: persistentLocalCache({
          tabManager: persistentMultipleTabManager()
        })
      },
      DATABASE_ID
    );
  } catch {
    db = initializeFirestore(
      app,
      { experimentalForceLongPolling: true },
      DATABASE_ID
    );
  }
}
const provider = new GoogleAuthProvider();

const codeInput = document.getElementById("codeInput");
const openCodeBtn = document.getElementById("openCodeBtn");
const boardSection = document.getElementById("boardSection");
const emptyState = document.getElementById("emptyState");
const emptyTitle = document.getElementById("emptyTitle");
const emptyDesc = document.getElementById("emptyDesc");
const retryLoadBtn = document.getElementById("retryLoadBtn");
const boardTitle = document.getElementById("boardTitle");
const boardMeta = document.getElementById("boardMeta");
const liveBadge = document.getElementById("liveBadge");
const renameBoardBtn = document.getElementById("renameBoardBtn");
const refreshBoardBtn = document.getElementById("refreshBoardBtn");
const boardSwitcherCard = document.getElementById("boardSwitcherCard");
const boardSwitcherBar = document.getElementById("boardSwitcherBar");
const boardSelect = document.getElementById("boardSelect");
const boardSortSelect = document.getElementById("boardSortSelect");
const categoriesContainer = document.getElementById("categoriesContainer");
const categoryFilterBar = document.getElementById("categoryFilterBar");
const viewCategoriesBtn = document.getElementById("viewCategoriesBtn");
const viewAllGridBtn = document.getElementById("viewAllGridBtn");
const densityStandardBtn = document.getElementById("densityStandardBtn");
const densityCompactBtn = document.getElementById("densityCompactBtn");
const categorySortSelect = document.getElementById("categorySortSelect");
const sortAlbumsBtn = document.getElementById("sortAlbumsBtn");
const itemSortSelect = document.getElementById("itemSortSelect");
const reorderItemsModal = document.getElementById("reorderItemsModal");
const reorderModalTitle = document.getElementById("reorderModalTitle");
const closeReorderModalBtn = document.getElementById("closeReorderModalBtn");
const cancelReorderBtn = document.getElementById("cancelReorderBtn");
const saveReorderBtn = document.getElementById("saveReorderBtn");
const reorderItemsListEl = document.getElementById("reorderItemsList");
const reorderAlbumsModal = document.getElementById("reorderAlbumsModal");
const reorderAlbumsHint = document.getElementById("reorderAlbumsHint");
const closeReorderAlbumsBtn = document.getElementById("closeReorderAlbumsBtn");
const cancelReorderAlbumsBtn = document.getElementById("cancelReorderAlbumsBtn");
const saveReorderAlbumsBtn = document.getElementById("saveReorderAlbumsBtn");
const reorderAlbumsListEl = document.getElementById("reorderAlbumsList");
const addItemForm = document.getElementById("addItemForm");
const itemPhotoInput = document.getElementById("itemPhotoInput");
const attachPhotoBtn = document.getElementById("attachPhotoBtn");
const draftPhotoPreview = document.getElementById("draftPhotoPreview");
const draftPhotoImg = document.getElementById("draftPhotoImg");
const draftPhotoLabel = document.getElementById("draftPhotoLabel");
const clearDraftPhotoBtn = document.getElementById("clearDraftPhotoBtn");
const photoLightbox = document.getElementById("photoLightbox");
const lightboxImg = document.getElementById("lightboxImg");
const lightboxTitle = document.getElementById("lightboxTitle");
const lightboxFields = document.getElementById("lightboxFields");
const editLightboxBtn = document.getElementById("editLightboxBtn");
const toggleLightboxBtn = document.getElementById("toggleLightboxBtn");
const closeLightboxBtn = document.getElementById("closeLightboxBtn");
const editItemModal = document.getElementById("editItemModal");
const editItemForm = document.getElementById("editItemForm");
const closeEditModalBtn = document.getElementById("closeEditModalBtn");
const cancelEditItemBtn = document.getElementById("cancelEditItemBtn");
const saveEditItemBtn = document.getElementById("saveEditItemBtn");
const editPhotoPreviewImg = document.getElementById("editPhotoPreviewImg");
const editItemPhotoInput = document.getElementById("editItemPhotoInput");
const editReplacePhotoBtn = document.getElementById("editReplacePhotoBtn");
const editRemovePhotoBtn = document.getElementById("editRemovePhotoBtn");
const headerSubtitle = document.getElementById("headerSubtitle");
const switchBoardDetails = document.getElementById("switchBoardDetails");
const privateBillsAuthCard = document.getElementById("privateBillsAuthCard");
const billsAuthBadge = document.getElementById("billsAuthBadge");
const billsAuthTitle = document.getElementById("billsAuthTitle");
const billsAuthDesc = document.getElementById("billsAuthDesc");
const billsSignInBtn = document.getElementById("billsSignInBtn");
const billsRedirectSignInBtn = document.getElementById("billsRedirectSignInBtn");
const billsSwitchAccountBtn = document.getElementById("billsSwitchAccountBtn");
const billsRetryBtn = document.getElementById("billsRetryBtn");
const billsOpenAppBtn = document.getElementById("billsOpenAppBtn");
const privateBillsSection = document.getElementById("privateBillsSection");
const billsBoardTitle = document.getElementById("billsBoardTitle");
const billsBoardMeta = document.getElementById("billsBoardMeta");
const billsClubByPartyBtn = document.getElementById("billsClubByPartyBtn");
const billsRefreshBtn = document.getElementById("billsRefreshBtn");
const billsCategoryFilterBar = document.getElementById("billsCategoryFilterBar");
const billsContainer = document.getElementById("billsContainer");
const zoomOutBtn = document.getElementById("zoomOutBtn");
const zoomResetBtn = document.getElementById("zoomResetBtn");
const zoomInBtn = document.getElementById("zoomInBtn");
const signInBtn = document.getElementById("signInBtn");
const signOutBtn = document.getElementById("signOutBtn");
const accessBadge = document.getElementById("accessBadge");

let currentUser = null;
let currentBoardData = null;
let latestItemsList = [];
let boardItemsMap = new Map();
let hasItemsLoadedForBoard = false;
let isOfflineCacheMode = false;
let boardOpenSequence = 0;
let openingCodeInFlight = null;
let unsubDefault = null;
let unsubOwned = null;
let unsubBoard = null;
let unsubItems = null;
let activeCode = null;
let draftPhotos = [];
let lightboxCurrentItemId = null;
let lightboxScale = 1;
let editingItemRecord = null;
let editingDraftPhotoBase64 = "";
let editingPhotoChanged = false;
let viewMode = "categories"; // "categories" | "all-grid"
let gridDensity = "standard"; // "standard" | "compact"
let selectedCategoryFilter = "ALL";
let boardSortMode = loadBoardSortMode();
let categorySortMode = loadCategorySortMode();
let itemSortMode = loadItemSortMode();
let customAlbumOrder = [];
let reorderCategoryName = "";
let reorderDraftItems = [];
let reorderDraftAlbums = [];
let reorderAlbumsGroupedMap = new Map();
let userSelectedBoardManually = false;
let publicDirectoryBoards = [];
let ownedBoards = [];
let localKnownBoards = loadLocalBoards();

let isPrivateBillsMode = false;
let activeBillsCode = "";
let currentBillsLink = null;
let currentBillsList = [];
let currentArticlesByBillId = new Map();
let billsCategoryFilter = "All";
let billsClubByParty = true;
let lastBillsSignInError = null;

function normalizeShareCode(raw) {
  return String(raw || "")
    .trim()
    .replace(/^\/+|\/+$/g, "")
    .toUpperCase();
}

function getWebWatermark(key) {
  try {
    const raw = window.localStorage.getItem(`${WEB_WM_PREFIX}${key}`);
    const num = Number(raw);
    return Number.isFinite(num) && num > 0 ? num : 0;
  } catch {
    return 0;
  }
}

function setWebWatermark(key, value) {
  try {
    if (Number.isFinite(value) && value > 0) {
      window.localStorage.setItem(`${WEB_WM_PREFIX}${key}`, String(Math.floor(value)));
    }
  } catch {
    // Ignore storage quota / privacy mode errors
  }
}

function clearWebWatermark(key) {
  try {
    window.localStorage.removeItem(`${WEB_WM_PREFIX}${key}`);
    window.localStorage.removeItem(`${WEB_WM_PREFIX}${key}_empty`);
  } catch {
    // Ignore storage errors
  }
}

function getWebRemovedAt(code) {
  const cleanCode = normalizeShareCode(code);
  if (!cleanCode) return 0;
  try {
    const raw = window.localStorage.getItem(`${WEB_REMOVED_PREFIX}${cleanCode}`);
    const num = Number(raw);
    return Number.isFinite(num) && num > 0 ? num : 0;
  } catch {
    return 0;
  }
}

function setWebRemovedAt(code, value) {
  const cleanCode = normalizeShareCode(code);
  if (!cleanCode) return;
  try {
    if (Number.isFinite(value) && value > 0) {
      window.localStorage.setItem(`${WEB_REMOVED_PREFIX}${cleanCode}`, String(Math.floor(value)));
    }
  } catch {
    // Ignore storage errors
  }
}

function nextMonotonicTimestamp(code, item = null) {
  const cleanCode = normalizeShareCode(code);
  const wm = cleanCode ? getWebWatermark(`items_${cleanCode}`) : 0;
  const itemTs = item ? itemWatermarkTs(item) : 0;
  const next = Math.max(Date.now(), wm + 1, itemTs + 1);
  if (cleanCode) {
    setWebWatermark(`items_${cleanCode}`, next);
  }
  return next;
}

function isWebKnownEmpty(key) {
  try {
    return window.localStorage.getItem(`${WEB_WM_PREFIX}${key}_empty`) === "1";
  } catch {
    return false;
  }
}

function setWebKnownEmpty(key, empty) {
  try {
    window.localStorage.setItem(`${WEB_WM_PREFIX}${key}_empty`, empty ? "1" : "0");
  } catch {
    // Ignore storage errors
  }
}

function isQuotaOrOfflineError(err) {
  const code = String(err?.code || "").toLowerCase();
  const msg = String(err?.message || "").toLowerCase();
  return (
    code.includes("resource-exhausted") ||
    code.includes("unavailable") ||
    code.includes("deadline-exceeded") ||
    msg.includes("quota") ||
    msg.includes("resource_exhausted") ||
    msg.includes("offline") ||
    msg.includes("failed to get document because the client is offline") ||
    msg.includes("network")
  );
}

function formatQuotaFriendlyError(err) {
  const msg = String(err?.message || "").toLowerCase();
  if (isQuotaOrOfflineError(err) && (msg.includes("quota") || msg.includes("resource_exhausted"))) {
    return "Daily free cloud read limit (50,000 reads/day) was reached for today. It resets automatically at midnight Pacific Time (1:30 PM IST). Any board you opened earlier still opens from browser cache.";
  }
  return err?.message || "Check your internet connection and tap Retry.";
}

function saveBoardMetaLocal(code, boardData) {
  const cleanCode = normalizeShareCode(code);
  if (!cleanCode || !boardData) return;
  try {
    const slim = {
      shareCode: cleanCode,
      title: boardData.title || "ShopKeep Checklist",
      categories: Array.isArray(boardData.categories) ? boardData.categories : [],
      hideItemName: boardData.hideItemName !== false,
      isPublicEditable: boardData.isPublicEditable !== false,
      ownerId: boardData.ownerId || "",
      memberIds: Array.isArray(boardData.memberIds) ? boardData.memberIds : [],
      sortOrder: typeof boardData.sortOrder === "number" ? boardData.sortOrder : 0,
      lastRemovedAt: toMillis(boardData.lastRemovedAt),
      updatedAt: toMillis(boardData.updatedAt)
    };
    window.localStorage.setItem(`${BOARD_META_PREFIX}${cleanCode}`, JSON.stringify(slim));
  } catch {
    // Ignore storage quota / privacy mode errors
  }
}

function loadBoardMetaLocal(code) {
  const cleanCode = normalizeShareCode(code);
  if (!cleanCode) return null;
  try {
    const raw = window.localStorage.getItem(`${BOARD_META_PREFIX}${cleanCode}`);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    return parsed && typeof parsed === "object" ? parsed : null;
  } catch {
    return null;
  }
}

function savePublicDirLocal(data) {
  if (!data || typeof data !== "object") return;
  try {
    window.localStorage.setItem(PUBLIC_DIR_STORAGE_KEY, JSON.stringify(data));
    window.localStorage.setItem(PUBLIC_DIR_CHECKED_AT_KEY, String(Date.now()));
  } catch {
    // Ignore storage quota errors
  }
}

function loadPublicDirLocal() {
  try {
    const raw = window.localStorage.getItem(PUBLIC_DIR_STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    return parsed && typeof parsed === "object" ? parsed : null;
  } catch {
    return null;
  }
}

function getLastPublicDirCheckAt() {
  try {
    const n = Number(window.localStorage.getItem(PUBLIC_DIR_CHECKED_AT_KEY));
    return Number.isFinite(n) && n > 0 ? n : 0;
  } catch {
    return 0;
  }
}

function saveOwnedBoardsLocal(uid, list) {
  if (!uid || !Array.isArray(list)) return;
  try {
    window.localStorage.setItem(`${OWNED_BOARDS_PREFIX}${uid}`, JSON.stringify(list));
    window.localStorage.setItem(`${OWNED_BOARDS_CHECKED_PREFIX}${uid}`, String(Date.now()));
  } catch {
    // Ignore storage errors
  }
}

function loadOwnedBoardsLocal(uid) {
  if (!uid) return [];
  try {
    const raw = window.localStorage.getItem(`${OWNED_BOARDS_PREFIX}${uid}`);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

function getLastOwnedCheckAt(uid) {
  if (!uid) return 0;
  try {
    const n = Number(window.localStorage.getItem(`${OWNED_BOARDS_CHECKED_PREFIX}${uid}`));
    return Number.isFinite(n) && n > 0 ? n : 0;
  } catch {
    return 0;
  }
}

let mirrorDbPromise = null;
function openMirrorDb() {
  if (mirrorDbPromise) return mirrorDbPromise;
  if (typeof window === "undefined" || !("indexedDB" in window)) {
    return Promise.resolve(null);
  }
  mirrorDbPromise = new Promise((resolve) => {
    try {
      const req = window.indexedDB.open("shopkeep_local_mirror_v1", 1);
      req.onupgradeneeded = () => {
        const dbInst = req.result;
        if (!dbInst.objectStoreNames.contains("kv")) {
          dbInst.createObjectStore("kv");
        }
      };
      req.onsuccess = () => resolve(req.result);
      req.onerror = () => resolve(null);
      req.onblocked = () => resolve(null);
    } catch {
      resolve(null);
    }
  });
  return mirrorDbPromise;
}

async function idbMirrorGet(key) {
  try {
    const dbInst = await openMirrorDb();
    if (!dbInst) return null;
    return await new Promise((resolve) => {
      try {
        const tx = dbInst.transaction("kv", "readonly");
        const store = tx.objectStore("kv");
        const req = store.get(key);
        req.onsuccess = () => resolve(req.result ?? null);
        req.onerror = () => resolve(null);
      } catch {
        resolve(null);
      }
    });
  } catch {
    return null;
  }
}

async function idbMirrorSet(key, value) {
  try {
    const dbInst = await openMirrorDb();
    if (!dbInst) return false;
    return await new Promise((resolve) => {
      try {
        const tx = dbInst.transaction("kv", "readwrite");
        const store = tx.objectStore("kv");
        const req = store.put(value, key);
        req.onsuccess = () => resolve(true);
        req.onerror = () => resolve(false);
      } catch {
        resolve(false);
      }
    });
  } catch {
    return false;
  }
}

const mirrorSaveTimers = new Map();
function scheduleMirrorBoardItems(code, items) {
  const cleanCode = normalizeShareCode(code);
  if (!cleanCode || !Array.isArray(items)) return;
  if (mirrorSaveTimers.has(cleanCode)) {
    window.clearTimeout(mirrorSaveTimers.get(cleanCode));
  }
  const timerId = window.setTimeout(() => {
    mirrorSaveTimers.delete(cleanCode);
    const snapshot = items.map((it) => ({ ...it }));
    idbMirrorSet(`board_items_${cleanCode}`, snapshot);
  }, 150);
  mirrorSaveTimers.set(cleanCode, timerId);
}

function setLiveBadgeState(offline, labelText) {
  isOfflineCacheMode = Boolean(offline);
  if (!liveBadge) return;
  liveBadge.classList.toggle("offline", isOfflineCacheMode);
  liveBadge.textContent = labelText || (isOfflineCacheMode ? "CACHED OFFLINE" : "LIVE SYNC");
}

function isItemDeleted(item) {
  return item?.isDeleted === true;
}

function itemWatermarkTs(item) {
  return Math.max(toMillis(item?.updatedAt), toMillis(item?.createdAt));
}

async function softDeleteSharedItem(boardCode, item) {
  const now = nextMonotonicTimestamp(boardCode, item);
  const existingCreatedAt = toMillis(item?.createdAt) || now;
  await setDoc(doc(db, "shared_checklists", boardCode, "items", item.id), {
    title: "_deleted",
    sharedName: "",
    partyName: "",
    price: "",
    purchase: "",
    quantity: "",
    category: "_deleted",
    tags: "",
    notes: "",
    piecesLeft: "",
    piecesLeftDate: "",
    piecesLeftHistory: [],
    isChecked: false,
    isDeleted: true,
    imageBase64: "",
    extraImagesBase64: [],
    createdAt: existingCreatedAt,
    updatedAt: now
  });
  // Do NOT bump lastRemovedAt: soft-delete propagates via updatedAt delta listener in 1 read per device.
  await updateDoc(doc(db, "shared_checklists", boardCode), {
    updatedAt: now
  }).catch(() => {});
  return now;
}

function maxItemsWatermark(items) {
  let maxTs = 0;
  items.forEach((it) => {
    const ts = itemWatermarkTs(it);
    if (ts > maxTs) maxTs = ts;
  });
  return maxTs;
}

function loadLocalBoards() {
  try {
    const raw = window.localStorage.getItem(KNOWN_BOARDS_STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) return [];
    return parsed
      .filter((entry) => entry && entry.shareCode)
      .map((entry) => ({
        shareCode: normalizeShareCode(entry.shareCode),
        title: String(entry.title || "Shop Checklist").trim()
      }))
      .filter((entry) => entry.shareCode && entry.shareCode !== PUBLIC_DEFAULT_DOC);
  } catch {
    return [];
  }
}

function rememberBoardLocally(shareCode, title) {
  const code = normalizeShareCode(shareCode);
  if (!code || code === PUBLIC_DEFAULT_DOC) return;
  const cleanTitle = String(title || "Shop Checklist").trim() || "Shop Checklist";
  const next = localKnownBoards.filter((b) => b.shareCode !== code);
  next.unshift({ shareCode: code, title: cleanTitle });
  localKnownBoards = next.slice(0, 20);
  try {
    window.localStorage.setItem(KNOWN_BOARDS_STORAGE_KEY, JSON.stringify(localKnownBoards));
  } catch {
    // Ignore storage quota / privacy mode errors
  }
}

function buildBoardOptionsList() {
  const byCode = new Map();

  const addEntry = (shareCode, title, sortOrder = 9999) => {
    const code = normalizeShareCode(shareCode);
    if (!code || code === PUBLIC_DEFAULT_DOC) return;
    const cleanTitle = String(title || "").trim() || code;
    if (!byCode.has(code)) {
      byCode.set(code, { shareCode: code, title: cleanTitle, sortOrder });
    } else {
      const existing = byCode.get(code);
      if (cleanTitle && cleanTitle !== code) existing.title = cleanTitle;
      if (typeof sortOrder === "number" && sortOrder < existing.sortOrder) {
        existing.sortOrder = sortOrder;
      }
    }
  };

  publicDirectoryBoards.forEach((b, idx) =>
    addEntry(b.shareCode, b.title, typeof b.sortOrder === "number" ? b.sortOrder : idx)
  );
  ownedBoards.forEach((b, idx) =>
    addEntry(b.shareCode, b.title, typeof b.sortOrder === "number" ? b.sortOrder : 100 + idx)
  );
  if (activeCode && currentBoardData) {
    addEntry(activeCode, currentBoardData.title || activeCode, 500);
  } else if (activeCode) {
    addEntry(activeCode, activeCode, 500);
  }
  localKnownBoards.forEach((b, idx) => addEntry(b.shareCode, b.title, 1000 + idx));

  return Array.from(byCode.values()).sort((a, b) => {
    if (boardSortMode === "asc") {
      return compareCategoriesNatural(a.title, b.title);
    }
    if (boardSortMode === "desc") {
      return compareCategoriesNatural(b.title, a.title);
    }
    if (a.sortOrder !== b.sortOrder) return a.sortOrder - b.sortOrder;
    return compareCategoriesNatural(a.title, b.title);
  });
}

function renderBoardSwitcher() {
  if (!boardSwitcherBar || !boardSelect) return;
  if (boardSwitcherCard) boardSwitcherCard.classList.remove("hidden");
  boardSwitcherBar.classList.remove("hidden");

  const options = buildBoardOptionsList();
  boardSelect.innerHTML = "";
  if (options.length === 0) {
    const placeholder = document.createElement("option");
    placeholder.value = "";
    placeholder.textContent = "Loading live boards...";
    boardSelect.appendChild(placeholder);
    return;
  }

  options.forEach((entry) => {
    const opt = document.createElement("option");
    opt.value = entry.shareCode;
    opt.textContent = `${entry.title} (${entry.shareCode})`;
    if (activeCode && entry.shareCode === activeCode) {
      opt.selected = true;
    }
    boardSelect.appendChild(opt);
  });

  if (activeCode) {
    boardSelect.value = activeCode;
  }
}

if (boardSelect) {
  boardSelect.addEventListener("change", () => {
    const selected = normalizeShareCode(boardSelect.value);
    if (!selected || selected === activeCode) return;
    userSelectedBoardManually = true;
    selectedCategoryFilter = "ALL";
    openBoard(selected);
    try {
      const url = new URL(window.location.href);
      url.searchParams.set("checklist", selected);
      window.history.replaceState(null, "", url.toString());
    } catch {
      // Ignore history errors
    }
  });
}

function loadBoardSortMode() {
  try {
    const saved = window.localStorage.getItem("shopkeep_board_sort_v1");
    if (["board", "asc", "desc"].includes(saved)) return saved;
  } catch {
    // Ignore storage errors
  }
  return "asc";
}

function saveBoardSortMode(mode) {
  try {
    window.localStorage.setItem("shopkeep_board_sort_v1", mode);
  } catch {
    // Ignore storage errors
  }
}

function loadCategorySortMode() {
  try {
    const saved = window.localStorage.getItem("shopkeep_cat_sort_v1");
    if (["board", "asc", "desc", "count", "pending", "custom"].includes(saved)) return saved;
  } catch {
    // Ignore storage errors
  }
  return "asc";
}

function saveCategorySortMode(mode) {
  try {
    window.localStorage.setItem("shopkeep_cat_sort_v1", mode);
  } catch {
    // Ignore storage errors
  }
}

function customAlbumStorageKey(code) {
  const clean = normalizeShareCode(code);
  return clean ? `shopkeep_custom_album_order_v1_${clean}` : "";
}

function loadCustomAlbumOrder(code) {
  const key = customAlbumStorageKey(code);
  if (!key) return [];
  try {
    const raw = window.localStorage.getItem(key);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed)
      ? parsed.map((x) => String(x || "").trim()).filter(Boolean)
      : [];
  } catch {
    return [];
  }
}

function saveCustomAlbumOrder(code, orderedNames) {
  const key = customAlbumStorageKey(code);
  if (!key) return;
  try {
    window.localStorage.setItem(key, JSON.stringify(orderedNames));
  } catch {
    // Ignore storage errors
  }
}

function loadItemSortMode() {
  try {
    const saved = window.localStorage.getItem("shopkeep_item_sort_v1");
    if (["saved", "asc", "desc", "newest", "oldest", "priceAsc", "priceDesc"].includes(saved)) return saved;
  } catch {
    // Ignore storage errors
  }
  return "asc";
}

function saveItemSortMode(mode) {
  try {
    window.localStorage.setItem("shopkeep_item_sort_v1", mode);
  } catch {
    // Ignore storage errors
  }
}

if (boardSortSelect) {
  boardSortSelect.value = boardSortMode;
  boardSortSelect.addEventListener("change", () => {
    boardSortMode = boardSortSelect.value || "asc";
    saveBoardSortMode(boardSortMode);
    renderBoardSwitcher();
  });
}

if (categorySortSelect) {
  categorySortSelect.value = categorySortMode;
  categorySortSelect.addEventListener("change", () => {
    categorySortMode = categorySortSelect.value || "asc";
    saveCategorySortMode(categorySortMode);
    if (hasItemsLoadedForBoard) renderItems(latestItemsList);
  });
}

if (itemSortSelect) {
  itemSortSelect.value = itemSortMode;
  itemSortSelect.addEventListener("change", () => {
    itemSortMode = itemSortSelect.value || "asc";
    saveItemSortMode(itemSortMode);
    if (hasItemsLoadedForBoard) renderItems(latestItemsList);
  });
}

function compareCategoriesNatural(a, b) {
  return String(a).localeCompare(String(b), undefined, { numeric: true, sensitivity: "base" });
}

function isBoardHideName() {
  return currentBoardData ? currentBoardData.hideItemName !== false : true;
}

function resolveSharedItemTitle(item) {
  if (!item) return "Photo Note";
  const shared = String(item.sharedName || "").trim();
  if (isBoardHideName()) {
    if (shared) return shared;
    return hasPhoto(item) ? "Photo Note" : "Stock Item";
  }
  const rawTitle = String(item.title || "").trim();
  return rawTitle || shared || (hasPhoto(item) ? "Photo Note" : "Stock Item");
}

function parseNumericPrice(raw) {
  const cleaned = String(raw || "").replace(/,/g, "").trim();
  const match = cleaned.match(/-?\d+(?:\.\d+)?/);
  return match ? Number(match[0]) : null;
}

function sortCategoryItems(list, mode = itemSortMode) {
  const arr = [...list];
  switch (mode) {
    case "asc":
      return arr.sort((a, b) => {
        const cmp = compareCategoriesNatural(resolveSharedItemTitle(a), resolveSharedItemTitle(b));
        return cmp !== 0 ? cmp : toMillis(b.createdAt) - toMillis(a.createdAt);
      });
    case "desc":
      return arr.sort((a, b) => {
        const cmp = compareCategoriesNatural(resolveSharedItemTitle(b), resolveSharedItemTitle(a));
        return cmp !== 0 ? cmp : toMillis(b.createdAt) - toMillis(a.createdAt);
      });
    case "newest":
      return arr.sort((a, b) => {
        const cmp = toMillis(b.createdAt) - toMillis(a.createdAt);
        return cmp !== 0 ? cmp : compareCategoriesNatural(resolveSharedItemTitle(a), resolveSharedItemTitle(b));
      });
    case "oldest":
      return arr.sort((a, b) => {
        const cmp = toMillis(a.createdAt) - toMillis(b.createdAt);
        return cmp !== 0 ? cmp : compareCategoriesNatural(resolveSharedItemTitle(a), resolveSharedItemTitle(b));
      });
    case "priceAsc":
      return arr.sort((a, b) => {
        const pa = parseNumericPrice(a.price);
        const pb = parseNumericPrice(b.price);
        if (pa !== null && pb !== null) {
          const cmp = pa - pb;
          return cmp !== 0 ? cmp : compareCategoriesNatural(resolveSharedItemTitle(a), resolveSharedItemTitle(b));
        }
        if (pa !== null) return -1;
        if (pb !== null) return 1;
        return compareCategoriesNatural(resolveSharedItemTitle(a), resolveSharedItemTitle(b));
      });
    case "priceDesc":
      return arr.sort((a, b) => {
        const pa = parseNumericPrice(a.price);
        const pb = parseNumericPrice(b.price);
        if (pa !== null && pb !== null) {
          const cmp = pb - pa;
          return cmp !== 0 ? cmp : compareCategoriesNatural(resolveSharedItemTitle(a), resolveSharedItemTitle(b));
        }
        if (pa !== null) return -1;
        if (pb !== null) return 1;
        return compareCategoriesNatural(resolveSharedItemTitle(a), resolveSharedItemTitle(b));
      });
    case "photosFirst":
      return arr.sort((a, b) => {
        const ha = hasPhoto(a) ? 1 : 0;
        const hb = hasPhoto(b) ? 1 : 0;
        if (ha !== hb) return hb - ha;
        return compareCategoriesNatural(resolveSharedItemTitle(a), resolveSharedItemTitle(b));
      });
    case "saved":
    default:
      return arr.sort((a, b) => {
        const oa = typeof a.orderIndex === "number" ? a.orderIndex : 0;
        const ob = typeof b.orderIndex === "number" ? b.orderIndex : 0;
        const hasA = oa > 0;
        const hasB = ob > 0;
        if (hasA && hasB) {
          if (oa !== ob) return oa - ob;
          return toMillis(b.createdAt) - toMillis(a.createdAt);
        }
        if (hasA) return -1;
        if (hasB) return 1;
        const cmp = toMillis(b.createdAt) - toMillis(a.createdAt);
        return cmp !== 0 ? cmp : compareCategoriesNatural(resolveSharedItemTitle(a), resolveSharedItemTitle(b));
      });
  }
}

function sortCategoryNames(catNames, groupedMap, modeOverride = categorySortMode) {
  const boardCategories = Array.isArray(currentBoardData?.categories)
    ? currentBoardData.categories.map((c) => String(c || "").trim().toLowerCase())
    : [];
  const customCategories = Array.isArray(customAlbumOrder)
    ? customAlbumOrder.map((c) => String(c || "").trim().toLowerCase())
    : [];
  const list = [...catNames];
  switch (modeOverride) {
    case "desc":
      return list.sort((a, b) => compareCategoriesNatural(b, a));
    case "count":
      return list.sort((a, b) => {
        const diff = (groupedMap.get(b)?.length || 0) - (groupedMap.get(a)?.length || 0);
        return diff !== 0 ? diff : compareCategoriesNatural(a, b);
      });
    case "pending":
      return list.sort((a, b) => {
        const pendA = (groupedMap.get(a) || []).filter((it) => !isItemChecked(it)).length;
        const pendB = (groupedMap.get(b) || []).filter((it) => !isItemChecked(it)).length;
        const diff = pendB - pendA;
        return diff !== 0 ? diff : compareCategoriesNatural(a, b);
      });
    case "custom":
      return list.sort((a, b) => {
        const keyA = a.trim().toLowerCase();
        const keyB = b.trim().toLowerCase();
        const idxA = customCategories.indexOf(keyA);
        const idxB = customCategories.indexOf(keyB);
        const boardA = boardCategories.indexOf(keyA);
        const boardB = boardCategories.indexOf(keyB);
        const rankA = idxA >= 0 ? idxA : (boardA >= 0 ? 10000 + boardA : 999999);
        const rankB = idxB >= 0 ? idxB : (boardB >= 0 ? 10000 + boardB : 999999);
        if (rankA !== rankB) return rankA - rankB;
        return compareCategoriesNatural(a, b);
      });
    case "board":
      return list.sort((a, b) => {
        const idxA = boardCategories.indexOf(a.trim().toLowerCase());
        const idxB = boardCategories.indexOf(b.trim().toLowerCase());
        const rankA = idxA >= 0 ? idxA : 999999;
        const rankB = idxB >= 0 ? idxB : 999999;
        if (rankA !== rankB) return rankA - rankB;
        return compareCategoriesNatural(a, b);
      });
    case "asc":
    default:
      return list.sort((a, b) => compareCategoriesNatural(a, b));
  }
}

function isItemChecked(item) {
  return Boolean(item && (item.isChecked === true || item.checked === true));
}

function toMillis(val) {
  if (typeof val === "number" && Number.isFinite(val)) return val;
  if (val && typeof val.toMillis === "function") return val.toMillis();
  if (typeof val === "string") {
    const parsed = Number(val);
    if (Number.isFinite(parsed)) return parsed;
  }
  return 0;
}

function hasPhoto(item) {
  const b64 = (item.imageBase64 || "").trim();
  const url = (item.imageUrl || "").trim();
  const extras = Array.isArray(item.extraImagesBase64)
    ? item.extraImagesBase64.some((x) => String(x || "").trim().length > 0)
    : false;
  return b64.length > 0 || url.length > 0 || extras;
}

function isSafeImageSrc(raw) {
  const clean = String(raw || "").trim();
  if (!clean) return false;
  return (
    clean.startsWith("https://") ||
    clean.startsWith("http://") ||
    clean.startsWith("data:image/")
  );
}

function withImageKitThumb(url, widthPx = 480, quality = 75) {
  const clean = String(url || "").trim();
  if (!clean || !clean.includes("ik.imagekit.io") || clean.includes("tr=")) return clean;
  const sep = clean.includes("?") ? "&" : "?";
  return `${clean}${sep}tr=w-${widthPx},q-${quality}`;
}

function resolvePhotoSrc(item) {
  const rawB64 = (item.imageBase64 || "").trim();
  if (rawB64.length > 0) {
    if (rawB64.startsWith("https://") || rawB64.startsWith("http://") || rawB64.startsWith("data:image/")) {
      return rawB64;
    }
    if (rawB64.startsWith("data:") || rawB64.includes("://")) return "";
    return `data:image/jpeg;base64,${rawB64}`;
  }
  const url = (item.imageUrl || "").trim();
  return isSafeImageSrc(url) ? url : "";
}

function resolveAllPhotoSrcs(item) {
  const list = [];
  const primary = resolvePhotoSrc(item);
  if (primary) list.push(primary);
  if (Array.isArray(item?.extraImagesBase64)) {
    item.extraImagesBase64.forEach((raw) => {
      const clean = String(raw || "").trim();
      if (!clean) return;
      if (clean.startsWith("https://") || clean.startsWith("http://") || clean.startsWith("data:image/")) {
        list.push(clean);
      } else if (!clean.startsWith("data:") && !clean.includes("://")) {
        list.push(`data:image/jpeg;base64,${clean}`);
      }
    });
  }
  return list;
}

function renderLightboxThumbs(srcs) {
  const container = document.getElementById("lightboxThumbs");
  if (!container) return;
  container.innerHTML = "";
  if (!Array.isArray(srcs) || srcs.length <= 1) {
    container.classList.add("hidden");
    return;
  }
  container.classList.remove("hidden");
  srcs.forEach((srcUrl, idx) => {
    const thumb = document.createElement("img");
    thumb.src = srcUrl;
    thumb.alt = `Photo ${idx + 1}`;
    thumb.className = `lb-thumb${idx === 0 ? " active" : ""}`;
    thumb.addEventListener("click", () => {
      setLightboxScale(1);
      if (lightboxImg) lightboxImg.src = srcUrl;
      container.querySelectorAll(".lb-thumb").forEach((el, elIdx) => {
        el.classList.toggle("active", elIdx === idx);
      });
    });
    container.appendChild(thumb);
  });
}

function canToggleChecklist() {
  if (canManageStock()) return true;
  if (!currentBoardData) return true;
  return currentBoardData.isPublicEditable !== false;
}

function canManageStock() {
  if (!currentUser || !currentBoardData) return false;
  const members = Array.isArray(currentBoardData.memberIds) ? currentBoardData.memberIds : [];
  return currentBoardData.ownerId === currentUser.uid || members.includes(currentUser.uid);
}

function updateToolbarButtons() {
  if (viewCategoriesBtn) viewCategoriesBtn.classList.toggle("active", viewMode === "categories");
  if (viewAllGridBtn) viewAllGridBtn.classList.toggle("active", viewMode === "all-grid");
  if (densityStandardBtn) densityStandardBtn.classList.toggle("active", gridDensity === "standard");
  if (densityCompactBtn) densityCompactBtn.classList.toggle("active", gridDensity === "compact");
}

if (viewCategoriesBtn) {
  viewCategoriesBtn.addEventListener("click", () => {
    viewMode = "categories";
    updateToolbarButtons();
    if (hasItemsLoadedForBoard) renderItems(latestItemsList);
  });
}
if (viewAllGridBtn) {
  viewAllGridBtn.addEventListener("click", () => {
    viewMode = "all-grid";
    updateToolbarButtons();
    if (hasItemsLoadedForBoard) renderItems(latestItemsList);
  });
}
if (densityStandardBtn) {
  densityStandardBtn.addEventListener("click", () => {
    gridDensity = "standard";
    updateToolbarButtons();
    if (hasItemsLoadedForBoard) renderItems(latestItemsList);
  });
}
if (densityCompactBtn) {
  densityCompactBtn.addEventListener("click", () => {
    gridDensity = "compact";
    updateToolbarButtons();
    if (hasItemsLoadedForBoard) renderItems(latestItemsList);
  });
}

function refreshAccessUi() {
  const canManage = canManageStock();
  const restricted = currentBoardData && currentBoardData.isPublicEditable === false;

  if (currentUser) {
    accessBadge.textContent = currentUser.displayName || currentUser.email || "Owner";
    accessBadge.classList.remove("restricted");
    signInBtn.classList.add("hidden");
    signOutBtn.classList.remove("hidden");
  } else if (restricted) {
    accessBadge.textContent = "View Only (Restricted)";
    accessBadge.classList.add("restricted");
    signInBtn.classList.remove("hidden");
    signOutBtn.classList.add("hidden");
  } else {
    accessBadge.textContent = "Public View & Mark Only";
    accessBadge.classList.remove("restricted");
    signInBtn.classList.add("hidden");
    signOutBtn.classList.add("hidden");
  }

  if (canManage && activeCode) {
    addItemForm.classList.remove("hidden");
  } else {
    addItemForm.classList.add("hidden");
  }
  if (renameBoardBtn) {
    renameBoardBtn.classList.toggle("hidden", !(canManage && activeCode));
  }

  const hideName = isBoardHideName();
  const addTitleEl = document.getElementById("itemTitleInput");
  const addSharedEl = document.getElementById("itemSharedNameInput");
  if (addTitleEl) addTitleEl.classList.toggle("hidden", hideName);
  if (addSharedEl) {
    addSharedEl.placeholder = hideName ? "1. Shared Name" : "Shared Name (for Shared Board)";
  }

  if (hasItemsLoadedForBoard) {
    renderItems(latestItemsList);
  }
}

let ownedBoardsSessionFetchedUid = null;
async function subscribeToOwnedBoards(uid, { forceServer = false } = {}) {
  if (unsubOwned) {
    unsubOwned();
    unsubOwned = null;
  }
  if (!uid) {
    ownedBoardsSessionFetchedUid = null;
    ownedBoards = [];
    renderBoardSwitcher();
    return;
  }

  const localList = loadOwnedBoardsLocal(uid);
  if (localList.length > 0) {
    ownedBoards = localList;
    renderBoardSwitcher();
  }

  const ownedQuery = query(
    collection(db, "shared_checklists"),
    where("memberIds", "array-contains", uid)
  );

  const parseSnap = (snap) => {
    const list = [];
    snap.forEach((docSnap) => {
      const data = docSnap.data() || {};
      const code = normalizeShareCode(data.shareCode || docSnap.id);
      if (!code || code === PUBLIC_DEFAULT_DOC) return;
      list.push({
        shareCode: code,
        title: String(data.title || "Shop Checklist").trim(),
        sortOrder: typeof data.sortOrder === "number" ? data.sortOrder : 0
      });
    });
    return list;
  };

  try {
    const cachedSnap = await getDocsFromCache(ownedQuery).catch(() => null);
    if (cachedSnap && !cachedSnap.empty) {
      ownedBoards = parseSnap(cachedSnap);
      saveOwnedBoardsLocal(uid, ownedBoards);
      renderBoardSwitcher();
    }
    const lastCheck = getLastOwnedCheckAt(uid);
    if (!forceServer && ownedBoards.length > 0 && lastCheck > 0 && (Date.now() - lastCheck) < DIRECTORY_SYNC_TTL_MS) {
      ownedBoardsSessionFetchedUid = uid;
      return;
    }
    const serverSnap = await getDocs(ownedQuery);
    ownedBoards = parseSnap(serverSnap);
    ownedBoardsSessionFetchedUid = uid;
    saveOwnedBoardsLocal(uid, ownedBoards);
    renderBoardSwitcher();
  } catch {
    // Keep cached ownedBoards cleanly on quota/offline errors
  }
}

onAuthStateChanged(auth, (user) => {
  currentUser = user;
  if (user) {
    lastBillsSignInError = null;
  }
  if (isPrivateBillsMode && activeBillsCode) {
    if (!user && lastBillsSignInError) {
      return;
    }
    loadPrivateSharedBills(activeBillsCode);
    return;
  }
  subscribeToOwnedBoards(user ? user.uid : null);
  refreshAccessUi();
});

setPersistence(auth, browserLocalPersistence).catch(() => {
  // Ignore persistence fallback on strict private browsing
});

function showSignInError(err) {
  lastBillsSignInError = err || new Error("Sign-in failed");
  const code = String(err?.code || "");
  const host = window.location.hostname || "this domain";
  if (isPrivateBillsMode) {
    if (code === "auth/unauthorized-domain") {
      showBillsAuthState({
        badgeText: `Domain Not Authorized • ${host}`,
        isDenied: true,
        title: "Add GitHub Pages Domain in Firebase",
        desc: `Google Sign-In is currently blocked on ${host}. Open Firebase Console → Authentication → Settings → Authorized domains and add "${host}", or open this link directly in the ShopKeep Android app.`,
        showSignIn: true,
        showRedirect: false,
        showSwitch: false,
        showRetry: false,
        showOpenApp: true
      });
      return;
    }
    if (code === "auth/popup-closed-by-user" || code === "auth/cancelled-popup-request" || code === "auth/popup-blocked") {
      showBillsAuthState({
        badgeText: `Private Bills Link • ${activeBillsCode}`,
        isDenied: true,
        title: "Browser Blocked or Closed Sign-In Window",
        desc: "Your mobile browser closed or blocked the sign-in popup before finishing. Tap Try Redirect Sign-In below, or open directly in the ShopKeep Android app.",
        showSignIn: true,
        showRedirect: true,
        showSwitch: false,
        showRetry: false,
        showOpenApp: true
      });
      return;
    }
    showBillsAuthState({
      badgeText: `Sign-In Issue • ${activeBillsCode}`,
      isDenied: true,
      title: "Google Sign-In Could Not Complete",
      desc: (err?.message || "Please try again or use Redirect Sign-In.") + (code ? ` (${code})` : ""),
      showSignIn: true,
      showRedirect: true,
      showSwitch: false,
      showRetry: false,
      showOpenApp: true
    });
    return;
  }

  if (code === "auth/unauthorized-domain") {
    alert(
      "To enable Google Sign-In on " +
        host +
        ", add this domain in Firebase Console -> Authentication -> Settings -> Authorized domains."
    );
  } else if (code !== "auth/popup-closed-by-user" && code !== "auth/cancelled-popup-request") {
    alert("Sign-in error: " + (err?.message || "Please try again."));
  }
}

async function triggerGoogleSignIn(forceSelectAccount = false, preferRedirect = false) {
  lastBillsSignInError = null;
  const authProvider = new GoogleAuthProvider();
  if (forceSelectAccount) {
    authProvider.setCustomParameters({ prompt: "select_account" });
  }
  if (isPrivateBillsMode) {
    showBillsAuthState({
      badgeText: `Private Bills Link • ${activeBillsCode}`,
      title: "Signing in with Google...",
      desc: "Complete Google Sign-In in the browser prompt to verify your email address.",
      showSignIn: true,
      showRedirect: false,
      showSwitch: false,
      showRetry: false,
      showOpenApp: true
    });
  }
  try {
    await setPersistence(auth, browserLocalPersistence).catch(() => {});
    if (preferRedirect) {
      await signInWithRedirect(auth, authProvider);
      return;
    }
    await signInWithPopup(auth, authProvider);
  } catch (err) {
    const code = String(err?.code || "");
    if (!preferRedirect && (code === "auth/popup-blocked" || code === "auth/operation-not-supported-in-this-environment")) {
      try {
        await signInWithRedirect(auth, authProvider);
        return;
      } catch (redirectErr) {
        showSignInError(redirectErr);
        return;
      }
    }
    showSignInError(err);
  }
}

signInBtn.addEventListener("click", () => triggerGoogleSignIn(false, false));
if (billsSignInBtn) billsSignInBtn.addEventListener("click", () => triggerGoogleSignIn(false, false));
if (billsRedirectSignInBtn) billsRedirectSignInBtn.addEventListener("click", () => triggerGoogleSignIn(false, true));
if (billsSwitchAccountBtn) billsSwitchAccountBtn.addEventListener("click", () => triggerGoogleSignIn(true, false));

signOutBtn.addEventListener("click", () => signOut(auth));

function updateLocalItemCheckedState(itemId, nextChecked, updatedAt) {
  latestItemsList = latestItemsList.map((it) =>
    it.id === itemId ? { ...it, isChecked: nextChecked, updatedAt } : it
  );
  renderItems(latestItemsList);
}

function buildPhotoGridElement(list, { showCategoryBadge = false, canToggle, canManage }) {
  const grid = document.createElement("div");
  grid.className = `photo-notes-grid${gridDensity === "compact" ? " compact" : ""}`;

  list.forEach((item) => {
    const checked = isItemChecked(item);
    const displayTitle = resolveSharedItemTitle(item);
    const pCard = document.createElement("div");
    pCard.className = `photo-note-card ${checked ? "checked" : ""}`;

    const thumbWrap = document.createElement("div");
    thumbWrap.className = "photo-note-thumb-wrap";
    const allSrcs = resolveAllPhotoSrcs(item);
    const img = document.createElement("img");
    const fullPrimarySrc = allSrcs[0] || resolvePhotoSrc(item);
    img.src = withImageKitThumb(fullPrimarySrc, 480, 75);
    img.alt = displayTitle;
    img.loading = "lazy";
    img.style.cursor = "pointer";
    img.addEventListener("click", () => {
      if (photoLightbox && lightboxImg && lightboxTitle) {
        setLightboxScale(1);
        lightboxImg.src = fullPrimarySrc;
        renderLightboxThumbs(allSrcs);
        lightboxTitle.textContent = resolveSharedItemTitle(item);
        const renderItemLightboxFields = (targetItem) => {
          if (!lightboxFields) return;
          lightboxFields.innerHTML = "";
          const hideName = isBoardHideName();
          const fields = [
            ...(hideName ? [] : [["1. Name", targetItem.title || ""]]),
            ["Shared Name", targetItem.sharedName || ""],
            ["2. Party Name", targetItem.partyName || ""],
            ["3. Price", targetItem.price || ""],
            ["5. Category", targetItem.category || ""],
            ["6. Tags", targetItem.tags || ""],
            ["7. Notes", targetItem.notes || ""],
            ["Pieces Left", targetItem.piecesLeft || ""],
            ["Stock Date", formatStockDateDisplay(targetItem.piecesLeftDate || "")]
          ].filter((entry) => String(entry[1] || "").trim() !== "");
          fields.forEach(([label, val]) => {
            const row = document.createElement("div");
            const strong = document.createElement("strong");
            strong.textContent = `${label}: `;
            row.appendChild(strong);
            row.appendChild(document.createTextNode(String(val)));
            lightboxFields.appendChild(row);
          });
          renderLightboxPiecesHistory(lightboxFields, {
            item: targetItem,
            canManage: canManageStock(),
            onSaveHistory: async (nextHistory, latestPieces, latestDate) => {
              const boardCode = activeCode;
              if (!boardCode) return;
              const now = nextMonotonicTimestamp(boardCode, targetItem);
              await updateDoc(doc(db, "shared_checklists", boardCode, "items", targetItem.id), {
                piecesLeft: latestPieces,
                piecesLeftDate: latestDate,
                piecesLeftHistory: nextHistory,
                updatedAt: now
              });
              const updatedItem = {
                ...targetItem,
                piecesLeft: latestPieces,
                piecesLeftDate: latestDate,
                piecesLeftHistory: nextHistory,
                updatedAt: now
              };
              latestItemsList = latestItemsList.map((it) => (it.id === targetItem.id ? updatedItem : it));
              renderItems(latestItemsList);
              renderItemLightboxFields(updatedItem);
            }
          });
        };
        renderItemLightboxFields(item);
        lightboxCurrentItemId = item.id;
        if (editLightboxBtn) {
          if (canManageStock()) {
            editLightboxBtn.classList.remove("hidden");
          } else {
            editLightboxBtn.classList.add("hidden");
          }
        }
        if (toggleLightboxBtn) {
          if (canToggleChecklist()) {
            toggleLightboxBtn.classList.remove("hidden");
            toggleLightboxBtn.textContent = checked ? "Unmark" : "Mark";
          } else {
            toggleLightboxBtn.classList.add("hidden");
          }
        }
        photoLightbox.classList.remove("hidden");
      }
    });
    thumbWrap.appendChild(img);

    const circleBtn = document.createElement("button");
    circleBtn.type = "button";
    circleBtn.className = "photo-select-circle";
    circleBtn.title = checked ? "Unselect photo note" : "Select photo note";
    circleBtn.textContent = checked ? "✓" : "";
    circleBtn.disabled = !canToggle;
    circleBtn.addEventListener("click", async (e) => {
      e.stopPropagation();
      if (!canToggleChecklist()) return;
      const targetBoardCode = activeCode;
      const now = nextMonotonicTimestamp(targetBoardCode, item);
      circleBtn.disabled = true;
      updateLocalItemCheckedState(item.id, !checked, now);
      try {
        await updateDoc(doc(db, "shared_checklists", targetBoardCode, "items", item.id), {
          isChecked: !checked,
          updatedAt: now
        });
      } catch (err) {
        updateLocalItemCheckedState(item.id, checked, item.updatedAt || 0);
        alert("Could not update photo note: " + (err?.message || "Permission denied"));
      }
    });
    thumbWrap.appendChild(circleBtn);

    if (allSrcs.length > 1) {
      const countBadge = document.createElement("span");
      countBadge.className = "photo-count-badge";
      countBadge.textContent = `${allSrcs.length} photos`;
      thumbWrap.appendChild(countBadge);
    }

    if (showCategoryBadge && item.category) {
      const badge = document.createElement("span");
      badge.className = "photo-cat-badge";
      badge.textContent = item.category;
      thumbWrap.appendChild(badge);
    }

    pCard.appendChild(thumbWrap);

    const footer = document.createElement("div");
    footer.className = "photo-note-footer";
    const infoWrap = document.createElement("div");
    infoWrap.className = "photo-note-info";

    const metaParts = [];
    if (item.price) metaParts.push(`Price: ${String(item.price).trim()}`);
    if (item.quantity) metaParts.push(`Qty: ${String(item.quantity).trim()}`);
    const piecesSummary = formatPiecesLeftSummary(item.piecesLeft, item.piecesLeftDate);
    if (piecesSummary) metaParts.push(piecesSummary);

    const hasFooterBody = Boolean(
      item.category || item.partyName || metaParts.length > 0 || item.tags || item.notes || canManage
    );

    const footerHead = document.createElement("div");
    footerHead.className = "footer-head";
    const titleSpan = document.createElement("span");
    titleSpan.className = "photo-note-title footer-head-label";
    titleSpan.textContent = displayTitle;
    footerHead.appendChild(titleSpan);

    let footerToggleBtn = null;
    if (hasFooterBody) {
      footerToggleBtn = document.createElement("button");
      footerToggleBtn.type = "button";
      footerToggleBtn.className = "footer-toggle-btn";
      footerToggleBtn.title = "Collapse or expand footer details";
      footerToggleBtn.setAttribute("aria-expanded", "true");
      footerToggleBtn.textContent = "▴";
      footerHead.appendChild(footerToggleBtn);
    }
    infoWrap.appendChild(footerHead);

    const footerBody = document.createElement("div");
    footerBody.className = "footer-body";

    if (item.category || item.partyName) {
      const badgesWrap = document.createElement("div");
      badgesWrap.className = "photo-note-badges";
      if (item.category) {
        const catChip = document.createElement("span");
        catChip.className = "photo-note-badge";
        catChip.textContent = String(item.category).trim();
        badgesWrap.appendChild(catChip);
      }
      if (item.partyName) {
        const partyChip = document.createElement("span");
        partyChip.className = "photo-note-badge party";
        partyChip.textContent = `Party: ${String(item.partyName).trim()}`;
        badgesWrap.appendChild(partyChip);
      }
      footerBody.appendChild(badgesWrap);
    }

    if (metaParts.length > 0) {
      const subSpan = document.createElement("span");
      subSpan.className = "photo-note-sub";
      subSpan.textContent = metaParts.join(" • ");
      footerBody.appendChild(subSpan);
    }
    if (item.tags) {
      const tagsSpan = document.createElement("span");
      tagsSpan.className = "photo-note-tags";
      tagsSpan.textContent = `#${String(item.tags).trim()}`;
      footerBody.appendChild(tagsSpan);
    }
    if (item.notes) {
      const notesSpan = document.createElement("span");
      notesSpan.className = "photo-note-notes";
      notesSpan.textContent = String(item.notes).trim();
      footerBody.appendChild(notesSpan);
    }
    if (canManage) {
      footerBody.style.cursor = "pointer";
      footerBody.title = "Edit photo note";
      footerBody.addEventListener("click", () => openEditItemModal(item));
    }
    infoWrap.appendChild(footerBody);
    footer.appendChild(infoWrap);

    if (canManage) {
      const actionsWrap = document.createElement("div");
      actionsWrap.className = "photo-note-actions";

      const editBtn = document.createElement("button");
      editBtn.type = "button";
      editBtn.className = "btn-icon edit";
      editBtn.title = "Edit photo note";
      editBtn.textContent = "✎";
      editBtn.addEventListener("click", (e) => {
        e.stopPropagation();
        openEditItemModal(item);
      });
      actionsWrap.appendChild(editBtn);

      const delBtn = document.createElement("button");
      delBtn.type = "button";
      delBtn.className = "btn-icon";
      delBtn.title = "Remove photo note";
      delBtn.textContent = "×";
      delBtn.addEventListener("click", async (e) => {
        e.stopPropagation();
        if (!canManageStock()) return;
        const boardCode = activeCode;
        try {
          await softDeleteSharedItem(boardCode, item);
          boardItemsMap.delete(item.id);
          renderItems(Array.from(boardItemsMap.values()));
        } catch (err) {
          alert("Could not remove item: " + (err?.message || "Permission denied"));
        }
      });
      actionsWrap.appendChild(delBtn);

      footerBody.appendChild(actionsWrap);
    }

    if (footerToggleBtn) {
      footerHead.addEventListener("click", (e) => {
        e.stopPropagation();
        const nextCollapsed = !footer.classList.contains("collapsed");
        footer.classList.toggle("collapsed", nextCollapsed);
        footerToggleBtn.textContent = nextCollapsed ? "▾" : "▴";
        footerToggleBtn.setAttribute("aria-expanded", String(!nextCollapsed));
      });
    }

    pCard.appendChild(footer);
    grid.appendChild(pCard);
  });

  return grid;
}

function buildTextItemRow(item, { canToggle, canManage, showCategoryTag = false }) {
  const checked = isItemChecked(item);
  const row = document.createElement("div");
  row.className = `item-row ${checked ? "checked" : ""}`;

  const cb = document.createElement("input");
  cb.type = "checkbox";
  cb.checked = checked;
  cb.disabled = !canToggle;
  cb.addEventListener("change", async () => {
    if (!canToggleChecklist()) return;
    const next = cb.checked;
    const targetBoardCode = activeCode;
    const now = nextMonotonicTimestamp(targetBoardCode, item);
    updateLocalItemCheckedState(item.id, next, now);
    try {
      await updateDoc(doc(db, "shared_checklists", targetBoardCode, "items", item.id), {
        isChecked: next,
        updatedAt: now
      });
    } catch (err) {
      updateLocalItemCheckedState(item.id, !next, item.updatedAt || 0);
      alert("Could not update item: " + (err?.message || "Permission denied"));
    }
  });

  const displayTitle = resolveSharedItemTitle(item);
  const span = document.createElement("span");
  span.className = "item-label";
  span.textContent = showCategoryTag && item.category
    ? `${displayTitle} (${item.category})`
    : displayTitle;
  span.addEventListener("click", () => {
    if (!cb.disabled) cb.click();
  });

  row.appendChild(cb);
  row.appendChild(span);

  if (item.quantity) {
    const pill = document.createElement("span");
    pill.className = "qty-pill";
    pill.textContent = item.quantity;
    row.appendChild(pill);
  }

  if (canManage) {
    const editBtn = document.createElement("button");
    editBtn.type = "button";
    editBtn.className = "btn-icon edit";
    editBtn.title = "Edit item";
    editBtn.textContent = "✎";
    editBtn.addEventListener("click", () => openEditItemModal(item));
    row.appendChild(editBtn);

    const delBtn = document.createElement("button");
    delBtn.type = "button";
    delBtn.className = "btn-icon";
    delBtn.title = "Remove item";
    delBtn.textContent = "×";
    delBtn.addEventListener("click", async () => {
      if (!canManageStock()) return;
      const boardCode = activeCode;
      try {
        await softDeleteSharedItem(boardCode, item);
        boardItemsMap.delete(item.id);
        renderItems(Array.from(boardItemsMap.values()));
      } catch (err) {
        alert("Could not remove item: " + (err?.message || "Permission denied"));
      }
    });
    row.appendChild(delBtn);
  }

  return row;
}

function renderCategoryFilterChips(sortedCats) {
  if (!categoryFilterBar) return;
  if (sortedCats.length <= 1) {
    categoryFilterBar.classList.add("hidden");
    categoryFilterBar.innerHTML = "";
    selectedCategoryFilter = "ALL";
    return;
  }
  if (selectedCategoryFilter !== "ALL" && !sortedCats.includes(selectedCategoryFilter)) {
    selectedCategoryFilter = "ALL";
  }

  categoryFilterBar.classList.remove("hidden");
  categoryFilterBar.innerHTML = "";

  const allChip = document.createElement("button");
  allChip.type = "button";
  allChip.className = `cat-chip ${selectedCategoryFilter === "ALL" ? "active" : ""}`;
  allChip.textContent = `All (${sortedCats.length})`;
  allChip.addEventListener("click", () => {
    selectedCategoryFilter = "ALL";
    if (hasItemsLoadedForBoard) renderItems(latestItemsList);
  });
  categoryFilterBar.appendChild(allChip);

  sortedCats.forEach((cat) => {
    const chip = document.createElement("button");
    chip.type = "button";
    chip.className = `cat-chip ${selectedCategoryFilter === cat ? "active" : ""}`;
    chip.textContent = cat;
    chip.addEventListener("click", () => {
      selectedCategoryFilter = cat;
      if (hasItemsLoadedForBoard) renderItems(latestItemsList);
    });
    categoryFilterBar.appendChild(chip);
  });
}

function normalizeSnapshotDocs(snapOrArray) {
  if (Array.isArray(snapOrArray)) {
    return snapOrArray.map((item) => ({ ...item }));
  }
  const list = [];
  if (snapOrArray && snapOrArray.docs) {
    snapOrArray.docs.forEach((docSnap) => {
      list.push({ id: docSnap.id, ...docSnap.data() });
    });
  }
  return list;
}

function renderItems(snapOrArray, { persistMirror = true } = {}) {
  const rawItems = normalizeSnapshotDocs(snapOrArray);
  rawItems.sort((a, b) => toMillis(b.createdAt) - toMillis(a.createdAt));
  boardItemsMap = new Map(rawItems.map((it) => [it.id, { ...it }]));
  latestItemsList = rawItems;
  hasItemsLoadedForBoard = true;
  if (activeCode && persistMirror) {
    scheduleMirrorBoardItems(activeCode, rawItems);
  }

  const allItems = [];
  const grouped = new Map();
  let totalCount = 0;
  let pendingCount = 0;

  rawItems.forEach((raw) => {
    const item = { ...raw };
    const cat = (item.category || "Supplies").trim() || "Supplies";
    item.category = cat;
    allItems.push(item);
    totalCount += 1;
    if (!isItemChecked(item)) pendingCount += 1;
    if (!grouped.has(cat)) grouped.set(cat, []);
    grouped.get(cat).push(item);
  });

  if (currentBoardData) {
    const modeText = currentBoardData.isPublicEditable === false ? "View Only" : "View & Mark Only";
    const photoCount = allItems.filter(hasPhoto).length;
    const isQuotaBadge = liveBadge && liveBadge.textContent && liveBadge.textContent.includes("QUOTA");
    const offlineNote = isOfflineCacheMode
      ? (isQuotaBadge ? " • Cached copy (daily cloud quota reached — resets 1:30 PM IST)" : " • Cached offline")
      : "";
    boardMeta.textContent = `${pendingCount} pending • ${totalCount} items (${photoCount} photos) • ${modeText}${offlineNote}`;
  }

  const canToggle = canToggleChecklist();
  const canManage = canManageStock();
  categoriesContainer.innerHTML = "";
  const sortedCats = sortCategoryNames(Array.from(grouped.keys()), grouped);
  renderCategoryFilterChips(sortedCats);
  if (sortAlbumsBtn) {
    sortAlbumsBtn.disabled = sortedCats.length < 2;
    sortAlbumsBtn.onclick = () => openReorderAlbumsModal(grouped, sortedCats);
  }

  if (sortedCats.length === 0) {
    categoriesContainer.innerHTML = '<p class="subtitle">No items on this checklist yet.</p>';
    return;
  }

  if (viewMode === "all-grid") {
    const rawVisible = selectedCategoryFilter === "ALL"
      ? allItems
      : (grouped.get(selectedCategoryFilter) || []);
    let visibleItems = sortCategoryItems(rawVisible, itemSortMode);
    if (selectedCategoryFilter === "ALL" && itemSortMode === "saved") {
      const albumRank = new Map(sortedCats.map((c, idx) => [c, idx]));
      const itemOrderInAlbum = new Map();
      sortedCats.forEach((cat) => {
        sortCategoryItems(grouped.get(cat) || [], "saved").forEach((it, idx) => {
          itemOrderInAlbum.set(it.id, idx);
        });
      });
      visibleItems = [...rawVisible].sort((a, b) => {
        const ra = albumRank.get(a.category) ?? 999999;
        const rb = albumRank.get(b.category) ?? 999999;
        if (ra !== rb) return ra - rb;
        return (itemOrderInAlbum.get(a.id) ?? 0) - (itemOrderInAlbum.get(b.id) ?? 0);
      });
    }

    const unmarkedPhotos = visibleItems.filter((it) => hasPhoto(it) && !isItemChecked(it));
    const markedPhotos = sortCategoryItems(
      visibleItems.filter((it) => hasPhoto(it) && isItemChecked(it)),
      itemSortMode
    );
    const unmarkedText = visibleItems.filter((it) => !hasPhoto(it) && !isItemChecked(it));
    const markedText = sortCategoryItems(
      visibleItems.filter((it) => !hasPhoto(it) && isItemChecked(it)),
      itemSortMode
    );

    const wrapper = document.createElement("div");
    wrapper.className = "cat-card";

    const headerRow = document.createElement("div");
    headerRow.className = "cat-header-row";
    const h3 = document.createElement("h3");
    h3.className = "cat-title";
    h3.textContent = selectedCategoryFilter === "ALL" ? "All Photos Grid" : selectedCategoryFilter;
    const countSpan = document.createElement("span");
    countSpan.className = "cat-count";
    countSpan.textContent = `${unmarkedPhotos.length + markedPhotos.length} photos`;
    headerRow.appendChild(h3);
    headerRow.appendChild(countSpan);
    wrapper.appendChild(headerRow);

    if (unmarkedPhotos.length > 0) {
      wrapper.appendChild(
        buildPhotoGridElement(unmarkedPhotos, {
          showCategoryBadge: selectedCategoryFilter === "ALL",
          canToggle,
          canManage
        })
      );
    }

    const orderedText = [...unmarkedText, ...markedText];
    if (orderedText.length > 0) {
      const textHeader = document.createElement("div");
      textHeader.className = "marked-section-label";
      textHeader.textContent = `Items (${orderedText.length})`;
      wrapper.appendChild(textHeader);
      orderedText.forEach((item) => {
        wrapper.appendChild(
          buildTextItemRow(item, {
            canToggle,
            canManage,
            showCategoryTag: selectedCategoryFilter === "ALL"
          })
        );
      });
    }

    if (markedPhotos.length > 0) {
      const label = document.createElement("div");
      label.className = "marked-section-label";
      label.textContent = `Marked (${markedPhotos.length})`;
      wrapper.appendChild(label);
      wrapper.appendChild(
        buildPhotoGridElement(markedPhotos, {
          showCategoryBadge: selectedCategoryFilter === "ALL",
          canToggle,
          canManage
        })
      );
    }

    if (unmarkedPhotos.length === 0 && markedPhotos.length === 0 && orderedText.length === 0) {
      wrapper.innerHTML += '<p class="subtitle">No items in this category.</p>';
    }

    categoriesContainer.appendChild(wrapper);
    return;
  }

  const visibleCats = selectedCategoryFilter === "ALL"
    ? sortedCats
    : sortedCats.filter((c) => c === selectedCategoryFilter);

  visibleCats.forEach((cat) => {
    const catItems = sortCategoryItems(grouped.get(cat) || [], itemSortMode);
    const card = document.createElement("div");
    card.className = "cat-card";

    const headerRow = document.createElement("div");
    headerRow.className = "cat-header-row";
    const h3 = document.createElement("h3");
    h3.className = "cat-title";
    h3.textContent = cat;
    const actionsRight = document.createElement("div");
    actionsRight.className = "cat-header-actions";
    if (canManage && catItems.length >= 2) {
      const reorderBtn = document.createElement("button");
      reorderBtn.type = "button";
      reorderBtn.className = "btn-cat-reorder";
      reorderBtn.title = `Reorder or sort items in ${cat}`;
      reorderBtn.textContent = "⇅ Reorder";
      reorderBtn.addEventListener("click", () => openReorderCategoryModal(cat, catItems));
      actionsRight.appendChild(reorderBtn);
    }
    const countSpan = document.createElement("span");
    countSpan.className = "cat-count";
    countSpan.textContent = `${catItems.filter((it) => !isItemChecked(it)).length} pending • ${catItems.length}`;
    actionsRight.appendChild(countSpan);
    headerRow.appendChild(h3);
    headerRow.appendChild(actionsRight);
    card.appendChild(headerRow);

    const unmarkedPhotos = catItems.filter((it) => hasPhoto(it) && !isItemChecked(it));
    const unmarkedText = catItems.filter((it) => !hasPhoto(it) && !isItemChecked(it));
    const markedText = sortCategoryItems(
      catItems.filter((it) => !hasPhoto(it) && isItemChecked(it)),
      itemSortMode
    );
    const markedPhotos = sortCategoryItems(
      catItems.filter((it) => hasPhoto(it) && isItemChecked(it)),
      itemSortMode
    );

    if (unmarkedPhotos.length > 0) {
      card.appendChild(buildPhotoGridElement(unmarkedPhotos, { canToggle, canManage }));
    }

    const orderedText = [...unmarkedText, ...markedText];
    orderedText.forEach((item) => {
      card.appendChild(buildTextItemRow(item, { canToggle, canManage }));
    });

    if (markedPhotos.length > 0) {
      const label = document.createElement("div");
      label.className = "marked-section-label";
      label.textContent = `Marked (${markedPhotos.length})`;
      card.appendChild(label);
      card.appendChild(buildPhotoGridElement(markedPhotos, { canToggle, canManage }));
    }
    categoriesContainer.appendChild(card);
  });
}

function applyBoardData(code, boardData) {
  if (activeCode !== code) return;
  if (!boardData) {
    currentBoardData = null;
    boardTitle.textContent = `Checklist "${code}" not found`;
    boardMeta.textContent = "Ask the shop owner to share an updated Public Link from ShopKeep.";
    renderBoardSwitcher();
    refreshAccessUi();
    return;
  }
  currentBoardData = boardData;
  boardTitle.textContent = currentBoardData.title || "ShopKeep Checklist";
  saveBoardMetaLocal(code, currentBoardData);
  rememberBoardLocally(code, boardTitle.textContent);
  renderBoardSwitcher();
  refreshAccessUi();
}

function buildFallbackBoardMeta(code) {
  const localMeta = loadBoardMetaLocal(code);
  if (localMeta) return localMeta;
  const known = [...publicDirectoryBoards, ...ownedBoards, ...localKnownBoards]
    .find((b) => normalizeShareCode(b.shareCode) === code);
  if (!known) return null;
  return {
    shareCode: code,
    title: known.title || code,
    categories: [],
    hideItemName: true,
    isPublicEditable: false
  };
}

function isPermissionDeniedError(err) {
  const code = String(err?.code || "").toLowerCase();
  const msg = String(err?.message || "").toLowerCase();
  return (
    code.includes("permission-denied") ||
    msg.includes("missing or insufficient permissions") ||
    msg.includes("http 403")
  );
}

async function openBoard(rawCode, { forceServer = false } = {}) {
  let code = normalizeShareCode(rawCode);
  if (!code) return;

  if (code === PUBLIC_DEFAULT_DOC) {
    const defaultRef = doc(db, "shared_checklists", PUBLIC_DEFAULT_DOC);
    try {
      let defaultData = !forceServer ? loadPublicDirLocal() : null;
      if (!defaultData && !forceServer) {
        const defaultCacheSnap = await getDocFromCache(defaultRef).catch(() => null);
        if (defaultCacheSnap && defaultCacheSnap.exists()) {
          defaultData = defaultCacheSnap.data();
          savePublicDirLocal(defaultData);
        }
      }
      if (!defaultData || forceServer) {
        const defaultServerSnap = await getDoc(defaultRef);
        defaultData = defaultServerSnap && defaultServerSnap.exists() ? defaultServerSnap.data() : null;
        if (defaultData) savePublicDirLocal(defaultData);
      }
      const resolved = defaultData ? normalizeShareCode(defaultData.activeShareCode) : "";
      if (resolved && resolved !== PUBLIC_DEFAULT_DOC) {
        code = resolved;
      } else {
        boardSection.classList.add("hidden");
        emptyState.classList.remove("hidden");
        emptyTitle.textContent = "Waiting for Live Board...";
        emptyDesc.textContent = "Open ShopKeep -> Checklists -> tap \"Public Link\" once.";
        return;
      }
    } catch {
      subscribeToPublicDirectory(true, { bypassThrottle: forceServer });
      return;
    }
  }

  if (!forceServer && activeCode === code && ((unsubBoard && unsubItems) || openingCodeInFlight === code)) return;

  const seq = ++boardOpenSequence;
  openingCodeInFlight = code;
  activeCode = code;
  currentBoardData = null;
  latestItemsList = [];
  boardItemsMap = new Map();
  hasItemsLoadedForBoard = false;
  setLiveBadgeState(false, forceServer ? "REFRESHING..." : "LIVE SYNC");
  customAlbumOrder = loadCustomAlbumOrder(code);
  if (codeInput) codeInput.value = code;
  renderBoardSwitcher();

  if (unsubBoard) {
    unsubBoard();
    unsubBoard = null;
  }
  if (unsubItems) {
    unsubItems();
    unsubItems = null;
  }

  boardSection.classList.remove("hidden");
  emptyState.classList.add("hidden");
  if (retryLoadBtn) retryLoadBtn.classList.add("hidden");
  boardTitle.textContent = "Loading Live Checklist...";
  boardMeta.textContent = `Connecting to board ${code}...`;
  categoriesContainer.innerHTML = '<p class="subtitle">Loading items...</p>';

  try {
    const boardRef = doc(db, "shared_checklists", code);
    const itemsColRef = collection(db, "shared_checklists", code, "items");
    const wmKey = `items_${code}`;
    let watermark = getWebWatermark(wmKey);
    let reconcileInFlight = false;
    let deltaListenerGeneration = 0;

    const attachDeltaListener = (cutoffWm) => {
      if (unsubItems) {
        unsubItems();
        unsubItems = null;
      }
      const myGen = ++deltaListenerGeneration;
      const deltaQuery = query(itemsColRef, where("updatedAt", ">", cutoffWm));
      unsubItems = onSnapshot(
        deltaQuery,
        (snap) => {
          if (boardOpenSequence !== seq || activeCode !== code || deltaListenerGeneration !== myGen) return;
          setLiveBadgeState(false, "LIVE SYNC");
          if (snap.empty) {
            if (!hasItemsLoadedForBoard) {
              renderItems(Array.from(boardItemsMap.values()), { persistMirror: true });
            }
            return;
          }
          let maxSeen = watermark;
          snap.docs.forEach((docSnap) => {
            const item = { id: docSnap.id, ...docSnap.data() };
            if (isItemDeleted(item)) {
              boardItemsMap.delete(docSnap.id);
            } else {
              boardItemsMap.set(docSnap.id, item);
            }
            const ts = itemWatermarkTs(item);
            if (ts > maxSeen) maxSeen = ts;
          });
          if (maxSeen > watermark) {
            watermark = maxSeen;
            setWebWatermark(wmKey, watermark);
          }
          setWebKnownEmpty(wmKey, false);
          renderItems(Array.from(boardItemsMap.values()), { persistMirror: true });
        },
        (err) => {
          if (boardOpenSequence !== seq || activeCode !== code || deltaListenerGeneration !== myGen) return;
          if ((boardItemsMap.size > 0 || hasItemsLoadedForBoard || currentBoardData) && isQuotaOrOfflineError(err)) {
            setLiveBadgeState(true, "CACHED • QUOTA");
            renderItems(Array.from(boardItemsMap.values()), { persistMirror: false });
            return;
          }
          if (!hasItemsLoadedForBoard) {
            const friendly = isPermissionDeniedError(err)
              ? "Permission denied reading items for this checklist. Sign in with the board owner's Google account or refresh after the owner shares an updated link."
              : formatQuotaFriendlyError(err);
            setLiveBadgeState(true, isQuotaOrOfflineError(err) ? "QUOTA LIMIT" : "OFFLINE");
            categoriesContainer.innerHTML = `<p class="subtitle">${friendly}</p>`;
            if (isPermissionDeniedError(err) && signInBtn && !currentUser) {
              signInBtn.classList.remove("hidden");
            }
          }
        }
      );
    };

    const syncDeltaFromServer = async ({ reattachDelta = false } = {}) => {
      if (reconcileInFlight) return;
      reconcileInFlight = true;
      try {
        // Check board metadata first (1 read) to catch deletions/moves before choosing delta vs full sync
        const freshBoardSnap = await getDoc(boardRef);
        if (boardOpenSequence !== seq || activeCode !== code) return;
        const freshBoardData = freshBoardSnap && freshBoardSnap.exists() ? freshBoardSnap.data() : null;
        let serverRemovedAt = 0;
        if (freshBoardData) {
          applyBoardData(code, freshBoardData);
          serverRemovedAt = toMillis(freshBoardData.lastRemovedAt);
        }
        if (serverRemovedAt > getWebRemovedAt(code) || (boardItemsMap.size === 0 && !hasRawCachedDocs) || watermark <= 0) {
          const serverItemsSnap = await getDocs(itemsColRef);
          if (boardOpenSequence !== seq || activeCode !== code) return;
          if (serverRemovedAt > 0) setWebRemovedAt(code, serverRemovedAt);
          boardItemsMap.clear();
          let maxRawTs = 0;
          serverItemsSnap.docs.forEach((d) => {
            const item = { id: d.id, ...d.data() };
            const ts = itemWatermarkTs(item);
            if (ts > maxRawTs) maxRawTs = ts;
            if (!isItemDeleted(item)) {
              boardItemsMap.set(d.id, item);
            }
          });
          hasRawCachedDocs = !serverItemsSnap.empty;
          if (serverItemsSnap.empty) {
            watermark = 0;
            clearWebWatermark(wmKey);
            setWebKnownEmpty(wmKey, true);
          } else {
            watermark = maxRawTs || Date.now();
            setWebWatermark(wmKey, watermark);
            setWebKnownEmpty(wmKey, false);
          }
        } else {
          const deltaSnap = await getDocs(query(itemsColRef, where("updatedAt", ">", watermark)));
          if (boardOpenSequence !== seq || activeCode !== code) return;
          let maxSeen = watermark;
          deltaSnap.docs.forEach((d) => {
            const item = { id: d.id, ...d.data() };
            if (isItemDeleted(item)) {
              boardItemsMap.delete(d.id);
            } else {
              boardItemsMap.set(d.id, item);
            }
            const ts = itemWatermarkTs(item);
            if (ts > maxSeen) maxSeen = ts;
          });
          if (maxSeen > watermark) {
            watermark = maxSeen;
            setWebWatermark(wmKey, watermark);
          }
          if (deltaSnap.size > 0) {
            hasRawCachedDocs = true;
            setWebKnownEmpty(wmKey, false);
          }
        }
        await idbMirrorSet(`board_items_${code}`, Array.from(boardItemsMap.values()));
        setLiveBadgeState(false, "LIVE SYNC");
        renderItems(Array.from(boardItemsMap.values()), { persistMirror: true });
        if (reattachDelta) {
          attachDeltaListener(watermark);
        }
      } catch (err) {
        if (boardOpenSequence !== seq || activeCode !== code) return;
        if (boardItemsMap.size > 0 && isQuotaOrOfflineError(err)) {
          setLiveBadgeState(true, "CACHED • QUOTA");
          renderItems(Array.from(boardItemsMap.values()), { persistMirror: false });
        } else if (!hasItemsLoadedForBoard) {
          const friendly = isPermissionDeniedError(err)
            ? "Permission denied reading items for this checklist. Sign in with the board owner's Google account or refresh after the owner shares an updated link."
            : formatQuotaFriendlyError(err);
          setLiveBadgeState(true, isQuotaOrOfflineError(err) ? "QUOTA LIMIT" : "OFFLINE");
          categoriesContainer.innerHTML = `<p class="subtitle">${friendly}</p>`;
          if (isPermissionDeniedError(err) && signInBtn && !currentUser) {
            signInBtn.classList.remove("hidden");
          }
        }
      } finally {
        reconcileInFlight = false;
      }
    };

    // 1. Instant local cache bootstrap (0 server reads) — Firestore cache + localStorage/IndexedDB mirror
    try {
      const localMeta = loadBoardMetaLocal(code);
      if (localMeta) {
        applyBoardData(code, localMeta);
      }
      const cachedBoardSnap = await getDocFromCache(boardRef).catch(() => null);
      if (boardOpenSequence !== seq || activeCode !== code) return;
      if (cachedBoardSnap && cachedBoardSnap.exists()) {
        applyBoardData(code, cachedBoardSnap.data());
      } else if (!currentBoardData) {
        const fallbackMeta = buildFallbackBoardMeta(code);
        if (fallbackMeta) {
          currentBoardData = fallbackMeta;
          boardTitle.textContent = fallbackMeta.title || code;
          refreshAccessUi();
        }
      }
    } catch {
      // Ignore cache miss
    }

    let hasRawCachedDocs = false;
    let rawCacheMaxTs = 0;
    try {
      const [cachedItemsSnap, mirroredItems] = await Promise.all([
        getDocsFromCache(itemsColRef).catch(() => null),
        idbMirrorGet(`board_items_${code}`)
      ]);
      if (boardOpenSequence !== seq || activeCode !== code) return;
      if (Array.isArray(mirroredItems) && mirroredItems.length > 0) {
        mirroredItems.forEach((it) => {
          if (it && it.id) {
            const ts = itemWatermarkTs(it);
            if (ts > rawCacheMaxTs) rawCacheMaxTs = ts;
            if (!isItemDeleted(it)) boardItemsMap.set(it.id, it);
          }
        });
      }
      if (cachedItemsSnap && !cachedItemsSnap.empty) {
        hasRawCachedDocs = true;
        cachedItemsSnap.docs.forEach((d) => {
          const item = { id: d.id, ...d.data() };
          const ts = itemWatermarkTs(item);
          if (ts > rawCacheMaxTs) rawCacheMaxTs = ts;
          if (isItemDeleted(item)) {
            boardItemsMap.delete(d.id);
          } else {
            boardItemsMap.set(d.id, item);
          }
        });
      }
      if (boardItemsMap.size > 0) {
        renderItems(Array.from(boardItemsMap.values()), { persistMirror: false });
      }
    } catch {
      // Ignore cache miss
    }

    if (boardOpenSequence !== seq || activeCode !== code) return;

    // 2. Single board metadata listener (also auto-reconciles deletions/moves when lastRemovedAt advances)
    unsubBoard = onSnapshot(
      boardRef,
      (snap) => {
        if (boardOpenSequence !== seq || activeCode !== code) return;
        setLiveBadgeState(false, "LIVE SYNC");
        const data = snap.exists() ? snap.data() : null;
        applyBoardData(code, data);
        if (data && !snap.metadata?.fromCache) {
          const serverRemovedAt = toMillis(data.lastRemovedAt);
          if (serverRemovedAt > getWebRemovedAt(code)) {
            syncDeltaFromServer({ reattachDelta: true });
          }
        }
      },
      (err) => {
        if (boardOpenSequence !== seq || activeCode !== code) return;
        if (isQuotaOrOfflineError(err)) {
          if (!currentBoardData) {
            const fallbackMeta = buildFallbackBoardMeta(code);
            if (fallbackMeta) {
              currentBoardData = fallbackMeta;
              boardTitle.textContent = fallbackMeta.title || code;
              refreshAccessUi();
            }
          }
          if (currentBoardData || boardItemsMap.size > 0 || hasItemsLoadedForBoard) {
            setLiveBadgeState(true, "CACHED • QUOTA");
            renderItems(Array.from(boardItemsMap.values()), { persistMirror: false });
            return;
          }
        }
        if (!currentBoardData) {
          if (isPermissionDeniedError(err)) {
            boardTitle.textContent = "Permission Required";
            boardMeta.textContent = "Permission denied for this checklist link. Ask the owner to update Firestore rules or sign in with Google.";
            if (signInBtn && !currentUser) signInBtn.classList.remove("hidden");
          } else {
            boardTitle.textContent = isQuotaOrOfflineError(err)
              ? "Daily Cloud Read Limit Reached"
              : "Unable to connect to live board";
            boardMeta.textContent = formatQuotaFriendlyError(err);
          }
        }
      }
    );

    // 3. Reconcile from server on explicit Refresh, removal marker mismatch, or cold cache
    const knownEmpty = !forceServer && isWebKnownEmpty(wmKey);

    if (hasRawCachedDocs || boardItemsMap.size > 0) {
      if (rawCacheMaxTs > watermark) {
        watermark = rawCacheMaxTs;
        setWebWatermark(wmKey, watermark);
      } else if (watermark <= 0) {
        watermark = 1;
        setWebWatermark(wmKey, watermark);
      }
      setWebKnownEmpty(wmKey, false);
    }

    const boardRemovedAtKnown = toMillis(currentBoardData?.lastRemovedAt);
    const needsRemovalReconcile = boardRemovedAtKnown > getWebRemovedAt(code);

    if (forceServer || needsRemovalReconcile || (watermark <= 0 && !knownEmpty) || (boardItemsMap.size === 0 && !hasRawCachedDocs && !knownEmpty)) {
      await syncDeltaFromServer({ reattachDelta: false });
    }

    if (boardOpenSequence !== seq || activeCode !== code) return;

    // 4. Delta-only real-time listener (reads only newly added/edited/marked items)
    attachDeltaListener(watermark);
  } finally {
    if (openingCodeInFlight === code && boardOpenSequence === seq) {
      openingCodeInFlight = null;
    }
  }
}

if (renameBoardBtn) {
  renameBoardBtn.addEventListener("click", async () => {
    if (!activeCode || !canManageStock()) return;
    const currentTitle = String(currentBoardData?.title || boardTitle?.textContent || "").trim();
    const entered = window.prompt("Edit Live Board name:", currentTitle);
    if (entered === null) return;
    const nextTitle = entered.trim().slice(0, 120);
    if (!nextTitle || nextTitle === currentTitle) return;

    renameBoardBtn.disabled = true;
    try {
      const now = Date.now();
      await updateDoc(doc(db, "shared_checklists", activeCode), {
        title: nextTitle,
        updatedAt: now
      });
      if (currentBoardData) {
        currentBoardData = { ...currentBoardData, title: nextTitle, updatedAt: now };
        saveBoardMetaLocal(activeCode, currentBoardData);
      }
      if (boardTitle) boardTitle.textContent = nextTitle;
      rememberBoardLocally(activeCode, nextTitle);
      ownedBoards = ownedBoards.map((b) =>
        normalizeShareCode(b.shareCode) === activeCode ? { ...b, title: nextTitle } : b
      );
      if (currentUser?.uid) saveOwnedBoardsLocal(currentUser.uid, ownedBoards);
      publicDirectoryBoards = publicDirectoryBoards.map((b) =>
        normalizeShareCode(b.shareCode) === activeCode ? { ...b, title: nextTitle } : b
      );
      renderBoardSwitcher();

      try {
        const defaultRef = doc(db, "shared_checklists", PUBLIC_DEFAULT_DOC);
        const defaultSnap = await getDocFromCache(defaultRef).catch(() => getDoc(defaultRef));
        if (defaultSnap && defaultSnap.exists()) {
          const d = defaultSnap.data() || {};
          const updates = { updatedAt: now };
          if (normalizeShareCode(d.activeShareCode) === activeCode) {
            updates.title = nextTitle;
          }
          if (Array.isArray(d.boardsDirectory)) {
            updates.boardsDirectory = d.boardsDirectory.map((entry) =>
              normalizeShareCode(entry?.shareCode) === activeCode
                ? { ...entry, title: nextTitle }
                : entry
            );
          }
          await updateDoc(defaultRef, updates);
          savePublicDirLocal({ ...d, ...updates });
        }
      } catch {
        // Ignore if user is non-owner member on PUBLIC_DEFAULT
      }
    } catch (err) {
      alert("Could not rename Live Board: " + (err?.message || "Permission denied"));
    } finally {
      renameBoardBtn.disabled = false;
    }
  });
}

if (refreshBoardBtn) {
  refreshBoardBtn.addEventListener("click", () => {
    if (!activeCode) return;
    openBoard(activeCode, { forceServer: true });
    if (!unsubDefault) {
      subscribeToPublicDirectory(false, { bypassThrottle: false });
    }
    if (currentUser?.uid) {
      subscribeToOwnedBoards(currentUser.uid, { forceServer: false });
    }
  });
}

function handlePublicDirectoryData(data, autoOpenDefault) {
  if (!data) {
    publicDirectoryBoards = [];
    renderBoardSwitcher();
    if (autoOpenDefault && !activeCode) {
      boardSection.classList.add("hidden");
      emptyState.classList.remove("hidden");
      emptyTitle.textContent = "Public Checklist Not Published Yet";
      emptyDesc.textContent =
        "Open your ShopKeep Android app -> Checklists -> tap \"Public Link\" once. It will appear here automatically!";
    }
    return;
  }

  savePublicDirLocal(data);

  const dirRaw = Array.isArray(data.boardsDirectory) ? data.boardsDirectory : [];
  publicDirectoryBoards = dirRaw
    .filter((entry) => entry && entry.shareCode)
    .map((entry) => ({
      shareCode: normalizeShareCode(entry.shareCode),
      title: String(entry.title || "Shop Checklist").trim(),
      sortOrder: typeof entry.sortOrder === "number" ? entry.sortOrder : 0
    }));

  renderBoardSwitcher();

  const targetCode = normalizeShareCode(data.activeShareCode) ||
    (publicDirectoryBoards[0]?.shareCode || "");

  if (autoOpenDefault && !userSelectedBoardManually) {
    if (!targetCode) {
      if (!activeCode) {
        emptyTitle.textContent = "Waiting for Live Board...";
        emptyDesc.textContent = "Tap 'Public Link' in the ShopKeep app.";
      }
      return;
    }
    openBoard(targetCode);
  }
}

async function subscribeToPublicDirectory(autoOpenDefault = true, { bypassThrottle = false } = {}) {
  if (retryLoadBtn) retryLoadBtn.classList.add("hidden");
  if (unsubDefault) {
    unsubDefault();
    unsubDefault = null;
  }

  // 1. Synchronous localStorage bootstrap (0ms, 0 Firestore reads)
  const localDir = loadPublicDirLocal();
  if (localDir) {
    handlePublicDirectoryData(localDir, autoOpenDefault);
  }

  const defaultRef = doc(db, "shared_checklists", PUBLIC_DEFAULT_DOC);
  // 2. Firestore local cache bootstrap if localStorage had nothing
  if (!localDir) {
    const cachedSnap = await getDocFromCache(defaultRef).catch(() => null);
    if (cachedSnap && cachedSnap.exists()) {
      handlePublicDirectoryData(cachedSnap.data(), autoOpenDefault);
    }
  }

  const cachePopulated = Boolean(localDir || publicDirectoryBoards.length > 0 || activeCode);

  if (bypassThrottle) {
    try {
      const serverSnap = await getDoc(defaultRef);
      if (serverSnap.exists()) {
        handlePublicDirectoryData(serverSnap.data(), autoOpenDefault);
      } else if (!cachePopulated) {
        handlePublicDirectoryData(null, autoOpenDefault);
      }
    } catch {
      // Fall through to live listener fallback
    }
  }

  // 3. Keep real-time listener on PUBLIC_DEFAULT (1 read on load + live updates for board creations/renames)
  unsubDefault = onSnapshot(
    defaultRef,
    (snap) => {
      if (snap.exists()) {
        handlePublicDirectoryData(snap.data(), autoOpenDefault);
      } else if (!cachePopulated && !activeCode) {
        handlePublicDirectoryData(null, autoOpenDefault);
      }
    },
    async (err) => {
      if (isQuotaOrOfflineError(err)) {
        const fallbackCode = activeCode ||
          normalizeShareCode(localDir?.activeShareCode) ||
          publicDirectoryBoards[0]?.shareCode ||
          localKnownBoards[0]?.shareCode ||
          "";
        if (fallbackCode) {
          if (!activeCode && autoOpenDefault) {
            await openBoard(fallbackCode);
          }
          setLiveBadgeState(true, "CACHED • QUOTA");
          return;
        }
      }
      if (autoOpenDefault && !activeCode) {
        emptyTitle.textContent = isPermissionDeniedError(err)
          ? "Permission Required"
          : (isQuotaOrOfflineError(err) ? "Daily Cloud Read Limit Reached" : "Connection Issue");
        emptyDesc.textContent = isPermissionDeniedError(err)
          ? "Permission denied reading ShopKeep Live directory. Sign in with Google or ask the shop owner for a direct checklist link."
          : formatQuotaFriendlyError(err);
        if (isPermissionDeniedError(err) && signInBtn && !currentUser) signInBtn.classList.remove("hidden");
        if (retryLoadBtn) retryLoadBtn.classList.remove("hidden");
      }
    }
  );
}

if (retryLoadBtn) {
  retryLoadBtn.addEventListener("click", () => {
    emptyTitle.textContent = "Reconnecting...";
    emptyDesc.textContent = "Fetching ShopKeep Live boards...";
    retryLoadBtn.classList.add("hidden");
    const code = extractInitialShareCodeFromUrl();
    if (code) {
      openBoard(code, { forceServer: true });
      subscribeToPublicDirectory(false, { bypassThrottle: false });
    } else {
      subscribeToPublicDirectory(true, { bypassThrottle: false });
    }
  });
}

openCodeBtn.addEventListener("click", () => {
  const val = normalizeShareCode(codeInput.value);
  if (val) {
    userSelectedBoardManually = true;
    selectedCategoryFilter = "ALL";
    openBoard(val);
    try {
      const url = new URL(window.location.href);
      url.searchParams.set("checklist", val);
      window.history.replaceState(null, "", url.toString());
    } catch {
      // Ignore history errors
    }
  }
});

function compressImageToBase64(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = () => reject(new Error("Failed to read photo"));
    reader.onload = () => {
      const img = new Image();
      img.onerror = () => reject(new Error("Invalid image"));
      img.onload = () => {
        const maxDim = 720;
        const scale = Math.min(1, maxDim / Math.max(img.width, img.height));
        const w = Math.max(1, Math.round(img.width * scale));
        const h = Math.max(1, Math.round(img.height * scale));
        const canvas = document.createElement("canvas");
        canvas.width = w;
        canvas.height = h;
        const ctx = canvas.getContext("2d");
        ctx.drawImage(img, 0, 0, w, h);
        const dataUrl = canvas.toDataURL("image/jpeg", 0.74);
        resolve(dataUrl.split(",")[1] || "");
      };
      img.src = reader.result;
    };
    reader.readAsDataURL(file);
  });
}

if (attachPhotoBtn && itemPhotoInput) {
  attachPhotoBtn.addEventListener("click", () => itemPhotoInput.click());
  itemPhotoInput.addEventListener("change", async () => {
    const files = Array.from(itemPhotoInput.files || []);
    if (files.length === 0) return;
    try {
      const encoded = await Promise.all(
        files.map(async (f) => ({
          base64: await compressImageToBase64(f),
          name: (f.name || "").replace(/\.(jpe?g|png|webp|heic|heif|bmp|gif)$/i, "").trim()
        }))
      );
      draftPhotos = encoded.filter((entry) => entry.base64 && entry.base64.length > 0);
      if (draftPhotos.length > 0 && draftPhotoImg && draftPhotoPreview) {
        draftPhotoImg.src = `data:image/jpeg;base64,${draftPhotos[0].base64}`;
        if (draftPhotoLabel) {
          draftPhotoLabel.textContent =
            draftPhotos.length === 1
              ? (draftPhotos[0].name || "1 photo attached")
              : `${draftPhotos.length} photos ready to add`;
        }
        draftPhotoPreview.classList.remove("hidden");
      }
    } catch (err) {
      alert(err?.message || "Could not attach photo(s)");
    }
  });
}

if (clearDraftPhotoBtn) {
  clearDraftPhotoBtn.addEventListener("click", () => {
    draftPhotos = [];
    if (itemPhotoInput) itemPhotoInput.value = "";
    if (draftPhotoPreview) draftPhotoPreview.classList.add("hidden");
  });
}

function setLightboxScale(nextScale) {
  lightboxScale = Math.min(4, Math.max(1, Number(nextScale) || 1));
  if (lightboxImg) {
    lightboxImg.style.transform = `scale(${lightboxScale})`;
    lightboxImg.classList.toggle("zoomed", lightboxScale > 1.05);
  }
  if (zoomResetBtn) {
    zoomResetBtn.textContent = lightboxScale === 1 ? "1x" : `${lightboxScale.toFixed(1).replace(/\.0$/, "")}x`;
  }
}

function closeLightbox() {
  lightboxCurrentItemId = null;
  setLightboxScale(1);
  if (photoLightbox) photoLightbox.classList.add("hidden");
}

function openLightboxPreview({ src, srcs = null, title, fields = [], showMarkButton = false, historyItem = null }) {
  if (!photoLightbox || !lightboxImg || !lightboxTitle) return;
  setLightboxScale(1);
  const resolvedList = Array.isArray(srcs) && srcs.length > 0 ? srcs : (src ? [src] : []);
  lightboxImg.src = resolvedList[0] || src;
  renderLightboxThumbs(resolvedList);
  lightboxTitle.textContent = title || "Photo Preview";
  if (lightboxFields) {
    lightboxFields.innerHTML = "";
    fields
      .filter((entry) => String(entry[1] || "").trim() !== "")
      .forEach(([label, val]) => {
        const row = document.createElement("div");
        const strong = document.createElement("strong");
        strong.textContent = `${label}: `;
        row.appendChild(strong);
        row.appendChild(document.createTextNode(String(val)));
        lightboxFields.appendChild(row);
      });
    if (historyItem) {
      renderLightboxPiecesHistory(lightboxFields, {
        item: historyItem,
        canManage: false
      });
    }
  }
  if (toggleLightboxBtn && !showMarkButton) {
    toggleLightboxBtn.classList.add("hidden");
    if (editLightboxBtn) editLightboxBtn.classList.add("hidden");
  }
  photoLightbox.classList.remove("hidden");
}

if (editLightboxBtn) {
  editLightboxBtn.addEventListener("click", () => {
    if (!canManageStock() || !lightboxCurrentItemId) return;
    const matchItem = latestItemsList.find((it) => it.id === lightboxCurrentItemId);
    if (!matchItem) return;
    closeLightbox();
    openEditItemModal(matchItem);
  });
}

if (zoomInBtn) zoomInBtn.addEventListener("click", () => setLightboxScale(lightboxScale + 0.5));
if (zoomOutBtn) zoomOutBtn.addEventListener("click", () => setLightboxScale(lightboxScale - 0.5));
if (zoomResetBtn) zoomResetBtn.addEventListener("click", () => setLightboxScale(1));
if (lightboxImg) {
  lightboxImg.addEventListener("click", () => {
    setLightboxScale(lightboxScale > 1.1 ? 1 : 2.2);
  });
}

if (toggleLightboxBtn && photoLightbox) {
  toggleLightboxBtn.addEventListener("click", async () => {
    if (!canToggleChecklist() || !activeCode || !lightboxCurrentItemId) return;
    const matchItem = latestItemsList.find((it) => it.id === lightboxCurrentItemId);
    if (!matchItem) return;
    const prevChecked = isItemChecked(matchItem);
    const nextChecked = !prevChecked;
    const now = nextMonotonicTimestamp(activeCode, matchItem);
    toggleLightboxBtn.disabled = true;
    updateLocalItemCheckedState(lightboxCurrentItemId, nextChecked, now);
    toggleLightboxBtn.textContent = nextChecked ? "Unmark" : "Mark";
    try {
      await updateDoc(doc(db, "shared_checklists", activeCode, "items", lightboxCurrentItemId), {
        isChecked: nextChecked,
        updatedAt: now
      });
    } catch (err) {
      updateLocalItemCheckedState(lightboxCurrentItemId, prevChecked, matchItem.updatedAt || 0);
      toggleLightboxBtn.textContent = prevChecked ? "Unmark" : "Mark";
      alert("Could not update photo note: " + (err?.message || "Permission denied"));
    } finally {
      toggleLightboxBtn.disabled = false;
    }
  });
}

if (closeLightboxBtn && photoLightbox) {
  closeLightboxBtn.addEventListener("click", closeLightbox);
  photoLightbox.addEventListener("click", (e) => {
    if (e.target === photoLightbox) closeLightbox();
  });
}

function parseDisplayDateToIso(rawDate) {
  const trimmed = String(rawDate || "").trim();
  if (!trimmed) return "";
  if (/^\d{4}-\d{2}-\d{2}$/.test(trimmed)) return trimmed;
  const parsed = new Date(trimmed);
  if (Number.isNaN(parsed.getTime())) return "";
  const yyyy = parsed.getFullYear();
  const mm = String(parsed.getMonth() + 1).padStart(2, "0");
  const dd = String(parsed.getDate()).padStart(2, "0");
  return `${yyyy}-${mm}-${dd}`;
}

function syncEditPhotoPreview(src) {
  if (!editPhotoPreviewImg || !editRemovePhotoBtn) return;
  if (src) {
    editPhotoPreviewImg.src = src;
    editPhotoPreviewImg.classList.remove("hidden");
    editRemovePhotoBtn.classList.remove("hidden");
  } else {
    editPhotoPreviewImg.src = "";
    editPhotoPreviewImg.classList.add("hidden");
    editRemovePhotoBtn.classList.add("hidden");
  }
}

function closeEditItemModal() {
  closeActiveComboMenu();
  editingItemRecord = null;
  editingDraftPhotoBase64 = "";
  editingPhotoChanged = false;
  if (editItemPhotoInput) editItemPhotoInput.value = "";
  if (editItemModal) editItemModal.classList.add("hidden");
}

function openEditItemModal(item) {
  if (!editItemModal || !item || !canManageStock()) return;
  editingItemRecord = item;
  editingDraftPhotoBase64 = String(item.imageBase64 || "");
  editingPhotoChanged = false;
  if (editItemPhotoInput) editItemPhotoInput.value = "";

  const setVal = (id, val) => {
    const el = document.getElementById(id);
    if (el) el.value = String(val || "");
  };
  const hideName = isBoardHideName();
  const editTitleEl = document.getElementById("editItemTitleInput");
  const editSharedEl = document.getElementById("editItemSharedNameInput");
  if (editTitleEl) editTitleEl.classList.toggle("hidden", hideName);
  if (editSharedEl) {
    editSharedEl.placeholder = hideName ? "1. Shared Name" : "Shared Name (for Shared Board)";
  }
  setVal("editItemTitleInput", item.title || "");
  setVal("editItemSharedNameInput", item.sharedName || "");
  setVal("editItemPartyInput", item.partyName || "");
  setVal("editItemPriceInput", item.price || "");
  setVal("editItemCatInput", item.category || "Supplies");
  setVal("editItemTagsInput", item.tags || "");
  setVal("editItemNotesInput", item.notes || "");
  setVal("editItemQtyInput", item.quantity || "");
  setVal("editItemPiecesLeftInput", item.piecesLeft || "");
  setVal("editItemPiecesDateInput", parseDisplayDateToIso(item.piecesLeftDate || ""));

  syncEditPhotoPreview(resolvePhotoSrc(item));
  editItemModal.classList.remove("hidden");
}

if (editReplacePhotoBtn && editItemPhotoInput) {
  editReplacePhotoBtn.addEventListener("click", () => editItemPhotoInput.click());
  editItemPhotoInput.addEventListener("change", async () => {
    const file = editItemPhotoInput.files && editItemPhotoInput.files[0];
    if (!file) return;
    try {
      const b64 = await compressImageToBase64(file);
      if (b64) {
        editingDraftPhotoBase64 = b64;
        editingPhotoChanged = true;
        syncEditPhotoPreview(`data:image/jpeg;base64,${b64}`);
      }
    } catch (err) {
      alert(err?.message || "Could not load photo");
    }
  });
}

if (editRemovePhotoBtn) {
  editRemovePhotoBtn.addEventListener("click", () => {
    editingDraftPhotoBase64 = "";
    editingPhotoChanged = true;
    if (editItemPhotoInput) editItemPhotoInput.value = "";
    syncEditPhotoPreview("");
  });
}

if (closeEditModalBtn) closeEditModalBtn.addEventListener("click", closeEditItemModal);
if (cancelEditItemBtn) cancelEditItemBtn.addEventListener("click", closeEditItemModal);
if (editItemModal) {
  editItemModal.addEventListener("click", (e) => {
    if (e.target === editItemModal) closeEditItemModal();
  });
}

if (editItemForm) {
  editItemForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!canManageStock() || !activeCode || !editingItemRecord) return;
    const item = editingItemRecord;
    const hideName = isBoardHideName();
    const rawTitle = (document.getElementById("editItemTitleInput")?.value || "").trim().slice(0, 200);
    const rawSharedName = (document.getElementById("editItemSharedNameInput")?.value || "").trim().slice(0, 200);
    const hasImg = editingPhotoChanged ? Boolean(editingDraftPhotoBase64) : hasPhoto(item);
    const title = hideName
      ? (String(item.title || "").trim().slice(0, 200) || (hasImg ? "Photo Note" : (rawSharedName || "Stock Item")))
      : (rawTitle || (hasImg ? "Photo Note" : rawSharedName));
    if (!hideName && !title) {
      alert("Please enter an item name.");
      return;
    }
    if (hideName && !rawSharedName && !hasImg && !String(item.title || "").trim()) {
      alert("Please enter a Shared Name.");
      return;
    }

    const partyName = (document.getElementById("editItemPartyInput")?.value || "").trim();
    const price = (document.getElementById("editItemPriceInput")?.value || "").trim();
    const category = ((document.getElementById("editItemCatInput")?.value || "").trim() || "Supplies").slice(0, 100);
    const tags = (document.getElementById("editItemTagsInput")?.value || "").trim();
    const notes = (document.getElementById("editItemNotesInput")?.value || "").trim();
    const quantity = (document.getElementById("editItemQtyInput")?.value || "").trim();
    const newPiecesLeft = (document.getElementById("editItemPiecesLeftInput")?.value || "").trim();
    const rawDateInput = (document.getElementById("editItemPiecesDateInput")?.value || "").trim();
    const existingDateIso = parseDisplayDateToIso(item.piecesLeftDate || "");
    const newPiecesLeftDate = rawDateInput
      ? (rawDateInput === existingDateIso && item.piecesLeftDate ? item.piecesLeftDate : formatStockDateDisplay(rawDateInput))
      : (newPiecesLeft && newPiecesLeft !== String(item.piecesLeft || "").trim() ? formatStockDateDisplay(formatTodayIsoDate()) : "");

    let nextHistory = resolvePiecesLeftHistory(item);
    const piecesChanged = newPiecesLeft !== String(item.piecesLeft || "").trim() ||
      newPiecesLeftDate !== formatStockDateDisplay(item.piecesLeftDate || "");
    if (piecesChanged && (newPiecesLeft || newPiecesLeftDate)) {
      const entryId = crypto.randomUUID ? crypto.randomUUID() : `hist_${Date.now()}`;
      nextHistory = [...nextHistory, {
        id: entryId,
        date: newPiecesLeftDate || formatStockDateDisplay(formatTodayIsoDate()),
        piecesLeft: newPiecesLeft,
        recordedAt: Date.now()
      }];
    }

    const now = nextMonotonicTimestamp(activeCode, item);
    const patch = {
      title,
      sharedName: rawSharedName,
      partyName,
      price,
      category,
      tags,
      notes,
      quantity,
      piecesLeft: newPiecesLeft,
      piecesLeftDate: newPiecesLeftDate,
      piecesLeftHistory: nextHistory,
      updatedAt: now
    };
    if (editingPhotoChanged) {
      patch.imageBase64 = editingDraftPhotoBase64;
      if (!editingDraftPhotoBase64 && item.imageUrl) {
        patch.imageUrl = "";
      }
    }

    if (saveEditItemBtn) saveEditItemBtn.disabled = true;
    try {
      await updateDoc(doc(db, "shared_checklists", activeCode, "items", item.id), patch);
      rememberSubmittedMetaOptions({ partyName, category, tags });
      latestItemsList = latestItemsList.map((it) => (it.id === item.id ? { ...it, ...patch } : it));
      renderItems(latestItemsList);
      closeEditItemModal();
    } catch (err) {
      alert("Could not save changes: " + (err?.message || "Permission denied"));
    } finally {
      if (saveEditItemBtn) saveEditItemBtn.disabled = false;
    }
  });
}

const itemPiecesLeftInputEl = document.getElementById("itemPiecesLeftInput");
const itemPiecesDateInputEl = document.getElementById("itemPiecesDateInput");
if (itemPiecesLeftInputEl && itemPiecesDateInputEl) {
  itemPiecesLeftInputEl.addEventListener("input", () => {
    if (itemPiecesLeftInputEl.value.trim() && !itemPiecesDateInputEl.value) {
      const now = new Date();
      const yyyy = now.getFullYear();
      const mm = String(now.getMonth() + 1).padStart(2, "0");
      const dd = String(now.getDate()).padStart(2, "0");
      itemPiecesDateInputEl.value = `${yyyy}-${mm}-${dd}`;
    }
  });
}

addItemForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  if (!canManageStock() || !activeCode) return;
  const hideName = isBoardHideName();
  const rawTitle = (document.getElementById("itemTitleInput")?.value || "").trim().slice(0, 200);
  const rawSharedName = (document.getElementById("itemSharedNameInput")?.value || "").trim().slice(0, 200);
  const partyName = (document.getElementById("itemPartyInput")?.value || "").trim();
  const price = (document.getElementById("itemPriceInput")?.value || "").trim();
  const quantity = document.getElementById("itemQtyInput").value.trim();
  const category = (document.getElementById("itemCatInput").value.trim() || "Supplies").slice(0, 100);
  const tags = (document.getElementById("itemTagsInput")?.value || "").trim();
  const notes = (document.getElementById("itemNotesInput")?.value || "").trim();
  const piecesLeft = (document.getElementById("itemPiecesLeftInput")?.value || "").trim();
  const rawPiecesDate = (document.getElementById("itemPiecesDateInput")?.value || "").trim();
  const piecesLeftDate = formatStockDateDisplay(rawPiecesDate || (piecesLeft ? formatTodayIsoDate() : ""));
  if (!rawTitle && !rawSharedName && draftPhotos.length === 0) return;

  const baseTime = nextMonotonicTimestamp(activeCode);
  const maxExistingOrder = latestItemsList
    .filter((it) => (it.category || "Supplies").trim().toLowerCase() === category.toLowerCase())
    .reduce((maxVal, it) => Math.max(maxVal, typeof it.orderIndex === "number" ? it.orderIndex : 0), 0);
  const initialHistory = (piecesLeft || piecesLeftDate)
    ? [{
        id: crypto.randomUUID ? crypto.randomUUID() : `hist_${baseTime}`,
        date: piecesLeftDate,
        piecesLeft,
        recordedAt: baseTime
      }]
    : [];
  try {
    if (draftPhotos.length > 0) {
      const id = crypto.randomUUID ? crypto.randomUUID() : `item_${baseTime}_${Math.random().toString(36).slice(2, 8)}`;
      const fallbackTitle = (draftPhotos[0].name || "").trim() || "Photo Note";
      const resolvedTitle = hideName
        ? "Photo Note"
        : ((rawTitle || rawSharedName || fallbackTitle).trim().slice(0, 200) || "Photo Note");
      await setDoc(doc(db, "shared_checklists", activeCode, "items", id), {
        title: resolvedTitle,
        sharedName: rawSharedName,
        partyName,
        price,
        quantity,
        category,
        tags,
        notes,
        piecesLeft,
        piecesLeftDate,
        piecesLeftHistory: initialHistory,
        isChecked: false,
        imageBase64: draftPhotos[0].base64,
        extraImagesBase64: draftPhotos.slice(1).map((p) => p.base64),
        orderIndex: maxExistingOrder > 0 ? maxExistingOrder + 1 : 0,
        addedByUid: currentUser ? currentUser.uid : "public",
        addedByName: currentUser ? (currentUser.displayName || "Collaborator") : "Public Visitor",
        createdAt: baseTime,
        updatedAt: baseTime
      });
    } else {
      const id = crypto.randomUUID ? crypto.randomUUID() : `item_${baseTime}_${Math.random().toString(36).slice(2, 8)}`;
      const resolvedTitle = hideName
        ? (rawSharedName || "Stock Item")
        : (rawTitle || rawSharedName || "Stock Item");
      await setDoc(doc(db, "shared_checklists", activeCode, "items", id), {
        title: resolvedTitle,
        sharedName: rawSharedName,
        partyName,
        price,
        quantity,
        category,
        tags,
        notes,
        piecesLeft,
        piecesLeftDate,
        piecesLeftHistory: initialHistory,
        isChecked: false,
        imageBase64: "",
        orderIndex: maxExistingOrder > 0 ? maxExistingOrder + 1 : 0,
        addedByUid: currentUser ? currentUser.uid : "public",
        addedByName: currentUser ? (currentUser.displayName || "Collaborator") : "Public Visitor",
        createdAt: baseTime,
        updatedAt: baseTime
      });
    }
    rememberSubmittedMetaOptions({ partyName, category, tags });
    closeActiveComboMenu();
    ["itemTitleInput", "itemSharedNameInput", "itemPartyInput", "itemPriceInput", "itemTagsInput", "itemNotesInput", "itemQtyInput", "itemPiecesLeftInput", "itemPiecesDateInput"].forEach((id) => {
      const el = document.getElementById(id);
      if (el) el.value = "";
    });
    draftPhotos = [];
    if (itemPhotoInput) itemPhotoInput.value = "";
    if (draftPhotoPreview) draftPhotoPreview.classList.add("hidden");
  } catch (err) {
    const codeStr = String(err?.code || "").toLowerCase();
    if (codeStr.includes("permission-denied")) {
      alert("Could not add item(s): Permission denied. Please sign in with the board owner's Google account (or a member account).");
    } else {
      alert("Could not add item(s): " + (err?.message || "Permission denied"));
    }
  }
});

function extractInitialShareCodeFromUrl() {
  const params = new URLSearchParams(window.location.search);
  const direct = normalizeShareCode(params.get("checklist") || params.get("board") || "");
  if (direct && direct !== PUBLIC_DEFAULT_DOC) return direct;
  const pathMatch = window.location.pathname.match(/\/checklist\/([^/?#]+)/i);
  if (pathMatch && pathMatch[1]) {
    const seg = normalizeShareCode(pathMatch[1]);
    if (seg && seg !== PUBLIC_DEFAULT_DOC) return seg;
  }
  return "";
}

function extractInitialBillsCodeFromUrl() {
  const params = new URLSearchParams(window.location.search);
  let direct = normalizeShareCode(params.get("bills") || params.get("billShare") || "");
  if (!direct) {
    for (const [k, v] of params.entries()) {
      const lowerKey = String(k || "").toLowerCase();
      if (lowerKey === "bills" || lowerKey === "billshare") {
        direct = normalizeShareCode(v);
        if (direct) break;
      }
    }
  }
  if (direct) return direct;

  const pathMatch = window.location.pathname.match(/\/bills\/([^/?#]+)/i);
  if (pathMatch && pathMatch[1]) {
    const seg = normalizeShareCode(pathMatch[1]);
    if (seg) return seg;
  }

  const hashMatch = String(window.location.hash || "").match(/(?:bills|billShare)=([^&#]+)/i);
  if (hashMatch && hashMatch[1]) {
    const seg = normalizeShareCode(decodeURIComponent(hashMatch[1]));
    if (seg) return seg;
  }
  return "";
}

function formatTodayIsoDate() {
  const now = new Date();
  const yyyy = now.getFullYear();
  const mm = String(now.getMonth() + 1).padStart(2, "0");
  const dd = String(now.getDate()).padStart(2, "0");
  return `${yyyy}-${mm}-${dd}`;
}

function formatStockDateDisplay(rawDate) {
  const trimmed = String(rawDate || "").trim();
  if (!trimmed) return "";
  const isoMatch = trimmed.match(/^(\d{4})-(\d{2})-(\d{2})$/);
  if (isoMatch) {
    const months = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];
    const monthIdx = Number(isoMatch[2]) - 1;
    const monthName = months[monthIdx] || isoMatch[2];
    return `${isoMatch[3]} ${monthName} ${isoMatch[1]}`;
  }
  return trimmed;
}

function formatPiecesLeftSummary(piecesLeft, piecesLeftDate) {
  const qty = String(piecesLeft || "").trim();
  const date = formatStockDateDisplay(piecesLeftDate);
  if (qty && date) return `Left: ${qty} (${date})`;
  if (qty) return `Left: ${qty}`;
  if (date) return `Date: ${date}`;
  return "";
}

function resolvePiecesLeftHistory(item) {
  const rawList = Array.isArray(item?.piecesLeftHistory) ? item.piecesLeftHistory : [];
  const clean = rawList
    .filter((e) => e && (String(e.date || "").trim() || String(e.piecesLeft || "").trim()))
    .map((e, idx) => ({
      id: String(e.id || `entry_${idx}_${Number(e.recordedAt || 0)}`),
      date: formatStockDateDisplay(String(e.date || "").trim()),
      piecesLeft: String(e.piecesLeft || "").trim(),
      recordedAt: Number(e.recordedAt || 0)
    }));
  if (clean.length > 0) return clean;
  const legacyPieces = String(item?.piecesLeft || "").trim();
  const legacyDate = formatStockDateDisplay(String(item?.piecesLeftDate || "").trim());
  if (!legacyPieces && !legacyDate) return [];
  return [{
    id: "legacy_initial",
    date: legacyDate || formatStockDateDisplay(formatTodayIsoDate()),
    piecesLeft: legacyPieces,
    recordedAt: Number(item?.updatedAt || Date.now())
  }];
}

function renderLightboxPiecesHistory(container, { item, canManage = false, onSaveHistory = null }) {
  if (!container) return;
  const entries = resolvePiecesLeftHistory(item);
  if (entries.length === 0 && !canManage) return;

  const section = document.createElement("div");
  section.className = "pieces-history-section";

  const header = document.createElement("div");
  header.className = "pieces-history-header";
  header.textContent = `Pieces Left History (${entries.length})`;
  section.appendChild(header);

  let editingEntryId = null;

  if (entries.length > 0) {
    const tbl = document.createElement("table");
    tbl.className = "pieces-history-table";
    const thead = document.createElement("thead");
    const hRow = document.createElement("tr");
    const thDate = document.createElement("th");
    thDate.textContent = "Date";
    const thCount = document.createElement("th");
    thCount.textContent = "Pieces Left";
    hRow.appendChild(thDate);
    hRow.appendChild(thCount);
    if (canManage && onSaveHistory) {
      const thAct = document.createElement("th");
      thAct.textContent = "Edit";
      hRow.appendChild(thAct);
    }
    thead.appendChild(hRow);
    tbl.appendChild(thead);

    const tbody = document.createElement("tbody");
    entries.forEach((entry) => {
      const tr = document.createElement("tr");
      const tdDate = document.createElement("td");
      tdDate.textContent = entry.date || "—";
      const tdCount = document.createElement("td");
      tdCount.textContent = entry.piecesLeft || "—";
      tr.appendChild(tdDate);
      tr.appendChild(tdCount);

      if (canManage && onSaveHistory) {
        const tdAct = document.createElement("td");
        const actWrap = document.createElement("div");
        actWrap.className = "pieces-row-actions";

        const editBtn = document.createElement("button");
        editBtn.type = "button";
        editBtn.className = "btn-tiny";
        editBtn.textContent = "Edit";
        editBtn.addEventListener("click", () => {
          editingEntryId = entry.id;
          dateInput.value = entry.date;
          countInput.value = entry.piecesLeft;
          saveBtn.textContent = "Save Row";
          cancelBtn.classList.remove("hidden");
        });

        const delBtn = document.createElement("button");
        delBtn.type = "button";
        delBtn.className = "btn-tiny danger";
        delBtn.textContent = "×";
        delBtn.title = "Delete entry";
        delBtn.addEventListener("click", async () => {
          const next = entries.filter((e) => e.id !== entry.id);
          const latest = next[next.length - 1];
          try {
            await onSaveHistory(next, latest ? latest.piecesLeft : "", latest ? latest.date : "");
          } catch (err) {
            alert("Could not delete entry: " + (err?.message || "Permission denied"));
          }
        });

        actWrap.appendChild(editBtn);
        actWrap.appendChild(delBtn);
        tdAct.appendChild(actWrap);
        tr.appendChild(tdAct);
      }

      tbody.appendChild(tr);
    });
    tbl.appendChild(tbody);
    section.appendChild(tbl);
  }

  let dateInput;
  let countInput;
  let saveBtn;
  let cancelBtn;

  if (canManage && onSaveHistory) {
    const form = document.createElement("form");
    form.className = "pieces-history-form";

    dateInput = document.createElement("input");
    dateInput.type = "text";
    dateInput.placeholder = "Date (e.g. 05/11/2026)";
    dateInput.value = formatStockDateDisplay(formatTodayIsoDate());

    countInput = document.createElement("input");
    countInput.type = "text";
    countInput.placeholder = "Pieces left (e.g. 20)";

    saveBtn = document.createElement("button");
    saveBtn.type = "submit";
    saveBtn.className = "btn-tiny";
    saveBtn.textContent = "+ Add Entry";

    cancelBtn = document.createElement("button");
    cancelBtn.type = "button";
    cancelBtn.className = "btn-tiny hidden";
    cancelBtn.textContent = "Cancel";
    cancelBtn.addEventListener("click", () => {
      editingEntryId = null;
      dateInput.value = formatStockDateDisplay(formatTodayIsoDate());
      countInput.value = "";
      saveBtn.textContent = "+ Add Entry";
      cancelBtn.classList.add("hidden");
    });

    form.addEventListener("submit", async (e) => {
      e.preventDefault();
      const d = formatStockDateDisplay(dateInput.value.trim()) || formatStockDateDisplay(formatTodayIsoDate());
      const p = countInput.value.trim();
      if (!d && !p) return;
      let next;
      if (editingEntryId) {
        next = entries.map((en) => (en.id === editingEntryId ? { ...en, date: d, piecesLeft: p } : en));
      } else {
        const newId = crypto.randomUUID ? crypto.randomUUID() : `hist_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`;
        next = [...entries, { id: newId, date: d, piecesLeft: p, recordedAt: Date.now() }];
      }
      const latest = next[next.length - 1];
      saveBtn.disabled = true;
      try {
        await onSaveHistory(next, latest ? latest.piecesLeft : "", latest ? latest.date : "");
      } catch (err) {
        alert("Could not save entry: " + (err?.message || "Permission denied"));
      } finally {
        saveBtn.disabled = false;
      }
    });

    form.appendChild(dateInput);
    form.appendChild(countInput);
    form.appendChild(saveBtn);
    form.appendChild(cancelBtn);
    section.appendChild(form);
  }

  container.appendChild(section);
}

function resolveBillPhotoSrc(base64OrUrl) {
  const raw = String(base64OrUrl || "").trim();
  if (!raw) return "";
  if (raw.startsWith("https://") || raw.startsWith("http://") || raw.startsWith("data:image/")) return raw;
  if (raw.startsWith("data:") || raw.includes("://")) return "";
  return `data:image/jpeg;base64,${raw}`;
}

function showBillsAuthState({
  badgeText,
  isDenied = false,
  title,
  desc,
  showSignIn = false,
  showRedirect = false,
  showSwitch = false,
  showRetry = false,
  showOpenApp = false
}) {
  if (privateBillsSection) privateBillsSection.classList.add("hidden");
  if (privateBillsAuthCard) privateBillsAuthCard.classList.remove("hidden");
  if (billsAuthBadge) {
    billsAuthBadge.textContent = badgeText;
    billsAuthBadge.classList.toggle("denied", Boolean(isDenied));
  }
  if (billsAuthTitle) billsAuthTitle.textContent = title;
  if (billsAuthDesc) billsAuthDesc.textContent = desc;
  if (billsSignInBtn) billsSignInBtn.classList.toggle("hidden", !showSignIn);
  if (billsRedirectSignInBtn) billsRedirectSignInBtn.classList.toggle("hidden", !showRedirect);
  if (billsSwitchAccountBtn) billsSwitchAccountBtn.classList.toggle("hidden", !showSwitch);
  if (billsRetryBtn) billsRetryBtn.classList.toggle("hidden", !showRetry);
  if (billsOpenAppBtn) {
    if (activeBillsCode) {
      billsOpenAppBtn.href = `shopkeep://bills/${encodeURIComponent(activeBillsCode)}`;
    }
    billsOpenAppBtn.classList.toggle("hidden", !showOpenApp || !activeBillsCode);
  }
}

function renderSharedBillsCategoryChips() {
  if (!billsCategoryFilterBar) return;
  const cats = Array.from(
    new Set(
      currentBillsList
        .map((b) => String(b.category || "Suits").trim() || "Suits")
        .filter(Boolean)
    )
  ).sort(compareCategoriesNatural);

  if (cats.length <= 1) {
    billsCategoryFilterBar.classList.add("hidden");
    billsCategoryFilterBar.innerHTML = "";
    billsCategoryFilter = "All";
    return;
  }
  if (billsCategoryFilter !== "All" && !cats.includes(billsCategoryFilter)) {
    billsCategoryFilter = "All";
  }

  billsCategoryFilterBar.classList.remove("hidden");
  billsCategoryFilterBar.innerHTML = "";

  const allChip = document.createElement("button");
  allChip.type = "button";
  allChip.className = `cat-chip ${billsCategoryFilter === "All" ? "active" : ""}`;
  allChip.textContent = `All (${currentBillsList.length})`;
  allChip.addEventListener("click", () => {
    billsCategoryFilter = "All";
    renderSharedBills();
  });
  billsCategoryFilterBar.appendChild(allChip);

  cats.forEach((cat) => {
    const count = currentBillsList.filter((b) => (String(b.category || "Suits").trim() || "Suits") === cat).length;
    const chip = document.createElement("button");
    chip.type = "button";
    chip.className = `cat-chip ${billsCategoryFilter === cat ? "active" : ""}`;
    chip.textContent = `${cat} (${count})`;
    chip.addEventListener("click", () => {
      billsCategoryFilter = cat;
      renderSharedBills();
    });
    billsCategoryFilterBar.appendChild(chip);
  });
}

function buildSharedBillCard(bill) {
  const articles = currentArticlesByBillId.get(bill.id) || [];
  const card = document.createElement("article");
  card.className = `bill-card ${articles.length === 0 ? "no-articles" : ""}`;

  const mainCol = document.createElement("div");
  mainCol.className = "bill-main-col";

  const pillsRow = document.createElement("div");
  pillsRow.className = "bill-pills-row";
  const catPill = document.createElement("span");
  catPill.className = "bill-pill";
  catPill.textContent = String(bill.category || "Suits").trim() || "Suits";
  pillsRow.appendChild(catPill);

  if (String(bill.partyName || "").trim()) {
    const partyPill = document.createElement("span");
    partyPill.className = "bill-pill party";
    partyPill.textContent = String(bill.partyName).trim();
    pillsRow.appendChild(partyPill);
  }
  if (String(bill.totalAmount || "").trim()) {
    const amtPill = document.createElement("span");
    amtPill.className = "bill-pill amount";
    amtPill.textContent = `₹${String(bill.totalAmount).trim()}`;
    pillsRow.appendChild(amtPill);
  }
  mainCol.appendChild(pillsRow);

  const titleEl = document.createElement("h3");
  titleEl.className = "bill-title";
  titleEl.textContent = String(bill.title || bill.partyName || "Shop Bill").trim();
  mainCol.appendChild(titleEl);

  const details = [];
  if (bill.billNumber) details.push(`Bill #${bill.billNumber}`);
  if (bill.billDate) details.push(bill.billDate);
  if (bill.tags) details.push(`#${bill.tags}`);
  if (bill.notes) details.push(bill.notes);
  if (details.length > 0) {
    const metaEl = document.createElement("div");
    metaEl.className = "bill-meta-line";
    metaEl.textContent = details.join(" • ");
    mainCol.appendChild(metaEl);
  }

  const billSrc = resolveBillPhotoSrc(bill.billImageBase64);
  if (billSrc) {
    const billPhotoCard = document.createElement("div");
    billPhotoCard.className = "bill-photo-card";

    const photoWrap = document.createElement("div");
    photoWrap.className = "bill-photo-wrap";
    const img = document.createElement("img");
    img.src = billSrc;
    img.alt = titleEl.textContent;
    img.loading = "lazy";
    photoWrap.appendChild(img);

    const hint = document.createElement("span");
    hint.className = "bill-zoom-hint";
    hint.textContent = "Tap to zoom";
    photoWrap.appendChild(hint);

    photoWrap.addEventListener("click", () => {
      openLightboxPreview({
        src: billSrc,
        title: titleEl.textContent,
        fields: [
          ["Category", bill.category || "Suits"],
          ["Party", bill.partyName || ""],
          ["Bill No", bill.billNumber || ""],
          ["Date", bill.billDate || ""],
          ["Total", bill.totalAmount ? `₹${bill.totalAmount}` : ""],
          ["Tags", bill.tags || ""],
          ["Notes", bill.notes || ""]
        ],
        showMarkButton: false
      });
    });
    billPhotoCard.appendChild(photoWrap);

    const billFooter = document.createElement("div");
    billFooter.className = "bill-photo-footer";
    const footerMetrics = [
      bill.category ? `Cat: ${String(bill.category).trim()}` : "",
      bill.partyName ? `Party: ${String(bill.partyName).trim()}` : "",
      bill.billNumber ? `Bill #${String(bill.billNumber).trim()}` : "",
      bill.billDate ? String(bill.billDate).trim() : "",
      bill.totalAmount ? `Amount: ₹${String(bill.totalAmount).trim()}` : ""
    ].filter(Boolean);
    const hasBillFooterBody = footerMetrics.length > 0 || Boolean(bill.tags) || Boolean(bill.notes);

    const billFooterHead = document.createElement("div");
    billFooterHead.className = "footer-head";
    const footerHeader = document.createElement("strong");
    footerHeader.className = "footer-head-label";
    footerHeader.textContent = titleEl.textContent;
    billFooterHead.appendChild(footerHeader);

    let billFooterToggleBtn = null;
    if (hasBillFooterBody) {
      billFooterToggleBtn = document.createElement("button");
      billFooterToggleBtn.type = "button";
      billFooterToggleBtn.className = "footer-toggle-btn";
      billFooterToggleBtn.title = "Collapse or expand bill footer";
      billFooterToggleBtn.setAttribute("aria-expanded", "true");
      billFooterToggleBtn.textContent = "▴";
      billFooterHead.appendChild(billFooterToggleBtn);
    }
    billFooter.appendChild(billFooterHead);

    if (hasBillFooterBody) {
      const billFooterBody = document.createElement("div");
      billFooterBody.className = "footer-body";
      if (footerMetrics.length > 0) {
        const mLine = document.createElement("span");
        mLine.textContent = footerMetrics.join(" • ");
        billFooterBody.appendChild(mLine);
      }
      if (bill.tags) {
        const tLine = document.createElement("span");
        tLine.className = "photo-note-tags";
        tLine.textContent = `#${String(bill.tags).trim()}`;
        billFooterBody.appendChild(tLine);
      }
      if (bill.notes) {
        const nLine = document.createElement("span");
        nLine.className = "photo-note-notes";
        nLine.textContent = String(bill.notes).trim();
        billFooterBody.appendChild(nLine);
      }
      billFooter.appendChild(billFooterBody);
      billFooterHead.addEventListener("click", (e) => {
        e.stopPropagation();
        const nextCollapsed = !billFooter.classList.contains("collapsed");
        billFooter.classList.toggle("collapsed", nextCollapsed);
        billFooterToggleBtn.textContent = nextCollapsed ? "▾" : "▴";
        billFooterToggleBtn.setAttribute("aria-expanded", String(!nextCollapsed));
      });
    }
    billPhotoCard.appendChild(billFooter);
    mainCol.appendChild(billPhotoCard);
  }

  card.appendChild(mainCol);

  if (articles.length > 0) {
    const articlesCol = document.createElement("div");
    articlesCol.className = "bill-articles-col";

    const heading = document.createElement("div");
    heading.className = "bill-articles-heading";
    heading.textContent = `Articles (${articles.length})`;
    articlesCol.appendChild(heading);

    const rail = document.createElement("div");
    rail.className = "bill-articles-rail";

    articles.forEach((art, idx) => {
      const artSrcs = [
        resolveBillPhotoSrc(art.imageBase64),
        ...(Array.isArray(art.extraImagesBase64) ? art.extraImagesBase64.map(resolveBillPhotoSrc) : [])
      ].filter(Boolean);
      const artSrc = artSrcs[0] || "";
      const chip = document.createElement("div");
      chip.className = "bill-article-chip";
      chip.setAttribute("role", "button");
      chip.tabIndex = 0;

      if (artSrc) {
        const thumb = document.createElement("img");
        thumb.src = artSrc;
        thumb.alt = art.title || `Article ${idx + 1}`;
        thumb.loading = "lazy";
        chip.appendChild(thumb);
      }

      const info = document.createElement("div");
      info.className = "bill-article-info";

      const artCat = String(art.category || "").trim();
      const artParty = String(art.partyName || "").trim();
      const subParts = [];
      if (art.quantity) subParts.push(`Qty: ${art.quantity}`);
      if (art.price) subParts.push(`Price: ${art.price}`);
      const piecesSummary = formatPiecesLeftSummary(art.piecesLeft, art.piecesLeftDate);
      const hasArtBody = Boolean(artCat || artParty || subParts.length > 0 || piecesSummary || art.tags || art.notes);

      const artHead = document.createElement("div");
      artHead.className = "footer-head";
      const artTitle = document.createElement("span");
      artTitle.className = "bill-article-title footer-head-label";
      const countSuffix = artSrcs.length > 1 ? ` (${artSrcs.length} photos)` : "";
      artTitle.textContent = `${art.title || `Article ${idx + 1}`}${countSuffix}`;
      artHead.appendChild(artTitle);

      let artToggleBtn = null;
      if (hasArtBody) {
        artToggleBtn = document.createElement("button");
        artToggleBtn.type = "button";
        artToggleBtn.className = "footer-toggle-btn";
        artToggleBtn.title = "Collapse or expand article footer";
        artToggleBtn.setAttribute("aria-expanded", "true");
        artToggleBtn.textContent = "▴";
        artHead.appendChild(artToggleBtn);
      }
      info.appendChild(artHead);

      if (hasArtBody) {
        const artBody = document.createElement("div");
        artBody.className = "footer-body";

        if (artCat || artParty) {
          const badges = document.createElement("div");
          badges.className = "photo-note-badges";
          if (artCat) {
            const c = document.createElement("span");
            c.className = "photo-note-badge";
            c.textContent = artCat;
            badges.appendChild(c);
          }
          if (artParty) {
            const p = document.createElement("span");
            p.className = "photo-note-badge party";
            p.textContent = `Party: ${artParty}`;
            badges.appendChild(p);
          }
          artBody.appendChild(badges);
        }

        if (subParts.length > 0) {
          const sub = document.createElement("span");
          sub.className = "bill-article-sub";
          sub.textContent = subParts.join(" • ");
          artBody.appendChild(sub);
        }

        if (piecesSummary) {
          const piecesEl = document.createElement("span");
          piecesEl.className = "bill-article-sub";
          piecesEl.textContent = piecesSummary;
          artBody.appendChild(piecesEl);
        }

        if (art.tags) {
          const tagsEl = document.createElement("span");
          tagsEl.className = "photo-note-tags";
          tagsEl.textContent = `#${String(art.tags).trim()}`;
          artBody.appendChild(tagsEl);
        }

        if (art.notes) {
          const notesEl = document.createElement("span");
          notesEl.className = "photo-note-notes";
          notesEl.textContent = String(art.notes).trim();
          artBody.appendChild(notesEl);
        }

        info.appendChild(artBody);
        artHead.addEventListener("click", (e) => {
          e.stopPropagation();
          const nextCollapsed = !info.classList.contains("collapsed");
          info.classList.toggle("collapsed", nextCollapsed);
          artToggleBtn.textContent = nextCollapsed ? "▾" : "▴";
          artToggleBtn.setAttribute("aria-expanded", String(!nextCollapsed));
        });
      }

      chip.appendChild(info);
      chip.addEventListener("click", () => {
        if (!artSrc) return;
        openLightboxPreview({
          src: artSrc,
          srcs: artSrcs,
          title: art.title || `Article ${idx + 1}`,
          fields: [
            ["1. Name", art.title || ""],
            ["2. Party Name", art.partyName || bill.partyName || ""],
            ["Qty", art.quantity || ""],
            ["3. Price", art.price || ""],
            ["5. Category", art.category || bill.category || ""],
            ["6. Tags", art.tags || ""],
            ["7. Notes", art.notes || ""],
            ["Pieces Left", art.piecesLeft || ""],
            ["Stock Date", formatStockDateDisplay(art.piecesLeftDate || "")]
          ],
          showMarkButton: false,
          historyItem: art
        });
      });
      rail.appendChild(chip);
    });

    articlesCol.appendChild(rail);
    card.appendChild(articlesCol);
  }

  return card;
}

function renderSharedBills() {
  if (!billsContainer) return;
  renderSharedBillsCategoryChips();

  const totalArticles = Array.from(currentArticlesByBillId.values()).reduce((sum, list) => sum + list.length, 0);
  if (billsBoardTitle) {
    billsBoardTitle.textContent = (currentBillsLink && currentBillsLink.title) || "Shared Bills";
  }
  if (billsBoardMeta) {
    const ownerLabel = (currentBillsLink && (currentBillsLink.ownerName || currentBillsLink.ownerEmail)) || "Shop Owner";
    billsBoardMeta.textContent = `${currentBillsList.length} bills • ${totalArticles} articles • Shared by ${ownerLabel} • Read-only`;
  }
  if (billsClubByPartyBtn) {
    billsClubByPartyBtn.classList.toggle("active", billsClubByParty);
    billsClubByPartyBtn.textContent = `Club by Party: ${billsClubByParty ? "ON" : "OFF"}`;
  }

  const visibleBills = billsCategoryFilter === "All"
    ? currentBillsList
    : currentBillsList.filter((b) => (String(b.category || "Suits").trim() || "Suits") === billsCategoryFilter);

  billsContainer.innerHTML = "";
  if (visibleBills.length === 0) {
    billsContainer.innerHTML = '<p class="subtitle">No bills match the selected category.</p>';
    return;
  }

  if (billsClubByParty) {
    const grouped = new Map();
    visibleBills.forEach((b) => {
      const party = String(b.partyName || "").trim() || "Unassigned Party";
      if (!grouped.has(party)) grouped.set(party, []);
      grouped.get(party).push(b);
    });

    const sortedParties = Array.from(grouped.keys()).sort((a, b) => {
      if (a === "Unassigned Party") return 1;
      if (b === "Unassigned Party") return -1;
      return a.localeCompare(b, undefined, { sensitivity: "base" });
    });

    sortedParties.forEach((party) => {
      const groupList = grouped.get(party) || [];
      const groupEl = document.createElement("div");
      groupEl.className = "party-club-group";

      const header = document.createElement("div");
      header.className = "party-club-header";
      const nameSpan = document.createElement("span");
      nameSpan.className = "party-club-name";
      nameSpan.textContent = party;
      const countSpan = document.createElement("span");
      countSpan.className = "party-club-count";
      countSpan.textContent = `${groupList.length} bill${groupList.length === 1 ? "" : "s"}`;
      header.appendChild(nameSpan);
      header.appendChild(countSpan);
      groupEl.appendChild(header);

      groupList.forEach((bill) => groupEl.appendChild(buildSharedBillCard(bill)));
      billsContainer.appendChild(groupEl);
    });
  } else {
    visibleBills.forEach((bill) => billsContainer.appendChild(buildSharedBillCard(bill)));
  }
}

async function loadPrivateSharedBills(code) {
  if (!code) return;
  if (boardSwitcherCard) boardSwitcherCard.classList.add("hidden");
  if (boardSection) boardSection.classList.add("hidden");
  if (emptyState) emptyState.classList.add("hidden");
  if (switchBoardDetails) switchBoardDetails.classList.add("hidden");
  if (signInBtn) signInBtn.classList.add("hidden");

  if (!currentUser) {
    if (signOutBtn) signOutBtn.classList.add("hidden");
    if (accessBadge) {
      accessBadge.textContent = "Private Google Email Access";
      accessBadge.classList.add("restricted");
    }
    showBillsAuthState({
      badgeText: `Private Bills Link • ${code}`,
      title: "Sign in with Google to View Bills",
      desc: "Only Google email addresses explicitly allowed by the shop owner can open this Bills link.",
      showSignIn: true,
      showRedirect: false,
      showSwitch: false,
      showRetry: false,
      showOpenApp: true
    });
    return;
  }

  const userEmail = String(currentUser.email || "").trim().toLowerCase();
  if (signOutBtn) signOutBtn.classList.remove("hidden");
  if (accessBadge) {
    accessBadge.textContent = userEmail || currentUser.displayName || "Signed In";
    accessBadge.classList.remove("restricted");
  }

  if (!userEmail || currentUser.emailVerified === false) {
    showBillsAuthState({
      badgeText: `Unverified Account • ${userEmail || "No Email"}`,
      isDenied: true,
      title: "Verified Google Email Required",
      desc: "Please sign in with a verified Google account whose email address was added by the shop owner.",
      showSignIn: false,
      showSwitch: true,
      showRetry: false
    });
    return;
  }

  showBillsAuthState({
    badgeText: `Verifying ${userEmail}...`,
    title: "Checking Access...",
    desc: "Confirming your email authorization and loading shared bills.",
    showSignIn: false,
    showSwitch: false,
    showRetry: false
  });

  const billsMirrorKey = `private_bills_${code}_${userEmail}`;
  try {
    const linkRef = doc(db, "shared_bills", code);
    let linkSnap = null;
    let mirroredFallback = null;
    let isCachedQuotaMode = false;
    try {
      linkSnap = await getDoc(linkRef);
    } catch (err) {
      if (isQuotaOrOfflineError(err)) {
        linkSnap = await getDocFromCache(linkRef).catch(() => null);
        if (!linkSnap) {
          mirroredFallback = await idbMirrorGet(billsMirrorKey);
        }
        if (mirroredFallback && mirroredFallback.linkData) {
          isCachedQuotaMode = true;
        } else if (!linkSnap) {
          throw err;
        }
      } else {
        throw err;
      }
    }

    if (mirroredFallback && mirroredFallback.linkData) {
      const bills = Array.isArray(mirroredFallback.bills) ? mirroredFallback.bills : [];
      const articlesArr = Array.isArray(mirroredFallback.articles) ? mirroredFallback.articles : [];
      const articlesMap = new Map();
      articlesArr.forEach((art) => {
        const bId = String(art?.billId || "").trim();
        if (!bId) return;
        if (!articlesMap.has(bId)) articlesMap.set(bId, []);
        articlesMap.get(bId).push(art);
      });
      currentBillsLink = mirroredFallback.linkData;
      currentBillsList = bills;
      currentArticlesByBillId = articlesMap;
      if (privateBillsAuthCard) privateBillsAuthCard.classList.add("hidden");
      if (privateBillsSection) privateBillsSection.classList.remove("hidden");
      renderSharedBills();
      if (billsBoardMeta && isCachedQuotaMode) {
        billsBoardMeta.textContent = `${billsBoardMeta.textContent} • Cached offline (daily quota reached — resets 1:30 PM IST)`;
      }
      return;
    }

    if (!linkSnap.exists()) {
      showBillsAuthState({
        badgeText: `Not Found • ${code}`,
        isDenied: true,
        title: "Shared Bills Link Not Found",
        desc: "This Bills link may have been deleted or revoked by the shop owner.",
        showSignIn: false,
        showSwitch: true,
        showRetry: true
      });
      return;
    }

    const linkData = { id: linkSnap.id, ...linkSnap.data() };
    const isOwner = linkData.ownerId === currentUser.uid;
    const billsQuery = isOwner
      ? query(collection(db, "shared_bills", code, "bills"), where("ownerId", "==", currentUser.uid))
      : query(collection(db, "shared_bills", code, "bills"), where("allowedEmails", "array-contains", userEmail));
    const articlesQuery = isOwner
      ? query(collection(db, "shared_bills", code, "articles"), where("ownerId", "==", currentUser.uid))
      : query(collection(db, "shared_bills", code, "articles"), where("allowedEmails", "array-contains", userEmail));

    const billsWmKey = `bills_${code}_${userEmail}`;
    const linkUpdatedAt = Number(linkData.updatedAt || 0);
    const cachedTs = getWebWatermark(billsWmKey);
    let billsSnap = null;
    let articlesSnap = null;
    let billsRawList = null;
    let articlesRawList = null;

    if (linkUpdatedAt > 0 && cachedTs === linkUpdatedAt) {
      const [cBills, cArticles] = await Promise.all([
        getDocsFromCache(billsQuery).catch(() => null),
        getDocsFromCache(articlesQuery).catch(() => null)
      ]);
      if (cBills && cArticles && (!cBills.empty || isWebKnownEmpty(billsWmKey))) {
        billsSnap = cBills;
        articlesSnap = cArticles;
      } else {
        const mirrored = await idbMirrorGet(billsMirrorKey);
        if (mirrored && Number(mirrored.updatedAt || 0) === linkUpdatedAt) {
          billsRawList = Array.isArray(mirrored.bills) ? mirrored.bills : [];
          articlesRawList = Array.isArray(mirrored.articles) ? mirrored.articles : [];
        }
      }
    }

    if (!billsSnap && !billsRawList) {
      try {
        [billsSnap, articlesSnap] = await Promise.all([getDocs(billsQuery), getDocs(articlesQuery)]);
        if (linkUpdatedAt > 0) {
          setWebWatermark(billsWmKey, linkUpdatedAt);
          setWebKnownEmpty(billsWmKey, billsSnap.empty);
        }
      } catch (err) {
        if (isQuotaOrOfflineError(err)) {
          const [cBills, cArticles, mirrored] = await Promise.all([
            getDocsFromCache(billsQuery).catch(() => null),
            getDocsFromCache(articlesQuery).catch(() => null),
            idbMirrorGet(billsMirrorKey)
          ]);
          if (cBills && cArticles && !cBills.empty) {
            billsSnap = cBills;
            articlesSnap = cArticles;
            isCachedQuotaMode = true;
          } else if (mirrored && Array.isArray(mirrored.bills)) {
            billsRawList = mirrored.bills;
            articlesRawList = Array.isArray(mirrored.articles) ? mirrored.articles : [];
            isCachedQuotaMode = true;
          } else {
            throw err;
          }
        } else {
          throw err;
        }
      }
    }
    const bills = [];
    if (billsRawList) {
      billsRawList.forEach((b) => bills.push(b));
    } else {
      billsSnap.forEach((docSnap) => bills.push({ id: docSnap.id, ...docSnap.data() }));
    }
    bills.sort((a, b) => {
      const cmp = compareCategoriesNatural(a.title || "", b.title || "");
      return cmp !== 0 ? cmp : toMillis(b.createdAt) - toMillis(a.createdAt);
    });

    const flatArticles = [];
    const articlesMap = new Map();
    if (articlesRawList) {
      articlesRawList.forEach((art) => {
        flatArticles.push(art);
        const bId = String(art?.billId || "").trim();
        if (!bId) return;
        if (!articlesMap.has(bId)) articlesMap.set(bId, []);
        articlesMap.get(bId).push(art);
      });
    } else {
      articlesSnap.forEach((docSnap) => {
        const art = { id: docSnap.id, ...docSnap.data() };
        flatArticles.push(art);
        const bId = String(art.billId || "").trim();
        if (!bId) return;
        if (!articlesMap.has(bId)) articlesMap.set(bId, []);
        articlesMap.get(bId).push(art);
      });
    }
    articlesMap.forEach((list) => {
      list.sort((a, b) => {
        const cmp = compareCategoriesNatural(a.title || "", b.title || "");
        if (cmp !== 0) return cmp;
        const orderA = Number(a.sortOrder) > 0 ? Number(a.sortOrder) : Number.MAX_SAFE_INTEGER;
        const orderB = Number(b.sortOrder) > 0 ? Number(b.sortOrder) : Number.MAX_SAFE_INTEGER;
        if (orderA !== orderB) return orderA - orderB;
        return toMillis(a.createdAt) - toMillis(b.createdAt);
      });
    });

    if (!isCachedQuotaMode) {
      idbMirrorSet(billsMirrorKey, {
        updatedAt: linkUpdatedAt,
        linkData,
        bills,
        articles: flatArticles
      });
    }

    currentBillsLink = linkData;
    currentBillsList = bills;
    currentArticlesByBillId = articlesMap;

    if (privateBillsAuthCard) privateBillsAuthCard.classList.add("hidden");
    if (privateBillsSection) privateBillsSection.classList.remove("hidden");
    renderSharedBills();
    if (billsBoardMeta && isCachedQuotaMode) {
      billsBoardMeta.textContent = `${billsBoardMeta.textContent} • Cached offline (daily quota reached — resets 1:30 PM IST)`;
    }
  } catch (err) {
    if (isPermissionDeniedError(err)) {
      showBillsAuthState({
        badgeText: `Access Denied for ${userEmail}`,
        isDenied: true,
        title: `Access Denied for ${userEmail}`,
        desc: "Your Google email is not on the allowed list for this Bills link (or the link was deleted). Ask the shop owner to add your email, or switch Google account.",
        showSignIn: false,
        showSwitch: true,
        showRetry: false
      });
    } else {
      showBillsAuthState({
        badgeText: isQuotaOrOfflineError(err) ? "Daily Quota Reached" : "Connection Issue",
        isDenied: true,
        title: isQuotaOrOfflineError(err) ? "Daily Cloud Read Limit Reached" : "Unable to Load Shared Bills",
        desc: formatQuotaFriendlyError(err),
        showSignIn: false,
        showSwitch: true,
        showRetry: true
      });
    }
  }
}

if (billsClubByPartyBtn) {
  billsClubByPartyBtn.addEventListener("click", () => {
    billsClubByParty = !billsClubByParty;
    renderSharedBills();
  });
}
if (billsRefreshBtn) {
  billsRefreshBtn.addEventListener("click", () => {
    if (activeBillsCode) {
      const userEmail = String(currentUser?.email || "").trim().toLowerCase();
      clearWebWatermark(`bills_${activeBillsCode}_${userEmail}`);
      loadPrivateSharedBills(activeBillsCode);
    }
  });
}
if (billsRetryBtn) {
  billsRetryBtn.addEventListener("click", () => {
    if (activeBillsCode) loadPrivateSharedBills(activeBillsCode);
  });
}

function closeReorderCategoryModal() {
  reorderCategoryName = "";
  reorderDraftItems = [];
  if (reorderItemsListEl) reorderItemsListEl.innerHTML = "";
  if (reorderItemsModal) reorderItemsModal.classList.add("hidden");
}

function renderReorderModalRows() {
  if (!reorderItemsListEl) return;
  reorderItemsListEl.innerHTML = "";
  reorderDraftItems.forEach((item, idx) => {
    const row = document.createElement("div");
    row.className = "reorder-item-row";

    const badge = document.createElement("span");
    badge.className = "reorder-index-badge";
    badge.textContent = String(idx + 1);
    row.appendChild(badge);

    const displayTitle = resolveSharedItemTitle(item);
    if (hasPhoto(item)) {
      const img = document.createElement("img");
      img.className = "reorder-thumb";
      img.src = withImageKitThumb(resolvePhotoSrc(item), 160, 72);
      img.alt = displayTitle;
      row.appendChild(img);
    }

    const meta = document.createElement("div");
    meta.className = "reorder-item-meta";
    const titleEl = document.createElement("div");
    titleEl.className = "reorder-item-title";
    titleEl.textContent = displayTitle || `Item ${idx + 1}`;
    meta.appendChild(titleEl);
    const subParts = [];
    if (item.price) subParts.push(`Price: ${item.price}`);
    if (item.quantity) subParts.push(item.quantity);
    if (item.piecesLeft) subParts.push(`Left: ${item.piecesLeft}`);
    if (isItemChecked(item)) subParts.push("Marked");
    if (subParts.length > 0) {
      const subEl = document.createElement("div");
      subEl.className = "reorder-item-sub";
      subEl.textContent = subParts.join(" • ");
      meta.appendChild(subEl);
    }
    row.appendChild(meta);

    const arrows = document.createElement("div");
    arrows.className = "reorder-arrows";

    const upBtn = document.createElement("button");
    upBtn.type = "button";
    upBtn.className = "btn-mini";
    upBtn.textContent = "↑";
    upBtn.title = "Move up";
    upBtn.disabled = idx === 0;
    upBtn.addEventListener("click", () => {
      if (idx === 0) return;
      const moved = reorderDraftItems.splice(idx, 1)[0];
      reorderDraftItems.splice(idx - 1, 0, moved);
      renderReorderModalRows();
    });

    const downBtn = document.createElement("button");
    downBtn.type = "button";
    downBtn.className = "btn-mini";
    downBtn.textContent = "↓";
    downBtn.title = "Move down";
    downBtn.disabled = idx === reorderDraftItems.length - 1;
    downBtn.addEventListener("click", () => {
      if (idx >= reorderDraftItems.length - 1) return;
      const moved = reorderDraftItems.splice(idx, 1)[0];
      reorderDraftItems.splice(idx + 1, 0, moved);
      renderReorderModalRows();
    });

    arrows.appendChild(upBtn);
    arrows.appendChild(downBtn);
    row.appendChild(arrows);
    reorderItemsListEl.appendChild(row);
  });
}

function openReorderCategoryModal(catName, catItems) {
  if (!reorderItemsModal || !canManageStock()) return;
  reorderCategoryName = catName;
  reorderDraftItems = [...catItems];
  if (reorderModalTitle) {
    reorderModalTitle.textContent = `Reorder & Sort • ${catName}`;
  }
  renderReorderModalRows();
  reorderItemsModal.classList.remove("hidden");
}

if (reorderItemsModal) {
  reorderItemsModal.querySelectorAll("[data-quicksort]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const mode = btn.getAttribute("data-quicksort") || "asc";
      reorderDraftItems = sortCategoryItems(reorderDraftItems, mode);
      renderReorderModalRows();
    });
  });
  reorderItemsModal.addEventListener("click", (e) => {
    if (e.target === reorderItemsModal) closeReorderCategoryModal();
  });
}
if (closeReorderModalBtn) closeReorderModalBtn.addEventListener("click", closeReorderCategoryModal);
if (cancelReorderBtn) cancelReorderBtn.addEventListener("click", closeReorderCategoryModal);

if (saveReorderBtn) {
  saveReorderBtn.addEventListener("click", async () => {
    if (!canManageStock() || !activeCode || reorderDraftItems.length === 0) return;
    const now = nextMonotonicTimestamp(activeCode);
    const orderById = new Map();
    reorderDraftItems.forEach((item, idx) => orderById.set(item.id, idx + 1));

    saveReorderBtn.disabled = true;
    try {
      for (let i = 0; i < reorderDraftItems.length; i += 350) {
        const chunk = reorderDraftItems.slice(i, i + 350);
        const batch = writeBatch(db);
        chunk.forEach((item) => {
          batch.update(doc(db, "shared_checklists", activeCode, "items", item.id), {
            orderIndex: orderById.get(item.id),
            updatedAt: now
          });
        });
        await batch.commit();
      }
      await updateDoc(doc(db, "shared_checklists", activeCode), { updatedAt: now }).catch(() => {});
      itemSortMode = "saved";
      saveItemSortMode("saved");
      if (itemSortSelect) itemSortSelect.value = "saved";
      latestItemsList = latestItemsList.map((it) => {
        const nextOrder = orderById.get(it.id);
        return nextOrder ? { ...it, orderIndex: nextOrder, updatedAt: now } : it;
      });
      renderItems(latestItemsList);
      closeReorderCategoryModal();
    } catch (err) {
      alert("Could not save item order: " + (err?.message || "Permission denied"));
    } finally {
      saveReorderBtn.disabled = false;
    }
  });
}

function closeReorderAlbumsModal() {
  reorderDraftAlbums = [];
  reorderAlbumsGroupedMap = new Map();
  if (reorderAlbumsListEl) reorderAlbumsListEl.innerHTML = "";
  if (reorderAlbumsModal) reorderAlbumsModal.classList.add("hidden");
}

function renderReorderAlbumRows() {
  if (!reorderAlbumsListEl) return;
  reorderAlbumsListEl.innerHTML = "";
  reorderDraftAlbums.forEach((catName, idx) => {
    const catItems = reorderAlbumsGroupedMap.get(catName) || [];
    const pendingCount = catItems.filter((it) => !isItemChecked(it)).length;
    const photoItem = catItems.find(hasPhoto);

    const row = document.createElement("div");
    row.className = "reorder-item-row";

    const badge = document.createElement("span");
    badge.className = "reorder-index-badge";
    badge.textContent = String(idx + 1);
    row.appendChild(badge);

    if (photoItem) {
      const thumbSrc = withImageKitThumb(resolveAllPhotoSrcs(photoItem)[0] || resolvePhotoSrc(photoItem), 160, 72);
      if (thumbSrc) {
        const img = document.createElement("img");
        img.className = "reorder-thumb";
        img.src = thumbSrc;
        img.alt = catName;
        row.appendChild(img);
      }
    }

    const meta = document.createElement("div");
    meta.className = "reorder-item-meta";
    const titleEl = document.createElement("div");
    titleEl.className = "reorder-item-title";
    titleEl.textContent = catName;
    meta.appendChild(titleEl);

    const subEl = document.createElement("div");
    subEl.className = "reorder-item-sub";
    const photoCount = catItems.filter(hasPhoto).length;
    subEl.textContent = `${pendingCount} pending • ${catItems.length} items (${photoCount} photos)`;
    meta.appendChild(subEl);
    row.appendChild(meta);

    const arrows = document.createElement("div");
    arrows.className = "reorder-arrows";

    const upBtn = document.createElement("button");
    upBtn.type = "button";
    upBtn.className = "btn-mini";
    upBtn.textContent = "↑";
    upBtn.title = "Move album up";
    upBtn.disabled = idx === 0;
    upBtn.addEventListener("click", () => {
      if (idx === 0) return;
      const moved = reorderDraftAlbums.splice(idx, 1)[0];
      reorderDraftAlbums.splice(idx - 1, 0, moved);
      renderReorderAlbumRows();
    });

    const downBtn = document.createElement("button");
    downBtn.type = "button";
    downBtn.className = "btn-mini";
    downBtn.textContent = "↓";
    downBtn.title = "Move album down";
    downBtn.disabled = idx === reorderDraftAlbums.length - 1;
    downBtn.addEventListener("click", () => {
      if (idx >= reorderDraftAlbums.length - 1) return;
      const moved = reorderDraftAlbums.splice(idx, 1)[0];
      reorderDraftAlbums.splice(idx + 1, 0, moved);
      renderReorderAlbumRows();
    });

    arrows.appendChild(upBtn);
    arrows.appendChild(downBtn);
    row.appendChild(arrows);
    reorderAlbumsListEl.appendChild(row);
  });
}

function openReorderAlbumsModal(groupedMap, currentSortedCats) {
  if (!reorderAlbumsModal || !currentSortedCats || currentSortedCats.length === 0) return;
  reorderAlbumsGroupedMap = new Map(groupedMap);
  reorderDraftAlbums = [...currentSortedCats];
  if (reorderAlbumsHint) {
    reorderAlbumsHint.textContent = canManageStock()
      ? "Drag order with ↑ / ↓ or quick sort. Saving updates this board's album order for everyone."
      : "Use quick sort or ↑ / ↓ to arrange checklist albums in your browser.";
  }
  if (saveReorderAlbumsBtn) {
    saveReorderAlbumsBtn.textContent = canManageStock() ? "Save Album Order" : "Apply Album Order";
  }
  renderReorderAlbumRows();
  reorderAlbumsModal.classList.remove("hidden");
}

if (reorderAlbumsModal) {
  reorderAlbumsModal.querySelectorAll("[data-album-quicksort]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const mode = btn.getAttribute("data-album-quicksort") || "asc";
      reorderDraftAlbums = sortCategoryNames(reorderDraftAlbums, reorderAlbumsGroupedMap, mode);
      renderReorderAlbumRows();
    });
  });
  reorderAlbumsModal.addEventListener("click", (e) => {
    if (e.target === reorderAlbumsModal) closeReorderAlbumsModal();
  });
}
if (closeReorderAlbumsBtn) closeReorderAlbumsBtn.addEventListener("click", closeReorderAlbumsModal);
if (cancelReorderAlbumsBtn) cancelReorderAlbumsBtn.addEventListener("click", closeReorderAlbumsModal);

if (saveReorderAlbumsBtn) {
  saveReorderAlbumsBtn.addEventListener("click", async () => {
    if (!activeCode || reorderDraftAlbums.length === 0) return;
    const orderedAlbums = [...reorderDraftAlbums];
    customAlbumOrder = orderedAlbums;
    saveCustomAlbumOrder(activeCode, orderedAlbums);

    if (canManageStock()) {
      const existingBoardCats = Array.isArray(currentBoardData?.categories)
        ? currentBoardData.categories.map((c) => String(c || "").trim()).filter(Boolean)
        : [];
      const seenLower = new Set(orderedAlbums.map((c) => c.toLowerCase()));
      const mergedCategories = [...orderedAlbums];
      existingBoardCats.forEach((c) => {
        if (!seenLower.has(c.toLowerCase())) {
          seenLower.add(c.toLowerCase());
          mergedCategories.push(c);
        }
      });

      saveReorderAlbumsBtn.disabled = true;
      try {
        const now = Date.now();
        await updateDoc(doc(db, "shared_checklists", activeCode), {
          categories: mergedCategories,
          updatedAt: now
        });
        if (currentBoardData) {
          currentBoardData = { ...currentBoardData, categories: mergedCategories, updatedAt: now };
        }
        categorySortMode = "board";
        saveCategorySortMode("board");
        if (categorySortSelect) categorySortSelect.value = "board";
        selectedCategoryFilter = "ALL";
        if (hasItemsLoadedForBoard) renderItems(latestItemsList);
        closeReorderAlbumsModal();
      } catch (err) {
        if (isPermissionDeniedError(err)) {
          categorySortMode = "custom";
          saveCategorySortMode("custom");
          if (categorySortSelect) categorySortSelect.value = "custom";
          selectedCategoryFilter = "ALL";
          if (hasItemsLoadedForBoard) renderItems(latestItemsList);
          closeReorderAlbumsModal();
        } else {
          alert("Could not save album order: " + (err?.message || "Connection error"));
        }
      } finally {
        saveReorderAlbumsBtn.disabled = false;
      }
      return;
    }

    categorySortMode = "custom";
    saveCategorySortMode("custom");
    if (categorySortSelect) categorySortSelect.value = "custom";
    selectedCategoryFilter = "ALL";
    if (hasItemsLoadedForBoard) renderItems(latestItemsList);
    closeReorderAlbumsModal();
  });
}

const CUSTOM_META_OPTIONS_STORAGE_KEY = "shopkeep_custom_meta_options_v1";
const META_FIELD_LABELS = {
  party: "Party Name",
  category: "Category",
  tags: "Tag"
};

function loadCustomMetaOptions() {
  const empty = { party: [], category: [], tags: [] };
  try {
    const raw = window.localStorage.getItem(CUSTOM_META_OPTIONS_STORAGE_KEY);
    if (!raw) return empty;
    const parsed = JSON.parse(raw);
    return {
      party: Array.isArray(parsed?.party) ? parsed.party.map((v) => String(v || "").trim()).filter(Boolean) : [],
      category: Array.isArray(parsed?.category) ? parsed.category.map((v) => String(v || "").trim()).filter(Boolean) : [],
      tags: Array.isArray(parsed?.tags) ? parsed.tags.map((v) => String(v || "").trim()).filter(Boolean) : []
    };
  } catch {
    return empty;
  }
}

let customMetaOptions = loadCustomMetaOptions();

function saveCustomMetaOptions() {
  try {
    window.localStorage.setItem(CUSTOM_META_OPTIONS_STORAGE_KEY, JSON.stringify(customMetaOptions));
  } catch {
    // Ignore storage quota errors
  }
}

function parseCommaTokens(raw) {
  const seen = new Set();
  const out = [];
  String(raw || "")
    .split(",")
    .forEach((part) => {
      const clean = part.trim();
      if (!clean) return;
      const lower = clean.toLowerCase();
      if (!seen.has(lower)) {
        seen.add(lower);
        out.push(clean);
      }
    });
  return out;
}

function toggleCommaToken(raw, token) {
  const cleanToken = String(token || "").trim();
  if (!cleanToken) return String(raw || "");
  const tokens = parseCommaTokens(raw);
  const existsIdx = tokens.findIndex((t) => t.toLowerCase() === cleanToken.toLowerCase());
  if (existsIdx >= 0) {
    tokens.splice(existsIdx, 1);
  } else {
    tokens.push(cleanToken);
  }
  return tokens.join(", ");
}

function appendCommaTokenIfMissing(raw, token) {
  const cleanToken = String(token || "").trim();
  if (!cleanToken) return String(raw || "");
  const tokens = parseCommaTokens(raw);
  if (!tokens.some((t) => t.toLowerCase() === cleanToken.toLowerCase())) {
    tokens.push(cleanToken);
  }
  return tokens.join(", ");
}

function replaceCommaToken(raw, oldToken, newToken) {
  const oldLower = String(oldToken || "").trim().toLowerCase();
  const cleanNew = String(newToken || "").trim();
  if (!oldLower || !cleanNew) return String(raw || "");
  const seen = new Set();
  const out = [];
  String(raw || "")
    .split(",")
    .forEach((part) => {
      const clean = part.trim();
      if (!clean) return;
      const mapped = clean.toLowerCase() === oldLower ? cleanNew : clean;
      const lower = mapped.toLowerCase();
      if (!seen.has(lower)) {
        seen.add(lower);
        out.push(mapped);
      }
    });
  return out.join(", ");
}

function dedupeNaturalSort(list) {
  const byLower = new Map();
  list.forEach((entry) => {
    const clean = String(entry || "").trim();
    if (!clean) return;
    const key = clean.toLowerCase();
    if (!byLower.has(key)) byLower.set(key, clean);
  });
  return Array.from(byLower.values()).sort(compareCategoriesNatural);
}

function getAvailableMetaOptions(fieldType) {
  if (fieldType === "party") {
    const itemParties = latestItemsList.map((it) => it.partyName);
    return dedupeNaturalSort([...itemParties, ...customMetaOptions.party]);
  }
  if (fieldType === "category") {
    const boardCats = Array.isArray(currentBoardData?.categories) ? currentBoardData.categories : [];
    const itemCats = latestItemsList.map((it) => it.category);
    return dedupeNaturalSort(["Supplies", ...boardCats, ...itemCats, ...customMetaOptions.category]);
  }
  const itemTags = latestItemsList.flatMap((it) => parseCommaTokens(it.tags));
  return dedupeNaturalSort([...itemTags, ...customMetaOptions.tags]);
}

function rememberSubmittedMetaOptions({ partyName = "", category = "", tags = "" }) {
  let changed = false;
  const p = String(partyName || "").trim();
  if (p && !customMetaOptions.party.some((x) => x.toLowerCase() === p.toLowerCase())) {
    customMetaOptions.party.push(p);
    changed = true;
  }
  const c = String(category || "").trim();
  if (c && !customMetaOptions.category.some((x) => x.toLowerCase() === c.toLowerCase())) {
    customMetaOptions.category.push(c);
    changed = true;
  }
  parseCommaTokens(tags).forEach((t) => {
    if (!customMetaOptions.tags.some((x) => x.toLowerCase() === t.toLowerCase())) {
      customMetaOptions.tags.push(t);
      changed = true;
    }
  });
  if (changed) saveCustomMetaOptions();
}

async function addMetaOption(fieldType, rawValue, inputEl) {
  const clean = String(rawValue || "").trim();
  if (!clean) return;
  const existing = customMetaOptions[fieldType] || [];
  if (!existing.some((x) => x.toLowerCase() === clean.toLowerCase())) {
    customMetaOptions[fieldType] = [...existing, clean];
    saveCustomMetaOptions();
  }
  if (inputEl) {
    inputEl.value = fieldType === "tags"
      ? appendCommaTokenIfMissing(inputEl.value, clean)
      : clean;
  }
  if (fieldType === "category" && canManageStock() && activeCode) {
    const currentCats = Array.isArray(currentBoardData?.categories)
      ? currentBoardData.categories.map((c) => String(c || "").trim()).filter(Boolean)
      : [];
    if (!currentCats.some((c) => c.toLowerCase() === clean.toLowerCase())) {
      const nextCats = [...currentCats, clean];
      try {
        const now = Date.now();
        await updateDoc(doc(db, "shared_checklists", activeCode), {
          categories: nextCats,
          updatedAt: now
        });
        if (currentBoardData) {
          currentBoardData = { ...currentBoardData, categories: nextCats, updatedAt: now };
        }
      } catch {
        // Keep local custom category even if remote board update fails
      }
    }
  }
}

async function renameMetaOption(fieldType, oldValue, newRawValue) {
  const oldTrimmed = String(oldValue || "").trim();
  const newTrimmed = String(newRawValue || "").trim();
  if (!oldTrimmed || !newTrimmed || oldTrimmed === newTrimmed) return;
  const oldLower = oldTrimmed.toLowerCase();

  const updatedCustom = [];
  const seen = new Set();
  (customMetaOptions[fieldType] || []).forEach((entry) => {
    const mapped = entry.toLowerCase() === oldLower ? newTrimmed : entry;
    const key = mapped.toLowerCase();
    if (!seen.has(key)) {
      seen.add(key);
      updatedCustom.push(mapped);
    }
  });
  if (!seen.has(newTrimmed.toLowerCase())) {
    updatedCustom.push(newTrimmed);
  }
  customMetaOptions[fieldType] = updatedCustom;
  saveCustomMetaOptions();

  // Keep form inputs in sync when an open form holds the renamed value
  const inputIds = fieldType === "party"
    ? ["itemPartyInput", "editItemPartyInput"]
    : fieldType === "category"
      ? ["itemCatInput", "editItemCatInput"]
      : ["itemTagsInput", "editItemTagsInput"];
  inputIds.forEach((id) => {
    const el = document.getElementById(id);
    if (!el) return;
    if (fieldType === "tags") {
      el.value = replaceCommaToken(el.value, oldTrimmed, newTrimmed);
    } else if (el.value.trim().toLowerCase() === oldLower) {
      el.value = newTrimmed;
    }
  });

  if (fieldType === "category" && activeCode) {
    customAlbumOrder = customAlbumOrder.map((c) => (c.toLowerCase() === oldLower ? newTrimmed : c));
    saveCustomAlbumOrder(activeCode, customAlbumOrder);
    if (selectedCategoryFilter.toLowerCase() === oldLower) {
      selectedCategoryFilter = newTrimmed;
    }
  }

  const now = Date.now();
  const updatesToPersist = [];
  latestItemsList = latestItemsList.map((item) => {
    if (fieldType === "party") {
      if (String(item.partyName || "").trim().toLowerCase() === oldLower) {
        updatesToPersist.push({ id: item.id, patch: { partyName: newTrimmed, updatedAt: now } });
        return { ...item, partyName: newTrimmed, updatedAt: now };
      }
      return item;
    }
    if (fieldType === "category") {
      if (String(item.category || "Supplies").trim().toLowerCase() === oldLower) {
        updatesToPersist.push({ id: item.id, patch: { category: newTrimmed, updatedAt: now } });
        return { ...item, category: newTrimmed, updatedAt: now };
      }
      return item;
    }
    const existingTags = String(item.tags || "");
    if (parseCommaTokens(existingTags).some((t) => t.toLowerCase() === oldLower)) {
      const nextTags = replaceCommaToken(existingTags, oldTrimmed, newTrimmed);
      updatesToPersist.push({ id: item.id, patch: { tags: nextTags, updatedAt: now } });
      return { ...item, tags: nextTags, updatedAt: now };
    }
    return item;
  });

  if (fieldType === "category" && Array.isArray(currentBoardData?.categories)) {
    const catSeen = new Set();
    const nextBoardCats = [];
    currentBoardData.categories.forEach((c) => {
      const clean = String(c || "").trim();
      if (!clean) return;
      const mapped = clean.toLowerCase() === oldLower ? newTrimmed : clean;
      const key = mapped.toLowerCase();
      if (!catSeen.has(key)) {
        catSeen.add(key);
        nextBoardCats.push(mapped);
      }
    });
    currentBoardData = { ...currentBoardData, categories: nextBoardCats, updatedAt: now };
  }

  if (hasItemsLoadedForBoard) {
    renderItems(latestItemsList);
  }

  if (canManageStock() && activeCode) {
    try {
      for (let i = 0; i < updatesToPersist.length; i += 350) {
        const chunk = updatesToPersist.slice(i, i + 350);
        const batch = writeBatch(db);
        chunk.forEach(({ id, patch }) => {
          batch.update(doc(db, "shared_checklists", activeCode, "items", id), patch);
        });
        await batch.commit();
      }
      if (fieldType === "category" && Array.isArray(currentBoardData?.categories)) {
        await updateDoc(doc(db, "shared_checklists", activeCode), {
          categories: currentBoardData.categories,
          updatedAt: now
        });
      }
    } catch (err) {
      alert("Could not save renamed option to server: " + (err?.message || "Permission denied"));
    }
  }
}

let activeComboMenuEl = null;
let activeComboWrapper = null;
let comboMode = "list"; // "list" | "add" | "edit"
let comboEditingTarget = "";

function closeActiveComboMenu() {
  if (activeComboMenuEl) {
    activeComboMenuEl.remove();
    activeComboMenuEl = null;
  }
  activeComboWrapper = null;
  comboMode = "list";
  comboEditingTarget = "";
}

function positionComboMenu(menuEl, anchorEl) {
  const rect = anchorEl.getBoundingClientRect();
  const minWidth = Math.max(rect.width, 230);
  const maxWidth = Math.min(340, window.innerWidth - 16);
  const width = Math.min(minWidth, maxWidth);
  const left = Math.max(8, Math.min(rect.left, window.innerWidth - width - 8));
  menuEl.style.width = `${width}px`;
  menuEl.style.left = `${left}px`;
  const spaceBelow = window.innerHeight - rect.bottom - 12;
  if (spaceBelow >= 170 || spaceBelow >= rect.top) {
    menuEl.style.top = `${rect.bottom + 4}px`;
    menuEl.style.bottom = "auto";
  } else {
    menuEl.style.top = "auto";
    menuEl.style.bottom = `${window.innerHeight - rect.top + 4}px`;
  }
}

function renderActiveComboMenu() {
  if (!activeComboMenuEl || !activeComboWrapper) return;
  const fieldType = activeComboWrapper.getAttribute("data-combo-field") || "party";
  const inputEl = activeComboWrapper.querySelector('input[type="text"]');
  const label = META_FIELD_LABELS[fieldType] || "Option";
  const isTags = fieldType === "tags";
  const menuEl = activeComboMenuEl;
  menuEl.innerHTML = "";

  if (comboMode === "add") {
    const editor = document.createElement("div");
    editor.className = "combo-inline-editor";

    const title = document.createElement("div");
    title.className = "combo-inline-editor-title";
    title.textContent = `Add new ${label}`;
    editor.appendChild(title);

    const newInput = document.createElement("input");
    newInput.type = "text";
    newInput.placeholder = `Enter ${label}`;
    newInput.value = isTags ? "" : (inputEl?.value || "").trim();
    editor.appendChild(newInput);

    const actions = document.createElement("div");
    actions.className = "combo-inline-actions";

    const cancelBtn = document.createElement("button");
    cancelBtn.type = "button";
    cancelBtn.className = "btn-mini";
    cancelBtn.textContent = "Back";
    cancelBtn.addEventListener("click", () => {
      comboMode = "list";
      renderActiveComboMenu();
    });

    const saveBtn = document.createElement("button");
    saveBtn.type = "button";
    saveBtn.className = "btn-mini";
    saveBtn.style.background = "#1a3878";
    saveBtn.style.color = "#fff";
    saveBtn.textContent = "Add";
    const commitAdd = async () => {
      const val = newInput.value.trim();
      if (!val) return;
      await addMetaOption(fieldType, val, inputEl);
      comboMode = "list";
      if (isTags) {
        renderActiveComboMenu();
      } else {
        closeActiveComboMenu();
      }
    };
    saveBtn.addEventListener("click", commitAdd);
    newInput.addEventListener("keydown", (e) => {
      if (e.key === "Enter") {
        e.preventDefault();
        commitAdd();
      } else if (e.key === "Escape") {
        comboMode = "list";
        renderActiveComboMenu();
      }
    });

    actions.appendChild(cancelBtn);
    actions.appendChild(saveBtn);
    editor.appendChild(actions);
    menuEl.appendChild(editor);
    positionComboMenu(menuEl, activeComboWrapper);
    window.setTimeout(() => newInput.focus(), 0);
    return;
  }

  if (comboMode === "edit" && comboEditingTarget) {
    const editor = document.createElement("div");
    editor.className = "combo-inline-editor";

    const title = document.createElement("div");
    title.className = "combo-inline-editor-title";
    title.textContent = `Edit ${label}`;
    editor.appendChild(title);

    const renameInput = document.createElement("input");
    renameInput.type = "text";
    renameInput.value = comboEditingTarget;
    editor.appendChild(renameInput);

    const actions = document.createElement("div");
    actions.className = "combo-inline-actions";

    const cancelBtn = document.createElement("button");
    cancelBtn.type = "button";
    cancelBtn.className = "btn-mini";
    cancelBtn.textContent = "Cancel";
    cancelBtn.addEventListener("click", () => {
      comboMode = "list";
      comboEditingTarget = "";
      renderActiveComboMenu();
    });

    const saveBtn = document.createElement("button");
    saveBtn.type = "button";
    saveBtn.className = "btn-mini";
    saveBtn.style.background = "#1a3878";
    saveBtn.style.color = "#fff";
    saveBtn.textContent = "Save";
    const commitRename = async () => {
      const nextVal = renameInput.value.trim();
      if (!nextVal) return;
      await renameMetaOption(fieldType, comboEditingTarget, nextVal);
      comboMode = "list";
      comboEditingTarget = "";
      renderActiveComboMenu();
    };
    saveBtn.addEventListener("click", commitRename);
    renameInput.addEventListener("keydown", (e) => {
      if (e.key === "Enter") {
        e.preventDefault();
        commitRename();
      } else if (e.key === "Escape") {
        comboMode = "list";
        comboEditingTarget = "";
        renderActiveComboMenu();
      }
    });

    actions.appendChild(cancelBtn);
    actions.appendChild(saveBtn);
    editor.appendChild(actions);
    menuEl.appendChild(editor);
    positionComboMenu(menuEl, activeComboWrapper);
    window.setTimeout(() => {
      renameInput.focus();
      renameInput.select();
    }, 0);
    return;
  }

  const addBtn = document.createElement("button");
  addBtn.type = "button";
  addBtn.className = "combo-menu-add-btn";
  addBtn.textContent = `+ Add new ${label}`;
  addBtn.addEventListener("click", () => {
    comboMode = "add";
    renderActiveComboMenu();
  });
  menuEl.appendChild(addBtn);

  const div = document.createElement("div");
  div.className = "combo-menu-divider";
  menuEl.appendChild(div);

  const options = getAvailableMetaOptions(fieldType);
  if (options.length === 0) {
    const emptyEl = document.createElement("div");
    emptyEl.className = "combo-menu-empty";
    emptyEl.textContent = `No saved ${label.toLowerCase()} options yet`;
    menuEl.appendChild(emptyEl);
  } else {
    const currentRaw = inputEl ? inputEl.value : "";
    const selectedTokens = isTags
      ? new Set(parseCommaTokens(currentRaw).map((t) => t.toLowerCase()))
      : new Set([String(currentRaw || "").trim().toLowerCase()].filter(Boolean));

    options.forEach((opt) => {
      const row = document.createElement("div");
      row.className = "combo-menu-row";

      const isSelected = selectedTokens.has(opt.toLowerCase());
      const optBtn = document.createElement("button");
      optBtn.type = "button";
      optBtn.className = `combo-menu-option-btn${isSelected ? " selected" : ""}`;

      const lblSpan = document.createElement("span");
      lblSpan.className = "combo-menu-option-label";
      lblSpan.textContent = opt;
      optBtn.appendChild(lblSpan);

      if (isSelected) {
        const tick = document.createElement("span");
        tick.textContent = "✓";
        optBtn.appendChild(tick);
      }

      optBtn.addEventListener("click", () => {
        if (inputEl) {
          inputEl.value = isTags ? toggleCommaToken(inputEl.value, opt) : opt;
          inputEl.dispatchEvent(new Event("input", { bubbles: true }));
        }
        if (isTags) {
          renderActiveComboMenu();
        } else {
          closeActiveComboMenu();
        }
      });
      row.appendChild(optBtn);

      const editBtn = document.createElement("button");
      editBtn.type = "button";
      editBtn.className = "combo-menu-edit-btn";
      editBtn.title = `Edit ${opt}`;
      editBtn.setAttribute("aria-label", `Edit ${opt}`);
      editBtn.textContent = "✎";
      editBtn.addEventListener("click", (e) => {
        e.stopPropagation();
        comboMode = "edit";
        comboEditingTarget = opt;
        renderActiveComboMenu();
      });
      row.appendChild(editBtn);

      menuEl.appendChild(row);
    });
  }

  positionComboMenu(menuEl, activeComboWrapper);
}

function openComboMenuForWrapper(wrapper) {
  if (!wrapper) return;
  if (activeComboWrapper === wrapper && activeComboMenuEl) {
    closeActiveComboMenu();
    return;
  }
  closeActiveComboMenu();
  activeComboWrapper = wrapper;
  comboMode = "list";
  comboEditingTarget = "";

  const menuEl = document.createElement("div");
  menuEl.className = "combo-menu";
  menuEl.setAttribute("role", "listbox");
  document.body.appendChild(menuEl);
  activeComboMenuEl = menuEl;
  renderActiveComboMenu();
}

function initMetaComboDropdowns() {
  document.querySelectorAll(".combo-field").forEach((wrapper) => {
    const toggleBtn = wrapper.querySelector(".combo-toggle-btn");
    const inputEl = wrapper.querySelector('input[type="text"]');
    if (toggleBtn) {
      toggleBtn.addEventListener("click", (e) => {
        e.preventDefault();
        e.stopPropagation();
        openComboMenuForWrapper(wrapper);
      });
    }
    if (inputEl) {
      inputEl.addEventListener("keydown", (e) => {
        if (e.key === "ArrowDown") {
          e.preventDefault();
          if (activeComboWrapper !== wrapper) {
            openComboMenuForWrapper(wrapper);
          }
        } else if (e.key === "Escape") {
          closeActiveComboMenu();
        }
      });
    }
  });

  document.addEventListener("mousedown", (e) => {
    if (!activeComboMenuEl || !activeComboWrapper) return;
    if (activeComboMenuEl.contains(e.target) || activeComboWrapper.contains(e.target)) return;
    closeActiveComboMenu();
  });

  window.addEventListener("resize", () => {
    if (activeComboMenuEl && activeComboWrapper) {
      positionComboMenu(activeComboMenuEl, activeComboWrapper);
    }
  });
}

initMetaComboDropdowns();

window.addEventListener("error", (event) => {
  if (isPrivateBillsMode) return;
  if (emptyDesc && !activeCode) {
    emptyTitle.textContent = "Script Error";
    emptyDesc.textContent = event?.message || "Unexpected error loading ShopKeep Live.";
  }
});

const initialBillsCode = extractInitialBillsCodeFromUrl();
if (initialBillsCode) {
  isPrivateBillsMode = true;
  activeBillsCode = initialBillsCode;
  if (headerSubtitle) {
    headerSubtitle.textContent = "Private email-restricted Bills viewer — read-only";
  }
  document.title = "ShopKeep Shared Bills";
  getRedirectResult(auth)
    .then((res) => {
      if (res && res.user) {
        currentUser = res.user;
      }
      loadPrivateSharedBills(initialBillsCode);
    })
    .catch((err) => {
      showSignInError(err);
    });
} else {
  const initialCode = extractInitialShareCodeFromUrl();
  renderBoardSwitcher();
  if (initialCode) {
    userSelectedBoardManually = true;
    openBoard(initialCode);
    subscribeToPublicDirectory(false);
  } else {
    subscribeToPublicDirectory(true);
  }
}
