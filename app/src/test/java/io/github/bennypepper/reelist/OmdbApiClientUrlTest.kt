package io.github.bennypepper.reelist

import io.github.bennypepper.reelist.data.remote.OmdbApiClient
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OmdbApiClientUrlTest {

    @Test
    fun buildSearchUrl_usesHttpsAndEncodesAllParameters() {
        val url = OmdbApiClient.buildSearchUrl(
            query = "Spider-Man: No Way Home & More",
            type = "Movie",
            year = "2021",
            page = 2,
            apiKey = "key+123&x"
        )

        assertTrue(url.startsWith("https://www.omdbapi.com/?"))
        assertTrue(url.contains("s=Spider-Man%3A+No+Way+Home+%26+More"))
        assertTrue(url.contains("type=movie"))
        assertTrue(url.contains("y=2021"))
        assertTrue(url.contains("page=2"))
        assertTrue(url.contains("r=json"))
        assertTrue(url.contains("apikey=key%2B123%26x"))
    }

    @Test
    fun buildSearchUrl_omitsBlankOptionalFiltersAndCoercesInvalidPage() {
        val url = OmdbApiClient.buildSearchUrl(
            query = "Dune",
            type = "  ",
            year = "",
            page = 0,
            apiKey = "demo123"
        )

        assertTrue(url.startsWith("https://www.omdbapi.com/?"))
        assertTrue(url.contains("s=Dune"))
        assertFalse(url.contains("type="))
        assertFalse(url.contains("&y="))
        assertTrue(url.contains("page=1"))
        assertTrue(url.contains("apikey=demo123"))
    }

    @Test
    fun buildDetailUrl_usesHttpsFullPlotAndEncodesId() {
        val url = OmdbApiClient.buildDetailUrl(
            imdbID = "tt1375666",
            apiKey = "my_key"
        )

        assertTrue(url.startsWith("https://www.omdbapi.com/?"))
        assertTrue(url.contains("i=tt1375666"))
        assertTrue(url.contains("plot=full"))
        assertTrue(url.contains("r=json"))
        assertTrue(url.contains("apikey=my_key"))
    }
}
