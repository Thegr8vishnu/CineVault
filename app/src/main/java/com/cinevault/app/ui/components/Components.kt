package com.cinevault.app.ui.components

import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.cinevault.app.data.local.LocalVideo
import com.cinevault.app.data.local.SeriesSummary
import com.cinevault.app.ui.theme.Accent
import com.cinevault.app.ui.theme.Star
import com.cinevault.app.ui.theme.Surface2
import com.cinevault.app.ui.theme.TextSec
import com.cinevault.app.util.Formatters

// ---------------------------------------------------------------- posters ---

@Composable
fun PosterImage(
    posterUrl: String?,
    videoUriString: String?,
    title: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Box(modifier.background(Surface2)) {
        if (!posterUrl.isNullOrBlank()) {
            AsyncImage(
                model = posterUrl, contentDescription = title,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
        } else if (!videoUriString.isNullOrBlank()) {
            // Local video frame as fallback artwork
            val model = rememberVideoThumb(context, videoUriString)
            AsyncImage(
                model = model, contentDescription = title,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))
                )
            )
        }
        // Title watermark when we have no poster at all
        if (posterUrl.isNullOrBlank()) {
            Text(
                text = title,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 12.sp, fontWeight = FontWeight.Bold,
                maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
            )
        }
    }
}

@Composable
private fun rememberVideoThumb(context: android.content.Context, uriString: String): ImageRequest {
    return androidx.compose.runtime.remember(uriString) {
        ImageRequest.Builder(context)
            .data(Uri.parse(uriString))
            .size(400, 600)
            .crossfade(true)
            .build()
    }
}

@Composable
fun RatingPill(rating: Float, modifier: Modifier = Modifier) {
    if (rating <= 0f) return
    Row(
        modifier.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(Icons.Filled.Star, contentDescription = null, tint = Star, modifier = Modifier.size(13.dp))
        Text(
            Formatters.formatRating(rating),
            color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun PosterCard(
    title: String,
    posterUrl: String?,
    videoUriString: String?,
    rating: Float,
    modifier: Modifier = Modifier,
    progress: Float = 0f,
    badge: String? = null,
    onClick: () -> Unit,
) {
    Column(modifier.clickable(onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp)),
        ) {
            PosterImage(posterUrl, videoUriString, title, Modifier.fillMaxSize())
            if (badge != null) {
                Box(
                    Modifier.align(Alignment.TopStart).padding(6.dp)
                        .clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(badge, color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
            if (rating > 0f) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(6.dp)
                        .clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) { RatingPill(rating) }
            }
            if (progress > 0.01f) {
                Box(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth()
                        .height(4.dp).background(Color.Black.copy(alpha = 0.6f))
                ) {
                    Box(
                        Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp)
                            .background(Accent)
                    )
                }
                Box(
                    Modifier.align(Alignment.Center).size(36.dp)
                        .clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Resume", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            title, style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun VideoPosterCard(video: LocalVideo, modifier: Modifier = Modifier, onClick: () -> Unit) {
    PosterCard(
        title = video.episodeTitle ?: video.displayTitle,
        posterUrl = video.posterUrl,
        videoUriString = video.uriString,
        rating = video.voteAverage,
        progress = video.progress,
        badge = when {
            video.episode != null -> Formatters.seasonEpisodeCompact(video.season, video.episode)
            video.isTv -> "TV"
            else -> null
        },
        modifier = modifier, onClick = onClick,
    )
}

@Composable
fun SeriesPosterCard(series: SeriesSummary, modifier: Modifier = Modifier, onClick: () -> Unit) {
    PosterCard(
        title = series.title,
        posterUrl = series.posterUrl,
        videoUriString = series.firstEpisode.uriString,
        rating = series.voteAverage,
        progress = series.episodes.maxOfOrNull { it.progress } ?: 0f,
        badge = "${series.episodes.size} EP",
        modifier = modifier, onClick = onClick,
    )
}

// ------------------------------------------------------------- section head ---

@Composable
fun SectionHeader(title: String, count: Int?, modifier: Modifier = Modifier, onAllClick: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (onAllClick != null) {
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAllClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (count != null) "All · $count" else "All",
                    color = TextSec, style = MaterialTheme.typography.bodyMedium,
                )
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "See all",
                    tint = TextSec, modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun PosterRow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    LazyRow(
        modifier.fillMaxWidth().padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item { content() }
    }
}

/** Keyed horizontal poster row — stable keys keep LazyRow recycling smooth (less jank). */
@Composable
fun <T> HorizontalPosterRow(
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    LazyRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        items(items, key = key) { item ->
            Box(Modifier.width(118.dp)) { content(item) }
        }
    }
}

// --------------------------------------------------------------- rating row ---

@Composable
fun SourceRatingBadge(label: String, value: String, bg: Color, fg: Color = Color.White) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.clip(RoundedCornerShape(4.dp)).background(bg).padding(horizontal = 5.dp, vertical = 2.dp)
        ) {
            Text(label, color = fg, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
        }
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun RatingsRow(video: LocalVideo) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        video.imdbRating?.takeIf { it > 0 }?.let { r ->
            SourceRatingBadge("IMDb", "%.1f".format(r), Color(0xFFF5C518), Color.Black)
        }
        if (video.voteAverage > 0f) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = Star, modifier = Modifier.size(18.dp))
                Text("%.1f".format(video.voteAverage), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("TMDB", color = TextSec, fontSize = 11.sp)
            }
        }
        video.imdbId?.takeIf { it.isNotBlank() }?.let { id ->
            Text(id, color = TextSec, fontSize = 12.sp)
        }
    }
}

// ---------------------------------------------------------------- empty ---

@Composable
fun EmptyState(title: String, message: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = TextSec, textAlign = TextAlign.Center)
    }
}

@Composable
fun InlineError(text: String, onDismiss: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(10.dp)).background(Color(0xFF3A2222))
            .border(1.dp, Color(0xFF7A3A3A), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text, color = Color(0xFFFFC9C9), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Icon(
            Icons.Filled.Close, contentDescription = "Dismiss",
            modifier = Modifier.size(18.dp).clickable(onClick = onDismiss), tint = Color(0xFFFFC9C9),
        )
    }
}
