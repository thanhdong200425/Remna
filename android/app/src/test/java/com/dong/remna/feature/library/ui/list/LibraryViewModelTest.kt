package com.dong.remna.feature.library.ui.list

import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.LibraryFilter
import com.dong.remna.core.common.LibraryGroupLabel
import com.dong.remna.core.testing.FakeSavedItemsRepository
import com.dong.remna.core.testing.SavedItemFixtures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class LibraryViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeSavedItemsRepository()

    /** Fixed so the seven-day split is the same every run. The fixtures sit either side of it. */
    private val clock: Clock = Clock.fixed(Instant.parse("2026-09-05T00:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** `stateIn(WhileSubscribed)` produces nothing while nothing collects, so every test does. */
    private fun TestScope.viewModel(initialFilter: LibraryFilter = LibraryFilter.All): LibraryViewModel =
        LibraryViewModel(repository, clock, initialFilter).also {
            backgroundScope.launch(dispatcher) { it.uiState.collect { } }
        }

    private val saved = listOf(
        SavedItemFixtures.event(
            "1",
            title = "Dentist",
            createdAt = "2026-09-04T00:00:00.000Z",
            location = "Smile Dental",
        ),
        SavedItemFixtures.word("2", term = "ubiquitous", createdAt = "2026-08-01T00:00:00.000Z"),
    )

    @Test
    fun `the list loads once when the screen is created`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(1, repository.refreshCalls)
        assertTrue(viewModel.uiState.value.nothingSaved)
    }

    @Test
    fun `items are grouped by the seven-day boundary`() = runTest {
        repository.refreshed = saved
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(
            listOf(LibraryGroupLabel.ThisWeek, LibraryGroupLabel.Earlier),
            viewModel.uiState.value.groups.map { it.label },
        )
    }

    @Test
    fun `a query narrows the groups`() = runTest {
        repository.refreshed = saved
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onQueryChange("smile")
        advanceUntilIdle()

        assertEquals(listOf("1"), viewModel.uiState.value.groups.flatMap { g -> g.items.map { it.id } })
    }

    @Test
    fun `a filter narrows the groups`() = runTest {
        repository.refreshed = saved
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onFilterChange(LibraryFilter.Vocabulary)
        advanceUntilIdle()

        assertEquals(listOf("2"), viewModel.uiState.value.groups.flatMap { g -> g.items.map { it.id } })
    }

    /** A Library tile of Home opens the list on its own kind. The chip is chosen from the first frame. */
    @Test
    fun `the list opens on the filter it was created with`() = runTest {
        repository.refreshed = saved
        val viewModel = viewModel(initialFilter = LibraryFilter.Vocabulary)

        assertEquals(LibraryFilter.Vocabulary, viewModel.uiState.value.filter)

        advanceUntilIdle()
        assertEquals(LibraryFilter.Vocabulary, viewModel.uiState.value.filter)
        assertEquals(listOf("2"), viewModel.uiState.value.groups.flatMap { g -> g.items.map { it.id } })
    }

    /** The first filter is only where the list starts. The user can still choose another chip. */
    @Test
    fun `another chip replaces the filter the list opened on`() = runTest {
        repository.refreshed = saved
        val viewModel = viewModel(initialFilter = LibraryFilter.Vocabulary)
        advanceUntilIdle()

        viewModel.onFilterChange(LibraryFilter.All)
        advanceUntilIdle()

        assertEquals(listOf("1", "2"), viewModel.uiState.value.groups.flatMap { g -> g.items.map { it.id } })
    }

    /**
     * The two empty states are different screens: one says the library is empty, the other says
     * this search is. Showing the illustrated one over a library that holds things would be a lie.
     */
    @Test
    fun `nothing saved and nothing matched are different states`() = runTest {
        val viewModel = viewModel()
        // Nothing is claimed before the first answer: the empty state is not the loading state.
        assertFalse(viewModel.uiState.value.nothingSaved)

        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.nothingSaved)
        assertFalse(viewModel.uiState.value.nothingMatched)

        repository.refreshed = saved
        viewModel.refresh()
        viewModel.onQueryChange("nothing matches this")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.nothingSaved)
        assertTrue(viewModel.uiState.value.nothingMatched)
    }

    // Export

    private val words = listOf(
        SavedItemFixtures.word(
            "3",
            term = "resilient",
            definition = "Able to recover.",
            createdAt = "2026-09-04T00:00:00.000Z",
        ),
        SavedItemFixtures.event("1", title = "Dentist"),
        SavedItemFixtures.word("2", term = "ubiquitous", createdAt = "2026-08-01T00:00:00.000Z"),
    )

    /** The Export button shows only with a word to export. An event has no place in a word list. */
    @Test
    fun `wordCount counts words and not events`() = runTest {
        repository.refreshed = words
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(3, viewModel.uiState.value.savedCount)
        assertEquals(2, viewModel.uiState.value.wordCount)
    }

    @Test
    fun `wordCount is zero with only events saved`() = runTest {
        repository.refreshed = listOf(SavedItemFixtures.event("1"))
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(0, viewModel.uiState.value.wordCount)
    }

    /** The user chose "all saved words": the filter and the search change the list, not the export. */
    @Test
    fun `exportText has every word, whatever the filter and the search show`() = runTest {
        repository.refreshed = words
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onFilterChange(LibraryFilter.Calendar)
        viewModel.onQueryChange("dentist")
        advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.wordCount)
        // Newest first, the order the library has.
        assertEquals(
            "resilient\tAble to recover.\nubiquitous\tPresent everywhere at once.",
            viewModel.exportText(),
        )
    }

    @Test
    fun `a failed refresh keeps the rows and reports itself`() = runTest {
        repository.refreshed = saved
        val viewModel = viewModel()
        advanceUntilIdle()

        repository.refreshFailure = DomainError.Unreachable
        viewModel.refresh()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(DomainError.Unreachable, state.error)
        assertEquals(2, state.groups.sumOf { it.items.size })
    }

    /** A deleted item leaves the shared cache, so the list is right without another network read. */
    @Test
    fun `deleting elsewhere removes the row`() = runTest {
        repository.refreshed = saved
        val viewModel = viewModel()
        advanceUntilIdle()

        repository.delete(saved[0])
        advanceUntilIdle()

        assertEquals(listOf("2"), viewModel.uiState.value.groups.flatMap { g -> g.items.map { it.id } })
    }
}
