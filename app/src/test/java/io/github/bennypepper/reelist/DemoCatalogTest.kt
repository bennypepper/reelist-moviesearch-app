package io.github.bennypepper.reelist

import io.github.bennypepper.reelist.data.local.hasAwards
import io.github.bennypepper.reelist.data.local.hasBoxOffice
import io.github.bennypepper.reelist.data.local.hasCompleteDetails
import io.github.bennypepper.reelist.data.local.hasMetacritic
import io.github.bennypepper.reelist.data.local.hasRottenTomatoes
import io.github.bennypepper.reelist.data.local.hasValidRating
import io.github.bennypepper.reelist.data.remote.DemoCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoCatalogTest {

    @Test
    fun allItems_containsTwelveUniqueCompleteTitles() {
        val items = DemoCatalog.allItems
        assertEquals(12, items.size)
        assertEquals(12, items.map { it.imdbID }.toSet().size)
        assertTrue(items.all { it.hasCompleteDetails() })
        assertTrue(items.all { it.hasValidRating() })
        assertTrue(items.all { it.hasRottenTomatoes() })
        assertTrue(items.all { it.hasMetacritic() })
        assertTrue(items.all { it.hasAwards() })
        assertTrue(items.filter { it.type == "movie" }.all { it.hasBoxOffice() })
        assertTrue(items.filter { it.type == "series" }.none { it.hasBoxOffice() })
        assertTrue(items.any { it.type == "movie" })
        assertTrue(items.any { it.type == "series" })
    }

    @Test
    fun search_matchesTitleDirectorAndGenreCaseInsensitively() {
        val byTitle = DemoCatalog.search("INCEPTION")
        assertEquals(1, byTitle.size)
        assertEquals("tt1375666", byTitle.first().imdbID)

        val byDirector = DemoCatalog.search("christopher nolan")
        assertTrue(byDirector.size >= 4)

        val byGenre = DemoCatalog.search("animation")
        assertTrue(byGenre.size >= 2)
    }

    @Test
    fun searchAndTrending_applyTypeAndYearFiltersIncludingRanges() {
        val seriesOnly = DemoCatalog.trending(type = "series")
        assertTrue(seriesOnly.isNotEmpty())
        assertTrue(seriesOnly.all { it.type == "series" })

        val breakingBadYearMatch = DemoCatalog.search(query = "breaking", type = "series", year = "2010")
        assertEquals(1, breakingBadYearMatch.size)
        assertEquals("tt0903747", breakingBadYearMatch.first().imdbID)

        val ongoingSeriesMatch = DemoCatalog.search(query = "severance", type = "series", year = "2024")
        assertEquals(1, ongoingSeriesMatch.size)
        assertEquals("tt11280740", ongoingSeriesMatch.first().imdbID)

        val noMatch = DemoCatalog.search(query = "Inception", type = "series")
        assertTrue(noMatch.isEmpty())
    }

    @Test
    fun findById_returnsMatchOrNull() {
        val found = DemoCatalog.findById("tt0468569")
        assertNotNull(found)
        assertEquals("The Dark Knight", found?.title)
        assertNull(DemoCatalog.findById("tt0000000"))
    }
}
