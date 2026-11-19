package com.dong.remna

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.core.data.billing.CurrentActivity
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.language.AppLanguageRepository
import com.dong.remna.feature.intake.sharedScreenshot
import com.dong.remna.feature.splash.showsSplashOnStart
import com.dong.remna.feature.splash.ui.SplashScreen
import com.dong.remna.navigation.RemnaSessionGate
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * The app's only Activity, and the whole of Remna's Share Sheet handling.
 *
 * It is `singleTop` in the manifest: the Share Sheet is the primary trigger, so a share arriving
 * while Remna is already running has to come through [onNewIntent] rather than stacking a second
 * copy of the app on top of the first.
 *
 * An [AppCompatActivity], not a plain ComponentActivity: AppCompat applies the language chosen in
 * the app (AppCompatDelegate.setApplicationLocales) on Android 12 and older only for an
 * AppCompatActivity. A language change recreates this Activity. [pendingShares] and the
 * `savedInstanceState == null` checks below already handle a recreation.
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    /**
     * Shares waiting to be handled by the composition.
     *
     * A list rather than a single value, because two shares can arrive before the first is staged
     * and the second must not overwrite the first. The composition removes each one as it takes it,
     * which is also what stops a share being re-handled after a configuration change — the intent
     * itself is sticky and would otherwise be read again on every recreation.
     */
    private val pendingShares = MutableStateFlow<List<ScreenshotSource>>(emptyList())

    /** The Google purchase sheet opens over this Activity. See [onResume]. */
    @Inject
    lateinit var currentActivity: CurrentActivity

    @Inject
    lateinit var appLanguage: AppLanguageRepository

    @Inject
    lateinit var analytics: AnalyticsTracker

    override fun onCreate(savedInstanceState: Bundle?) {
        // The manifest starts the window with Theme.Remna.Starting, which is cobalt. That theme is
        // only for the time before the first frame, so the normal theme is set before anything
        // reads it.
        setTheme(R.style.Theme_Remna)
        super.onCreate(savedInstanceState)
        // After super.onCreate: on Android 12 and older AppCompat reads the saved language there.
        // Also after each language change, because that recreates this Activity.
        reportAppLanguage()
        // Resolved per source set, not at runtime: the debug twin asks for ACCESS_LOCAL_NETWORK so
        // the LAN development backend is reachable, the release twin does nothing. See
        // src/debug/java/com/dong/remna/LocalNetworkAccess.kt.
        requestLocalNetworkAccessIfNeeded()
        // Home paints its own background behind the status bar.
        enableEdgeToEdge()
        // Only on a cold start: on a recreation the same intent is still attached, and reading it
        // again would re-stage a screenshot the user already dealt with.
        if (savedInstanceState == null) accept(intent)
        val splashOnStart = showsSplashOnStart(isColdStart = savedInstanceState == null, action = intent?.action)

        setContent {
            val shares by pendingShares.collectAsStateWithLifecycle()
            // Saveable, so a rotation during the splash does not lose it and a rotation after it
            // does not bring it back.
            var showSplash by rememberSaveable { mutableStateOf(splashOnStart) }
            // An effect that runs in the same pass as the composition, not a coroutine. The Sign in
            // screen sets white status bar icons when it appears, in an effect of its own. Effects
            // run in the order of the composition, so this one is always first and cannot undo it.
            DisposableEffect(showSplash) {
                styleSystemBars(overSplash = showSplash)
                onDispose {}
            }
            RemnaTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    RemnaSessionGate(
                        splashShowing = showSplash,
                        sharedScreenshot = shares.firstOrNull(),
                        onSharedScreenshotHandled = ::consumeShare,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // On top of the app, so Home loads while the splash plays. The Sign in screen
                    // does not: see SessionGate. No enter
                    // transition: the splash must be there on the first frame.
                    AnimatedVisibility(
                        visible = showSplash,
                        enter = EnterTransition.None,
                        exit = fadeOut(tween(SPLASH_FADE_OUT_MILLIS)),
                    ) {
                        SplashScreen(onFinished = { showSplash = false })
                    }
                }
            }
        }
    }

    private fun reportAppLanguage() {
        val tag = appLanguage.current().tag
        try {
            analytics.setAppLanguage(tag)
        } catch (_: Exception) {
            // Analytics must never change the result of a product action. See track().
        }
    }

    /**
     * White status and navigation bar icons while the cobalt splash is behind them, and the
     * normal automatic ones after it.
     */
    private fun styleSystemBars(overSplash: Boolean) {
        if (overSplash) {
            val lightIcons = SystemBarStyle.dark(Color.TRANSPARENT)
            enableEdgeToEdge(statusBarStyle = lightIcons, navigationBarStyle = lightIcons)
        } else {
            enableEdgeToEdge()
        }
    }

    // Only while on screen: Google shows the purchase sheet over the Activity that the user sees.
    override fun onResume() {
        super.onResume()
        currentActivity.set(this)
    }

    override fun onPause() {
        currentActivity.clear(this)
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        accept(intent)
    }

    private fun accept(intent: Intent?) {
        val source = intent?.sharedScreenshot() ?: return
        pendingShares.update { it + source }
    }

    private fun consumeShare() = pendingShares.update { it.drop(1) }

    private companion object {
        const val SPLASH_FADE_OUT_MILLIS = 250
    }
}
