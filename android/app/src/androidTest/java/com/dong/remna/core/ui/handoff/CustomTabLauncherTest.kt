package com.dong.remna.core.ui.handoff

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dong.remna.feature.profile.ui.PRIVACY_URL
import com.dong.remna.feature.profile.ui.TERMS_URL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Custom Tab of a page of Remnas, like the privacy policy.
 *
 * No test here starts a browser. [RecordingContext] takes the place of the Activity.
 */
@RunWith(AndroidJUnit4::class)
class CustomTabLauncherTest {

    private val appContext: Context = InstrumentationRegistry.getInstrumentation().targetContext

    /**
     * - `EXTRA_SESSION` makes it a Custom Tab. A browser with no Custom Tabs reads only the link.
     * - No `NEW_TASK`: the tab opens in the task of Remnas, so Back returns to Profile.
     * - No toolbar color: the tab keeps the colors of the browser.
     */
    @Test
    fun theLegalPagesOpenInACustomTabWithTheirTitle() {
        listOf(PRIVACY_URL, TERMS_URL).forEach { url ->
            val context = RecordingContext(appContext)

            assertTrue(context.openCustomTab(url))

            val intent = context.started.single()
            assertEquals(Intent.ACTION_VIEW, intent.action)
            assertEquals(url, intent.dataString)
            assertTrue(intent.hasExtra(CustomTabsIntent.EXTRA_SESSION))
            assertEquals(
                CustomTabsIntent.SHOW_PAGE_TITLE,
                intent.getIntExtra(CustomTabsIntent.EXTRA_TITLE_VISIBILITY_STATE, CustomTabsIntent.NO_TITLE),
            )
            assertEquals(0, intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
            assertFalse(intent.hasExtra(CustomTabsIntent.EXTRA_TOOLBAR_COLOR))
        }
    }

    /** No browser, or one that refuses the start: false, so Profile shows its error line. */
    @Test
    fun aPageThatNoAppCanOpenAnswersFalseAndDoesNotCrash() {
        listOf(
            { ActivityNotFoundException("no browser") },
            { SecurityException("not exported") },
        ).forEach { refusal ->
            val context = RecordingContext(appContext, refuse = { true }, refusal = refusal)

            assertFalse(context.openCustomTab(PRIVACY_URL))

            assertEquals(1, context.started.size)
        }
    }
}
