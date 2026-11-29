package io.github.bennypepper.reelist

import io.github.bennypepper.reelist.data.local.Movie
import io.github.bennypepper.reelist.ui.LibraryFilter
import io.github.bennypepper.reelist.ui.LibrarySort
import io.github.bennypepper.reelist.ui.filterAndSortLibrary
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryFilterSortTest {

    private val sampleMovies = listOf(
        Movie(
            imdbID = "tt1375666",
            title = "Inception",
            year = "2010",
            imdbRating = "8.8",
            isFavorite = true,
            isWatched = true,
            personalRating = 5,
            savedAt = 2000L
        ),
        Movie(
            imdbID = "tt15239678",
            title = "Dune: Part Two",
            year = "2024",
            imdbRating = "8.5",
            isFavorite = true,
            isWatched = false,
            personalRating = 0,
            savedAt = 3000L
        ),
        Movie(
            imdbID = "tt0903747",
            title = "Breaking Bad",
            year = "2008-2013",
            imdbRating = "9.5",
            isFavorite = true,
            isWatched = true,
            personalRating = 4,
            savedAt = 1000L
        ),
        Movie(
            imdbID = "tt11280740",
            title = "Severance",
            year = "2022-",
            imdbRating = "N/A",
            isFavorite = true,
            isWatched = false,
            personalRating = 0,
            savedAt = 4000L
        )
    )

    @Test
    fun filter_allWatchlistAndWatched() {
        val all = filterAndSortLibrary(sampleMovies, LibraryFilter.ALL, LibrarySort.TITLE)
        assertEquals(4, all.size)

        val watchlist = filterAndSortLibrary(sampleMovies, LibraryFilter.WATCHLIST, LibrarySort.TITLE)
        assertEquals(listOf("Dune: Part Two", "Severance"), watchlist.map { it.title })

        val watched = filterAndSortLibrary(sampleMovies, LibraryFilter.WATCHED, LibrarySort.TITLE)
        assertEquals(listOf("Breaking Bad", "Inception"), watched.map { it.title })
    }

    @Test
    fun sort_recentRatingYearAndTitle() {
        val byRecent = filterAndSortLibrary(sampleMovies, LibraryFilter.ALL, LibrarySort.RECENT)
        assertEquals(
            listOf("Severance", "Dune: Part Two", "Inception", "Breaking Bad"),
            byRecent.map { it.title }
        )

        val byRating = filterAndSortLibrary(sampleMovies, LibraryFilter.ALL, LibrarySort.RATING)
        assertEquals(
            listOf("Breaking Bad", "Inception", "Dune: Part Two", "Severance"),
            byRating.map { it.title }
        )

        val byYear = filterAndSortLibrary(sampleMovies, LibraryFilter.ALL, LibrarySort.YEAR)
        assertEquals(
            listOf("Dune: Part Two", "Severance", "Inception", "Breaking Bad"),
            byYear.map { it.title }
        )

        val byTitle = filterAndSortLibrary(sampleMovies, LibraryFilter.ALL, LibrarySort.TITLE)
        assertEquals(
            listOf("Breaking Bad", "Dune: Part Two", "Inception", "Severance"),
            byTitle.map { it.title }
        )
    }

    @Test
    fun combinedFilterAndSort_handlesUnavailableYearsAndRatings() {
        val withUnknownYear = sampleMovies + Movie(
            imdbID = "tt0000001",
            title = "Untitled",
            year = "N/A",
            imdbRating = "7.0",
            isFavorite = true,
            isWatched = false,
            savedAt = 500L
        )

        val watchlistByYear = filterAndSortLibrary(
            withUnknownYear,
            LibraryFilter.WATCHLIST,
            LibrarySort.YEAR
        )
        assertEquals(
            listOf("Dune: Part Two", "Severance", "Untitled"),
            watchlistByYear.map { it.title }
        )
    }
}
