package com.dong.remna.core.data.usage

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.RemnaDispatcher
import com.dong.remna.core.common.map
import com.dong.remna.core.data.network.ConnectivityChecker
import com.dong.remna.core.data.network.RemnaApi
import com.dong.remna.core.data.network.apiCall
import com.dong.remna.core.domain.usage.ScanUsage
import com.dong.remna.core.domain.usage.UsageRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The scan usage, cached in memory. See [UsageRepository] for the contract.
 *
 * A `MutableStateFlow` is the whole cache, like the library list: no Room, no disk.
 */
@Singleton
class DefaultUsageRepository
@Inject
constructor(
    private val api: RemnaApi,
    private val connectivity: ConnectivityChecker,
    @param:Dispatcher(RemnaDispatcher.IO) private val ioDispatcher: CoroutineDispatcher,
) : UsageRepository {

    private val cache = MutableStateFlow<ScanUsage?>(null)
    override val usage: StateFlow<ScanUsage?> = cache.asStateFlow()

    /**
     * The number of [clear] calls. Guarded by [sessionLock], together with every write to [cache].
     * It is the same rule as in `DefaultSavedItemsRepository`: an answer that arrives after the
     * session ended belongs to the user who left, so it is not published.
     */
    private var session = 0
    private val sessionLock = Any()

    /** The mapping runs inside `apiCall`, so a body the app cannot read is a failure. */
    override suspend fun refresh(): AppResult<ScanUsage> = withContext(ioDispatcher) {
        val startedIn = synchronized(sessionLock) { session }
        apiCall(connectivity) { api.usage().toDomain() }
            .map { loaded ->
                synchronized(sessionLock) { if (session == startedIn) cache.value = loaded }
                loaded
            }
    }

    override fun clear() {
        synchronized(sessionLock) {
            session++
            cache.value = null
        }
    }
}
