package com.dong.remna.core.ui

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * White status bar icons while [enabled] is true, for a screen with a dark colour behind the
 * status bar. The icons from before come back when it turns false or when the screen leaves.
 *
 * Does nothing where there is no activity, for example in a preview.
 */
@Composable
fun WhiteStatusBarIcons(enabled: Boolean = true) {
    val window = LocalActivity.current?.window
    val view = LocalView.current
    DisposableEffect(window, view, enabled) {
        if (window == null || !enabled) return@DisposableEffect onDispose {}
        val bars = WindowCompat.getInsetsController(window, view)
        val before = bars.isAppearanceLightStatusBars
        bars.isAppearanceLightStatusBars = false
        onDispose { bars.isAppearanceLightStatusBars = before }
    }
}

/**
 * Clear system bars with white icons, for a screen that is dark from the top edge to the bottom
 * edge. The normal bars come back when the screen leaves.
 *
 * [WhiteStatusBarIcons] changes only the status bar. A phone with three navigation buttons then
 * keeps a light strip behind the buttons, and that strip looks wrong on a dark screen. This is
 * the same style as the one `MainActivity` sets for the splash.
 *
 * Does nothing where there is no activity, for example in a preview.
 */
@Composable
fun DarkSystemBars() {
    val activity = LocalActivity.current as? ComponentActivity
    DisposableEffect(activity) {
        if (activity == null) return@DisposableEffect onDispose {}
        val whiteIcons = SystemBarStyle.dark(Color.TRANSPARENT)
        activity.enableEdgeToEdge(statusBarStyle = whiteIcons, navigationBarStyle = whiteIcons)
        onDispose { activity.enableEdgeToEdge() }
    }
}
