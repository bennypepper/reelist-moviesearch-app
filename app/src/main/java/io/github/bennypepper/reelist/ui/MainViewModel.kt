package io.github.bennypepper.reelist.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.bennypepper.reelist.data.MovieRepository
import io.github.bennypepper.reelist.data.local.Movie
import io.github.bennypepper.reelist.data.local.hasCompleteDetails
import io.github.bennypepper.reelist.data.remote.ApiResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

enum class ActiveTab {
    SEARCH,
    FAVORITES
}

enum class LibraryFilter {
    ALL,
    WATCHLIST,
    WATCHED
}

enum class LibrarySort {
    RECENT,
    RATING,
    YEAR,
    TITLE
}

private val FOUR_DIGIT_YEAR_REGEX = Regex("\\d{4}")

internal fun parseSortableYear(rawYear: String): Int {
    return FOUR_DIGIT_YEAR_REGEX.find(rawYear)?.value?.toIntOrNull() ?: Int.MIN_VALUE
}

internal fun parseSortableRating(rawRating: String): Double {
    return rawRating.trim().toDoubleOrNull() ?: -1.0
}

fun filterAndSortLibrary(
    movies: List<Movie>,
    filter: LibraryFilter,
    sort: LibrarySort
): List<Movie> {
    val filtered = when (filter) {
        LibraryFilter.ALL -> movies
        LibraryFilter.WATCHLIST -> movies.filter { !it.isWatched }
        LibraryFilter.WATCHED -> movies.filter { it.isWatched }
    }
    return when (sort) {
        LibrarySort.RECENT -> filtered.sortedWith(
            compareByDescending<Movie> { it.savedAt }
                .thenBy { it.title.trim().lowercase(Locale.ROOT) }
        )

        LibrarySort.RATING -> filtered.sortedWith(
            compareByDescending<Movie> { parseSortableRating(it.imdbRating) }
                .thenBy { it.title.trim().lowercase(Locale.ROOT) }
        )

        LibrarySort.YEAR -> filtered.sortedWith(
            compareByDescending<Movie> { parseSortableYear(it.year) }
                .thenBy { it.title.trim().lowercase(Locale.ROOT) }
        )

        LibrarySort.TITLE -> filtered.sortedWith(
            compareBy<Movie> { it.title.trim().lowercase(Locale.ROOT) }
                .thenBy { it.imdbID }
        )
    }
}

data class SearchUiState(
    val query: String = "",
    val displayQuery: String = "",
    val isTrending: Boolean = true,
    val filterType: String = "",
    val filterYear: String = "",
    val movies: List<Movie> = emptyList(),
    val totalResults: Int = 0,
    val currentPage: Int = 1,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val isApiKeyError: Boolean = false,
    val isDemoMode: Boolean = false,
    val activeTab: ActiveTab = ActiveTab.SEARCH
) {
    val hasActiveFilters: Boolean
        get() = filterType.isNotBlank() || filterYear.isNotBlank()

    val canLoadMore: Boolean
        get() = movies.size < totalResults && !isDemoMode && !isLoading && !isLoadingMore
}

data class MovieDetailResult(
    val movie: Movie?,
    val isFromCache: Boolean,
    val isDemo: Boolean,
    val errorMessage: String?
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MovieRepository.from(application)

    private val _uiState = MutableStateFlow(
        SearchUiState(isDemoMode = repository.isDemoMode())
    )
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val favorites: StateFlow<List<Movie>> = repository.favoriteMovies.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _libraryFilter = MutableStateFlow(LibraryFilter.ALL)
    val libraryFilter: StateFlow<LibraryFilter> = _libraryFilter.asStateFlow()

    private val _librarySort = MutableStateFlow(LibrarySort.RECENT)
    val librarySort: StateFlow<LibrarySort> = _librarySort.asStateFlow()

    val displayedFavorites: StateFlow<List<Movie>> = combine(
        favorites,
        _libraryFilter,
        _librarySort
    ) { list, filter, sort ->
        filterAndSortLibrary(list, filter, sort)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val recentSearches: StateFlow<List<String>> = repository.recentSearchHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val favoriteIds: StateFlow<Set<String>> = favorites
        .map { list -> list.mapTo(HashSet(list.size)) { it.imdbID } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet()
        )

    private val _historySuggestions = MutableStateFlow<List<String>>(emptyList())
    val historySuggestions: StateFlow<List<String>> = _historySuggestions.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private var searchJob: Job? = null
    private var loadMoreJob: Job? = null
    private var suggestionsJob: Job? = null

    init {
        loadTrending()
        queryHistorySuggestions("")
    }

    fun search(rawQuery: String, recordHistory: Boolean = true) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            loadTrending()
            return
        }

        searchJob?.cancel()
        loadMoreJob?.cancel()

        val filterType = _uiState.value.filterType
        val filterYear = _uiState.value.filterYear
        val demoMode = repository.isDemoMode()

        _uiState.update {
            it.copy(
                query = trimmed,
                displayQuery = trimmed,
                isTrending = false,
                isLoading = true,
                isLoadingMore = false,
                errorMessage = null,
                isApiKeyError = false,
                isDemoMode = demoMode,
                currentPage = 1
            )
        }

        searchJob = viewModelScope.launch {
            if (recordHistory) {
                repository.recordSearchHistory(trimmed)
                _historySuggestions.value = repository.getHistorySuggestions("")
            }

            when (
                val result = repository.searchMovies(
                    query = trimmed,
                    type = filterType,
                    year = filterYear,
                    page = 1
                )
            ) {
                is ApiResult.Success -> {
                    val page = result.data
                    _uiState.update {
                        it.copy(
                            movies = page.movies,
                            totalResults = page.totalResults,
                            currentPage = 1,
                            isLoading = false,
                            errorMessage = null,
                            isApiKeyError = false,
                            isDemoMode = page.isDemo
                        )
                    }
                }

                is ApiResult.ApiError -> {
                    _uiState.update {
                        it.copy(
                            movies = emptyList(),
                            totalResults = 0,
                            currentPage = 1,
                            isLoading = false,
                            errorMessage = result.message,
                            isApiKeyError = result.isApiKeyError,
                            isDemoMode = repository.isDemoMode()
                        )
                    }
                }

                is ApiResult.NetworkError -> {
                    _uiState.update {
                        it.copy(
                            movies = emptyList(),
                            totalResults = 0,
                            currentPage = 1,
                            isLoading = false,
                            errorMessage = result.message,
                            isApiKeyError = false,
                            isDemoMode = repository.isDemoMode()
                        )
                    }
                }
            }
        }
    }

    fun loadTrending() {
        searchJob?.cancel()
        loadMoreJob?.cancel()

        val filterType = _uiState.value.filterType
        val filterYear = _uiState.value.filterYear
        val demoMode = repository.isDemoMode()

        _uiState.update {
            it.copy(
                query = "",
                displayQuery = "",
                isTrending = true,
                isLoading = true,
                isLoadingMore = false,
                errorMessage = null,
                isApiKeyError = false,
                isDemoMode = demoMode,
                currentPage = 1
            )
        }

        searchJob = viewModelScope.launch {
            when (
                val result = repository.loadTrending(
                    type = filterType,
                    year = filterYear,
                    page = 1
                )
            ) {
                is ApiResult.Success -> {
                    val page = result.data
                    _uiState.update {
                        it.copy(
                            movies = page.movies,
                            totalResults = page.totalResults,
                            currentPage = 1,
                            isLoading = false,
                            errorMessage = null,
                            isApiKeyError = false,
                            isDemoMode = page.isDemo
                        )
                    }
                }

                is ApiResult.ApiError -> {
                    _uiState.update {
                        it.copy(
                            movies = emptyList(),
                            totalResults = 0,
                            currentPage = 1,
                            isLoading = false,
                            errorMessage = result.message,
                            isApiKeyError = result.isApiKeyError,
                            isDemoMode = repository.isDemoMode()
                        )
                    }
                }

                is ApiResult.NetworkError -> {
                    _uiState.update {
                        it.copy(
                            movies = emptyList(),
                            totalResults = 0,
                            currentPage = 1,
                            isLoading = false,
                            errorMessage = result.message,
                            isApiKeyError = false,
                            isDemoMode = repository.isDemoMode()
                        )
                    }
                }
            }
        }
    }

    fun loadNextPage() {
        val current = _uiState.value
        if (!current.canLoadMore) return

        val nextPage = current.currentPage + 1
        _uiState.update { it.copy(isLoadingMore = true) }

        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch {
            val result = if (current.isTrending || current.query.isBlank()) {
                repository.loadTrending(
                    type = current.filterType,
                    year = current.filterYear,
                    page = nextPage
                )
            } else {
                repository.searchMovies(
                    query = current.query,
                    type = current.filterType,
                    year = current.filterYear,
                    page = nextPage
                )
            }

            when (result) {
                is ApiResult.Success -> {
                    val page = result.data
                    _uiState.update { state ->
                        val merged = (state.movies + page.movies).distinctBy { it.imdbID }
                        state.copy(
                            movies = merged,
                            totalResults = maxOf(page.totalResults, merged.size),
                            currentPage = nextPage,
                            isLoadingMore = false,
                            isDemoMode = page.isDemo
                        )
                    }
                }

                is ApiResult.ApiError -> {
                    _uiState.update { it.copy(isLoadingMore = false) }
                    _toastEvents.tryEmit(result.message)
                }

                is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isLoadingMore = false) }
                    _toastEvents.tryEmit(result.message)
                }
            }
        }
    }

    fun applyFilters(type: String, year: String) {
        val normalizedType = type.trim().lowercase(Locale.ROOT).let {
            if (it == "movie" || it == "series") it else ""
        }
        val normalizedYear = year.trim()

        _uiState.update {
            it.copy(
                filterType = normalizedType,
                filterYear = normalizedYear
            )
        }

        val current = _uiState.value
        if (current.isTrending || current.query.isBlank()) {
            loadTrending()
        } else {
            search(current.query, recordHistory = false)
        }
    }

    fun resetFilters() {
        applyFilters(type = "", year = "")
    }

    fun retryLastQuery() {
        val current = _uiState.value
        if (current.isTrending || current.query.isBlank()) {
            loadTrending()
        } else {
            search(current.query, recordHistory = false)
        }
    }

    fun selectTab(tab: ActiveTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setLibraryFilter(filter: LibraryFilter) {
        _libraryFilter.value = filter
    }

    fun setLibrarySort(sort: LibrarySort) {
        _librarySort.value = sort
    }

    fun toggleFavorite(movie: Movie) {
        viewModelScope.launch {
            val isNowFavorite = repository.toggleFavorite(movie)
            if (isNowFavorite && !repository.isDemoMode() && !movie.hasCompleteDetails()) {
                launch {
                    repository.fetchAndCacheDetailsForFavorite(movie.imdbID)
                }
            }
        }
    }

    fun restoreFavorite(movie: Movie) {
        viewModelScope.launch {
            repository.restoreFavorite(movie)
        }
    }

    fun toggleWatched(movie: Movie) {
        viewModelScope.launch {
            val updated = repository.toggleWatched(movie)
            _toastEvents.tryEmit(
                if (updated.isWatched) {
                    "Marked \"${updated.title}\" as watched"
                } else {
                    "Moved \"${updated.title}\" to watchlist"
                }
            )
            if (updated.isFavorite && !repository.isDemoMode() && !updated.hasCompleteDetails()) {
                launch {
                    repository.fetchAndCacheDetailsForFavorite(updated.imdbID)
                }
            }
        }
    }

    fun setPersonalRating(movie: Movie, rating: Int) {
        viewModelScope.launch {
            val updated = repository.setPersonalRating(movie, rating)
            if (updated.isFavorite && !repository.isDemoMode() && !updated.hasCompleteDetails()) {
                launch {
                    repository.fetchAndCacheDetailsForFavorite(updated.imdbID)
                }
            }
        }
    }

    fun queryHistorySuggestions(prefix: String) {
        suggestionsJob?.cancel()
        suggestionsJob = viewModelScope.launch {
            _historySuggestions.value = repository.getHistorySuggestions(prefix)
        }
    }

    fun deleteHistoryQuery(query: String) {
        viewModelScope.launch {
            repository.deleteHistoryQuery(query)
            _historySuggestions.value = repository.getHistorySuggestions("")
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
            _historySuggestions.value = emptyList()
            _toastEvents.tryEmit("Search history cleared")
        }
    }

    fun getEffectiveApiKey(): String = repository.getEffectiveApiKey()

    fun getSavedCustomApiKey(): String = repository.getSavedCustomApiKey()

    fun saveCustomApiKey(key: String) {
        repository.saveCustomApiKey(key)
        val demoMode = repository.isDemoMode()
        _uiState.update { it.copy(isDemoMode = demoMode, isApiKeyError = false) }
        _toastEvents.tryEmit(
            if (demoMode) "Using offline Demo Mode" else "OMDb API key saved"
        )
        retryLastQuery()
    }

    fun clearCustomApiKey() {
        repository.clearCustomApiKey()
        val demoMode = repository.isDemoMode()
        _uiState.update { it.copy(isDemoMode = demoMode, isApiKeyError = false) }
        _toastEvents.tryEmit(
            if (demoMode) "Switched to offline Demo Mode" else "Custom API key cleared"
        )
        retryLastQuery()
    }

    suspend fun loadMovieDetail(imdbID: String): MovieDetailResult {
        return repository.loadMovieDetail(imdbID)
    }
}
