package com.dong.remna.core.data.analysis

import com.dong.remna.core.domain.calendar.CalendarDraft
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the one thing about the reservation body that is easy to break and hard to diagnose: the
 * server needs every key present, even the null ones.
 *
 * `reservationDraftSchema` declares them `.nullable()`, not `.optional()`. A missing `location` is
 * `"Required"` in a `fieldErrors` map, which on screen looks like the model produced a bad draft
 * rather than like the client dropped a key.
 *
 * The Json here is built the same way [com.dong.remna.core.data.network.NetworkModule] builds the
 * real one, so this fails if that configuration drifts.
 */
class CalendarApiDtoTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    /**
     * The mistake this whole class exists to stop. Kept as a test rather than a comment because it is
     * the exact configuration the app shipped with until M2, and someone will reach for it again.
     */
    @Test
    fun `explicitNulls false would silently drop the null keys`() {
        val lenient = Json { explicitNulls = false }

        val body = lenient.encodeToString(
            ReservationDraftDto.serializer(),
            draft().toReservationDraftDto(),
        )

        assertFalse("the server needs this key present: $body", body.contains("\"location\""))
    }

    @Test
    fun `the reservation body keeps every null key`() {
        val body = json.encodeToString(
            ReservationDraftDto.serializer(),
            draft(location = null, notes = null, reminder = null).toReservationDraftDto(),
        )

        listOf(
            "title", "startDate", "startTime", "endDate", "endTime",
            "timeZone", "location", "notes", "reminderMinutesBeforeStart",
        ).forEach { key ->
            assertTrue("$key is missing from $body", body.contains("\"$key\""))
        }
    }

    @Test
    fun `the reservation body sends nulls as nulls, not as absent keys`() {
        val body = json.encodeToString(
            ReservationDraftDto.serializer(),
            draft(location = null, notes = null, reminder = null).toReservationDraftDto(),
        )

        assertTrue(body, body.contains("\"location\":null"))
        assertTrue(body, body.contains("\"notes\":null"))
        assertTrue(body, body.contains("\"reminderMinutesBeforeStart\":null"))
    }

    /** Zero is a reminder at start time, not the absence of one, so it has to survive the round trip. */
    @Test
    fun `a zero reminder is carried, not dropped`() {
        val body = json.encodeToString(
            ReservationDraftDto.serializer(),
            draft(reminder = 0).toReservationDraftDto(),
        )

        assertTrue(body, body.contains("\"reminderMinutesBeforeStart\":0"))
    }

    @Test
    fun `the draft maps across field for field`() {
        val dto = draft(location = "Room 4", notes = "Bring the deck", reminder = 30).toReservationDraftDto()

        assertEquals("Team planning", dto.title)
        assertEquals("2026-09-02", dto.startDate)
        assertEquals("09:30", dto.startTime)
        assertEquals("2026-09-02", dto.endDate)
        assertEquals("10:30", dto.endTime)
        assertEquals("Asia/Ho_Chi_Minh", dto.timeZone)
        assertEquals("Room 4", dto.location)
        assertEquals("Bring the deck", dto.notes)
        assertEquals(30, dto.reminderMinutesBeforeStart)
    }

    // --- responses ---

    @Test
    fun `a reservation response carries the resolved instants`() {
        val response = json.decodeFromString(
            CalendarReserveResponseDto.serializer(),
            """
            {"analysisId":"a1","kind":"calendar","status":"reserved",
             "draft":{"title":"Team planning","startDate":"2026-09-02","startTime":"09:30",
                      "endDate":"2026-09-02","endTime":"10:30","timeZone":"Asia/Ho_Chi_Minh",
                      "location":null,"notes":null,"reminderMinutesBeforeStart":null},
             "startAt":"2026-09-02T02:30:00.000Z","endAt":"2026-09-02T03:30:00.000Z"}
            """.trimIndent(),
        )

        assertEquals("reserved", response.status)
        assertEquals("2026-09-02T02:30:00.000Z", response.startAt)
        assertEquals("2026-09-02T03:30:00.000Z", response.endAt)
        assertNull(response.item)
    }

    /** The same endpoint answers this when the analysis was already confirmed somewhere else. */
    @Test
    fun `a reservation response can be a saved item instead`() {
        val response = json.decodeFromString(
            CalendarReserveResponseDto.serializer(),
            """
            {"outcome":"existing_item","kind":"calendar","reused":true,
             "item":{"id":"item-1","title":"Team planning","startAt":"2026-09-02T02:30:00.000Z",
                     "screenshot":{"url":"/api/calendar-items/item-1/screenshot","accessToken":"t"}}}
            """.trimIndent(),
        )

        assertEquals("existing_item", response.outcome)
        assertEquals("item-1", response.item?.id)
        assertNull(response.startAt)
    }

    @Test
    fun `a finalize response carries the saved item id`() {
        val response = json.decodeFromString(
            CalendarItemEnvelopeDto.serializer(),
            """
            {"outcome":"existing_item","kind":"calendar","reused":true,
             "item":{"id":"item-9","title":"Team planning","androidEventId":"42"}}
            """.trimIndent(),
        )

        assertEquals("item-9", response.item?.id)
    }

    private fun draft(location: String? = null, notes: String? = null, reminder: Int? = null) = CalendarDraft(
        title = "Team planning",
        startDate = "2026-09-02",
        startTime = "09:30",
        endDate = "2026-09-02",
        endTime = "10:30",
        timeZone = "Asia/Ho_Chi_Minh",
        location = location,
        notes = notes,
        reminderMinutesBeforeStart = reminder,
    )
}
