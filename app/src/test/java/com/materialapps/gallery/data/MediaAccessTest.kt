package com.materialapps.gallery.data

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaAccessTest {

    @Test
    fun permissionConstantsMatchPlatformStrings() {
        assertEquals(
            "android.permission.READ_MEDIA_IMAGES",
            MediaPermissions.READ_MEDIA_IMAGES,
        )
        assertEquals(
            "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
            MediaPermissions.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        assertEquals(
            "android.permission.READ_EXTERNAL_STORAGE",
            MediaPermissions.READ_EXTERNAL_STORAGE,
        )
    }

    @Test
    fun requiredOnApi34AndAboveNeedsImagesAndUserSelected() {
        val expected = listOf(
            MediaPermissions.READ_MEDIA_IMAGES,
            MediaPermissions.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        assertEquals(expected, MediaPermissions.required(34))
        assertEquals(expected, MediaPermissions.required(35))
        assertEquals(expected, MediaPermissions.required(37))
    }

    @Test
    fun requiredOnApi33NeedsImagesOnly() {
        assertEquals(
            listOf(MediaPermissions.READ_MEDIA_IMAGES),
            MediaPermissions.required(33),
        )
    }

    @Test
    fun requiredOnApi32AndBelowNeedsLegacyRead() {
        val expected = listOf(MediaPermissions.READ_EXTERNAL_STORAGE)
        assertEquals(expected, MediaPermissions.required(32))
        assertEquals(expected, MediaPermissions.required(30))
        assertEquals(expected, MediaPermissions.required(26))
    }

    @Test
    fun resolveOnApi34AndAbove() {
        // READ_MEDIA_IMAGES grants full access, whether or not visual-selected is reported.
        assertEquals(
            MediaAccess.FULL,
            MediaPermissions.resolve(34, hasReadImages = true, hasVisualSelected = false, hasLegacyRead = false),
        )
        assertEquals(
            MediaAccess.FULL,
            MediaPermissions.resolve(34, hasReadImages = true, hasVisualSelected = true, hasLegacyRead = false),
        )
        assertEquals(
            MediaAccess.FULL,
            MediaPermissions.resolve(37, hasReadImages = true, hasVisualSelected = false, hasLegacyRead = false),
        )
        // Without READ_MEDIA_IMAGES, visual-selected grants partial access.
        assertEquals(
            MediaAccess.PARTIAL,
            MediaPermissions.resolve(34, hasReadImages = false, hasVisualSelected = true, hasLegacyRead = false),
        )
        assertEquals(
            MediaAccess.PARTIAL,
            MediaPermissions.resolve(36, hasReadImages = false, hasVisualSelected = true, hasLegacyRead = true),
        )
        // Legacy read is irrelevant on API 34+.
        assertEquals(
            MediaAccess.DENIED,
            MediaPermissions.resolve(34, hasReadImages = false, hasVisualSelected = false, hasLegacyRead = true),
        )
        assertEquals(
            MediaAccess.DENIED,
            MediaPermissions.resolve(34, hasReadImages = false, hasVisualSelected = false, hasLegacyRead = false),
        )
    }

    @Test
    fun resolveOnApi33() {
        assertEquals(
            MediaAccess.FULL,
            MediaPermissions.resolve(33, hasReadImages = true, hasVisualSelected = false, hasLegacyRead = false),
        )
        assertEquals(
            MediaAccess.FULL,
            MediaPermissions.resolve(33, hasReadImages = true, hasVisualSelected = true, hasLegacyRead = true),
        )
        assertEquals(
            MediaAccess.DENIED,
            MediaPermissions.resolve(33, hasReadImages = false, hasVisualSelected = false, hasLegacyRead = false),
        )
        // Visual-selected doesn't exist on 33 and legacy read is not requested there.
        assertEquals(
            MediaAccess.DENIED,
            MediaPermissions.resolve(33, hasReadImages = false, hasVisualSelected = true, hasLegacyRead = true),
        )
    }

    @Test
    fun resolveOnApi32AndBelow() {
        assertEquals(
            MediaAccess.FULL,
            MediaPermissions.resolve(32, hasReadImages = false, hasVisualSelected = false, hasLegacyRead = true),
        )
        assertEquals(
            MediaAccess.FULL,
            MediaPermissions.resolve(26, hasReadImages = false, hasVisualSelected = false, hasLegacyRead = true),
        )
        assertEquals(
            MediaAccess.DENIED,
            MediaPermissions.resolve(32, hasReadImages = false, hasVisualSelected = false, hasLegacyRead = false),
        )
        // Newer permissions don't exist on legacy releases.
        assertEquals(
            MediaAccess.DENIED,
            MediaPermissions.resolve(32, hasReadImages = true, hasVisualSelected = true, hasLegacyRead = false),
        )
        assertEquals(
            MediaAccess.DENIED,
            MediaPermissions.resolve(26, hasReadImages = false, hasVisualSelected = false, hasLegacyRead = false),
        )
    }

    @Test
    fun resolveCoversApi36Api35AndApi25Edges() {
        assertEquals(
            MediaAccess.FULL,
            MediaPermissions.resolve(36, hasReadImages = true, hasVisualSelected = false, hasLegacyRead = false),
        )
        assertEquals(
            MediaAccess.PARTIAL,
            MediaPermissions.resolve(36, hasReadImages = false, hasVisualSelected = true, hasLegacyRead = false),
        )
        assertEquals(
            MediaAccess.DENIED,
            MediaPermissions.resolve(35, hasReadImages = false, hasVisualSelected = false, hasLegacyRead = false),
        )
        assertEquals(
            MediaAccess.DENIED,
            MediaPermissions.resolve(35, hasReadImages = false, hasVisualSelected = false, hasLegacyRead = true),
        )
        assertEquals(
            MediaAccess.FULL,
            MediaPermissions.resolve(25, hasReadImages = false, hasVisualSelected = false, hasLegacyRead = true),
        )
        assertEquals(
            MediaAccess.DENIED,
            MediaPermissions.resolve(25, hasReadImages = false, hasVisualSelected = false, hasLegacyRead = false),
        )
        assertEquals(
            listOf(MediaPermissions.READ_EXTERNAL_STORAGE),
            MediaPermissions.required(25),
        )
    }
}
