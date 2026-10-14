@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.ui

import com.dong.remna.core.common.CalendarLabels
import kotlinx.datetime.TimeZone
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * When the next scan week starts, in the zone of the phone: "Monday, 07:00".
 *
 * The server counts a week from Monday 00:00 UTC. The user reads the moment in local time, so in
 * Vietnam it is Monday 07:00, and in Los Angeles it is Sunday afternoon.
 *
 * It is in `core/ui` because the Profile tab and the limit sheet both show it, and no feature
 * imports another feature.
 */
fun scanResetLabel(resetsAt: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): String =
    CalendarLabels.weekdayAndTime(resetsAt, zone)
