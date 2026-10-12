package com.dong.remna.core.domain.reminder

import kotlinx.serialization.Serializable

/**
 * The fields of a reminder, as the user edits them. A reminder needs a [title], a [date] and a
 * [time] to be saved. A draft can miss the date or the time, so the user adds them on the review
 * screen.
 *
 * [date] is `YYYY-MM-DD` and [time] is `HH:mm`, wall-clock values in the time zone of the draft.
 */
@Serializable
data class ReminderCard(
    val title: String? = null,
    val date: String? = null,
    val time: String? = null,
    val note: String? = null,
)

/** One editable field of a reminder, used as the key of a validation error map. */
enum class ReminderField {
    Title,
    Date,
    Time,
    Note,
}

/**
 * A reminder draft: 1 to 5 reminders, the main one first, and the time zone of the phone when the
 * screenshot was analyzed. It works like [com.dong.remna.core.domain.task.TaskDraft].
 */
@Serializable
data class ReminderDraft(val candidates: List<ReminderCard>, val timeZone: String, val selected: Int = 0) {
    init {
        require(candidates.isNotEmpty()) { "A reminder draft needs a reminder." }
    }

    /** The reminder on the review screen. An index outside the list gives the first reminder. */
    val card: ReminderCard get() = candidates.getOrElse(selected) { candidates.first() }

    /** The same draft with another reminder on the review screen. */
    fun select(index: Int): ReminderDraft = copy(selected = index.coerceIn(candidates.indices))

    /** The same draft with [card] in the place of the selected one. */
    fun withCard(card: ReminderCard): ReminderDraft {
        val index = selected.coerceIn(candidates.indices)
        return copy(candidates = candidates.toMutableList().also { it[index] = card }, selected = index)
    }
}
