package com.example.searchmovie;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.squareup.picasso.Picasso;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MovieDetailDialog extends BottomSheetDialogFragment {

    public static final String TAG = "MovieDetailDialog";
    private static final String ARG_IMDB_ID = "imdb_id";

    private String imdbID;
    private MovieRepository repository;
    private Handler mainHandler;
    private ExecutorService executorService;

    private TextView tvTitle, tvRuntime, tvGenre, tvRating, tvPlot, tvActors, tvDirector, tvStatus;
    private ImageView ivPoster;
    private MaterialButton btnFavorite;
    private MaterialButton btnShare;

    // Current Movie object being displayed, for Favorite operations
    private Movie currentMovie;

    public static MovieDetailDialog newInstance(String imdbID) {
        MovieDetailDialog fragment = new MovieDetailDialog();
        Bundle args = new Bundle();
        args.putString(ARG_IMDB_ID, imdbID);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            imdbID = getArguments().getString(ARG_IMDB_ID);
        }

        repository = new MovieRepository(requireActivity().getApplication());
        mainHandler = new Handler(Looper.getMainLooper());
        executorService = Executors.newSingleThreadExecutor();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.dialog_movie_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Initialize Views
        ivPoster = view.findViewById(R.id.ivDialogPoster);
        tvTitle = view.findViewById(R.id.tvDialogTitle);
        tvRuntime = view.findViewById(R.id.tvDialogRuntime);
        tvGenre = view.findViewById(R.id.tvDialogGenre);
        tvRating = view.findViewById(R.id.tvDialogRating);
        tvPlot = view.findViewById(R.id.tvDialogPlot);
        tvActors = view.findViewById(R.id.tvDialogActors);
        tvDirector = view.findViewById(R.id.tvDialogDirector);
        tvStatus = view.findViewById(R.id.tvDialogStatus);
        btnFavorite = view.findViewById(R.id.btnAddToFavorite);
        btnShare = view.findViewById(R.id.btnShare);

        // Load movie details
        loadMovieDetails();

        // Setup Button Listeners
        btnShare.setOnClickListener(v -> shareMovie());
        btnFavorite.setOnClickListener(v -> toggleFavorite());
    }

    private void loadMovieDetails() {
        tvStatus.setVisibility(View.VISIBLE);
        tvStatus.setText("Loading movie details...");

        executorService.execute(() -> {
            // 1. Cek Cache Lokal (movie_cache table)
            Movie cachedMovie = repository.getMovieById(imdbID);

            if (cachedMovie != null && cachedMovie.getPlot() != null && !cachedMovie.getPlot().equals("N/A")) {
                // CACHE HIT: Complete data exists in SQLite
                mainHandler.post(() -> displayMovie(cachedMovie, true));
            } else {
                // CACHE MISS: Fetch from API
                Movie freshMovie = repository.fetchMovieDetailsFromApi(imdbID);

                mainHandler.post(() -> {
                    if (freshMovie != null) {
                        // Preserve favorite status if it exists locally
                        if (cachedMovie != null) {
                            freshMovie.setFavorite(cachedMovie.isFavorite());
                        }
                        // Save to Cache (update/replace)
                        repository.insertMovie(freshMovie);
                        displayMovie(freshMovie, false);
                    } else {
                        tvStatus.setText("Failed to retrieve movie details from API.");
                        // If cachedMovie only has basic data (from search API), display it as is
                        if (cachedMovie != null) {
                            displayMovie(cachedMovie, true); // Display partial data
                        }
                    }
                });
            }
        });
    }

    // Display data on UI
    private void displayMovie(Movie movie, boolean isCached) {
        currentMovie = movie; // Save for Favorite operation

        tvTitle.setText(movie.getTitle());
        
        // Build subtitle details (Year | Runtime | Rated)
        StringBuilder subBuilder = new StringBuilder(movie.getYear());
        if (movie.getRuntime() != null && !movie.getRuntime().equals("N/A")) {
            subBuilder.append("  |  ").append(movie.getRuntime());
        }
        if (movie.getRated() != null && !movie.getRated().equals("N/A")) {
            subBuilder.append("  |  ").append(movie.getRated());
        }
        tvRuntime.setText(subBuilder.toString());
        
        tvGenre.setText(movie.getGenre());
        tvRating.setText(movie.getImdbRating() + " / 10");
        tvPlot.setText(movie.getPlot());
        tvActors.setText(movie.getActors());
        tvDirector.setText(movie.getDirector());

        // Display cache/online status
        tvStatus.setText(isCached ? "Loaded from Cache (Offline Ready)" : "Loaded from API");
        
        // Load Poster
        if (movie.getPosterUrl() != null && !movie.getPosterUrl().equals("N/A") && !movie.getPosterUrl().isEmpty()) {
            Picasso.get().load(movie.getPosterUrl()).into(ivPoster);
        } else {
            ivPoster.setImageResource(android.R.drawable.ic_menu_gallery);
        }

        // Update favorite button
        updateFavoriteButton(movie.isFavorite());
    }

    // Toggle movie favorite status
    private void toggleFavorite() {
        if (currentMovie == null) return;

        boolean newStatus = !currentMovie.isFavorite();
        currentMovie.setFavorite(newStatus);

        // Update in database (this will also update the cache)
        repository.insertMovie(currentMovie);

        updateFavoriteButton(newStatus);
        Toast.makeText(getContext(),
                newStatus ? currentMovie.getTitle() + " added to Favorites!" : currentMovie.getTitle() + " removed from Favorites.",
                Toast.LENGTH_SHORT).show();
    }

    private void updateFavoriteButton(boolean isFavorite) {
        if (isFavorite) {
            btnFavorite.setText("Remove Favorite");
            btnFavorite.setIcon(getResources().getDrawable(R.drawable.ic_heart_filled));
            btnFavorite.setBackgroundColor(getResources().getColor(R.color.color_red_soft));
            btnFavorite.setTextColor(getResources().getColor(R.color.color_red));
            btnFavorite.setIconTint(android.content.res.ColorStateList.valueOf(getResources().getColor(R.color.color_red)));
        } else {
            btnFavorite.setText("Add to Favorites");
            btnFavorite.setIcon(getResources().getDrawable(R.drawable.ic_heart_outline));
            btnFavorite.setBackgroundColor(getResources().getColor(R.color.color_red));
            btnFavorite.setTextColor(getResources().getColor(R.color.white));
            btnFavorite.setIconTint(android.content.res.ColorStateList.valueOf(getResources().getColor(R.color.white)));
        }
    }

    private void shareMovie() {
        if (currentMovie == null) return;
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, currentMovie.getTitle());
        shareIntent.putExtra(Intent.EXTRA_TEXT, "Check out this movie: " + currentMovie.getTitle() + "\n\n" + currentMovie.getPlot());
        startActivity(Intent.createChooser(shareIntent, "Share movie details"));
    }
}