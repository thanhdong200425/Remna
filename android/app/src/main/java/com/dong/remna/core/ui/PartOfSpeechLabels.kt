package com.dong.remna.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.dong.remna.R

/**
 * The words a part of speech shows on screen, in the app language.
 *
 * The value stays English ("noun", "verb", "adjective", "adverb"): the server asks the AI for these
 * English words in every language, and the chips of the word review send them back. Only the label
 * is translated. Any other value, for example from an older item, shows as it is.
 *
 * A function rather than one label, so a caller that is not a composable (a list row subtitle) can
 * still use it.
 */
@Composable
fun partOfSpeechLabels(): (String) -> String {
    val labels = mapOf(
        "noun" to stringResource(R.string.part_of_speech_noun),
        "verb" to stringResource(R.string.part_of_speech_verb),
        "adjective" to stringResource(R.string.part_of_speech_adjective),
        "adverb" to stringResource(R.string.part_of_speech_adverb),
    )
    return { value -> labels[value.trim().lowercase()] ?: value }
}

/** The label of one part of speech. See [partOfSpeechLabels]. */
@Composable
fun partOfSpeechLabel(value: String): String = partOfSpeechLabels()(value)
