package com.example.ui.components

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Base64
import android.util.LruCache
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.math.roundToInt

enum class PhotoFilterPreset(val label: String) {
    ORIGINAL("Original"),
    VIVID("Crisp Stock"),
    WARM("Warm Shop"),
    COOL("Cool LED"),
    BW("Receipt B&W"),
    HIGH_CONTRAST("High Contrast")
}

data class NormalizedStroke(
    val points: List<Pair<Float, Float>>,
    val colorArgb: Long,
    val strokeWidthFraction: Float = 0.01f
)

data class PhotoEditSpec(
    val rotationQuarterTurns: Int = 0,
    val straightenDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val filterPreset: PhotoFilterPreset = PhotoFilterPreset.ORIGINAL,
    val strokes: List<NormalizedStroke> = emptyList()
)

object ImageUtils {

    private val thumbnailCacheMaxKb = (Runtime.getRuntime().maxMemory() / 1024L / 12L)
        .toInt()
        .coerceIn(8 * 1024, 24 * 1024)

    private val thumbnailCache = object : LruCache<String, Bitmap>(thumbnailCacheMaxKb) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    private fun thumbnailCacheKey(base64: String, maxDimension: Int): String? {
        val hash = LibraryPhotoEntry.computeContentHash(base64)
        return if (hash.isEmpty()) null else "${hash}_$maxDimension"
    }

    fun getCachedThumbnail(base64: String, maxDimension: Int = 260): Bitmap? {
        val key = thumbnailCacheKey(base64, maxDimension) ?: return null
        val cached = thumbnailCache.get(key) ?: return null
        return if (!cached.isRecycled) cached else {
            thumbnailCache.remove(key)
            null
        }
    }

    fun decodeThumbnailFromBase64(base64: String, maxDimension: Int = 260): Bitmap? {
        if (base64.isBlank()) return null
        val key = thumbnailCacheKey(base64, maxDimension)
        if (key != null) {
            val cached = thumbnailCache.get(key)
            if (cached != null && !cached.isRecycled) {
                return cached
            }
        }
        val decoded = decodeBitmapInternal(
            base64 = base64,
            maxDimension = maxDimension.coerceAtLeast(96),
            preferRgb565 = true
        ) ?: return null
        if (key != null && !decoded.isRecycled) {
            thumbnailCache.put(key, decoded)
        }
        return decoded
    }

    fun trimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> thumbnailCache.evictAll()
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> thumbnailCache.trimToSize(thumbnailCacheMaxKb / 2)
        }
    }

    fun clearThumbnailCache() {
        thumbnailCache.evictAll()
    }

    fun decodeBitmapFromBase64(base64: String, maxDimension: Int = 0): Bitmap? {
        return decodeBitmapInternal(
            base64 = base64,
            maxDimension = maxDimension,
            preferRgb565 = false
        )
    }

    private fun decodeBitmapInternal(
        base64: String,
        maxDimension: Int,
        preferRgb565: Boolean
    ): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val markerIdx = base64.indexOf("base64,")
            val cleaned = if (markerIdx >= 0) {
                base64.substring(markerIdx + 7).trim()
            } else {
                base64.trim()
            }
            if (cleaned.isEmpty()) return null
            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            if (bytes.isEmpty()) return null
            if (maxDimension > 0) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sampleSize = 1
                while (
                    bounds.outWidth / sampleSize > maxDimension ||
                    bounds.outHeight / sampleSize > maxDimension
                ) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    if (preferRgb565) {
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            } else {
                val decodeOpts = if (preferRgb565) {
                    BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                } else {
                    null
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun decodeBitmapFromUri(context: Context, uri: Uri, maxDimension: Int = 1280): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            var sampleSize = 1
            if (boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
                while (
                    boundsOpts.outWidth / sampleSize > maxDimension ||
                    boundsOpts.outHeight / sampleSize > maxDimension
                ) {
                    sampleSize *= 2
                }
            } else {
                sampleSize = 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            val rotation = readExifRotation(context, uri)
            if (rotation != 0f) {
                val m = Matrix().apply { postRotate(rotation) }
                val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
                if (rotated !== raw && !raw.isRecycled) {
                    raw.recycle()
                }
                rotated
            } else {
                raw
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun readExifRotation(context: Context, uri: Uri): Float {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }
    }

    fun applyEdits(source: Bitmap, spec: PhotoEditSpec): Bitmap {
        val totalDegrees = (spec.rotationQuarterTurns * 90f) + spec.straightenDegrees
        val matrix = Matrix().apply {
            if (spec.flipHorizontal || spec.flipVertical) {
                postScale(
                    if (spec.flipHorizontal) -1f else 1f,
                    if (spec.flipVertical) -1f else 1f
                )
            }
            if (totalDegrees != 0f) {
                postRotate(totalDegrees)
            }
        }
        val transformed = if (!matrix.isIdentity) {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        } else {
            source
        }

        val leftFrac = spec.cropLeft.coerceIn(0f, 0.9f)
        val topFrac = spec.cropTop.coerceIn(0f, 0.9f)
        val rightFrac = spec.cropRight.coerceIn(leftFrac + 0.1f, 1f)
        val bottomFrac = spec.cropBottom.coerceIn(topFrac + 0.1f, 1f)

        val cropX = (leftFrac * transformed.width).roundToInt().coerceIn(0, transformed.width - 1)
        val cropY = (topFrac * transformed.height).roundToInt().coerceIn(0, transformed.height - 1)
        val cropW = ((rightFrac - leftFrac) * transformed.width).roundToInt().coerceIn(1, transformed.width - cropX)
        val cropH = ((bottomFrac - topFrac) * transformed.height).roundToInt().coerceIn(1, transformed.height - cropY)

        val cropped = Bitmap.createBitmap(transformed, cropX, cropY, cropW, cropH)
        val result = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(buildColorMatrix(spec))
        }
        canvas.drawBitmap(cropped, 0f, 0f, paint)

        spec.strokes.forEach { stroke ->
            if (stroke.points.size >= 2) {
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = stroke.colorArgb.toInt()
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    strokeWidth = (stroke.strokeWidthFraction * result.width).coerceAtLeast(4f)
                }
                val path = Path()
                val first = stroke.points.first()
                path.moveTo(first.first * result.width, first.second * result.height)
                stroke.points.drop(1).forEach { pt ->
                    path.lineTo(pt.first * result.width, pt.second * result.height)
                }
                canvas.drawPath(path, strokePaint)
            }
        }
        return result
    }

    fun buildColorMatrix(spec: PhotoEditSpec): ColorMatrix {
        val cm = ColorMatrix()
        when (spec.filterPreset) {
            PhotoFilterPreset.ORIGINAL -> {}
            PhotoFilterPreset.VIVID -> {
                val sat = ColorMatrix().apply { setSaturation(1.35f) }
                cm.postConcat(sat)
            }
            PhotoFilterPreset.WARM -> {
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.12f, 0f, 0f, 0f, 10f,
                            0f, 1.03f, 0f, 0f, 4f,
                            0f, 0f, 0.88f, 0f, 0f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            PhotoFilterPreset.COOL -> {
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            0.90f, 0f, 0f, 0f, 0f,
                            0f, 1.02f, 0f, 0f, 4f,
                            0f, 0f, 1.15f, 0f, 10f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            PhotoFilterPreset.BW -> {
                val bw = ColorMatrix().apply { setSaturation(0f) }
                cm.postConcat(bw)
            }
            PhotoFilterPreset.HIGH_CONTRAST -> {
                val c = 1.35f
                val t = (-0.5f * c + 0.5f) * 255f
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            c, 0f, 0f, 0f, t,
                            0f, c, 0f, 0f, t,
                            0f, 0f, c, 0f, t,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
        }

        if (spec.saturation != 1f) {
            val sat = ColorMatrix().apply { setSaturation(spec.saturation) }
            cm.postConcat(sat)
        }
        if (spec.contrast != 1f || spec.brightness != 0f) {
            val c = spec.contrast
            val b = spec.brightness * 255f
            val t = (-0.5f * c + 0.5f) * 255f + b
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t,
                        0f, c, 0f, 0f, t,
                        0f, 0f, c, 0f, t,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        return cm
    }

    fun encodeToBase64(
        bitmap: Bitmap,
        maxWidth: Int = 800,
        quality: Int = 70,
        maxRawBytes: Int = 150_000,
        minQuality: Int = 25
    ): String {
        val scaled = if (bitmap.width > maxWidth || bitmap.height > maxWidth) {
            val scale = maxWidth.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat()
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).roundToInt().coerceAtLeast(1),
                (bitmap.height * scale).roundToInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        var currentQuality = quality.coerceAtLeast(minQuality)
        val out = ByteArrayOutputStream()
        while (true) {
            out.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, currentQuality, out)
            if (out.size() <= maxRawBytes || currentQuality <= minQuality) break
            currentQuality = (currentQuality - 10).coerceAtLeast(minQuality)
        }
        if (scaled !== bitmap && !scaled.isRecycled) {
            scaled.recycle()
        }
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    fun splitProductPhotos(photos: List<String>): Pair<String, List<String>> {
        val clean = photos.map { it.trim() }.filter { it.isNotBlank() }
        return (clean.firstOrNull().orEmpty()) to clean.drop(1)
    }

    fun fitPhotosForFirestoreBudget(
        photos: List<String>,
        maxTotalBase64Chars: Int = 650_000
    ): List<String> {
        val clean = photos.map { it.trim() }.filter { it.isNotBlank() }
        if (clean.isEmpty()) return emptyList()
        if (clean.sumOf { it.length } <= maxTotalBase64Chars) return clean

        fun compressPass(
            inputs: List<String>,
            targetWidth: Int,
            startQuality: Int,
            minQuality: Int,
            perPhotoRawBytes: Int
        ): List<String> {
            return inputs.map { b64 ->
                if (b64.length * 3 / 4 <= perPhotoRawBytes) {
                    b64
                } else {
                    val decoded = decodeBitmapFromBase64(b64, maxDimension = targetWidth)
                    if (decoded != null) {
                        val reencoded = encodeToBase64(
                            bitmap = decoded,
                            maxWidth = targetWidth,
                            quality = startQuality,
                            maxRawBytes = perPhotoRawBytes,
                            minQuality = minQuality
                        )
                        if (!decoded.isRecycled) decoded.recycle()
                        reencoded.ifBlank { b64 }
                    } else {
                        b64
                    }
                }
            }
        }

        val perPhotoRawBytes = ((maxTotalBase64Chars.toDouble() * 0.72) / clean.size)
            .toInt()
            .coerceAtLeast(3_500)
        val targetWidth = when {
            clean.size <= 2 -> 640
            clean.size <= 5 -> 500
            clean.size <= 12 -> 380
            else -> 260
        }
        val minQ = if (perPhotoRawBytes < 14_000) 15 else 25
        val pass1 = compressPass(
            inputs = clean,
            targetWidth = targetWidth,
            startQuality = 68,
            minQuality = minQ,
            perPhotoRawBytes = perPhotoRawBytes
        )
        if (pass1.sumOf { it.length } <= maxTotalBase64Chars) return pass1

        val strictRawBytes = ((maxTotalBase64Chars.toDouble() * 0.65) / clean.size)
            .toInt()
            .coerceAtLeast(2_500)
        return compressPass(
            inputs = pass1,
            targetWidth = minOf(targetWidth, 200),
            startQuality = 45,
            minQuality = 12,
            perPhotoRawBytes = strictRawBytes
        )
    }

    fun splitIntoBudgetedGroups(
        photos: List<String>,
        maxPhotosPerGroup: Int = 10,
        maxTotalBase64Chars: Int = 620_000
    ): List<List<String>> {
        val clean = photos.map { it.trim() }.filter { it.isNotBlank() }
        if (clean.isEmpty()) return emptyList()
        return clean.chunked(maxPhotosPerGroup.coerceAtLeast(1)).map { group ->
            fitPhotosForFirestoreBudget(group, maxTotalBase64Chars = maxTotalBase64Chars)
        }
    }

    fun saveBitmapToCacheFile(context: Context, bitmap: Bitmap, prefix: String = "shopkeep_edit"): Uri {
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)
        }
        return Uri.fromFile(file)
    }

    fun sha256Hex(text: String): String {
        if (text.isBlank()) return ""
        return try {
            val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            digest.joinToString("") { "%02x".format(it) }
        } catch (_: Throwable) {
            ""
        }
    }

    fun sha256FromUri(context: Context, uri: Uri): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(16 * 1024)
            var totalRead = 0L
            context.contentResolver.openInputStream(uri)?.use { stream ->
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                    totalRead += read
                }
            } ?: return ""
            if (totalRead <= 0L) return ""
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Throwable) {
            ""
        }
    }

    fun queryUriSizeAndModified(context: Context, uri: Uri): Pair<Long, Long> {
        return try {
            var sizeBytes = 0L
            var modified = 0L
            context.contentResolver.query(
                uri,
                arrayOf(
                    OpenableColumns.SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                    if (modIdx >= 0 && !cursor.isNull(modIdx)) {
                        modified = cursor.getLong(modIdx)
                    }
                }
            }
            sizeBytes to modified
        } catch (_: Throwable) {
            0L to 0L
        }
    }
}
