package com.dong.remna.core.domain.contact

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Invented values. The phone numbers are not real, and the domain is example.com. */
class ContactDraftTest {

    private val anna = ContactCard(
        name = "Anna Tran",
        company = "Northwind Studio",
        jobTitle = "Product designer",
        phones = listOf("+84 90 555 0101"),
        emails = listOf("anna@example.com"),
    )
    private val minh = ContactCard(name = "Minh Le", phones = listOf("090 555 0102"))
    private val draft = ContactDraft(candidates = listOf(anna, minh))

    @Test
    fun `the first candidate is selected at first`() {
        assertEquals(anna, draft.card)
    }

    @Test
    fun `an index outside the list gives the first candidate`() {
        assertEquals(anna, draft.copy(selected = 7).card)
        assertEquals(minh, draft.select(7).card)
    }

    @Test
    fun `an edit replaces only the selected candidate`() {
        val edited = draft.select(1).withCard(minh.copy(company = "Blue River"))

        assertEquals(listOf(anna, minh.copy(company = "Blue River")), edited.candidates)
    }

    @Test
    fun `a draft with no candidate cannot be built`() {
        assertThrows(IllegalArgumentException::class.java) { ContactDraft(candidates = emptyList()) }
    }
}
