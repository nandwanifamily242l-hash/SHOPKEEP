package com.example.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap

data class NativeGalleryApp(
    val packageName: String,
    val label: String,
    val getContentActivity: String? = null,
    val pickActivity: String? = null
)

object NativeGalleryPicker {

    private val PREFERRED_GALLERY_ORDER = listOf(
        "com.coloros.gallery3d",
        "com.oplus.gallery3d",
        "com.oneplus.gallery",
        "com.heytap.gallery",
        "com.oppo.gallery3d",
        "com.sec.android.gallery3d",
        "com.miui.gallery",
        "com.vivo.gallery",
        "com.google.android.apps.photos",
        "com.google.android.apps.photosgo",
        "com.simplemobiletools.gallery.pro",
        "org.fossify.gallery"
    )

    private val EXCLUDED_SYSTEM_PICKER_PACKAGES = setOf(
        "com.android.documentsui",
        "com.google.android.documentsui",
        "com.android.providers.media",
        "com.android.providers.media.module",
        "com.google.android.providers.media.module"
    )

    internal fun shouldExcludePackage(packageName: String, selfPackageName: String): Boolean {
        val clean = packageName.trim().lowercase()
        if (clean.isEmpty() || clean == selfPackageName.trim().lowercase()) return true
        if (clean in EXCLUDED_SYSTEM_PICKER_PACKAGES) return true
        if (clean.contains("documentsui")) return true
        if (clean.contains("providers.media")) return true
        return false
    }

    internal fun sortGalleryApps(apps: List<NativeGalleryApp>): List<NativeGalleryApp> {
        return apps.sortedWith(
            Comparator { a, b ->
                val idxA = PREFERRED_GALLERY_ORDER.indexOf(a.packageName).let { if (it >= 0) it else Int.MAX_VALUE }
                val idxB = PREFERRED_GALLERY_ORDER.indexOf(b.packageName).let { if (it >= 0) it else Int.MAX_VALUE }
                if (idxA != idxB) idxA.compareTo(idxB) else a.label.compareTo(b.label, ignoreCase = true)
            }
        )
    }

    fun discoverGalleryApps(context: Context): List<NativeGalleryApp> {
        val pm = context.packageManager
        val selfPkg = context.packageName

        val getContentIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        val pickMediaStoreIntent = Intent(Intent.ACTION_PICK).apply {
            setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*")
        }
        val pickImageIntent = Intent(Intent.ACTION_PICK).apply {
            type = "image/*"
        }

        val byPkg = LinkedHashMap<String, NativeGalleryApp>()

        fun collect(intent: Intent, isGetContent: Boolean) {
            val resolved = try {
                pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            } catch (_: Exception) {
                emptyList()
            }
            resolved.forEach { info ->
                val act = info.activityInfo ?: return@forEach
                val pkg = act.packageName ?: return@forEach
                if (!act.exported || shouldExcludePackage(pkg, selfPkg)) return@forEach

                val existing = byPkg[pkg]
                val label = existing?.label?.takeIf { it.isNotBlank() }
                    ?: runCatching { info.loadLabel(pm).toString().trim() }.getOrNull()
                        ?.takeIf { it.isNotBlank() }
                    ?: pkg.substringAfterLast('.')

                byPkg[pkg] = if (isGetContent) {
                    NativeGalleryApp(
                        packageName = pkg,
                        label = label,
                        getContentActivity = existing?.getContentActivity ?: act.name,
                        pickActivity = existing?.pickActivity
                    )
                } else {
                    NativeGalleryApp(
                        packageName = pkg,
                        label = label,
                        getContentActivity = existing?.getContentActivity,
                        pickActivity = existing?.pickActivity ?: act.name
                    )
                }
            }
        }

        collect(getContentIntent, isGetContent = true)
        collect(pickMediaStoreIntent, isGetContent = false)
        collect(pickImageIntent, isGetContent = false)

        return sortGalleryApps(byPkg.values.toList())
    }

    fun loadAppIconBitmap(context: Context, packageName: String, sizePx: Int = 72): Bitmap? {
        return try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawable.toBitmap(width = sizePx, height = sizePx)
        } catch (_: Exception) {
            null
        }
    }

    fun buildLaunchIntent(
        app: NativeGalleryApp?,
        allowMultiple: Boolean,
        preferPickAction: Boolean = false
    ): Intent {
        if (app != null) {
            val usePick = (preferPickAction && !app.pickActivity.isNullOrBlank()) ||
                app.getContentActivity.isNullOrBlank()
            if (!usePick && !app.getContentActivity.isNullOrBlank()) {
                return Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiple)
                    putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    setPackage(app.packageName)
                    component = ComponentName(app.packageName, app.getContentActivity)
                }
            }
            if (!app.pickActivity.isNullOrBlank()) {
                return Intent(Intent.ACTION_PICK).apply {
                    setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*")
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiple)
                    putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    setPackage(app.packageName)
                    component = ComponentName(app.packageName, app.pickActivity)
                }
            }
            return Intent(Intent.ACTION_PICK).apply {
                setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*")
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiple)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                setPackage(app.packageName)
            }
        }

        val fallbackPick = Intent(Intent.ACTION_PICK).apply {
            setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*")
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiple)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(fallbackPick, "Select from Photos / Gallery App")
    }

    fun launchNativeGalleryPicker(
        launcher: ManagedActivityResultLauncher<Intent, ActivityResult>,
        app: NativeGalleryApp?,
        allowMultiple: Boolean
    ) {
        try {
            launcher.launch(buildLaunchIntent(app, allowMultiple = allowMultiple))
        } catch (_: ActivityNotFoundException) {
            try {
                launcher.launch(buildLaunchIntent(app, allowMultiple = allowMultiple, preferPickAction = true))
            } catch (_: Exception) {
                launcher.launch(buildLaunchIntent(app = null, allowMultiple = allowMultiple))
            }
        } catch (_: SecurityException) {
            try {
                launcher.launch(buildLaunchIntent(app, allowMultiple = allowMultiple, preferPickAction = true))
            } catch (_: Exception) {
                launcher.launch(buildLaunchIntent(app = null, allowMultiple = allowMultiple))
            }
        }
    }

    fun extractPickedUris(data: Intent?, maxCount: Int = Int.MAX_VALUE): List<Uri> {
        if (data == null) return emptyList()
        val collected = LinkedHashSet<Uri>()
        val clip = data.clipData
        if (clip != null) {
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i)?.uri?.let { collected.add(it) }
                if (collected.size >= maxCount) break
            }
        }
        if (collected.size < maxCount) {
            data.data?.let { collected.add(it) }
        }
        return collected.toList().take(maxCount)
    }
}

@Composable
fun rememberNativeGalleryPickerLauncher(
    maxSelection: Int = 20,
    onUrisPicked: (List<Uri>) -> Unit
): ManagedActivityResultLauncher<Intent, ActivityResult> {
    val context = LocalContext.current
    return rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uris = NativeGalleryPicker.extractPickedUris(result.data, maxCount = maxSelection)
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            if (uris.isNotEmpty()) {
                onUrisPicked(uris)
            }
        }
    }
}
