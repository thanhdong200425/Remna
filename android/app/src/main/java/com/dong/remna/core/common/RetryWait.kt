package com.dong.remna.core.common

/**
 * How long a `RATE_LIMITED` message should tell the user to wait.
 *
 * The approved sentence with no `Retry-After` header is "1 minute". A header below 60 seconds is
 * spoken in seconds. Anything longer is rounded up to whole minutes, so 60 is still "1 minute"
 * and 61 is "2 minutes".
 */
sealed interface RetryWait {
    data class Seconds(val seconds: Int) : RetryWait

    data class Minutes(val minutes: Int) : RetryWait
}

fun retryWait(retryAfterSeconds: Long?): RetryWait {
    val seconds = retryAfterSeconds ?: return RetryWait.Minutes(1)
    if (seconds <= 0) return RetryWait.Minutes(1)
    if (seconds < 60) return RetryWait.Seconds(seconds.toInt())
    val minutes = ((seconds + 59) / 60).toInt()
    return RetryWait.Minutes(minutes)
}
