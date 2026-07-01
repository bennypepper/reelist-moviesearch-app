package com.example.searchmovie;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

// Entity to store search history
@Entity(tableName = "search_history")
public class SearchHistory {
    @PrimaryKey(autoGenerate = true)
    private int id;
    private String query;
    private long timestamp; // Search time (for sorting)

    public SearchHistory(String query, long timestamp) {
        this.query = query;
        this.timestamp = timestamp;
    }

    // --- Getters ---
    public int getId() { return id; }
    public String getQuery() { return query; }
    public long getTimestamp() { return timestamp; }

    // --- Setters (only for Room) ---
    public void setId(int id) { this.id = id; }
    public void setQuery(String query) { this.query = query; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    // Method for dropdown display
    @Override
    public String toString() {
        return query;
    }
}