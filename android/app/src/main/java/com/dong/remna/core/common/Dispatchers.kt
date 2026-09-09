package com.dong.remna.core.common

import javax.inject.Qualifier

/**
 * Marks which dispatcher an injection site wants.
 *
 * Nothing in this app may reference [kotlinx.coroutines.Dispatchers] directly. Whichever component
 * actually does the work takes its dispatcher through the constructor, so tests can substitute a
 * `TestDispatcher` and become deterministic.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class Dispatcher(val dispatcher: RemnaDispatcher)

enum class RemnaDispatcher {
    /** Network and disk work. */
    IO,

    /** CPU-bound work: sorting, grouping, sentence segmentation. */
    Default,
}
