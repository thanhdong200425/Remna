package com.dong.remna.core.testing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.onboarding.AcquisitionNoteStore
import kotlinx.coroutines.flow.MutableStateFlow

/** The "Other" text in memory. `AcquisitionNoteDataStoreTest` covers the real file. */
class FakeAcquisitionNoteStore(initial: String? = null) : AcquisitionNoteStore {
    override val pendingNote = MutableStateFlow(initial)

    val saved = mutableListOf<String>()
    var clears = 0

    override suspend fun save(note: String): AppResult<Unit> {
        saved += note
        pendingNote.value = note
        return AppResult.Success(Unit)
    }

    override suspend fun clear(): AppResult<Unit> {
        clears++
        pendingNote.value = null
        return AppResult.Success(Unit)
    }
}
