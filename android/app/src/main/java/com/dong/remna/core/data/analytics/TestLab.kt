package com.dong.remna.core.data.analytics

import android.content.Context
import android.provider.Settings

/** The system setting that Firebase Test Lab sets to "true" on its devices. */
private const val TEST_LAB_SETTING = "firebase.test.lab"

/** True when [value] is what Test Lab writes into [TEST_LAB_SETTING]. */
internal fun isTestLabValue(value: String?): Boolean = value == "true"

/**
 * Whether the app runs on a Firebase Test Lab device.
 *
 * The Play pre-launch report runs every new upload on Test Lab. Its robots open the app, so
 * Analytics would count them as new users that stop at Sign in.
 */
fun isFirebaseTestLab(context: Context): Boolean =
    isTestLabValue(Settings.System.getString(context.contentResolver, TEST_LAB_SETTING))

/** Analytics collects only when the build allows it and the device is not a Test Lab robot. */
internal fun analyticsCollectionAllowed(buildAllows: Boolean, testLab: Boolean): Boolean = buildAllows && !testLab
