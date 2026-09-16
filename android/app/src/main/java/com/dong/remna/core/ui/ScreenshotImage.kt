package com.dong.remna.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.dong.remna.core.domain.library.ScreenshotAccess

/** The header `calendar-item.controller.ts` reads the access token from. */
private const val SCREENSHOT_TOKEN_HEADER = "x-remna-screenshot-token"

/**
 * The screenshot a saved item came from.
 *
 * A screenshot is not a plain URL. The backend mints a fresh 32-byte token on every single-item
 * read, expects it back in a header, and answers `Cache-Control: private, no-store`. Two things
 * follow, and both are in the request below:
 *
 * - The token rides on the request, not in the URL. Coil 3 sets per-request headers directly, so
 *   the custom fetcher `PLAN.md` originally called for is not needed.
 * - **Disk caching is off.** A cached copy would outlive its token and the next load would answer
 *   403. The memory cache stays on and is keyed by URL, which is what makes hiding and showing the
 *   image again free rather than a second request.
 *
 * A failed load shows nothing, exactly as the Expo `Image` does — the caller draws the tonal
 * background the image sits on, so an empty frame is what the user sees.
 */
@Composable
fun ScreenshotImage(access: ScreenshotAccess, contentDescription: String, modifier: Modifier = Modifier) {
    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
            .data(access.url)
            .httpHeaders(
                NetworkHeaders.Builder()
                    .set(SCREENSHOT_TOKEN_HEADER, access.accessToken)
                    .build(),
            )
            .diskCachePolicy(CachePolicy.DISABLED)
            .build(),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}
