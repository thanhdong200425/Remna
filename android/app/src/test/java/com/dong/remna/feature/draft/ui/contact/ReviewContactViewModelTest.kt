package com.dong.remna.feature.draft.ui.contact

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.contact.ContactCard
import com.dong.remna.core.domain.contact.ContactDraft
import com.dong.remna.core.domain.contact.ContactField
import com.dong.remna.core.testing.FakeAnalysisFlowRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Invented values. The phone numbers are not real, and the domain is example.com. */
class ReviewContactViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // --- what arrives on screen ------------------------------------------------------------------

    @Test
    fun `the first candidate reaches the screen`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(anna, state.card)
        assertEquals(emptyMap<ContactField, FieldMessage>(), state.errors)
        assertTrue(state.canChooseAnother)
    }

    @Test
    fun `a draft with one contact offers no other contact`() = runTest {
        val viewModel = viewModel(flowWith(ContactDraft(candidates = listOf(anna))))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.canChooseAnother)
    }

    @Test
    fun `a flow with no contact draft leaves`() = runTest {
        val viewModel = viewModel(PersistedFlow())

        viewModel.events.test {
            advanceUntilIdle()
            assertEquals(ReviewContactEvent.Left, awaitItem())
        }
    }

    // --- editing --------------------------------------------------------------------------------

    @Test
    fun `every edit is stored, in the selected candidate`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onCardChange(anna.copy(phones = listOf("+84 90 555 0109")))
        advanceUntilIdle()

        assertEquals(listOf("+84 90 555 0109"), viewModel.uiState.value.card?.phones)
        assertEquals(
            draft.withCard(anna.copy(phones = listOf("+84 90 555 0109"))),
            repository.persistedContactDrafts.single(),
        )
        assertTrue(repository.flow.value.draftEdited)
    }

    /** One wrong digit makes a number useless, so the user must see which row to fix. */
    @Test
    fun `a row that is not a phone number shows its own error`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onCardChange(anna.copy(phones = listOf("+84 90 555 0101", "call me")))

        assertEquals(
            mapOf(ContactField.Phone(1) to FieldMessage.Key.NotAPhone),
            viewModel.uiState.value.errors,
        )
    }

    /** An emptied field stays on the screen. The server drops it when it saves the contact. */
    @Test
    fun `an empty phone row is no error and is sent as the screen has it`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()
        val edited = anna.copy(phones = listOf("", "+84 90 555 0101"))

        viewModel.onCardChange(edited)
        assertEquals(emptyMap<ContactField, FieldMessage>(), viewModel.uiState.value.errors)

        viewModel.events.test {
            viewModel.onSave()
            advanceUntilIdle()
            assertEquals(ReviewContactEvent.Saved("contact-1"), awaitItem())
        }
        assertEquals(listOf(edited), repository.confirmedContacts)
    }

    // --- another candidate ----------------------------------------------------------------------

    @Test
    fun `choosing another candidate shows its fields and keeps the edits of the first`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()
        viewModel.onCardChange(anna.copy(jobTitle = "Lead designer"))

        viewModel.onChooseClick()
        assertTrue(viewModel.uiState.value.showChoices)
        viewModel.onCandidatePicked(1)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showChoices)
        assertEquals(minh, viewModel.uiState.value.card)
        assertEquals(1, repository.persistedContactDrafts.last().selected)

        viewModel.onCandidatePicked(0)
        assertEquals("Lead designer", viewModel.uiState.value.card?.jobTitle)
    }

    @Test
    fun `choosing another candidate is not an edit`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onCandidatePicked(1)
        viewModel.onChooseClick()
        viewModel.onChoiceDismiss()
        advanceUntilIdle()

        assertFalse(repository.flow.value.draftEdited)
        assertFalse(viewModel.uiState.value.showChoices)
    }

    // --- saving ---------------------------------------------------------------------------------

    /** The button is never disabled. The notice and the field error say what is wrong. */
    @Test
    fun `an invalid save shows the notice and sends nothing`() = runTest {
        val noWay = ContactCard(name = "Anna Tran")
        val repository = FakeAnalysisFlowRepository(flowWith(ContactDraft(candidates = listOf(noWay))))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onSave()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showInvalidNotice)
        assertEquals(
            mapOf(ContactField.Phone(0) to FieldMessage.Key.PhoneOrEmailRequired),
            viewModel.uiState.value.errors,
        )
        assertTrue(repository.confirmedContacts.isEmpty())

        // The next edit takes the notice away.
        viewModel.onCardChange(noWay.copy(emails = listOf("anna@example.com")))
        assertFalse(viewModel.uiState.value.showInvalidNotice)
        assertEquals(emptyMap<ContactField, FieldMessage>(), viewModel.uiState.value.errors)
    }

    @Test
    fun `a save sends the contact on the screen and opens its item`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()
        viewModel.onCandidatePicked(1)
        viewModel.onCardChange(minh.copy(company = "Blue River Trading"))

        viewModel.events.test {
            viewModel.onSave()
            advanceUntilIdle()
            assertEquals(ReviewContactEvent.Saved("contact-1"), awaitItem())
        }
        assertEquals(listOf(minh.copy(company = "Blue River Trading")), repository.confirmedContacts)
    }

    /** The server can refuse a row the app accepted. Its text is shown, and the fields stay. */
    @Test
    fun `a failed save keeps the fields and shows the reason`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val refused = DomainError.Api(
            status = 422,
            code = "INVALID_CONTACT_DRAFT",
            message = "Review the highlighted contact fields.",
        )
        repository.confirmContactResult = AppResult.Failure(refused)
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onSave()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(refused, state.error)
        assertFalse(state.saving)
        assertEquals(anna, state.card)
    }

    @Test
    fun `a second tap while saving sends one request`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onSave()
        viewModel.onSave()
        advanceUntilIdle()

        assertEquals(1, repository.confirmedContacts.size)
    }

    /** A save empties the flow before this screen is finished. That is not "nothing to show". */
    @Test
    fun `an empty flow during a save does not send the user Home`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onSave()
            repository.flow.value = PersistedFlow()
            advanceUntilIdle()

            assertEquals(ReviewContactEvent.Saved("contact-1"), awaitItem())
            expectNoEvents()
        }
    }

    // --- kind switch ----------------------------------------------------------------------------

    /** Without the flag, this screen would send the user Home while the switch screen opens. */
    @Test
    fun `nothing navigates from here after a kind switch started`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onSwitchKindStarted()
            repository.flow.value = PersistedFlow(
                analysis = DraftAnalysis.Calendar(
                    analysisId = "an_1",
                    expiresAt = EXPIRES_AT,
                    draft = CalendarDraft(title = "Team dinner", timeZone = "UTC"),
                ),
            )
            advanceUntilIdle()

            expectNoEvents()
        }
    }

    // --- discarding -----------------------------------------------------------------------------

    @Test
    fun `discard asks first, then clears the flow and leaves`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onDiscardRequest()
        assertTrue(viewModel.uiState.value.showDiscardDialog)
        assertEquals(0, repository.rejectCalls)

        viewModel.events.test {
            viewModel.onDiscardConfirm()
            advanceUntilIdle()
            assertEquals(ReviewContactEvent.Left, awaitItem())
            assertEquals(1, repository.rejectCalls)
        }
    }

    // --- onboarding sample ----------------------------------------------------------------------
    // No sample is a contact. These are the paths of a sample that the AI reads as a contact.

    @Test
    fun `saving a sample ends the sample instead of opening the contact`() = runTest {
        val viewModel = viewModel(flowWith().copy(sample = SampleKind.Event))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSample)

        viewModel.events.test {
            viewModel.onSave()
            advanceUntilIdle()
            assertEquals(ReviewContactEvent.SampleFinished(saved = true), awaitItem())
        }
    }

    @Test
    fun `a sample is discarded without the dialog, and Skip leaves without the share guide`() = runTest {
        val discarded = FakeAnalysisFlowRepository(flowWith().copy(sample = SampleKind.Event))
        val first = viewModel(repository = discarded)
        advanceUntilIdle()
        first.events.test {
            first.onDiscardRequest()
            advanceUntilIdle()
            assertEquals(ReviewContactEvent.SampleFinished(saved = false), awaitItem())
        }

        val skipped = FakeAnalysisFlowRepository(flowWith().copy(sample = SampleKind.Event))
        val second = viewModel(repository = skipped)
        advanceUntilIdle()
        second.events.test {
            second.onSkipDemo()
            advanceUntilIdle()
            assertEquals(ReviewContactEvent.Left, awaitItem())
        }
        assertEquals(1, discarded.rejectCalls)
        assertEquals(1, skipped.rejectCalls)
    }

    // --- helpers --------------------------------------------------------------------------------

    private fun viewModel(
        flow: PersistedFlow = flowWith(),
        repository: FakeAnalysisFlowRepository = FakeAnalysisFlowRepository(flow),
    ) = ReviewContactViewModel(repository)

    private fun flowWith(value: ContactDraft = draft) = PersistedFlow(
        analysis = DraftAnalysis.Contact(analysisId = "an_1", expiresAt = EXPIRES_AT, draft = value),
    )

    private companion object {
        const val EXPIRES_AT = "2026-09-10T00:00:00.000Z"

        val anna = ContactCard(
            name = "Anna Tran",
            company = "Northwind Studio",
            jobTitle = "Product designer",
            phones = listOf("+84 90 555 0101"),
            emails = listOf("anna@example.com"),
        )
        val minh = ContactCard(name = "Minh Le", phones = listOf("090 555 0102"))
        val draft = ContactDraft(candidates = listOf(anna, minh))
    }
}
