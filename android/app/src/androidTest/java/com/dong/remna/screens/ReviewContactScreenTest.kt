package com.dong.remna.screens

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.domain.contact.ContactCard
import com.dong.remna.core.domain.contact.ContactDraft
import com.dong.remna.core.domain.contact.ContactField
import com.dong.remna.feature.draft.ui.contact.ReviewContactScreen
import com.dong.remna.feature.draft.ui.contact.ReviewContactUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The review screen of a contact draft. New in step 3. Invented values: the phone numbers are not
 * real, and the domain is example.com.
 */
class ReviewContactScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val anna = ContactCard(
        name = "Anna Tran",
        company = "Northwind Studio",
        jobTitle = "Product designer",
        phones = listOf("+84 90 555 0101", "+84 24 555 0102"),
        emails = listOf("anna@example.com"),
    )
    private val minh = ContactCard(name = "Minh Le", phones = listOf("090 555 0134"))

    private val loaded = ReviewContactUiState(draft = ContactDraft(candidates = listOf(anna, minh)))

    @Test
    fun theFirstCandidateFillsItsFieldsWithOneFieldPerPhone() {
        setScreen(loaded)

        compose.onNodeWithText("Review contact").assertIsDisplayed()
        compose.onNodeWithText("Anna Tran").assertIsDisplayed()
        compose.onNodeWithText("Northwind Studio").assertIsDisplayed()
        compose.onNodeWithText("Product designer").assertIsDisplayed()
        compose.onNodeWithText("+84 90 555 0101").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("+84 24 555 0102").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("anna@example.com").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Phone").assertCountEquals(2)
        compose.onAllNodesWithContentDescription("Email").assertCountEquals(1)
    }

    /** The user can type the one way to reach the person that the AI did not read. */
    @Test
    fun aContactWithNoEmailStillHasOneEmptyEmailField() {
        setScreen(ReviewContactUiState(draft = ContactDraft(candidates = listOf(minh))))

        compose.onAllNodesWithContentDescription("Phone").assertCountEquals(1)
        compose.onAllNodesWithContentDescription("Email").assertCountEquals(1)
    }

    @Test
    fun editingAPhoneHandsBackTheWholeCardWithThatRowChanged() {
        var edited: ContactCard? = null
        compose.setRemnaContent { ReviewContactScreen(uiState = loaded, onCardChange = { edited = it }) }

        compose.onAllNodesWithContentDescription("Phone")[1].performScrollTo().performTextReplacement("+84 24 555 0199")

        assertEquals(anna.copy(phones = listOf("+84 90 555 0101", "+84 24 555 0199")), edited)
    }

    /** The row stays, so the numbers of the other rows do not move. The server drops it. */
    @Test
    fun anEmptiedPhoneStaysAsAnEmptyRow() {
        var edited: ContactCard? = null
        compose.setRemnaContent { ReviewContactScreen(uiState = loaded, onCardChange = { edited = it }) }

        compose.onAllNodesWithContentDescription("Phone")[0].performScrollTo().performTextReplacement("")

        assertEquals(listOf("", "+84 24 555 0102"), edited?.phones)
    }

    @Test
    fun typingInTheEmptyEmailFieldAddsTheEmail() {
        var edited: ContactCard? = null
        compose.setRemnaContent {
            ReviewContactScreen(
                uiState = ReviewContactUiState(draft = ContactDraft(candidates = listOf(minh))),
                onCardChange = { edited = it },
            )
        }

        compose.onNodeWithContentDescription("Email").performScrollTo().performTextReplacement("minh@example.com")

        assertEquals(minh.copy(emails = listOf("minh@example.com")), edited)
    }

    @Test
    fun anEmptiedNameIsHandedBackAsNoValue() {
        var edited: ContactCard? = null
        compose.setRemnaContent { ReviewContactScreen(uiState = loaded, onCardChange = { edited = it }) }

        compose.onNodeWithContentDescription("Name").performTextReplacement("")

        assertEquals(anna.copy(name = null), edited)
    }

    /** One wrong digit makes a number useless, so the error is under the row that has it. */
    @Test
    fun theErrorOfARowShowsUnderThatRowWithTheNotice() {
        var saves = 0
        compose.setRemnaContent {
            ReviewContactScreen(
                uiState = loaded.copy(
                    draft = loaded.draft?.withCard(anna.copy(phones = listOf("+84 90 555 0101", "call me"))),
                    errors = mapOf(ContactField.Phone(1) to FieldMessage.Key.NotAPhone),
                    showInvalidNotice = true,
                ),
                onSave = { saves++ },
            )
        }

        compose.onNodeWithText("This is not a phone number.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Add a name, and a phone number or an email.").performScrollTo().assertIsDisplayed()
        assertEquals(0, saves)
    }

    @Test
    fun theChoiceLinkShowsOnlyWithTwoCandidates() {
        setScreen(ReviewContactUiState(draft = ContactDraft(candidates = listOf(anna))))

        compose.onAllNodesWithText("Choose a different contact").assertCountEquals(0)
    }

    @Test
    fun theOpenListShowsEveryContactAndHandsBackTheChosenOne() {
        val chosen = mutableListOf<Int>()
        compose.setRemnaContent {
            ReviewContactScreen(uiState = loaded.copy(showChoices = true), onCandidatePicked = { chosen += it })
        }

        compose.onNodeWithText("Contacts in this screenshot").assertIsDisplayed()
        // The second line of a row: the company, or the first phone.
        compose.onNodeWithText("090 555 0134", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Minh Le").performClick()

        assertEquals(listOf(1), chosen)
    }

    @Test
    fun saveContactAndChooseCallBack() {
        var saves = 0
        var opened = 0
        compose.setRemnaContent {
            ReviewContactScreen(uiState = loaded, onSave = { saves++ }, onChooseClick = { opened++ })
        }

        compose.onNodeWithText("Save contact").performClick()
        compose.onNodeWithText("Choose a different contact").performClick()

        assertEquals(1, saves)
        assertEquals(1, opened)
    }

    @Test
    fun savingHidesTheLabelAndStopsTheOtherActions() {
        setScreen(loaded.copy(saving = true))

        compose.onNodeWithText("Save contact").assertDoesNotExist()
        compose.onNodeWithText("Discard").assertIsNotEnabled()
    }

    /** Six fields are more than a small screen holds. The fields scroll, and the actions stay. */
    @Test
    fun allThreeActionsStayOnScreenOnANarrowPhoneAtTheLargeFontSize() {
        setScreen(loaded, size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Choose a different contact").assertIsDisplayed()
        compose.onNodeWithText("Discard").assertIsDisplayed()
        compose.onNodeWithText("Save contact").assertIsDisplayed()
        compose.onNodeWithText("anna@example.com").performScrollTo().assertIsDisplayed()
    }

    private fun setScreen(uiState: ReviewContactUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) { ReviewContactScreen(uiState = uiState) }
}
