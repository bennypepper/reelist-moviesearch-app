package com.example.searchmovie;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements MovieAdapter.OnMovieClickListener {

    private final String API_KEY = "YOUR_API_KEY";

    private final String[] MOVIE_TEMPLATES = {
            "Avatar", "Batman", "Harry Potter", "Spider-man", "Avengers",
            "Sherlock Holmes", "The Hobbit", "Toy Story", "Iron Man", "Frozen"
    };

    // UI Components
    private AutoCompleteTextView actvMovieTitle;
    private View btnFilter;
    private View viewFilterBadge;
    private TextView tvStatus, tvToolbarTitle, tvFilterStatus;
    private View tvNoFavorites;
    private RecyclerView rvMovies, rvFavorites;
    private BottomNavigationView bottomNavigation;
    private LinearLayout layoutSearch, layoutFavorites;
    private ImageView btnBackNative;
    private View btnThemeToggle;
    private ImageView ivThemeIcon;

    // Filter State
    private String filterType = ""; // "", "movie", "series"
    private String filterYear = ""; // "" or specific year like "2023"

    // Logic Components
    private MovieAdapter searchAdapter;
    private MovieAdapter favoritesAdapter;
    private MovieRepository repository;
    private ExecutorService executorService;
    private Handler mainHandler;
    private Handler debounceHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;
    private boolean isDarkMode = false;
    private SharedPreferences sharedPreferences;

    // Set of active favorite imdbIDs to synchronize UI state
    private Set<String> favoriteIds = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        sharedPreferences = getSharedPreferences("AppSettings", MODE_PRIVATE);
        isDarkMode = sharedPreferences.getBoolean("DarkMode", false);
        setAppTheme(isDarkMode);

        initViews();

        repository = new MovieRepository(getApplication());
        executorService = Executors.newSingleThreadExecutor();
        mainHandler = new Handler(Looper.getMainLooper());

        setupSearchRecyclerView();
        setupFavoritesRecyclerView();
        setupAutocomplete();
        setupBottomNavigation();
        setupToolbarActions();
        setupFilterAction(); // Setup Filter

        actvMovieTitle.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                    (event != null && event.getAction() == KeyEvent.ACTION_DOWN && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                actvMovieTitle.dismissDropDown();
                hideKeyboard();
                String query = actvMovieTitle.getText().toString().trim();
                if (!query.isEmpty()) {
                    repository.insertHistory(new SearchHistory(query, System.currentTimeMillis()));
                    searchMovies(query);
                }
                return true;
            }
            return false;
        });

        observeFavorites();

        // Load default trending movies on startup
        showTrending();
    }

    private void initViews() {
        actvMovieTitle = findViewById(R.id.actvMovieTitle);
        btnFilter = findViewById(R.id.btnFilter);
        viewFilterBadge = findViewById(R.id.viewFilterBadge);
        tvStatus = findViewById(R.id.tvStatus);
        tvFilterStatus = findViewById(R.id.tvFilterStatus);
        tvToolbarTitle = findViewById(R.id.tvToolbarTitle);
        tvNoFavorites = findViewById(R.id.tvNoFavorites);
        rvMovies = findViewById(R.id.rvMovies);
        rvFavorites = findViewById(R.id.rvFavorites);
        bottomNavigation = findViewById(R.id.bottomNavigation);
        layoutSearch = findViewById(R.id.layoutSearch);
        layoutFavorites = findViewById(R.id.layoutFavorites);
        btnBackNative = findViewById(R.id.btnBackNative);
        btnThemeToggle = findViewById(R.id.btnThemeToggle);
        ivThemeIcon = findViewById(R.id.ivThemeIcon);

        // Update theme icon source on startup
        if (ivThemeIcon != null) {
            ivThemeIcon.setImageResource(isDarkMode ? R.drawable.ic_sun : R.drawable.ic_moon);
        }
    }

    private void showTrending() {
        String randomQuery = MOVIE_TEMPLATES[new java.util.Random().nextInt(MOVIE_TEMPLATES.length)];
        if (tvFilterStatus != null) {
            tvFilterStatus.setText("Trending: " + randomQuery);
        }
        actvMovieTitle.setHint("Search movies (e.g. " + randomQuery + ")...");
        searchMovies(randomQuery);
    }

    // --- New Filter Logic ---
    private void setupFilterAction() {
        if (btnFilter != null) {
            btnFilter.setOnClickListener(v -> showFilterDialog());
        }
    }

    private void showFilterDialog() {
        BottomSheetDialog filterDialog = new BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_search_filter, null);
        filterDialog.setContentView(view);

        RadioGroup rgType = view.findViewById(R.id.rgType);
        EditText etYear = view.findViewById(R.id.etYear);
        Button btnApply = view.findViewById(R.id.btnApplyFilter);
        Button btnReset = view.findViewById(R.id.btnResetFilter);

        // Set current filter status to dialog
        if (filterType.equals("movie")) rgType.check(R.id.rbMovie);
        else if (filterType.equals("series")) rgType.check(R.id.rbSeries);
        else rgType.check(R.id.rbAll);

        etYear.setText(filterYear);

        if (btnReset != null) {
            btnReset.setOnClickListener(v -> {
                rgType.check(R.id.rbAll);
                etYear.setText("");
            });
        }

        btnApply.setOnClickListener(v -> {
            // Ambil nilai dari dialog
            int selectedId = rgType.getCheckedRadioButtonId();
            if (selectedId == R.id.rbMovie) filterType = "movie";
            else if (selectedId == R.id.rbSeries) filterType = "series";
            else filterType = "";

            filterYear = etYear.getText().toString().trim();

            updateFilterStatusUI();
            filterDialog.dismiss();

            // Refresh search if query is not empty
            String currentQuery = actvMovieTitle.getText().toString().trim();
            if (!currentQuery.isEmpty()) {
                searchMovies(currentQuery);
            }
        });

        filterDialog.show();
    }

    private void updateFilterStatusUI() {
        boolean hasFilter = !filterType.isEmpty() || !filterYear.isEmpty();
        if (viewFilterBadge != null) {
            viewFilterBadge.setVisibility(hasFilter ? View.VISIBLE : View.GONE);
        }

        if (!hasFilter) {
            tvFilterStatus.setText("Trending now");
        } else {
            String status = "Filter: ";
            if (!filterType.isEmpty()) status += (filterType.equals("movie") ? "Movies" : "Series");
            if (!filterType.isEmpty() && !filterYear.isEmpty()) status += " + ";
            if (!filterYear.isEmpty()) status += "Year " + filterYear;
            tvFilterStatus.setText(status);
        }
    }

    private void setupSearchRecyclerView() {
        rvMovies.setLayoutManager(new GridLayoutManager(this, 2));
        searchAdapter = new MovieAdapter();
        searchAdapter.setListView(false);
        searchAdapter.setOnMovieClickListener(this);
        searchAdapter.setOnFavoriteClickListener(movie -> toggleFavoriteQuick(movie));
        rvMovies.setAdapter(searchAdapter);
    }

    private void setupFavoritesRecyclerView() {
        rvFavorites.setLayoutManager(new LinearLayoutManager(this));
        favoritesAdapter = new MovieAdapter();
        favoritesAdapter.setListView(true);
        favoritesAdapter.setOnMovieClickListener(this);
        favoritesAdapter.setOnFavoriteClickListener(movie -> toggleFavoriteQuick(movie));
        rvFavorites.setAdapter(favoritesAdapter);
    }

    private void toggleFavoriteQuick(Movie movie) {
        executorService.execute(() -> {
            Movie dbMovie = repository.getMovieById(movie.getImdbID());
            if (dbMovie != null) {
                boolean newStatus = !dbMovie.isFavorite();
                dbMovie.setFavorite(newStatus);
                repository.insertMovie(dbMovie);

                mainHandler.post(() -> {
                    Toast.makeText(MainActivity.this,
                            newStatus ? dbMovie.getTitle() + " added to Favorites!" : dbMovie.getTitle() + " removed from Favorites.",
                            Toast.LENGTH_SHORT).show();
                });
            } else {
                movie.setFavorite(true);
                repository.insertMovie(movie);

                mainHandler.post(() -> {
                    Toast.makeText(MainActivity.this,
                            movie.getTitle() + " added to Favorites!",
                            Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void setupBottomNavigation() {
        bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_search) {
                layoutSearch.setVisibility(View.VISIBLE);
                layoutFavorites.setVisibility(View.GONE);
                tvToolbarTitle.setText("Reelist");
                return true;
            } else if (itemId == R.id.nav_favorites) {
                layoutSearch.setVisibility(View.GONE);
                layoutFavorites.setVisibility(View.VISIBLE);
                tvToolbarTitle.setText("Favorites");
                return true;
            }
            return false;
        });
    }

    private void setupToolbarActions() {
        btnBackNative.setOnClickListener(v -> {
            if (layoutFavorites.getVisibility() == View.VISIBLE) {
                bottomNavigation.setSelectedItemId(R.id.nav_search);
            } else {
                actvMovieTitle.setText("");
                showTrending(); // Show trending when search is cleared
                if (viewFilterBadge != null) viewFilterBadge.setVisibility(View.GONE);
                filterType = "";
                filterYear = "";
            }
        });

        btnThemeToggle.setOnClickListener(v -> {
            isDarkMode = !isDarkMode;
            sharedPreferences.edit().putBoolean("DarkMode", isDarkMode).apply();
            setAppTheme(isDarkMode);
        });
    }

    private void setAppTheme(boolean dark) {
        if (dark) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        }
    }

    private void observeFavorites() {
        repository.getFavoriteMovies().observe(this, movies -> {
            favoritesAdapter.setMovies(movies);
            
            favoriteIds.clear();
            if (movies != null) {
                for (Movie m : movies) {
                    favoriteIds.add(m.getImdbID());
                }
            }
            searchAdapter.setFavoriteIds(favoriteIds);
            favoritesAdapter.setFavoriteIds(favoriteIds);

            if (movies == null || movies.isEmpty()) {
                tvNoFavorites.setVisibility(View.VISIBLE);
                rvFavorites.setVisibility(View.GONE);
            } else {
                tvNoFavorites.setVisibility(View.GONE);
                rvFavorites.setVisibility(View.VISIBLE);
            }
        });
    }

    private void setupAutocomplete() {
        actvMovieTitle.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                debounceHandler.removeCallbacks(searchRunnable);
            }
            @Override
            public void afterTextChanged(final Editable s) {
                if (s.length() >= 1) {
                    searchRunnable = () -> fetchHistorySuggestions(s.toString());
                    debounceHandler.postDelayed(searchRunnable, 300);
                }
            }
        });
    }

    private void fetchHistorySuggestions(String query) {
        new FetchHistoryTask(this, repository, query).execute();
    }

    private static class FetchHistoryTask extends AsyncTask<Void, Void, List<SearchHistory>> {
        private MainActivity activity;
        private MovieRepository repository;
        private String query;

        FetchHistoryTask(MainActivity activity, MovieRepository repository, String query) {
            this.activity = activity;
            this.repository = repository;
            this.query = query;
        }

        @Override
        protected List<SearchHistory> doInBackground(Void... voids) {
            return repository.getHistorySuggestions(query);
        }

        @Override
        protected void onPostExecute(List<SearchHistory> histories) {
            if (activity.actvMovieTitle != null && activity.actvMovieTitle.isAttachedToWindow() && histories != null) {
                ArrayAdapter<SearchHistory> adapter = new ArrayAdapter<>(
                        activity,
                        android.R.layout.simple_dropdown_item_1line,
                        histories
                );
                activity.actvMovieTitle.setAdapter(adapter);
                if (!histories.isEmpty()) {
                    activity.actvMovieTitle.showDropDown();
                }
            }
        }
    }

    public void searchMovies(String title) {
        searchAdapter.setMovies(new ArrayList<>());

        executorService.execute(() -> {
            // Encode spaces to URL friendly characters (e.g. %20)
            String encodedTitle = title.replace(" ", "%20");
            StringBuilder urlBuilder = new StringBuilder("https://www.omdbapi.com/?s=" + encodedTitle);
            urlBuilder.append("&r=json&apikey=").append(API_KEY);

            if (!filterType.isEmpty()) {
                urlBuilder.append("&type=").append(filterType);
            }
            if (!filterYear.isEmpty()) {
                urlBuilder.append("&y=").append(filterYear);
            }

            String jsonResponse = executeNetworkCall(urlBuilder.toString());
            List<Movie> parsedMovies = parseJsonToMovieList(jsonResponse);
            
            // Resolve local cache details (like ratings and exact type)
            if (parsedMovies != null) {
                for (Movie m : parsedMovies) {
                    Movie cached = repository.getMovieById(m.getImdbID());
                    if (cached != null) {
                        m.setImdbRating(cached.getImdbRating());
                        m.setType(cached.getType());
                    }
                }
            }

            mainHandler.post(() -> {
                if (parsedMovies == null) {
                    Toast.makeText(MainActivity.this, "Connection failed. Please check your internet connection.", Toast.LENGTH_SHORT).show();
                    searchAdapter.setMovies(new ArrayList<>());
                } else if (parsedMovies.isEmpty()) {
                    Toast.makeText(MainActivity.this, "No movies found matching your query.", Toast.LENGTH_SHORT).show();
                    searchAdapter.setMovies(new ArrayList<>());
                } else {
                    searchAdapter.setMovies(parsedMovies);
                    tvFilterStatus.setText("Search results");
                }
            });
        });
    }

    private List<Movie> parseJsonToMovieList(String jsonString) {
        if (jsonString == null) return null;
        List<Movie> list = new ArrayList<>();
        try {
            JSONObject jsonObject = new JSONObject(jsonString);
            if (jsonObject.getString("Response").equals("True")) {
                JSONArray searchArray = jsonObject.getJSONArray("Search");
                for (int i = 0; i < searchArray.length(); i++) {
                    JSONObject movieJson = searchArray.getJSONObject(i);
                    Movie movie = new Movie(
                            movieJson.getString("imdbID"),
                            movieJson.getString("Title"),
                            movieJson.getString("Year"),
                            movieJson.optString("Poster", "N/A")
                    );
                    movie.setType(movieJson.optString("Type", "movie"));
                    list.add(movie);
                }
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return list;
    }

    public String executeNetworkCall(String urlString) {
        HttpURLConnection connection = null;
        BufferedReader reader = null;
        StringBuilder response = new StringBuilder();
        try {
            URL url = new URL(urlString);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            if (connection.getResponseCode() == HttpURLConnection.HTTP_OK) {
                reader = new BufferedReader(new InputStreamReader(connection.getInputStream()));
                String line;
                while ((line = reader.readLine()) != null) response.append(line);
                return response.toString();
            }
        } catch (Exception e) { e.printStackTrace(); }
        finally {
            if (connection != null) connection.disconnect();
            if (reader != null) try { reader.close(); } catch (Exception ignored) {}
        }
        return null;
    }

    @Override
    public void onMovieClick(Movie movie) {
        MovieDetailDialog dialog = MovieDetailDialog.newInstance(movie.getImdbID());
        dialog.show(getSupportFragmentManager(), MovieDetailDialog.TAG);
    }

    private void hideKeyboard() {
        View view = this.getCurrentFocus();
        if (view != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }
}