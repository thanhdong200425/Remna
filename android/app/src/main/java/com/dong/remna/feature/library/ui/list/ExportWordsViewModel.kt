package com.dong.remna.feature.library.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.vocabulary.WordExportFormat
import com.dong.remna.core.domain.vocabulary.WordExportPreferences
import com.dong.remna.core.domain.vocabulary.isValidCustomWordSeparator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ExportWordsViewModel @Inject constructor(private val preferences: WordExportPreferences) : ViewModel() {
    private val _format = MutableStateFlow<WordExportFormat?>(null)
    val format = _format.asStateFlow()
    private val _settingsFailed = MutableStateFlow(false)
    val settingsFailed = _settingsFailed.asStateFlow()

    init {
        viewModelScope.launch {
            when (val result = preferences.read()) {
                is AppResult.Success -> _format.value = result.data

                is AppResult.Failure -> {
                    _settingsFailed.value = true
                    _format.value = WordExportFormat()
                }
            }
        }
    }

    fun saveFormat(format: WordExportFormat) {
        if (!format.valid) return
        // Invalid input stays in the open sheet only. Never persist an invalid custom value.
        val validFormat = format.copy(custom = format.custom.takeIf(::isValidCustomWordSeparator).orEmpty())
        _format.value = validFormat
        // DataStore serializes edits in call order; this owner outlives the sheet closing.
        viewModelScope.launch {
            _settingsFailed.value = preferences.write(validFormat) is AppResult.Failure
        }
    }
}
