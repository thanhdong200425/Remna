package com.dong.remna.feature.subscription.ui

import androidx.lifecycle.ViewModel
import com.dong.remna.core.domain.usage.ScanUsage
import com.dong.remna.core.domain.usage.UsageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/**
 * The numbers of the limit sheet.
 *
 * It makes no request. The analysis flow loads the usage again after each scan, also after one
 * the server blocked, so the value is new when the sheet opens. It is null only when that load
 * failed and no earlier load worked.
 */
@HiltViewModel
class ScanLimitViewModel
@Inject
constructor(repository: UsageRepository) : ViewModel() {
    val usage: StateFlow<ScanUsage?> = repository.usage
}
