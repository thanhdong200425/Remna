package com.dong.remna.feature.draft.ui.reminder

import app.cash.turbine.test
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.reminder.ReminderCard
import com.dong.remna.core.domain.reminder.ReminderDraft
import com.dong.remna.core.domain.reminder.ReminderField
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
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class ReviewReminderViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    /** Monday 2026-10-12, 09:00 in Ho Chi Minh City. */
    private val clock = Clock.fixed(Instant.parse("2026-10-12T02:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a reminder later today is not in the past`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(callMom, viewModel.uiState.value.card)
        assertFalse(viewModel.uiState.value.isPast)
    }

    /** 08:00 in the zone of the draft was one hour ago. The screen warns. Save still works. */
    @Test
    fun `a time that has passed is a warning, not an error`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.onCardChange(callMom.copy(time = "08:00"))

        assertTrue(viewModel.uiState.value.isPast)
        assertEquals(emptyMap<ReminderField, FieldMessage>(), viewModel.uiState.value.errors)

        viewModel.events.test {
            viewModel.onSave()
            advanceUntilIdle()
            assertEquals(ReviewReminderEvent.Saved("reminder-1"), awaitItem())
        }
        assertEquals("08:00", repository.confirmedReminders.single().time)
    }

    /** A switch from a task can find no time. Save waits for the user to add it. */
    @Test
    fun `a reminder with no time cannot be saved yet`() = runTest {
        val repository = FakeAnalysisFlowRepository(
            flowWith(ReminderDraft(listOf(callMom.copy(time = null)), timeZone = "Asia/Ho_Chi_Minh")),
        )
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.onSave()
        advanceUntilIdle()

        assertEquals(FieldMessage.Key.TimeRequired, viewModel.uiState.value.errors[ReminderField.Time])
        assertTrue(viewModel.uiState.value.showInvalidNotice)
        assertEquals(emptyList<ReminderCard>(), repository.confirmedReminders)
    }

    @Test
    fun `every edit is stored`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.onCardChange(callMom.copy(note = "Her birthday"))
        advanceUntilIdle()

        assertEquals("Her birthday", repository.persistedReminderDrafts.single().card.note)
    }

    private fun viewModel(repository: FakeAnalysisFlowRepository = FakeAnalysisFlowRepository(flowWith())) =
        ReviewReminderViewModel(repository, clock)

    private fun flowWith(value: ReminderDraft = draft) = PersistedFlow(
        analysis = DraftAnalysis.Reminder(analysisId = "an_1", expiresAt = "2026-10-13T00:00:00.000Z", draft = value),
    )

    private companion object {
        val callMom = ReminderCard(title = "Call mom", date = "2026-10-12", time = "18:00")
        val draft = ReminderDraft(candidates = listOf(callMom), timeZone = "Asia/Ho_Chi_Minh")
    }
}
