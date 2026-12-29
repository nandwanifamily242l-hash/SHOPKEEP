package com.example.data.remote

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

data class PhotoMigrationProgress(
    val phase: String = "Scanning photos...",
    val processedDocs: Int = 0,
    val totalDocs: Int = 0,
    val migratedPhotos: Int = 0,
    val failedPhotos: Int = 0,
    val bytesSaved: Long = 0L
)

data class PhotoMigrationResult(
    val migratedDocs: Int,
    val migratedPhotos: Int,
    val skippedAlreadyUrl: Int,
    val failedPhotos: Int,
    val bytesSaved: Long
)

/**
 * Safely moves legacy inline Base64 photos in Firestore out to ImageKit CDN one document at a time.
 * Only updates image fields (`imageBase64`, `extraImagesBase64`, `billImageBase64`) + `updatedAt`.
 * Content-hashed filenames prevent duplicate uploads if re-run.
 */
object ImageKitMigrator {

    private data class MigrationTarget(
        val ref: DocumentReference,
        val folder: String,
        val prefix: String,
        val singleField: String = "imageBase64",
        val extrasField: String? = "extraImagesBase64",
        val primaryValue: String,
        val extrasValues: List<String>
    )

    private suspend fun getPreferringCache(
        query: com.google.firebase.firestore.Query
    ): List<DocumentSnapshot> {
        val cached = runCatching { query.get(Source.CACHE).await().documents }.getOrNull()
        return if (!cached.isNullOrEmpty()) cached else query.get(Source.DEFAULT).await().documents
    }

    private fun isRawBase64(value: String): Boolean {
        val clean = value.trim()
        return clean.isNotEmpty() && !ImageKitService.isImageUrl(clean)
    }

    suspend fun migrateAllUserPhotos(
        firestore: FirebaseFirestore,
        uid: String,
        onProgress: (PhotoMigrationProgress) -> Unit
    ): Result<PhotoMigrationResult> = runCatching {
        if (!ImageKitService.isConfigured()) {
            throw IllegalStateException(
                "Add your ImageKit credentials in the AI Studio Secrets panel first."
            )
        }

        val targets = mutableListOf<MigrationTarget>()
        var skipped = 0

        fun collectDoc(
            doc: DocumentSnapshot,
            folder: String,
            prefix: String,
            singleField: String = "imageBase64",
            extrasField: String? = "extraImagesBase64"
        ) {
            val primary = doc.getString(singleField).orEmpty().trim()
            val extras = if (extrasField != null) {
                (doc.get(extrasField) as? List<*>)?.mapNotNull { it as? String }?.map { it.trim() }
                    .orEmpty()
            } else {
                emptyList()
            }
            val needsPrimary = isRawBase64(primary)
            val needsExtras = extras.any(::isRawBase64)
            if (needsPrimary || needsExtras) {
                targets.add(
                    MigrationTarget(
                        ref = doc.reference,
                        folder = folder,
                        prefix = prefix,
                        singleField = singleField,
                        extrasField = extrasField,
                        primaryValue = primary,
                        extrasValues = extras
                    )
                )
            } else if (primary.isNotEmpty() || extras.any { it.isNotEmpty() }) {
                skipped++
            }
        }

        onProgress(PhotoMigrationProgress(phase = "Scanning Photos tab..."))
        getPreferringCache(firestore.collection("users").document(uid).collection("photos"))
            .forEach { collectDoc(it, "/shopkeep/photos", "photo_${it.id.take(8)}") }

        onProgress(PhotoMigrationProgress(phase = "Scanning Checklist..."))
        getPreferringCache(firestore.collection("users").document(uid).collection("checklist_items"))
            .forEach { collectDoc(it, "/shopkeep/checklist", "chk_${it.id.take(8)}") }

        onProgress(PhotoMigrationProgress(phase = "Scanning Bills & articles..."))
        val billDocs = getPreferringCache(firestore.collection("users").document(uid).collection("bills"))
        billDocs.forEach { billDoc ->
            collectDoc(
                doc = billDoc,
                folder = "/shopkeep/bills",
                prefix = "bill_${billDoc.id.take(8)}",
                singleField = "billImageBase64",
                extrasField = null
            )
            val articlesCol = billDoc.reference.collection("articles")
            getPreferringCache(articlesCol).forEach { artDoc ->
                collectDoc(artDoc, "/shopkeep/bills/${billDoc.id.take(12)}", "art_${artDoc.id.take(8)}")
            }
        }

        onProgress(PhotoMigrationProgress(phase = "Scanning Live Boards..."))
        val boardsQuery = firestore.collection("shared_checklists").whereArrayContains("memberIds", uid)
        val boardDocs = getPreferringCache(boardsQuery)
        boardDocs.forEach { boardDoc ->
            val code = boardDoc.getString("shareCode").orEmpty().ifBlank { boardDoc.id }
            if (code == "PUBLIC_DEFAULT") return@forEach
            getPreferringCache(boardDoc.reference.collection("items")).forEach { itemDoc ->
                collectDoc(itemDoc, "/shopkeep/boards/$code", "brd_${itemDoc.id.take(8)}")
            }
        }

        if (targets.isEmpty()) {
            return@runCatching PhotoMigrationResult(
                migratedDocs = 0,
                migratedPhotos = 0,
                skippedAlreadyUrl = skipped,
                failedPhotos = 0,
                bytesSaved = 0L
            )
        }

        var migratedDocs = 0
        var migratedPhotos = 0
        var failedPhotos = 0
        var bytesSaved = 0L

        targets.forEachIndexed { idx, target ->
            onProgress(
                PhotoMigrationProgress(
                    phase = "Moving photos to ImageKit (${idx + 1}/${targets.size})...",
                    processedDocs = idx,
                    totalDocs = targets.size,
                    migratedPhotos = migratedPhotos,
                    failedPhotos = failedPhotos,
                    bytesSaved = bytesSaved
                )
            )

            var docChanged = false
            val updates = hashMapOf<String, Any>()

            if (isRawBase64(target.primaryValue)) {
                val res = ImageKitService.uploadStrict(
                    rawBase64 = target.primaryValue,
                    folder = target.folder,
                    fileNamePrefix = "${target.prefix}_p"
                )
                res.onSuccess { url ->
                    updates[target.singleField] = url
                    docChanged = true
                    migratedPhotos++
                    bytesSaved += (target.primaryValue.length - url.length).coerceAtLeast(0).toLong()
                }.onFailure {
                    failedPhotos++
                }
            }

            if (target.extrasField != null && target.extrasValues.any(::isRawBase64)) {
                var extrasChanged = false
                val updatedExtras = target.extrasValues.mapIndexed { eIdx, raw ->
                    if (!isRawBase64(raw)) {
                        raw
                    } else {
                        val res = ImageKitService.uploadStrict(
                            rawBase64 = raw,
                            folder = target.folder,
                            fileNamePrefix = "${target.prefix}_e${eIdx + 1}"
                        )
                        res.fold(
                            onSuccess = { url ->
                                extrasChanged = true
                                migratedPhotos++
                                bytesSaved += (raw.length - url.length).coerceAtLeast(0).toLong()
                                url
                            },
                            onFailure = {
                                failedPhotos++
                                raw
                            }
                        )
                    }
                }
                if (extrasChanged) {
                    updates[target.extrasField] = updatedExtras
                    docChanged = true
                }
            }

            if (docChanged) {
                updates["updatedAt"] = System.currentTimeMillis()
                runCatching {
                    target.ref.update(updates).await()
                    migratedDocs++
                }.onFailure {
                    failedPhotos++
                }
            }
        }

        PhotoMigrationResult(
            migratedDocs = migratedDocs,
            migratedPhotos = migratedPhotos,
            skippedAlreadyUrl = skipped,
            failedPhotos = failedPhotos,
            bytesSaved = bytesSaved
        )
    }
}
