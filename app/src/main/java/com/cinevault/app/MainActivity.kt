package com.cinevault.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import com.cinevault.app.data.local.LocalVideo
import com.cinevault.app.data.repo.LibraryRepository
import com.cinevault.app.ui.player.PlayerActivity
import com.cinevault.app.ui.screens.DetailsScreen
import com.cinevault.app.ui.screens.FilesScreen
import com.cinevault.app.ui.screens.HomeScreen
import com.cinevault.app.ui.screens.LibraryScreen
import com.cinevault.app.ui.screens.OnboardingScreen
import com.cinevault.app.ui.screens.SearchScreen
import com.cinevault.app.ui.screens.SettingsScreen
import com.cinevault.app.ui.theme.Accent
import com.cinevault.app.ui.theme.Bg
import com.cinevault.app.ui.theme.CineVaultTheme
import com.cinevault.app.ui.theme.Surface2
import com.cinevault.app.ui.theme.TextSec
import kotlinx.coroutines.launch

enum class Tab { HOME, FILES, LIBRARY, SETTINGS }

enum class LibraryFilter { ALL, MOVIES, TV, FAVORITES, WATCHLIST, UNMATCHED, CONTINUE, FOLDER }

data class ScreenState(
    val tab: Tab = Tab.HOME,
    val detailsVideoId: String? = null,
    val libraryFilter: LibraryFilter = LibraryFilter.ALL,
    val folderPath: String? = null,
    val searchOpen: Boolean = false,
)

/** Prefer the device's highest refresh rate (e.g. 120 Hz) for smoother scrolling/playback. */
fun applyMaxRefreshRate(activity: ComponentActivity) {
    runCatching {
        if (Build.VERSION.SDK_INT >= 30) {
            val best = activity.display?.supportedModes?.maxByOrNull { it.refreshRate }
            if (best != null) {
                val lp = activity.window.attributes
                lp.preferredDisplayModeId = best.modeId
                activity.window.attributes = lp
            }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyMaxRefreshRate(this)
        enableEdgeToEdge(statusBarStyle = androidx.activity.SystemBarStyle.dark(AndroidColor.TRANSPARENT))
        val repo = (application as CineVaultApp).repository
        setContent {
            CineVaultTheme {
                Surface(Modifier.fillMaxSize(), color = Bg) {
                    CineVaultRoot(repo)
                }
            }
        }
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        // Deep link / VIEW intents are handled on the PlayerActivity side; Main just exists.
        intent?.data?.toString()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    companion object {
        fun hasVideoPermission(context: android.content.Context): Boolean {
            val perm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO
                       else Manifest.permission.READ_EXTERNAL_STORAGE
            return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
        fun permissionToRequest(): String =
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO
            else Manifest.permission.READ_EXTERNAL_STORAGE
    }
}

@Composable
fun CineVaultRoot(repo: LibraryRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsVersion by repo.settings.version.collectAsState()
    @Suppress("UNUSED_EXPRESSION") settingsVersion // read to recompose on settings writes

    var hasPermission by remember { mutableStateOf(MainActivity.hasVideoPermission(context)) }
    var permissionAsked by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf(ScreenState()) }
    val videos by repo.allVideos.collectAsState(initial = emptyList())
    val scanState by repo.scanState.collectAsState()
    val matchState by repo.matchState.collectAsState()

    fun navigate(new: ScreenState) { screen = new }
    fun goTab(tab: Tab) { screen = ScreenState(tab = tab) }
    fun openDetails(videoId: String) { screen = screen.copy(detailsVideoId = videoId, searchOpen = false) }
    fun openLibrary(filter: LibraryFilter, folder: String? = null) {
        screen = ScreenState(tab = Tab.LIBRARY, libraryFilter = filter, folderPath = folder)
    }
    fun playVideo(video: LocalVideo) {
        val intent = PlayerActivity.createIntent(context, video, repo.settings.playerPrefs)
        context.startActivity(intent)
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        permissionAsked = true
        if (granted) {
            scope.launch {
                repo.scanLibrary()
                if (repo.settings.autoMatchAfterScan) repo.matchUnmatched()
            }
        }
    }

    // SAF folder picker (used by Onboarding + Settings "Add folder")
    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val prefs = repo.settings
            prefs.folderUris = prefs.folderUris + uri.toString()
            scope.launch {
                repo.scanLibrary()
                if (prefs.autoMatchAfterScan) repo.matchUnmatched()
            }
        }
    }

    // First launch / no permission yet
    val needsOnboarding = !hasPermission && repo.settings.folderUris.isEmpty()
    if (needsOnboarding) {
        OnboardingScreen(
            permissionDenied = permissionAsked,
            onAllow = { permLauncher.launch(MainActivity.permissionToRequest()) },
            onOpenSettings = {
                runCatching {
                    context.startActivity(
                        Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.parse("package:${context.packageName}"))
                    )
                }
            },
            onPickFolder = { folderLauncher.launch(null) },
        )
        return
    }

    LaunchedEffect(Unit) {
        if (hasPermission && repo.settings.autoScanOnLaunch && videos.isEmpty()) {
            repo.scanLibrary()
            if (repo.settings.autoMatchAfterScan) repo.matchUnmatched()
        }
    }

    BackHandler(enabled = screen.detailsVideoId != null || screen.searchOpen || screen.libraryFilter == LibraryFilter.FOLDER) {
        screen = when {
            screen.detailsVideoId != null -> screen.copy(detailsVideoId = null)
            screen.searchOpen -> screen.copy(searchOpen = false)
            else -> ScreenState(tab = Tab.FILES)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                // No Crossfade: instant screen switches avoid double-composition jank.
                run {
                    val isDetails = screen.detailsVideoId != null
                    val tab = screen.tab
                    when {
                        isDetails -> {
                            val v = videos.firstOrNull { it.id == screen.detailsVideoId }
                            if (v != null) {
                                DetailsScreen(
                                    repo = repo, video = v, allVideos = videos,
                                    onBack = { screen = screen.copy(detailsVideoId = null) },
                                    onPlay = { playVideo(it) },
                                    onOpenVideo = { openDetails(it.id) },
                                    onOpenLibrary = { openLibrary(it) },
                                )
                            }
                        }
                        screen.searchOpen -> SearchScreen(
                            videos = videos, repo = repo,
                            onClose = { screen = screen.copy(searchOpen = false) },
                            onOpenVideo = { openDetails(it.id) },
                            onPlay = { playVideo(it) },
                        )
                        else -> when (tab) {
                            Tab.HOME -> HomeScreen(
                                videos = videos, repo = repo,
                                scanState = scanState, matchState = matchState,
                                onOpenVideo = { openDetails(it.id) },
                                onPlay = { playVideo(it) },
                                onSearch = { screen = screen.copy(searchOpen = true) },
                                onOpenLibrary = { openLibrary(it) },
                                onOpenSettings = { goTab(Tab.SETTINGS) },
                                onRescan = { scope.launch { repo.scanLibrary(); if (repo.settings.autoMatchAfterScan) repo.matchUnmatched() } },
                            )
                            Tab.FILES -> FilesScreen(
                                videos = videos,
                                onOpenFolder = { folder -> openLibrary(LibraryFilter.FOLDER, folder) },
                            )
                            Tab.LIBRARY -> LibraryScreen(
                                videos = videos, repo = repo,
                                initialFilter = screen.libraryFilter,
                                folderPath = screen.folderPath,
                                onOpenVideo = { openDetails(it.id) },
                                onPlay = { playVideo(it) },
                                onOpenSearch = { screen = screen.copy(searchOpen = true) },
                            )
                            Tab.SETTINGS -> SettingsScreen(
                                repo = repo, videos = videos,
                                onAddFolder = { folderLauncher.launch(null) },
                                onRescan = { scope.launch { repo.scanLibrary(); if (repo.settings.autoMatchAfterScan) repo.matchUnmatched() } },
                                onRematchAll = { scope.launch { repo.matchUnmatched(forceAll = false) } },
                            )
                        }
                    }
                }
            }
            if (screen.detailsVideoId == null && !screen.searchOpen) {
                BottomNav(
                    current = screen.tab,
                    onSelect = { goTab(it) },
                )
            }
        }
    }
}

@Composable
private fun BottomNav(current: Tab, onSelect: (Tab) -> Unit) {
    Box(
        Modifier.fillMaxWidth().background(Bg).navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.fillMaxWidth(0.96f).clip(RoundedCornerShape(32.dp)).background(Surface2.copy(alpha = 0.92f))
                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(32.dp))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavItem(Icons.Filled.SmartDisplay, "Home", current == Tab.HOME) { onSelect(Tab.HOME) }
            NavItem(Icons.Filled.Folder, "Files", current == Tab.FILES) { onSelect(Tab.FILES) }
            NavItem(Icons.Filled.Storage, "Library", current == Tab.LIBRARY) { onSelect(Tab.LIBRARY) }
            NavItem(Icons.Filled.Settings, "Settings", current == Tab.SETTINGS) { onSelect(Tab.SETTINGS) }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .background(if (selected) Accent.copy(alpha = 0.18f) else Color.Transparent)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) Accent else TextSec, modifier = Modifier.size(23.dp))
        Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Color.White else TextSec)
    }
}

fun folderDisplayName(treeUriString: String, context: android.content.Context): String {
    val doc = runCatching { DocumentFile.fromTreeUri(context, Uri.parse(treeUriString)) }.getOrNull()
    return doc?.name ?: "Folder"
}
