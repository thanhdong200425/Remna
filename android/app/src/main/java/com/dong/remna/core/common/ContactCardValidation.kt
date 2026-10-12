package com.dong.remna.core.common

import com.dong.remna.core.domain.contact.ContactCard
import com.dong.remna.core.domain.contact.ContactField

/**
 * The checks of a contact before Save. The server runs the same ones
 * (`contact-draft.service.ts`), and [isPhone] and [isEmail] are the two rules of
 * `contact.schemas.ts`.
 *
 * - A name is required.
 * - A row that is not empty must hold a phone number, or an email address.
 * - One phone or one email is required. This error is on the first phone row, and it shows only
 *   when no row has an error of its own: a wrong row already tells the user what to fix.
 *
 * An empty row is not an error. It is dropped at Save.
 */
fun validateContactCard(card: ContactCard): Map<ContactField, String> {
    val errors = mutableMapOf<ContactField, String>()

    when {
        card.name.isNullOrBlank() -> errors[ContactField.Name] = CONTACT_NAME_REQUIRED
        else -> tooLong(card.name, TEXT_LIMIT)?.let { errors[ContactField.Name] = it }
    }
    tooLong(card.company, TEXT_LIMIT)?.let { errors[ContactField.Company] = it }
    tooLong(card.jobTitle, TEXT_LIMIT)?.let { errors[ContactField.JobTitle] = it }

    card.phones.forEachIndexed { index, phone ->
        when {
            phone.isBlank() -> Unit
            phone.length > PHONE_LIMIT -> errors[ContactField.Phone(index)] = "Keep this under $PHONE_LIMIT characters."
            !isPhone(phone) -> errors[ContactField.Phone(index)] = NOT_A_PHONE
        }
    }
    card.emails.forEachIndexed { index, email ->
        when {
            email.isBlank() -> Unit
            email.length > EMAIL_LIMIT -> errors[ContactField.Email(index)] = "Keep this under $EMAIL_LIMIT characters."
            !isEmail(email.trim()) -> errors[ContactField.Email(index)] = NOT_AN_EMAIL
        }
    }

    val noRowFailed = errors.keys.none { it is ContactField.Phone || it is ContactField.Email }
    if (noRowFailed && card.phones.all { it.isBlank() } && card.emails.all { it.isBlank() }) {
        errors[ContactField.Phone(0)] = PHONE_OR_EMAIL_REQUIRED
    }

    return errors
}

/** At least 3 digits. Phone formats differ by country, so nothing more is checked. */
fun isPhone(value: String): Boolean = value.count { it.isDigit() } >= 3

/** One `@` with text on both sides, and no space. */
fun isEmail(value: String): Boolean = EMAIL.matches(value)

internal const val CONTACT_NAME_REQUIRED = "Name is required."
internal const val PHONE_OR_EMAIL_REQUIRED = "Add a phone number or an email."
internal const val NOT_A_PHONE = "This is not a phone number."
internal const val NOT_AN_EMAIL = "This is not an email address."

private const val TEXT_LIMIT = 200
private const val PHONE_LIMIT = 40
private const val EMAIL_LIMIT = 254
private val EMAIL = Regex("^[^\\s@]+@[^\\s@]+$")

private fun tooLong(value: String?, limit: Int): String? =
    if (value != null && value.length > limit) "Keep this under $limit characters." else null
