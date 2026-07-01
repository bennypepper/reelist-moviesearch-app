package com.example.searchmovie;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

// Entity for Movie Cache and Favorite Movies
@Entity(tableName = "movie_cache")
public class Movie {
    // Used as the primary key for detail lookup and caching
    @PrimaryKey
    @NonNull
    private String imdbID;

    // Basic Data (From Search API)
    private String title;
    private String year;
    private String posterUrl;
    private String type; // Content type: movie, series, etc.

    // Complete Data (From Detail API - For Cache)
    private String rated;
    private String released;
    private String runtime;
    private String genre;
    private String director;
    private String writer;
    private String actors;
    private String plot;
    private String imdbRating;
    private boolean isFavorite; // Field to mark whether this movie is a favorite

    // Constructor for Room
    public Movie(@NonNull String imdbID, String title, String year, String posterUrl, String type, String rated, String released, String runtime, String genre, String director, String writer, String actors, String plot, String imdbRating, boolean isFavorite) {
        this.imdbID = imdbID;
        this.title = title;
        this.year = year;
        this.posterUrl = posterUrl;
        this.type = type;
        this.rated = rated;
        this.released = released;
        this.runtime = runtime;
        this.genre = genre;
        this.director = director;
        this.writer = writer;
        this.actors = actors;
        this.plot = plot;
        this.imdbRating = imdbRating;
        this.isFavorite = isFavorite;
    }

    // IGNORE constructor for basic data from Search API
    @Ignore
    public Movie(@NonNull String imdbID, String title, String year, String posterUrl) {
        this.imdbID = imdbID;
        this.title = title;
        this.year = year;
        this.posterUrl = posterUrl;
        this.type = "movie"; // Default fallback
        this.isFavorite = false;
        // Set other details to null/default
        this.rated = "N/A";
        this.released = "N/A";
        this.runtime = "N/A";
        this.genre = "N/A";
        this.director = "N/A";
        this.writer = "N/A";
        this.actors = "N/A";
        this.plot = "N/A";
        this.imdbRating = "N/A";
    }

    // --- Getters ---
    public String getImdbID() { return imdbID; }
    public String getTitle() { return title; }
    public String getYear() { return year; }
    public String getPosterUrl() { return posterUrl; }
    public String getType() { return type; }
    public String getRated() { return rated; }
    public String getReleased() { return released; }
    public String getRuntime() { return runtime; }
    public String getGenre() { return genre; }
    public String getDirector() { return director; }
    public String getWriter() { return writer; }
    public String getActors() { return actors; }
    public String getPlot() { return plot; }
    public String getImdbRating() { return imdbRating; }
    public boolean isFavorite() { return isFavorite; }

    // --- Setters ---
    public void setImdbID(String imdbID) { this.imdbID = imdbID; }
    public void setTitle(String title) { this.title = title; }
    public void setYear(String year) { this.year = year; }
    public void setPosterUrl(String posterUrl) { this.posterUrl = posterUrl; }
    public void setType(String type) { this.type = type; }
    public void setRated(String rated) { this.rated = rated; }
    public void setReleased(String released) { this.released = released; }
    public void setRuntime(String runtime) { this.runtime = runtime; }
    public void setGenre(String genre) { this.genre = genre; }
    public void setDirector(String director) { this.director = director; }
    public void setWriter(String writer) { this.writer = writer; }
    public void setActors(String actors) { this.actors = actors; }
    public void setPlot(String plot) { this.plot = plot; }
    public void setImdbRating(String imdbRating) { this.imdbRating = imdbRating; }
    public void setFavorite(boolean favorite) { isFavorite = favorite; }
}