package com.cinevault.app.data.tmdb

import com.cinevault.app.data.scan.FilenameParser
import org.json.JSONArray
import org.json.JSONObject

/** Scores a TMDB search hit against the parsed file name. Higher = better. */
fun matchScore(parsedTitle: String, parsedYear: Int?, hit: TmdbSearchResult): Int {
    val base = FilenameParser.titleSimilarity(parsedTitle, hit.title)
    val yearBonus = when {
        parsedYear == null || hit.year == null -> 0
        parsedYear == hit.year -> 25
        kotlin.math.abs(parsedYear - hit.year) == 1 -> 10
        kotlin.math.abs(parsedYear - hit.year) <= 2 -> 2
        else -> -25
    }
    return (base + yearBonus).coerceIn(0, 125)
}

/** JSON <-> model helpers for the cast/recommendations columns. */
object MetaJson {
    fun castToJson(directors: List<String>, cast: List<PersonLite>): String {
        val arr = JSONArray()
        directors.forEach { d ->
            arr.put(JSONObject().put("n", d).put("c", "").put("p", "").put("dir", true))
        }
        cast.forEach { p ->
            arr.put(JSONObject().put("n", p.name).put("c", p.character ?: "").put("p", p.profilePath ?: "").put("dir", false))
        }
        return arr.toString()
    }

    fun parseCast(json: String?): List<PersonLite> {
        if (json.isNullOrBlank()) return emptyList()
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            PersonLite(
                name = o.optString("n"),
                character = o.optString("c").takeIf { it.isNotBlank() },
                profilePath = o.optString("p").takeIf { it.isNotBlank() },
                isDirector = o.optBoolean("dir", false),
            )
        }
    }

    fun recsToJson(recs: List<TmdbRecLite>): String {
        val arr = JSONArray()
        recs.forEach { r ->
            arr.put(JSONObject().put("id", r.id).put("t", r.type).put("title", r.title)
                .put("p", r.posterPath ?: "").put("y", r.year ?: 0).put("v", r.voteAverage.toDouble()))
        }
        return arr.toString()
    }

    fun parseRecs(json: String?): List<TmdbRecLite> {
        if (json.isNullOrBlank()) return emptyList()
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            TmdbRecLite(
                id = o.optInt("id"), type = o.optString("t"),
                title = o.optString("title"),
                posterPath = o.optString("p").takeIf { it.isNotBlank() },
                year = o.optInt("y").takeIf { it > 0 },
                voteAverage = o.optDouble("v", 0.0).toFloat(),
            )
        }
    }
}
