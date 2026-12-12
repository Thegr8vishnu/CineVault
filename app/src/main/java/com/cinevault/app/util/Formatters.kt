package com.cinevault.app.util

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    fun formatDuration(ms: Long): String {
        if (ms <= 0) return "--:--"
        val totalSec = ms / 1000
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    fun formatDurationShort(ms: Long): String = formatDuration(ms)

    fun formatSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var v = bytes.toDouble()
        var i = 0
        while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
        return if (i >= 2) "%.2f %s".format(v, units[i]) else "%.1f %s".format(v, units[i])
    }

    fun formatDateForDisplay(iso: String?): String {
        if (iso.isNullOrBlank()) return ""
        return runCatching {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso.trim())
            SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(parsed!!)
        }.getOrDefault(iso)
    }

    fun formatDateAdded(sec: Long): String {
        if (sec <= 0) return ""
        return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(sec * 1000))
    }

    fun formatRating(v: Float): String = if (v <= 0f) "—" else "%.1f".format(v)

    fun resolutionLabel(w: Int, h: Int): String = if (w > 0 && h > 0) "${w}×$h" else ""

    fun releaseYear(iso: String?): Int? = iso?.take(4)?.toIntOrNull()

    /** "S01 · E02" — zero-padded, single-line season/episode label used across the UI. */
    fun seasonEpisode(season: Int?, episode: Int?): String =
        if (episode == null) "" else "S%02d · E%02d".format(season ?: 1, episode)

    /** Compact poster-badge form: "S01 E02". */
    fun seasonEpisodeCompact(season: Int?, episode: Int?): String =
        if (episode == null) "" else "S%02d E%02d".format(season ?: 1, episode)

    fun episodeCode(episode: Int?): String =
        if (episode == null) "" else "E%02d".format(episode)

    /** Sidecar subtitle files (same folder/name) for a video file-provider uri or path. */
    fun findSidecarSubtitles(context: Context, videoUri: Uri): List<Pair<String, Uri>> {
        val out = mutableListOf<Pair<String, Uri>>()
        val doc = runCatching { DocumentFile.fromSingleUri(context, videoUri) }.getOrNull()
        val parent = doc?.parentFile
        val baseName = doc?.name?.substringBeforeLast('.')?.lowercase() ?: return out
        if (parent == null) return out
        val subExts = setOf("srt", "vtt", "ass", "ssa", "sub")
        runCatching { parent.listFiles() }.getOrDefault(emptyArray()).forEach { f ->
            val n = f.name ?: return@forEach
            val ext = n.substringAfterLast('.', "").lowercase()
            if (ext in subExts && n.substringBeforeLast('.').lowercase().startsWith(baseName)) {
                out += (n to f.uri)
            }
        }
        return out
    }
}
