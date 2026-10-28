package com.dong.remna.feature.subscription.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaIcon
import com.dong.remna.core.designsystem.components.RemnaIconName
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
import com.dong.remna.core.ui.DarkSystemBars
import com.dong.remna.core.ui.PeekMascot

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
 * The paywall of Remnas Pro, on a cobalt page like the onboarding intro. The user chose this
 * layout ("C2") on 2026-10-28 from rendered options.
 *
 * - The top part scrolls: "Remnas Pro", the title, three benefits and a notice. They sit in the
 *   middle of the free space, so a tall phone shows no large empty block.
 * - Peek peeks over the top edge of the ink panel at the bottom.
 * - The panel does not scroll. It holds the two plan cards, the purchase button, the price line
 *   and Restore purchase.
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
    val cobalt = colorResource(R.color.brand_cobalt)
    val ink = colorResource(R.color.brand_ink)
    val lime = colorResource(R.color.brand_lime)

    DarkSystemBars()

    Column(modifier = modifier.fillMaxSize().background(cobalt)) {
        CloseRow(onClose = onClose)

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // SpaceBetween with an empty first child: the text block gets the same space above and
            // below it, and Peek stays at the bottom, on the edge of the panel.
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = RemnaSpacing.Large),
            ) {
                Spacer(Modifier)
                Column(
                    verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Large),
                    modifier = Modifier.padding(vertical = RemnaSpacing.Medium),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Small)) {
                        Text(
                            text = stringResource(R.string.profile_pro_title),
                            style = RemnaTextStyles.SectionHeading,
                            color = lime,
                        )
                        Text(
                            text = stringResource(R.string.paywall_title),
                            style = PaywallTitleStyle,
                            color = Color.White,
                            modifier = Modifier.fillMaxWidth(0.85f).semantics { heading() },
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Medium)) {
                        BenefitLine(stringResource(R.string.paywall_benefit_1))
                        BenefitLine(stringResource(R.string.paywall_benefit_2))
                        BenefitLine(stringResource(R.string.paywall_benefit_3))
                    }
                    PaywallNotice(uiState)
                }
                PeekMascot(
                    eyeOpen = { 1f },
                    modifier = Modifier.align(Alignment.End).width(PeekWidth),
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Large),
            modifier = Modifier
                .fillMaxWidth()
                .background(ink, PanelShape)
                .navigationBarsPadding()
                .padding(start = RemnaSpacing.Medium, end = RemnaSpacing.Medium, top = RemnaSpacing.XLarge),
        ) {
            if (uiState.offers.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(RemnaSpacing.Medium),
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
                ) {
                    uiState.offers.forEach { planOffer ->
                        PlanCard(
                            offer = planOffer,
                            selected = planOffer.id == uiState.selected,
                            enabled = !uiState.buying,
                            onClick = { onSelect(planOffer.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Small),
                modifier = Modifier.fillMaxWidth(),
            ) {
                RemnaButton(
                    label = buyLabel(offer),
                    onClick = onBuy,
                    variant = RemnaButtonVariant.Brand,
                    enabled = offer != null && !uiState.restoring,
                    loading = uiState.buying,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (offer != null) {
                    Text(
                        text = priceLine(offer),
                        style = RemnaTextStyles.RowSubtitle,
                        color = OnDarkMuted,
                        textAlign = TextAlign.Center,
                    )
                }
                RemnaTextButton(
                    label = stringResource(R.string.paywall_restore),
                    onClick = onRestore,
                    tone = RemnaTextButtonTone.OnDark,
                    enabled = !uiState.buying && !uiState.restoring,
                )
            }
        }
    }
}

/**
 * Only the close button, on the right. Not `RemnaScreenHeader`: its white chip with a shadow is
 * made for the light page.
 */
@Composable
private fun CloseRow(onClose: () -> Unit) {
    val label = stringResource(R.string.header_close)
    Box(
        contentAlignment = Alignment.CenterEnd,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(52.dp)
            .padding(horizontal = RemnaSpacing.Medium),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.16f))
                .clickable(role = Role.Button, onClick = onClose)
                .semantics { contentDescription = label },
        ) {
            RemnaIcon(name = RemnaIconName.Close, size = 22.dp, tint = Color.White)
        }
    }
}

@Composable
private fun BenefitLine(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RemnaSpacing.Medium),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(BenefitIconSize).clip(CircleShape).background(colorResource(R.color.brand_lime)),
        ) {
            RemnaIcon(name = RemnaIconName.Check, size = 16.dp, tint = colorResource(R.color.brand_ink))
        }
        Text(text = text, style = RemnaTextStyles.ItemBody, color = Color.White, modifier = Modifier.weight(1f))
    }
}

/**
 * An error, a pending payment, or nothing to restore. It sits in a light box: the red [RemnaColors.Error]
 * cannot be read on cobalt.
 */
@Composable
private fun PaywallNotice(uiState: PaywallUiState) {
    val notice = when {
        uiState.error != null -> paywallErrorMessage(uiState.error)
        uiState.nothingToRestore -> stringResource(R.string.paywall_restore_none)
        else -> null
    } ?: return
    // A pending payment is not a failure, so it is not red.
    val isFailure = uiState.error != null && uiState.error != DomainError.PurchasePending
    Text(
        text = notice,
        style = RemnaTextStyles.Body,
        color = if (isFailure) RemnaColors.Error else RemnaColors.Body,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RemnaRadii.FieldShape)
            .background(if (isFailure) RemnaColors.ErrorSoft else RemnaColors.Card)
            .padding(horizontal = RemnaSpacing.Medium, vertical = 12.dp),
    )
}

/**
 * One selectable card per plan. The selected card is white with a lime edge. The other is a light
 * outline on the ink panel. The badge remains inside the card's TalkBack node.
 */
@Composable
private fun PlanCard(
    offer: PlanOffer,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = colorResource(R.color.brand_ink)
    val lime = colorResource(R.color.brand_lime)
    val textColor = if (selected) ink else Color.White
    val noteColor = if (selected) RemnaColors.Muted else OnDarkMuted

    Box(
        modifier = modifier
            .fillMaxHeight()
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.06f), RemnaRadii.CardShape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
    ) {
        // A child, not a modifier of the card: `border` draws over the content, so it would cross
        // the badge.
        Box(
            Modifier.matchParentSize().border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) lime else Color.White.copy(alpha = 0.28f),
                shape = RemnaRadii.CardShape,
            ),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 12.dp, top = 20.dp, bottom = RemnaSpacing.Medium),
        ) {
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
                    color = textColor,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (selected) ink else Color.Transparent)
                        .border(1.5.dp, if (selected) ink else Color.White.copy(alpha = 0.6f), CircleShape),
                ) {
                    if (selected) {
                        RemnaIcon(name = RemnaIconName.Check, size = 16.dp, tint = Color.White)
                    }
                }
            }
            Text(text = offer.price, style = RemnaTextStyles.EmptyTitle, color = textColor)
            val note = offer.pricePerMonth?.let { stringResource(R.string.paywall_price_per_month, it) }
                ?: if (offer.id == PlanId.Monthly) stringResource(R.string.paywall_monthly_card_note) else null
            if (note != null) {
                Text(text = note, style = RemnaTextStyles.RowSubtitle, color = noteColor)
            }
        }
        if (offer.id == PlanId.Yearly) {
            Text(
                text = stringResource(R.string.paywall_yearly_badge),
                style = RemnaTextStyles.BadgeLabel,
                color = ink,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = -12.dp)
                    .clip(RemnaRadii.Pill)
                    .background(lime)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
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

/** The lime circle behind each benefit check. */
private val BenefitIconSize = 24.dp

/** Peek above the panel. About 96dp tall, so a small phone still has room for the text. */
private val PeekWidth = 84.dp

/** Only the top corners are round. The bottom of the panel is the bottom of the screen. */
private val PanelShape = RoundedCornerShape(topStart = RemnaRadii.Hero, topEnd = RemnaRadii.Hero)

/** A note on cobalt or on the ink panel: white, a little see-through, as in the approved drawing. */
private val OnDarkMuted = Color.White.copy(alpha = 0.75f)

/** Larger than the light screens' titles: on cobalt the title is the only large element. */
private val PaywallTitleStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 32.sp,
    lineHeight = 35.sp,
    letterSpacing = (-0.5).sp,
)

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
