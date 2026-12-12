package com.cinevault.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One row per local video file. TMDB metadata is copied onto the row once matched,
 * so the library renders instantly from Room and works fully offline after a match.
 */
@Entity(tableName = "videos")
data class LocalVideo(
    @PrimaryKey val id: String,              // stable id: content uri string or SAF document uri
    val uriString: String,
    val fileName: String,
    val folderPath: String,                  // display folder (parent name/path)
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int = 0,
    val height: Int = 0,
    val dateAddedSec: Long = 0,
    val mimeType: String = "",

    // Parsed from the file name
    val cleanTitle: String,
    val parsedYear: Int? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val isTvGuess: Boolean = false,

    // TMDB match (null until matched)
    val tmdbId: Int? = null,
    val tmdbType: String? = null,            // "movie" | "tv"
    val tmdbTitle: String? = null,
    val overview: String? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val voteAverage: Float = 0f,
    val voteCount: Int = 0,
    val releaseDate: String? = null,
    val country: String? = null,             // csv, display names
    val genres: String? = null,              // csv
    val runtimeMin: Int? = null,
    val certification: String? = null,
    val tagline: String? = null,
    val originalLanguage: String? = null,
    val status: String? = null,
    val imdbId: String? = null,
    val imdbRating: Float? = null,
    val castJson: String? = null,            // JSONArray string, see TmdbModels.PersonLite
    val trailerKey: String? = null,          // YouTube key
    val episodeTitle: String? = null,
    val episodeOverview: String? = null,
    val episodeStillPath: String? = null,
    val episodeAirDate: String? = null,
    val recommendationsJson: String? = null, // JSONArray string of TmdbRecLite
    val matchedAt: Long = 0,
    val matchScore: Int = 0,
    val manuallyMatched: Boolean = false,

    // User state
    val isFavorite: Boolean = false,
    val inWatchlist: Boolean = false,
    val playPositionMs: Long = 0,
    val lastPlayedAt: Long = 0,
    val finished: Boolean = false,
) {
    val displayTitle: String get() = tmdbTitle?.takeIf { it.isNotBlank() } ?: cleanTitle
    val isMatched: Boolean get() = tmdbId != null
    val isTv: Boolean get() = tmdbType == "tv" || (tmdbType == null && isTvGuess)
    val year: Int?
        get() = releaseDate?.take(4)?.toIntOrNull() ?: parsedYear
    val progress: Float
        get() = if (durationMs > 0) (playPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val isContinueWatching: Boolean get() = !finished && playPositionMs > 10_000 && progress in 0.02f..0.95f
    val posterUrl: String? get() = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }
    val backdropUrl: String? get() = backdropPath?.let { "https://image.tmdb.org/t/p/w1280$it" }
}

/** A TV-series level summary derived by grouping episode rows (not persisted). */
data class SeriesSummary(
    val key: String,
    val title: String,
    val posterPath: String?,
    val backdropPath: String?,
    val voteAverage: Float,
    val year: Int?,
    val overview: String?,
    val episodes: List<LocalVideo>,
    val tmdbId: Int?,
) {
    val posterUrl: String? get() = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }
    val firstEpisode: LocalVideo get() = episodes.minWithOrNull(
        compareBy({ it.season ?: 1 }, { it.episode ?: 1 })
    ) ?: episodes.first()
}
