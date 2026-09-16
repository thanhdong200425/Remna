package com.dong.remna.feature.draft.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.calendar.PruneResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Clears out an expired flow once, at app start.
 *
 * The backend deletes unconfirmed drafts after 24 hours, so a flow older than that can no longer be
 * reserved or finalized — resuming it would only fail. Running the prune before anything is on
 * screen means the user meets an empty Home rather than a **Resume draft** button that breaks when
 * they press it.
 *
 * It says nothing in the ordinary case, which is the behaviour the user asked for on 2026-09-14:
 * nothing of theirs existed, so there is nothing to explain. A draft that had already produced a
 * calendar event is different, and the server decides what happened to it (2026-09-15):
 *
 * - The server says the draft is gone → the event is deleted, and the user is told.
 * - The server already saved the item → the event stays, and the user is told the save finished.
 * - No answer (offline) → nothing changes and nothing is said. The next start asks again.
 *
 * Activity-scoped and hosted by `RemnaNavDisplay`, like `IntakeViewModel`, because it belongs to the
 * app rather than to any one screen.
 */
@HiltViewModel
class FlowMaintenanceViewModel
@Inject
constructor(repository: AnalysisFlowRepository) : ViewModel() {

    private val _messages = Channel<FlowMaintenanceMessage>(capacity = Channel.BUFFERED)
    val messages: Flow<FlowMaintenanceMessage> = _messages.receiveAsFlow()

    init {
        viewModelScope.launch {
            val message = when ((repository.pruneExpiredFlow() as? AppResult.Success)?.data) {
                PruneResult.DeletedOrphanedEvent -> FlowMaintenanceMessage.OrphanedEventRemoved

                PruneResult.OrphanedEventLeft -> FlowMaintenanceMessage.OrphanedEventLeft

                PruneResult.FinishedSaving -> FlowMaintenanceMessage.PendingEventSaved

                // A failure is silent too: the flow is kept, and the next start tries again.
                PruneResult.Nothing, PruneResult.DroppedDraft, null -> null
            }
            message?.let { _messages.send(it) }
        }
    }
}

/** The three things the prune ever has to say. */
enum class FlowMaintenanceMessage {
    /** An expired draft had an event, and the server said the draft is gone, so the event was deleted. */
    OrphanedEventRemoved,

    /** The same, but the delete failed, so the event is still there and only the user can remove it. */
    OrphanedEventLeft,

    /** A pending event turned out to be saved on the server. The event stays. */
    PendingEventSaved,
}
