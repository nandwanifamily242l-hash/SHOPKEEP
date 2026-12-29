package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StrikethroughSpan
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class LiveBoardWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateAppWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { widgetId ->
            LiveBoardWidgetStore.deleteWidgetConfig(context, widgetId)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateAppWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        val manager = AppWidgetManager.getInstance(context)

        when (intent.action) {
            ACTION_PREV_BOARD, ACTION_NEXT_BOARD -> {
                if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
                val boards = LiveBoardWidgetStore.loadSnapshots(context)
                if (boards.isEmpty()) return
                val cfg = LiveBoardWidgetStore.getWidgetConfig(context, appWidgetId)
                val curIdx = boards.indexOfFirst { it.shareCode.equals(cfg.boardCode, ignoreCase = true) }
                    .let { if (it >= 0) it else 0 }
                val delta = if (intent.action == ACTION_NEXT_BOARD) 1 else -1
                val nextBoard = boards[LiveBoardWidgetStore.resolveAdjacentIndex(curIdx, boards.size, delta)]
                LiveBoardWidgetStore.saveWidgetConfig(context, appWidgetId, nextBoard.shareCode, WIDGET_ALL_CATEGORIES)
                updateAppWidget(context, manager, appWidgetId)
            }

            ACTION_SELECT_ALL_CAT -> {
                if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
                val cfg = LiveBoardWidgetStore.getWidgetConfig(context, appWidgetId)
                LiveBoardWidgetStore.saveWidgetConfig(context, appWidgetId, cfg.boardCode, WIDGET_ALL_CATEGORIES)
                updateAppWidget(context, manager, appWidgetId)
            }

            ACTION_PREV_CAT, ACTION_NEXT_CAT -> {
                if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
                val boards = LiveBoardWidgetStore.loadSnapshots(context)
                val cfg = LiveBoardWidgetStore.getWidgetConfig(context, appWidgetId)
                val activeBoard = LiveBoardWidgetStore.resolveBoardForWidget(boards, cfg.boardCode) ?: return
                val cats = LiveBoardWidgetStore.buildCategorySummaries(activeBoard)
                    .filter { it.count > 0 }
                    .map { it.name }
                if (cats.isEmpty()) return
                val curIdx = cats.indexOfFirst { it.equals(cfg.selectedCategory, ignoreCase = true) }
                val nextCat = when {
                    curIdx < 0 -> if (intent.action == ACTION_NEXT_CAT) cats.first() else cats.last()
                    else -> {
                        val delta = if (intent.action == ACTION_NEXT_CAT) 1 else -1
                        cats[LiveBoardWidgetStore.resolveAdjacentIndex(curIdx, cats.size, delta)]
                    }
                }
                LiveBoardWidgetStore.saveWidgetConfig(context, appWidgetId, activeBoard.shareCode, nextCat)
                updateAppWidget(context, manager, appWidgetId)
            }

            ACTION_PREV_NOTE, ACTION_NEXT_NOTE -> {
                if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
                val notes = LiveBoardWidgetStore.loadNotes(context)
                val stripItems = LiveBoardWidgetStore.buildNoteStripItems(notes)
                val minWidthDp = manager.getAppWidgetOptions(appWidgetId)
                    .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280)
                val visibleSlots = LiveBoardWidgetStore.visibleNoteSlotCount(minWidthDp)
                if (stripItems.size <= visibleSlots) return
                val curOffset = LiveBoardWidgetStore.getNoteIndex(context, appWidgetId)
                val deltaPages = if (intent.action == ACTION_NEXT_NOTE) 1 else -1
                val nextOffset = LiveBoardWidgetStore.resolveNoteRowOffset(
                    currentOffset = curOffset,
                    deltaPages = deltaPages,
                    totalItems = stripItems.size,
                    visibleSlots = visibleSlots
                )
                LiveBoardWidgetStore.saveNoteIndex(context, appWidgetId, nextOffset)
                updateAppWidget(context, manager, appWidgetId)
            }

            ACTION_REFRESH -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        // Cache-first + updatedAt delta sync to minimize Firestore document reads.
                        LiveBoardWidgetStore.refreshFromFirestore(context.applicationContext, forceServer = false)
                        refreshAllWidgetsFromCache(context.applicationContext)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_LIST_ITEM_CLICK -> {
                val itemAction = intent.getStringExtra(EXTRA_ITEM_ACTION).orEmpty()
                val boardCode = intent.getStringExtra(EXTRA_BOARD_CODE).orEmpty()
                val category = intent.getStringExtra(EXTRA_CATEGORY).orEmpty()
                when (itemAction) {
                    ITEM_ACTION_SELECT_CAT -> {
                        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && category.isNotBlank()) {
                            LiveBoardWidgetStore.saveWidgetConfig(context, appWidgetId, boardCode, category)
                            updateAppWidget(context, manager, appWidgetId)
                        }
                    }

                    ITEM_ACTION_ADD_PHOTO -> {
                        val addIntent = Intent(context, WidgetAddPhotoActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(EXTRA_BOARD_CODE, boardCode)
                            putExtra(EXTRA_CATEGORY, category)
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        }
                        context.startActivity(addIntent)
                    }

                    else -> {
                        val itemId = intent.getStringExtra(EXTRA_ITEM_ID).orEmpty()
                        val openIntent = buildOpenBoardIntent(context, boardCode, itemId)
                        context.startActivity(openIntent)
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_PREV_BOARD = "com.example.widget.ACTION_PREV_BOARD"
        const val ACTION_NEXT_BOARD = "com.example.widget.ACTION_NEXT_BOARD"
        const val ACTION_PREV_CAT = "com.example.widget.ACTION_PREV_CAT"
        const val ACTION_NEXT_CAT = "com.example.widget.ACTION_NEXT_CAT"
        const val ACTION_PREV_NOTE = "com.example.widget.ACTION_PREV_NOTE"
        const val ACTION_NEXT_NOTE = "com.example.widget.ACTION_NEXT_NOTE"
        const val ACTION_SELECT_ALL_CAT = "com.example.widget.ACTION_SELECT_ALL_CAT"
        const val ACTION_REFRESH = "com.example.widget.ACTION_REFRESH"
        const val ACTION_LIST_ITEM_CLICK = "com.example.widget.ACTION_LIST_ITEM_CLICK"

        const val EXTRA_ITEM_ACTION = "extra_item_action"
        const val EXTRA_BOARD_CODE = "extra_board_code"
        const val EXTRA_CATEGORY = "extra_category"
        const val EXTRA_ITEM_ID = "extra_item_id"

        const val ITEM_ACTION_OPEN_BOARD = "open_board"
        const val ITEM_ACTION_SELECT_CAT = "select_cat"
        const val ITEM_ACTION_ADD_PHOTO = "add_photo"

        fun refreshAllWidgetsFromCache(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, LiveBoardWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            ids.forEach { widgetId ->
                updateAppWidget(context, manager, widgetId)
            }
        }

        internal fun buildBoardDeepLinkUri(boardCode: String, itemId: String = ""): String {
            val cleanBoard = boardCode.trim()
            if (cleanBoard.isEmpty()) return ""
            val cleanItem = itemId.trim()
            return if (cleanItem.isNotEmpty()) {
                "shopkeep://checklist/${Uri.encode(cleanBoard)}?itemId=${Uri.encode(cleanItem)}"
            } else {
                "shopkeep://checklist/${Uri.encode(cleanBoard)}"
            }
        }

        private fun buildOpenBoardIntent(
            context: Context,
            boardCode: String,
            itemId: String = ""
        ): Intent {
            return Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                val deepLink = buildBoardDeepLinkUri(boardCode, itemId)
                if (deepLink.isNotEmpty()) {
                    data = Uri.parse(deepLink)
                }
            }
        }

        private fun buildOpenNotesIntent(context: Context): Intent {
            return Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                data = Uri.parse("shopkeep://notes")
            }
        }

        private fun actionPendingIntent(
            context: Context,
            action: String,
            appWidgetId: Int,
            requestOffset: Int
        ): PendingIntent {
            val intent = Intent(context, LiveBoardWidgetProvider::class.java).apply {
                this.action = action
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse("shopkeep-widget://$action/$appWidgetId")
            }
            return PendingIntent.getBroadcast(
                context,
                appWidgetId * 100 + requestOffset,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_live_board)
            val isSignedIn = runCatching { FirebaseAuth.getInstance().currentUser != null }.getOrDefault(false)
            val boards = LiveBoardWidgetStore.loadSnapshots(context)
            val cfg = LiveBoardWidgetStore.getWidgetConfig(context, appWidgetId)
            val activeBoard = LiveBoardWidgetStore.resolveBoardForWidget(boards, cfg.boardCode)

            if (activeBoard != null && !activeBoard.shareCode.equals(cfg.boardCode, ignoreCase = true)) {
                LiveBoardWidgetStore.saveWidgetConfig(context, appWidgetId, activeBoard.shareCode, WIDGET_ALL_CATEGORIES)
            }

            val categories = activeBoard?.let {
                LiveBoardWidgetStore.buildCategorySummaries(it).filter { c -> c.count > 0 }
            }.orEmpty()
            val selectedCat = if (cfg.selectedCategory != WIDGET_ALL_CATEGORIES &&
                categories.any { it.name.equals(cfg.selectedCategory, ignoreCase = true) }
            ) {
                categories.first { it.name.equals(cfg.selectedCategory, ignoreCase = true) }.name
            } else {
                WIDGET_ALL_CATEGORIES
            }
            val isAllSelected = selectedCat == WIDGET_ALL_CATEGORIES

            // Header title + subtitle
            when {
                !isSignedIn && boards.isEmpty() -> {
                    views.setTextViewText(R.id.widget_board_title, "ShopKeep Live Boards")
                    views.setTextViewText(R.id.widget_board_subtitle, "Tap to sign in")
                    views.setTextViewText(R.id.widget_empty_title, "Sign in to ShopKeep")
                    views.setTextViewText(R.id.widget_empty_subtitle, "Open the app to sync your live board photos")
                }

                activeBoard == null -> {
                    views.setTextViewText(R.id.widget_board_title, "No Live Boards")
                    views.setTextViewText(R.id.widget_board_subtitle, "Tap refresh or open app")
                    views.setTextViewText(R.id.widget_empty_title, "No live boards synced yet")
                    views.setTextViewText(R.id.widget_empty_subtitle, "Open Live Boards in ShopKeep or tap refresh")
                }

                else -> {
                    views.setTextViewText(R.id.widget_board_title, activeBoard.title)
                    val totalPics = activeBoard.items.size
                    val catCount = categories.size
                    views.setTextViewText(
                        R.id.widget_board_subtitle,
                        "$totalPics pic${if (totalPics == 1) "" else "s"} • $catCount cat${if (catCount == 1) "" else "s"}"
                    )
                    views.setTextViewText(R.id.widget_empty_title, "No photos in this category")
                    views.setTextViewText(R.id.widget_empty_subtitle, "Tap + Add to upload photos straight here")
                }
            }

            // Board navigation arrows
            val hasMultipleBoards = boards.size > 1
            views.setViewVisibility(R.id.widget_btn_prev_board, if (hasMultipleBoards) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_btn_next_board, if (hasMultipleBoards) View.VISIBLE else View.GONE)
            views.setOnClickPendingIntent(
                R.id.widget_btn_prev_board,
                actionPendingIntent(context, ACTION_PREV_BOARD, appWidgetId, 1)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_next_board,
                actionPendingIntent(context, ACTION_NEXT_BOARD, appWidgetId, 2)
            )

            // Refresh button
            views.setOnClickPendingIntent(
                R.id.widget_btn_refresh,
                actionPendingIntent(context, ACTION_REFRESH, appWidgetId, 3)
            )

            // Open board on title tap
            val openBoardPending = PendingIntent.getActivity(
                context,
                appWidgetId * 100 + 4,
                buildOpenBoardIntent(context, activeBoard?.shareCode.orEmpty()),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_board_title_area, openBoardPending)

            // + Add Photo button opens WidgetAddPhotoActivity directly
            val addIntent = Intent(context, WidgetAddPhotoActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_BOARD_CODE, activeBoard?.shareCode.orEmpty())
                putExtra(EXTRA_CATEGORY, if (isAllSelected) "" else selectedCat)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse("shopkeep-widget-add://$appWidgetId/${activeBoard?.shareCode.orEmpty()}")
            }
            val addPending = PendingIntent.getActivity(
                context,
                appWidgetId * 100 + 5,
                addIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_add_photo, addPending)

            // Screenshot-style horizontal NOTES row (3-5 cards based on width, inline + Add before completed notes)
            val notes = LiveBoardWidgetStore.loadNotes(context)
            val stripItems = LiveBoardWidgetStore.buildNoteStripItems(notes)
            val minWidthDp = appWidgetManager.getAppWidgetOptions(appWidgetId)
                .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280)
            val visibleSlots = LiveBoardWidgetStore.visibleNoteSlotCount(minWidthDp)
            val canPage = stripItems.size > visibleSlots
            val safeOffset = LiveBoardWidgetStore.resolveNoteRowOffset(
                currentOffset = LiveBoardWidgetStore.getNoteIndex(context, appWidgetId),
                deltaPages = 0,
                totalItems = stripItems.size,
                visibleSlots = visibleSlots
            )

            val addNoteIntent = Intent(context, WidgetAddNoteActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse("shopkeep-widget-add-note://$appWidgetId")
            }
            val addNotePending = PendingIntent.getActivity(
                context,
                appWidgetId * 100 + 13,
                addNoteIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_add_note, addNotePending)

            val openNotesPending = PendingIntent.getActivity(
                context,
                appWidgetId * 100 + 14,
                buildOpenNotesIntent(context),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            views.setTextViewText(
                R.id.widget_note_counter,
                when {
                    !isSignedIn && notes.isEmpty() -> "Sign in"
                    notes.isEmpty() -> "0 saved"
                    else -> "${notes.size} saved"
                }
            )
            views.setViewVisibility(R.id.widget_btn_prev_note, if (canPage) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_btn_next_note, if (canPage) View.VISIBLE else View.GONE)
            views.setOnClickPendingIntent(
                R.id.widget_btn_prev_note,
                actionPendingIntent(context, ACTION_PREV_NOTE, appWidgetId, 11)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_next_note,
                actionPendingIntent(context, ACTION_NEXT_NOTE, appWidgetId, 12)
            )
            views.setOnClickPendingIntent(R.id.widget_notes_header, openNotesPending)

            val slotIds = listOf(
                Triple(R.id.widget_note_slot_0, R.id.widget_note_slot_0_title, R.id.widget_note_slot_0_sub),
                Triple(R.id.widget_note_slot_1, R.id.widget_note_slot_1_title, R.id.widget_note_slot_1_sub),
                Triple(R.id.widget_note_slot_2, R.id.widget_note_slot_2_title, R.id.widget_note_slot_2_sub),
                Triple(R.id.widget_note_slot_3, R.id.widget_note_slot_3_title, R.id.widget_note_slot_3_sub),
                Triple(R.id.widget_note_slot_4, R.id.widget_note_slot_4_title, R.id.widget_note_slot_4_sub)
            )
            val window = stripItems.drop(safeOffset).take(visibleSlots)
            slotIds.forEachIndexed { slotIndex, (containerId, titleId, subId) ->
                val item = window.getOrNull(slotIndex)
                if (item == null) {
                    views.setViewVisibility(containerId, View.GONE)
                } else {
                    views.setViewVisibility(containerId, View.VISIBLE)
                    when (item) {
                        is LiveBoardWidgetStore.WidgetNoteStripItem.AddButton -> {
                            views.setInt(containerId, "setBackgroundResource", R.drawable.widget_note_tile_add)
                            views.setTextViewText(titleId, "+ ADD NOTE")
                            views.setTextColor(titleId, context.getColor(R.color.widget_note_add_text))
                            views.setTextViewText(
                                subId,
                                if (notes.isEmpty()) "TAP TO START" else "NEW NOTE"
                            )
                            views.setTextColor(subId, context.getColor(R.color.widget_notes_subtext))
                            views.setOnClickPendingIntent(containerId, addNotePending)
                        }

                        is LiveBoardWidgetStore.WidgetNoteStripItem.NoteCard -> {
                            val note = item.note
                            val upperTitle = note.title.uppercase()
                            val displayTitle: CharSequence = if (note.isCompleted) {
                                SpannableString(upperTitle).apply {
                                    setSpan(StrikethroughSpan(), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                }
                            } else {
                                upperTitle
                            }
                            val bgRes = when {
                                note.isCompleted -> R.drawable.widget_note_tile_done
                                note.isPinned -> R.drawable.widget_note_tile_pinned
                                else -> R.drawable.widget_note_tile_active
                            }
                            views.setInt(containerId, "setBackgroundResource", bgRes)
                            views.setTextViewText(titleId, displayTitle)
                            views.setTextColor(
                                titleId,
                                context.getColor(
                                    if (note.isCompleted) R.color.widget_note_done_text
                                    else R.color.widget_notes_heading
                                )
                            )
                            views.setTextViewText(subId, LiveBoardWidgetStore.formatNoteSubtitle(note))
                            views.setTextColor(
                                subId,
                                context.getColor(
                                    if (note.isCompleted) R.color.widget_note_done_text
                                    else R.color.widget_notes_subtext
                                )
                            )
                            views.setOnClickPendingIntent(containerId, openNotesPending)
                        }
                    }
                }
            }

            // Category bar
            views.setViewVisibility(
                R.id.widget_category_bar,
                if (activeBoard != null && categories.isNotEmpty()) View.VISIBLE else View.GONE
            )
            views.setInt(
                R.id.widget_cat_all,
                "setBackgroundResource",
                if (isAllSelected) R.drawable.widget_pill_active else R.drawable.widget_pill_inactive
            )
            views.setTextColor(
                R.id.widget_cat_all,
                context.getColor(
                    if (isAllSelected) R.color.widget_pill_active_text else R.color.widget_pill_inactive_text
                )
            )
            views.setOnClickPendingIntent(
                R.id.widget_cat_all,
                actionPendingIntent(context, ACTION_SELECT_ALL_CAT, appWidgetId, 6)
            )

            val activeCatCount = if (isAllSelected) {
                activeBoard?.items?.size ?: 0
            } else {
                categories.firstOrNull { it.name.equals(selectedCat, ignoreCase = true) }?.count ?: 0
            }
            views.setTextViewText(
                R.id.widget_cat_selected,
                if (isAllSelected) "All Categories ($activeCatCount)" else "$selectedCat ($activeCatCount)"
            )
            views.setInt(
                R.id.widget_cat_selected,
                "setBackgroundResource",
                if (!isAllSelected) R.drawable.widget_pill_active else R.drawable.widget_pill_inactive
            )
            views.setTextColor(
                R.id.widget_cat_selected,
                context.getColor(
                    if (!isAllSelected) R.color.widget_pill_active_text else R.color.widget_pill_inactive_text
                )
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_prev_cat,
                actionPendingIntent(context, ACTION_PREV_CAT, appWidgetId, 7)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_next_cat,
                actionPendingIntent(context, ACTION_NEXT_CAT, appWidgetId, 8)
            )
            views.setOnClickPendingIntent(
                R.id.widget_cat_selected,
                actionPendingIntent(context, ACTION_NEXT_CAT, appWidgetId, 9)
            )

            // ListView adapter for category-wise photo grid
            val serviceIntent = Intent(context, LiveBoardWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                // Unique URI forces Android to bind a distinct factory per widget & state
                data = Uri.parse(
                    "shopkeep-widget-svc://$appWidgetId/${activeBoard?.shareCode.orEmpty()}/${selectedCat}/${activeBoard?.updatedAt ?: 0L}"
                )
            }
            views.setRemoteAdapter(R.id.widget_list_view, serviceIntent)
            views.setEmptyView(R.id.widget_list_view, R.id.widget_empty_view)

            // Click template for items inside the ListView
            val listClickIntent = Intent(context, LiveBoardWidgetProvider::class.java).apply {
                action = ACTION_LIST_ITEM_CLICK
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            val listClickPending = PendingIntent.getBroadcast(
                context,
                appWidgetId * 100 + 10,
                listClickIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.widget_list_view, listClickPending)

            // Full updateAppWidget (never partiallyUpdateAppWidget when updating images)
            appWidgetManager.updateAppWidget(appWidgetId, views)
            appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_list_view)
        }
    }
}
