package com.example.searchmovie;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Observer;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class FavoritesActivity extends AppCompatActivity implements MovieAdapter.OnMovieClickListener {

    private MovieRepository repository;
    private MovieAdapter adapter;
    private RecyclerView rvFavorites;
    private TextView tvNoFavorites;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_favorites);

        rvFavorites = findViewById(R.id.rvFavorites);
        tvNoFavorites = findViewById(R.id.tvNoFavorites);
        repository = new MovieRepository(getApplication());

        setupRecyclerView();
        loadFavorites();
    }

    private void setupRecyclerView() {
        rvFavorites.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MovieAdapter();
        adapter.setOnMovieClickListener(this);
        rvFavorites.setAdapter(adapter);
    }

    private void loadFavorites() {
        // Use LiveData to get real-time updates from SQLite
        repository.getFavoriteMovies().observe(this, new Observer<List<Movie>>() {
            @Override
            public void onChanged(List<Movie> movies) {
                adapter.setMovies(movies);
                // Dynamic UI: Display message if there are no favorites
                if (movies == null || movies.isEmpty()) {
                    tvNoFavorites.setVisibility(View.VISIBLE);
                    rvFavorites.setVisibility(View.GONE);
                } else {
                    tvNoFavorites.setVisibility(View.GONE);
                    rvFavorites.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    // When a movie in Favorites is clicked, open the BottomSheet Dialog (data loaded from SQLite)
    @Override
    public void onMovieClick(Movie movie) {
        MovieDetailDialog dialog = MovieDetailDialog.newInstance(movie.getImdbID());
        dialog.show(getSupportFragmentManager(), MovieDetailDialog.TAG);
        // Since the data is already in SQLite, the dialog will load from the cache
    }
}