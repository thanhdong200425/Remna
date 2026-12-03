package com.dong.remna.feature.onboarding.ui.acquisition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.domain.onboarding.SendPendingAcquisitionNote
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Sends the "Other" text of the acquisition question after sign-in (vc11, 2026-12-03).
 *
 * The session gate calls [send] when the signed-in content opens. A rotation runs that call again,
 * so a send that is still running is not started twice: two sends would post the text twice.
 */
@HiltViewModel
class PendingAcquisitionNoteViewModel
@Inject
constructor(private val sendPendingNote: SendPendingAcquisitionNote) :
    ViewModel() {

    private var running: Job? = null

    fun send() {
        if (running?.isActive == true) return
        running = viewModelScope.launch { sendPendingNote() }
    }
}
