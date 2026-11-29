package io.github.bennypepper.reelist

import io.github.bennypepper.reelist.data.local.Movie
import io.github.bennypepper.reelist.data.local.displayInitials
import io.github.bennypepper.reelist.data.local.displayType
import io.github.bennypepper.reelist.data.local.hasCompleteDetails
import io.github.bennypepper.reelist.data.local.hasValidRating
import io.github.bennypepper.reelist.data.local.normalizedPosterUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MovieExtensionsTest {

    @Test
    fun hasCompleteDetails_distinguishesSummaryFromDetailedMovie() {
        val summary = Movie(imdbID = "tt1", title = "Inception", year = "2010")
        val detailed = summary.copy(plot = "Dream heist thriller.")

        assertFalse(summary.hasCompleteDetails())
        assertTrue(detailed.hasCompleteDetails())
    }

    @Test
    fun normalizedPosterUrl_upgradesHttpAndRejectsInvalidOrMissing() {
        val httpMovie = Movie(imdbID = "tt1", title = "A", year = "2020", posterUrl = "http://img.example.com/a.jpg")
        val httpsMovie = Movie(imdbID = "tt2", title = "B", year = "2020", posterUrl = "https://img.example.com/b.jpg")
        val naMovie = Movie(imdbID = "tt3", title = "C", year = "2020", posterUrl = "N/A")
        val ftpMovie = Movie(imdbID = "tt4", title = "D", year = "2020", posterUrl = "ftp://img.example.com/d.jpg")

        assertEquals("https://img.example.com/a.jpg", httpMovie.normalizedPosterUrl())
        assertEquals("https://img.example.com/b.jpg", httpsMovie.normalizedPosterUrl())
        assertNull(naMovie.normalizedPosterUrl())
        assertNull(ftpMovie.normalizedPosterUrl())
    }

    @Test
    fun displayInitials_handlesWhitespaceSingleWordMultiWordAndBlank() {
        assertEquals("TD", Movie("tt1", "  The   Dark Knight ", "2008").displayInitials())
        assertEquals("IN", Movie("tt2", "interstellar", "2014").displayInitials())
        assertEquals("A", Movie("tt3", "a", "2020").displayInitials())
        assertEquals("?", Movie("tt4", "   ", "2020").displayInitials())
    }

    @Test
    fun hasValidRating_acceptsNumericRatingsOnly() {
        assertTrue(Movie("tt1", "A", "2020", imdbRating = "8.8").hasValidRating())
        assertTrue(Movie("tt2", "B", "2020", imdbRating = "10").hasValidRating())
        assertFalse(Movie("tt3", "C", "2020", imdbRating = "N/A").hasValidRating())
        assertFalse(Movie("tt4", "D", "2020", imdbRating = "").hasValidRating())
        assertFalse(Movie("tt5", "E", "2020", imdbRating = "-").hasValidRating())
    }

    @Test
    fun displayType_normalizesWithRootLocale() {
        assertEquals("MOVIE", Movie("tt1", "A", "2020", type = "movie").displayType())
        assertEquals("SERIES", Movie("tt2", "B", "2020", type = "Series").displayType())
        assertEquals("MOVIE", Movie("tt3", "C", "2020", type = "   ").displayType())
    }
}
