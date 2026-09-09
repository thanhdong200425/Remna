package com.dong.remna.core.domain.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Port of `expo/src/lib/__tests__/screenshot-intake-test.ts`. */
class ScreenshotMimeTypesTest {

    @Test
    fun `image jpg is treated as JPEG`() {
        assertEquals(ScreenshotMimeType.Jpeg, screenshotMimeTypeOf("image/jpg"))
    }

    @Test
    fun `PNG, JPEG and WebP are accepted`() {
        assertEquals(ScreenshotMimeType.Png, screenshotMimeTypeOf("image/png"))
        assertEquals(ScreenshotMimeType.Jpeg, screenshotMimeTypeOf("image/jpeg"))
        assertEquals(ScreenshotMimeType.Webp, screenshotMimeTypeOf("image/webp"))
    }

    @Test
    fun `unsupported types are rejected`() {
        assertNull(screenshotMimeTypeOf("image/gif"))
        assertNull(screenshotMimeTypeOf("image/heic"))
        assertNull(screenshotMimeTypeOf("application/pdf"))
    }

    @Test
    fun `a missing or blank type is rejected rather than guessed`() {
        assertNull(screenshotMimeTypeOf(null))
        assertNull(screenshotMimeTypeOf(""))
    }

    /**
     * Not in the Jest suite, and this is why: a `ContentResolver` answers with whatever the
     * providing app stored, and casing and padding are its choice, not Remna's. The Expo path never
     * saw those because Expo's picker normalized first.
     */
    @Test
    fun `casing and surrounding space do not change the answer`() {
        assertEquals(ScreenshotMimeType.Png, screenshotMimeTypeOf("IMAGE/PNG"))
        assertEquals(ScreenshotMimeType.Jpeg, screenshotMimeTypeOf(" image/jpeg "))
    }

    @Test
    fun `each type stages under its own extension`() {
        assertEquals("png", ScreenshotMimeType.Png.fileExtension)
        assertEquals("jpg", ScreenshotMimeType.Jpeg.fileExtension)
        assertEquals("webp", ScreenshotMimeType.Webp.fileExtension)
    }
}
