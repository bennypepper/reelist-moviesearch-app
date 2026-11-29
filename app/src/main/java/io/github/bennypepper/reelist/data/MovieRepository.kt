package io.github.bennypepper.reelist.data

import android.content.Context
import io.github.bennypepper.reelist.BuildConfig
import io.github.bennypepper.reelist.data.local.AppDatabase
import io.github.bennypepper.reelist.data.local.Movie
import io.github.bennypepper.reelist.data.local.MovieDao
import io.github.bennypepper.reelist.data.local.ReelistPreferences
import io.github.bennypepper.reelist.data.local.SearchHistory
import io.github.bennypepper.reelist.data.local.hasCompleteDetails
import io.github.bennypepper.reelist.data.remote.ApiResult
import io.github.bennypepper.reelist.data.remote.DemoCatalog
import io.github.bennypepper.reelist.data.remote.OmdbApiClient
import io.github.bennypepper.reelist.data.remote.SearchPage
import io.github.bennypepper.reelist.ui.MovieDetailResult
import kotlinx.coroutines.flow.Flow

class MovieRepository(
    private val movieDao: MovieDao,
    private val preferences: ReelistPreferences,
    private val apiClient: OmdbApiClient = OmdbApiClient(),
    private val buildConfigApiKey: String = BuildConfig.OMDB_API_KEY
) {

    val favoriteMovies: Flow<List<Movie>> = movieDao.getFavoriteMovies()

    fun getSavedCustomApiKey(): String = preferences.getApiKey()

    fun getEffectiveApiKey(): String {
        val custom = preferences.getApiKey()
        return custom.ifBlank { buildConfigApiKey.trim() }
    }

    fun isDemoMode(): Boolean = getEffectiveApiKey().isBlank()

    fun saveCustomApiKey(key: String) {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) {
            preferences.clearApiKey()
        } else {
            preferences.setApiKey(trimmed)
        }
    }

    fun clearCustomApiKey() {
        preferences.clearApiKey()
    }

    suspend fun searchMovies(
        query: String,
        type: String = "",
        year: String = "",
        page: Int = 1
    ): ApiResult<SearchPage> {
        val effectiveKey = getEffectiveApiKey()
        if (effectiveKey.isBlank()) {
            val matches = DemoCatalog.search(query = query, type = type, year = year)
            val pageItems = if (page <= 1) matches else emptyList()
            return ApiResult.Success(
                SearchPage(
                    movies = pageItems,
                    totalResults = matches.size,
                    isDemo = true
                )
            )
        }
        return apiClient.searchMovies(
            query = query,
            type = type,
            year = year,
            page = page,
            apiKey = effectiveKey
        )
    }

    suspend fun loadTrending(
        type: String = "",
        year: String = "",
        page: Int = 1
    ): ApiResult<SearchPage> {
        val effectiveKey = getEffectiveApiKey()
        if (effectiveKey.isBlank()) {
            val items = DemoCatalog.trending(type = type, year = year)
            val pageItems = if (page <= 1) items else emptyList()
            return ApiResult.Success(
                SearchPage(
                    movies = pageItems,
                    totalResults = items.size,
                    isDemo = true
                )
            )
        }
        return apiClient.searchMovies(
            query = LIVE_TRENDING_QUERY,
            type = type,
            year = year,
            page = page,
            apiKey = effectiveKey
        )
    }

    suspend fun loadMovieDetail(imdbID: String): MovieDetailResult {
        val cached = movieDao.getMovieById(imdbID)
        val demoMode = isDemoMode()

        if (cached != null && cached.hasCompleteDetails()) {
            return MovieDetailResult(
                movie = cached,
                isFromCache = true,
                isDemo = demoMode,
                errorMessage = null
            )
        }

        if (demoMode) {
            val demoMovie = DemoCatalog.findById(imdbID)?.copy(
                isFavorite = cached?.isFavorite ?: false
            )
            if (demoMovie != null) {
                return MovieDetailResult(
                    movie = demoMovie,
                    isFromCache = false,
                    isDemo = true,
                    errorMessage = null
                )
            }
            return MovieDetailResult(
                movie = cached,
                isFromCache = cached != null,
                isDemo = true,
                errorMessage = if (cached == null) "Movie details unavailable." else null
            )
        }

        return when (val result = apiClient.fetchMovieDetail(imdbID, getEffectiveApiKey())) {
            is ApiResult.Success -> {
                val merged = result.data.copy(isFavorite = cached?.isFavorite ?: false)
                movieDao.insertMovie(merged)
                MovieDetailResult(
                    movie = merged,
                    isFromCache = false,
                    isDemo = false,
                    errorMessage = null
                )
            }

            is ApiResult.ApiError -> {
                val fallback = cached ?: DemoCatalog.findById(imdbID)
                MovieDetailResult(
                    movie = fallback,
                    isFromCache = fallback != null,
                    isDemo = fallback != null && cached == null,
                    errorMessage = result.message
                )
            }

            is ApiResult.NetworkError -> {
                val fallback = cached ?: DemoCatalog.findById(imdbID)
                MovieDetailResult(
                    movie = fallback,
                    isFromCache = fallback != null,
                    isDemo = fallback != null && cached == null,
                    errorMessage = result.message
                )
            }
        }
    }

    suspend fun toggleFavorite(movie: Movie): Boolean {
        val existing = movieDao.getMovieById(movie.imdbID)
        val newFavoriteState = !(existing?.isFavorite ?: movie.isFavorite)
        val enrichedBase = when {
            existing != null && existing.hasCompleteDetails() && !movie.hasCompleteDetails() -> existing
            !movie.hasCompleteDetails() -> DemoCatalog.findById(movie.imdbID) ?: movie
            else -> movie
        }
        movieDao.insertMovie(enrichedBase.copy(isFavorite = newFavoriteState))
        return newFavoriteState
    }

    suspend fun fetchAndCacheDetailsForFavorite(imdbID: String) {
        val effectiveKey = getEffectiveApiKey()
        if (effectiveKey.isBlank()) return

        val existing = movieDao.getMovieById(imdbID)
        if (existing != null && existing.hasCompleteDetails()) return

        val result = apiClient.fetchMovieDetail(imdbID = imdbID, apiKey = effectiveKey)
        if (result is ApiResult.Success) {
            val latest = movieDao.getMovieById(imdbID)
            val preserveFavorite = latest?.isFavorite ?: true
            movieDao.insertMovie(result.data.copy(isFavorite = preserveFavorite))
        }
    }

    suspend fun recordSearchHistory(rawQuery: String) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return

        val now = System.currentTimeMillis()
        val existing = movieDao.getHistoryByQuery(trimmed)
        if (existing != null) {
            movieDao.insertHistory(existing.copy(query = trimmed, timestamp = now))
        } else {
            movieDao.insertHistory(SearchHistory(query = trimmed, timestamp = now))
        }
    }

    suspend fun getHistorySuggestions(prefix: String): List<String> {
        val trimmed = prefix.trim()
        val entries = if (trimmed.isEmpty()) {
            movieDao.getRecentHistory()
        } else {
            val escaped = trimmed
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_")
            movieDao.getHistorySuggestions(escaped)
        }
        return entries.map { it.query }
    }

    suspend fun clearSearchHistory() {
        movieDao.clearHistory()
    }

    companion object {
        const val LIVE_TRENDING_QUERY = "Batman"

        fun from(context: Context): MovieRepository {
            val appContext = context.applicationContext
            val db = AppDatabase.getInstance(appContext)
            val prefs = ReelistPreferences(appContext)
            return MovieRepository(
                movieDao = db.movieDao(),
                preferences = prefs
            )
        }
    }
}
