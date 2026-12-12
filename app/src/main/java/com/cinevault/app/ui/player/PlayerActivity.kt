package com.cinevault.app.ui.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.text.Cue
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.cinevault.app.CineVaultApp
import com.cinevault.app.data.local.LocalVideo
import com.cinevault.app.data.local.PlayerPrefs
import com.cinevault.app.data.repo.LibraryRepository
import com.cinevault.app.ui.theme.Accent
import com.cinevault.app.ui.theme.Bg
import com.cinevault.app.ui.theme.CineVaultTheme
import com.cinevault.app.ui.theme.Surface1
import com.cinevault.app.ui.theme.Surface2
import com.cinevault.app.ui.theme.TextSec
import com.cinevault.app.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PlayerActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    internal var vlcPlayerRef: org.videolan.libvlc.MediaPlayer? = null
    private var repo: LibraryRepository? = null
    private var videoId: String? = null
    private var startPositionMs: Long = 0
    private var currentVideo: LocalVideo? = null
    internal var externalUri: Uri? = null
    internal var externalTitle: String? = null

    // UI state hoisted so lifecycle methods can interact (PiP)
    internal var onPipModeChanged: ((Boolean) -> Unit)? = null

    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.cinevault.app.applyMaxRefreshRate(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        repo = (application as CineVaultApp).repository
        videoId = intent.getStringExtra(EXTRA_VIDEO_ID)
        startPositionMs = intent.getLongExtra(EXTRA_POSITION_MS, 0L)
        externalUri = intent.data ?: intent.getStringExtra(EXTRA_URI)?.let { Uri.parse(it) }
        externalTitle = intent.getStringExtra(EXTRA_TITLE)

        val prefsLoad = repo!!.settings.playerPrefs
        if (prefsLoad.lockOrientationLandscape) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }

        onBackPressedDispatcher.addCallback(this) { finish() }

        setContent {
            CineVaultTheme {
                PlayerRoot(
                    activity = this,
                    repo = repo!!,
                    videoId = videoId,
                    externalUri = externalUri,
                    externalTitle = externalTitle,
                    startPositionMs = startPositionMs,
                    onPlayerCreated = { p -> player = p },
                    onVlcCreated = { mp -> vlcPlayerRef = mp },
                    onVideoLoaded = { v -> currentVideo = v; videoId = v?.id },
                )
            }
        }
    }

    fun enterPip() {
        runCatching {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        onPipModeChanged?.invoke(isInPictureInPictureMode)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (player?.isPlaying == true || vlcPlayerRef?.isPlaying == true) enterPip()
    }

    override fun onStop() {
        super.onStop()
        if (!isInPictureInPictureMode) {
            player?.pause()
            runCatching { vlcPlayerRef?.pause() }
            saveProgressNow()
        }
    }

    override fun onDestroy() {
        saveProgressNow()
        player?.release()
        player = null
        runCatching { vlcPlayerRef?.stop(); vlcPlayerRef?.release() }
        vlcPlayerRef = null
        super.onDestroy()
    }

    private fun saveProgressNow() {
        val id = videoId ?: return
        val vlc = vlcPlayerRef
        val pos: Long
        val dur: Long
        if (vlc != null) {
            pos = vlc.time.coerceAtLeast(0)
            dur = if (vlc.length > 0) vlc.length else (currentVideo?.durationMs ?: 0L)
        } else {
            val p = player ?: return
            pos = p.currentPosition
            dur = if (p.duration > 0) p.duration else (currentVideo?.durationMs ?: 0L)
        }
        val r = repo ?: return
        lifecycleScope.launch { runCatching { r.setProgress(id, pos, dur) } }
    }

    companion object {
        const val EXTRA_VIDEO_ID = "video_id"
        const val EXTRA_URI = "uri"
        const val EXTRA_TITLE = "title"
        const val EXTRA_POSITION_MS = "position_ms"

        fun createIntent(context: Context, video: LocalVideo, prefs: PlayerPrefs): Intent {
            val pos = if (video.isContinueWatching) video.playPositionMs else 0L
            return Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_VIDEO_ID, video.id)
                putExtra(EXTRA_URI, video.uriString)
                putExtra(EXTRA_TITLE, video.episodeTitle ?: video.displayTitle)
                putExtra(EXTRA_POSITION_MS, pos)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }
}

private data class TrackOption(val groupIndex: Int, val trackIndex: Int, val label: String, val isSelected: Boolean)

@UnstableApi
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerRoot(
    activity: PlayerActivity,
    repo: LibraryRepository,
    videoId: String?,
    externalUri: Uri?,
    externalTitle: String?,
    startPositionMs: Long,
    onPlayerCreated: (ExoPlayer) -> Unit,
    onVlcCreated: (org.videolan.libvlc.MediaPlayer) -> Unit,
    onVideoLoaded: (LocalVideo?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var video by remember { mutableStateOf<LocalVideo?>(null) }
    var loaded by remember { mutableStateOf(videoId == null && externalUri == null) }
    var playerRef by remember { mutableStateOf<ExoPlayer?>(null) }
    var engineVlc by remember { mutableStateOf(false) }
    var vlcPlayer by remember { mutableStateOf<org.videolan.libvlc.MediaPlayer?>(null) }
    var vlcLib by remember { mutableStateOf<org.videolan.libvlc.LibVLC?>(null) }
    var vlcFd by remember { mutableStateOf<android.os.ParcelFileDescriptor?>(null) }
    var vlcFallbackTried by remember { mutableStateOf(false) }
    var currentUri by remember { mutableStateOf<Uri?>(externalUri) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    // Position/duration are polled inside CustomSeekBar/PlayerTimeLabel only,
    // so playback ticks don't recompose the whole player screen.
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var inPip by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var ended by remember { mutableStateOf(false) }
    var cues by remember { mutableStateOf<List<String>>(emptyList()) }
    var audioTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var textTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var hudKind by remember { mutableStateOf<String?>(null) } // seek|volume|bright|speed
    var hudText by remember { mutableStateOf("") }
    var hudFraction by remember { mutableFloatStateOf(0f) }
    var doubleTapFlash by remember { mutableStateOf<Pair<String, Long>>( "" to 0L) } // -10s/+10s side, time
    var showAudioSheet by remember { mutableStateOf(false) }
    var showSubSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var pendingSeekStart by remember { mutableLongStateOf(-1L) }
    var subtitleSizeSp by remember { mutableFloatStateOf(repo.settings.playerPrefs.subtitleSizeSp) }
    var doubleTapSec by remember { mutableIntStateOf(repo.settings.playerPrefs.doubleTapSeconds) }
    var nextEpisode by remember { mutableStateOf<LocalVideo?>(null) }
    var endedCountdown by remember { mutableIntStateOf(0) }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var brightness by remember {
        mutableFloatStateOf(
            runCatching {
                val sys = AndroidSettings.System.getInt(context.contentResolver, AndroidSettings.System.SCREEN_BRIGHTNESS)
                (sys.coerceIn(10, 255) / 255f)
            }.getOrDefault(0.5f)
        )
    }

    fun pokeControls() {
        controlsVisible = true
    }

    fun toastHud(kind: String, text: String, fraction: Float) {
        hudKind = kind; hudText = text; hudFraction = fraction.coerceIn(0f, 1f)
    }

    // ---- Engine abstraction (ExoPlayer primary, LibVLC fallback) ----
    fun currentPositionMs(): Long =
        if (engineVlc) (vlcPlayer?.time ?: 0L).coerceAtLeast(0L)
        else playerRef?.currentPosition?.coerceAtLeast(0L) ?: 0L

    fun currentDurationMs(): Long =
        if (engineVlc) (vlcPlayer?.length ?: 0L).coerceAtLeast(0L)
        else playerRef?.duration?.takeIf { it > 0 } ?: 0L

    fun seekToMs(target: Long) {
        if (engineVlc) vlcPlayer?.setTime(target.coerceAtLeast(0L))
        else playerRef?.seekTo(target.coerceAtLeast(0L))
    }

    fun applySpeed(v: Float) {
        if (engineVlc) runCatching { vlcPlayer?.rate = v }
        else playerRef?.setPlaybackSpeed(v)
    }

    fun refreshVlcTracks() {
        val mp = vlcPlayer ?: return
        runCatching {
            val audios = mp.audioTracks?.toList().orEmpty()
            audioTracks = audios.map { t ->
                TrackOption(0, t.id, t.name?.takeIf { it.isNotBlank() } ?: "Audio ${t.id}", mp.audioTrack == t.id)
            }
            val subs = mp.spuTracks?.toList().orEmpty()
            textTracks = subs.map { t ->
                TrackOption(0, t.id, t.name?.takeIf { it.isNotBlank() } ?: "Subtitle ${t.id}", mp.spuTrack == t.id)
            }
        }
    }

    // ---- Load video row (for next-episode / progress), and build player once ----
    LaunchedEffect(Unit) {
        if (videoId != null) {
            val v = withContext(Dispatchers.IO) { repo.dao.byId(videoId) }
            video = v
            onVideoLoaded(v)
            loaded = true
        } else if (externalUri != null) {
            loaded = true
        }
        // next episode candidate
        val cur = video
        if (cur != null) {
            val siblings = withContext(Dispatchers.IO) {
                if (cur.tmdbId != null && cur.tmdbType == "tv") repo.dao.byTmdb(cur.tmdbId, "tv")
                else if (cur.isTv) repo.dao.allOnce().filter { it.cleanTitle == cur.cleanTitle }
                else emptyList()
            }
            nextEpisode = findNextEpisode(cur, siblings)
        }
    }

    disposableEffectForPip(activity) { pip -> inPip = pip }

    val playerView = remember {
        PlayerView(context).apply {
            useController = false
            setShutterBackgroundColor(0)
            // We render cues ourselves in Compose (user-sized, styled). Leaving
            // PlayerView's built-in SubtitleView visible rendered every line twice.
            subtitleView?.visibility = android.view.View.GONE
        }
    }
    val vlcVideoLayout = remember {
        org.videolan.libvlc.util.VLCVideoLayout(context).apply { visibility = android.view.View.GONE }
    }
    val videoContainer = remember {
        android.widget.FrameLayout(context).apply {
            addView(playerView, android.widget.FrameLayout.LayoutParams(-1, -1))
            addView(vlcVideoLayout, android.widget.FrameLayout.LayoutParams(-1, -1))
        }
    }
    fun setEngineViews(vlc: Boolean) {
        playerView.visibility = if (vlc) android.view.View.GONE else android.view.View.VISIBLE
        vlcVideoLayout.visibility = if (vlc) android.view.View.VISIBLE else android.view.View.GONE
    }

    fun startVlcPlayback(targetUri: Uri, resumePos: Long) {
        currentUri = targetUri
        val lib = vlcLib ?: org.videolan.libvlc.LibVLC(context, arrayListOf("-vv")).also { vlcLib = it }
        val mp = vlcPlayer ?: org.videolan.libvlc.MediaPlayer(lib).also { created ->
            vlcPlayer = created
            onVlcCreated(created)
            runCatching {
                created.setEventListener { event ->
                    when (event.type) {
                        org.videolan.libvlc.MediaPlayer.Event.Playing -> { isPlaying = true; isBuffering = false }
                        org.videolan.libvlc.MediaPlayer.Event.Paused -> isPlaying = false
                        org.videolan.libvlc.MediaPlayer.Event.Stopped -> isPlaying = false
                        org.videolan.libvlc.MediaPlayer.Event.Buffering -> isBuffering = true
                        org.videolan.libvlc.MediaPlayer.Event.EndReached -> {
                            isPlaying = false; isBuffering = false; ended = true
                            endedCountdown = if (repo.settings.playerPrefs.autoPlayNextEpisode && nextEpisode != null) 8 else 0
                        }
                        org.videolan.libvlc.MediaPlayer.Event.EncounteredError ->
                            errorMessage = "LibVLC could not play this file either — its codec/container is still unsupported on this device."
                        org.videolan.libvlc.MediaPlayer.Event.ESSelected -> refreshVlcTracks()
                        org.videolan.libvlc.MediaPlayer.Event.TimeChanged -> isBuffering = false
                        else -> { /* LengthChanged handled by polling */ }
                    }
                }
            }
        }
        // Free the ExoPlayer decoder before handing the surface to VLC.
        runCatching { playerRef?.stop() }
        runCatching { playerRef?.release() }
        playerView.player = null
        engineVlc = true
        setEngineViews(true)
        errorMessage = null
        cues = emptyList() // LibVLC renders subtitles itself; avoid double lines.
        ended = false
        runCatching {
            mp.attachViews(vlcVideoLayout, null, false, false)
            // LibVLC handles content:// poorly, and raw paths under scoped
            // storage may be unreadable even when the SAF/MediaStore URI is
            // granted. Prefer an open FileDescriptor from the resolver (works
            // with any granted URI); fall back to a resolved readable path.
            val path = resolveMediaPath(context, targetUri)
            val readablePath = path?.takeIf { java.io.File(it).canRead() }
            val pfd = if (readablePath == null) {
                runCatching { context.contentResolver.openFileDescriptor(targetUri, "r") }.getOrNull()
            } else null
            runCatching { vlcFd?.close() }
            vlcFd = pfd
            val media = when {
                pfd != null -> org.videolan.libvlc.Media(lib, pfd.fileDescriptor)
                readablePath != null -> org.videolan.libvlc.Media(lib, readablePath)
                !path.isNullOrBlank() -> org.videolan.libvlc.Media(lib, path)
                else -> org.videolan.libvlc.Media(lib, targetUri)
            }
            // Hardware decode where possible; LibVLC falls back to software internally.
            media.setHWDecoderEnabled(true, false)
            mp.media = media
            media.release()
            mp.play()
            isBuffering = true
            applySpeed(playbackSpeed)
            if (resumePos > 10_000) {
                scope.launch { delay(900); runCatching { mp.setTime(resumePos) } }
            }
            scope.launch { delay(700); refreshVlcTracks() }
        }.onFailure { errorMessage = it.message ?: "Failed to start LibVLC playback" }
    }

    DisposableEffect(Unit) {
        val initialSpeed = if (repo.settings.playerPrefs.rememberSpeed) repo.settings.lastSpeed
                           else repo.settings.playerPrefs.defaultSpeed
        playbackSpeed = initialSpeed
        // ExoPlayer/MediaCodec first (hardware, efficient). If the device
        // decoder rejects the format (4K HEVC profile, E-AC3/DTS audio…),
        // onPlayerError automatically falls back to LibVLC below.
        val renderersFactory = androidx.media3.exoplayer.DefaultRenderersFactory(context)
            .setExtensionRendererMode(androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)
        val exo = ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(androidx.media3.common.AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .build()
        exo.setPlaybackSpeed(initialSpeed)
        playerView.player = exo
        playerRef = exo
        onPlayerCreated(exo)

        val uri = video?.uriString?.let { Uri.parse(it) } ?: externalUri
            ?: videoId?.let { Uri.parse(it) }
        currentUri = uri
        if (repo.settings.playerPrefs.engineMode == "vlc" && uri != null) {
            startVlcPlayback(uri, startPositionMs)
            return@DisposableEffect onDispose { /* LibVLC released by activity onDestroy */ }
        }
        if (uri != null) {
            val builder = MediaItem.Builder()
                .setUri(uri)
                .setMediaMetadata(MediaMetadata.Builder()
                    .setTitle(video?.let { it.episodeTitle ?: it.displayTitle } ?: externalTitle ?: "Video")
                    .build())
            // Sidecar subtitles
            val list = mutableListOf<MediaItem.SubtitleConfiguration>()
            if (video != null) {
                scope.launch(Dispatchers.IO) {
                    Formatters.findSidecarSubtitles(context, uri).forEach { (name, subUri) ->
                        val mime = when (name.substringAfterLast('.', "").lowercase()) {
                            "vtt" -> androidx.media3.common.MimeTypes.TEXT_VTT
                            "ass", "ssa" -> androidx.media3.common.MimeTypes.TEXT_SSA
                            else -> androidx.media3.common.MimeTypes.APPLICATION_SUBRIP
                        }
                        list += MediaItem.SubtitleConfiguration.Builder(subUri)
                            .setMimeType(mime).setLabel(name.substringBeforeLast('.')).build()
                    }
                    withContext(Dispatchers.Main) {
                        // Rebuild item with subs if player hasn't started badly; simplest: set subs before prepare in practice race.
                        // We rebuild media item when subs found and playback not yet ready/started far.
                        if (exo.playbackState == Player.STATE_IDLE || exo.currentPosition < 2000) {
                            val item = builder.setSubtitleConfigurations(list).build()
                            exo.setMediaItem(item)
                            if (startPositionMs > 0) exo.seekTo(startPositionMs)
                            exo.prepare()
                        }
                    }
                }
            }
            exo.setMediaItem(builder.build())
            if (startPositionMs > 10_000) exo.seekTo(startPositionMs)
            exo.prepare()
            exo.play()
        }

        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    if (startPositionMs > 10_000 && exo.currentPosition < 5000) exo.seekTo(startPositionMs)
                }
                if (state == Player.STATE_ENDED) {
                    ended = true
                    endedCountdown = if (repo.settings.playerPrefs.autoPlayNextEpisode && nextEpisode != null) 8 else 0
                }
            }
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlayerError(error: PlaybackException) {
                // Any first playback failure (codec, source, renderer) gets one
                // LibVLC retry — it opens files ExoPlayer sometimes rejects.
                val isCodecIssue = !engineVlc && !vlcFallbackTried &&
                    repo.settings.playerPrefs.engineMode != "exo"
                val target = currentUri
                if (isCodecIssue && target != null) {
                    vlcFallbackTried = true
                    errorMessage = null
                    scope.launch { startVlcPlayback(target, currentPositionMs()) }
                    return
                }
                errorMessage = error.message ?: "Playback error (${error.errorCodeName})"
            }
            override fun onCues(cuesList: MutableList<Cue>) {
                cues = cuesList.mapNotNull { it.text?.toString() }.filter { it.isNotBlank() }.distinct()
            }
            override fun onTracksChanged(tracks: Tracks) {
                val audios = mutableListOf<TrackOption>(); val texts = mutableListOf<TrackOption>()
                tracks.groups.forEachIndexed { gi, group ->
                    for (ti in 0 until group.length) {
                        val fmt = group.getTrackFormat(ti)
                        val label = formatLabel(fmt.label, fmt.language, fmt.id)
                        val opt = TrackOption(gi, ti, label, group.isTrackSelected(ti))
                        when (group.type) {
                            C.TRACK_TYPE_AUDIO -> audios += opt
                            C.TRACK_TYPE_TEXT -> texts += opt
                        }
                    }
                }
                audioTracks = audios; textTracks = texts
            }
        }
        exo.addListener(listener)
        onDispose {
            exo.removeListener(listener)
            // save handled by activity onDestroy/onStop
        }
    }

    // Auto-hide controls after 3.5s of playing
    LaunchedEffect(controlsVisible, isPlaying, hudKind, locked) {
        if (controlsVisible && isPlaying && !locked && hudKind == null && !showAudioSheet && !showSubSheet && !showSpeedSheet) {
            delay(3500)
            controlsVisible = false
        }
    }
    // HUD auto-clear (and restore speed after a long-press 2x boost)
    LaunchedEffect(hudKind) {
        if (hudKind != null) {
            val kind = hudKind
            delay(900)
            if (kind == "speed") applySpeed(playbackSpeed)
            hudKind = null
        }
    }
    // Double-tap flash clear
    LaunchedEffect(doubleTapFlash) {
        if (doubleTapFlash.second > 0) { delay(650); doubleTapFlash = "" to 0L }
    }

    // Periodic progress save (engine-aware)
    LaunchedEffect(playerRef, engineVlc) {
        while (true) {
            delay(5000)
            val cur = video ?: continue
            val dur = currentDurationMs()
            if (dur > 0) runCatching { repo.setProgress(cur.id, currentPositionMs(), dur) }
        }
    }

    fun playNextEpisode(nx: LocalVideo) {
        val resume = nvResumePos(nx)
        fun afterLoaded(nv: LocalVideo) {
            video = nv; onVideoLoaded(nv); ended = false; endedCountdown = 0
            scope.launch {
                val sibs = withContext(Dispatchers.IO) {
                    if (nv.tmdbId != null && nv.tmdbType == "tv") repo.dao.byTmdb(nv.tmdbId, "tv")
                    else if (nv.isTv) repo.dao.allOnce().filter { it.cleanTitle == nv.cleanTitle }
                    else emptyList()
                }
                nextEpisode = findNextEpisode(nv, sibs)
            }
        }
        if (engineVlc) {
            startVlcPlayback(Uri.parse(nx.uriString), resume)
            afterLoaded(nx)
            scope.launch { delay(700); refreshVlcTracks() }
        } else {
            playEpisode(exo = playerRef, next = nx, scope = scope, onLoaded = { afterLoaded(it) }, context = context, resumePos = resume)
        }
    }

    // Ended countdown -> autoplay next
    LaunchedEffect(endedCountdown) {
        if (ended && endedCountdown > 0) {
            delay(1000)
            if (endedCountdown <= 1) {
                nextEpisode?.let { playNextEpisode(it) }
                endedCountdown = 0
            } else endedCountdown -= 1
        }
    }

    fun togglePlay() {
        pokeControls()
        if (engineVlc) {
            val mp = vlcPlayer ?: return
            if (mp.isPlaying) mp.pause() else { if (ended) { mp.setTime(0); ended = false }; mp.play() }
            return
        }
        val p = playerRef ?: return
        if (p.isPlaying) p.pause() else { if (ended) { p.seekTo(0); ended = false }; p.play() }
    }
    fun seekBy(deltaMs: Long) {
        val dur = currentDurationMs()
        val target = (currentPositionMs() + deltaMs).coerceIn(0L, if (dur > 0) dur else Long.MAX_VALUE)
        seekToMs(target)
        pokeControls()
    }
    fun selectAudio(opt: TrackOption) {
        if (engineVlc) {
            runCatching { vlcPlayer?.setAudioTrack(opt.trackIndex) }
            showAudioSheet = false; pokeControls()
            scope.launch { delay(350); refreshVlcTracks() }
            return
        }
        val p = playerRef ?: return
        val tracks = p.currentTracks
        val group = tracks.groups.getOrNull(opt.groupIndex) ?: return
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(opt.trackIndex)))
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .build()
        showAudioSheet = false; pokeControls()
    }
    fun selectSubtitle(opt: TrackOption?) {
        if (engineVlc) {
            runCatching { vlcPlayer?.setSpuTrack(opt?.trackIndex ?: -1) }
            showSubSheet = false; pokeControls()
            scope.launch { delay(350); refreshVlcTracks() }
            return
        }
        val p = playerRef ?: return
        if (opt == null) {
            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
        } else {
            val group = p.currentTracks.groups.getOrNull(opt.groupIndex) ?: return
            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(opt.trackIndex)))
                .build()
        }
        showSubSheet = false; pokeControls()
    }
    fun setSpeed(v: Float) {
        playbackSpeed = v
        applySpeed(v)
        if (repo.settings.playerPrefs.rememberSpeed) repo.settings.lastSpeed = v
        showSpeedSheet = false; pokeControls()
    }
    fun applyBrightness(frac: Float) {
        val lp = activity.window.attributes
        lp.screenBrightness = frac.coerceIn(0.01f, 1f)
        activity.window.attributes = lp
        brightness = frac
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .then(
                if (!locked && !inPip) Modifier.pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { offset ->
                            val w = size.width
                            when {
                                offset.x < w * 0.35f || offset.x > w * 0.65f -> {
                                    // single tap on sides outside centre also toggles (double handled below separately)
                                    controlsVisible = !controlsVisible
                                    if (controlsVisible) pokeControls()
                                }
                                else -> controlsVisible = !controlsVisible
                            }
                        },
                        onDoubleTap = { offset ->
                            val w = size.width
                            val sec = doubleTapSec * 1000L
                            if (offset.x < w * 0.4f) {
                                seekBy(-sec); doubleTapFlash = "-${doubleTapSec}s" to System.currentTimeMillis()
                            } else if (offset.x > w * 0.6f) {
                                seekBy(sec); doubleTapFlash = "+${doubleTapSec}s" to System.currentTimeMillis()
                            } else {
                                togglePlay()
                            }
                            controlsVisible = true
                        },
                        onLongPress = {
                            if (isPlaying) {
                                applySpeed(2f)
                                toastHud("speed", "2× speed", 1f)
                            }
                        },
                        onPress = { /* release handled by tap detection end; restore speed on long-press release below via drag */ },
                    )
                } else Modifier
            )
            .then(
                if (!locked && !inPip) Modifier.pointerInput(Unit) {
                    var axis: String? = null
                    var totalDx = 0f; var totalDy = 0f
                    var seekStartPos = 0L; var volStart = 0; var brightStart = 0.5f
                    detectDragGestures(
                        onDragStart = { offset ->
                            axis = null; totalDx = 0f; totalDy = 0f
                            val p = playerRef
                            seekStartPos = p?.currentPosition ?: 0L
                            pendingSeekStart = seekStartPos
                            volStart = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            brightStart = brightness
                            controlsVisible = true
                        },
                        onDragEnd = {
                            val p = playerRef
                            if (axis == "seek" && p != null) {
                                val dur = if (p.duration > 0) p.duration else 0L
                                val deltaSec = (totalDx / size.width * ((dur.coerceAtLeast(0) / 1000f).coerceAtLeast(60f)))
                                val targetMs = seekStartPos + (deltaSec * 1000).toLong()
                                p.seekTo(targetMs.coerceIn(0L, if (dur > 0) dur else Long.MAX_VALUE))
                            }
                            axis = null; totalDx = 0f; totalDy = 0f
                            // restore speed if long-press boosted (tap detector doesn't signal release; drag end covers most)
                            if (hudKind == "speed") {
                                applySpeed(playbackSpeed); hudKind = null
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            totalDx += dragAmount.x; totalDy += dragAmount.y
                            if (axis == null && (kotlin.math.abs(totalDx) > 24f || kotlin.math.abs(totalDy) > 24f)) {
                                axis = if (kotlin.math.abs(totalDx) > kotlin.math.abs(totalDy)) "seek" else "vertical"
                            }
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            when (axis) {
                                "seek" -> {
                                    val p = playerRef
                                    val dur = if ((p?.duration ?: 0) > 0) p!!.duration else 0L
                                    val totalSec = (dur / 1000f).coerceAtLeast(1f)
                                    val deltaMs = (totalDx / w * totalSec * 1000f).toLong()
                                    val target = (seekStartPos + deltaMs).coerceIn(0L, if (dur > 0) dur else Long.MAX_VALUE)
                                    val sign = if (deltaMs >= 0) "+" else "−"
                                    toastHud("seek", "$sign${Formatters.formatDuration(kotlin.math.abs(deltaMs))}  →  ${Formatters.formatDuration(target)}",
                                        if (dur > 0) target.toFloat() / dur else 0f)
                                }
                                "vertical" -> {
                                    // Need x position: use change.position.x from event
                                    val xFrac = change.position.x / w
                                    if (xFrac < 0.5f) {
                                        val frac = (brightStart - totalDy / h).coerceIn(0.01f, 1f)
                                        applyBrightness(frac)
                                        toastHud("bright", "Brightness ${(frac * 100).toInt()}%", frac)
                                    } else {
                                        val maxV = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                        val v = (volStart + (-totalDy / h * maxV)).toInt().coerceIn(0, maxV)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0)
                                        toastHud("volume", "Volume $v / $maxV", if (maxV > 0) v.toFloat() / maxV else 0f)
                                    }
                                }
                            }
                        },
                    )
                } else Modifier
            )
    ) {
        AndroidView(factory = { videoContainer }, modifier = Modifier.fillMaxSize())

        // Buffering
        if (isBuffering && !inPip) {
            Box(Modifier.align(Alignment.Center), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Accent, modifier = Modifier.size(54.dp), strokeWidth = 4.dp)
            }
        }

        // Double-tap flash
        if (doubleTapFlash.first.isNotBlank()) {
            val isLeft = doubleTapFlash.first.startsWith("-")
            Box(
                Modifier.align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 48.dp).size(76.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(if (isLeft) Icons.Filled.Replay10 else Icons.Filled.Forward10, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                    Text(doubleTapFlash.first, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // HUD
        hudKind?.let { kind ->
            Box(Modifier.align(Alignment.TopCenter).padding(top = 56.dp)) {
                Row(
                    Modifier.clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        when (kind) {
                            "volume" -> Icons.Filled.VolumeUp
                            "bright" -> Icons.Filled.BrightnessHigh
                            "speed" -> Icons.Filled.FastForward
                            else -> Icons.Filled.PlayArrow
                        },
                        contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(hudText, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        LinearProgressIndicator(
                            progress = { hudFraction.coerceIn(0f, 1f) },
                            modifier = Modifier.width(170.dp).height(5.dp).clip(RoundedCornerShape(3.dp)),
                            color = Accent, trackColor = Color.White.copy(alpha = 0.3f),
                        )
                    }
                }
            }
        }

        // Subtitles (custom rendered cues)
        if (cues.isNotEmpty() && !inPip && !engineVlc) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = if (controlsVisible) 92.dp else 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                cues.forEach { line ->
                    Text(
                        text = line,
                        color = Color.White,
                        fontSize = subtitleSizeSp.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }
        }

        // Locked overlay: only unlock affordance
        if (locked && !inPip) {
            Box(Modifier.align(Alignment.TopEnd).padding(14.dp)) {
                CircleBtn(Icons.Filled.LockOpen, "Unlock controls") { locked = false; controlsVisible = true }
            }
            Box(Modifier.align(Alignment.TopStart).padding(14.dp)) {
                Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = Accent, modifier = Modifier.size(16.dp))
                    Text("Controls locked — tap unlock", color = Color.White, fontSize = 12.sp)
                }
            }
        }

        // Centre play/pause flash when paused+visible
        if (!isPlaying && !isBuffering && controlsVisible && !locked && errorMessage == null && !inPip) {
            Box(Modifier.align(Alignment.Center).size(76.dp).clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f)).clickable { togglePlay() },
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(44.dp))
            }
        }

        // Top + bottom controls
        if (!inPip && !locked && controlsVisible) {
            // Top bar
            Row(
                Modifier.align(Alignment.TopCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)))
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { activity.finish() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(28.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        video?.let { it.episodeTitle ?: it.displayTitle } ?: externalTitle ?: "Now playing",
                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1,
                    )
                    val sub = listOfNotNull(
                        video?.takeIf { it.episode != null }?.let { Formatters.seasonEpisode(it.season, it.episode) },
                        video?.year?.toString(),
                        video?.let { Formatters.resolutionLabel(it.width, it.height) }?.takeIf { s -> s.isNotBlank() },
                    ).joinToString(" · ")
                    if (sub.isNotBlank()) Text(sub, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
                }
                CircleBtn(Icons.Filled.Lock, "Lock controls") { locked = true }
                Spacer(Modifier.width(6.dp))
                CircleBtn(Icons.Filled.PictureInPictureAlt, "Picture in picture") { activity.enterPip() }
                Spacer(Modifier.width(6.dp))
                CircleBtn(Icons.Filled.ScreenRotation, "Rotate") {
                    activity.requestedOrientation = when (activity.requestedOrientation) {
                        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        else -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    }
                }
            }

            // Bottom controls
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                CustomSeekBar(
                    pollKey = engineVlc,
                    positionProvider = { currentPositionMs() },
                    durationProvider = { currentDurationMs() },
                    bufferedProvider = { if (engineVlc) 100 else playerRef?.bufferedPercentage ?: 0 },
                    onSeek = { seekToMs(it) },
                    onSeeked = { pokeControls() },
                )
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    PlayerTimeLabel(
                        pollKey = engineVlc,
                        positionProvider = { currentPositionMs() },
                        durationProvider = { currentDurationMs() },
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = { seekBy(-doubleTapSec * 1000L) }) {
                        Icon(Icons.Filled.Replay10, contentDescription = "Back $doubleTapSec seconds", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    IconButton(onClick = { togglePlay() }) {
                        Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                    IconButton(onClick = { seekBy(doubleTapSec * 1000L) }) {
                        Icon(Icons.Filled.Forward10, contentDescription = "Forward $doubleTapSec seconds", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    if (nextEpisode != null) {
                        IconButton(onClick = {
                            nextEpisode?.let { playNextEpisode(it) }
                        }) { Icon(Icons.Filled.SkipNext, contentDescription = "Next episode", tint = Color.White, modifier = Modifier.size(28.dp)) }
                    }
                    Spacer(Modifier.weight(1f))
                    // Subtitle
                    IconButton(onClick = { showSubSheet = true; pokeControls() }) {
                        val anySel = textTracks.any { it.isSelected }
                        Icon(if (anySel) Icons.Filled.ClosedCaption else Icons.Filled.SubtitlesOff,
                            contentDescription = "Subtitles", tint = if (anySel) Accent else Color.White, modifier = Modifier.size(26.dp))
                    }
                    IconButton(onClick = { showAudioSheet = true; pokeControls() }) {
                        Icon(Icons.Filled.Audiotrack, contentDescription = "Audio track", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    TextButton(onClick = { showSpeedSheet = true; pokeControls() }) {
                        Text(if (playbackSpeed == 1f) "1×" else "${playbackSpeed}×", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    IconButton(onClick = {
                        resizeMode = when (resizeMode) {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                        playerView.resizeMode = resizeMode
                        if (engineVlc) {
                            runCatching {
                                vlcPlayer?.videoScale = when (resizeMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> org.videolan.libvlc.MediaPlayer.ScaleType.SURFACE_BEST_FIT
                                    AspectRatioFrameLayout.RESIZE_MODE_FILL -> org.videolan.libvlc.MediaPlayer.ScaleType.SURFACE_FILL
                                    else -> org.videolan.libvlc.MediaPlayer.ScaleType.SURFACE_FILL
                                }
                            }
                        }
                        pokeControls()
                    }) {
                        Icon(Icons.Filled.Fullscreen, contentDescription = "Resize (fit/fill/zoom): $resizeMode", tint = Color.White, modifier = Modifier.size(25.dp))
                    }
                }
            }
        }

        // Error
        errorMessage?.let { msg ->
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.padding(28.dp).clip(RoundedCornerShape(18.dp)).background(Surface1).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Could not play this file", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(msg, color = TextSec, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                    Text("Both the system player and the LibVLC fallback failed on this file. Try another audio track, or open it externally.", color = TextSec, textAlign = TextAlign.Center, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = { openExternal(context, video?.uriString ?: externalUri?.toString(), video?.mimeType ?: "video/*") }) {
                            Text("Open externally", color = Accent)
                        }
                        TextButton(onClick = { activity.finish() }) { Text("Back", color = Color.White) }
                    }
                }
            }
        }

        // Ended / next episode
        if (ended && nextEpisode != null && errorMessage == null) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.width(340.dp).clip(RoundedCornerShape(18.dp)).background(Surface1).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Up next", color = TextSec, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        nextEpisode!!.let { "${Formatters.seasonEpisode(it.season, it.episode)}: ${it.episodeTitle ?: it.displayTitle}" },
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    )
                    if (endedCountdown > 0) Text("Auto-playing in ${endedCountdown}s…", color = Accent, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = {
                            nextEpisode?.let { playNextEpisode(it) }
                        }) { Text("Play now", color = Accent, fontWeight = FontWeight.Bold) }
                        TextButton(onClick = { endedCountdown = 0; ended = false }) { Text("Cancel", color = Color.White) }
                    }
                }
            }
        }
    }

    if (showAudioSheet) {
        ModalBottomSheet(onDismissRequest = { showAudioSheet = false }) {
            TrackSheetColumn(
                title = "Audio track",
                options = audioTracks.map { it.label },
                selectedIndex = audioTracks.indexOfFirst { it.isSelected },
                emptyText = "No audio tracks detected (still loading?).",
                onPick = { idx -> audioTracks.getOrNull(idx)?.let { selectAudio(it) } },
            )
        }
    }
    if (showSubSheet) {
        ModalBottomSheet(onDismissRequest = { showSubSheet = false }) {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Subtitles", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { selectSubtitle(null) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Off", fontWeight = FontWeight.Medium)
                    if (textTracks.none { it.isSelected }) Icon(Icons.Filled.Check, contentDescription = null, tint = Accent)
                }
                textTracks.forEach { opt ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { selectSubtitle(opt) }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(opt.label, fontWeight = FontWeight.Medium)
                        if (opt.isSelected) Icon(Icons.Filled.Check, contentDescription = null, tint = Accent)
                    }
                }
                if (textTracks.isEmpty()) Text("No subtitle tracks. Sidecar .srt/.vtt files next to the video are picked up automatically.", color = TextSec, fontSize = 12.sp)
                DividerRow()
                Text("Subtitle size — ${subtitleSizeSp.toInt()} sp", fontWeight = FontWeight.SemiBold)
                Slider(
                    value = subtitleSizeSp,
                    onValueChange = { subtitleSizeSp = it; repo.settings.playerPrefs = repo.settings.playerPrefs.copy(subtitleSizeSp = it) },
                    valueRange = 13f..28f, steps = 14,
                )
            }
        }
    }
    if (showSpeedSheet) {
        ModalBottomSheet(onDismissRequest = { showSpeedSheet = false }) {
            val speeds = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f)
            TrackSheetColumn(
                title = "Playback speed",
                options = speeds.map { if (it == 1f) "1× (Normal)" else "${it}×" },
                selectedIndex = speeds.indexOfFirst { kotlin.math.abs(it - playbackSpeed) < 0.01f },
                emptyText = "",
                onPick = { idx -> speeds.getOrNull(idx)?.let { setSpeed(it) } },
            )
        }
    }
}

@Composable
private fun DividerRow() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Surface2))
}

@Composable
private fun TrackSheetColumn(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    emptyText: String,
    onPick: (Int) -> Unit,
) {
    Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (options.isEmpty()) Text(emptyText, color = TextSec, style = MaterialTheme.typography.bodyMedium)
        options.forEachIndexed { idx, label ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(if (idx == selectedIndex) Surface2 else Color.Transparent)
                    .clickable { onPick(idx) }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(label, fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Medium)
                if (idx == selectedIndex) Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Accent)
            }
        }
    }
}

@Composable
private fun CircleBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = desc, tint = Color.White, modifier = Modifier.size(22.dp)) }
}

@Composable
private fun disposableEffectForPip(activity: PlayerActivity, onChange: (Boolean) -> Unit) {
    DisposableEffect(activity) {
        activity.onPipModeChanged = onChange
        onDispose { activity.onPipModeChanged = null }
    }
}

private fun formatLabel(label: String?, lang: String?, id: String?): String {
    val parts = listOfNotNull(
        label?.takeIf { it.isNotBlank() },
        lang?.takeIf { it.isNotBlank() && it != "und" },
    )
    val base = if (parts.isNotEmpty()) parts.joinToString(" · ") else (id ?: "Track")
    return base
}

private fun findNextEpisode(cur: LocalVideo, siblings: List<LocalVideo>): LocalVideo? {
    val s = cur.season ?: 1; val e = cur.episode ?: return null
    return siblings.filter { (it.season ?: 1) == s && (it.episode ?: 0) > e }
        .minByOrNull { it.episode ?: Int.MAX_VALUE }
        ?: siblings.filter { (it.season ?: 1) > s }.minWithOrNull(compareBy({ it.season ?: 99 }, { it.episode ?: 99 }))
}

private fun nvResumePos(v: LocalVideo): Long = if (v.isContinueWatching) v.playPositionMs else 0L

@UnstableApi
private fun playEpisode(
    exo: ExoPlayer?,
    next: LocalVideo,
    scope: kotlinx.coroutines.CoroutineScope,
    onLoaded: (LocalVideo) -> Unit,
    context: Context,
    resumePos: Long,
) {
    val p = exo ?: return
    val uri = Uri.parse(next.uriString)
    val subs = mutableListOf<MediaItem.SubtitleConfiguration>()
    // Sidecar subs are (re)resolved on IO briefly; embedded tracks appear via onTracksChanged anyway.
    scope.launch(Dispatchers.IO) {
        Formatters.findSidecarSubtitles(context, uri).forEach { (name, subUri) ->
            val mime = when (name.substringAfterLast('.', "").lowercase()) {
                "vtt" -> androidx.media3.common.MimeTypes.TEXT_VTT
                "ass", "ssa" -> androidx.media3.common.MimeTypes.TEXT_SSA
                else -> androidx.media3.common.MimeTypes.APPLICATION_SUBRIP
            }
            subs += MediaItem.SubtitleConfiguration.Builder(subUri).setMimeType(mime).setLabel(name.substringBeforeLast('.')).build()
        }
        withContext(Dispatchers.Main) {
            val item = MediaItem.Builder().setUri(uri)
                .setSubtitleConfigurations(subs)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(next.episodeTitle ?: next.displayTitle).build())
                .build()
            p.setMediaItem(item)
            if (resumePos > 0) p.seekTo(resumePos)
            p.prepare(); p.play()
            onLoaded(next)
        }
    }
}

/** Resolves a MediaStore/SAF content URI to a real file path for LibVLC (which handles content:// poorly). */
private fun resolveMediaPath(context: Context, uri: Uri): String? {
    if (uri.scheme == "file") return uri.path
    // SAF document/tree URIs encode the volume + relative path in the document id.
    runCatching {
        if (android.provider.DocumentsContract.isDocumentUri(context, uri) ||
            android.provider.DocumentsContract.isTreeUri(uri)
        ) {
            val docId = android.provider.DocumentsContract.getDocumentId(uri)
            val sep = docId.indexOf(':')
            if (sep > 0) {
                val volume = docId.substring(0, sep)
                val relative = docId.substring(sep + 1)
                val root = if (volume == "primary") {
                    android.os.Environment.getExternalStorageDirectory().absolutePath
                } else {
                    "/storage/$volume"
                }
                return "$root/$relative"
            }
        }
    }
    // MediaStore _DATA column (works with media permission on most devices).
    runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(android.provider.MediaStore.MediaColumns.DATA)
                if (idx >= 0) return c.getString(idx)
            }
        }
    }
    return null
}

private fun openExternal(context: Context, uriString: String?, mime: String) {
    val uri = uriString?.let { Uri.parse(it) } ?: return
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mime.ifBlank { "video/*" })
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(intent) }
}

@Composable
private fun CustomSeekBar(
    pollKey: Any?,
    positionProvider: () -> Long,
    durationProvider: () -> Long,
    bufferedProvider: () -> Int,
    onSeek: (Long) -> Unit,
    onSeeked: () -> Unit,
) {
    // Position polling lives here so ticks recompose only this bar, not the whole screen.
    var posMs by remember(pollKey) { mutableLongStateOf(positionProvider().coerceAtLeast(0L)) }
    var durationMs by remember(pollKey) { mutableLongStateOf(durationProvider().coerceAtLeast(0L)) }
    var bufferedPercent by remember(pollKey) { mutableIntStateOf(bufferedProvider()) }
    LaunchedEffect(pollKey) {
        while (true) {
            posMs = positionProvider().coerceAtLeast(0L)
            val d = durationProvider()
            if (d > 0) durationMs = d
            bufferedPercent = bufferedProvider()
            delay(200)
        }
    }
    fun commitSeek(targetMs: Long) {
        onSeek(targetMs)
        posMs = targetMs
        onSeeked()
    }
    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    val fraction = scrubFraction ?: if (durationMs > 0) (posMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    Box(
        Modifier.fillMaxWidth().height(28.dp)
            .pointerInput(durationMs) {
                detectTapGestures(
                    onTap = { offset ->
                        if (durationMs > 0) {
                            val f = (offset.x / size.width).coerceIn(0f, 1f)
                            commitSeek((f * durationMs).toLong())
                        }
                    },
                    onDoubleTap = { /* double-tap handled by surface gesture */ },
                )
            }
            .pointerInput(durationMs) {
                detectDragGestures(
                    onDragStart = { offset ->
                        if (durationMs > 0) {
                            scrubFraction = (offset.x / size.width).coerceIn(0f, 1f)
                        }
                    },
                    onDragEnd = {
                        scrubFraction?.let { f ->
                            if (durationMs > 0) commitSeek((f * durationMs).toLong())
                        }
                        scrubFraction = null
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        if (durationMs > 0) scrubFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        // Track
        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.25f)))
        // Buffered
        Box(Modifier.fillMaxWidth((bufferedPercent / 100f).coerceIn(0f, 1f)).height(4.dp).clip(RoundedCornerShape(2.dp))
            .background(Color.White.copy(alpha = 0.45f)))
        // Played
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Accent))
        // Thumb
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(Modifier.size(if (scrubFraction != null) 18.dp else 14.dp).clip(CircleShape).background(Accent)
                .border(2.dp, Color.White, CircleShape))
        }
        if (scrubFraction != null && durationMs > 0) {
            Text(
                Formatters.formatDuration((scrubFraction!! * durationMs).toLong()),
                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopCenter).clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun PlayerTimeLabel(
    pollKey: Any?,
    positionProvider: () -> Long,
    durationProvider: () -> Long,
) {
    var posMs by remember(pollKey) { mutableLongStateOf(positionProvider().coerceAtLeast(0L)) }
    var durMs by remember(pollKey) { mutableLongStateOf(durationProvider().coerceAtLeast(0L)) }
    LaunchedEffect(pollKey) {
        while (true) {
            posMs = positionProvider().coerceAtLeast(0L)
            val d = durationProvider()
            if (d > 0) durMs = d
            delay(250)
        }
    }
    Text(
        "${Formatters.formatDuration(posMs)} / ${Formatters.formatDuration(durMs)}",
        color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false,
    )
}
