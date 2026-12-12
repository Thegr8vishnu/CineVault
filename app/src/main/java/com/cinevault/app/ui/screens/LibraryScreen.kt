package com.cinevault.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinevault.app.LibraryFilter
import com.cinevault.app.data.local.LocalVideo
import com.cinevault.app.data.repo.LibraryRepository
import com.cinevault.app.data.repo.groupIntoSeries
import com.cinevault.app.data.scan.MediaScanner
import com.cinevault.app.ui.components.EmptyState
import com.cinevault.app.ui.components.SeriesPosterCard
import com.cinevault.app.ui.components.VideoPosterCard
import com.cinevault.app.ui.theme.Accent
import com.cinevault.app.ui.theme.Bg
import com.cinevault.app.ui.theme.Surface2
import com.cinevault.app.ui.theme.TextSec

enum class SortMode(val label: String) {
    RECENT("Recently added"), TITLE("Title A–Z"), YEAR("Year"), RATING("Rating"), SIZE("File size"), DURATION("Duration")
}

@Composable
fun LibraryScreen(
    videos: List<LocalVideo>,
    repo: LibraryRepository,
    initialFilter: LibraryFilter,
    folderPath: String?,
    onOpenVideo: (LocalVideo) -> Unit,
    onPlay: (LocalVideo) -> Unit,
    onOpenSearch: () -> Unit,
) {
    var filter by remember(initialFilter, folderPath) {
        mutableStateOf(if (initialFilter == LibraryFilter.FOLDER) LibraryFilter.ALL else initialFilter)
    }
    var query by rememberSaveable { mutableStateOf("") }
    var sortMode by rememberSaveable { mutableStateOf(SortMode.RECENT) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    val base = remember(videos, folderPath) {
        if (folderPath != null) videos.filter { it.folderPath == folderPath } else videos
    }
    val filtered = remember(base, filter, query, sortMode) {
        var list = when (filter) {
            LibraryFilter.ALL -> base
            LibraryFilter.MOVIES -> base.filter { !it.isTv }
            LibraryFilter.TV -> base.filter { it.isTv }
            LibraryFilter.FAVORITES -> base.filter { it.isFavorite }
            LibraryFilter.WATCHLIST -> base.filter { it.inWatchlist }
            LibraryFilter.UNMATCHED -> base.filter { !it.isMatched }
            LibraryFilter.CONTINUE -> base.filter { it.isContinueWatching }
            LibraryFilter.FOLDER -> base
        }
        if (query.isNotBlank()) {
            val q = query.lowercase()
            list = list.filter {
                it.displayTitle.lowercase().contains(q) || it.cleanTitle.lowercase().contains(q) ||
                    (it.genres?.lowercase()?.contains(q) == true) ||
                    (it.year?.toString()?.contains(q) == true)
            }
        }
        when (sortMode) {
            SortMode.RECENT -> list.sortedByDescending { it.dateAddedSec }
            SortMode.TITLE -> list.sortedBy { it.displayTitle.lowercase() }
            SortMode.YEAR -> list.sortedWith(compareByDescending<LocalVideo> { it.year ?: 0 })
            SortMode.RATING -> list.sortedByDescending { it.voteAverage }
            SortMode.SIZE -> list.sortedByDescending { it.sizeBytes }
            SortMode.DURATION -> list.sortedByDescending { it.durationMs }
        }
    }

    val useSeries = filter == LibraryFilter.TV || filter == LibraryFilter.ALL && repo.settings.groupEpisodes
    val seriesList = remember(filtered, useSeries) {
        if (useSeries && repo.settings.groupEpisodes) groupIntoSeries(filtered) else emptyList()
    }
    val inFolder = folderPath != null
    val title = when {
        inFolder -> MediaScanner.prettyFolder(folderPath!!)
        else -> when (filter) {
            LibraryFilter.MOVIES -> "Movies"
            LibraryFilter.TV -> "TV Shows"
            LibraryFilter.FAVORITES -> "Favorites"
            LibraryFilter.WATCHLIST -> "Watchlist"
            LibraryFilter.UNMATCHED -> "Needs Matching"
            LibraryFilter.CONTINUE -> "Continue Watching"
            else -> "Library"
        }
    }

    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                val count = if (seriesList.isNotEmpty() && useSeries) seriesList.size else filtered.size
                Text("$count title${if (count == 1) "" else "s"}${if (inFolder) " · second level = folder" else ""}",
                    color = TextSec, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onOpenSearch) {
                Icon(Icons.Filled.Search, contentDescription = "Search library", tint = Color.White)
            }
        }

        if (!inFolder) {
            val filters = listOf(
                LibraryFilter.ALL to "All",
                LibraryFilter.MOVIES to "Movies",
                LibraryFilter.TV to "TV",
                LibraryFilter.CONTINUE to "Continue",
                LibraryFilter.FAVORITES to "Favorites",
                LibraryFilter.WATCHLIST to "Watchlist",
                LibraryFilter.UNMATCHED to "Unmatched",
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 10.dp),
            ) {
                lazyItems(filters) { (f, label) ->
                    val selected = filter == f
                    val count = when (f) {
                        LibraryFilter.ALL -> videos.size
                        LibraryFilter.MOVIES -> videos.count { !it.isTv }
                        LibraryFilter.TV -> videos.count { it.isTv }
                        LibraryFilter.CONTINUE -> videos.count { it.isContinueWatching }
                        LibraryFilter.FAVORITES -> videos.count { it.isFavorite }
                        LibraryFilter.WATCHLIST -> videos.count { it.inWatchlist }
                        LibraryFilter.UNMATCHED -> videos.count { !it.isMatched }
                        else -> 0
                    }
                    Box(
                        Modifier.clip(RoundedCornerShape(20.dp))
                            .background(if (selected) Accent else Surface2)
                            .clickable { filter = f }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text("$label · $count", color = if (selected) Color.Black else Color.White,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp)
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("Search in ${title.lowercase()}…", color = TextSec) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TextSec) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent.copy(alpha = 0.6f),
                    unfocusedBorderColor = Surface2,
                    focusedContainerColor = Surface2, unfocusedContainerColor = Surface2,
                ),
            )
            Box {
                Row(
                    Modifier.clip(RoundedCornerShape(14.dp)).background(Surface2)
                        .clickable { sortMenuOpen = true }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(sortMode.label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Sort", tint = TextSec)
                }
                DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                    SortMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text("${if (mode == sortMode) "✓ " else ""}${mode.label}") },
                            onClick = { sortMode = mode; sortMenuOpen = false },
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            EmptyState(
                title = "Nothing here",
                message = when (filter) {
                    LibraryFilter.UNMATCHED -> "Everything is matched. New files will appear here until TMDB matches them."
                    LibraryFilter.FAVORITES -> "Tap the heart on any title to pin it here."
                    LibraryFilter.CONTINUE -> "Partially watched videos will show up here so you can resume."
                    else -> "No videos match this filter. Try Rescan in Settings."
                },
            )
        } else if (useSeries && seriesList.isNotEmpty()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(seriesList, key = { "s:${it.key}" }) { series ->
                    SeriesPosterCard(series) { onOpenVideo(series.firstEpisode) }
                }
                // Movies individually when in ALL with series grouping
                if (filter == LibraryFilter.ALL) {
                    items(filtered.filter { !it.isTv }, key = { "v:${it.id}" }) { v ->
                        VideoPosterCard(v) { onOpenVideo(v) }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(filtered, key = { it.id }) { v ->
                    VideoPosterCard(v) { onOpenVideo(v) }
                }
            }
        }
    }
}
