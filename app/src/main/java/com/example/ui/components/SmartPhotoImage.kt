package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.data.remote.ImageKitService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Resolves either a legacy inline Base64 photo OR an ImageKit HTTPS URL into a Bitmap,
 * permanently disk-caching remote URLs so each phone downloads a photo only once.
 */
@Composable
fun rememberSmartBitmap(
    rawImage: String,
    maxDimension: Int = 0,
    isThumbnail: Boolean = maxDimension in 1..400
): State<Bitmap?> {
    val context = LocalContext.current
    val isRemote = ImageKitService.isImageUrl(rawImage)
    val syncBitmap = remember(rawImage, maxDimension, isThumbnail) {
        if (rawImage.isBlank() || isRemote) {
            null
        } else if (isThumbnail) {
            ImageUtils.decodeThumbnailFromBase64(
                base64 = rawImage,
                maxDimension = if (maxDimension > 0) maxDimension else 260
            )
        } else {
            ImageUtils.decodeBitmapFromBase64(
                base64 = rawImage,
                maxDimension = maxDimension
            )
        }
    }
    return produceState(initialValue = syncBitmap, rawImage, maxDimension, isThumbnail) {
        if (rawImage.isBlank()) {
            value = null
            return@produceState
        }
        if (!isRemote) {
            value = syncBitmap
            return@produceState
        }
        val fetched = ImageKitService.downloadBitmapCached(
            context = context.applicationContext,
            rawUrl = rawImage,
            maxDimension = if (isThumbnail && maxDimension <= 0) 260 else maxDimension,
            preferRgb565 = isThumbnail
        )
        value = fetched
    }
}

/**
 * Non-Compose suspend resolver for ShareUtils, editors, and widget snapshot builders.
 */
suspend fun resolveBitmapSuspend(
    context: Context,
    rawImage: String,
    maxDimension: Int = 0,
    preferRgb565: Boolean = false
): Bitmap? = withContext(Dispatchers.IO) {
    val clean = rawImage.trim()
    if (clean.isEmpty()) return@withContext null
    if (ImageKitService.isImageUrl(clean)) {
        ImageKitService.downloadBitmapCached(
            context = context.applicationContext,
            rawUrl = clean,
            maxDimension = maxDimension,
            preferRgb565 = preferRgb565
        )
    } else if (preferRgb565) {
        ImageUtils.decodeThumbnailFromBase64(
            base64 = clean,
            maxDimension = if (maxDimension > 0) maxDimension else 260
        )
    } else {
        ImageUtils.decodeBitmapFromBase64(
            base64 = clean,
            maxDimension = maxDimension
        )
    }
}
