package com.dong.remna.core.common

import com.dong.remna.core.testing.SavedItemFixtures.event
import com.dong.remna.core.testing.SavedItemFixtures.word
import org.junit.Assert.assertEquals
import org.junit.Test

/** Port of `expo/src/lib/__tests__/saved-items-test.ts`. */
class SavedItemsTest {

    @Test
    fun `interleaves both kinds newest saved first`() {
        val merged = mergeSavedItems(
            events = listOf(
                event("a", createdAt = "2026-09-01T00:00:00.000Z"),
                event("c", createdAt = "2026-09-03T00:00:00.000Z"),
            ),
            words = listOf(
                word("b", createdAt = "2026-09-02T00:00:00.000Z"),
                word("d", createdAt = "2026-09-04T00:00:00.000Z"),
            ),
        )

        assertEquals(listOf("d", "c", "b", "a"), merged.map { it.id })
    }

    @Test
    fun `handles either side being empty`() {
        assertEquals(emptyList<Any>(), mergeSavedItems(emptyList(), emptyList()))
        assertEquals(
            listOf("a"),
            mergeSavedItems(listOf(event("a")), emptyList()).map { it.id },
        )
        assertEquals(
            listOf("b"),
            mergeSavedItems(emptyList(), listOf(word("b"))).map { it.id },
        )
    }
}
