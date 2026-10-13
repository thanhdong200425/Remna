package com.dong.remna.core.domain.note

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The same cases as `note-draft.service.spec.ts` on the server. The two sides must agree: the app
 * checks a link before Save, and the server checks it again.
 */
class NoteLinkTest {

    @Test
    fun `a web link is accepted, with or without a scheme`() {
        listOf(
            "example.com/overnight-oats",
            "https://youtu.be/dQw4w9WgXcQ?t=3",
            "HTTP://Example.COM",
            "www.example.co.uk/a/b#part",
            "example.com:8080/path",
            "bücher.example/straße",
            "en.wikipedia.org/wiki/Mercury_(planet)",
        ).forEach { link -> assertTrue(link, isLink(link)) }
    }

    /**
     * The app opens a saved link, so only a web link can pass. The text comes from a screenshot
     * that another person may have written.
     */
    @Test
    fun `every other scheme is refused`() {
        listOf(
            "javascript:alert(1)",
            "intent://scan/#Intent;scheme=zxing;end",
            "file:///sdcard/a.html",
            "content://com.android.contacts/contacts/1",
            "ftp://example.com/file",
            "mailto:anna@example.com",
            "tel:+84905550101",
        ).forEach { link -> assertFalse(link, isLink(link)) }
    }

    /** `google.com@evil.example` shows one host and opens another. */
    @Test
    fun `a link with a user part is refused`() {
        assertFalse(isLink("https://google.com@evil.example/login"))
        assertFalse(isLink("https://user:pass@example.com"))
    }

    @Test
    fun `text that is no link is refused`() {
        listOf(
            "example.com/a b",
            "example.com/a\nb",
            "example.com/a\u0000b",
            "localhost",
            "overnight oats",
            "https://",
            "",
        )
            .forEach { link -> assertFalse(link, isLink(link)) }
    }

    @Test
    fun `the length is counted with the scheme`() {
        val path = "a".repeat(NOTE_LINK_LIMIT - "https://example.com/".length)

        assertTrue(isLink("example.com/$path"))
        assertFalse(isLink("example.com/${path}a"))
    }

    @Test
    fun `a link with no scheme gets https, and a scheme stays`() {
        assertEquals("https://example.com/a", withScheme("example.com/a"))
        assertEquals("http://example.com", withScheme("http://example.com"))
        assertEquals("HTTPS://example.com", withScheme("HTTPS://example.com"))
    }
}
