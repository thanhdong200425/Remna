package com.dong.remna.navigation

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsScreen
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.feature.auth.ui.navigation.AuthNewPassword
import com.dong.remna.feature.library.ui.navigation.NoteItemDetail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsScreenTrackingTest {
    @Test
    fun `screen waits for foreground and does not duplicate after a permission dialog`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val events = mutableListOf<AnalyticsEvent>()
            val viewModel = AnalyticsScreenViewModel(AnalyticsTracker { events.add(it) })
            val owner = object : LifecycleOwner {
                override val lifecycle = LifecycleRegistry.createUnsafe(this)
            }
            val lifecycle = owner.lifecycle
            lifecycle.currentState = Lifecycle.State.STARTED
            val tracking = launch { lifecycle.trackScreenWhenResumed(AnalyticsScreen.Home, viewModel) }
            runCurrent()
            assertEquals(0, events.size)
            lifecycle.currentState = Lifecycle.State.RESUMED
            runCurrent()
            assertEquals(1, events.size)
            lifecycle.currentState = Lifecycle.State.STARTED
            runCurrent()
            lifecycle.currentState = Lifecycle.State.RESUMED
            runCurrent()
            assertEquals(1, events.size)
            tracking.cancel()
            lifecycle.currentState = Lifecycle.State.DESTROYED
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `screen mapping drops email codes and item identifiers`() {
        assertEquals(
            AnalyticsScreen.AuthNewPassword,
            AuthNewPassword("private@example.com", "654321").analyticsScreen(),
        )
        assertEquals(AnalyticsScreen.NoteItemDetail, NoteItemDetail("private-item-id").analyticsScreen())
    }

    @Test
    fun `recomposition and rotation do not duplicate the current screen but returning does`() {
        val events = mutableListOf<AnalyticsEvent>()
        val viewModel = AnalyticsScreenViewModel(AnalyticsTracker { events.add(it) })
        viewModel.screen(AnalyticsScreen.Home)
        viewModel.screen(AnalyticsScreen.Home)
        viewModel.screen(AnalyticsScreen.Library)
        viewModel.screen(AnalyticsScreen.Home)
        assertEquals(listOf("home", "library", "home"), events.map { it.parameters["screen_name"] })
    }
}
