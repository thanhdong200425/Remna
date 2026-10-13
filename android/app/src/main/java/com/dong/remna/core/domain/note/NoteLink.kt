package com.dong.remna.core.domain.note

/**
 * A web link: `http://`, `https://` or no scheme, then a host with a dot, then anything with no
 * space. The server has the same rule (`isLink` in `note.schemas.ts`).
 *
 * The app opens a saved link in the browser, and the text comes from a screenshot that another
 * person may have written. So every other scheme (`javascript:`, `intent:`, `file:`) is refused,
 * and so is the `user@host` form, which shows one host and opens another.
 */
fun isLink(value: String): Boolean = withScheme(value).length <= NOTE_LINK_LIMIT &&
    value.none { it.isWhitespace() || it.isISOControl() } &&
    LINK.matches(value)

/** The link as it is stored and opened. A link with no scheme gets `https://`. */
fun withScheme(link: String): String = if (SCHEME.containsMatchIn(link)) link else "https://$link"

/** The longest link, counted with its scheme. */
const val NOTE_LINK_LIMIT = 2_000

private val SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)
private val LINK = Regex(
    "^(https?://)?([\\p{L}\\p{N}-]+\\.)+[\\p{L}\\p{N}-]{2,}(:\\d{1,5})?([/?#].*)?$",
    RegexOption.IGNORE_CASE,
)
