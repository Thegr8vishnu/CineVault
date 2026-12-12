package com.cinevault.app.data.repo

import android.content.Context
import com.cinevault.app.data.local.AppDatabase
import com.cinevault.app.data.local.LocalVideo
import com.cinevault.app.data.local.SeriesSummary
import com.cinevault.app.data.local.SettingsStore
import com.cinevault.app.data.scan.FilenameParser
import com.cinevault.app.data.scan.MediaScanner
import com.cinevault.app.data.tmdb.MetaJson
import com.cinevault.app.data.tmdb.TmdbClient
import com.cinevault.app.data.tmdb.matchScore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.math.abs

data class ScanProgress(val phase: String, val done: Int, val total: Int, val currentTitle: String = "")

class LibraryRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    val database: AppDatabase = AppDatabase.get(appContext)
    val dao = database.videoDao()
    val settings = SettingsStore(appContext)

    val allVideos: Flow<List<LocalVideo>> = dao.observeAll()

    private val _scanState = MutableStateFlow<ScanProgress?>(null)
    val scanState: StateFlow<ScanProgress?> = _scanState

    private val _matchState = MutableStateFlow<ScanProgress?>(null)
    val matchState: StateFlow<ScanProgress?> = _matchState

    // ---- Scanning -----------------------------------------------------------

    suspend fun scanLibrary() {
        if (_scanState.value != null) return
        try {
            _scanState.value = ScanProgress("Scanning videos…", 0, 0)
            val fromMediaStore = MediaScanner.scanMediaStore(appContext)
            val fromFolders = if (settings.folderUris.isNotEmpty())
                MediaScanner.scanFolders(appContext, settings.folderUris) else emptyList()

            // Merge by uri, prefer MediaStore rows (they carry duration/resolution)
            val merged = LinkedHashMap<String, LocalVideo>()
            fromFolders.forEach { merged[it.id] = it }
            fromMediaStore.forEach { merged[it.id] = it }

            val minBytes = settings.minFileSizeMb * 1024L * 1024L
            val filtered = merged.values.filter { v ->
                val junkFolder = v.folderPath.lowercase().split('/').any {
                    it in setOf("sample", "samples", "trailers", "trailer", "extras", "behind the scenes")
                }
                val junkName = FilenameParser.parse(v.fileName).cleanTitle.lowercase()
                !junkFolder && v.sizeBytes >= minBytes && junkName != "sample"
            }

            // Preserve existing match/user state for ids we already know
            val existing = dao.allOnce().associateBy { it.id }
            val toUpsert = filtered.map { fresh ->
                val old = existing[fresh.id]
                if (old == null) fresh else fresh.copy(
                    tmdbId = old.tmdbId, tmdbType = old.tmdbType, tmdbTitle = old.tmdbTitle,
                    overview = old.overview, posterPath = old.posterPath, backdropPath = old.backdropPath,
                    voteAverage = old.voteAverage, voteCount = old.voteCount, releaseDate = old.releaseDate,
                    country = old.country, genres = old.genres, runtimeMin = old.runtimeMin,
                    certification = old.certification, tagline = old.tagline,
                    originalLanguage = old.originalLanguage, status = old.status,
                    imdbId = old.imdbId, imdbRating = old.imdbRating, castJson = old.castJson,
                    trailerKey = old.trailerKey, episodeTitle = old.episodeTitle,
                    episodeOverview = old.episodeOverview, episodeStillPath = old.episodeStillPath,
                    episodeAirDate = old.episodeAirDate, recommendationsJson = old.recommendationsJson,
                    matchedAt = old.matchedAt, matchScore = old.matchScore, manuallyMatched = old.manuallyMatched,
                    isFavorite = old.isFavorite, inWatchlist = old.inWatchlist,
                    playPositionMs = old.playPositionMs, lastPlayedAt = old.lastPlayedAt, finished = old.finished,
                )
            }
            dao.upsertAll(toUpsert)
            if (toUpsert.isNotEmpty()) dao.deleteMissing(toUpsert.map { it.id })
            _scanState.value = ScanProgress("Scan complete", toUpsert.size, toUpsert.size)
            delay(400)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _scanState.value = ScanProgress("Scan failed: ${e.message}", 0, 0)
            delay(1200)
        } finally {
            _scanState.value = null
        }
    }

    // ---- TMDB matching ------------------------------------------------------

    private fun client(): TmdbClient? {
        val key = settings.tmdbKey.value
        return if (key.isBlank()) null else TmdbClient(key)
    }

    suspend fun matchUnmatched(forceAll: Boolean = false, onlyIds: Set<String>? = null) {
        val client = client() ?: return
        if (_matchState.value != null) return
        var targets = if (forceAll) dao.allOnce() else dao.unmatchedOnce()
        if (onlyIds != null) targets = targets.filter { it.id in onlyIds }
        targets = targets.filter { !it.manuallyMatched || forceAll }
        if (targets.isEmpty()) return

        var done = 0
        _matchState.value = ScanProgress("Matching with TMDB…", 0, targets.size)
        val lang = settings.tmdbLanguage
        val adult = settings.includeAdult
        val semaphore = Semaphore(4)

        coroutineScope {
            targets.map { video ->
                async {
                    semaphore.withPermit {
                        runCatching { matchOne(client, video, lang, adult) }
                        done++
                        _matchState.value = ScanProgress("Matching with TMDB…", done, targets.size, video.cleanTitle)
                        delay(90)
                    }
                }
            }.awaitAll()
        }
        _matchState.value = null
    }

    private suspend fun matchOne(
        client: TmdbClient, video: LocalVideo, language: String, adult: Boolean,
    ) {
        val preferTv = video.isTvGuess || video.episode != null
        val typesToTry = if (preferTv) listOf("tv", "movie") else listOf("movie", "tv")

        var bestId: Int? = null; var bestType: String? = null; var bestScore = -1
        for (type in typesToTry) {
            val hits = runCatching {
                client.search(video.cleanTitle, video.parsedYear, type, language, adult)
            }.getOrDefault(emptyList())
            for (hit in hits) {
                val s = matchScore(video.cleanTitle, video.parsedYear, hit)
                if (s > bestScore) { bestScore = s; bestId = hit.id; bestType = type }
            }
            // A confident hit in the preferred type wins; only fall through if weak.
            if (bestScore >= 85) break
        }
        // Require a reasonably confident title match before attaching metadata,
        // so we never label a file with a stranger's poster.
        if (bestId == null || bestType == null || bestScore < 55) return

        applyDetails(client, video, bestId, bestType, bestScore, manual = false)
    }

    suspend fun applyManuallyMatched(videoId: String, tmdbId: Int, type: String) {
        val client = client() ?: return
        val video = dao.byId(videoId) ?: return
        applyDetails(client, video, tmdbId, type, 100, manual = true)
    }

    suspend fun rematch(videoId: String) {
        val client = client() ?: return
        val video = dao.byId(videoId) ?: return
        matchOne(client, video.copy(tmdbId = null, manuallyMatched = false), settings.tmdbLanguage, settings.includeAdult)
    }

    private suspend fun applyDetails(
        client: TmdbClient, video: LocalVideo, tmdbId: Int, type: String, score: Int, manual: Boolean,
    ) {
        val lang = settings.tmdbLanguage
        val d = runCatching { client.details(tmdbId, type, lang) }.getOrNull() ?: return

        // Episode specifics for TV files
        var epTitle = video.episodeTitle; var epOverview = video.episodeOverview
        var epStill = video.episodeStillPath; var epDate = video.episodeAirDate
        if (type == "tv" && video.episode != null) {
            val eps = runCatching { client.seasonEpisodes(tmdbId, video.season ?: 1, lang) }.getOrDefault(emptyList())
            eps.firstOrNull { it.episodeNumber == video.episode }?.let { ep ->
                epTitle = ep.name; epOverview = ep.overview; epStill = ep.stillPath; epDate = ep.airDate
            }
        }

        val imdbRating = d.imdbId?.let { client.imdbRatingSafe(it) }

        dao.upsert(
            video.copy(
                tmdbId = d.id, tmdbType = d.type, tmdbTitle = d.title,
                overview = d.overview, posterPath = d.posterPath, backdropPath = d.backdropPath,
                voteAverage = d.voteAverage, voteCount = d.voteCount, releaseDate = d.releaseDate,
                country = d.countries.joinToString(", ").takeIf { it.isNotBlank() },
                genres = d.genres.joinToString(", ").takeIf { it.isNotBlank() },
                runtimeMin = d.runtimeMin, certification = d.certification,
                tagline = d.tagline, originalLanguage = d.originalLanguage, status = d.status,
                imdbId = d.imdbId, imdbRating = imdbRating,
                castJson = MetaJson.castToJson(d.creatorsOrDirectors, d.cast),
                trailerKey = d.trailerKey,
                episodeTitle = epTitle, episodeOverview = epOverview,
                episodeStillPath = epStill, episodeAirDate = epDate,
                recommendationsJson = MetaJson.recsToJson(d.recommendations),
                matchedAt = System.currentTimeMillis(), matchScore = score,
                manuallyMatched = manual,
            )
        )
    }

    private suspend fun TmdbClient.imdbRatingSafe(imdbId: String): Float? =
        runCatching { imdbRating(imdbId, settings.omdbKey.value) }.getOrNull()

    /** Refresh episode info for every local episode of a matched show (used when opening a series). */
    suspend fun refreshEpisodes(tmdbId: Int) {
        val client = client() ?: return
        val siblings = dao.byTmdb(tmdbId, "tv")
        val bySeason = siblings.filter { it.episode != null }.groupBy { it.season ?: 1 }
        for ((season, eps) in bySeason) {
            val fetched = runCatching { client.seasonEpisodes(tmdbId, season, settings.tmdbLanguage) }
                .getOrDefault(emptyList())
            if (fetched.isEmpty()) continue
            val byNum = fetched.associateBy { it.episodeNumber }
            for (ep in eps) {
                val info = byNum[ep.episode] ?: continue
                dao.upsert(ep.copy(
                    episodeTitle = info.name, episodeOverview = info.overview,
                    episodeStillPath = info.stillPath, episodeAirDate = info.airDate,
                ))
            }
        }
    }

    // ---- User state ---------------------------------------------------------

    suspend fun setFavorite(id: String, v: Boolean) = dao.setFavorite(id, v)
    suspend fun setWatchlist(id: String, v: Boolean) = dao.setWatchlist(id, v)
    suspend fun setProgress(id: String, posMs: Long, durationMs: Long) {
        val finished = durationMs > 0 && posMs.toFloat() / durationMs > 0.95f
        dao.setProgress(id, if (finished) durationMs else posMs, System.currentTimeMillis(), finished)
    }
    suspend fun resetProgress(id: String) = dao.resetProgress(id)

    suspend fun clearAllMetadata() {
        val all = dao.allOnce()
        dao.upsertAll(all.map {
            it.copy(
                tmdbId = null, tmdbType = null, tmdbTitle = null, overview = null,
                posterPath = null, backdropPath = null, voteAverage = 0f, voteCount = 0,
                releaseDate = null, country = null, genres = null, runtimeMin = null,
                certification = null, tagline = null, originalLanguage = null, status = null,
                imdbId = null, imdbRating = null, castJson = null, trailerKey = null,
                episodeTitle = null, episodeOverview = null, episodeStillPath = null,
                episodeAirDate = null, recommendationsJson = null, matchedAt = 0,
                matchScore = 0, manuallyMatched = false,
            )
        })
    }

    companion object {
        @Volatile private var instance: LibraryRepository? = null
        fun get(context: Context): LibraryRepository =
            instance ?: synchronized(this) {
                instance ?: LibraryRepository(context).also { instance = it }
            }
    }
}

/** Group episode rows into series cards (matched shows group by tmdbId, unmatched by clean title). */
fun groupIntoSeries(videos: List<LocalVideo>): List<SeriesSummary> {
    val tv = videos.filter { it.isTv && (it.episode != null || it.tmdbType == "tv" || it.isTvGuess) }
    return tv.groupBy { v ->
        if (v.tmdbId != null && v.tmdbType == "tv") "tmdb:${v.tmdbId}"
        else "title:${FilenameParser.normalize(v.cleanTitle)}"
    }.map { (key, eps) ->
        val sorted = eps.sortedWith(compareBy({ it.season ?: 1 }, { it.episode ?: Int.MAX_VALUE }))
        val head = sorted.firstOrNull { it.isMatched } ?: sorted.first()
        SeriesSummary(
            key = key,
            title = head.displayTitle,
            posterPath = head.posterPath,
            backdropPath = head.backdropPath,
            voteAverage = head.voteAverage,
            year = head.year,
            overview = head.overview,
            episodes = sorted,
            tmdbId = head.tmdbId,
        )
    }.sortedBy { it.title.lowercase() }
}

fun yearDiff(a: Int?, b: Int?): Int = if (a == null || b == null) 99 else abs(a - b)
