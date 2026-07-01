package com.example.searchmovie;

import android.app.Application;
import android.os.AsyncTask;

import androidx.lifecycle.LiveData;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;

public class MovieRepository {

    private final String API_KEY = "YOUR_API_KEY"; // Ganti dengan key Anda jika berbeda
    private MovieDao movieDao;

    public MovieRepository(Application application) {
        AppDatabase db = AppDatabase.getDatabase(application);
        movieDao = db.movieDao();
    }

    // --- Operasi Database (Async Task) ---

    // Insert/Update Movie (Cache/Favorite status)
    public void insertMovie(Movie movie) {
        AppDatabase.databaseWriteExecutor.execute(() -> movieDao.insertMovie(movie));
    }

    // Retrieve a single movie (to check cache)
    public Movie getMovieById(String imdbID) {
        // Since this is called synchronously on a background thread (executor), AsyncTask is not needed
        return movieDao.getMovieById(imdbID);
    }

    // Retrieve all favorite movies (for FavoritesActivity)
    public LiveData<List<Movie>> getFavoriteMovies() {
        return movieDao.getFavoriteMovies();
    }

    // Insert History
    public void insertHistory(SearchHistory history) {
        // Ensure no duplicate queries
        new InsertHistoryAsyncTask(movieDao).execute(history);
    }

    private static class InsertHistoryAsyncTask extends AsyncTask<SearchHistory, Void, Void> {
        private MovieDao dao;
        private InsertHistoryAsyncTask(MovieDao dao) { this.dao = dao; }

        @Override
        protected Void doInBackground(SearchHistory... histories) {
            // Check if query already exists
            SearchHistory existing = dao.getHistoryByQuery(histories[0].getQuery());
            if (existing != null) {
                // If it already exists, update its timestamp
                existing.setTimestamp(System.currentTimeMillis());
                dao.insertHistory(existing);
            } else {
                // If it doesn't exist, insert the new one
                dao.insertHistory(histories[0]);
            }
            return null;
        }
    }

    // Retrieve history suggestions (called from UI thread via Autocomplete Filter)
    public List<SearchHistory> getHistorySuggestions(String query) {
        return movieDao.getHistorySuggestions(query);
    }

    // --- API Operations (Network) ---

    // Call detail API
    public Movie fetchMovieDetailsFromApi(String imdbID) {
        HttpURLConnection connection = null;
        BufferedReader reader = null;
        String urlString = "https://www.omdbapi.com/?i=" + imdbID + "&r=json&apikey=" + API_KEY;
        StringBuilder response = new StringBuilder();

        try {
            URL url = new URL(urlString);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");

            if (connection.getResponseCode() == HttpURLConnection.HTTP_OK) {
                reader = new BufferedReader(new InputStreamReader(connection.getInputStream()));
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }

                JSONObject jsonObject = new JSONObject(response.toString());

                // Parse Movie Detail
                if (jsonObject.getString("Response").equals("True")) {
                    return new Movie(
                            jsonObject.getString("imdbID"),
                            jsonObject.getString("Title"),
                            jsonObject.getString("Year"),
                            jsonObject.getString("Poster"),
                            jsonObject.optString("Type", "movie"),
                            jsonObject.getString("Rated"),
                            jsonObject.getString("Released"),
                            jsonObject.getString("Runtime"),
                            jsonObject.getString("Genre"),
                            jsonObject.getString("Director"),
                            jsonObject.getString("Writer"),
                            jsonObject.getString("Actors"),
                            jsonObject.getString("Plot"),
                            jsonObject.getString("imdbRating"),
                            false // Default to not favorite when first fetched
                    );
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
            if (reader != null) {
                try { reader.close(); } catch (Exception ignored) {}
            }
        }
        return null;
    }
}