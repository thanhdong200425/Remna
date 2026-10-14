package com.dong.remna.core.data.billing

import android.app.Activity
import java.lang.ref.WeakReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The Activity on screen, for the Google purchase sheet.
 *
 * `Billing` is a domain interface and knows no Android class, so the sheet gets its Activity from
 * here. `MainActivity` sets itself in `onResume` and clears itself in `onPause`.
 *
 * The reference is weak, so this singleton never keeps an Activity that Android destroyed.
 */
@Singleton
class CurrentActivity
@Inject
constructor() {
    @Volatile
    private var current: WeakReference<Activity>? = null

    /** Null when no Activity of the app is on screen. */
    fun get(): Activity? = current?.get()

    fun set(activity: Activity) {
        current = WeakReference(activity)
    }

    /** Clears only [activity], so a late call of an old Activity does not clear a new one. */
    fun clear(activity: Activity) {
        if (current?.get() === activity) current = null
    }
}
