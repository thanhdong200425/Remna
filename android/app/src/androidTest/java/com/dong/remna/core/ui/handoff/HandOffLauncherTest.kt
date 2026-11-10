package com.dong.remna.core.ui.handoff

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import android.provider.ContactsContract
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
    fun aReviewOpensThePublishedListingInPlayStoreFirst() {
        val context = RecordingContext(appContext)

        assertTrue(context.open(HandOff.PlayStoreReview))

        val intent = context.started.single()
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("com.android.vending", intent.`package`)
        assertEquals("https://play.google.com/store/apps/details?id=com.dong.remnas", intent.dataString)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test
    fun aReviewFallsBackToTheWebListingWhenPlayStoreIsMissingOrRefusesTheStart() {
        listOf(
            { android.content.ActivityNotFoundException("no Play Store") },
            { SecurityException("not exported") },
        ).forEach { refusal ->
            val context = RecordingContext(appContext, refuse = { it.`package` != null }, refusal = refusal)

            assertTrue(context.open(HandOff.PlayStoreReview))

            assertEquals(2, context.started.size)
            val web = context.started.last()
            assertEquals(Intent.ACTION_VIEW, web.action)
            assertEquals(null, web.`package`)
            assertEquals("https://play.google.com/store/apps/details?id=com.dong.remnas", web.dataString)
            assertTrue(web.hasCategory(Intent.CATEGORY_BROWSABLE))
            assertTrue(web.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        }
    }

    @Test
    fun aReviewWithNeitherPlayStoreNorABrowserAnswersFalse() {
        val context = RecordingContext(appContext, refuse = { true })

        assertFalse(context.open(HandOff.PlayStoreReview))

        assertEquals(2, context.started.size)
    }

    @Test
    fun theCalendarIntentViewsTheEvent() {
        val intent = HandOff.CalendarEvent(eventId = "42").intents().single()

        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("content://com.android.calendar/events/42", intent.dataString)
        // The calendar app opens as its own task, as before the hand-off type existed.
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    /** The map app first. The website of Google Maps is the second try. */
    @Test
    fun theMapIntentsAreAGeoSearchThenAWebLink() {
        val (geo, web) = HandOff.MapSearch(query = "Cafe Lumen, 12 Hang Bac").intents()

        assertEquals(Intent.ACTION_VIEW, geo.action)
        assertEquals("geo:0,0?q=Cafe%20Lumen%2C%2012%20Hang%20Bac", geo.dataString)
        assertEquals(Intent.ACTION_VIEW, web.action)
        assertEquals(
            "https://www.google.com/maps/search/?api=1&query=Cafe%20Lumen%2C%2012%20Hang%20Bac",
            web.dataString,
        )
    }

    /** The user picks the app each time, so the intent is the chooser with the text inside. */
    @Test
    fun theShareIntentIsAChooserWithThePlainText() {
        val chooser = HandOff.ShareText("Overnight oats\n\n½ cup oats").intents().single()

        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertEquals(Intent.ACTION_SEND, send?.action)
        assertEquals("text/plain", send?.type)
        assertEquals("Overnight oats\n\n½ cup oats", send?.getStringExtra(Intent.EXTRA_TEXT))
    }

    /** `BROWSABLE` asks for a browser, or the app of that website. It opens as its own task. */
    @Test
    fun theLinkIntentViewsTheWebLinkInABrowser() {
        val intent = HandOff.OpenLink("https://example.com/overnight-oats").intents().single()

        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://example.com/overnight-oats", intent.dataString)
        assertTrue(intent.hasCategory(Intent.CATEGORY_BROWSABLE))
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    /** Invented values. The phone numbers are not real, and the domain is example.com. */
    private val anna = HandOff.NewContact(
        name = "Anna Tran",
        company = "Northwind Studio",
        jobTitle = "Product designer",
        phones = listOf("+84 90 555 0101", "+84 24 555 0102", "1900 555 018"),
        emails = listOf("anna@example.com", "hello@example.org"),
    )

    @Test
    fun theContactIntentOpensTheNewContactFormWithEveryField() {
        val intent = anna.intents().single()

        assertEquals(ContactsContract.Intents.Insert.ACTION, intent.action)
        assertEquals(ContactsContract.RawContacts.CONTENT_TYPE, intent.type)
        assertEquals("Anna Tran", intent.getStringExtra(ContactsContract.Intents.Insert.NAME))
        assertEquals("Northwind Studio", intent.getStringExtra(ContactsContract.Intents.Insert.COMPANY))
        assertEquals("Product designer", intent.getStringExtra(ContactsContract.Intents.Insert.JOB_TITLE))
    }

    /** The form has three places for a phone and three for an email. Each value has its own. */
    @Test
    fun threePhonesAndTwoEmailsUseTheirOwnPlacesInTheForm() {
        val intent = anna.intents().single()

        assertEquals("+84 90 555 0101", intent.getStringExtra(ContactsContract.Intents.Insert.PHONE))
        assertEquals("+84 24 555 0102", intent.getStringExtra(ContactsContract.Intents.Insert.SECONDARY_PHONE))
        assertEquals("1900 555 018", intent.getStringExtra(ContactsContract.Intents.Insert.TERTIARY_PHONE))
        assertEquals("anna@example.com", intent.getStringExtra(ContactsContract.Intents.Insert.EMAIL))
        assertEquals("hello@example.org", intent.getStringExtra(ContactsContract.Intents.Insert.SECONDARY_EMAIL))
        assertFalse(intent.hasExtra(ContactsContract.Intents.Insert.TERTIARY_EMAIL))
    }

    /**
     * The form opens inside the task of Remnas and closes after Save, so the user is back on the
     * saved contact. A new task would leave the user in the Contacts app.
     */
    @Test
    fun theContactFormReturnsToRemnasAfterSave() {
        val intent = anna.intents().single()

        assertTrue(intent.getBooleanExtra("finishActivityOnSaveCompleted", false))
        assertEquals(0, intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    @Test
    fun aContactWithNoCompanyPutsNoEmptyValueInTheForm() {
        val intent = anna.copy(company = null, jobTitle = null, emails = emptyList()).intents().single()

        assertFalse(intent.hasExtra(ContactsContract.Intents.Insert.COMPANY))
        assertFalse(intent.hasExtra(ContactsContract.Intents.Insert.JOB_TITLE))
        assertFalse(intent.hasExtra(ContactsContract.Intents.Insert.EMAIL))
    }

    @Test
    fun theFirstIntentAnAppTakesIsTheOnlyOneStarted() {
        val context = RecordingContext(appContext)

        assertTrue(context.open(HandOff.MapSearch(query = "Cafe Lumen")))

        assertEquals(1, context.started.size)
        assertEquals("geo", context.started.single().data?.scheme)
    }

    /** A phone with no map app: the `geo:` link has no taker, so the browser opens the search. */
    @Test
    fun theWebLinkIsStartedWhenNoMapAppTakesTheGeoLink() {
        val context = RecordingContext(appContext, refuse = { it.data?.scheme == "geo" })

        assertTrue(context.open(HandOff.MapSearch(query = "Cafe Lumen")))

        assertEquals(listOf("geo", "https"), context.started.map { it.data?.scheme })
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

    /** `CustomTabsIntent.launchUrl` starts with options. Without this, the real start would run. */
    override fun startActivity(intent: Intent, options: Bundle?) = startActivity(intent)
}
