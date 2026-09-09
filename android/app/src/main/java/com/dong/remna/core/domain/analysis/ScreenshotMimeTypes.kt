package com.dong.remna.core.domain.analysis

/**
 * Port of `normalizeScreenshotMimeType` in `expo/src/lib/screenshot-intake.ts`.
 *
 * `image/jpg` is not a real IANA type, but Android apps and cameras emit it constantly, so it is
 * folded onto [ScreenshotMimeType.Jpeg] rather than rejected. Everything else outside the three
 * types the backend accepts answers null, and the caller explains that to the user — an unsupported
 * file is never uploaded to find out.
 */
fun screenshotMimeTypeOf(value: String?): ScreenshotMimeType? = when (value?.trim()?.lowercase()) {
    "image/jpeg", "image/jpg" -> ScreenshotMimeType.Jpeg
    "image/png" -> ScreenshotMimeType.Png
    "image/webp" -> ScreenshotMimeType.Webp
    else -> null
}

/**
 * The file extension a staged copy is given, matching `extensionByMime` in the same Expo file.
 *
 * The extension is cosmetic for the upload — the multipart part carries the real media type — but
 * it makes a cached file readable when the directory is inspected on device.
 */
val ScreenshotMimeType.fileExtension: String
    get() = when (this) {
        ScreenshotMimeType.Png -> "png"
        ScreenshotMimeType.Jpeg -> "jpg"
        ScreenshotMimeType.Webp -> "webp"
    }
