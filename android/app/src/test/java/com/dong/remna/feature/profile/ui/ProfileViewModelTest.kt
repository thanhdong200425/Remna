package com.dong.remna.feature.profile.ui

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.core.testing.AuthFixtures
import com.dong.remna.core.testing.FakeAppLanguageRepository
import com.dong.remna.core.testing.FakeAuthRepository
import com.dong.remna.core.testing.FakeUsageRepository
import com.dong.remna.core.testing.UsageFixtures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ProfileViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val auth = FakeAuthRepository().apply { setUser(AuthFixtures.user) }
    private val usage = FakeUsageRepository()
    private val languages = FakeAppLanguageRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the screen shows the email of the session, and no usage before the first load`() = runTest {
        val viewModel = ProfileViewModel(auth, usage, languages)

        assertEquals(ProfileUiState(email = "an@example.com"), viewModel.uiState.value)
    }

    @Test
    fun `a refresh shows the usage`() = runTest {
        usage.refreshResult = AppResult.Success(UsageFixtures.free)
        val viewModel = ProfileViewModel(auth, usage, languages)

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(1, usage.refreshCalls)
        assertEquals(UsageFixtures.free, viewModel.uiState.value.usage)
    }

    /** Another screen loaded the usage before this one opened, for example the analysis flow. */
    @Test
    fun `a usage that is already loaded is on the first frame`() = runTest {
        val viewModel = ProfileViewModel(auth, FakeUsageRepository(UsageFixtures.pro), languages)

        assertEquals(UsageFixtures.pro, viewModel.uiState.value.usage)
    }

    @Test
    fun `a refresh that fails keeps the last value`() = runTest {
        val viewModel = ProfileViewModel(auth, usage, languages)
        viewModel.refresh()
        advanceUntilIdle()

        usage.refreshResult = AppResult.Failure(DomainError.Network)
        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(2, usage.refreshCalls)
        assertEquals(UsageFixtures.free, viewModel.uiState.value.usage)
    }

    /** The fake billing loads the usage again after a purchase. This screen is under the paywall then. */
    @Test
    fun `a usage that another screen loaded reaches this screen`() = runTest {
        val viewModel = ProfileViewModel(auth, usage, languages)
        viewModel.refresh()
        advanceUntilIdle()

        usage.refreshResult = AppResult.Success(UsageFixtures.pro)
        usage.refresh()
        advanceUntilIdle()

        assertEquals(UsageFixtures.pro, viewModel.uiState.value.usage)
    }

    /** The name is saved on User settings, while this screen is under it. */
    @Test
    fun `a name that is saved on User settings reaches this screen`() = runTest {
        val viewModel = ProfileViewModel(auth, usage, languages)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.displayName)

        auth.updateDisplayName("An")
        advanceUntilIdle()

        assertEquals("An", viewModel.uiState.value.displayName)
    }

    /** The content stays on screen until the Sign in screen replaces this one. */
    @Test
    fun `the email and the usage stay after the session ends`() = runTest {
        val viewModel = ProfileViewModel(auth, usage, languages)
        viewModel.refresh()
        advanceUntilIdle()

        auth.logOut()
        usage.clear()
        advanceUntilIdle()

        assertEquals("an@example.com", viewModel.uiState.value.email)
        assertEquals(UsageFixtures.free, viewModel.uiState.value.usage)
    }

    /** A pick of the other language saves it. AppCompat then recreates the Activity. */
    @Test
    fun `a pick of the other language saves it, and the same language does nothing`() = runTest {
        val viewModel = ProfileViewModel(auth, usage, languages)

        viewModel.pickLanguage(AppLanguage.English)
        viewModel.pickLanguage(AppLanguage.Vietnamese)

        assertEquals(listOf(AppLanguage.Vietnamese), languages.setCalls)
    }

    @Test
    fun `the letter is the first sign of the name, or of the email with no name`() {
        assertEquals("A", ProfileUiState(email = "an@example.com").initial)
        assertEquals("B", ProfileUiState(email = "an@example.com", displayName = "binh").initial)
        // An emoji is two `Char`s. The letter must be the whole sign.
        assertEquals("😀", ProfileUiState(email = "an@example.com", displayName = "😀 An").initial)
        assertEquals("", ProfileUiState().initial)
    }
}
