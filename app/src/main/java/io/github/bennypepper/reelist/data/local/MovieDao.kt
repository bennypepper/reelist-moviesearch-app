package io.github.bennypepper.reelist.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MovieDao {

    @Query("SELECT * FROM movie_cache WHERE isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    fun getFavoriteMovies(): Flow<List<Movie>>

    @Query("SELECT * FROM movie_cache WHERE imdbID = :imdbID LIMIT 1")
    suspend fun getMovieById(imdbID: String): Movie?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovie(movie: Movie)

    @Query(
        "SELECT * FROM search_history WHERE query LIKE :prefix || '%' ESCAPE '\\' " +
            "ORDER BY timestamp DESC LIMIT 10"
    )
    suspend fun getHistorySuggestions(prefix: String): List<SearchHistory>

    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT 10")
    suspend fun getRecentHistory(): List<SearchHistory>

    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT 8")
    fun getRecentHistoryFlow(): Flow<List<SearchHistory>>

    @Query("SELECT * FROM search_history WHERE query = :query COLLATE NOCASE LIMIT 1")
    suspend fun getHistoryByQuery(query: String): SearchHistory?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(history: SearchHistory)

    @Query("DELETE FROM search_history WHERE query = :query COLLATE NOCASE")
    suspend fun deleteHistoryByQuery(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearHistory()
}
