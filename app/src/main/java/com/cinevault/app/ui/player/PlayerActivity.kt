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
        if (player?.isPlaying == true) enterPip()
    }

    override fun onStop() {
        super.onStop()
        if (!isInPictureInPictureMode) {
            player?.pause()
            saveProgressNow()
        }
    }

    override fun onDestroy() {
        saveProgressNow()
        player?.release()
        player = null
        super.onDestroy()
    }

    private fun saveProgressNow() {
        val p = player ?: return
        val id = videoId ?: return
        val pos = p.currentPosition
        val dur = if (p.duration > 0) p.duration else (currentVideo?.durationMs ?: 0L)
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
    onVideoLoaded: (LocalVideo?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var video by remember { mutableStateOf<LocalVideo?>(null) }
    var loaded by remember { mutableStateOf(videoId == null && externalUri == null) }
    var playerRef by remember { mutableStateOf<ExoPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentPos by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var bufferedPercent by remember { mutableIntStateOf(0) }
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

    val playerView = remember { PlayerView(context).apply { useController = false; setShutterBackgroundColor(0) } }

    DisposableEffect(Unit) {
        val initialSpeed = if (repo.settings.playerPrefs.rememberSpeed) repo.settings.lastSpeed
                           else repo.settings.playerPrefs.defaultSpeed
        playbackSpeed = initialSpeed
        val exo = ExoPlayer.Builder(context)
            .setAudioAttributes(androidx.media3.common.AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .build()
        exo.setPlaybackSpeed(initialSpeed)
        playerView.player = exo
        playerRef = exo
        onPlayerCreated(exo)

        val uri = video?.uriString?.let { Uri.parse(it) } ?: externalUri
            ?: videoId?.let { Uri.parse(it) }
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
                    duration = exo.duration.coerceAtLeast(0)
                    if (startPositionMs > 10_000 && exo.currentPosition < 5000) exo.seekTo(startPositionMs)
                }
                if (state == Player.STATE_ENDED) {
                    ended = true
                    endedCountdown = if (repo.settings.playerPrefs.autoPlayNextEpisode && nextEpisode != null) 8 else 0
                }
            }
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlayerError(error: PlaybackException) {
                errorMessage = error.message ?: "Playback error (${error.errorCodeName})"
            }
            override fun onCues(cuesList: MutableList<Cue>) {
                cues = cuesList.mapNotNull { it.text?.toString() }.filter { it.isNotBlank() }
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

    // Polling position
    LaunchedEffect(playerRef) {
        val p = playerRef ?: return@LaunchedEffect
        while (true) {
            currentPos = p.currentPosition.coerceAtLeast(0)
            if (p.duration > 0) duration = p.duration
            bufferedPercent = p.bufferedPercentage
            delay(300)
            // auto-hide controls
            if (controlsVisible && p.isPlaying && !locked && hudKind == null) {
                // handled by separate timer below
            }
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
            if (kind == "speed") playerRef?.setPlaybackSpeed(playbackSpeed)
            hudKind = null
        }
    }
    // Double-tap flash clear
    LaunchedEffect(doubleTapFlash) {
        if (doubleTapFlash.second > 0) { delay(650); doubleTapFlash = "" to 0L }
    }

    // Periodic progress save
    LaunchedEffect(playerRef) {
        val p = playerRef ?: return@LaunchedEffect
        while (true) {
            delay(5000)
            val cur = video ?: continue
            if (p.duration > 0) runCatching { repo.setProgress(cur.id, p.currentPosition, p.duration) }
        }
    }

    // Ended countdown -> autoplay next
    LaunchedEffect(endedCountdown) {
        if (ended && endedCountdown > 0) {
            delay(1000)
            if (endedCountdown <= 1) {
                nextEpisode?.let { nx ->
                    playEpisode(exo = playerRef, next = nx, scope = scope, onLoaded = { nv ->
                        video = nv; onVideoLoaded(nv); ended = false; endedCountdown = 0
                        scope.launch {
                            val sibs = withContext(Dispatchers.IO) {
                                if (nv.tmdbId != null && nv.tmdbType == "tv") repo.dao.byTmdb(nv.tmdbId, "tv")
                                else if (nv.isTv) repo.dao.allOnce().filter { it.cleanTitle == nv.cleanTitle }
                                else emptyList()
                            }
                            nextEpisode = findNextEpisode(nv, sibs)
                        }
                    }, context = context, resumePos = nvResumePos(nx))
                }
                endedCountdown = 0
            } else endedCountdown -= 1
        }
    }

    fun togglePlay() {
        val p = playerRef ?: return
        pokeControls()
        if (p.isPlaying) p.pause() else { if (ended) { p.seekTo(0); ended = false }; p.play() }
    }
    fun seekBy(deltaMs: Long) {
        val p = playerRef ?: return
        val dur = if (p.duration > 0) p.duration else duration
        val target = (p.currentPosition + deltaMs).coerceIn(0L, if (dur > 0) dur else Long.MAX_VALUE)
        p.seekTo(target)
        currentPos = target
        pokeControls()
    }
    fun selectAudio(opt: TrackOption) {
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
        val p = playerRef ?: return
        playbackSpeed = v
        p.setPlaybackSpeed(v)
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
                            val p = playerRef
                            if (p != null && p.isPlaying) {
                                p.setPlaybackSpeed(2f)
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
                            seekStartPos = p?.currentPosition ?: currentPos
                            pendingSeekStart = seekStartPos
                            volStart = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            brightStart = brightness
                            controlsVisible = true
                        },
                        onDragEnd = {
                            val p = playerRef
                            if (axis == "seek" && p != null) {
                                val dur = if (p.duration > 0) p.duration else duration
                                val deltaSec = (totalDx / size.width * ((dur.coerceAtLeast(0) / 1000f).coerceAtLeast(60f)))
                                val targetMs = seekStartPos + (deltaSec * 1000).toLong()
                                // totalDx already is px; compute in onDrag instead for live HUD, seek here:
                                p.seekTo(targetMs.coerceIn(0L, if (dur > 0) dur else Long.MAX_VALUE))
                                currentPos = targetMs.coerceAtLeast(0)
                            }
                            axis = null; totalDx = 0f; totalDy = 0f
                            // restore speed if long-press boosted (tap detector doesn't signal release; drag end covers most)
                            if (hudKind == "speed") {
                                playerRef?.setPlaybackSpeed(playbackSpeed); hudKind = null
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
                                    val dur = if ((p?.duration ?: 0) > 0) p!!.duration else duration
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
        AndroidView(factory = { playerView }, modifier = Modifier.fillMaxSize())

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
        if (cues.isNotEmpty() && !inPip) {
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
                        video?.takeIf { it.episode != null }?.let { "S${it.season ?: 1} · E${it.episode}" },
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
                    positionMs = currentPos, durationMs = duration, bufferedPercent = bufferedPercent,
                    onSeek = { target ->
                        playerRef?.seekTo(target); currentPos = target; pokeControls()
                    },
                    onScrubbing = { scrubbing -> controlsVisible = true },
                )
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        "${Formatters.formatDuration(currentPos)} / ${Formatters.formatDuration(duration)}",
                        color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium,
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
                            nextEpisode?.let { nx ->
                                playEpisode(playerRef, nx, scope, { nv -> video = nv; onVideoLoaded(nv); ended = false }, context, nvResumePos(nx))
                            }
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
                    Text("Some codecs (e.g. certain AV1/HEVC profiles) depend on your device decoders. Try opening it in an external player.", color = TextSec, textAlign = TextAlign.Center, fontSize = 12.sp)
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
                        nextEpisode!!.let { "S${it.season ?: 1} · E${it.episode}: ${it.episodeTitle ?: it.displayTitle}" },
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    )
                    if (endedCountdown > 0) Text("Auto-playing in ${endedCountdown}s…", color = Accent, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = {
                            nextEpisode?.let { nx -> playEpisode(playerRef, nx, scope, { nv -> video = nv; onVideoLoaded(nv); ended = false; endedCountdown = 0 }, context, nvResumePos(nx)) }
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
    positionMs: Long,
    durationMs: Long,
    bufferedPercent: Int,
    onSeek: (Long) -> Unit,
    onScrubbing: (Boolean) -> Unit,
) {
    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    val fraction = scrubFraction ?: if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    Box(
        Modifier.fillMaxWidth().height(28.dp)
            .pointerInput(durationMs) {
                detectTapGestures(
                    onTap = { offset ->
                        if (durationMs > 0) {
                            val f = (offset.x / size.width).coerceIn(0f, 1f)
                            onSeek((f * durationMs).toLong())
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
                            onScrubbing(true)
                        }
                    },
                    onDragEnd = {
                        scrubFraction?.let { f ->
                            if (durationMs > 0) onSeek((f * durationMs).toLong())
                        }
                        scrubFraction = null; onScrubbing(false)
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
