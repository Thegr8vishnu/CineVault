package com.cinevault.app.data.tmdb

data class TmdbSearchResult(
    val id: Int,
    val type: String,                 // movie | tv
    val title: String,
    val year: Int?,
    val posterPath: String?,
    val backdropPath: String?,
    val overview: String?,
    val voteAverage: Float,
    val releaseDate: String?,
) {
    val posterUrl: String? get() = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }
}

data class PersonLite(
    val name: String,
    val character: String?,           // null for crew (director)
    val profilePath: String?,
    val isDirector: Boolean = false,
) {
    val profileUrl: String? get() = profilePath?.let { "https://image.tmdb.org/t/p/w185$it" }
}

data class TmdbRecLite(
    val id: Int,
    val type: String,
    val title: String,
    val posterPath: String?,
    val year: Int?,
    val voteAverage: Float,
) {
    val posterUrl: String? get() = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }
}

data class TmdbEpisode(
    val episodeNumber: Int,
    val name: String?,
    val overview: String?,
    val stillPath: String?,
    val airDate: String?,
    val runtimeMin: Int?,
)

data class TmdbDetails(
    val id: Int,
    val type: String,
    val title: String,
    val overview: String?,
    val posterPath: String?,
    val backdropPath: String?,
    val voteAverage: Float,
    val voteCount: Int,
    val releaseDate: String?,
    val countries: List<String>,
    val genres: List<String>,
    val runtimeMin: Int?,
    val certification: String?,
    val tagline: String?,
    val originalLanguage: String?,
    val status: String?,
    val creatorsOrDirectors: List<String>,
    val cast: List<PersonLite>,
    val imdbId: String?,
    val trailerKey: String?,
    val recommendations: List<TmdbRecLite>,
)
