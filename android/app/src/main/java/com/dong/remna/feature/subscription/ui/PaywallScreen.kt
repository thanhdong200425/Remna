package com.dong.remna.feature.subscription.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaHeaderLeading
import com.dong.remna.core.designsystem.components.RemnaIcon
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaScreenHeader
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.designsystem.components.RemnaTextButtonTone
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaSpacing
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.billing.BillingErrorCodes
import com.dong.remna.core.domain.billing.PlanId
import com.dong.remna.core.domain.billing.PlanOffer

/**
 * @param onClose the close button of the header.
 * @param onPurchased the account is on Remnas Pro now. The host closes the paywall.
 */
@Composable
fun PaywallRoute(
    onClose: () -> Unit,
    onPurchased: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PaywallViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                PaywallEvent.Purchased -> onPurchased()
            }
        }
    }

    PaywallScreen(
        uiState = uiState,
        onClose = onClose,
        onSelect = viewModel::select,
        onBuy = viewModel::buy,
        onRestore = viewModel::restore,
        modifier = modifier,
    )
}

/**
 * The paywall of Remnas Pro: the title, three benefit lines, the two plans, and at the bottom the
 * button, the price line and Restore purchase.
 *
 * It opens from the Pro banner and the Subscription row of the Profile tab, and from the limit
 * sheet. It never opens by itself.
 *
 * Every price on the screen is text from the offers. The button and the line under it follow the
 * selected plan: a plan with free days says "Try 7 days free", a plan with none says "Subscribe".
 */
@Composable
internal fun PaywallScreen(
    uiState: PaywallUiState,
    modifier: Modifier = Modifier,
    onClose: () -> Unit = {},
    onSelect: (PlanId) -> Unit = {},
    onBuy: () -> Unit = {},
    onRestore: () -> Unit = {},
) {
    val offer = uiState.selectedOffer

    Column(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        RemnaScreenHeader(leading = RemnaHeaderLeading.Close, onLeadingClick = onClose)

        Column(
            verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Medium),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RemnaSpacing.Medium),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Small)) {
                Text(
                    text = stringResource(R.string.profile_pro_title),
                    style = RemnaTextStyles.SectionHeading,
                    color = RemnaColors.PrimaryInk,
                )
                Text(
                    text = stringResource(R.string.paywall_title),
                    style = RemnaTextStyles.HeroTitle,
                    color = RemnaColors.Heading,
                    modifier = Modifier.semantics { heading() },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Small)) {
                BenefitLine(stringResource(R.string.paywall_benefit_1))
                BenefitLine(stringResource(R.string.paywall_benefit_2))
                BenefitLine(stringResource(R.string.paywall_benefit_3))
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Small),
                modifier = Modifier.selectableGroup(),
            ) {
                uiState.offers.forEach { planOffer ->
                    PlanRow(
                        offer = planOffer,
                        selected = planOffer.id == uiState.selected,
                        enabled = !uiState.buying,
                        onClick = { onSelect(planOffer.id) },
                    )
                }
            }

            val notice = when {
                uiState.error != null -> paywallErrorMessage(uiState.error)
                uiState.nothingToRestore -> stringResource(R.string.paywall_restore_none)
                else -> null
            }
            if (notice != null) {
                // A pending payment is not a failure, so it is not red.
                val isFailure = uiState.error != null && uiState.error != DomainError.PurchasePending
                Text(
                    text = notice,
                    style = RemnaTextStyles.Body,
                    color = if (isFailure) RemnaColors.Error else RemnaColors.Body,
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Small),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(RemnaSpacing.Medium),
        ) {
            RemnaButton(
                label = buyLabel(offer),
                onClick = onBuy,
                enabled = offer != null && !uiState.restoring,
                loading = uiState.buying,
                modifier = Modifier.fillMaxWidth(),
            )
            if (offer != null) {
                Text(
                    text = priceLine(offer),
                    style = RemnaTextStyles.RowSubtitle,
                    color = RemnaColors.Muted,
                    textAlign = TextAlign.Center,
                )
            }
            RemnaTextButton(
                label = stringResource(R.string.paywall_restore),
                onClick = onRestore,
                tone = RemnaTextButtonTone.Muted,
                enabled = !uiState.buying && !uiState.restoring,
            )
        }
    }
}

@Composable
private fun BenefitLine(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RemnaSpacing.Small),
    ) {
        RemnaIcon(name = RemnaIconName.Check, size = BenefitIconSize, tint = RemnaColors.Primary)
        Text(text = text, style = RemnaTextStyles.ItemBody, color = RemnaColors.Body, modifier = Modifier.weight(1f))
    }
}

/**
 * One plan. The selected one has the ring of a focused field: 2dp in the primary colour.
 *
 * The row is one radio button for TalkBack. It reads the name, the note and the price together.
 */
@Composable
private fun PlanRow(offer: PlanOffer, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RemnaSpacing.Small),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RemnaRadii.FieldShape)
            .background(RemnaColors.Card)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) RemnaColors.Primary else RemnaColors.Outline,
                shape = RemnaRadii.FieldShape,
            )
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(RemnaSpacing.Medium),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RemnaSpacing.Small),
            ) {
                Text(
                    text = stringResource(
                        when (offer.id) {
                            PlanId.Yearly -> R.string.paywall_plan_yearly
                            PlanId.Monthly -> R.string.paywall_plan_monthly
                        },
                    ),
                    style = RemnaTextStyles.RowTitle,
                    color = RemnaColors.Heading,
                )
                if (offer.id == PlanId.Yearly) {
                    Text(
                        text = stringResource(R.string.paywall_yearly_badge),
                        style = RemnaTextStyles.BadgeLabel,
                        color = RemnaColors.Success,
                        modifier = Modifier
                            .clip(RemnaRadii.Pill)
                            .background(RemnaColors.SuccessSoft)
                            .padding(horizontal = RemnaSpacing.Small),
                    )
                }
            }
            offer.pricePerMonth?.let { perMonth ->
                Text(
                    text = stringResource(R.string.paywall_price_per_month, perMonth),
                    style = RemnaTextStyles.RowSubtitle,
                    color = RemnaColors.Muted,
                )
            }
        }
        Text(text = offer.price, style = RemnaTextStyles.RowTitle, color = RemnaColors.Heading)
    }
}

/** "Try 7 days free" for a plan with free days, "Subscribe" for a plan with none. */
@Composable
private fun buyLabel(offer: PlanOffer?): String {
    val trialDays = offer?.trialDays
    return if (trialDays != null) {
        pluralStringResource(R.plurals.paywall_try_free, trialDays, trialDays)
    } else {
        stringResource(R.string.paywall_subscribe)
    }
}

/** What the user pays, under the button: "7 days free, then $29.99 per year". */
@Composable
private fun priceLine(offer: PlanOffer): String {
    val trialDays = offer.trialDays
    return when (offer.id) {
        PlanId.Monthly -> stringResource(R.string.paywall_price_per_month, offer.price)

        PlanId.Yearly -> if (trialDays != null) {
            pluralStringResource(R.plurals.paywall_yearly_note, trialDays, trialDays, offer.price)
        } else {
            stringResource(R.string.paywall_price_per_year, offer.price)
        }
    }
}

/**
 * Not `domainErrorMessage`: its network sentences end with "tap Retry", and this screen has no
 * Retry button.
 */
@Composable
private fun paywallErrorMessage(error: DomainError): String = when {
    error == DomainError.BillingUnavailable -> stringResource(R.string.paywall_unavailable)

    error == DomainError.PurchasePending -> stringResource(R.string.paywall_pending)

    error is DomainError.Api && error.code == BillingErrorCodes.PURCHASE_OF_ANOTHER_ACCOUNT ->
        stringResource(R.string.paywall_other_account)

    else -> stringResource(R.string.paywall_failed)
}

/** The size of the icon in a detail row. */
private val BenefitIconSize = 20.dp

private val PreviewOffers = listOf(
    PlanOffer(id = PlanId.Yearly, price = "$29.99", pricePerMonth = "$2.50", trialDays = 7),
    PlanOffer(id = PlanId.Monthly, price = "$4.99", pricePerMonth = null, trialDays = null),
)

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun PaywallScreenYearlyPreview() {
    RemnaTheme { PaywallScreen(uiState = PaywallUiState(offers = PreviewOffers)) }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun PaywallScreenMonthlyPreview() {
    RemnaTheme {
        PaywallScreen(
            uiState = PaywallUiState(offers = PreviewOffers, selected = PlanId.Monthly, nothingToRestore = true),
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun PaywallScreenUnavailablePreview() {
    RemnaTheme { PaywallScreen(uiState = PaywallUiState(error = DomainError.BillingUnavailable)) }
}
