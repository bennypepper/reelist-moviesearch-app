package com.example.searchmovie;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.squareup.picasso.Picasso;

import org.json.JSONException; // Import JSONException
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DetailActivity extends AppCompatActivity {
    private final String API_KEY = "YOUR_API_KEY";
    private TextView tvDetailTitle, tvDetailGeneralInfo, tvDetailGenre, tvDetailDirector,
            tvDetailWriter, tvDetailActors, tvDetailPlot, tvDetailRating, tvDetailAwards, tvDetailStatus;
    private ImageView ivDetailPoster;
    private Button btnBack;
    private ExecutorService executorService;
    private Handler mainHandler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_detail);

        // Inisialisasi Views
        tvDetailTitle = findViewById(R.id.tvDetailTitle);
        tvDetailGeneralInfo = findViewById(R.id.tvDetailGeneralInfo);
        tvDetailGenre = findViewById(R.id.tvDetailGenre);
        tvDetailDirector = findViewById(R.id.tvDetailDirector);
        tvDetailWriter = findViewById(R.id.tvDetailWriter);
        tvDetailActors = findViewById(R.id.tvDetailActors);
        tvDetailPlot = findViewById(R.id.tvDetailPlot);
        tvDetailRating = findViewById(R.id.tvDetailRating);
        tvDetailAwards = findViewById(R.id.tvDetailAwards);
        tvDetailStatus = findViewById(R.id.tvDetailStatus);
        ivDetailPoster = findViewById(R.id.ivDetailPoster);
        btnBack = findViewById(R.id.btnBack);

        executorService = Executors.newSingleThreadExecutor();
        mainHandler = new Handler(Looper.getMainLooper());

        // Back Button Listener: Close this activity
        btnBack.setOnClickListener(v -> finish());

        // Get IMDb ID from Intent
        if (getIntent().hasExtra("IMDB_ID")) {
            String imdbID = getIntent().getStringExtra("IMDB_ID");
            fetchMovieDetails(imdbID);
        } else {
            Toast.makeText(this, "IMDb ID not found!", Toast.LENGTH_LONG).show();
            tvDetailStatus.setText("Error: IMDb ID not found.");
        }
    }

    private void fetchMovieDetails(String id) {
        tvDetailStatus.setText("Loading movie details...");
        executorService.execute(() -> {
            String urlString = "https://www.omdbapi.com/?i=" + id + "&r=json&apikey=" + API_KEY;
            String jsonResponse = executeNetworkCall(urlString);
            parseJsonAndDisplay(jsonResponse);
        });
    }

    private String executeNetworkCall(String urlString) {
        HttpURLConnection connection = null;
        BufferedReader reader = null;
        StringBuilder response = new StringBuilder();

        try {
            URL url = new URL(urlString);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.connect();

            if (connection.getResponseCode() == HttpURLConnection.HTTP_OK) {
                reader = new BufferedReader(new InputStreamReader(connection.getInputStream()));
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
                return response.toString();
            } else {
                return null;
            }
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private void parseJsonAndDisplay(String jsonString) {
        if (jsonString == null) {
            mainHandler.post(() -> tvDetailStatus.setText("Connection failed or empty response."));
            return;
        }

        try {
            JSONObject jsonObject = new JSONObject(jsonString);

            // Move all UI processing logic to mainHandler.post()
            mainHandler.post(() -> {
                try {
                    // All getString() calls must be inside this try block
                    String responseStatus = jsonObject.getString("Response");

                    if (responseStatus.equals("True")) {
                        // Extract data
                        String title = jsonObject.getString("Title");
                        String year = jsonObject.getString("Year");
                        String runtime = jsonObject.getString("Runtime");
                        String rated = jsonObject.getString("Rated");
                        String genre = jsonObject.getString("Genre");
                        String director = jsonObject.getString("Director");
                        String writer = jsonObject.getString("Writer");
                        String actors = jsonObject.getString("Actors");
                        String plot = jsonObject.getString("Plot");
                        String imdbRating = jsonObject.getString("imdbRating");
                        String awards = jsonObject.getString("Awards");
                        String poster = jsonObject.getString("Poster");

                        // Update UI
                        tvDetailTitle.setText(title);
                        tvDetailGeneralInfo.setText(year + " | " + runtime + " | " + rated);
                        tvDetailGenre.setText(genre);
                        tvDetailDirector.setText("Director: " + director);
                        tvDetailWriter.setText("Writer: " + writer);
                        tvDetailActors.setText(actors);
                        tvDetailPlot.setText(plot);
                        tvDetailRating.setText("IMDb Rating: " + imdbRating + "/10");
                        tvDetailAwards.setText("Awards: " + awards);
                        tvDetailStatus.setText("");

                        // Load Poster Image using Picasso
                        if (!poster.equals("N/A") && !poster.isEmpty()) {
                            Picasso.get().load(poster).placeholder(R.drawable.ic_launcher_foreground).into(ivDetailPoster);
                        } else {
                            ivDetailPoster.setImageResource(android.R.drawable.ic_menu_gallery);
                        }

                    } else {
                        // FIX: Handle JSONException when trying to get "Error"
                        String error = jsonObject.getString("Error");
                        tvDetailStatus.setText("OMDb Error: " + error);
                    }
                } catch (JSONException e) {
                    // Catch block to handle parsing error/missing key inside mainHandler
                    tvDetailStatus.setText("Failed to parse JSON data: " + e.getMessage());
                    e.printStackTrace();
                }
            });
        } catch (JSONException e) {
            // Error during initial JSON parsing outside mainHandler.post()
            mainHandler.post(() -> tvDetailStatus.setText("Failed to parse server response: " + e.getMessage()));
            e.printStackTrace();
        }
    }
}