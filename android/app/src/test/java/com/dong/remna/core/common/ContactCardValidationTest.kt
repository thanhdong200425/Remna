package com.dong.remna.core.common

import com.dong.remna.core.domain.contact.ContactCard
import com.dong.remna.core.domain.contact.ContactField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The same rules as `contact-draft.service.ts` on the server. Invented values: the phone numbers
 * are not real, and the domain is example.com.
 */
class ContactCardValidationTest {

    private val anna = ContactCard(
        name = "Anna Tran",
        company = "Northwind Studio",
        phones = listOf("+84 90 555 0101"),
        emails = listOf("anna@example.com"),
    )

    @Test
    fun `a contact with a name and one phone or one email is valid`() {
        assertEquals(emptyMap<ContactField, FieldMessage>(), validateContactCard(anna))
        assertEquals(emptyMap<ContactField, FieldMessage>(), validateContactCard(anna.copy(emails = emptyList())))
        assertEquals(emptyMap<ContactField, FieldMessage>(), validateContactCard(anna.copy(phones = emptyList())))
    }

    @Test
    fun `a name is required`() {
        assertEquals(
            mapOf(ContactField.Name to FieldMessage.Key.NameRequired),
            validateContactCard(anna.copy(name = "  ")),
        )
    }

    /** The error is on the first phone row, the first of the two groups on the screen. */
    @Test
    fun `a contact with no phone and no email is told to add one`() {
        assertEquals(
            mapOf(ContactField.Phone(0) to FieldMessage.Key.PhoneOrEmailRequired),
            validateContactCard(anna.copy(phones = listOf(" "), emails = emptyList())),
        )
    }

    @Test
    fun `a row that is not a phone or not an email is named by its index`() {
        val errors = validateContactCard(
            anna.copy(
                phones = listOf("+84 90 555 0101", "call me"),
                emails = listOf("anna at example.com"),
            ),
        )

        assertEquals(
            mapOf(
                ContactField.Phone(1) to FieldMessage.Key.NotAPhone,
                ContactField.Email(0) to FieldMessage.Key.NotAnEmail,
            ),
            errors,
        )
    }

    /** A wrong row already says what to fix. "Add a phone or an email" would be the wrong hint. */
    @Test
    fun `a wrong row and no valid value gives only the error of that row`() {
        assertEquals(
            mapOf(ContactField.Phone(0) to FieldMessage.Key.NotAPhone),
            validateContactCard(anna.copy(phones = listOf("call me"), emails = emptyList())),
        )
    }

    /** An emptied field stays on the screen. It is dropped at Save, so it is no error. */
    @Test
    fun `an empty row is not an error`() {
        assertEquals(
            emptyMap<ContactField, FieldMessage>(),
            validateContactCard(anna.copy(phones = listOf("", "+84 90 555 0101"), emails = listOf(" "))),
        )
    }

    @Test
    fun `a value over the limit of the server is refused`() {
        val errors = validateContactCard(
            anna.copy(
                name = "x".repeat(201),
                company = "x".repeat(201),
                jobTitle = "x".repeat(201),
                phones = listOf("1".repeat(41)),
                emails = listOf("a".repeat(250) + "@b.cd"),
            ),
        )

        assertEquals(
            mapOf(
                ContactField.Name to FieldMessage.TooLong(200),
                ContactField.Company to FieldMessage.TooLong(200),
                ContactField.JobTitle to FieldMessage.TooLong(200),
                ContactField.Phone(0) to FieldMessage.TooLong(40),
                ContactField.Email(0) to FieldMessage.TooLong(254),
            ),
            errors,
        )
    }

    /** Three digits, in any format. Formats differ by country, so nothing more is checked. */
    @Test
    fun `a phone needs three digits`() {
        listOf("+84 90 555 0101", "(024) 555-0101", "113").forEach { assertTrue(it, isPhone(it)) }
        listOf("", "call me", "ext. 12").forEach { assertFalse(it, isPhone(it)) }
    }

    @Test
    fun `an email needs one at sign with text on both sides and no space`() {
        listOf("anna@example.com", "a.b+c@mail.example.org").forEach { assertTrue(it, isEmail(it)) }
        listOf("", "anna.example.com", "@example.com", "anna@", "anna @example.com", "anna@@example.com")
            .forEach { assertFalse(it, isEmail(it)) }
    }
}
