package com.example.searchmovie;

// MovieSuggestion.java
public class MovieSuggestion {
    private String title;
    private String year;
    private String imdbID;
    private String type; // Using Type because Genre is not available in the /?s= response
    private String posterUrl; // Poster URL

    public MovieSuggestion(String title, String year, String imdbID, String type, String posterUrl) {
        this.title = title;
        this.year = year;
        this.imdbID = imdbID;
        this.type = type;
        this.posterUrl = posterUrl;
    }

    // Getters
    public String getTitle() { return title; }
    public String getYear() { return year; }
    public String getImdbID() { return imdbID; }
    public String getType() { return type; }
    public String getPosterUrl() { return posterUrl; }

    // Override toString() to control display in dropdown
    // Format to display in dropdown: "Movie Title (Year) [Type]"
    @Override
    public String toString() {
        return title + " (" + year + ") [" + type + "]";
    }
}