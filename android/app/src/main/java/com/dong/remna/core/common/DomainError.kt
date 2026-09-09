package com.dong.remna.core.common

/**
 * Every way a call can fail, expressed once.
 *
 * HTTP status codes are inspected in exactly one place —
 * [com.dong.remna.core.data.network.httpFailureToDomainError] — and turned into one of these. No
 * layer above `data` ever sees a status code, an `HttpException`, or an `IOException`.
 *
 * Ported from Monee with one omission: there is no `Unauthorized`. Remna's backend is
 * unauthenticated behind `ENABLE_UNAUTHENTICATED_PRODUCT_API`, sends no tokens and reads no auth
 * headers (`android/CLAUDE.md` → Backend), so a 401 here would be a bug, not a session that ended
 * — and it is already representable as an [Api] failure. Add the case with the authentication
 * contract, not before it.
 */
sealed interface DomainError {
    /** No usable internet — the request was never sent. */
    data object Network : DomainError

    /**
     * The device looks online, but the request got no HTTP response (connection refused, timeout,
     * DNS failure). Distinct from [Network] because during development the overwhelmingly likely
     * cause is that the local NestJS backend is not running, and the Expo app already says so:
     * *"Cannot reach the local Remna backend."*
     */
    data object Unreachable : DomainError

    /**
     * The server answered with a failure it described itself.
     *
     * The envelope is `{ code, message, fieldErrors? }` — see
     * `nestjs-backend/src/analysis/analysis-api.exception.ts`.
     *
     * @param status the HTTP status code.
     * @param code the backend's machine-readable label (`UNSUPPORTED_SCREENSHOT`,
     *   `ANALYSIS_NOT_FOUND`, `ANALYSIS_TIMEOUT`, …), or null when the body carried none. Match on
     *   this rather than on [message] whenever a particular failure deserves the app's own words —
     *   `UNSUPPORTED_SCREENSHOT` in particular is a normal outcome the UI explains, not a crash.
     * @param message the backend's own text, which is what makes it safe to show to the user.
     * @param fieldErrors per-field messages from a rejected draft, keyed by the field name the
     *   backend uses. Empty for everything else.
     */
    data class Api(
        val status: Int,
        val code: String?,
        val message: String,
        val fieldErrors: Map<String, String> = emptyMap(),
    ) : DomainError

    /**
     * The chosen file is not PNG, JPEG or WebP.
     *
     * Local, never from HTTP: the type is resolved before anything is uploaded, so an unsupported
     * file costs the user a message rather than a two-minute wait and a 422. Not to be confused
     * with the backend's `UNSUPPORTED_SCREENSHOT`, which means the image was readable but held no
     * event and no word.
     */
    data object UnsupportedScreenshotType : DomainError

    /** Remna could not copy the incoming screenshot into its own cache. Also local. */
    data object ScreenshotCopyFailed : DomainError

    /** Anything else: a serialization failure, a bug. Never show [cause] to a user. */
    data class Unknown(val cause: Throwable) : DomainError
}
