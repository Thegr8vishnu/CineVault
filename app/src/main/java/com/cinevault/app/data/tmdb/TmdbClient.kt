package com.cinevault.app.data.tmdb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class TmdbException(message: String) : Exception(message)

/**
 * Minimal TMDB v3 client over OkHttp + org.json (no extra serialization deps).
 * Genre ids are resolved through the cached genre lists when available; details
 * endpoints already return genre names, so search results carry ids only.
 */
class TmdbClient(private val apiKey: String) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val genreCache = mutableMapOf<String, Map<Int, String>>()

    suspend fun search(query: String, year: Int?, type: String, language: String, includeAdult: Boolean): List<TmdbSearchResult> =
        withContext(Dispatchers.IO) {
            val endpoint = if (type == "tv") "search/tv" else "search/movie"
            val yearParam = if (type == "tv") "first_air_date_year" else "year"
            val url = buildString {
                append("https://api.themoviedb.org/3/$endpoint?api_key=").append(apiKey)
                append("&query=").append(URLEncoder.encode(query, "UTF-8"))
                append("&language=").append(language)
                append("&include_adult=").append(includeAdult)
                if (year != null) append("&$yearParam=").append(year)
                append("&page=1")
            }
            val json = getJson(url)
            val arr = json.optJSONArray("results") ?: JSONArray()
            val genres = genreMap(type, language)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optInt("id", 0); if (id == 0) return@mapNotNull null
                val date = o.optString("release_date").ifBlank { o.optString("first_air_date") }
                TmdbSearchResult(
                    id = id, type = type,
                    title = o.optString("title").ifBlank { o.optString("name") },
                    year = date.takeIf { it.length >= 4 }?.take(4)?.toIntOrNull(),
                    posterPath = o.optString("poster_path").takeIf { it.isNotBlank() && it != "null" },
                    backdropPath = o.optString("backdrop_path").takeIf { it.isNotBlank() && it != "null" },
                    overview = o.optString("overview").takeIf { it.isNotBlank() },
                    voteAverage = o.optDouble("vote_average", 0.0).toFloat(),
                    releaseDate = date.takeIf { it.isNotBlank() },
                )
            }
        }

    suspend fun details(id: Int, type: String, language: String): TmdbDetails =
        withContext(Dispatchers.IO) {
            val url = "https://api.themoviedb.org/3/$type/$id?api_key=$apiKey&language=$language" +
                "&append_to_response=credits,external_ids,videos,recommendations"
            val o = getJson(url)
            val isTv = type == "tv"

            val countries = mutableListOf<String>()
            o.optJSONArray("production_countries")?.let { arr ->
                for (i in 0 until arr.length()) arr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let(countries::add)
            }
            if (countries.isEmpty()) {
                // TV details sometimes only carry origin_country codes
                o.optJSONArray("origin_country")?.let { arr ->
                    for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let(countries::add)
                }
            }

            val genres = mutableListOf<String>()
            o.optJSONArray("genres")?.let { arr ->
                for (i in 0 until arr.length()) arr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let(genres::add)
            }

            val runtime = when {
                o.has("runtime") && !o.isNull("runtime") -> o.optInt("runtime").takeIf { it > 0 }
                else -> {
                    val eps = o.optJSONArray("episode_run_time")
                    if (eps != null && eps.length() > 0) eps.optInt(0).takeIf { it > 0 } else null
                }
            }

            var certification: String? = null
            if (!isTv) {
                val rel = o.optJSONObject("release_dates")?.optJSONArray("results")
                if (rel != null) {
                    for (i in 0 until rel.length()) {
                        val country = rel.optJSONObject(i) ?: continue
                        if (country.optString("iso_3166_1") == "US") {
                            val dates = country.optJSONArray("release_dates")
                            for (j in 0 until (dates?.length() ?: 0)) {
                                val c = dates?.optJSONObject(j)?.optString("certification")
                                if (!c.isNullOrBlank()) { certification = c; break }
                            }
                            break
                        }
                    }
                }
            } else {
                val ratings = o.optJSONObject("content_ratings")?.optJSONArray("results")
                for (i in 0 until (ratings?.length() ?: 0)) {
                    val r = ratings?.optJSONObject(i) ?: continue
                    if (r.optString("iso_3166_1") == "US") {
                        certification = r.optString("rating").takeIf { it.isNotBlank() }
                        break
                    }
                }
            }

            // Cast & crew: director(s) first, then top cast, deduped
            val directors = mutableListOf<String>()
            val cast = mutableListOf<PersonLite>()
            val seenCrew = mutableSetOf<String>()
            o.optJSONObject("credits")?.optJSONArray("crew")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val c = arr.optJSONObject(i) ?: continue
                    if (c.optString("job") == "Director" && c.optString("name") !in seenCrew) {
                        directors += c.optString("name"); seenCrew += c.optString("name")
                    }
                }
            }
            if (isTv) {
                o.optJSONArray("created_by")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val c = arr.optJSONObject(i) ?: continue
                        val n = c.optString("name")
                        if (n.isNotBlank() && n !in seenCrew) { directors += n; seenCrew += n }
                    }
                }
            }
            o.optJSONObject("credits")?.optJSONArray("cast")?.let { arr ->
                for (i in 0 until minOf(arr.length(), 20)) {
                    val c = arr.optJSONObject(i) ?: continue
                    cast += PersonLite(
                        name = c.optString("name"),
                        character = c.optString("character").takeIf { it.isNotBlank() },
                        profilePath = c.optString("profile_path").takeIf { it.isNotBlank() && it != "null" },
                    )
                }
            }

            var trailerKey: String? = null
            o.optJSONObject("videos")?.optJSONArray("results")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val v = arr.optJSONObject(i) ?: continue
                    if (v.optString("site") == "YouTube" && v.optString("type") == "Trailer") {
                        trailerKey = v.optString("key").takeIf { it.isNotBlank() }; break
                    }
                }
                if (trailerKey == null) {
                    for (i in 0 until arr.length()) {
                        val v = arr.optJSONObject(i) ?: continue
                        if (v.optString("site") == "YouTube") { trailerKey = v.optString("key").takeIf { it.isNotBlank() }; break }
                    }
                }
            }

            val recs = mutableListOf<TmdbRecLite>()
            o.optJSONObject("recommendations")?.optJSONArray("results")?.let { arr ->
                for (i in 0 until minOf(arr.length(), 14)) {
                    val r = arr.optJSONObject(i) ?: continue
                    val date = r.optString("release_date").ifBlank { r.optString("first_air_date") }
                    recs += TmdbRecLite(
                        id = r.optInt("id"), type = type,
                        title = r.optString("title").ifBlank { r.optString("name") },
                        posterPath = r.optString("poster_path").takeIf { it.isNotBlank() && it != "null" },
                        year = date.takeIf { it.length >= 4 }?.take(4)?.toIntOrNull(),
                        voteAverage = r.optDouble("vote_average", 0.0).toFloat(),
                    )
                }
            }

            val imdbId = o.optJSONObject("external_ids")?.optString("imdb_id")?.takeIf { it.isNotBlank() && it != "null" }
                ?: o.optString("imdb_id").takeIf { it.isNotBlank() }

            TmdbDetails(
                id = id, type = type,
                title = o.optString("title").ifBlank { o.optString("name") },
                overview = o.optString("overview").takeIf { it.isNotBlank() },
                posterPath = o.optString("poster_path").takeIf { it.isNotBlank() && it != "null" },
                backdropPath = o.optString("backdrop_path").takeIf { it.isNotBlank() && it != "null" },
                voteAverage = o.optDouble("vote_average", 0.0).toFloat(),
                voteCount = o.optInt("vote_count"),
                releaseDate = (o.optString("release_date").ifBlank { o.optString("first_air_date") }).takeIf { it.isNotBlank() },
                countries = countries, genres = genres, runtimeMin = runtime,
                certification = certification,
                tagline = o.optString("tagline").takeIf { it.isNotBlank() },
                originalLanguage = o.optString("original_language").takeIf { it.isNotBlank() },
                status = o.optString("status").takeIf { it.isNotBlank() },
                creatorsOrDirectors = directors, cast = cast,
                imdbId = imdbId, trailerKey = trailerKey, recommendations = recs,
            )
        }

    suspend fun seasonEpisodes(showId: Int, season: Int, language: String): List<TmdbEpisode> =
        withContext(Dispatchers.IO) {
            val url = "https://api.themoviedb.org/3/tv/$showId/season/$season?api_key=$apiKey&language=$language"
            val o = runCatching { getJson(url) }.getOrNull() ?: return@withContext emptyList()
            val arr = o.optJSONArray("episodes") ?: JSONArray()
            (0 until arr.length()).mapNotNull { i ->
                val e = arr.optJSONObject(i) ?: return@mapNotNull null
                TmdbEpisode(
                    episodeNumber = e.optInt("episode_number"),
                    name = e.optString("name").takeIf { it.isNotBlank() },
                    overview = e.optString("overview").takeIf { it.isNotBlank() },
                    stillPath = e.optString("still_path").takeIf { it.isNotBlank() && it != "null" },
                    airDate = e.optString("air_date").takeIf { it.isNotBlank() },
                    runtimeMin = e.optInt("runtime").takeIf { it > 0 },
                )
            }
        }

    /** Optional OMDB lookup for a real IMDb rating (requires the user's own OMDB key). */
    suspend fun imdbRating(imdbId: String, omdbKey: String): Float? = withContext(Dispatchers.IO) {
        if (omdbKey.isBlank() || imdbId.isBlank()) return@withContext null
        val json = runCatching { getJson("https://www.omdbapi.com/?apikey=$omdbKey&i=$imdbId") }.getOrNull()
            ?: return@withContext null
        json.optString("imdbRating").takeIf { it.isNotBlank() && it != "N/A" }?.toFloatOrNull()
    }

    suspend fun validateKey(language: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            getJson("https://api.themoviedb.org/3/configuration?api_key=$apiKey&language=$language")
            true
        }.getOrDefault(false)
    }

    private suspend fun genreMap(type: String, language: String): Map<Int, String> {
        genreCache[type]?.let { return it }
        val url = "https://api.themoviedb.org/3/genre/${if (type == "tv") "tv" else "movie"}/list?api_key=$apiKey&language=$language"
        val arr = runCatching { getJson(url).optJSONArray("genres") }.getOrNull() ?: JSONArray()
        val map = mutableMapOf<Int, String>()
        for (i in 0 until arr.length()) {
            val g = arr.optJSONObject(i) ?: continue
            map[g.optInt("id")] = g.optString("name")
        }
        genreCache[type] = map
        return map
    }

    private fun getJson(url: String): JSONObject {
        val req = Request.Builder().url(url).header("Accept", "application/json").build()
        http.newCall(req).execute().use { resp ->
            val body = resp.body?.string() ?: throw TmdbException("Empty response (${resp.code})")
            if (!resp.isSuccessful) {
                val msg = runCatching { JSONObject(body).optString("status_message") }.getOrDefault("")
                throw TmdbException(if (msg.isNotBlank()) msg else "TMDB error ${resp.code}")
            }
            return JSONObject(body)
        }
    }
}
