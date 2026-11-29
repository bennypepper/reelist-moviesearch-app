package io.github.bennypepper.reelist.data.remote

import io.github.bennypepper.reelist.data.local.Movie

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()

    data class ApiError(
        val message: String,
        val isApiKeyError: Boolean = false
    ) : ApiResult<Nothing>()

    data class NetworkError(val message: String) : ApiResult<Nothing>()
}

data class SearchPage(
    val movies: List<Movie>,
    val totalResults: Int,
    val isDemo: Boolean = false
)
