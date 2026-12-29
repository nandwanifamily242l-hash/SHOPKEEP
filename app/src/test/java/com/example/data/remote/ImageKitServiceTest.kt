package com.example.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageKitServiceTest {

    @Test
    fun isImageUrl_recognizesHttpAndHttpsAndRejectsBase64OrUnsafeSchemes() {
        assertTrue(ImageKitService.isImageUrl("https://ik.imagekit.io/demo/photo.jpg"))
        assertTrue(ImageKitService.isImageUrl("http://ik.imagekit.io/demo/photo.jpg"))
        assertTrue(ImageKitService.isImageUrl("  HTTPS://ik.imagekit.io/demo/a.jpg  "))
        assertFalse(ImageKitService.isImageUrl(""))
        assertFalse(ImageKitService.isImageUrl("   "))
        assertFalse(ImageKitService.isImageUrl("/9j/4AAQSkZJRgABAQAAAQABAAD"))
        assertFalse(ImageKitService.isImageUrl("data:image/jpeg;base64,/9j/4AAQ"))
        assertFalse(ImageKitService.isImageUrl("javascript:alert(1)"))
    }

    @Test
    fun validateHttpsEndpoint_acceptsPublicHttpsAndRejectsPrivateOrHttp() {
        assertTrue(ImageKitService.validateHttpsEndpoint("https://ik.imagekit.io/myshop"))
        assertTrue(ImageKitService.validateHttpsEndpoint("https://auth.myshop.example/imagekit-auth"))

        assertFalse(ImageKitService.validateHttpsEndpoint("http://ik.imagekit.io/myshop"))
        assertFalse(ImageKitService.validateHttpsEndpoint("https://localhost/auth"))
        assertFalse(ImageKitService.validateHttpsEndpoint("https://127.0.0.1/auth"))
        assertFalse(ImageKitService.validateHttpsEndpoint("https://0.0.0.0/auth"))
        assertFalse(ImageKitService.validateHttpsEndpoint("https://10.0.0.5/auth"))
        assertFalse(ImageKitService.validateHttpsEndpoint("https://192.168.1.10/auth"))
        assertFalse(ImageKitService.validateHttpsEndpoint("https://169.254.169.254/latest/meta-data"))
        assertFalse(ImageKitService.validateHttpsEndpoint("https://172.16.0.1/auth"))
        assertFalse(ImageKitService.validateHttpsEndpoint("https://172.31.255.10/auth"))
        assertFalse(ImageKitService.validateHttpsEndpoint("not-a-url"))
    }

    @Test
    fun buildTransformUrl_addsResizeParamsOnceForImageKitOnly() {
        val base = "https://ik.imagekit.io/myshop/photos/item.jpg"
        assertEquals(
            "https://ik.imagekit.io/myshop/photos/item.jpg?tr=w-260,q-75",
            ImageKitService.buildTransformUrl(base, widthPx = 260, quality = 75)
        )
        assertEquals(
            "https://ik.imagekit.io/myshop/photos/item.jpg?updatedAt=123&tr=w-480,q-72",
            ImageKitService.buildTransformUrl("$base?updatedAt=123", widthPx = 480, quality = 72)
        )
        // Idempotent when tr= already present
        val already = "$base?tr=w-200,q-70"
        assertEquals(already, ImageKitService.buildTransformUrl(already, widthPx = 600, quality = 85))
        // Non-ImageKit URL untouched
        val external = "https://example.com/photo.jpg"
        assertEquals(external, ImageKitService.buildTransformUrl(external, widthPx = 260, quality = 75))
        // Clamps quality bounds
        assertEquals(
            "$base?tr=w-260,q-40",
            ImageKitService.buildTransformUrl(base, widthPx = 260, quality = 10)
        )
        assertEquals(
            "$base?tr=w-260,q-92",
            ImageKitService.buildTransformUrl(base, widthPx = 260, quality = 99)
        )
    }

    @Test
    fun deterministicFileName_isStableAndContentSensitive() {
        val a1 = ImageKitService.deterministicFileName("Photo Item!", "hello".toByteArray())
        val a2 = ImageKitService.deterministicFileName("Photo Item!", "hello".toByteArray())
        val b1 = ImageKitService.deterministicFileName("Photo Item!", "world".toByteArray())

        assertEquals(a1, a2)
        assertNotEquals(a1, b1)
        assertTrue(a1.startsWith("photo_item_"))
        assertTrue(a1.endsWith(".jpg"))
    }

    @Test
    fun sanitizeFolder_normalizesSlashesAndStripsInvalidChars() {
        assertEquals("/shopkeep/boards/AB_12", ImageKitService.sanitizeFolder("  shopkeep//boards/AB@12/ "))
        assertEquals("/shopkeep", ImageKitService.sanitizeFolder("///   ///"))
    }
}
