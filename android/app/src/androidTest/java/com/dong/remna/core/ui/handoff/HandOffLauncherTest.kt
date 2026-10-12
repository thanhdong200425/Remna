package com.dong.remna.core.ui.handoff

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dong.remna.core.domain.handoff.HandOff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The intents of a hand-off, and the order the launcher tries them in.
 *
 * No test here starts an app. [RecordingContext] takes the place of the Activity: it keeps each
 * intent, and it refuses the ones a test names, as a phone with no app for them does.
 */
@RunWith(AndroidJUnit4::class)
class HandOffLauncherTest {

    private val appContext: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun theCalendarIntentViewsTheEvent() {
        val intent = HandOff.CalendarEvent(eventId = "42").intents().single()

        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("content://com.android.calendar/events/42", intent.dataString)
        // The calendar app opens as its own task, as before the hand-off type existed.
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test
    fun theFirstIntentAnAppTakesIsTheOnlyOneStarted() {
        val context = RecordingContext(appContext)

        assertTrue(context.open(HandOff.CalendarEvent(eventId = "42")))

        assertEquals(1, context.started.size)
    }

    @Test
    fun noAppForAnyIntentAnswersFalseAndDoesNotCrash() {
        val context = RecordingContext(appContext, refuse = { true })

        assertFalse(context.open(HandOff.CalendarEvent(eventId = "42")))

        assertEquals(1, context.started.size)
    }

    @Test
    fun anAppThatRefusesTheStartAnswersFalse() {
        val context = RecordingContext(appContext, refuse = { true }, refusal = { SecurityException("not exported") })

        assertFalse(context.open(HandOff.CalendarEvent(eventId = "42")))
    }
}

/** Keeps each intent it is asked to start. Throws for the intents that [refuse] names. */
internal class RecordingContext(
    base: Context,
    private val refuse: (Intent) -> Boolean = { false },
    private val refusal: () -> RuntimeException = { android.content.ActivityNotFoundException("no app") },
) : ContextWrapper(base) {

    val started = mutableListOf<Intent>()

    override fun startActivity(intent: Intent) {
        started += intent
        if (refuse(intent)) throw refusal()
    }
}
