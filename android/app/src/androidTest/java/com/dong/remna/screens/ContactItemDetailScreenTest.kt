@file:OptIn(ExperimentalTime::class)

package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.handoff.HandOff
import com.dong.remna.feature.library.ui.SavedItemPreviews
import com.dong.remna.feature.library.ui.detail.ContactItemDetailScreen
import com.dong.remna.feature.library.ui.detail.SavedItemDetailUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import kotlin.time.ExperimentalTime

/** The screen of a saved contact. New in step 3. */
class ContactItemDetailScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val contact = SavedItemPreviews.contact
    private val loaded = SavedItemDetailUiState(item = contact, loading = false)

    @Test
    fun everyFieldOfTheSavedContactIsOnScreen() {
        setDetail(loaded)

        compose.onNodeWithText("Saved contact").assertIsDisplayed()
        compose.onNodeWithText("CONTACT").assertIsDisplayed()
        compose.onNodeWithText("Anna Tran").assertIsDisplayed()
        compose.onNodeWithText("Product designer · Northwind Studio").assertIsDisplayed()
        compose.onNodeWithText("+84 90 555 0101").assertIsDisplayed()
        compose.onNodeWithText("+84 24 555 0102").assertIsDisplayed()
        compose.onNodeWithText("anna@example.com").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Add to Contacts").assertIsDisplayed()
    }

    @Test
    fun aContactWithNoCompanyAndNoJobTitleShowsNoEmptyLine() {
        setDetail(
            SavedItemDetailUiState(
                item = contact.copy(company = null, jobTitle = null, emails = emptyList()),
                loading = false,
            ),
        )

        compose.onNodeWithText("Anna Tran").assertIsDisplayed()
        compose.onNodeWithText("Northwind Studio", substring = true).assertDoesNotExist()
        compose.onNodeWithText("anna@example.com").assertDoesNotExist()
    }

    @Test
    fun addToContactsHandsBackEveryFieldOfTheContact() {
        val handOffs = mutableListOf<HandOff>()
        compose.setRemnaContent { ContactItemDetailScreen(uiState = loaded, onHandOff = { handOffs += it }) }

        compose.onNodeWithText("Add to Contacts").performClick()

        assertEquals(
            listOf<HandOff>(
                HandOff.NewContact(
                    name = "Anna Tran",
                    company = "Northwind Studio",
                    jobTitle = "Product designer",
                    phones = listOf("+84 90 555 0101", "+84 24 555 0102"),
                    emails = listOf("anna@example.com"),
                ),
            ),
            handOffs,
        )
    }

    /** Remnas cannot know if the user saved the contact in the form, so the button stays. */
    @Test
    fun theButtonStaysAfterATap() {
        compose.setRemnaContent { ContactItemDetailScreen(uiState = loaded) }

        compose.onNodeWithText("Add to Contacts").performClick()

        compose.onNodeWithText("Add to Contacts").assertIsDisplayed()
    }

    @Test
    fun theNoAppMessageShowsUnderTheContact() {
        setDetail(loaded.copy(error = DomainError.NoAppForHandOff))

        compose.onNodeWithText("No app on this phone can open this.").performScrollTo().assertIsDisplayed()
    }

    /** The dialog says what stays: the contact in the Contacts app of the phone. */
    @Test
    fun deleteAsksBeforeItDeletesAndSaysThatThePhoneContactStays() {
        var deletes = 0
        compose.setRemnaContent { ContactItemDetailScreen(uiState = loaded, onDelete = { deletes++ }) }

        compose.onNodeWithText("Delete contact and screenshot").performClick()
        assertEquals(0, deletes)

        compose.onNodeWithText("Delete contact?").assertIsDisplayed()
        compose.onNodeWithText("The contact in your Contacts app stays.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Delete").performClick()

        assertEquals(1, deletes)
    }

    @Test
    fun bothActionsStayOnScreenOnANarrowPhoneAtTheLargeFontSize() {
        setDetail(loaded, size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Add to Contacts").assertIsDisplayed()
        compose.onNodeWithText("Delete contact and screenshot").assertIsDisplayed()
    }

    private fun setDetail(uiState: SavedItemDetailUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) { ContactItemDetailScreen(uiState = uiState) }
}
