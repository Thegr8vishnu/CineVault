package com.cinevault.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinevault.app.data.local.LocalVideo
import com.cinevault.app.data.scan.MediaScanner
import com.cinevault.app.ui.components.EmptyState
import com.cinevault.app.ui.theme.Accent
import com.cinevault.app.ui.theme.Bg
import com.cinevault.app.ui.theme.Surface1
import com.cinevault.app.ui.theme.Surface2
import com.cinevault.app.ui.theme.TextSec
import com.cinevault.app.util.Formatters

@Composable
fun FilesScreen(videos: List<LocalVideo>, onOpenFolder: (String) -> Unit) {
    val folders = remember(videos) {
        videos.groupBy { it.folderPath }
            .map { (path, items) ->
                FolderInfo(
                    path = path,
                    name = MediaScanner.prettyFolder(path),
                    count = items.size,
                    totalSize = items.sumOf { it.sizeBytes },
                    unmatched = items.count { !it.isMatched },
                    hasContinue = items.any { it.isContinueWatching },
                )
            }
            .sortedByDescending { it.count }
    }
    val totalSize = remember(videos) { videos.sumOf { it.sizeBytes } }

    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text("Files", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                "${videos.size} videos · ${folders.size} folders · ${Formatters.formatSize(totalSize)}",
                color = TextSec, style = MaterialTheme.typography.bodySmall,
            )
        }
        if (folders.isEmpty()) {
            EmptyState("No folders found", "Grant media permission or add a folder in Settings, then rescan.")
        } else {
            LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(folders, key = { it.path }) { folder ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1)
                            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
                            .clickable { onOpenFolder(folder.path) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(Surface2),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Folder, contentDescription = null, tint = Accent, modifier = Modifier.size(28.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(folder.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(folder.path, color = TextSec, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${folder.count} videos · ${Formatters.formatSize(folder.totalSize)}",
                                    color = TextSec, style = MaterialTheme.typography.bodySmall)
                                if (folder.unmatched > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = Color(0xFFF5C518), modifier = Modifier.size(13.dp))
                                        Text("${folder.unmatched} unmatched", color = Color(0xFFF5C518), fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open folder", tint = TextSec)
                    }
                }
            }
        }
    }
}

data class FolderInfo(val path: String, val name: String, val count: Int, val totalSize: Long, val unmatched: Int, val hasContinue: Boolean)
