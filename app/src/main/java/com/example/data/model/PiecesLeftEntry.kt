package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Keep
@IgnoreExtraProperties
data class PiecesLeftEntry(
    val id: String = "",
    val date: String = "",
    val piecesLeft: String = "",
    val recordedAt: Long = System.currentTimeMillis()
)

fun currentStockDateString(): String =
    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())

fun resolvePiecesLeftHistory(
    history: List<PiecesLeftEntry>,
    legacyPiecesLeft: String = "",
    legacyPiecesLeftDate: String = ""
): List<PiecesLeftEntry> {
    val cleaned = history
        .mapNotNull { entry ->
            val cleanDate = entry.date.trim()
            val cleanPieces = entry.piecesLeft.trim()
            if (cleanDate.isBlank() && cleanPieces.isBlank()) {
                null
            } else {
                entry.copy(
                    id = entry.id.ifBlank { UUID.randomUUID().toString() },
                    date = cleanDate,
                    piecesLeft = cleanPieces
                )
            }
        }
    if (cleaned.isNotEmpty()) return cleaned

    val fallbackPieces = legacyPiecesLeft.trim()
    val fallbackDate = legacyPiecesLeftDate.trim()
    return if (fallbackPieces.isNotBlank() || fallbackDate.isNotBlank()) {
        listOf(
            PiecesLeftEntry(
                id = "legacy",
                date = fallbackDate,
                piecesLeft = fallbackPieces,
                recordedAt = 0L
            )
        )
    } else {
        emptyList()
    }
}

fun appendPiecesLeftEntryIfChanged(
    history: List<PiecesLeftEntry>,
    piecesLeft: String,
    piecesLeftDate: String,
    todayDateProvider: () -> String = ::currentStockDateString,
    nowMillis: Long = System.currentTimeMillis()
): List<PiecesLeftEntry> {
    val cleanPieces = piecesLeft.trim()
    val rawDate = piecesLeftDate.trim()
    if (cleanPieces.isBlank() && rawDate.isBlank()) return history

    val resolvedDate = if (rawDate.isNotBlank()) rawDate else todayDateProvider()
    val normalizedExisting = history.filter { it.date.isNotBlank() || it.piecesLeft.isNotBlank() }
    val latest = normalizedExisting.lastOrNull()
    val sameAsLatest = latest != null &&
        latest.date.trim().equals(resolvedDate, ignoreCase = true) &&
        latest.piecesLeft.trim().equals(cleanPieces, ignoreCase = true)

    if (sameAsLatest) return normalizedExisting

    return normalizedExisting + PiecesLeftEntry(
        id = UUID.randomUUID().toString(),
        date = resolvedDate,
        piecesLeft = cleanPieces,
        recordedAt = nowMillis
    )
}

fun finalizePiecesLeftHistory(
    existingHistory: List<PiecesLeftEntry>,
    legacyPiecesLeft: String,
    legacyPiecesLeftDate: String,
    currentPiecesLeft: String,
    currentPiecesLeftDate: String,
    todayDateProvider: () -> String = ::currentStockDateString,
    nowMillis: Long = System.currentTimeMillis()
): List<PiecesLeftEntry> {
    val seeded = if (existingHistory.isNotEmpty()) {
        resolvePiecesLeftHistory(existingHistory)
    } else {
        resolvePiecesLeftHistory(emptyList(), legacyPiecesLeft, legacyPiecesLeftDate)
    }
    return appendPiecesLeftEntryIfChanged(
        history = seeded,
        piecesLeft = currentPiecesLeft,
        piecesLeftDate = currentPiecesLeftDate,
        todayDateProvider = todayDateProvider,
        nowMillis = nowMillis
    )
}

fun upsertPiecesLeftHistoryEntry(
    history: List<PiecesLeftEntry>,
    entryId: String,
    newDate: String,
    newPiecesLeft: String,
    todayDateProvider: () -> String = ::currentStockDateString,
    nowMillis: Long = System.currentTimeMillis()
): List<PiecesLeftEntry> {
    val cleanPieces = newPiecesLeft.trim()
    val rawDate = newDate.trim()
    if (cleanPieces.isBlank() && rawDate.isBlank()) return history
    val resolvedDate = if (rawDate.isNotBlank()) rawDate else todayDateProvider()

    val idx = history.indexOfFirst { it.id == entryId }
    return if (idx >= 0) {
        history.mapIndexed { i, item ->
            if (i == idx) {
                item.copy(
                    id = item.id.ifBlank { UUID.randomUUID().toString() },
                    date = resolvedDate,
                    piecesLeft = cleanPieces
                )
            } else {
                item
            }
        }
    } else {
        history + PiecesLeftEntry(
            id = entryId.ifBlank { UUID.randomUUID().toString() },
            date = resolvedDate,
            piecesLeft = cleanPieces,
            recordedAt = nowMillis
        )
    }
}

fun deletePiecesLeftHistoryEntry(
    history: List<PiecesLeftEntry>,
    entryId: String
): List<PiecesLeftEntry> = history.filterNot { it.id == entryId }

fun latestPiecesSnapshot(
    history: List<PiecesLeftEntry>,
    fallbackPiecesLeft: String = "",
    fallbackPiecesLeftDate: String = ""
): Pair<String, String> {
    val last = history.lastOrNull { it.date.isNotBlank() || it.piecesLeft.isNotBlank() }
    return if (last != null) {
        last.piecesLeft.trim() to last.date.trim()
    } else {
        fallbackPiecesLeft.trim() to fallbackPiecesLeftDate.trim()
    }
}

fun piecesLeftHistoryToMaps(history: List<PiecesLeftEntry>): List<Map<String, Any>> =
    history
        .filter { it.date.isNotBlank() || it.piecesLeft.isNotBlank() }
        .map { entry ->
            mapOf(
                "id" to entry.id.ifBlank { UUID.randomUUID().toString() },
                "date" to entry.date.trim(),
                "piecesLeft" to entry.piecesLeft.trim(),
                "recordedAt" to entry.recordedAt
            )
        }
