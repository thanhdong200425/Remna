package com.dong.remna.core.datastore

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import kotlinx.coroutines.CancellationException

internal suspend inline fun <T> dataStoreResultOf(crossinline operation: suspend () -> T): AppResult<T> = try {
    AppResult.Success(operation())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    AppResult.Failure(DomainError.Unknown(error))
}
