package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.CategorySortHelper
import com.example.data.model.ChecklistItem
import com.example.data.model.PiecesLeftEntry
import com.example.data.model.SharedBillLink
import com.example.data.model.SharedChecklist
import com.example.data.model.SharedChecklistItem
import com.example.data.model.resolvePiecesLeftHistory
import java.io.File
import java.net.URLEncoder

data class HtmlChecklistItem(
    val title: String,
    val sharedName: String = "",
    val hideNameInExport: Boolean = false,
    val quantity: String = "",
    val notes: String = "",
    val isChecked: Boolean = false,
    val imageBase64: String = "",
    val extraImagesBase64: List<String> = emptyList(),
    val updatedAt: Long = 0L,
    val partyName: String = "",
    val price: String = "",
    val purchase: String = "",
    val category: String = "",
    val tags: String = "",
    val piecesLeft: String = "",
    val piecesLeftDate: String = "",
    val piecesLeftHistory: List<PiecesLeftEntry> = emptyList()
) {
    fun resolvedDisplayTitle(): String =
        if (hideNameInExport) sharedName.trim() else title
}

object ShareUtils {
    const val DEFAULT_WEB_BASE_URL = "https://nandwanifamily242l-hash.github.io/SHOPKEEP"
    private const val PREFS_NAME = "shopkeep_share_prefs"
    private const val KEY_CUSTOM_WEB_URL = "custom_web_base_url"

    fun getWebBaseUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_CUSTOM_WEB_URL, null)?.trim()?.trimEnd('/')
        return if (!saved.isNullOrBlank()) saved else DEFAULT_WEB_BASE_URL
    }

    fun setCustomWebBaseUrl(context: Context, rawUrl: String) {
        val normalized = rawUrl.trim().trimEnd('/').let { url ->
            if (url.isBlank()) ""
            else if (url.startsWith("http://") || url.startsWith("https://")) url
            else "https://$url"
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_WEB_URL, normalized)
            .apply()
    }

    fun buildPublicLandingUrl(baseUrl: String = DEFAULT_WEB_BASE_URL): String {
        val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { DEFAULT_WEB_BASE_URL }
        return "$cleanBase/"
    }

    fun buildPublicLandingUrl(context: Context): String =
        buildPublicLandingUrl(getWebBaseUrl(context))

    fun buildLiveWebUrl(shareCode: String, baseUrl: String = DEFAULT_WEB_BASE_URL): String {
        val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { DEFAULT_WEB_BASE_URL }
        return "$cleanBase/?checklist=${URLEncoder.encode(shareCode.trim().uppercase(), "UTF-8")}"
    }

    fun buildLiveWebUrl(context: Context, shareCode: String): String =
        buildLiveWebUrl(shareCode, getWebBaseUrl(context))

    fun buildAppLink(shareCode: String): String =
        "shopkeep://checklist/${shareCode.trim().uppercase()}"

    fun buildBillsLiveWebUrl(shareCode: String, baseUrl: String = DEFAULT_WEB_BASE_URL): String {
        val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { DEFAULT_WEB_BASE_URL }
        return "$cleanBase/?bills=${URLEncoder.encode(shareCode.trim().uppercase(), "UTF-8")}"
    }

    fun buildBillsLiveWebUrl(context: Context, shareCode: String): String =
        buildBillsLiveWebUrl(shareCode, getWebBaseUrl(context))

    fun buildBillsAppLink(shareCode: String): String =
        "shopkeep://bills/${shareCode.trim().uppercase()}"

    fun openWebUrlInBrowser(context: Context, url: String) {
        val uri = Uri.parse(url)
        val viewIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val browserProbe = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val pm = context.packageManager
        val resolvedBrowsers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(browserProbe, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(browserProbe, PackageManager.MATCH_DEFAULT_ONLY)
        }.mapNotNull { it.activityInfo?.packageName }
            .filter { it != context.packageName }
            .distinct()

        if (resolvedBrowsers.isNotEmpty()) {
            val browserPackage = resolvedBrowsers.firstOrNull { pkg ->
                pkg.contains("chrome", ignoreCase = true) ||
                    pkg.contains("browser", ignoreCase = true) ||
                    pkg.contains("firefox", ignoreCase = true) ||
                    pkg.contains("edge", ignoreCase = true) ||
                    pkg.contains("opera", ignoreCase = true) ||
                    pkg.contains("brave", ignoreCase = true)
            } ?: resolvedBrowsers.first()

            val explicitBrowserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                `package` = browserPackage
            }
            try {
                context.startActivity(explicitBrowserIntent)
                return
            } catch (_: Exception) {
                // Fall back to generic VIEW intent below
            }
        }
        context.startActivity(viewIntent)
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    fun shareText(context: Context, subject: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share via"))
    }

    fun shareViaWhatsApp(context: Context, text: String) {
        val encoded = URLEncoder.encode(text, "UTF-8")
        val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=$encoded"))
        try {
            context.startActivity(waIntent)
        } catch (_: Exception) {
            shareText(context, "ShopKeep Checklist", text)
        }
    }

    fun shareViaSms(context: Context, text: String) {
        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
            putExtra("sms_body", text)
        }
        try {
            context.startActivity(smsIntent)
        } catch (_: Exception) {
            shareText(context, "ShopKeep Checklist", text)
        }
    }

    fun buildPersonalChecklistText(items: List<ChecklistItem>): String {
        val grouped = items.filter { !it.isDeleted }
            .groupBy { it.category }
            .toSortedMap { a, b -> CategorySortHelper.compareNaturally(a, b) }
        return buildString {
            appendLine("ShopKeep Restock Checklist")
            appendLine("========================")
            grouped.forEach { (cat, list) ->
                appendLine()
                appendLine("[$cat]")
                list.sortedWith { a, b -> CategorySortHelper.compareNaturally(a.title, b.title) }
                    .forEach { item ->
                        val mark = if (item.isChecked) "[x]" else "[ ]"
                        val qty = if (item.quantity.isNotBlank()) " (${item.quantity})" else ""
                        appendLine("$mark ${item.title}$qty")
                    }
            }
        }
    }

    fun buildSharedBoardShareMessage(
        context: Context,
        board: SharedChecklist,
        items: List<SharedChecklistItem>,
        usePublicLandingLink: Boolean = false
    ): String {
        val webUrl = if (usePublicLandingLink) {
            buildPublicLandingUrl(context)
        } else {
            buildLiveWebUrl(context, board.shareCode)
        }
        val pendingCount = items.count { !it.isChecked }
        return buildString {
            appendLine("ShopKeep Live Checklist: ${board.title}")
            appendLine("$pendingCount pending • ${items.size} total items")
            appendLine()
            appendLine("Open \"${board.title}\" live in browser (no app needed):")
            appendLine(webUrl)
        }
    }

    fun buildSharedBillsShareMessage(
        context: Context,
        link: SharedBillLink
    ): String {
        val webUrl = buildBillsLiveWebUrl(context, link.shareCode)
        val scope = if (link.categoryFilter.isBlank() || link.categoryFilter.equals("All", ignoreCase = true)) {
            "All Categories"
        } else {
            link.categoryFilter
        }
        return buildString {
            appendLine("ShopKeep Private Bills Tab: ${link.title}")
            appendLine("Scope: $scope • ${link.billCount} bills • ${link.articleCount} articles")
            if (link.allowedEmails.isNotEmpty()) {
                appendLine("Restricted access: Sign in with your invited Google email to view.")
            }
            appendLine()
            appendLine("Open Bills link:")
            appendLine(webUrl)
        }
    }

    fun shareViaEmail(
        context: Context,
        emails: List<String>,
        subject: String,
        body: String
    ) {
        val cleaned = emails.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val emailIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            if (cleaned.isNotEmpty()) {
                putExtra(Intent.EXTRA_EMAIL, cleaned.toTypedArray())
            }
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            context.startActivity(Intent.createChooser(emailIntent, "Send Bills Link via Email"))
        } catch (_: Exception) {
            shareText(context, subject, body)
        }
    }

    fun buildChecklistHtml(
        title: String,
        sections: List<Pair<String, List<HtmlChecklistItem>>>
    ): String {
        val totalItems = sections.sumOf { it.second.size }
        val pendingItems = sections.sumOf { (_, list) -> list.count { !it.isChecked } }
        val photoCount = sections.sumOf { (_, list) ->
            list.sumOf { item -> (listOf(item.imageBase64) + item.extraImagesBase64).count { it.isNotBlank() } }
        }

        return buildString(65536) {
            append(
                """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>${escapeHtml(title)}</title>
                  <style>
                    * { box-sizing: border-box; }
                    body { font-family: system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; background: #f4f6fb; color: #121826; margin: 0; padding: 14px; }
                    .container { max-width: 960px; margin: 0 auto; display: grid; gap: 14px; }
                    .header-card { background: #1a3878; color: #fff; border-radius: 16px; padding: 16px 18px; box-shadow: 0 6px 24px rgba(18,24,38,0.12); }
                    .header-card h1 { margin: 0; font-size: 20px; }
                    .header-meta { margin: 6px 0 0; font-size: 13px; opacity: 0.88; }
                    .cat-card { background: #fff; border-radius: 14px; padding: 14px; border: 1px solid #e2e8f0; box-shadow: 0 4px 14px rgba(18,24,38,0.05); }
                    .cat-header { display: flex; justify-content: space-between; align-items: center; gap: 8px; margin-bottom: 10px; }
                    .cat-header h2 { margin: 0; font-size: 15px; color: #1a3878; text-transform: uppercase; letter-spacing: 0.04em; }
                    .cat-badge { font-size: 11px; font-weight: 700; color: #475569; background: #f1f5f9; padding: 3px 9px; border-radius: 999px; }
                    .photo-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 10px; margin-bottom: 10px; }
                    @media (max-width: 900px) { .photo-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); } }
                    @media (max-width: 600px) { body { padding: 10px; } .cat-card { padding: 12px; } .photo-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; } }
                    .photo-card { border: 2px solid #e2e8f0; border-radius: 12px; overflow: hidden; background: #f8fafc; display: flex; flex-direction: column; min-width: 0; }
                    .photo-card.checked { border-color: #1a3878; background: #eef2ff; }
                    .photo-wrap { position: relative; width: 100%; aspect-ratio: 4 / 3; background: #0f172a; overflow: hidden; }
                    .photo-wrap img { width: 100%; height: 100%; object-fit: cover; display: block; cursor: pointer; }
                    .mark-circle { position: absolute; top: 6px; left: 6px; width: 28px; height: 28px; border-radius: 999px; border: 2px solid #fff; background: rgba(0,0,0,0.48); color: #fff; font-weight: 800; font-size: 14px; display: grid; place-items: center; cursor: pointer; box-shadow: 0 2px 6px rgba(0,0,0,0.35); }
                    .photo-card.checked .mark-circle { background: #1a3878; }
                    .photo-info { padding: 8px 9px; min-width: 0; border-top: 1px solid #e2e8f0; background: #ffffff; display: grid; gap: 3px; }
                    .photo-footer-head { display: flex; align-items: center; justify-content: space-between; gap: 6px; cursor: pointer; }
                    .photo-footer-toggle { border: none; background: #eef2ff; color: #1a3878; border-radius: 6px; font-size: 11px; font-weight: 800; width: 22px; height: 22px; display: grid; place-items: center; cursor: pointer; flex-shrink: 0; padding: 0; }
                    .photo-footer-body { display: grid; gap: 3px; }
                    .photo-info.collapsed .photo-footer-body { display: none; }
                    .photo-info.collapsed .photo-title { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
                    .photo-title { font-size: 12px; font-weight: 700; color: #121826; line-height: 1.3; word-break: break-word; flex: 1; min-width: 0; }
                    .photo-card.checked .photo-title { text-decoration: line-through; color: #475569; }
                    .photo-badges { display: flex; flex-wrap: wrap; gap: 4px; }
                    .photo-badge-cat { font-size: 10px; font-weight: 700; color: #1a3878; background: #eef2ff; padding: 1px 6px; border-radius: 6px; }
                    .photo-badge-party { font-size: 10px; font-weight: 600; color: #7c2d12; background: #ffedd5; padding: 1px 6px; border-radius: 6px; }
                    .photo-sub { font-size: 11px; color: #475569; line-height: 1.35; word-break: break-word; }
                    .photo-tags { font-size: 11px; font-weight: 600; color: #0f766e; word-break: break-word; }
                    .photo-notes { font-size: 11px; color: #64748b; line-height: 1.35; word-break: break-word; }
                    .text-row { display: flex; align-items: center; gap: 10px; padding: 8px 4px; border-top: 1px solid #eef1f8; cursor: pointer; }
                    .text-row input[type="checkbox"] { width: 18px; height: 18px; flex-shrink: 0; cursor: pointer; }
                    .text-main { flex: 1; min-width: 0; }
                    .text-title { font-size: 14px; font-weight: 500; }
                    .text-row.checked .text-title { text-decoration: line-through; color: #64748b; }
                    .text-notes { font-size: 12px; color: #64748b; }
                    .qty { font-size: 12px; color: #1a3878; background: #eef1f8; padding: 3px 8px; border-radius: 999px; font-weight: 600; flex-shrink: 0; }
                    .marked-label { font-size: 12px; font-weight: 700; color: #64748b; margin: 10px 0 6px; }
                    .hidden { display: none !important; }
                    .lightbox { position: fixed; inset: 0; background: rgba(15, 23, 42, 0.85); display: grid; place-items: center; padding: 16px; z-index: 999; }
                    .lightbox-box { background: #fff; border-radius: 16px; max-width: 560px; width: 100%; max-height: 92vh; overflow-y: auto; }
                    .lightbox-box img { width: 100%; max-height: 55vh; object-fit: contain; background: #0f172a; display: block; }
                    .lightbox-bar { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 12px 16px; font-weight: 600; }
                    .lightbox-fields { padding: 0 16px 14px; display: grid; gap: 6px; font-size: 12px; color: #334155; }
                    .lightbox-fields b { color: #1a3878; }
                    .pieces-table-title { margin-top: 6px; font-weight: 700; color: #1a3878; font-size: 12px; }
                    .pieces-table { width: 100%; border-collapse: collapse; margin-top: 2px; border: 1px solid #cbd5e1; border-radius: 8px; overflow: hidden; }
                    .pieces-table th, .pieces-table td { padding: 6px 10px; text-align: left; border-bottom: 1px solid #e2e8f0; font-size: 12px; }
                    .pieces-table th { background: #eef2ff; color: #1a3878; font-weight: 700; }
                    .pieces-table tr:nth-child(even) td { background: #f8fafc; }
                    .pieces-table tr:last-child td { border-bottom: none; }
                    .lightbox-btn { border: none; background: #1a3878; color: #fff; border-radius: 8px; padding: 8px 14px; font-weight: 600; cursor: pointer; }
                    .photo-count-pill { position: absolute; right: 6px; bottom: 6px; background: rgba(15,23,42,0.78); color: #fff; font-size: 11px; font-weight: 700; padding: 2px 7px; border-radius: 999px; pointer-events: none; }
                    .lb-thumbs { display: flex; gap: 6px; padding: 8px 16px 0; overflow-x: auto; }
                    .lb-thumb { width: 52px; height: 52px; object-fit: cover; border-radius: 8px; border: 2px solid transparent; cursor: pointer; flex-shrink: 0; }
                    .lb-thumb.active { border-color: #1a3878; }
                  </style>
                </head>
                <body>
                  <div class="container">
                    <header class="header-card">
                      <h1>${escapeHtml(title)}</h1>
                      <p class="header-meta" id="overallMeta">$pendingItems pending &bull; $totalItems items ($photoCount photos)</p>
                    </header>
                """.trimIndent()
            )

            sections.forEach { (category, list) ->
                val unmarkedPhotos = list.filter { it.imageBase64.isNotBlank() && !it.isChecked }
                val unmarkedText = list.filter { it.imageBase64.isBlank() && !it.isChecked }
                val markedText = list.filter { it.imageBase64.isBlank() && it.isChecked }
                    .sortedWith { a, b ->
                        CategorySortHelper.compareNaturally(a.resolvedDisplayTitle(), b.resolvedDisplayTitle())
                    }
                val markedPhotos = list.filter { it.imageBase64.isNotBlank() && it.isChecked }
                    .sortedWith { a, b ->
                        CategorySortHelper.compareNaturally(a.resolvedDisplayTitle(), b.resolvedDisplayTitle())
                    }
                val catPending = list.count { !it.isChecked }

                append("<section class=\"cat-card\">")
                append("<div class=\"cat-header\"><h2>${escapeHtml(category)}</h2><span class=\"cat-badge\">$catPending pending &bull; ${list.size}</span></div>")

                append("<div class=\"photo-grid unmarked-grid${if (unmarkedPhotos.isEmpty()) " hidden" else ""}\">")
                unmarkedPhotos.forEach { item ->
                    appendPhotoCardHtml(this, item, checked = false)
                }
                append("</div>")

                val orderedText = unmarkedText + markedText
                if (orderedText.isNotEmpty()) {
                    append("<div class=\"text-list\">")
                    orderedText.forEach { item ->
                        val checkedClass = if (item.isChecked) " checked" else ""
                        val checkedAttr = if (item.isChecked) "checked" else ""
                        append("<label class=\"text-row$checkedClass\">")
                        append("<input type=\"checkbox\" $checkedAttr />")
                        append("<span class=\"text-main\"><span class=\"text-title\">${escapeHtml(item.title)}</span>")
                        if (item.notes.isNotBlank()) {
                            append("<span class=\"text-notes\"> &bull; ${escapeHtml(item.notes)}</span>")
                        }
                        append("</span>")
                        if (item.quantity.isNotBlank()) {
                            append("<span class=\"qty\">${escapeHtml(item.quantity)}</span>")
                        }
                        append("</label>")
                    }
                    append("</div>")
                }

                append("<div class=\"marked-block${if (markedPhotos.isEmpty()) " hidden" else ""}\">")
                append("<div class=\"marked-label\">Marked (${markedPhotos.size})</div>")
                append("<div class=\"photo-grid marked-grid\">")
                markedPhotos.forEach { item ->
                    appendPhotoCardHtml(this, item, checked = true)
                }
                append("</div></div>")
                append("</section>")
            }

            append(
                """
                  </div>
                  <div id="lightbox" class="lightbox hidden">
                    <div class="lightbox-box">
                      <img id="lbImg" alt="Photo Preview" />
                      <div id="lbThumbs" class="lb-thumbs hidden"></div>
                      <div class="lightbox-bar">
                        <span id="lbTitle">Photo Note</span>
                        <button id="lbClose" type="button" class="lightbox-btn">Close</button>
                      </div>
                      <div id="lbFields" class="lightbox-fields"></div>
                    </div>
                  </div>
                  <script>
                    (function () {
                      const lb = document.getElementById("lightbox");
                      const lbImg = document.getElementById("lbImg");
                      const lbThumbs = document.getElementById("lbThumbs");
                      const lbTitle = document.getElementById("lbTitle");
                      const lbFields = document.getElementById("lbFields");
                      document.getElementById("lbClose").addEventListener("click", () => lb.classList.add("hidden"));
                      lb.addEventListener("click", (e) => { if (e.target === lb) lb.classList.add("hidden"); });

                      function refreshCounts() {
                        let total = 0, pending = 0, photos = 0;
                        document.querySelectorAll(".cat-card").forEach((cat) => {
                          const pCards = cat.querySelectorAll(".photo-card");
                          const tRows = cat.querySelectorAll(".text-row");
                          const catTotal = pCards.length + tRows.length;
                          let catPending = 0;
                          pCards.forEach((c) => { if (!c.classList.contains("checked")) catPending++; });
                          tRows.forEach((r) => { if (!r.classList.contains("checked")) catPending++; });
                          total += catTotal;
                          pending += catPending;
                          photos += pCards.length;
                          const badge = cat.querySelector(".cat-badge");
                          if (badge) badge.textContent = catPending + " pending \u2022 " + catTotal;
                          const uGrid = cat.querySelector(".unmarked-grid");
                          const mBlock = cat.querySelector(".marked-block");
                          const mGrid = cat.querySelector(".marked-grid");
                          const mLabel = cat.querySelector(".marked-label");
                          if (uGrid) uGrid.classList.toggle("hidden", uGrid.children.length === 0);
                          if (mBlock && mGrid) {
                            const mCount = mGrid.children.length;
                            mBlock.classList.toggle("hidden", mCount === 0);
                            if (mLabel) mLabel.textContent = "Marked (" + mCount + ")";
                          }
                        });
                        const meta = document.getElementById("overallMeta");
                        if (meta) meta.textContent = pending + " pending \u2022 " + total + " items (" + photos + " photos)";
                      }

                      document.querySelectorAll(".photo-card").forEach((card) => {
                        const img = card.querySelector("img");
                        const titleEl = card.querySelector(".photo-title");
                        const circle = card.querySelector(".mark-circle");
                        if (img) {
                          img.addEventListener("click", () => {
                            lbImg.src = img.src;
                            if (lbThumbs) {
                              lbThumbs.innerHTML = "";
                              let photosList = [img.src];
                              try {
                                const parsed = JSON.parse(card.dataset.photos || "[]");
                                if (Array.isArray(parsed) && parsed.length > 0) photosList = parsed;
                              } catch (_e) {}
                              if (photosList.length > 1) {
                                lbThumbs.classList.remove("hidden");
                                photosList.forEach((srcUrl, pIdx) => {
                                  const tImg = document.createElement("img");
                                  tImg.src = srcUrl;
                                  tImg.className = "lb-thumb" + (pIdx === 0 ? " active" : "");
                                  tImg.addEventListener("click", () => {
                                    lbImg.src = srcUrl;
                                    lbThumbs.querySelectorAll(".lb-thumb").forEach((el, elIdx) => {
                                      el.classList.toggle("active", elIdx === pIdx);
                                    });
                                  });
                                  lbThumbs.appendChild(tImg);
                                });
                              } else {
                                lbThumbs.classList.add("hidden");
                              }
                            }
                            lbTitle.textContent = titleEl ? titleEl.textContent : "Photo Note";
                            if (lbFields) {
                              lbFields.innerHTML = "";
                              const hideName = card.dataset.hideName === "1";
                              const pairs = [
                                ...(hideName ? [] : [["1. Name", card.dataset.name || ""]]),
                                ["Shared Name", card.dataset.sharedName || ""],
                                ["2. Party Name", card.dataset.party || ""],
                                ["3. Price", card.dataset.price || ""],
                                ["Quantity", card.dataset.quantity || ""],
                                ["4. Purchase", card.dataset.purchase || ""],
                                ["Profit %", card.dataset.profit || ""],
                                ["5. Category", card.dataset.category || ""],
                                ["6. Tags", card.dataset.tags || ""],
                                ["7. Notes", card.dataset.notes || ""],
                                ["Pieces Left", card.dataset.piecesLeft || ""],
                                ["Stock Date", card.dataset.piecesDate || ""]
                              ].filter((entry) => entry[1].trim() !== "");
                              pairs.forEach(([k, v]) => {
                                const row = document.createElement("div");
                                const b = document.createElement("b");
                                b.textContent = k + ": ";
                                row.appendChild(b);
                                row.appendChild(document.createTextNode(v));
                                lbFields.appendChild(row);
                              });
                              try {
                                const history = JSON.parse(card.dataset.piecesHistory || "[]");
                                if (Array.isArray(history) && history.length > 0) {
                                  const hTitle = document.createElement("div");
                                  hTitle.className = "pieces-table-title";
                                  hTitle.textContent = "Pieces Left History (" + history.length + ")";
                                  lbFields.appendChild(hTitle);
                                  const tbl = document.createElement("table");
                                  tbl.className = "pieces-table";
                                  const thead = document.createElement("thead");
                                  const hRow = document.createElement("tr");
                                  ["Date", "Pieces Left"].forEach((col) => {
                                    const th = document.createElement("th");
                                    th.textContent = col;
                                    hRow.appendChild(th);
                                  });
                                  thead.appendChild(hRow);
                                  tbl.appendChild(thead);
                                  const tbody = document.createElement("tbody");
                                  history.forEach((entry) => {
                                    const tr = document.createElement("tr");
                                    const tdDate = document.createElement("td");
                                    tdDate.textContent = (entry && entry.date) ? entry.date : "\u2014";
                                    const tdCount = document.createElement("td");
                                    tdCount.textContent = (entry && entry.piecesLeft) ? entry.piecesLeft : "\u2014";
                                    tr.appendChild(tdDate);
                                    tr.appendChild(tdCount);
                                    tbody.appendChild(tr);
                                  });
                                  tbl.appendChild(tbody);
                                  lbFields.appendChild(tbl);
                                }
                              } catch (_err) {}
                            }
                            lb.classList.remove("hidden");
                          });
                        }
                        if (circle) {
                          circle.addEventListener("click", (e) => {
                            e.stopPropagation();
                            const cat = card.closest(".cat-card");
                            const nextChecked = !card.classList.contains("checked");
                            card.classList.toggle("checked", nextChecked);
                            circle.textContent = nextChecked ? "\u2713" : "";
                            const target = nextChecked ? cat.querySelector(".marked-grid") : cat.querySelector(".unmarked-grid");
                            if (target) target.appendChild(card);
                            refreshCounts();
                          });
                        }
                        const footerInfo = card.querySelector(".photo-info");
                        const footerHead = card.querySelector(".photo-footer-head");
                        const footerToggle = card.querySelector(".photo-footer-toggle");
                        if (footerInfo && footerHead && footerToggle) {
                          footerHead.addEventListener("click", (e) => {
                            e.stopPropagation();
                            const nextCollapsed = !footerInfo.classList.contains("collapsed");
                            footerInfo.classList.toggle("collapsed", nextCollapsed);
                            footerToggle.textContent = nextCollapsed ? "\u25BE" : "\u25B4";
                            footerToggle.setAttribute("aria-expanded", String(!nextCollapsed));
                          });
                        }
                      });

                      document.querySelectorAll(".text-row input[type='checkbox']").forEach((cb) => {
                        cb.addEventListener("change", () => {
                          const row = cb.closest(".text-row");
                          if (row) row.classList.toggle("checked", cb.checked);
                          refreshCounts();
                        });
                      });
                    })();
                  </script>
                </body>
                </html>
                """.trimIndent()
            )
        }
    }

    private fun appendPhotoCardHtml(sb: StringBuilder, item: HtmlChecklistItem, checked: Boolean) {
        val allPhotos = (listOf(item.imageBase64.trim()) + item.extraImagesBase64.map { it.trim() })
            .filter { it.isNotEmpty() }
        val allDataSrcs = allPhotos.map { raw ->
            if (raw.startsWith("data:")) raw else "data:image/jpeg;base64,$raw"
        }
        val dataSrc = allDataSrcs.firstOrNull().orEmpty()
        val photosJson = allDataSrcs.joinToString(prefix = "[", postfix = "]") { "\"${escapeJson(it)}\"" }
        val resolvedProfit = com.example.data.model.resolveDisplayProfitPercentage("", item.price, item.purchase)
        val subParts = mutableListOf<String>()
        if (item.price.isNotBlank()) subParts.add("Price: ${item.price.trim()}")
        if (item.quantity.isNotBlank()) subParts.add("Qty: ${item.quantity.trim()}")
        if (item.purchase.isNotBlank()) subParts.add("Pur: ${item.purchase.trim()}")
        if (resolvedProfit.isNotBlank()) subParts.add("Profit: $resolvedProfit")
        val piecesSummary = com.example.ui.checklist.formatPiecesLeftSummary(item.piecesLeft, item.piecesLeftDate)
        if (piecesSummary.isNotBlank()) subParts.add(piecesSummary)
        val sub = subParts.joinToString(" • ")
        val resolvedHistory = resolvePiecesLeftHistory(
            history = item.piecesLeftHistory,
            legacyPiecesLeft = item.piecesLeft,
            legacyPiecesLeftDate = item.piecesLeftDate
        )
        val historyJson = resolvedHistory.joinToString(prefix = "[", postfix = "]") { entry ->
            "{\"id\":\"${escapeJson(entry.id)}\",\"date\":\"${escapeJson(entry.date)}\",\"piecesLeft\":\"${escapeJson(entry.piecesLeft)}\",\"recordedAt\":${entry.recordedAt}}"
        }
        sb.append("<div class=\"photo-card${if (checked) " checked" else ""}\"")
        sb.append(" data-name=\"${escapeHtml(item.title.ifBlank { "Photo Note" })}\"")
        sb.append(" data-shared-name=\"${escapeHtml(item.sharedName.trim())}\"")
        sb.append(" data-hide-name=\"${if (item.hideNameInExport) "1" else "0"}\"")
        sb.append(" data-party=\"${escapeHtml(item.partyName.trim())}\"")
        sb.append(" data-price=\"${escapeHtml(item.price.trim())}\"")
        sb.append(" data-quantity=\"${escapeHtml(item.quantity.trim())}\"")
        sb.append(" data-purchase=\"${escapeHtml(item.purchase.trim())}\"")
        sb.append(" data-profit=\"${escapeHtml(resolvedProfit)}\"")
        sb.append(" data-category=\"${escapeHtml(item.category.trim())}\"")
        sb.append(" data-tags=\"${escapeHtml(item.tags.trim())}\"")
        sb.append(" data-notes=\"${escapeHtml(item.notes.trim())}\"")
        sb.append(" data-pieces-left=\"${escapeHtml(item.piecesLeft.trim())}\"")
        sb.append(" data-pieces-date=\"${escapeHtml(item.piecesLeftDate.trim())}\"")
        sb.append(" data-pieces-history=\"${escapeHtml(historyJson)}\"")
        sb.append(" data-photos=\"${escapeHtml(photosJson)}\">")
        sb.append("<div class=\"photo-wrap\">")
        sb.append("<img src=\"${escapeHtml(dataSrc)}\" alt=\"${escapeHtml(item.title.ifBlank { "Photo Note" })}\" loading=\"lazy\" />")
        sb.append("<button type=\"button\" class=\"mark-circle\" title=\"Mark or Unmark\">${if (checked) "✓" else ""}</button>")
        if (allDataSrcs.size > 1) {
            sb.append("<span class=\"photo-count-pill\">${allDataSrcs.size} photos</span>")
        }
        sb.append("</div>")
        val hasFooterDetails = item.category.isNotBlank() ||
            item.partyName.isNotBlank() ||
            sub.isNotBlank() ||
            item.tags.isNotBlank() ||
            item.notes.isNotBlank()
        sb.append("<div class=\"photo-info\">")
        sb.append("<div class=\"photo-footer-head\">")
        sb.append("<div class=\"photo-title\">${escapeHtml(item.title.ifBlank { "Photo Note" })}</div>")
        if (hasFooterDetails) {
            sb.append("<button type=\"button\" class=\"photo-footer-toggle\" aria-expanded=\"true\" title=\"Collapse or expand details\">&#9652;</button>")
        }
        sb.append("</div>")
        if (hasFooterDetails) {
            sb.append("<div class=\"photo-footer-body\">")
            if (item.category.isNotBlank() || item.partyName.isNotBlank()) {
                sb.append("<div class=\"photo-badges\">")
                if (item.category.isNotBlank()) {
                    sb.append("<span class=\"photo-badge-cat\">${escapeHtml(item.category.trim())}</span>")
                }
                if (item.partyName.isNotBlank()) {
                    sb.append("<span class=\"photo-badge-party\">Party: ${escapeHtml(item.partyName.trim())}</span>")
                }
                sb.append("</div>")
            }
            if (sub.isNotBlank()) {
                sb.append("<div class=\"photo-sub\">${escapeHtml(sub)}</div>")
            }
            if (item.tags.isNotBlank()) {
                sb.append("<div class=\"photo-tags\">#${escapeHtml(item.tags.trim())}</div>")
            }
            if (item.notes.isNotBlank()) {
                sb.append("<div class=\"photo-notes\">${escapeHtml(item.notes.trim())}</div>")
            }
            sb.append("</div>")
        }
        sb.append("</div></div>")
    }

    fun exportChecklistHtmlFile(
        context: Context,
        title: String,
        sections: List<Pair<String, List<HtmlChecklistItem>>>
    ) {
        val dir = File(context.cacheDir, "checklists").apply { mkdirs() }
        val file = File(dir, "shopkeep_checklist_${System.currentTimeMillis()}.html")
        val html = buildChecklistHtml(title = title, sections = sections)
        file.writeText(html, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/html"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Interactive Checklist"))
    }

    fun exportInventoryCsvFile(
        context: Context,
        title: String,
        csvContent: String
    ) {
        val dir = File(context.cacheDir, "inventory").apply { mkdirs() }
        val file = File(dir, "shopkeep_inventory_sheet_${System.currentTimeMillis()}.csv")
        file.writeText(csvContent, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Inventory Sheet (CSV)"))
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun escapeJson(text: String): String = buildString(text.length + 8) {
        for (ch in text) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else -> {
                    if (ch.code < 0x20) {
                        append("\\u")
                        append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        append(ch)
                    }
                }
            }
        }
    }
}
