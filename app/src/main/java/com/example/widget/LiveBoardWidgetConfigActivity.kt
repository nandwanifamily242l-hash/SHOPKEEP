package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ShopKeepTheme
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class LiveBoardWidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setResult(Activity.RESULT_CANCELED)
        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContent {
            ShopKeepTheme {
                WidgetConfigScreen(
                    appWidgetId = appWidgetId,
                    onSave = { boardCode, selectedCat ->
                        LiveBoardWidgetStore.saveWidgetConfig(this, appWidgetId, boardCode, selectedCat)
                        val manager = AppWidgetManager.getInstance(this)
                        LiveBoardWidgetProvider.updateAppWidget(this, manager, appWidgetId)
                        val result = Intent().apply {
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        }
                        setResult(Activity.RESULT_OK, result)
                        finish()
                    },
                    onCancel = { finish() }
                )
            }
        }
    }
}

@Composable
private fun WidgetConfigScreen(
    appWidgetId: Int,
    onSave: (boardCode: String, selectedCategory: String) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isSignedIn = remember { runCatching { FirebaseAuth.getInstance().currentUser != null }.getOrDefault(false) }

    var boards by remember { mutableStateOf(LiveBoardWidgetStore.loadSnapshots(context)) }
    var isRefreshing by remember { mutableStateOf(false) }
    val initialCfg = remember { LiveBoardWidgetStore.getWidgetConfig(context, appWidgetId) }
    var selectedBoardCode by remember {
        mutableStateOf(
            LiveBoardWidgetStore.resolveBoardForWidget(boards, initialCfg.boardCode)?.shareCode.orEmpty()
        )
    }
    var selectedCategory by remember { mutableStateOf(initialCfg.selectedCategory) }

    LaunchedEffect(Unit) {
        if (boards.isEmpty() && isSignedIn) {
            isRefreshing = true
            runCatching { LiveBoardWidgetStore.refreshFromFirestore(context, forceServer = false) }
            val loaded = LiveBoardWidgetStore.loadSnapshots(context)
            boards = loaded
            if (selectedBoardCode.isBlank()) {
                selectedBoardCode = loaded.firstOrNull()?.shareCode.orEmpty()
            }
            isRefreshing = false
        }
    }

    val activeBoard = remember(boards, selectedBoardCode) {
        LiveBoardWidgetStore.resolveBoardForWidget(boards, selectedBoardCode)
    }
    val categorySummaries = remember(activeBoard) {
        activeBoard?.let { LiveBoardWidgetStore.buildCategorySummaries(it) }.orEmpty()
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Configure Live Board Widget",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Choose which board and category to display on your home screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isSignedIn) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                isRefreshing = true
                                runCatching { LiveBoardWidgetStore.refreshFromFirestore(context, forceServer = false) }
                                boards = LiveBoardWidgetStore.loadSnapshots(context)
                                if (selectedBoardCode.isBlank()) {
                                    selectedBoardCode = boards.firstOrNull()?.shareCode.orEmpty()
                                }
                                isRefreshing = false
                            }
                        },
                        enabled = !isRefreshing,
                        modifier = Modifier.testTag("widget_config_refresh_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh boards", modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Sync")
                    }
                }
            }

            if (boards.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (isSignedIn) "No live boards found yet" else "Sign in inside ShopKeep first",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "You can still place the widget now—open ShopKeep and your Live Boards will appear automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
            } else {
                Text(
                    text = "Live Board",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(boards, key = { it.shareCode }) { board ->
                        val isSelected = board.shareCode.equals(activeBoard?.shareCode, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            },
                            border = BorderStroke(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    selectedBoardCode = board.shareCode
                                    selectedCategory = WIDGET_ALL_CATEGORIES
                                }
                                .testTag("widget_config_board_${board.shareCode}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = board.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${board.items.size} photo(s) • Code: ${board.shareCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                if (categorySummaries.isNotEmpty()) {
                    Text(
                        text = "Starting Category",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedCategory == WIDGET_ALL_CATEGORIES,
                                onClick = { selectedCategory = WIDGET_ALL_CATEGORIES },
                                label = { Text("All Categories") }
                            )
                        }
                        items(categorySummaries, key = { it.name }) { cat ->
                            FilterChip(
                                selected = selectedCategory.equals(cat.name, ignoreCase = true),
                                onClick = { selectedCategory = cat.name },
                                label = { Text("${cat.name} (${cat.count})") }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onSave(activeBoard?.shareCode.orEmpty(), selectedCategory)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("widget_config_save_button")
                ) {
                    Text("Add Widget")
                }
            }
        }
    }
}
