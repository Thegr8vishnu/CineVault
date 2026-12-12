package com.cinevault.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinevault.app.data.local.LocalVideo
import com.cinevault.app.data.repo.LibraryRepository
import com.cinevault.app.ui.components.EmptyState
import com.cinevault.app.ui.components.PosterImage
import com.cinevault.app.ui.theme.Accent
import com.cinevault.app.ui.theme.Bg
import com.cinevault.app.ui.theme.Surface1
import com.cinevault.app.ui.theme.Surface2
import com.cinevault.app.ui.theme.TextSec
import com.cinevault.app.util.Formatters

@Composable
fun SearchScreen(
    videos: List<LocalVideo>,
    repo: LibraryRepository,
    onClose: () -> Unit,
    onOpenVideo: (LocalVideo) -> Unit,
    onPlay: (LocalVideo) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    val results = remember(videos, query) {
        val q = query.trim().lowercase()
        val base = if (q.isBlank()) {
            videos.filter { it.isContinueWatching }.sortedByDescending { it.lastPlayedAt }
                .ifEmpty { videos.sortedByDescending { it.dateAddedSec }.take(20) }
        } else {
            videos.filter { v ->
                v.displayTitle.lowercase().contains(q) ||
                    v.cleanTitle.lowercase().contains(q) ||
                    v.fileName.lowercase().contains(q) ||
                    v.genres?.lowercase()?.contains(q) == true ||
                    v.overview?.lowercase()?.contains(q) == true ||
                    v.year?.toString() == q
            }.sortedWith(
                compareByDescending<LocalVideo> { it.displayTitle.lowercase().startsWith(q) }
                    .thenByDescending { it.voteAverage }
            )
        }
        base
    }

    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("Search movies, shows, genres…", color = TextSec) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TextSec) },
                singleLine = true,
                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent.copy(alpha = 0.6f),
                    unfocusedBorderColor = Surface2,
                    focusedContainerColor = Surface1, unfocusedContainerColor = Surface1,
                ),
            )
        }
        Text(
            if (query.isBlank()) "Suggestions"
            else "${results.size} result${if (results.size == 1) "" else "s"} for “$query”",
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        if (results.isEmpty()) {
            EmptyState("No matches", "Try a different spelling, or search by year (e.g. 1993) or genre (Drama).")
        } else {
            LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(results, key = { it.id }) { v ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface1)
                            .clickable { onOpenVideo(v) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.width(54.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)).background(Surface2)) {
                            PosterImage(v.posterUrl, v.uriString, v.displayTitle, Modifier.fillMaxSize())
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(v.displayTitle, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (!v.episodeTitle.isNullOrBlank() && v.episodeTitle != v.displayTitle) {
                                Text(v.episodeTitle!!, color = TextSec, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            val meta = buildList {
                                v.year?.let { add(it.toString()) }
                                if (v.voteAverage > 0) add("★ ${"%.1f".format(v.voteAverage)}")
                                if (v.isTv) add("TV")
                                if (v.durationMs > 0) add(Formatters.formatDuration(v.durationMs))
                                add(Formatters.formatSize(v.sizeBytes))
                            }.joinToString(" · ")
                            Text(meta, color = TextSec, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (v.progress > 0.01f) {
                                Box(Modifier.fillMaxWidth(0.6f).size(4.dp).clip(RoundedCornerShape(2.dp)).background(Surface2)) {
                                    Box(Modifier.fillMaxWidth(v.progress.coerceIn(0f, 1f)).size(4.dp).background(Accent))
                                }
                            }
                        }
                        Box(
                            Modifier.size(42.dp).clip(CircleShape).background(Accent.copy(alpha = 0.16f))
                                .clickable { onPlay(v) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Play ${v.displayTitle}", tint = Accent)
                        }
                    }
                }
            }
        }
    }
}
