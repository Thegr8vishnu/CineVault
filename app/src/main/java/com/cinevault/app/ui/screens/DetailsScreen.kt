package com.cinevault.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cinevault.app.LibraryFilter
import com.cinevault.app.data.local.LocalVideo
import com.cinevault.app.data.repo.LibraryRepository
import com.cinevault.app.data.tmdb.MetaJson
import com.cinevault.app.data.tmdb.PersonLite
import com.cinevault.app.data.tmdb.TmdbClient
import com.cinevault.app.data.tmdb.TmdbDetails
import com.cinevault.app.data.tmdb.TmdbRecLite
import com.cinevault.app.ui.components.PosterImage
import com.cinevault.app.ui.components.RatingsRow
import com.cinevault.app.ui.theme.Accent
import com.cinevault.app.ui.theme.Bg
import com.cinevault.app.ui.theme.Star
import com.cinevault.app.ui.theme.Surface1
import com.cinevault.app.ui.theme.Surface2
import com.cinevault.app.ui.theme.TextSec
import com.cinevault.app.util.Formatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsScreen(
    repo: LibraryRepository,
    video: LocalVideo,
    allVideos: List<LocalVideo>,
    onBack: () -> Unit,
    onPlay: (LocalVideo) -> Unit,
    onOpenVideo: (LocalVideo) -> Unit,
    onOpenLibrary: (LibraryFilter) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    var showManualMatch by remember { mutableStateOf(false) }
    var showOnlineRec by remember { mutableStateOf<TmdbRecLite?>(null) }
    var working by remember { mutableStateOf(false) }
    val tmdbKey by repo.settings.tmdbKey.collectAsState()
    val hasKey = tmdbKey.isNotBlank()

    val siblings = remember(allVideos, video.tmdbId, video.cleanTitle) {
        if (video.tmdbId != null && video.tmdbType == "tv")
            allVideos.filter { it.tmdbId == video.tmdbId && it.tmdbType == "tv" }
        else if (video.isTv)
            allVideos.filter { it.isTv && it.cleanTitle == video.cleanTitle }
        else emptyList()
    }
    var selectedSeason by remember(video.id) { mutableStateOf(video.season ?: siblings.mapNotNull { it.season }.minOrNull() ?: 1) }
    LaunchedEffect(video.tmdbId) {
        if (video.tmdbType == "tv" && video.tmdbId != null) repo.refreshEpisodes(video.tmdbId)
    }

    val cast = remember(video.castJson) { MetaJson.parseCast(video.castJson) }
    val recs = remember(video.recommendationsJson) { MetaJson.parseRecs(video.recommendationsJson) }
    val genres = video.genres?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
    val isEpisode = video.episode != null
    val synopsis = (if (isEpisode) video.episodeOverview else null)?.takeIf { it.isNotBlank() } ?: video.overview
    val seasons = siblings.mapNotNull { it.season }.distinct().sorted()
    val seasonEpisodes = siblings.filter { (it.season ?: 1) == selectedSeason }
        .sortedBy { it.episode ?: Int.MAX_VALUE }

    Column(
        Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState())
    ) {
        // ---------- Header ----------
        Box(Modifier.fillMaxWidth().height(470.dp)) {
            val backdrop = video.backdropUrl ?: video.posterUrl
            if (!backdrop.isNullOrBlank()) {
                AsyncImage(
                    model = backdrop, contentDescription = video.displayTitle,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                )
            } else {
                PosterImage(null, video.uriString, video.displayTitle, Modifier.fillMaxSize())
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Transparent, Bg.copy(alpha = 0.35f), Bg),
                        startY = 200f, endY = 1400f,
                    )
                )
            )
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(28.dp))
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "More", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Rematch with TMDB") },
                            leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                            onClick = {
                                menuOpen = false; working = true
                                scope.launch { repo.rematch(video.id); working = false }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Fix match…") },
                            leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null) },
                            onClick = { menuOpen = false; showManualMatch = true },
                        )
                        if (video.playPositionMs > 0) {
                            DropdownMenuItem(
                                text = { Text("Mark as unwatched") },
                                leadingIcon = { Icon(Icons.Filled.RestartAlt, contentDescription = null) },
                                onClick = { menuOpen = false; scope.launch { repo.resetProgress(video.id) } },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Share file") },
                            leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                runCatching {
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = video.mimeType.ifBlank { "video/*" }
                                        putExtra(Intent.EXTRA_STREAM, Uri.parse(video.uriString))
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(send, "Share video"))
                                }
                            },
                        )
                        video.trailerKey?.let { key ->
                            DropdownMenuItem(
                                text = { Text("Watch trailer") },
                                onClick = {
                                    menuOpen = false
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$key"))
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }

            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    video.displayTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                // Meta line: ★ 8.6 | 14/12/1993 | United States | Drama,War,History | R
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (video.voteAverage > 0f) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = Star, modifier = Modifier.size(17.dp))
                        Text("%.1f".format(video.voteAverage), color = Color.White, fontWeight = FontWeight.Bold)
                        MetaSep()
                    }
                    val dateStr = video.releaseDate?.let { Formatters.formatDateForDisplay(it) }
                        ?: video.year?.toString()
                    if (!dateStr.isNullOrBlank()) { Text(dateStr, color = Color.White); MetaSep() }
                    val country = video.country?.split(",")?.firstOrNull()?.trim()
                    if (!country.isNullOrBlank()) { Text(country, color = Color.White); MetaSep() }
                    if (genres.isNotEmpty()) {
                        Text(genres.joinToString(","), color = Color.White, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        MetaSep()
                    }
                    video.certification?.takeIf { it.isNotBlank() }?.let { cert ->
                        Box(
                            Modifier.clip(RoundedCornerShape(4.dp)).border(1.5.dp, Color.White, RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) { Text(cert, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                val fileLine = buildList {
                    add(Formatters.formatSize(video.sizeBytes))
                    if (video.durationMs > 0) add(Formatters.formatDuration(video.durationMs))
                    val res = Formatters.resolutionLabel(video.width, video.height)
                    if (res.isNotBlank()) add(res)
                }.joinToString("  ·  ")
                if (fileLine.isNotBlank()) Text(fileLine, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                if (isEpisode) {
                    // Season/episode as its own nowrap chip — never wraps inside the meta line.
                    Box(
                        Modifier.clip(RoundedCornerShape(20.dp))
                            .border(1.dp, Accent.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                            .background(Color.Black.copy(alpha = 0.35f))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            Formatters.seasonEpisode(video.season, video.episode),
                            color = Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            maxLines = 1, softWrap = false,
                        )
                    }
                }
                if (isEpisode && !video.episodeTitle.isNullOrBlank()) {
                    Text(video.episodeTitle!!, color = Color.White, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                }
            }
        }

        // ---------- Play ----------
        Column(Modifier.padding(horizontal = 18.dp)) {
            Button(
                onClick = { onPlay(video) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        video.finished -> "Play again"
                        video.isContinueWatching -> "Resume · ${Formatters.formatDuration(video.playPositionMs)}"
                        else -> "Play"
                    },
                    fontSize = 18.sp, fontWeight = FontWeight.Bold,
                )
            }
            if (video.isContinueWatching) {
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Surface2)) {
                    Box(Modifier.fillMaxWidth(video.progress).height(5.dp).background(Accent))
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${(video.progress * 100).toInt()}% watched", color = TextSec, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { scope.launch { repo.resetProgress(video.id) } }, contentPadding = PaddingValues(0.dp)) {
                        Text("Start over", color = Accent, fontSize = 12.sp)
                    }
                }
            }
            if (working) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Accent)
                    Text("Updating metadata…", color = TextSec, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // ---------- Actions ----------
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            ActionIcon(
                selected = video.isFavorite,
                icon = { tint -> Icon(if (video.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, contentDescription = "Favorite", tint = tint, modifier = Modifier.size(27.dp)) },
                label = "Favorite",
            ) { scope.launch { repo.setFavorite(video.id, !video.isFavorite) } }

            ActionIcon(
                selected = video.inWatchlist,
                icon = { tint -> Icon(if (video.inWatchlist) Icons.Filled.Check else Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Watchlist", tint = tint, modifier = Modifier.size(27.dp)) },
                label = "Watchlist",
            ) { scope.launch { repo.setWatchlist(video.id, !video.inWatchlist) } }

            ActionIcon(
                selected = false,
                icon = { tint -> Icon(Icons.Filled.Flag, contentDescription = "Fix match", tint = tint, modifier = Modifier.size(25.dp)) },
                label = "Fix match",
            ) { showManualMatch = true }
        }

        // ---------- Synopsis ----------
        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!synopsis.isNullOrBlank()) {
                Text(
                    "「${video.displayTitle}」  $synopsis",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.92f),
                )
            } else if (!video.isMatched) {
                Text(
                    "No TMDB metadata for this file yet.",
                    style = MaterialTheme.typography.bodyLarge, color = TextSec,
                )
            }
            if (video.isMatched) RatingsRow(video)
            if (!video.tagline.isNullOrBlank()) {
                Text("“${video.tagline}”", style = MaterialTheme.typography.bodyMedium, color = TextSec, fontStyle = FontStyle.Italic)
            }
        }

        // ---------- Unmatched help ----------
        if (!video.isMatched) {
            Column(
                Modifier.padding(18.dp).clip(RoundedCornerShape(14.dp)).background(Surface1)
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Match this title", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    if (hasKey) "We could not confidently match “${video.cleanTitle}”${video.parsedYear?.let { " ($it)" } ?: ""}. Try fetching again, or pick the correct TMDB title yourself."
                    else "Add a free TMDB API key in Settings to fetch the poster, plot, cast and ratings for your library. You can also pick a match manually once a key is added.",
                    style = MaterialTheme.typography.bodyMedium, color = TextSec,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hasKey) {
                        Button(
                            onClick = { working = true; scope.launch { repo.rematch(video.id); working = false } },
                            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
                        ) { Text("Fetch metadata") }
                        TextButton(onClick = { showManualMatch = true }) { Text("Pick manually", color = Accent) }
                    } else {
                        Button(
                            onClick = { onBack(); onOpenLibrary(LibraryFilter.ALL) },
                            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
                        ) { Text("Open Settings to add key") }
                    }
                }
            }
        }

        // ---------- Cast & Crew ----------
        if (cast.isNotEmpty()) {
            Text("Cast & Crew", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 18.dp, top = 22.dp, bottom = 10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(cast) { person -> CastCard(person) }
            }
        }

        // ---------- Episodes ----------
        if (siblings.isNotEmpty() && (video.isTv || siblings.size > 1)) {
            Text("Episodes", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 18.dp, top = 24.dp, bottom = 8.dp))
            if (seasons.size > 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 10.dp),
                ) {
                    items(seasons) { s ->
                        val selected = s == selectedSeason
                        Box(
                            Modifier.clip(RoundedCornerShape(20.dp))
                                .background(if (selected) Accent else Surface2)
                                .clickable { selectedSeason = s }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text("Season $s", color = if (selected) Color.Black else Color.White,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp)
                        }
                    }
                }
            }
            Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                seasonEpisodes.forEach { ep ->
                    EpisodeRow(
                        ep = ep,
                        isCurrent = ep.id == video.id,
                        onClick = { onOpenVideo(ep) },
                        onPlay = { onPlay(ep) },
                    )
                }
            }
        }

        // ---------- Genres ----------
        if (genres.isNotEmpty()) {
            Text("Genres", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 18.dp, top = 24.dp, bottom = 10.dp))
            Row(
                Modifier.padding(horizontal = 18.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Simple wrap effect: chunks of 3 per row via multiple rows is complex; use LazyRow instead
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(genres) { g ->
                        AssistChip(
                            onClick = {},
                            label = { Text(g) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = Surface2, labelColor = Color.White),
                        )
                    }
                }
            }
        }

        // ---------- Details table ----------
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Details", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            DetailRow("Release date", video.releaseDate?.let { Formatters.formatDateForDisplay(it) } ?: video.year?.toString() ?: "—")
            DetailRow("Runtime", video.runtimeMin?.let { "${it / 60}h ${it % 60}m" } ?: if (video.durationMs > 0) Formatters.formatDuration(video.durationMs) else "—")
            DetailRow("Country", video.country ?: "—")
            DetailRow("Genres", video.genres ?: "—")
            DetailRow("Director / Creator", cast.filter { it.isDirector }.joinToString { it.name }.ifBlank { "—" })
            DetailRow("Original language", video.originalLanguage?.uppercase() ?: "—")
            DetailRow("Status", video.status ?: "—")
            DetailRow("TMDB", video.tmdbId?.let { "#$it · ${"%.1f".format(video.voteAverage)} (${video.voteCount} votes)" } ?: "Not matched")
            DetailRow("IMDb", video.imdbId ?: "—")
        }

        // ---------- File info ----------
        Column(
            Modifier.padding(18.dp).clip(RoundedCornerShape(14.dp)).background(Surface1).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("File", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            DetailRow("File name", video.fileName)
            DetailRow("Folder", video.folderPath)
            DetailRow("Size", Formatters.formatSize(video.sizeBytes))
            DetailRow("Duration", Formatters.formatDuration(video.durationMs))
            DetailRow("Resolution", Formatters.resolutionLabel(video.width, video.height).ifBlank { "—" })
            DetailRow("Added", Formatters.formatDateAdded(video.dateAddedSec).ifBlank { "—" })
            Text(video.uriString, color = TextSec, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }

        // ---------- More Like This ----------
        if (recs.isNotEmpty()) {
            Text("More Like This", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 18.dp, top = 6.dp, bottom = 10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(recs) { rec ->
                    val local = allVideos.firstOrNull { it.tmdbId == rec.id && it.tmdbType == rec.type }
                    Column(Modifier.width(104.dp).clickable {
                        if (local != null) onOpenVideo(local) else showOnlineRec = rec
                    }) {
                        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp)).background(Surface2)) {
                            if (local != null) {
                                PosterImage(local.posterUrl, local.uriString, rec.title, Modifier.fillMaxSize())
                            } else if (!rec.posterUrl.isNullOrBlank()) {
                                AsyncImage(model = rec.posterUrl, contentDescription = rec.title,
                                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            } else {
                                Text(rec.title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(8.dp))
                            }
                            if (local == null) {
                                Box(Modifier.align(Alignment.TopEnd).padding(5.dp).clip(RoundedCornerShape(5.dp))
                                    .background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 5.dp, vertical = 2.dp)) {
                                    Text("TMDB", color = Accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(rec.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(rec.year?.toString() ?: "", color = TextSec, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Spacer(Modifier.height(36.dp))
    }

    if (showManualMatch) {
        ManualMatchSheet(
            repo = repo, video = video,
            onDismiss = { showManualMatch = false },
            onMatched = { showManualMatch = false },
        )
    }
    showOnlineRec?.let { rec ->
        OnlineRecSheet(repo = repo, rec = rec, onDismiss = { showOnlineRec = null })
    }
}

@Composable
private fun MetaSep() {
    Text("|", color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp)
}

@Composable
private fun ActionIcon(
    selected: Boolean,
    icon: @Composable (Color) -> Unit,
    label: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.clickable(onClick = onClick).padding(6.dp),
    ) {
        icon(if (selected) Accent else Color.White)
        Text(label, color = if (selected) Accent else TextSec, fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun CastCard(person: PersonLite) {
    Column(Modifier.width(86.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(86.dp).clip(RoundedCornerShape(18.dp)).background(Surface2)) {
            if (!person.profileUrl.isNullOrBlank()) {
                AsyncImage(model = person.profileUrl, contentDescription = person.name,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Text(
                    person.name.split(" ").mapNotNull { it.firstOrNull() }.take(2).joinToString(""),
                    color = Accent, fontWeight = FontWeight.Bold, fontSize = 22.sp,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(person.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            when {
                person.isDirector -> "Director"
                !person.character.isNullOrBlank() -> person.character!!
                else -> ""
            },
            color = TextSec, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EpisodeRow(ep: LocalVideo, isCurrent: Boolean, onClick: () -> Unit, onPlay: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (isCurrent) Surface2 else Surface1)
            .border(1.dp, if (isCurrent) Accent.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.05f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.width(128.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(Surface2)) {
            val still = ep.episodeStillPath?.let { "https://image.tmdb.org/t/p/w500$it" }
            if (!still.isNullOrBlank()) {
                AsyncImage(model = still, contentDescription = ep.episodeTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                PosterImage(ep.posterUrl, ep.uriString, ep.displayTitle, Modifier.fillMaxSize())
            }
            Box(Modifier.align(Alignment.Center).size(34.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                .clickable(onClick = onPlay), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Play episode", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            if (ep.progress > 0.01f) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.Black.copy(alpha = 0.6f))) {
                    Box(Modifier.fillMaxWidth(ep.progress.coerceIn(0f, 1f)).height(4.dp).background(Accent))
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(Formatters.episodeCode(ep.episode), color = Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, softWrap = false)
                Text(
                    ep.episodeTitle?.takeIf { it.isNotBlank() } ?: ep.displayTitle,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (ep.finished) Icon(Icons.Filled.Check, contentDescription = "Watched", tint = Accent, modifier = Modifier.size(17.dp))
            }
            val ov = ep.episodeOverview?.takeIf { it.isNotBlank() }
            if (ov != null) {
                Text(ov, color = TextSec, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val meta = buildList {
                ep.episodeAirDate?.let { add(Formatters.formatDateForDisplay(it)) }
                if (ep.durationMs > 0) add(Formatters.formatDuration(ep.durationMs))
                add(Formatters.formatSize(ep.sizeBytes))
            }.joinToString(" · ")
            Text(meta, color = TextSec, fontSize = 11.sp)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextSec, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(140.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End, modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

// ---------------- Manual match sheet ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualMatchSheet(repo: LibraryRepository, video: LocalVideo, onDismiss: () -> Unit, onMatched: () -> Unit) {
    val scope = rememberCoroutineScope()
    val tmdbKey by repo.settings.tmdbKey.collectAsState()
    var query by remember { mutableStateOf(video.cleanTitle) }
    var yearText by remember { mutableStateOf(video.parsedYear?.toString() ?: "") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<com.cinevault.app.data.tmdb.TmdbSearchResult>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }

    fun doSearch() {
        if (tmdbKey.isBlank()) { error = "Add a TMDB API key in Settings first."; return }
        loading = true; error = null
        scope.launch {
            val client = TmdbClient(tmdbKey)
            val lang = repo.settings.tmdbLanguage
            val adult = repo.settings.includeAdult
            val y = yearText.toIntOrNull()
            runCatching {
                val movies = client.search(query, y, "movie", lang, adult)
                val shows = client.search(query, y, "tv", lang, adult)
                (movies + shows).sortedByDescending { it.voteAverage }
            }.onSuccess { results = it; searched = true }
                .onFailure { error = it.message ?: "Search failed" }
            loading = false
        }
    }
    LaunchedEffect(Unit) { doSearch() }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Fix match", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Search TMDB and tap the correct title for “${video.fileName}”.", color = TextSec, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    label = { Text("Title") }, singleLine = true, modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = yearText, onValueChange = { yearText = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Year") }, singleLine = true, modifier = Modifier.width(92.dp),
                )
                IconButton(onClick = { doSearch() }) {
                    Icon(Icons.Filled.Search, contentDescription = "Search TMDB", tint = Accent)
                }
            }
            if (loading) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Accent, strokeWidth = 2.dp)
                    Text("Searching TMDB…", color = TextSec)
                }
            }
            error?.let { Text(it, color = Color(0xFFF2A0A0), style = MaterialTheme.typography.bodySmall) }
            if (searched && results.isEmpty() && !loading) {
                Text("No TMDB results. Try a different title or year.", color = TextSec)
            }
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                results.forEach { hit ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Surface1)
                            .clickable {
                                scope.launch {
                                    repo.applyManuallyMatched(video.id, hit.id, hit.type)
                                    onMatched()
                                }
                            }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.width(46.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)).background(Surface2)) {
                            hit.posterUrl?.let { url ->
                                AsyncImage(model = url, contentDescription = hit.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(hit.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${hit.type.uppercase()} · ${hit.year?.toString() ?: "—"} · ★ ${"%.1f".format(hit.voteAverage)}",
                                color = TextSec, fontSize = 12.sp,
                            )
                            if (!hit.overview.isNullOrBlank()) {
                                Text(hit.overview!!, color = TextSec, style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------- Online recommendation sheet ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnlineRecSheet(repo: LibraryRepository, rec: TmdbRecLite, onDismiss: () -> Unit) {
    val tmdbKey by repo.settings.tmdbKey.collectAsState()
    var details by remember { mutableStateOf<TmdbDetails?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(rec.id) {
        if (tmdbKey.isBlank()) { error = "Add a TMDB key in Settings to view this title."; return@LaunchedEffect }
        runCatching { TmdbClient(tmdbKey).details(rec.id, rec.type, repo.settings.tmdbLanguage) }
            .onSuccess { details = it }
            .onFailure { error = it.message }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.width(86.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp)).background(Surface2)) {
                    rec.posterUrl?.let { AsyncImage(model = it, contentDescription = rec.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(rec.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${rec.type.uppercase()} · ${rec.year?.toString() ?: "—"} · ★ ${"%.1f".format(rec.voteAverage)}", color = TextSec, style = MaterialTheme.typography.bodyMedium)
                    Text("Not in your library", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            when {
                details != null -> {
                    Text(details!!.overview ?: "No overview available.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
                    Text(details!!.genres.joinToString(", "), color = TextSec, style = MaterialTheme.typography.bodySmall)
                    detectUnused(details!!)
                }
                error != null -> Text(error!!, color = TextSec)
                else -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Accent, strokeWidth = 2.dp)
                    Text("Loading from TMDB…", color = TextSec)
                }
            }
        }
    }
}

private fun detectUnused(d: TmdbDetails) { d.id }
