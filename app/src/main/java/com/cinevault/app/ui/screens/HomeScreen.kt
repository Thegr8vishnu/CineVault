package com.cinevault.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cinevault.app.LibraryFilter
import com.cinevault.app.data.local.LocalVideo
import com.cinevault.app.data.local.SeriesSummary
import com.cinevault.app.data.repo.LibraryRepository
import com.cinevault.app.data.scan.FilenameParser
import com.cinevault.app.data.repo.ScanProgress
import com.cinevault.app.data.repo.groupIntoSeries
import com.cinevault.app.ui.components.EmptyState
import com.cinevault.app.ui.components.HorizontalPosterRow
import com.cinevault.app.ui.components.PosterImage
import com.cinevault.app.ui.components.SectionHeader
import com.cinevault.app.ui.components.SeriesPosterCard
import com.cinevault.app.ui.components.VideoPosterCard
import com.cinevault.app.ui.theme.Accent
import com.cinevault.app.ui.theme.Bg
import com.cinevault.app.ui.theme.Star
import com.cinevault.app.ui.theme.Surface2
import com.cinevault.app.ui.theme.TextSec
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    videos: List<LocalVideo>,
    repo: LibraryRepository,
    scanState: ScanProgress?,
    matchState: ScanProgress?,
    onOpenVideo: (LocalVideo) -> Unit,
    onPlay: (LocalVideo) -> Unit,
    onSearch: () -> Unit,
    onOpenLibrary: (LibraryFilter) -> Unit,
    onOpenSettings: () -> Unit,
    onRescan: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var libraryMenuOpen by remember { mutableStateOf(false) }
    val tmdbKeyValue by repo.settings.tmdbKey.collectAsState()
    val hasTmdbKey = tmdbKeyValue.isNotBlank()
    var bannerDismissed by remember { mutableStateOf(repo.settings.bannerDismissedAtLeastOnce) }

    val movies = remember(videos) { videos.filter { !it.isTv } }
    val series = remember(videos) { if (repo.settings.groupEpisodes) groupIntoSeries(videos) else emptyList() }
    val tvEpisodes = remember(videos) { videos.filter { it.isTv } }
    val continueWatching = remember(videos) {
        videos.filter { it.isContinueWatching }.sortedByDescending { it.lastPlayedAt }
    }
    val recentlyAdded = remember(videos) { videos.sortedByDescending { it.dateAddedSec }.take(20) }
    // Home rows collapse TV episodes into one series card (VidHub behaviour):
    // hero and Recently Added show the show once, not once per episode.
    val recentDisplay = remember(videos, repo.settings.groupEpisodes) {
        if (!repo.settings.groupEpisodes) {
            recentlyAdded.map { HomeDisplayItem.Video(it) }
        } else {
            val seriesByKey = groupIntoSeries(videos).associateBy { it.key }
            val seen = mutableSetOf<String>()
            val out = mutableListOf<HomeDisplayItem>()
            for (v in recentlyAdded) {
                if (out.size >= 20) break
                if (v.isTv) {
                    val k = seriesKeyOf(v)
                    if (!seen.add(k)) continue
                    val summary = seriesByKey[k]
                    if (summary != null) out += HomeDisplayItem.Series(summary)
                    else out += HomeDisplayItem.Video(v)
                } else {
                    out += HomeDisplayItem.Video(v)
                }
            }
            out
        }
    }
    val favorites = remember(videos) { videos.filter { it.isFavorite } }
    val unmatchedCount = remember(videos) { videos.count { !it.isMatched } }
    val heroItems = remember(videos) {
        fun deduped(list: List<LocalVideo>): List<LocalVideo> =
            list.distinctBy { v -> if (v.isTv) seriesKeyOf(v) else v.id }
        val withBackdrop = videos.filter { it.isMatched && !it.backdropPath.isNullOrBlank() }
            .sortedWith(compareByDescending<LocalVideo> { it.voteAverage }.thenByDescending { it.dateAddedSec })
        deduped(withBackdrop).take(8).ifEmpty {
            deduped(videos.filter { it.isMatched }.sortedByDescending { it.voteAverage }).take(8)
        }
    }

    Box(Modifier.fillMaxSize().background(Bg)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // ---- Hero ----
            Box(Modifier.fillMaxWidth().height(560.dp)) {
                if (heroItems.isNotEmpty()) {
                    HeroCarousel(heroItems, onOpenVideo, onPlay)
                } else {
                    // Unmatched / empty hero: branded gradient with counts
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(listOf(Color(0xFF1B2B22), Bg))
                        )
                    )
                    Column(
                        Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Accent, modifier = Modifier.size(56.dp))
                        Text("Your videos, beautifully organised", style = MaterialTheme.typography.titleLarge)
                        Text(
                            if (videos.isEmpty()) "No videos found yet. Rescan or add a folder in Settings."
                            else if (!hasTmdbKey) "Add your free TMDB API key in Settings to fetch posters, plots and cast."
                            else "Matching titles with TMDB…",
                            color = TextSec, style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                // Top bar (over hero)
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Library selector pill (VidHub-style): logo + current library name.
                    Box {
                        Row(
                            Modifier.clip(RoundedCornerShape(28.dp)).background(Color.Black.copy(alpha = 0.45f))
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(28.dp))
                                .clickable { libraryMenuOpen = true }
                                .padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                Modifier.size(36.dp).clip(CircleShape).background(Color(0xFF101714)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Accent, modifier = Modifier.size(22.dp))
                            }
                            Text("Files", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                        }
                        DropdownMenu(expanded = libraryMenuOpen, onDismissRequest = { libraryMenuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Rescan Files") },
                                trailingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null, tint = TextSec) },
                                onClick = { libraryMenuOpen = false; onRescan() },
                            )
                            DropdownMenuItem(
                                text = { Text("Edit Media Center") },
                                trailingIcon = { Icon(Icons.Filled.Settings, contentDescription = null, tint = TextSec) },
                                onClick = { libraryMenuOpen = false; onOpenSettings() },
                            )
                            DropdownMenuItem(
                                text = { Text("Files") },
                                trailingIcon = { Icon(Icons.Filled.Check, contentDescription = "Current library", tint = Accent) },
                                onClick = { libraryMenuOpen = false; onOpenLibrary(LibraryFilter.ALL) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircleIconButton(Icons.Filled.Search, "Search") { onSearch() }
                        Box {
                            CircleIconButton(Icons.Filled.MoreVert, "More") { menuOpen = true }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Rescan library") },
                                    leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                                    onClick = { menuOpen = false; onRescan() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Settings") },
                                    onClick = { menuOpen = false; onOpenSettings() },
                                )
                            }
                        }
                    }
                }
            }

            // ---- Scan / match progress ----
            val progress = scanState ?: matchState
            if (progress != null) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(progress.phase, style = MaterialTheme.typography.bodySmall, color = Accent)
                        if (progress.total > 0) Text("${progress.done}/${progress.total}", style = MaterialTheme.typography.bodySmall, color = TextSec)
                    }
                    if (progress.currentTitle.isNotBlank()) {
                        Text(progress.currentTitle, style = MaterialTheme.typography.bodySmall, color = TextSec, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { if (progress.total > 0) progress.done.toFloat() / progress.total else 0f },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                        color = Accent, trackColor = Surface2,
                    )
                }
            }

            // ---- TMDB key banner ----
            if (!hasTmdbKey && !bannerDismissed && videos.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(14.dp)).background(Surface2)
                        .clickable { onOpenSettings() }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Fetch posters & plots from TMDB", fontWeight = FontWeight.SemiBold)
                        Text("Add your free API key in Settings — matching is automatic.", style = MaterialTheme.typography.bodySmall, color = TextSec)
                    }
                    Text("Add key ›", color = Accent, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Dismiss", color = TextSec, fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp).clickable {
                        bannerDismissed = true; repo.settings.bannerDismissedAtLeastOnce = true
                    },
                )
            }

            if (videos.isEmpty()) {
                EmptyState("No videos found", "Check Settings → Folders, or lower the minimum file size, then Rescan.")
            } else {
                if (continueWatching.isNotEmpty()) {
                    SectionHeader("Continue Watching", continueWatching.size) { onOpenLibrary(LibraryFilter.CONTINUE) }
                    HorizontalPosterRow(items = continueWatching, key = { it.id }) { v ->
                        VideoPosterCard(v, Modifier.width(118.dp)) { onOpenVideo(v) }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                SectionHeader("Recently Added", recentDisplay.size) { onOpenLibrary(LibraryFilter.ALL) }
                HorizontalPosterRow(items = recentDisplay, key = { it.key }) { item ->
                    when (item) {
                        is HomeDisplayItem.Video -> VideoPosterCard(item.video, Modifier.width(118.dp)) { onOpenVideo(item.video) }
                        is HomeDisplayItem.Series -> SeriesPosterCard(item.series, Modifier.width(118.dp)) { onOpenVideo(item.series.firstEpisode) }
                    }
                }

                if (movies.isNotEmpty()) {
                    SectionHeader("Movies", movies.size) { onOpenLibrary(LibraryFilter.MOVIES) }
                    HorizontalPosterRow(items = movies.take(20), key = { it.id }) { v ->
                        VideoPosterCard(v, Modifier.width(118.dp)) { onOpenVideo(v) }
                    }
                }

                if (series.isNotEmpty()) {
                    SectionHeader("TV Shows", series.size) { onOpenLibrary(LibraryFilter.TV) }
                    HorizontalPosterRow(items = series.take(20), key = { "s:${it.key}" }) { s ->
                        SeriesPosterCard(s, Modifier.width(118.dp)) { onOpenVideo(s.firstEpisode) }
                    }
                } else if (tvEpisodes.isNotEmpty()) {
                    SectionHeader("TV Shows", tvEpisodes.size) { onOpenLibrary(LibraryFilter.TV) }
                    HorizontalPosterRow(items = tvEpisodes.take(20), key = { it.id }) { v ->
                        VideoPosterCard(v, Modifier.width(118.dp)) { onOpenVideo(v) }
                    }
                }

                if (favorites.isNotEmpty()) {
                    SectionHeader("Favorites", favorites.size) { onOpenLibrary(LibraryFilter.FAVORITES) }
                    HorizontalPosterRow(items = favorites.take(20), key = { it.id }) { v ->
                        VideoPosterCard(v, Modifier.width(118.dp)) { onOpenVideo(v) }
                    }
                }

                if (unmatchedCount > 0 && hasTmdbKey) {
                    SectionHeader("Needs Matching", unmatchedCount) { onOpenLibrary(LibraryFilter.UNMATCHED) }
                    HorizontalPosterRow(items = videos.filter { !it.isMatched }.take(20), key = { it.id }) { v ->
                        VideoPosterCard(v, Modifier.width(118.dp)) { onOpenVideo(v) }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CircleIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun HeroCarousel(items: List<LocalVideo>, onOpenVideo: (LocalVideo) -> Unit, onPlay: (LocalVideo) -> Unit) {
    val pagerState = rememberPagerState(initialPage = 0) { items.size }
    LaunchedEffect(items.size) {
        while (true) {
            delay(6000)
            val next = (pagerState.currentPage + 1) % items.size
            pagerState.animateScrollToPage(next)
        }
    }
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val v = items[page]
            Box(Modifier.fillMaxSize()) {
                AsyncImage(
                    model = v.backdropUrl ?: v.posterUrl,
                    contentDescription = v.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.05f),
                                Color.Black.copy(alpha = 0.0f),
                                Bg.copy(alpha = 0.55f),
                                Bg,
                            ),
                            startY = 300f, endY = 1600f,
                        )
                    )
                )
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .clickable { onOpenVideo(v) }
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        v.displayTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    ) {
                        if (v.voteAverage > 0f) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = Star, modifier = Modifier.size(16.dp))
                            Text("%.1f".format(v.voteAverage), fontWeight = FontWeight.Bold, color = Color.White)
                            Text("|", color = Color.White.copy(alpha = 0.6f))
                        }
                        v.year?.let { Text(it.toString(), color = Color.White) }
                        val country = v.country?.split(",")?.firstOrNull()?.trim()
                        if (!country.isNullOrBlank()) {
                            Text("|", color = Color.White.copy(alpha = 0.6f))
                            Text(country, color = Color.White)
                        }
                        if (!v.genres.isNullOrBlank()) {
                            Text("|", color = Color.White.copy(alpha = 0.6f))
                            Text(v.genres!!.take(48), color = Color.White, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (!v.overview.isNullOrBlank()) {
                        Text(
                            "「${v.displayTitle}」  ${v.overview}",
                            color = Color.White.copy(alpha = 0.92f),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        v.imdbRating?.takeIf { it > 0 }?.let { r ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(
                                    Modifier.clip(RoundedCornerShape(4.dp)).background(Star).padding(horizontal = 5.dp, vertical = 2.dp)
                                ) { Text("IMDb", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold) }
                                Text("%.1f".format(r), color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (v.voteAverage > 0f) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = Star, modifier = Modifier.size(16.dp))
                                Text("%.1f".format(v.voteAverage), color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text("TMDB", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
        // Dots
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items.indices.forEach { i ->
                val selected = pagerState.currentPage == i
                Box(
                    Modifier.height(6.dp)
                        .width(if (selected) 18.dp else 6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (selected) Color.White else Color.White.copy(alpha = 0.4f))
                )
            }
        }
    }
}

/** Stable grouping key for a show: TMDB id when matched, normalised title otherwise. */
private fun seriesKeyOf(v: LocalVideo): String =
    if (v.tmdbId != null && v.tmdbType == "tv") "tmdb:${v.tmdbId}"
    else "title:${FilenameParser.normalize(v.cleanTitle)}"

private sealed interface HomeDisplayItem {
    val key: String
    data class Video(val video: LocalVideo) : HomeDisplayItem { override val key: String get() = "v:${video.id}" }
    data class Series(val series: SeriesSummary) : HomeDisplayItem { override val key: String get() = "s:${series.key}" }
}

