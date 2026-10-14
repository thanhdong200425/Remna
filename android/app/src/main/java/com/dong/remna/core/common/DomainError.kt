package com.dong.remna.core.common

/**
 * Every way a call can fail, expressed once.
 *
 * HTTP status codes are inspected in exactly one place —
 * [com.dong.remna.core.data.network.httpFailureToDomainError] — and turned into one of these. No
 * layer above `data` ever sees a status code, an `HttpException`, or an `IOException`.
 *
 * Auth failures stay [Api] values distinguished by [Api.code] (`INVALID_CREDENTIALS`,
 * `RATE_LIMITED`, … from `docs/auth-contract.md`). Product routes still send no access token, so a
 * 401 on those routes is a bug and is the same [Api] shape. [Api.retryAfterSeconds] is the
 * `Retry-After` header, read in the same function that reads the status code.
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
     * @param fieldErrors per-field messages from a rejected draft or a weak password, keyed by the
     *   field name the backend uses. Empty for everything else.
     * @param retryAfterSeconds the `Retry-After` header, in seconds, when the server sent one.
     *   Rate-limit copy uses it. Null when the header was absent.
     */
    data class Api(
        val status: Int,
        val code: String?,
        val message: String,
        val fieldErrors: Map<String, String> = emptyMap(),
        val retryAfterSeconds: Long? = null,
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

    /**
     * `READ_CALENDAR` / `WRITE_CALENDAR` have not been granted.
     *
     * Local, and never recoverable by retrying the request — the user has to grant the permission or
     * open system settings. The draft screen blocks its confirm on this rather than saving a Remna
     * item with no event behind it: an item that claims an event exists when it does not is worse
     * than a confirm that will not go through.
     */
    data object CalendarPermissionRequired : DomainError

    /**
     * The device has no calendar Remna is allowed to write into.
     *
     * Rarer than it sounds and genuinely distinct from a denied permission: a phone with no account
     * signed in, or one whose calendars are all read-only subscriptions. Granting a permission does
     * not fix it, so it needs its own message.
     */
    data object NoWritableCalendar : DomainError

    /**
     * `CalendarContract` refused the insert or the delete.
     *
     * The provider answers with a null uri rather than an exception, so there is nothing to pass on
     * — hence a data object, not a wrapped cause.
     */
    data object CalendarWriteFailed : DomainError

    /**
     * The draft expired while a calendar event Remna created was still waiting to be finalized, so
     * that event has been deleted and the flow cleared.
     *
     * A failure, because nothing was saved — but the only one that must be *reported* rather than
     * retried, and the only one that leaves nothing behind to retry with. The screen it reaches
     * sends the user Home and says this once.
     *
     * An expired draft with **no** event behind it is not an error at all and never reaches the
     * user: `pruneExpiredFlow` drops it in silence, because nothing of theirs existed.
     */
    data object DraftExpiredWithEvent : DomainError

    /**
     * The same as [DraftExpiredWithEvent], except the calendar event could **not** be deleted.
     *
     * Reachable when the calendar permission has gone since the event was created — the user turned
     * it off, or Android revoked it because the app had not been opened for months. The flow is
     * still cleared, because the draft it points at no longer exists on the server, so this is the
     * last moment anything knows the event's id. The message therefore has to ask the user to
     * remove it themselves; claiming Remna had removed it would leave an appointment they never
     * confirmed sitting in their calendar with nothing to explain it.
     */
    data object DraftExpiredEventLeft : DomainError

    /**
     * AnkiDroid cannot take a card now: it is not installed, its API is off, or Remnas has no
     * permission.
     *
     * Local. The Anki screens read the exact state before they call, so this reaches the user only
     * when that state changed in the moment between the read and the call.
     */
    data object AnkiUnavailable : DomainError

    /** The deck Remnas remembers is no longer in AnkiDroid. The user must pick one again. */
    data object AnkiDeckMissing : DomainError

    /**
     * AnkiDroid answered, but it added no note.
     *
     * The provider answers with null or throws, and neither says why. The usual cause is an
     * AnkiDroid that was never opened, so it has no collection yet.
     */
    data object AnkiWriteFailed : DomainError

    /**
     * No app on the phone can open what Remnas hands off: no calendar app for an event, for
     * example.
     *
     * Local, never from HTTP. The item screen shows it under the item, and the item stays.
     */
    data object NoAppForHandOff : DomainError

    /**
     * Google sign-in was tapped and `BuildConfig.GOOGLE_WEB_CLIENT_ID` is empty.
     *
     * Local, never from HTTP. The button stays on screen and says so, rather than calling
     * Credential Manager with a blank server client id.
     */
    data object GoogleSignInNotConfigured : DomainError

    /**
     * Remnas Pro cannot be bought now. Google Play is missing or not ready, it does not sell the
     * product, or no screen is open to show the Google sheet.
     *
     * Local, never from HTTP.
     */
    data object BillingUnavailable : DomainError

    /**
     * The user closed the Google purchase sheet. Nothing was bought, and no screen shows an error.
     *
     * Local, never from HTTP.
     */
    data object PurchaseCancelled : DomainError

    /**
     * Google Play has not finished the payment yet, for example a slow payment method. The server
     * makes the user Pro when the payment is done.
     *
     * From Google Play, or from the server as 409 `PURCHASE_PENDING`.
     */
    data object PurchasePending : DomainError

    /** Anything else: a serialization failure, a bug. Never show [cause] to a user. */
    data class Unknown(val cause: Throwable) : DomainError
}
