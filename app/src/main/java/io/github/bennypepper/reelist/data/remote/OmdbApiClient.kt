package io.github.bennypepper.reelist.data.remote

import io.github.bennypepper.reelist.data.local.Movie
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.util.Locale

class OmdbApiClient {

    suspend fun searchMovies(
        query: String,
        type: String = "",
        year: String = "",
        page: Int = 1,
        apiKey: String
    ): ApiResult<SearchPage> = withContext(Dispatchers.IO) {
        val url = buildSearchUrl(
            query = query,
            type = type,
            year = year,
            page = page,
            apiKey = apiKey
        )
        executeRequest(url) { body ->
            OmdbParser.parseSearchResponse(body)
        }
    }

    suspend fun fetchMovieDetail(
        imdbID: String,
        apiKey: String
    ): ApiResult<Movie> = withContext(Dispatchers.IO) {
        val url = buildDetailUrl(imdbID = imdbID, apiKey = apiKey)
        executeRequest(url) { body ->
            OmdbParser.parseDetailResponse(body)
        }
    }

    private fun <T> executeRequest(
        urlString: String,
        parser: (String) -> ApiResult<T>
    ): ApiResult<T> {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/json")
            }

            val code = connection.responseCode
            if (code in 200..299) {
                val body = readStream(connection.inputStream)
                parser(body)
            } else {
                val errorBody = readStream(connection.errorStream)
                val parsedError = OmdbParser.parseErrorMessage(errorBody)
                val isAuthError = code == HttpURLConnection.HTTP_UNAUTHORIZED ||
                    code == HttpURLConnection.HTTP_FORBIDDEN ||
                    (parsedError != null && OmdbParser.isApiKeyErrorMessage(parsedError))
                val message = when {
                    parsedError != null -> parsedError
                    code == HttpURLConnection.HTTP_UNAUTHORIZED -> "Invalid API key."
                    code == HttpURLConnection.HTTP_FORBIDDEN -> "OMDb API key rejected."
                    else -> "OMDb request failed (HTTP $code)."
                }
                ApiResult.ApiError(message = message, isApiKeyError = isAuthError)
            }
        } catch (_: SocketTimeoutException) {
            ApiResult.NetworkError("Request timed out. Check your connection and try again.")
        } catch (_: UnknownHostException) {
            ApiResult.NetworkError("No internet connection available.")
        } catch (_: IOException) {
            ApiResult.NetworkError("Network error while contacting OMDb.")
        } finally {
            connection?.disconnect()
        }
    }

    private fun readStream(stream: InputStream?): String {
        if (stream == null) return ""
        return stream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
    }

    companion object {
        const val BASE_URL = "https://www.omdbapi.com/"
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 15_000

        fun buildSearchUrl(
            query: String,
            type: String = "",
            year: String = "",
            page: Int = 1,
            apiKey: String
        ): String {
            val params = LinkedHashMap<String, String>()
            params["s"] = query.trim()
            val cleanType = type.trim().lowercase(Locale.ROOT)
            if (cleanType.isNotEmpty()) {
                params["type"] = cleanType
            }
            val cleanYear = year.trim()
            if (cleanYear.isNotEmpty()) {
                params["y"] = cleanYear
            }
            params["page"] = page.coerceAtLeast(1).toString()
            params["r"] = "json"
            params["apikey"] = apiKey.trim()
            return buildUrl(params)
        }

        fun buildDetailUrl(
            imdbID: String,
            apiKey: String
        ): String {
            val params = LinkedHashMap<String, String>()
            params["i"] = imdbID.trim()
            params["plot"] = "full"
            params["r"] = "json"
            params["apikey"] = apiKey.trim()
            return buildUrl(params)
        }

        private fun buildUrl(params: Map<String, String>): String {
            val queryString = params.entries.joinToString("&") { (key, value) ->
                "${encodeParam(key)}=${encodeParam(value)}"
            }
            return "$BASE_URL?$queryString"
        }

        private fun encodeParam(value: String): String {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.name())
        }
    }
}
