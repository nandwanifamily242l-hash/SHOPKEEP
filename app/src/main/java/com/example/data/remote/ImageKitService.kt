package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.UUID

/**
 * Lightweight zero-dependency ImageKit CDN client (3 GB storage / 20 GB mo bandwidth free, no card).
 * Keeps Firestore documents tiny by replacing inline Base64 payloads with cached CDN URLs while
 * maintaining 100% backward compatibility with existing Base64 photos.
 */
object ImageKitService {
    private const val TAG = "ImageKitService"
    private const val UPLOAD_API_URL = "https://upload.imagekit.io/api/v1/files/upload"
    private const val CACHE_DIR_NAME = "imagekit_cache"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 25_000
    private const val MAX_DOWNLOAD_BYTES = 12 * 1024 * 1024 // 12 MB safety ceiling

    private val urlEndpoint: String get() = BuildConfig.IMAGEKIT_URL_ENDPOINT.trim().trimEnd('/')
    private val publicKey: String get() = BuildConfig.IMAGEKIT_PUBLIC_KEY.trim()
    private val authEndpoint: String get() = BuildConfig.IMAGEKIT_AUTH_ENDPOINT.trim()
    private val privateKey: String get() = BuildConfig.IMAGEKIT_PRIVATE_KEY.trim()

    fun isConfigured(): Boolean {
        if (!validateHttpsEndpoint(urlEndpoint)) return false
        val hasSignedAuth = validateHttpsEndpoint(authEndpoint) && publicKey.isNotBlank()
        val hasDirectKey = privateKey.isNotBlank()
        return hasSignedAuth || hasDirectKey
    }

    fun isSignedAuthMode(): Boolean =
        validateHttpsEndpoint(authEndpoint) && publicKey.isNotBlank()

    fun configuredEndpointHost(): String =
        runCatching { URI(urlEndpoint).host.orEmpty() }.getOrDefault("")

    fun isImageUrl(raw: String?): Boolean {
        val clean = raw?.trim().orEmpty()
        return clean.startsWith("https://", ignoreCase = true) ||
            clean.startsWith("http://", ignoreCase = true)
    }

    internal fun validateHttpsEndpoint(raw: String): Boolean {
        val clean = raw.trim()
        if (!clean.startsWith("https://", ignoreCase = true)) return false
        val uri = runCatching { URI(clean) }.getOrNull() ?: return false
        val host = uri.host?.lowercase()?.trim().orEmpty()
        if (host.isBlank()) return false
        if (host == "localhost" || host == "127.0.0.1" || host == "::1" || host == "0.0.0.0") {
            return false
        }
        if (host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("169.254.")) {
            return false
        }
        if (Regex("^172\\.(1[6-9]|2\\d|3[01])\\.").containsMatchIn(host)) {
            return false
        }
        return true
    }

    internal fun buildTransformUrl(rawUrl: String, widthPx: Int, quality: Int = 75): String {
        val clean = rawUrl.trim()
        if (widthPx <= 0 || !clean.contains("ik.imagekit.io", ignoreCase = true)) {
            return clean
        }
        if (clean.contains("tr=")) return clean
        val separator = if (clean.contains("?")) "&" else "?"
        val safeQuality = quality.coerceIn(40, 92)
        return "$clean${separator}tr=w-$widthPx,q-$safeQuality"
    }

    internal fun deterministicFileName(prefix: String, contentBytes: ByteArray): String {
        val cleanPrefix = prefix.lowercase()
            .replace(Regex("[^a-z0-9_-]"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "photo" }
        val digest = MessageDigest.getInstance("SHA-256").digest(contentBytes)
        val hex = digest.take(8).joinToString("") { "%02x".format(it) }
        return "${cleanPrefix}_$hex.jpg"
    }

    internal fun sanitizeFolder(rawFolder: String): String {
        val parts = rawFolder.trim().split("/")
            .map { it.replace(Regex("[^a-zA-Z0-9_-]"), "_").trim('_') }
            .filter { it.isNotBlank() }
        return if (parts.isEmpty()) "/shopkeep" else "/" + parts.joinToString("/")
    }

    private fun decodeBase64Bytes(rawBase64: String): ByteArray? {
        val trimmed = rawBase64.trim()
        if (trimmed.isEmpty() || isImageUrl(trimmed)) return null
        val markerIdx = trimmed.indexOf("base64,")
        val cleaned = if (markerIdx >= 0) trimmed.substring(markerIdx + 7).trim() else trimmed
        if (cleaned.isEmpty()) return null
        return runCatching { Base64.decode(cleaned, Base64.DEFAULT) }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
    }

    private data class UploadAuthParams(
        val token: String,
        val expire: String,
        val signature: String
    )

    private fun fetchSignedAuthParams(): UploadAuthParams? {
        if (!validateHttpsEndpoint(authEndpoint)) return null
        var conn: HttpURLConnection? = null
        return runCatching {
            conn = (URL(authEndpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = CONNECT_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
            }
            if (conn!!.responseCode !in 200..299) {
                Log.w(TAG, "Auth endpoint returned HTTP ${conn!!.responseCode}")
                return null
            }
            val body = conn!!.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val token = json.optString("token").trim()
            val expire = json.optString("expire").trim().ifBlank {
                json.optLong("expire", 0L).takeIf { it > 0L }?.toString().orEmpty()
            }
            val signature = json.optString("signature").trim()
            if (token.isBlank() || expire.isBlank() || signature.isBlank()) {
                Log.w(TAG, "Auth endpoint JSON missing token/expire/signature")
                null
            } else {
                UploadAuthParams(token = token, expire = expire, signature = signature)
            }
        }.onFailure { e ->
            Log.w(TAG, "Failed to reach ImageKit auth endpoint: ${e.message}")
        }.also {
            conn?.disconnect()
        }.getOrNull()
    }

    /**
     * Uploads a Base64 photo to ImageKit if configured and returns its CDN URL.
     * Returns the original value unchanged if it is already a URL, blank, unconfigured,
     * or if a transient network error occurs (so user uploads are never lost).
     */
    suspend fun uploadIfConfigured(
        rawBase64OrUrl: String,
        folder: String = "/shopkeep",
        fileNamePrefix: String = "photo"
    ): String = withContext(Dispatchers.IO) {
        val trimmed = rawBase64OrUrl.trim()
        if (trimmed.isEmpty() || isImageUrl(trimmed) || !isConfigured()) {
            return@withContext rawBase64OrUrl
        }
        uploadStrict(
            rawBase64 = trimmed,
            folder = folder,
            fileNamePrefix = fileNamePrefix
        ).getOrElse { e ->
            Log.w(TAG, "ImageKit upload fallback to Base64: ${e.message}")
            rawBase64OrUrl
        }
    }

    suspend fun uploadBatchIfConfigured(
        items: List<String>,
        folder: String = "/shopkeep",
        fileNamePrefix: String = "photo"
    ): List<String> = withContext(Dispatchers.IO) {
        if (items.isEmpty() || !isConfigured()) return@withContext items
        items.mapIndexed { idx, raw ->
            uploadIfConfigured(raw, folder = folder, fileNamePrefix = "${fileNamePrefix}_${idx + 1}")
        }
    }

    /**
     * Uploads strictly (returning Result.failure on network/config errors) — used by the
     * one-tap Migration tool so failed items stay untouched as Base64 and are reported cleanly.
     */
    suspend fun uploadStrict(
        rawBase64: String,
        folder: String = "/shopkeep",
        fileNamePrefix: String = "photo"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawBase64.trim()
            if (isImageUrl(trimmed)) return@runCatching trimmed
            if (!isConfigured()) {
                throw IllegalStateException("ImageKit credentials are not configured in Secrets yet.")
            }
            val bytes = decodeBase64Bytes(trimmed)
                ?: throw IllegalArgumentException("Invalid image data")
            val safeFolder = sanitizeFolder(folder)
            val fileName = deterministicFileName(fileNamePrefix, bytes)
            val signedAuth = if (isSignedAuthMode()) {
                fetchSignedAuthParams()
                    ?: throw IllegalStateException("Could not get upload signature from IMAGEKIT_AUTH_ENDPOINT.")
            } else {
                null
            }

            val boundary = "----ShopKeepIK${UUID.randomUUID().toString().replace("-", "")}"
            val conn = (URL(UPLOAD_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                if (signedAuth == null && privateKey.isNotBlank()) {
                    val encoded = Base64.encodeToString("$privateKey:".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                    setRequestProperty("Authorization", "Basic $encoded")
                }
            }

            try {
                BufferedOutputStream(conn.outputStream).use { out ->
                    fun writeField(name: String, value: String) {
                        out.write("--$boundary\r\n".toByteArray(Charsets.UTF_8))
                        out.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n".toByteArray(Charsets.UTF_8))
                        out.write("$value\r\n".toByteArray(Charsets.UTF_8))
                    }

                    writeField("fileName", fileName)
                    writeField("folder", safeFolder)
                    writeField("useUniqueFileName", "false")
                    if (signedAuth != null) {
                        writeField("publicKey", publicKey)
                        writeField("signature", signedAuth.signature)
                        writeField("expire", signedAuth.expire)
                        writeField("token", signedAuth.token)
                    }

                    out.write("--$boundary\r\n".toByteArray(Charsets.UTF_8))
                    out.write(
                        "Content-Disposition: form-data; name=\"file\"; filename=\"$fileName\"\r\n"
                            .toByteArray(Charsets.UTF_8)
                    )
                    out.write("Content-Type: image/jpeg\r\n\r\n".toByteArray(Charsets.UTF_8))
                    out.write(bytes)
                    out.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
                    out.flush()
                }

                val status = conn.responseCode
                val responseText = (if (status in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    val msg = runCatching { JSONObject(responseText).optString("message") }
                        .getOrNull()?.ifBlank { null } ?: "HTTP $status"
                    throw IllegalStateException("ImageKit upload failed: $msg")
                }
                val uploadedUrl = JSONObject(responseText).optString("url").trim()
                if (!validateHttpsEndpoint(uploadedUrl)) {
                    throw IllegalStateException("ImageKit did not return a valid HTTPS URL")
                }
                uploadedUrl
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun cacheDir(context: Context): File =
        File(context.applicationContext.filesDir, CACHE_DIR_NAME).apply { mkdirs() }

    private fun cacheFileFor(context: Context, url: String, maxDimension: Int): File {
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(Charsets.UTF_8))
            .take(12)
            .joinToString("") { "%02x".format(it) }
        return File(cacheDir(context), "${hash}_$maxDimension.jpg")
    }

    /**
     * Fetches and permanently disk-caches a remote HTTPS image (using ImageKit width/quality
     * transforms when applicable) so each phone downloads each photo only ONCE.
     */
    suspend fun downloadBitmapCached(
        context: Context,
        rawUrl: String,
        maxDimension: Int = 0,
        preferRgb565: Boolean = false
    ): Bitmap? = withContext(Dispatchers.IO) {
        val clean = rawUrl.trim()
        if (!validateHttpsEndpoint(clean)) return@withContext null
        val fetchUrl = if (maxDimension > 0) {
            buildTransformUrl(clean, widthPx = (maxDimension * 1.4f).toInt().coerceIn(220, 1400))
        } else {
            clean
        }
        val file = cacheFileFor(context, fetchUrl, maxDimension)
        if (file.exists() && file.length() > 120L) {
            decodeFileSafely(file, maxDimension, preferRgb565)?.let { return@withContext it }
            runCatching { file.delete() }
        }

        var conn: HttpURLConnection? = null
        val bytes = runCatching {
            conn = (URL(fetchUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
            }
            if (conn!!.responseCode !in 200..299) return@runCatching null
            conn!!.inputStream.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_DOWNLOAD_BYTES) return@runCatching null
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            }
        }.onFailure { e ->
            Log.w(TAG, "Failed downloading image $fetchUrl: ${e.message}")
        }.also {
            conn?.disconnect()
        }.getOrNull() ?: return@withContext null

        runCatching {
            val tmp = File(cacheDir(context), "${file.name}.tmp")
            FileOutputStream(tmp).use { it.write(bytes) }
            tmp.renameTo(file)
        }
        decodeBytesSafely(bytes, maxDimension, preferRgb565)
    }

    private fun decodeFileSafely(file: File, maxDimension: Int, preferRgb565: Boolean): Bitmap? =
        runCatching {
            if (maxDimension > 0) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                var sampleSize = 1
                while (
                    bounds.outWidth / sampleSize > maxDimension * 2 ||
                    bounds.outHeight / sampleSize > maxDimension * 2
                ) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    if (preferRgb565) inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeFile(file.absolutePath, opts)
            } else {
                val opts = if (preferRgb565) {
                    BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                } else null
                BitmapFactory.decodeFile(file.absolutePath, opts)
            }
        }.getOrNull()

    private fun decodeBytesSafely(bytes: ByteArray, maxDimension: Int, preferRgb565: Boolean): Bitmap? =
        runCatching {
            if (maxDimension > 0) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sampleSize = 1
                while (
                    bounds.outWidth / sampleSize > maxDimension * 2 ||
                    bounds.outHeight / sampleSize > maxDimension * 2
                ) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    if (preferRgb565) inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            } else {
                val opts = if (preferRgb565) {
                    BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                } else null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            }
        }.getOrNull()

    fun getDiskCacheSizeBytes(context: Context): Long =
        runCatching {
            val dir = cacheDir(context)
            if (!dir.exists()) return@runCatching 0L
            dir.walkTopDown()
                .filter { it.isFile }
                .sumOf { it.length() }
        }.getOrDefault(0L)

    fun clearDiskCache(context: Context) {
        runCatching { cacheDir(context).deleteRecursively() }
    }
}
