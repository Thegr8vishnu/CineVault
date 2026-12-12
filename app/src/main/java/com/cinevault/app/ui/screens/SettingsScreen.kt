package com.cinevault.app.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinevault.app.BuildConfig
import com.cinevault.app.data.local.LocalVideo
import com.cinevault.app.data.local.PlayerPrefs
import com.cinevault.app.data.repo.LibraryRepository
import com.cinevault.app.data.tmdb.TmdbClient
import com.cinevault.app.folderDisplayName
import com.cinevault.app.ui.theme.Accent
import com.cinevault.app.ui.theme.Bg
import com.cinevault.app.ui.theme.Surface1
import com.cinevault.app.ui.theme.Surface2
import com.cinevault.app.ui.theme.TextSec
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    repo: LibraryRepository,
    videos: List<LocalVideo>,
    onAddFolder: () -> Unit,
    onRescan: () -> Unit,
    onRematchAll: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsVersion by repo.settings.version.collectAsState()
    @Suppress("UNUSED_EXPRESSION") settingsVersion
    val tmdbKeyFlow by repo.settings.tmdbKey.collectAsState()
    val omdbKeyFlow by repo.settings.omdbKey.collectAsState()

    var tmdbKeyText by remember(tmdbKeyFlow) { mutableStateOf(tmdbKeyFlow) }
    var omdbKeyText by remember(omdbKeyFlow) { mutableStateOf(omdbKeyFlow) }
    var keyStatus by remember { mutableStateOf<String?>(null) }
    var testingKey by remember { mutableStateOf(false) }
    var confirmClearMeta by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val lang = repo.settings.tmdbLanguage
    val playerPrefs = repo.settings.playerPrefs

    Column(
        Modifier.fillMaxSize().background(Bg).statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 14.dp))

        // ---------------- TMDB ----------------
        SectionTitle("TMDB metadata")
        SettingsCard {
            Text("TMDB API key", fontWeight = FontWeight.SemiBold)
            Text(
                "Free at themoviedb.org → Settings → API. Posters, plots, cast and ratings are fetched with it and cached on-device.",
                color = TextSec, style = MaterialTheme.typography.bodySmall,
            )
            OutlinedTextField(
                value = tmdbKeyText, onValueChange = { tmdbKeyText = it },
                placeholder = { Text("Paste API key (v3)", color = TextSec) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        repo.settings.setTmdbKey(tmdbKeyText)
                        keyStatus = if (tmdbKeyText.isBlank()) "Key cleared." else "Key saved on this device."
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
                ) { Text("Save key") }
                OutlinedButton(onClick = {
                    if (tmdbKeyText.isBlank()) { keyStatus = "Enter a key first."; return@OutlinedButton }
                    testingKey = true; keyStatus = null
                    scope.launch {
                        val ok = runCatching { TmdbClient(tmdbKeyText.trim()).validateKey(lang) }.getOrDefault(false)
                        keyStatus = if (ok) "✓ Key works. Use “Fetch metadata” below to match your library."
                                      else "✗ TMDB rejected this key. Double-check you pasted the v3 API key (not the read token)."
                        testingKey = false
                    }
                }) { Text(if (testingKey) "Testing…" else "Test key") }
            }
            keyStatus?.let { Text(it, color = if (it.startsWith("✓")) Accent else TextSec, style = MaterialTheme.typography.bodySmall) }
            if (BuildConfig.TMDB_API_KEY.isNotBlank()) {
                Text("A key is baked into this build; saving above overrides it on this device.", color = TextSec, fontSize = 11.sp)
            }

            Divider(color = Surface2)
            LanguagePicker(current = lang, onSelect = { repo.settings.tmdbLanguage = it })
            SwitchRow("Include adult titles in search", repo.settings.includeAdult) { repo.settings.includeAdult = it }

            Spacer(Modifier.height(4.dp))
            Text("OMDB API key (optional)", fontWeight = FontWeight.SemiBold)
            Text("If set, real IMDb ratings are shown next to TMDB scores. Free at omdbapi.com.", color = TextSec, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(
                value = omdbKeyText, onValueChange = { omdbKeyText = it },
                placeholder = { Text("OMDB key (optional)", color = TextSec) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation(),
            )
            Button(onClick = { repo.settings.setOmdbKey(omdbKeyText) },
                colors = ButtonDefaults.buttonColors(containerColor = Surface2, contentColor = Color.White)) {
                Text("Save OMDB key")
            }
        }

        // ---------------- Library ----------------
        SectionTitle("Library")
        SettingsCard {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { busy = true; onRescan(); scope.launch { kotlinx.coroutines.delay(600); busy = false } },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
                    modifier = Modifier.weight(1f),
                ) { Icon(Icons.Filled.Refresh, contentDescription = null); Spacer(Modifier.height(0.dp)); Text(if (busy) "Scanning…" else "Rescan") }
                OutlinedButton(onClick = { onRematchAll() }, modifier = Modifier.weight(1f)) {
                    Text("Fetch metadata")
                }
            }
            Text(
                "${videos.size} videos · ${videos.count { it.isMatched }} matched · ${videos.count { !it.isMatched }} unmatched",
                color = TextSec, style = MaterialTheme.typography.bodySmall,
            )
            SwitchRow("Auto-scan on launch", repo.settings.autoScanOnLaunch) { repo.settings.autoScanOnLaunch = it }
            SwitchRow("Auto-match with TMDB after scan", repo.settings.autoMatchAfterScan) { repo.settings.autoMatchAfterScan = it }
            SwitchRow("Group episodes into series", repo.settings.groupEpisodes) { repo.settings.groupEpisodes = it }
            Text("Minimum file size", fontWeight = FontWeight.SemiBold)
            Text("Smaller files (samples, clips) are ignored during scans.", color = TextSec, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 10, 50, 100).forEach { mb ->
                    val selected = repo.settings.minFileSizeMb == mb
                    Box(
                        Modifier.clip(RoundedCornerShape(16.dp)).background(if (selected) Accent else Surface2)
                            .clickable { repo.settings.minFileSizeMb = mb }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(if (mb == 0) "Any" else "${mb} MB", color = if (selected) Color.Black else Color.White, fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
            TextButton(onClick = { confirmClearMeta = true }) {
                Text("Clear all TMDB metadata", color = Color(0xFFF2A0A0))
            }
        }

        // ---------------- Folders ----------------
        SectionTitle("Folders")
        SettingsCard {
            Text("MediaStore already finds videos in Movies, Downloads, DCIM and similar. Add extra folders here for anything it has not indexed (e.g. a USB drive or WhatsApp folder).", color = TextSec, style = MaterialTheme.typography.bodySmall)
            val uris = repo.settings.folderUris.toList()
            if (uris.isEmpty()) {
                Text("No extra folders added.", color = TextSec, style = MaterialTheme.typography.bodySmall)
            } else {
                uris.forEach { uriStr ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()) {
                        Text(folderDisplayName(uriStr, context), fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(uriStr), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                            repo.settings.folderUris = repo.settings.folderUris - uriStr
                        }) { Icon(Icons.Filled.Delete, contentDescription = "Remove folder", tint = Color(0xFFF2A0A0)) }
                    }
                }
            }
            Button(onClick = onAddFolder, colors = ButtonDefaults.buttonColors(containerColor = Surface2, contentColor = Color.White)) {
                Icon(Icons.Filled.Add, contentDescription = null); Text("Add folder")
            }
        }

        // ---------------- Player ----------------
        SectionTitle("Player")
        SettingsCard {
            Text("Double-tap seek", fontWeight = FontWeight.SemiBold)
            ChipRow(listOf(5, 10, 15, 20), playerPrefs.doubleTapSeconds, suffix = "s") { v ->
                repo.settings.playerPrefs = playerPrefs.copy(doubleTapSeconds = v)
            }
            Text("Default speed", fontWeight = FontWeight.SemiBold)
            ChipRow(listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f), playerPrefs.defaultSpeed, suffix = "×") { v ->
                repo.settings.playerPrefs = playerPrefs.copy(defaultSpeed = v)
            }
            Text("Subtitle size — ${playerPrefs.subtitleSizeSp.toInt()} sp", fontWeight = FontWeight.SemiBold)
            Slider(
                value = playerPrefs.subtitleSizeSp,
                onValueChange = { repo.settings.playerPrefs = playerPrefs.copy(subtitleSizeSp = it) },
                valueRange = 13f..28f, steps = 14,
            )
            SwitchRow("Remember last speed", playerPrefs.rememberSpeed) {
                repo.settings.playerPrefs = playerPrefs.copy(rememberSpeed = it)
            }
            SwitchRow("Auto-play next episode", playerPrefs.autoPlayNextEpisode) {
                repo.settings.playerPrefs = playerPrefs.copy(autoPlayNextEpisode = it)
            }
            SwitchRow("Lock to landscape in player", playerPrefs.lockOrientationLandscape) {
                repo.settings.playerPrefs = playerPrefs.copy(lockOrientationLandscape = it)
            }
            Text("Playback engine", fontWeight = FontWeight.SemiBold)
            Text(
                "Auto = ExoPlayer first, LibVLC fallback when a codec fails (4K HEVC, E-AC3/DTS…). VLC-only forces the universal engine.",
                color = TextSec, style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("auto" to "Auto", "exo" to "ExoPlayer", "vlc" to "VLC").forEach { (mode, label) ->
                    val selected = playerPrefs.engineMode == mode
                    Box(
                        Modifier.clip(RoundedCornerShape(16.dp)).background(if (selected) Accent else Surface2)
                            .clickable { repo.settings.playerPrefs = playerPrefs.copy(engineMode = mode) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(label, color = if (selected) Color.Black else Color.White, fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
            Text(
                "Gestures: swipe left/right to seek · swipe right edge for volume · swipe left edge for brightness · double-tap sides to skip · long-press for 2×.",
                color = TextSec, style = MaterialTheme.typography.bodySmall,
            )
        }

        // ---------------- About ----------------
        SectionTitle("About")
        SettingsCard {
            Text("CineVault ${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.SemiBold)
            Text("Local media library. Your files never leave the device except TMDB/OMDB lookups by title.", color = TextSec, style = MaterialTheme.typography.bodySmall)
            Text(
                "This product uses the TMDB API but is not endorsed or certified by TMDB. Artwork and ratings are provided by TMDB.",
                color = TextSec, fontSize = 11.sp,
            )
        }
        Spacer(Modifier.height(28.dp))
    }

    if (confirmClearMeta) {
        AlertDialog(
            onDismissRequest = { confirmClearMeta = false },
            title = { Text("Clear TMDB metadata?") },
            text = { Text("Posters, plots, cast and matches will be removed from every title. Your files and watch progress are kept. You can fetch again anytime.") },
            confirmButton = {
                TextButton(onClick = { confirmClearMeta = false; scope.launch { repo.clearAllMetadata() } }) { Text("Clear", color = Color(0xFFF2A0A0)) }
            },
            dismissButton = { TextButton(onClick = { confirmClearMeta = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
        color = Accent, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1)
            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = Accent))
    }
}

@Composable
private fun <T : Any> ChipRow(options: List<T>, selected: T, suffix: String, onSelect: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { opt ->
            val isSel = opt == selected
            Box(
                Modifier.clip(RoundedCornerShape(16.dp)).background(if (isSel) Accent else Surface2)
                    .clickable { onSelect(opt) }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text("$opt$suffix", color = if (isSel) Color.Black else Color.White, fontSize = 13.sp,
                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguagePicker(current: String, onSelect: (String) -> Unit) {
    val languages = listOf(
        "en-US" to "English (US)", "en-GB" to "English (UK)", "hi-IN" to "Hindi",
        "te-IN" to "Telugu", "ta-IN" to "Tamil", "kn-IN" to "Kannada", "ml-IN" to "Malayalam",
        "bn-IN" to "Bengali", "mr-IN" to "Marathi", "es-ES" to "Spanish", "fr-FR" to "French",
        "de-DE" to "German", "ja-JP" to "Japanese", "ko-KR" to "Korean", "zh-CN" to "Chinese",
    )
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Metadata language", fontWeight = FontWeight.SemiBold)
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = languages.firstOrNull { it.first == current }?.second ?: current,
                onValueChange = {}, readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(),
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                languages.forEach { (code, label) ->
                    DropdownMenuItem(
                        text = { Text("$label  ($code)") },
                        onClick = { onSelect(code); expanded = false },
                    )
                }
            }
        }
        Text("Changing language affects future fetches. Re-run “Fetch metadata” after clearing to repopulate.", color = TextSec, fontSize = 11.sp)
    }
}
