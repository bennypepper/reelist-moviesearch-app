package io.github.bennypepper.reelist

import io.github.bennypepper.reelist.data.remote.ApiResult
import io.github.bennypepper.reelist.data.remote.OmdbParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OmdbParserTest {

    @Test
    fun parseSearchResponse_parsesMoviesUpgradesHttpAndDeduplicates() {
        val json = """
            {
              "Search": [
                {
                  "Title": "Inception",
                  "Year": "2010",
                  "imdbID": "tt1375666",
                  "Type": "movie",
                  "Poster": "http://m.media-amazon.com/images/M/poster1.jpg"
                },
                {
                  "Title": "Inception Duplicate",
                  "Year": "2010",
                  "imdbID": "tt1375666",
                  "Type": "movie",
                  "Poster": "N/A"
                },
                {
                  "Title": "Breaking Bad",
                  "Year": "2008-2013",
                  "imdbID": "tt0903747",
                  "Type": "series",
                  "Poster": "https://m.media-amazon.com/images/M/poster2.jpg"
                }
              ],
              "totalResults": "42",
              "Response": "True"
            }
        """.trimIndent()

        val result = OmdbParser.parseSearchResponse(json)
        assertTrue(result is ApiResult.Success)
        val page = (result as ApiResult.Success).data
        assertEquals(2, page.movies.size)
        assertEquals(42, page.totalResults)
        assertFalse(page.isDemo)
        assertEquals("https://m.media-amazon.com/images/M/poster1.jpg", page.movies[0].posterUrl)
        assertEquals("https://m.media-amazon.com/images/M/poster2.jpg", page.movies[1].posterUrl)
        assertEquals("series", page.movies[1].type)
    }

    @Test
    fun parseSearchResponse_movieNotFoundReturnsEmptySuccess() {
        val json = """{"Response":"False","Error":"Movie not found!"}"""
        val result = OmdbParser.parseSearchResponse(json)
        assertTrue(result is ApiResult.Success)
        val page = (result as ApiResult.Success).data
        assertTrue(page.movies.isEmpty())
        assertEquals(0, page.totalResults)
    }

    @Test
    fun parseSearchResponse_invalidApiKeyFlagsApiKeyError() {
        val json = """{"Response":"False","Error":"Invalid API key!"}"""
        val result = OmdbParser.parseSearchResponse(json)
        assertTrue(result is ApiResult.ApiError)
        val error = result as ApiResult.ApiError
        assertEquals("Invalid API key!", error.message)
        assertTrue(error.isApiKeyError)
    }

    @Test
    fun parseSearchResponse_tooManyResultsIsNonKeyApiError() {
        val json = """{"Response":"False","Error":"Too many results."}"""
        val result = OmdbParser.parseSearchResponse(json)
        assertTrue(result is ApiResult.ApiError)
        val error = result as ApiResult.ApiError
        assertEquals("Too many results.", error.message)
        assertFalse(error.isApiKeyError)
    }

    @Test
    fun parseSearchResponse_malformedJsonReturnsApiError() {
        val result = OmdbParser.parseSearchResponse("{not valid json")
        assertTrue(result is ApiResult.ApiError)
        assertFalse((result as ApiResult.ApiError).isApiKeyError)
    }

    @Test
    fun parseDetailResponse_parsesCompleteMovieMetadata() {
        val json = """
            {
              "Title": "Interstellar",
              "Year": "2014",
              "Rated": "PG-13",
              "Released": "07 Nov 2014",
              "Runtime": "169 min",
              "Genre": "Adventure, Drama, Sci-Fi",
              "Director": "Christopher Nolan",
              "Writer": "Jonathan Nolan, Christopher Nolan",
              "Actors": "Matthew McConaughey, Anne Hathaway",
              "Plot": "Explorers travel through a wormhole in space.",
              "Poster": "http://example.com/interstellar.jpg",
              "imdbRating": "8.7",
              "imdbID": "tt0816692",
              "Type": "movie",
              "Response": "True"
            }
        """.trimIndent()

        val result = OmdbParser.parseDetailResponse(json)
        assertTrue(result is ApiResult.Success)
        val movie = (result as ApiResult.Success).data
        assertEquals("tt0816692", movie.imdbID)
        assertEquals("Interstellar", movie.title)
        assertEquals("https://example.com/interstellar.jpg", movie.posterUrl)
        assertEquals("8.7", movie.imdbRating)
        assertEquals("Christopher Nolan", movie.director)
        assertEquals("169 min", movie.runtime)
        assertFalse(movie.isFavorite)
    }

    @Test
    fun parseDetailResponse_errorFlagReturnsApiError() {
        val json = """{"Response":"False","Error":"No API key provided."}"""
        val result = OmdbParser.parseDetailResponse(json)
        assertTrue(result is ApiResult.ApiError)
        val error = result as ApiResult.ApiError
        assertTrue(error.isApiKeyError)
        assertEquals("No API key provided.", error.message)
    }

    @Test
    fun parseErrorMessage_extractsMessageOrReturnsNull() {
        assertEquals("Invalid API key!", OmdbParser.parseErrorMessage("""{"Error":"Invalid API key!"}"""))
        assertNull(OmdbParser.parseErrorMessage("not json"))
        assertNull(OmdbParser.parseErrorMessage(""))
    }
}
