package com.dong.remna.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * A destination that exists so the back stack is complete, and nothing more.
 *
 * Six of the seven screens in PLAN.md's inventory are declared in M0 but built later, and a
 * destination with no entry crashes `NavDisplay` at the moment it is pushed rather than at compile
 * time. This is scaffolding, not product: **nothing here is designed copy**, and every one of these
 * is replaced wholesale by the milestone named on it.
 */
@Composable
fun StubScreen(title: String, milestone: String, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        modifier = modifier
            .fillMaxSize()
            .background(RemnaColors.Background)
            .padding(24.dp),
    ) {
        Text(text = title, style = RemnaTextStyles.EmptyTitle, color = RemnaColors.Heading)
        Text(text = "Not built yet — $milestone.", style = RemnaTextStyles.Body, color = RemnaColors.Muted)
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun StubScreenPreview() {
    RemnaTheme {
        StubScreen(title = "Preview", milestone = "M1")
    }
}
