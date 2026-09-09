package com.dong.remna

import androidx.activity.ComponentActivity

/**
 * The release twin of the debug `requestLocalNetworkAccessIfNeeded`, and deliberately empty.
 *
 * Only a debug build talks to a LAN development backend, so only a debug build has any reason to
 * ask for `ACCESS_LOCAL_NETWORK`. Splitting the two by source set instead of branching on
 * `BuildConfig.DEBUG` is what makes it checkable rather than merely intended: the permission
 * request is not compiled into a release build at all, so no non-debug user can ever be shown the
 * "find and connect to nearby devices" dialog on first launch.
 */
internal fun ComponentActivity.requestLocalNetworkAccessIfNeeded() = Unit
