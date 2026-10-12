package com.dong.remna.core.domain.task

import kotlinx.serialization.Serializable

/**
 * The fields of a task, as the user edits them. A task needs a [title] to be saved, and a
 * [dueTime] needs a [dueDate].
 *
 * [dueDate] is `YYYY-MM-DD` and [dueTime] is `HH:mm`, wall-clock values in the time zone of the
 * draft. They are strings here for the same reason as in
 * [com.dong.remna.core.domain.calendar.CalendarDraft]: this is the wire and the stored shape.
 */
@Serializable
data class TaskCard(
    val title: String? = null,
    val dueDate: String? = null,
    val dueTime: String? = null,
    val note: String? = null,
)

/** One editable field of a task, used as the key of a validation error map. */
enum class TaskField {
    Title,
    DueDate,
    DueTime,
    Note,
}

/**
 * A task draft: 1 to 5 tasks, the main one first, and the time zone of the phone when the
 * screenshot was analyzed. It works like [com.dong.remna.core.domain.place.PlaceDraft]: [selected]
 * is the task the review screen shows, and an edit replaces that task only.
 */
@Serializable
data class TaskDraft(val candidates: List<TaskCard>, val timeZone: String, val selected: Int = 0) {
    init {
        require(candidates.isNotEmpty()) { "A task draft needs a task." }
    }

    /** The task on the review screen. An index outside the list gives the first task. */
    val card: TaskCard get() = candidates.getOrElse(selected) { candidates.first() }

    /** The same draft with another task on the review screen. */
    fun select(index: Int): TaskDraft = copy(selected = index.coerceIn(candidates.indices))

    /** The same draft with [card] in the place of the selected one. */
    fun withCard(card: TaskCard): TaskDraft {
        val index = selected.coerceIn(candidates.indices)
        return copy(candidates = candidates.toMutableList().also { it[index] = card }, selected = index)
    }
}
