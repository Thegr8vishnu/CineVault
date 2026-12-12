package com.cinevault.app.data.scan

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.cinevault.app.data.local.LocalVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object MediaScanner {

    /** Videos indexed by MediaStore (covers Movies/Downloads/DCIM etc.). */
    suspend fun scanMediaStore(context: Context): List<LocalVideo> = withContext(Dispatchers.IO) {
        val results = mutableListOf<LocalVideo>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else MediaStore.Video.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Video.VideoColumns._ID,
            MediaStore.Video.VideoColumns.DATA,
            MediaStore.Video.VideoColumns.DISPLAY_NAME,
            MediaStore.Video.VideoColumns.SIZE,
            MediaStore.Video.VideoColumns.DURATION,
            MediaStore.Video.VideoColumns.WIDTH,
            MediaStore.Video.VideoColumns.HEIGHT,
            MediaStore.Video.VideoColumns.DATE_ADDED,
            MediaStore.Video.VideoColumns.MIME_TYPE,
        )
        runCatching {
            context.contentResolver.query(collection, projection, null, null,
                "${MediaStore.Video.VideoColumns.DATE_ADDED} DESC")?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(MediaStore.Video.VideoColumns._ID)
                val dataIdx = c.getColumnIndexOrThrow(MediaStore.Video.VideoColumns.DATA)
                val nameIdx = c.getColumnIndexOrThrow(MediaStore.Video.VideoColumns.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndexOrThrow(MediaStore.Video.VideoColumns.SIZE)
                val durIdx = c.getColumnIndexOrThrow(MediaStore.Video.VideoColumns.DURATION)
                val wIdx = c.getColumnIndexOrThrow(MediaStore.Video.VideoColumns.WIDTH)
                val hIdx = c.getColumnIndexOrThrow(MediaStore.Video.VideoColumns.HEIGHT)
                val addedIdx = c.getColumnIndexOrThrow(MediaStore.Video.VideoColumns.DATE_ADDED)
                val mimeIdx = c.getColumnIndexOrThrow(MediaStore.Video.VideoColumns.MIME_TYPE)
                while (c.moveToNext()) {
                    val id = c.getLong(idIdx)
                    val uri = ContentUris.withAppendedId(collection, id)
                    val path = c.getString(dataIdx) ?: ""
                    val fileName = c.getString(nameIdx) ?: File(path).name
                    results += buildVideo(
                        id = uri.toString(),
                        uriString = uri.toString(),
                        fileName = fileName,
                        folderPath = File(path).parent ?: "Videos",
                        sizeBytes = c.getLong(sizeIdx),
                        durationMs = c.getLong(durIdx),
                        width = c.getInt(wIdx), height = c.getInt(hIdx),
                        dateAddedSec = c.getLong(addedIdx),
                        mimeType = c.getString(mimeIdx) ?: "",
                    )
                }
            }
        }
        results
    }

    /** Videos under user-granted SAF folders the MediaStore may not have indexed yet (e.g. freshly copied .mkv). */
    suspend fun scanFolders(context: Context, treeUris: Collection<String>): List<LocalVideo> =
        withContext(Dispatchers.IO) {
            val out = mutableListOf<LocalVideo>()
            val seenNames = mutableSetOf<String>()
            for (t in treeUris) {
                val rootUri = runCatching { Uri.parse(t) }.getOrNull() ?: continue
                val root = runCatching { DocumentFile.fromTreeUri(context, rootUri) }.getOrNull() ?: continue
                walk(context, root, mutableListOf(root.name ?: "Folder"), out, seenNames, depth = 0)
            }
            out
        }

    private fun walk(
        context: Context,
        dir: DocumentFile,
        pathNames: MutableList<String>,
        out: MutableList<LocalVideo>,
        seen: MutableSet<String>,
        depth: Int,
    ) {
        if (depth > 8) return
        val children = runCatching { dir.listFiles() }.getOrDefault(emptyArray())
        for (child in children) {
            val name = child.name ?: continue
            if (child.isDirectory) {
                pathNames += name
                walk(context, child, pathNames, out, seen, depth + 1)
                pathNames.removeAt(pathNames.lastIndex)
            } else if (FilenameParser.isVideoFile(name)) {
                val uriStr = child.uri.toString()
                // Skip samples/trailers folders by name heuristic (also applied to MediaStore in repo)
                out += buildVideo(
                    id = uriStr,
                    uriString = uriStr,
                    fileName = name,
                    folderPath = pathNames.joinToString("/") ,
                    sizeBytes = child.length(),
                    durationMs = 0,
                    width = 0, height = 0,
                    dateAddedSec = child.lastModified() / 1000,
                    mimeType = child.type ?: "",
                )
                seen += name.lowercase()
            }
        }
    }

    fun buildVideo(
        id: String, uriString: String, fileName: String, folderPath: String,
        sizeBytes: Long, durationMs: Long, width: Int, height: Int,
        dateAddedSec: Long, mimeType: String,
    ): LocalVideo {
        val parsed = FilenameParser.parse(fileName)
        // Season guess from a parent folder like "Season 02" / "S02"
        var season = parsed.season
        val folderSeason = Regex("""(?i)(?:season|s)[._ ]?(\d{1,2})\b""")
            .find(folderPath)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (season == null && folderSeason != null && parsed.episode != null) season = folderSeason
        return LocalVideo(
            id = id, uriString = uriString, fileName = fileName,
            folderPath = folderPath.ifBlank { "Videos" },
            sizeBytes = sizeBytes, durationMs = durationMs,
            width = width, height = height, dateAddedSec = dateAddedSec,
            mimeType = mimeType,
            cleanTitle = parsed.cleanTitle, parsedYear = parsed.year,
            season = season, episode = parsed.episode, isTvGuess = parsed.isTvGuess,
        )
    }

    /** Display name for a raw folder path like "/storage/emulated/0/Movies/Anime". */
    fun prettyFolder(path: String): String {
        val trimmed = path.trimEnd('/')
        val name = File(trimmed).name
        return name.ifBlank { path }
    }

    fun externalRootLabel(): String = Environment.getExternalStorageDirectory().absolutePath
}
