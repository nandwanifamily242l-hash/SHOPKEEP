package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName

val DEFAULT_BILL_CATEGORIES = listOf("Suits", "Sarees", "Pant-Shirts")

@Keep
@IgnoreExtraProperties
data class BillCategory(
    @DocumentId val id: String = "",
    val name: String = "",
    @get:PropertyName("isHidden")
    @PropertyName("isHidden")
    val isHidden: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val userId: String = ""
)

@Keep
@IgnoreExtraProperties
data class ShopBill(
    @DocumentId val id: String = "",
    val title: String = "",
    val partyName: String = "",
    val category: String = "Suits",
    val billNumber: String = "",
    val billDate: String = "",
    val totalAmount: String = "",
    val tags: String = "",
    val notes: String = "",
    val billImageBase64: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val userId: String = ""
)

@Keep
@IgnoreExtraProperties
data class BillArticlePhoto(
    @DocumentId val id: String = "",
    val billId: String = "",
    val title: String = "",
    val partyName: String = "",
    val price: String = "",
    val quantity: String = "",
    val purchase: String = "",
    val profitPercentage: String = "",
    val category: String = "Suits",
    val tags: String = "",
    val notes: String = "",
    val piecesLeft: String = "",
    val piecesLeftDate: String = "",
    val piecesLeftHistory: List<PiecesLeftEntry> = emptyList(),
    val imageBase64: String = "",
    val extraImagesBase64: List<String> = emptyList(),
    val sortOrder: Int = 0,
    @get:PropertyName("isBillPage") @PropertyName("isBillPage")
    val isBillPage: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val userId: String = ""
) {
    fun allImagesBase64(): List<String> =
        (listOf(imageBase64) + extraImagesBase64).map { it.trim() }.filter { it.isNotBlank() }
}

fun parseAmountNumber(raw: String): Double? {
    val cleaned = raw.replace(Regex("[^0-9.-]"), "").trim()
    return cleaned.toDoubleOrNull()
}

fun computeProfitPercentage(price: String, purchase: String): String {
    val sell = parseAmountNumber(price) ?: return ""
    val cost = parseAmountNumber(purchase) ?: return ""
    if (cost <= 0.0) return ""
    val pct = ((sell - cost) / cost) * 100.0
    val rounded = kotlin.math.round(pct * 10.0) / 10.0
    return if (rounded % 1.0 == 0.0) {
        "${rounded.toLong()}%"
    } else {
        String.format(java.util.Locale.US, "%.1f%%", rounded)
    }
}

fun resolveDisplayProfitPercentage(
    explicitProfit: String,
    price: String,
    purchase: String
): String {
    val trimmed = explicitProfit.trim()
    if (trimmed.isNotEmpty()) {
        return if (trimmed.endsWith("%")) trimmed else "$trimmed%"
    }
    return computeProfitPercentage(price, purchase)
}

const val MAX_SHARED_BILL_ALLOWED_EMAILS = 50

private val SIMPLE_EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

fun normalizeEmailAddress(raw: String): String =
    raw.trim().lowercase(java.util.Locale.US)

fun isValidEmailAddress(email: String): Boolean {
    val normalized = normalizeEmailAddress(email)
    return normalized.isNotEmpty() && SIMPLE_EMAIL_REGEX.matches(normalized)
}

fun parseAllowedEmails(
    rawInput: String,
    existing: List<String> = emptyList()
): Pair<List<String>, List<String>> {
    val combined = existing.map { normalizeEmailAddress(it) }
        .filter { isValidEmailAddress(it) }
        .toMutableList()
    val invalid = mutableListOf<String>()

    val tokens = rawInput.split(',', ';', '\n', ' ')
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    tokens.forEach { token ->
        val normalized = normalizeEmailAddress(token)
        if (isValidEmailAddress(normalized)) {
            if (normalized !in combined && combined.size < MAX_SHARED_BILL_ALLOWED_EMAILS) {
                combined.add(normalized)
            }
        } else {
            invalid.add(token)
        }
    }

    return combined.distinct().take(MAX_SHARED_BILL_ALLOWED_EMAILS) to invalid
}

@Keep
@IgnoreExtraProperties
data class SharedBillLink(
    @DocumentId val id: String = "",
    val shareCode: String = "",
    val title: String = "Shop Bills",
    val ownerId: String = "",
    val ownerName: String = "",
    val ownerEmail: String = "",
    val allowedEmails: List<String> = emptyList(),
    val categoryFilter: String = "All",
    val partyFilter: String = "All",
    val billCount: Int = 0,
    val articleCount: Int = 0,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class SharedBillBundle(
    val link: SharedBillLink,
    val bills: List<ShopBill>,
    val articlesByBillId: Map<String, List<BillArticlePhoto>>
)

