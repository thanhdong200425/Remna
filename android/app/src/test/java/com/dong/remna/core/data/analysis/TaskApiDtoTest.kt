package com.dong.remna.core.data.analysis

import com.dong.remna.core.domain.reminder.ReminderCard
import com.dong.remna.core.domain.task.TaskCard
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/** The same check [PlaceApiDtoTest] has: the server needs every key, also one with null. */
class TaskApiDtoTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Test
    fun `a task body writes nulls and drops no key`() {
        val body = json.encodeToString(TaskBodyDto.serializer(), TaskCard(title = "Buy milk").toBody())

        assertEquals("""{"title":"Buy milk","dueDate":null,"dueTime":null,"note":null}""", body)
    }

    @Test
    fun `a reminder body writes nulls and drops no key`() {
        val card = ReminderCard(title = "Call mom", date = "2026-10-12", time = "18:00")

        val body = json.encodeToString(ReminderBodyDto.serializer(), card.toBody())

        assertEquals("""{"title":"Call mom","date":"2026-10-12","time":"18:00","note":null}""", body)
    }
}
