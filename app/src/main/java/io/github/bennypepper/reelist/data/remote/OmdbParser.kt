package io.github.bennypepper.reelist.data.remote

import io.github.bennypepper.reelist.data.local.Movie
import org.json.JSONException
import org.json.JSONObject
import java.util.Locale

object OmdbParser {

    fun parseSearchResponse(rawJson: String): ApiResult<SearchPage> {
        if (rawJson.isBlank()) {
            return ApiResult.ApiError("Empty response from OMDb.")
        }
        return try {
            val root = JSONObject(rawJson)
            val responseFlag = root.optString("Response", "False")
            if (!responseFlag.equals("True", ignoreCase = true)) {
                val errorMsg = root.optString("Error", "Unable to load search results.").ifBlank {
                    "Unable to load search results."
                }
                if (isNotFoundMessage(errorMsg)) {
                    return ApiResult.Success(SearchPage(movies = emptyList(), totalResults = 0))
                }
                return ApiResult.ApiError(
                    message = errorMsg,
                    isApiKeyError = isApiKeyErrorMessage(errorMsg)
                )
            }

            val searchArray = root.optJSONArray("Search")
            val movies = mutableListOf<Movie>()
            val seenIds = HashSet<String>()
            if (searchArray != null) {
                for (i in 0 until searchArray.length()) {
                    val item = searchArray.optJSONObject(i) ?: continue
                    val imdbID = item.optString("imdbID", "").trim()
                    if (imdbID.isEmpty() || !seenIds.add(imdbID)) continue
                    movies.add(
                        Movie(
                            imdbID = imdbID,
                            title = item.optString("Title", "Untitled").ifBlank { "Untitled" },
                            year = item.optString("Year", "N/A").ifBlank { "N/A" },
                            posterUrl = upgradePosterUrl(item.optString("Poster", "N/A")),
                            type = item.optString("Type", "movie").ifBlank { "movie" }
                        )
                    )
                }
            }

            val totalResults = root.optString("totalResults", "")
                .trim()
                .toIntOrNull()
                ?.coerceAtLeast(movies.size)
                ?: movies.size

            ApiResult.Success(
                SearchPage(
                    movies = movies,
                    totalResults = totalResults,
                    isDemo = false
                )
            )
        } catch (e: JSONException) {
            ApiResult.ApiError("Malformed response from OMDb.")
        }
    }

    fun parseDetailResponse(rawJson: String): ApiResult<Movie> {
        if (rawJson.isBlank()) {
            return ApiResult.ApiError("Empty response from OMDb.")
        }
        return try {
            val root = JSONObject(rawJson)
            val responseFlag = root.optString("Response", "False")
            if (!responseFlag.equals("True", ignoreCase = true)) {
                val errorMsg = root.optString("Error", "Movie details unavailable.").ifBlank {
                    "Movie details unavailable."
                }
                return ApiResult.ApiError(
                    message = errorMsg,
                    isApiKeyError = isApiKeyErrorMessage(errorMsg)
                )
            }

            val imdbID = root.optString("imdbID", "").trim()
            if (imdbID.isEmpty()) {
                return ApiResult.ApiError("Movie details missing IMDb identifier.")
            }

            var rottenTomatoes = "N/A"
            var metacritic = "N/A"
            val ratingsArray = root.optJSONArray("Ratings")
            if (ratingsArray != null) {
                for (i in 0 until ratingsArray.length()) {
                    val item = ratingsArray.optJSONObject(i) ?: continue
                    val source = item.optString("Source", "").trim()
                    val value = item.optString("Value", "").trim()
                    if (value.isEmpty() || value.equals("N/A", ignoreCase = true)) continue
                    when {
                        source.equals("Rotten Tomatoes", ignoreCase = true) &&
                            rottenTomatoes == "N/A" -> rottenTomatoes = value
                        source.equals("Metacritic", ignoreCase = true) &&
                            metacritic == "N/A" -> metacritic = value
                    }
                }
            }
            if (metacritic == "N/A") {
                val rawMetascore = root.optString("Metascore", "").trim()
                if (rawMetascore.isNotEmpty() && !rawMetascore.equals("N/A", ignoreCase = true)) {
                    metacritic = if (rawMetascore.contains("/")) {
                        rawMetascore
                    } else {
                        "$rawMetascore/100"
                    }
                }
            }

            val awards = root.optString("Awards", "N/A").trim().ifBlank { "N/A" }
            val boxOffice = root.optString("BoxOffice", "N/A").trim().ifBlank { "N/A" }

            val movie = Movie(
                imdbID = imdbID,
                title = root.optString("Title", "Untitled").ifBlank { "Untitled" },
                year = root.optString("Year", "N/A").ifBlank { "N/A" },
                posterUrl = upgradePosterUrl(root.optString("Poster", "N/A")),
                type = root.optString("Type", "movie").ifBlank { "movie" },
                rated = root.optString("Rated", "N/A").ifBlank { "N/A" },
                released = root.optString("Released", "N/A").ifBlank { "N/A" },
                runtime = root.optString("Runtime", "N/A").ifBlank { "N/A" },
                genre = root.optString("Genre", "N/A").ifBlank { "N/A" },
                director = root.optString("Director", "N/A").ifBlank { "N/A" },
                writer = root.optString("Writer", "N/A").ifBlank { "N/A" },
                actors = root.optString("Actors", "N/A").ifBlank { "N/A" },
                plot = root.optString("Plot", "N/A").ifBlank { "N/A" },
                imdbRating = root.optString("imdbRating", "N/A").ifBlank { "N/A" },
                isFavorite = false,
                rottenTomatoesRating = rottenTomatoes,
                metacriticRating = metacritic,
                awards = awards,
                boxOffice = boxOffice
            )
            ApiResult.Success(movie)
        } catch (e: JSONException) {
            ApiResult.ApiError("Malformed detail response from OMDb.")
        }
    }

    fun parseErrorMessage(rawJson: String?): String? {
        if (rawJson.isNullOrBlank()) return null
        return try {
            val root = JSONObject(rawJson)
            root.optString("Error", "").trim().takeIf { it.isNotEmpty() }
        } catch (_: JSONException) {
            null
        }
    }

    fun isApiKeyErrorMessage(message: String): Boolean {
        val lower = message.lowercase(Locale.ROOT)
        return lower.contains("api key") ||
            lower.contains("apikey") ||
            lower.contains("unauthorized")
    }

    fun upgradePosterUrl(rawUrl: String?): String {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.equals("N/A", ignoreCase = true)) {
            return "N/A"
        }
        return if (trimmed.startsWith("http://", ignoreCase = true)) {
            "https://${trimmed.substring(7)}"
        } else {
            trimmed
        }
    }

    private fun isNotFoundMessage(message: String): Boolean {
        val lower = message.lowercase(Locale.ROOT)
        return lower.contains("movie not found") ||
            lower.contains("series not found") ||
            lower.contains("episode not found")
    }
}
