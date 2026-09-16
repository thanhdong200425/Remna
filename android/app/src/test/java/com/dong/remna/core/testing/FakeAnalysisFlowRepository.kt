package com.dong.remna.core.testing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.AnalyzeOutcome
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.calendar.ConfirmOutcome
import com.dong.remna.core.domain.calendar.PruneResult
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The flow, without a disk or a network under it.
 *
 * The state machine itself is covered by `DefaultAnalysisFlowRepositoryTest` against a real
 * DataStore; what this fake is for is the layer above — which screen a ViewModel goes to, and what
 * it puts on screen when a call fails.
 */
class FakeAnalysisFlowRepository(initial: PersistedFlow = PersistedFlow()) : AnalysisFlowRepository {

    override val flow = MutableStateFlow(initial)

    var setPendingScreenshotResult: AppResult<Unit> = AppResult.Success(Unit)
    var analyzeResult: AppResult<AnalyzeOutcome> = AppResult.Success(
        AnalyzeOutcome.ExistingItem(
            kind = com.dong.remna.core.domain.analysis.AnalysisKind.Calendar,
            itemId = "cal_1",
        ),
    )
    var rejectResult: AppResult<Unit> = AppResult.Success(Unit)
    var confirmCalendarResult: AppResult<ConfirmOutcome> = AppResult.Success(ConfirmOutcome.Saved("item-1"))
    var pruneResult: AppResult<PruneResult> = AppResult.Success(PruneResult.Nothing)

    val staged = mutableListOf<ScreenshotSource>()
    var analyzeCalls = 0
    var rejectCalls = 0
    var pruneCalls = 0

    /** Every confirm, as the screen asked for it: the calendar chosen and the draft as edited. */
    val confirmedCalendars = mutableListOf<Pair<String, CalendarDraft>>()

    /** Every draft the screen persisted, newest last. */
    val persistedDrafts = mutableListOf<CalendarDraft>()

    override suspend fun setPendingScreenshot(source: ScreenshotSource): AppResult<Unit> {
        staged += source
        return setPendingScreenshotResult
    }

    override suspend fun analyze(): AppResult<AnalyzeOutcome> {
        analyzeCalls++
        return analyzeResult
    }

    override suspend fun reject(): AppResult<Unit> {
        rejectCalls++
        return rejectResult
    }

    override suspend fun updateCalendarDraft(draft: CalendarDraft): AppResult<Unit> {
        persistedDrafts += draft
        return AppResult.Success(Unit)
    }

    override suspend fun confirmCalendar(calendarId: String, draft: CalendarDraft): AppResult<ConfirmOutcome> {
        confirmedCalendars += calendarId to draft
        return confirmCalendarResult
    }

    override suspend fun pruneExpiredFlow(): AppResult<PruneResult> {
        pruneCalls++
        return pruneResult
    }
}
