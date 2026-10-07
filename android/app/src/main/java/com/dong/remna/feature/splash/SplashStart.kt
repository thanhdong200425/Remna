package com.dong.remna.feature.splash

import android.content.Intent

/**
 * Whether this start of the Activity plays the splash animation.
 *
 * Only a cold start from the launcher plays it. A share from the Share Sheet goes directly to the
 * preview screen, because the Share Sheet is the primary trigger and the animation would add about
 * 1.5 seconds to it (user decision, 2026-10-07). A recreation never plays it again.
 *
 * @param isColdStart true when the Activity is created with no saved state.
 * @param action the action of the intent that started the Activity.
 */
fun showsSplashOnStart(isColdStart: Boolean, action: String?): Boolean = isColdStart && action != Intent.ACTION_SEND
