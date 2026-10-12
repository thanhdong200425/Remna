package com.dong.remna.core.data.analysis

import com.dong.remna.core.domain.contact.ContactCard
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/** The server needs every key, also a null one and an empty list. See [PlaceApiDtoTest]. */
class ContactApiDtoTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Test
    fun `nulls and empty lists are written, no key is dropped`() {
        val body = json.encodeToString(ContactBodyDto.serializer(), ContactCard(name = "Anna Tran").toBody())

        assertEquals(
            """{"name":"Anna Tran","company":null,"jobTitle":null,"phones":[],"emails":[]}""",
            body,
        )
    }

    /** A wrong row comes back as `phones.1`. That must be the second field of the screen. */
    @Test
    fun `the rows keep the order of the screen, with the empty ones`() {
        val card = ContactCard(name = "Anna Tran", phones = listOf("", "+84 90 555 0101"), emails = listOf(" "))

        assertEquals(listOf("", "+84 90 555 0101"), card.toBody().phones)
        assertEquals(listOf(" "), card.toBody().emails)
    }
}
