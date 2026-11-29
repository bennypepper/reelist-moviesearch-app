package io.github.bennypepper.reelist.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Locale

@Entity(tableName = "movie_cache")
data class Movie(
    @PrimaryKey
    val imdbID: String,
    val title: String,
    val year: String,
    val posterUrl: String = "N/A",
    val type: String = "movie",
    val rated: String = "N/A",
    val released: String = "N/A",
    val runtime: String = "N/A",
    val genre: String = "N/A",
    val director: String = "N/A",
    val writer: String = "N/A",
    val actors: String = "N/A",
    val plot: String = "N/A",
    val imdbRating: String = "N/A",
    val isFavorite: Boolean = false
)

private fun String.isUnavailable(): Boolean {
    val trimmed = trim()
    return trimmed.isEmpty() || trimmed.equals("N/A", ignoreCase = true)
}

fun Movie.hasCompleteDetails(): Boolean {
    return listOf(plot, director, actors, genre, runtime, rated, released)
        .any { !it.isUnavailable() }
}

fun Movie.normalizedPosterUrl(): String? {
    val trimmed = posterUrl.trim()
    if (trimmed.isUnavailable()) return null
    return when {
        trimmed.startsWith("https://", ignoreCase = true) -> trimmed
        trimmed.startsWith("http://", ignoreCase = true) -> "https://${trimmed.substring(7)}"
        else -> null
    }
}

fun Movie.displayInitials(): String {
    val words = title.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
    if (words.isEmpty()) return "?"
    return if (words.size == 1) {
        words[0].take(2).uppercase(Locale.ROOT)
    } else {
        "${words[0].first()}${words[1].first()}".uppercase(Locale.ROOT)
    }
}

fun Movie.hasValidRating(): Boolean {
    val trimmed = imdbRating.trim()
    if (trimmed.isUnavailable()) return false
    return trimmed.toDoubleOrNull() != null
}

fun Movie.displayType(): String {
    val normalized = type.trim().lowercase(Locale.ROOT)
    return when {
        normalized.isEmpty() -> "MOVIE"
        else -> normalized.uppercase(Locale.ROOT)
    }
}
