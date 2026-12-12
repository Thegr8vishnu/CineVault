package com.cinevault.app.data.local

import android.content.Context
import android.content.SharedPreferences
import com.cinevault.app.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class PlayerPrefs(
    val doubleTapSeconds: Int = 10,
    val subtitleSizeSp: Float = 18f,
    val defaultSpeed: Float = 1f,
    val rememberSpeed: Boolean = true,
    val autoPlayNextEpisode: Boolean = true,
    val lockOrientationLandscape: Boolean = true,
    /** "auto" = ExoPlayer with LibVLC fallback on codec errors; "exo" / "vlc" force an engine. */
    val engineMode: String = "auto",
)

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("cinevault_settings", Context.MODE_PRIVATE)

    private val _tmdbKey = MutableStateFlow(prefs.getString("tmdb_key", BuildConfig.TMDB_API_KEY) ?: "")
    val tmdbKey: StateFlow<String> = _tmdbKey

    private val _omdbKey = MutableStateFlow(prefs.getString("omdb_key", BuildConfig.OMDB_API_KEY) ?: "")
    val omdbKey: StateFlow<String> = _omdbKey

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version // bump to trigger UI refresh after any change

    fun setTmdbKey(v: String) { prefs.edit().putString("tmdb_key", v.trim()).apply(); _tmdbKey.value = v.trim(); bump() }
    fun setOmdbKey(v: String) { prefs.edit().putString("omdb_key", v.trim()).apply(); _omdbKey.value = v.trim(); bump() }

    var tmdbLanguage: String
        get() = prefs.getString("tmdb_lang", "en-US") ?: "en-US"
        set(v) { prefs.edit().putString("tmdb_lang", v).apply(); bump() }

    var includeAdult: Boolean
        get() = prefs.getBoolean("include_adult", false)
        set(v) { prefs.edit().putBoolean("include_adult", v).apply(); bump() }

    var autoScanOnLaunch: Boolean
        get() = prefs.getBoolean("auto_scan", true)
        set(v) { prefs.edit().putBoolean("auto_scan", v).apply(); bump() }

    var autoMatchAfterScan: Boolean
        get() = prefs.getBoolean("auto_match", true)
        set(v) { prefs.edit().putBoolean("auto_match", v).apply(); bump() }

    var minFileSizeMb: Int
        get() = prefs.getInt("min_size_mb", 10)
        set(v) { prefs.edit().putInt("min_size_mb", v).apply(); bump() }

    var groupEpisodes: Boolean
        get() = prefs.getBoolean("group_episodes", true)
        set(v) { prefs.edit().putBoolean("group_episodes", v).apply(); bump() }

    var playerPrefs: PlayerPrefs
        get() = PlayerPrefs(
            doubleTapSeconds = prefs.getInt("dt_seconds", 10),
            subtitleSizeSp = prefs.getFloat("sub_size", 18f),
            defaultSpeed = prefs.getFloat("def_speed", 1f),
            rememberSpeed = prefs.getBoolean("rem_speed", true),
            autoPlayNextEpisode = prefs.getBoolean("auto_next", true),
            lockOrientationLandscape = prefs.getBoolean("lock_land", true),
            engineMode = prefs.getString("engine_mode", "auto") ?: "auto",
        )
        set(v) {
            prefs.edit()
                .putInt("dt_seconds", v.doubleTapSeconds)
                .putFloat("sub_size", v.subtitleSizeSp)
                .putFloat("def_speed", v.defaultSpeed)
                .putBoolean("rem_speed", v.rememberSpeed)
                .putBoolean("auto_next", v.autoPlayNextEpisode)
                .putBoolean("lock_land", v.lockOrientationLandscape)
                .putString("engine_mode", v.engineMode)
                .apply()
            bump()
        }

    var lastSpeed: Float
        get() = prefs.getFloat("last_speed", 1f)
        set(v) { prefs.edit().putFloat("last_speed", v).apply() }

    /** Persisted SAF folder tree URIs (string set). */
    var folderUris: Set<String>
        get() = prefs.getStringSet("folder_uris", emptySet()) ?: emptySet()
        set(v) { prefs.edit().putStringSet("folder_uris", v).apply(); bump() }

    var onboardingDone: Boolean
        get() = prefs.getBoolean("onboarding_done", false)
        set(v) { prefs.edit().putBoolean("onboarding_done", v).apply() }

    var bannerDismissedAtLeastOnce: Boolean
        get() = prefs.getBoolean("tmdb_banner_dismissed", false)
        set(v) { prefs.edit().putBoolean("tmdb_banner_dismissed", v).apply(); bump() }

    private fun bump() { _version.value = _version.value + 1 }
}
