package com.dong.remna.core.common

/**
 * The return type of anything that can fail across a layer boundary.
 *
 * Repositories return this instead of throwing, so a caller cannot forget to handle failure the way
 * a missing `catch` lets an exception escape. It is the native equivalent of awaiting a promise
 * inside `try/catch` in the Expo app, except the compiler enforces the `catch`.
 */
sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>

    data class Failure(val error: DomainError) : AppResult<Nothing>
}

/** Transforms the success value, leaving a failure untouched. Typically DTO -> domain model. */
inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Failure -> this
}

/** Collapses both branches into one value — the usual way a ViewModel consumes a result. */
inline fun <T, R> AppResult<T>.fold(onSuccess: (T) -> R, onFailure: (DomainError) -> R): R = when (this) {
    is AppResult.Success -> onSuccess(data)
    is AppResult.Failure -> onFailure(error)
}

/**
 * Like [map], but for a transform that can itself fail.
 *
 * The case it exists for is a 2xx whose body is not what the caller needs — a response parsed fine,
 * so the network layer is content, but a field the caller depends on is missing.
 */
inline fun <T, R> AppResult<T>.flatMap(transform: (T) -> AppResult<R>): AppResult<R> = when (this) {
    is AppResult.Success -> transform(data)
    is AppResult.Failure -> this
}

/** The success value, or null. For the cases where a failure genuinely needs no distinction. */
fun <T> AppResult<T>.getOrNull(): T? = (this as? AppResult.Success)?.data
