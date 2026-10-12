package com.dong.remna.core.data.analysis

import com.dong.remna.core.domain.contact.ContactCard
import kotlinx.serialization.Serializable

/**
 * The finalize body of a contact. `contact.schemas.ts` is the contract.
 *
 * **No default values**, for the reason written out in [ReservationDraftDto]: a missing key is a
 * 422, also for a list with nothing in it.
 */
@Serializable
data class ContactBodyDto(
    val name: String?,
    val company: String?,
    val jobTitle: String?,
    val phones: List<String>,
    val emails: List<String>,
)

/**
 * The values as the user typed them, with the rows in the order of the screen. An emptied row is
 * sent too: the server drops it, and it names a wrong row by its place in this list
 * (`phones.1`), which is then the row of the screen.
 */
fun ContactCard.toBody(): ContactBodyDto = ContactBodyDto(
    name = name,
    company = company,
    jobTitle = jobTitle,
    phones = phones,
    emails = emails,
)
