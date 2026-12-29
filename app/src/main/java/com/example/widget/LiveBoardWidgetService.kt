package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.R

class LiveBoardWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        return LiveBoardRemoteViewsFactory(applicationContext, appWidgetId)
    }
}

private class LiveBoardRemoteViewsFactory(
    private val context: Context,
    private val appWidgetId: Int
) : RemoteViewsService.RemoteViewsFactory {

    private var board: WidgetBoardSnapshot? = null
    private var rows: List<WidgetListRow> = emptyList()

    override fun onCreate() {
        loadRows()
    }

    override fun onDataSetChanged() {
        loadRows()
    }

    override fun onDestroy() {
        rows = emptyList()
        board = null
    }

    private fun loadRows() {
        val boards = LiveBoardWidgetStore.loadSnapshots(context)
        val config = LiveBoardWidgetStore.getWidgetConfig(context, appWidgetId)
        val activeBoard = LiveBoardWidgetStore.resolveBoardForWidget(boards, config.boardCode)
        board = activeBoard
        rows = if (activeBoard != null) {
            LiveBoardWidgetStore.buildWidgetRows(activeBoard, config.selectedCategory)
        } else {
            emptyList()
        }
    }

    override fun getCount(): Int = rows.size

    override fun getViewAt(position: Int): RemoteViews? {
        val activeBoard = board ?: return null
        val row = rows.getOrNull(position) ?: return null

        return when (row) {
            is WidgetListRow.CategoryHeader -> {
                RemoteViews(context.packageName, R.layout.widget_row_category_header).apply {
                    setTextViewText(R.id.widget_cat_header_title, row.category.uppercase())
                    setTextViewText(
                        R.id.widget_cat_header_count,
                        if (row.count == 1) "1 pic" else "${row.count} pics"
                    )
                    // Tapping category title filters widget to that category
                    val selectCatFill = Intent().apply {
                        putExtra(LiveBoardWidgetProvider.EXTRA_ITEM_ACTION, LiveBoardWidgetProvider.ITEM_ACTION_SELECT_CAT)
                        putExtra(LiveBoardWidgetProvider.EXTRA_BOARD_CODE, activeBoard.shareCode)
                        putExtra(LiveBoardWidgetProvider.EXTRA_CATEGORY, row.category)
                    }
                    setOnClickFillInIntent(R.id.widget_cat_header_title, selectCatFill)

                    // Tapping + Add opens WidgetAddPhotoActivity pre-filled with this category
                    val addPhotoFill = Intent().apply {
                        putExtra(LiveBoardWidgetProvider.EXTRA_ITEM_ACTION, LiveBoardWidgetProvider.ITEM_ACTION_ADD_PHOTO)
                        putExtra(LiveBoardWidgetProvider.EXTRA_BOARD_CODE, activeBoard.shareCode)
                        putExtra(LiveBoardWidgetProvider.EXTRA_CATEGORY, row.category)
                    }
                    setOnClickFillInIntent(R.id.widget_cat_header_add, addPhotoFill)
                }
            }

            is WidgetListRow.PhotoPair -> {
                RemoteViews(context.packageName, R.layout.widget_row_photo_pair).apply {
                    bindCard(
                        views = this,
                        boardCode = activeBoard.shareCode,
                        item = row.left,
                        cardId = R.id.widget_card_left,
                        imgId = R.id.widget_img_left,
                        titleId = R.id.widget_title_left,
                        badgeId = R.id.widget_badge_left
                    )
                    if (row.right != null) {
                        setViewVisibility(R.id.widget_card_right, View.VISIBLE)
                        bindCard(
                            views = this,
                            boardCode = activeBoard.shareCode,
                            item = row.right,
                            cardId = R.id.widget_card_right,
                            imgId = R.id.widget_img_right,
                            titleId = R.id.widget_title_right,
                            badgeId = R.id.widget_badge_right
                        )
                    } else {
                        setViewVisibility(R.id.widget_card_right, View.INVISIBLE)
                    }
                }
            }
        }
    }

    private fun bindCard(
        views: RemoteViews,
        boardCode: String,
        item: WidgetItemSnapshot,
        cardId: Int,
        imgId: Int,
        titleId: Int,
        badgeId: Int
    ) {
        views.setTextViewText(titleId, item.title.ifBlank { "Photo Note" })
        val bmp = LiveBoardWidgetStore.decodeWidgetThumbnail(context, boardCode, item.thumbFileName)
        if (bmp != null) {
            views.setImageViewBitmap(imgId, bmp)
        } else {
            views.setImageViewResource(imgId, R.drawable.ic_widget_photo)
        }
        if (item.badge.isNotBlank()) {
            views.setTextViewText(badgeId, item.badge)
            views.setViewVisibility(badgeId, View.VISIBLE)
        } else {
            views.setViewVisibility(badgeId, View.GONE)
        }
        val fillIntent = Intent().apply {
            putExtra(LiveBoardWidgetProvider.EXTRA_ITEM_ACTION, LiveBoardWidgetProvider.ITEM_ACTION_OPEN_BOARD)
            putExtra(LiveBoardWidgetProvider.EXTRA_BOARD_CODE, boardCode)
            putExtra(LiveBoardWidgetProvider.EXTRA_CATEGORY, item.category)
            putExtra(LiveBoardWidgetProvider.EXTRA_ITEM_ID, item.id)
        }
        views.setOnClickFillInIntent(cardId, fillIntent)
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 2

    override fun getItemId(position: Int): Long {
        val row = rows.getOrNull(position) ?: return position.toLong()
        return when (row) {
            is WidgetListRow.CategoryHeader -> ("hdr_${row.category}").hashCode().toLong()
            is WidgetListRow.PhotoPair -> ("pair_${row.left.id}_${row.right?.id.orEmpty()}").hashCode().toLong()
        }
    }

    override fun hasStableIds(): Boolean = true
}
