package com.dong.remna.feature.subscription.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.analytics.track
import com.dong.remna.core.domain.billing.Billing
import com.dong.remna.core.domain.billing.PlanId
import com.dong.remna.core.domain.billing.PlanOffer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * @param offers the plans to show, the yearly one first. Empty until the store answered, and
 *   after it answered with a failure.
 * @param buying the purchase runs. The button shows a spinner and takes no tap.
 * @param error the last failure: of the offers, of the purchase, or of Restore purchase. Also
 *   [DomainError.PurchasePending], which is not a failure of the app but has a text of its own.
 * @param restoring Restore purchase runs.
 * @param nothingToRestore Restore purchase found the free plan.
 */
data class PaywallUiState(
    val offers: List<PlanOffer> = emptyList(),
    val selected: PlanId = PlanId.Yearly,
    val buying: Boolean = false,
    val error: DomainError? = null,
    val restoring: Boolean = false,
    val nothingToRestore: Boolean = false,
) {
    /** Null while the offers are not loaded. The button is off then. */
    val selectedOffer: PlanOffer? get() = offers.firstOrNull { it.id == selected }
}

sealed interface PaywallEvent {
    /** The account is on Remnas Pro now. The host closes the paywall. */
    data object Purchased : PaywallEvent
}

/**
 * The paywall: the plans of [Billing], one selected, and the purchase.
 *
 * The prices come only from [Billing.offers]. This class and its screen hold no price.
 */
@HiltViewModel
class PaywallViewModel
@Inject
constructor(
    private val billing: Billing,
    private val analytics: AnalyticsTracker = AnalyticsTracker.None,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PaywallUiState())
    val uiState: StateFlow<PaywallUiState> = _uiState.asStateFlow()

    private val _events = Channel<PaywallEvent>(capacity = Channel.BUFFERED)
    val events: Flow<PaywallEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            when (val result = billing.offers()) {
                is AppResult.Success -> _uiState.update { state ->
                    // Yearly first, as on the screen.
                    val offers = result.data.sortedByDescending { it.id == PlanId.Yearly }
                    // Yearly stays selected when the store sells it. With no yearly plan the
                    // first plan is selected, so the button always has a plan to buy.
                    val selected = offers.firstOrNull { it.id == state.selected } ?: offers.firstOrNull()
                    state.copy(offers = offers, selected = selected?.id ?: state.selected)
                }

                is AppResult.Failure -> _uiState.update { it.copy(error = result.error) }
            }
        }
    }

    fun select(plan: PlanId) {
        if (_uiState.value.buying) return
        if (_uiState.value.selected != plan) analytics.track(AnalyticsEvent.planSelected(plan))
        _uiState.update { it.copy(selected = plan) }
    }

    fun buy() {
        val state = _uiState.value
        val offer = state.selectedOffer
        if (offer == null || state.buying || state.restoring) return
        _uiState.update { it.copy(buying = true, error = null, nothingToRestore = false) }
        analytics.track(AnalyticsEvent.purchase(AnalyticsEvent.PurchaseStage.Started, offer.id))
        viewModelScope.launch {
            when (val result = billing.buy(offer.id)) {
                is AppResult.Success -> {
                    analytics.track(AnalyticsEvent.purchase(AnalyticsEvent.PurchaseStage.Completed, offer.id))
                    _uiState.update { it.copy(buying = false) }
                    _events.send(PaywallEvent.Purchased)
                }

                // The user closed the Google sheet on purpose. That is not an error.
                is AppResult.Failure -> {
                    val stage = when (result.error) {
                        DomainError.PurchaseCancelled -> AnalyticsEvent.PurchaseStage.Cancelled
                        DomainError.PurchasePending -> AnalyticsEvent.PurchaseStage.Pending
                        else -> AnalyticsEvent.PurchaseStage.Failed
                    }
                    analytics.track(AnalyticsEvent.purchase(stage, offer.id))
                    _uiState.update {
                        it.copy(
                            buying = false,
                            error = result.error.takeUnless { error ->
                                error ==
                                    DomainError.PurchaseCancelled
                            },
                        )
                    }
                }
            }
        }
    }

    /** Sends the purchases of this Google account to the server again. A Pro plan closes the paywall. */
    fun restore() {
        val state = _uiState.value
        if (state.buying || state.restoring) return
        _uiState.update { it.copy(restoring = true, error = null, nothingToRestore = false) }
        analytics.track(AnalyticsEvent.restore(AnalyticsEvent.RestoreStage.Started))
        viewModelScope.launch {
            when (val result = billing.restore()) {
                is AppResult.Success -> {
                    val isPro = result.data
                    analytics.track(AnalyticsEvent.restore(AnalyticsEvent.RestoreStage.Completed, isPro))
                    _uiState.update { it.copy(restoring = false, nothingToRestore = !isPro) }
                    if (isPro) _events.send(PaywallEvent.Purchased)
                }

                is AppResult.Failure -> {
                    analytics.track(AnalyticsEvent.restore(AnalyticsEvent.RestoreStage.Failed))
                    _uiState.update { it.copy(restoring = false, error = result.error) }
                }
            }
        }
    }
}
