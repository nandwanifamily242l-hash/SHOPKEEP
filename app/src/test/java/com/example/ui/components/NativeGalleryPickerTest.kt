package com.example.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeGalleryPickerTest {

    @Test
    fun shouldExcludePackage_filtersOutSystemPhotoPickerAndDocumentsUiAndSelf() {
        val selfPkg = "com.aistudio.shopkeep.kxmpzq"
        assertTrue(NativeGalleryPicker.shouldExcludePackage(selfPkg, selfPkg))
        assertTrue(NativeGalleryPicker.shouldExcludePackage("com.android.documentsui", selfPkg))
        assertTrue(NativeGalleryPicker.shouldExcludePackage("com.google.android.documentsui", selfPkg))
        assertTrue(NativeGalleryPicker.shouldExcludePackage("com.google.android.providers.media.module", selfPkg))
        assertTrue(NativeGalleryPicker.shouldExcludePackage("com.android.providers.media.module", selfPkg))

        assertFalse(NativeGalleryPicker.shouldExcludePackage("com.coloros.gallery3d", selfPkg))
        assertFalse(NativeGalleryPicker.shouldExcludePackage("com.oplus.gallery3d", selfPkg))
        assertFalse(NativeGalleryPicker.shouldExcludePackage("com.google.android.apps.photos", selfPkg))
    }

    @Test
    fun sortGalleryApps_prioritizesDevicePhotosAppBeforeOthers() {
        val input = listOf(
            NativeGalleryApp(packageName = "com.example.other", label = "Zebra Gallery"),
            NativeGalleryApp(packageName = "com.google.android.apps.photos", label = "Photos"),
            NativeGalleryApp(packageName = "com.coloros.gallery3d", label = "Photos")
        )
        val sorted = NativeGalleryPicker.sortGalleryApps(input)
        assertEquals(
            listOf(
                "com.coloros.gallery3d",
                "com.google.android.apps.photos",
                "com.example.other"
            ),
            sorted.map { it.packageName }
        )
    }
}
