package com.dong.remna.core.domain.vocabulary

import com.dong.remna.core.common.AppResult

enum class WordExportSeparator { Tab, Comma, Custom }

data class WordExportFormat(val separator: WordExportSeparator = WordExportSeparator.Tab, val custom: String = "") {
    val value: String
        get() = when (separator) {
            WordExportSeparator.Tab -> "\t"
            WordExportSeparator.Comma -> ","
            WordExportSeparator.Custom -> custom
        }

    val valid: Boolean
        get() = separator != WordExportSeparator.Custom || isValidCustomWordSeparator(custom)
}

/** One Unicode character, including supplementary characters, with no control or line breaks. */
fun isValidCustomWordSeparator(value: String): Boolean {
    if (value.codePointCount(0, value.length) != 1) return false
    val point = value.codePointAt(0)
    return !Character.isISOControl(point) && point != 0x2028 && point != 0x2029 && point !in 0xD800..0xDFFF
}

interface WordExportPreferences {
    suspend fun read(): AppResult<WordExportFormat>
    suspend fun write(format: WordExportFormat): AppResult<Unit>
}
