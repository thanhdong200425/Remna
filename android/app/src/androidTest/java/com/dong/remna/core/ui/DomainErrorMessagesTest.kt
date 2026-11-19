package com.dong.remna.core.ui

import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.intl.LocaleList
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.ApiErrorCodes
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A known API code shows the app's own string, in the app language, and not the English message of
 * the server. An unknown code still shows the message of the server.
 */
@RunWith(AndroidJUnit4::class)
class DomainErrorMessagesTest {

    @get:Rule
    val compose = createComposeRule()

    private fun scanLimit(message: String) = DomainError.Api(
        status = 429,
        code = ApiErrorCodes.SCAN_LIMIT_REACHED,
        message = message,
    )

    @Test
    fun theScanLimitShowsTheAppStringInEnglish() {
        assertEquals(
            "You used all your scans for this week.",
            messageIn("en", scanLimit(message = "A message only the server has.")),
        )
    }

    @Test
    fun theScanLimitShowsTheAppStringInVietnamese() {
        assertEquals(
            "Bạn đã dùng hết lượt quét của tuần này.",
            messageIn("vi", scanLimit(message = "You used all your scans for this week.")),
        )
    }

    /** The AI writes this message for one screenshot, so the app shows it as it is. */
    @Test
    fun anUnsupportedScreenshotKeepsTheMessageOfTheServer() {
        val error = DomainError.Api(
            status = 422,
            code = ApiErrorCodes.UNSUPPORTED_SCREENSHOT,
            message = "Ảnh này chỉ có một trò chơi.",
        )

        assertEquals("Ảnh này chỉ có một trò chơi.", messageIn("vi", error))
    }

    /** The server's English fallback, sent when the AI wrote no reason, follows the app language. */
    @Test
    fun theFallbackOfTheServerShowsTheAppString() {
        val error = DomainError.Api(
            status = 422,
            code = ApiErrorCodes.UNREADABLE_SCREENSHOT,
            message = "Remnas found nothing to save in this screenshot.",
        )

        assertEquals("Remnas không tìm thấy gì để lưu trong screenshot này.", messageIn("vi", error))
    }

    @Test
    fun anUnreadableScreenshotKeepsTheReasonOfTheAi() {
        val error = DomainError.Api(
            status = 422,
            code = ApiErrorCodes.UNREADABLE_SCREENSHOT,
            message = "Ảnh quá mờ để đọc.",
        )

        assertEquals("Ảnh quá mờ để đọc.", messageIn("vi", error))
    }

    @Test
    fun aWordLookupTimeoutSaysWord() {
        val error = DomainError.Api(status = 504, code = ApiErrorCodes.ANALYSIS_TIMEOUT, message = "Timed out.")
        var text = ""
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList("en"))) {
                text = wordLookupErrorMessage(error)
            }
        }
        compose.waitForIdle()

        assertEquals("Looking up that word timed out. Try again.", text)
    }

    private fun messageIn(languageTag: String, error: DomainError): String {
        var text = ""
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList(languageTag))) {
                text = domainErrorMessage(error)
            }
        }
        compose.waitForIdle()
        return text
    }
}
