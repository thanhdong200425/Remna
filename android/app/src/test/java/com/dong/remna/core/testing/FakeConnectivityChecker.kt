package com.dong.remna.core.testing

import com.dong.remna.core.data.network.ConnectivityChecker

/**
 * Knob for [com.dong.remna.core.data.network.apiCall]'s offline vs unreachable split. Defaults to
 * online so a dead-backend test does not accidentally look like airplane mode.
 *
 * Hand-written, like every fake in this suite: `android/CLAUDE.md` rules out a mocking framework.
 */
class FakeConnectivityChecker : ConnectivityChecker {
    var online: Boolean = true

    override fun hasValidatedInternet(): Boolean = online
}
