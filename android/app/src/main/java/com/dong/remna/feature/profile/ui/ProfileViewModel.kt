package com.dong.remna.feature.profile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.domain.auth.AuthRepository
import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.core.domain.language.AppLanguageRepository
import com.dong.remna.core.domain.usage.ScanUsage
import com.dong.remna.core.domain.usage.UsageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * @param displayName the name from User settings, or null when the user set none.
 * @param usage null until the first load: the usage card and the Pro banner show nothing yet.
 */
data class ProfileUiState(val email: String = "", val displayName: String? = null, val usage: ScanUsage? = null) {
    /** The letter in the circle: the first sign of the name, or of the email with no name. */
    val initial: String
        get() {
            val text = displayName?.takeIf { it.isNotBlank() } ?: email
            if (text.isEmpty()) return ""
            // A code point and not a `Char`, so a name that starts with an emoji is not cut in half.
            return String(Character.toChars(text.codePointAt(0))).uppercase()
        }
}

/**
 * The Profile tab: the account, the scan usage, the app language, and the rows that open other
 * screens.
 *
 * The language is not in [ProfileUiState]. The screen reads it from the configuration, because a
 * change recreates the Activity and this ViewModel lives on with an old value.
 *
 * Sign out and Delete account are on the User settings screen since 2026-10-14. See
 * [UserSettingsViewModel].
 */
@HiltViewModel
class ProfileViewModel
@Inject
constructor(
    auth: AuthRepository,
    private val usage: UsageRepository,
    private val languages: AppLanguageRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ProfileUiState(
            email = auth.user.value?.email.orEmpty(),
            displayName = auth.user.value?.displayName,
            usage = usage.usage.value,
        ),
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        // A null value is skipped in both flows. The user and the usage become null when the
        // session ends, and this screen is still showing for a moment then. It keeps its last
        // content until the Sign in screen replaces it.
        viewModelScope.launch {
            // The name changes on the User settings screen, while this screen is under it.
            auth.user.filterNotNull().collect { user ->
                _uiState.update { it.copy(email = user.email, displayName = user.displayName) }
            }
        }
        viewModelScope.launch {
            usage.usage.filterNotNull().collect { loaded -> _uiState.update { it.copy(usage = loaded) } }
        }
    }

    /**
     * `GET /me/usage`. The screen calls this each time it comes into view. A failure shows
     * nothing: the last value stays on the screen.
     */
    fun refresh() {
        viewModelScope.launch { usage.refresh() }
    }

    /** The language picked in the sheet. The same language as now does nothing. */
    fun pickLanguage(language: AppLanguage) {
        if (language != languages.current()) languages.set(language)
    }
}
