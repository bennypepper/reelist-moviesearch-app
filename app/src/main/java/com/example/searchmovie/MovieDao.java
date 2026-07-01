package com.example.searchmovie;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface MovieDao {

    // --- CACHE & FAVORITE OPERATIONS (MOVIE) ---

    // Save movie data (used for cache or favorite)
    // OnConflictStrategy.REPLACE: If imdbID already exists, overwrite old data (to update cache/favorite status)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertMovie(Movie movie);

    // Retrieve a single movie (to check cache)
    @Query("SELECT * FROM movie_cache WHERE imdbID = :imdbID")
    Movie getMovieById(String imdbID);

    // Retrieve all favorite movies (for FavoritesActivity)
    @Query("SELECT * FROM movie_cache WHERE isFavorite = 1 ORDER BY title ASC")
    LiveData<List<Movie>> getFavoriteMovies();

    // Update movie favorite status
    @Update
    void updateMovie(Movie movie);


    // --- SEARCH HISTORY OPERATIONS ---

    // Save new search history
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertHistory(SearchHistory history);

    // Retrieve 10 most recent search histories starting with query
    @Query("SELECT * FROM search_history WHERE query LIKE :query || '%' ORDER BY timestamp DESC LIMIT 10")
    List<SearchHistory> getHistorySuggestions(String query);

    // Check if query already exists
    @Query("SELECT * FROM search_history WHERE query = :query LIMIT 1")
    SearchHistory getHistoryByQuery(String query);
}