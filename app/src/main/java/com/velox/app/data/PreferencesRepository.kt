package com.velox.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.veloxDataStore: DataStore<Preferences> by preferencesDataStore(name = "velox_prefs")

enum class DecoderMode(val label: String, val description: String) {
    AUTO("Auto (Smart HW)", "Hardware accelerated with software fallback"),
    HARDWARE_FULL("Hardware (Full)", "Best battery & 4K HDR performance"),
    HARDWARE_DECODING("Hardware (Decode)", "HW decoding with SW video filters"),
    SOFTWARE("Software (CPU)", "Maximum compatibility for exotic codecs")
}

enum class SubtitleSize(val label: String, val vlcRelFontSize: Int, val previewSp: Float) {
    TINY("Tiny", 23, 12f),
    SMALL("Small", 20, 14f),
    MEDIUM("Medium", 16, 17f),
    LARGE("Large", 13, 21f),
    HUGE("Huge", 10, 25f)
}

enum class SubtitleColor(val label: String, val hexColor: Int) {
    WHITE("White", 0xFFFFFF),
    YELLOW("Gold", 0xFFD84D),
    CREAM("Cream", 0xFFF2D6),
    CYAN("Ice", 0x7DD3FC),
    GREEN("Mint", 0x9BF6B0)
}

enum class SubtitleOutline(val label: String, val thickness: Int) {
    NONE("None", 0),
    THIN("Thin", 2),
    MEDIUM("Medium", 4),
    THICK("Thick", 6)
}

enum class SubtitlePosition(val label: String, val marginPx: Int) {
    LOW("Low", 0),
    DEFAULT("Default", 24),
    HIGH("High", 72),
    HIGHER("Higher", 128)
}

enum class SubtitlePreset(
    val label: String,
    val size: SubtitleSize,
    val color: SubtitleColor,
    val bgOpacity: Int,
    val outline: SubtitleOutline,
    val shadow: Boolean,
    val bold: Boolean,
    val position: SubtitlePosition
) {
    NETFLIX(
        label = "Netflix",
        size = SubtitleSize.MEDIUM,
        color = SubtitleColor.WHITE,
        bgOpacity = 0,
        outline = SubtitleOutline.MEDIUM,
        shadow = true,
        bold = false,
        position = SubtitlePosition.DEFAULT
    ),
    CINEMA_GOLD(
        label = "Cinema Gold",
        size = SubtitleSize.MEDIUM,
        color = SubtitleColor.YELLOW,
        bgOpacity = 90,
        outline = SubtitleOutline.THIN,
        shadow = true,
        bold = true,
        position = SubtitlePosition.DEFAULT
    ),
    HIGH_CONTRAST(
        label = "High Contrast",
        size = SubtitleSize.LARGE,
        color = SubtitleColor.WHITE,
        bgOpacity = 204,
        outline = SubtitleOutline.THIN,
        shadow = false,
        bold = true,
        position = SubtitlePosition.DEFAULT
    ),
    MINIMAL_GLASS(
        label = "Minimal",
        size = SubtitleSize.SMALL,
        color = SubtitleColor.CREAM,
        bgOpacity = 115,
        outline = SubtitleOutline.NONE,
        shadow = false,
        bold = false,
        position = SubtitlePosition.LOW
    ),
    ANIME_CRISP(
        label = "Anime Crisp",
        size = SubtitleSize.MEDIUM,
        color = SubtitleColor.WHITE,
        bgOpacity = 0,
        outline = SubtitleOutline.THICK,
        shadow = true,
        bold = true,
        position = SubtitlePosition.DEFAULT
    )
}

data class VeloxSettings(
    val decoderMode: DecoderMode = DecoderMode.AUTO,
    val subtitleSize: SubtitleSize = SubtitleSize.MEDIUM,
    val subtitleColor: SubtitleColor = SubtitleColor.WHITE,
    val subtitleBgOpacity: Int = 0, // Netflix style default (0..255)
    val subtitleBold: Boolean = false,
    val subtitleOutline: SubtitleOutline = SubtitleOutline.MEDIUM,
    val subtitleShadow: Boolean = true,
    val subtitlePosition: SubtitlePosition = SubtitlePosition.DEFAULT,
    val doubleTapSeekSec: Int = 10,
    val holdSpeedMultiplier: Float = 2.0f,
    val defaultSequentialMode: Boolean = true,
    val defaultConnectionCount: Int = 4,
    // Remembered player preferences across all videos
    val savedBrightness: Float = -1f,
    val savedVolume: Float = -1f,
    val savedPlaybackRate: Float = 1.0f,
    val savedAspectMode: String = "FIT",
    val preferredAudioKeyword: String = "",
    val preferredSubtitleEnabled: Boolean = true,
    val preferredSubtitleKeyword: String = "",
    // Optional free TMDB API key (built-in iTunes + TVMaze work without any key!)
    val tmdbApiKey: String = "",
    // Local library folders scanned via Android SAF (OpenDocumentTree)
    val watchedFolders: Set<String> = emptySet()
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DECODER_MODE = stringPreferencesKey("decoder_mode")
        val SUBTITLE_SIZE = stringPreferencesKey("subtitle_size")
        val SUBTITLE_COLOR = stringPreferencesKey("subtitle_color")
        val SUBTITLE_BG_OPACITY = intPreferencesKey("subtitle_bg_opacity")
        val SUBTITLE_BOLD = booleanPreferencesKey("subtitle_bold")
        val SUBTITLE_OUTLINE = stringPreferencesKey("subtitle_outline")
        val SUBTITLE_SHADOW = booleanPreferencesKey("subtitle_shadow")
        val SUBTITLE_POSITION = stringPreferencesKey("subtitle_position")
        val DOUBLE_TAP_SEEK_SEC = intPreferencesKey("double_tap_seek_sec")
        val DEFAULT_SEQUENTIAL = booleanPreferencesKey("default_sequential")
        val DEFAULT_CONNECTIONS = intPreferencesKey("default_connections")
        val SAVED_BRIGHTNESS = floatPreferencesKey("saved_brightness")
        val SAVED_VOLUME = floatPreferencesKey("saved_volume")
        val SAVED_PLAYBACK_RATE = floatPreferencesKey("saved_playback_rate")
        val SAVED_ASPECT_MODE = stringPreferencesKey("saved_aspect_mode")
        val PREFERRED_AUDIO_KEYWORD = stringPreferencesKey("preferred_audio_keyword")
        val PREFERRED_SUB_ENABLED = booleanPreferencesKey("preferred_sub_enabled")
        val PREFERRED_SUB_KEYWORD = stringPreferencesKey("preferred_sub_keyword")
        val TMDB_API_KEY = stringPreferencesKey("tmdb_api_key")
        val WATCHED_FOLDERS = stringSetPreferencesKey("watched_folders")
    }

    val settingsFlow: Flow<VeloxSettings> = context.veloxDataStore.data.map { prefs ->
        VeloxSettings(
            decoderMode = prefs[Keys.DECODER_MODE]?.let {
                runCatching { DecoderMode.valueOf(it) }.getOrNull()
            } ?: DecoderMode.AUTO,
            subtitleSize = prefs[Keys.SUBTITLE_SIZE]?.let {
                runCatching { SubtitleSize.valueOf(it) }.getOrNull()
            } ?: SubtitleSize.MEDIUM,
            subtitleColor = prefs[Keys.SUBTITLE_COLOR]?.let {
                runCatching { SubtitleColor.valueOf(it) }.getOrNull()
            } ?: SubtitleColor.WHITE,
            subtitleBgOpacity = prefs[Keys.SUBTITLE_BG_OPACITY] ?: 0,
            subtitleBold = prefs[Keys.SUBTITLE_BOLD] ?: false,
            subtitleOutline = prefs[Keys.SUBTITLE_OUTLINE]?.let {
                runCatching { SubtitleOutline.valueOf(it) }.getOrNull()
            } ?: SubtitleOutline.MEDIUM,
            subtitleShadow = prefs[Keys.SUBTITLE_SHADOW] ?: true,
            subtitlePosition = prefs[Keys.SUBTITLE_POSITION]?.let {
                runCatching { SubtitlePosition.valueOf(it) }.getOrNull()
            } ?: SubtitlePosition.DEFAULT,
            doubleTapSeekSec = prefs[Keys.DOUBLE_TAP_SEEK_SEC] ?: 10,
            defaultSequentialMode = prefs[Keys.DEFAULT_SEQUENTIAL] ?: true,
            defaultConnectionCount = prefs[Keys.DEFAULT_CONNECTIONS] ?: 4,
            savedBrightness = prefs[Keys.SAVED_BRIGHTNESS] ?: -1f,
            savedVolume = prefs[Keys.SAVED_VOLUME] ?: -1f,
            savedPlaybackRate = prefs[Keys.SAVED_PLAYBACK_RATE] ?: 1.0f,
            savedAspectMode = prefs[Keys.SAVED_ASPECT_MODE] ?: "FIT",
            preferredAudioKeyword = prefs[Keys.PREFERRED_AUDIO_KEYWORD] ?: "",
            preferredSubtitleEnabled = prefs[Keys.PREFERRED_SUB_ENABLED] ?: true,
            preferredSubtitleKeyword = prefs[Keys.PREFERRED_SUB_KEYWORD] ?: "",
            tmdbApiKey = prefs[Keys.TMDB_API_KEY] ?: "",
            watchedFolders = prefs[Keys.WATCHED_FOLDERS] ?: emptySet()
        )
    }

    suspend fun setDecoderMode(mode: DecoderMode) {
        context.veloxDataStore.edit { it[Keys.DECODER_MODE] = mode.name }
    }

    suspend fun setSubtitleSize(size: SubtitleSize) {
        context.veloxDataStore.edit { it[Keys.SUBTITLE_SIZE] = size.name }
    }

    suspend fun setSubtitleColor(color: SubtitleColor) {
        context.veloxDataStore.edit { it[Keys.SUBTITLE_COLOR] = color.name }
    }

    suspend fun setSubtitleBgOpacity(opacity: Int) {
        context.veloxDataStore.edit { it[Keys.SUBTITLE_BG_OPACITY] = opacity.coerceIn(0, 255) }
    }

    suspend fun setSubtitleBold(bold: Boolean) {
        context.veloxDataStore.edit { it[Keys.SUBTITLE_BOLD] = bold }
    }

    suspend fun setSubtitleOutline(outline: SubtitleOutline) {
        context.veloxDataStore.edit { it[Keys.SUBTITLE_OUTLINE] = outline.name }
    }

    suspend fun setSubtitleShadow(enabled: Boolean) {
        context.veloxDataStore.edit { it[Keys.SUBTITLE_SHADOW] = enabled }
    }

    suspend fun setSubtitlePosition(position: SubtitlePosition) {
        context.veloxDataStore.edit { it[Keys.SUBTITLE_POSITION] = position.name }
    }

    suspend fun applySubtitlePreset(preset: SubtitlePreset) {
        context.veloxDataStore.edit {
            it[Keys.SUBTITLE_SIZE] = preset.size.name
            it[Keys.SUBTITLE_COLOR] = preset.color.name
            it[Keys.SUBTITLE_BG_OPACITY] = preset.bgOpacity
            it[Keys.SUBTITLE_OUTLINE] = preset.outline.name
            it[Keys.SUBTITLE_SHADOW] = preset.shadow
            it[Keys.SUBTITLE_BOLD] = preset.bold
            it[Keys.SUBTITLE_POSITION] = preset.position.name
        }
    }

    suspend fun setDoubleTapSeekSec(seconds: Int) {
        context.veloxDataStore.edit { it[Keys.DOUBLE_TAP_SEEK_SEC] = seconds.coerceIn(5, 30) }
    }

    suspend fun setDefaultSequentialMode(sequential: Boolean) {
        context.veloxDataStore.edit { it[Keys.DEFAULT_SEQUENTIAL] = sequential }
    }

    suspend fun setDefaultConnectionCount(count: Int) {
        context.veloxDataStore.edit { it[Keys.DEFAULT_CONNECTIONS] = count.coerceIn(1, 16) }
    }

    suspend fun setSavedBrightness(brightness: Float) {
        context.veloxDataStore.edit { it[Keys.SAVED_BRIGHTNESS] = brightness.coerceIn(0.02f, 1.0f) }
    }

    suspend fun setSavedVolume(volume: Float) {
        context.veloxDataStore.edit { it[Keys.SAVED_VOLUME] = volume.coerceIn(0f, 1.0f) }
    }

    suspend fun setSavedPlaybackRate(rate: Float) {
        context.veloxDataStore.edit { it[Keys.SAVED_PLAYBACK_RATE] = rate.coerceIn(0.25f, 4.0f) }
    }

    suspend fun setSavedAspectMode(modeName: String) {
        context.veloxDataStore.edit { it[Keys.SAVED_ASPECT_MODE] = modeName }
    }

    suspend fun setPreferredAudioKeyword(keyword: String) {
        context.veloxDataStore.edit { it[Keys.PREFERRED_AUDIO_KEYWORD] = keyword.trim().lowercase() }
    }

    suspend fun setPreferredSubtitle(enabled: Boolean, keyword: String = "") {
        context.veloxDataStore.edit {
            it[Keys.PREFERRED_SUB_ENABLED] = enabled
            if (keyword.isNotBlank()) {
                it[Keys.PREFERRED_SUB_KEYWORD] = keyword.trim().lowercase()
            }
        }
    }

    suspend fun setTmdbApiKey(key: String) {
        context.veloxDataStore.edit { it[Keys.TMDB_API_KEY] = key.trim() }
    }

    suspend fun addWatchedFolder(treeUri: String) {
        context.veloxDataStore.edit { prefs ->
            val current = prefs[Keys.WATCHED_FOLDERS] ?: emptySet()
            prefs[Keys.WATCHED_FOLDERS] = current + treeUri
        }
    }

    suspend fun removeWatchedFolder(treeUri: String) {
        context.veloxDataStore.edit { prefs ->
            val current = prefs[Keys.WATCHED_FOLDERS] ?: emptySet()
            prefs[Keys.WATCHED_FOLDERS] = current - treeUri
        }
    }
}
