package com.dong.remna.core.domain.auth

/** A failed read is not a signed-out session. Keep stored data and allow another read. */
enum class SessionRestoration {
    Loading,
    Ready,
    Failed,
}
