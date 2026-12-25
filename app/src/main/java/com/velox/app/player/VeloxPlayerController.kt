package com.velox.app.player

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import com.velox.app.data.DecoderMode
import com.velox.app.data.VeloxSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.util.VLCVideoLayout

data class TrackOption(
    val id: Int,
    val name: String,
    val selected: Boolean
)

enum class AspectMode(val label: String, val scaleType: MediaPlayer.ScaleType) {
    FIT("Fit", MediaPlayer.ScaleType.SURFACE_BEST_FIT),
    FILL("Fill", MediaPlayer.ScaleType.SURFACE_FILL),
    RATIO_16_9("16:9", MediaPlayer.ScaleType.SURFACE_16_9),
    RATIO_4_3("4:3", MediaPlayer.ScaleType.SURFACE_4_3),
    ORIGINAL("Original", MediaPlayer.ScaleType.SURFACE_ORIGINAL)
}

data class PlayerUiState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackRate: Float = 1.0f,
    val isHolding2x: Boolean = false,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val subtitleDelayMs: Long = 0L,
    val audioDelayMs: Long = 0L,
    val aspectMode: AspectMode = AspectMode.FIT,
    val decoderMode: DecoderMode = DecoderMode.AUTO,
    val errorMessage: String? = null
)

/**
 * Open-source LibVLC controller supporting 4K HEVC/AV1, Dolby AC3/EAC3/TrueHD/DTS,
 * multi-track audio, embedded & external subtitles (SRT/ASS/PGS), live subtitle styling,
 * hardware/software decoding modes, and 2x hold speed.
 */
class VeloxPlayerController(private val context: Context) {

    companion object {
        private const val TAG = "VeloxPlayerController"
    }

    private var libVlc: LibVLC? = null
    private var mediaPlayer: MediaPlayer? = null
    private var attachedLayout: VLCVideoLayout? = null
    private var activeContentPfd: ParcelFileDescriptor? = null

    private var currentSourceUri: Uri? = null
    private var currentSettings: VeloxSettings = VeloxSettings()
    private var normalRateBeforeHold: Float = 1.0f
    private var pendingSeekMs: Long = 0L
    private var pendingAudioTrackId: Int = -2 // -2 = none pending, -1 = disabled, >=0 = track id
    private var pendingSpuTrackId: Int = -2   // -2 = none pending, -1 = disabled, >=0 = track id
    private var pendingAudioDelayUs: Long = 0L
    private var pendingSpuDelayUs: Long = 0L
    private val loadedExternalSubtitles = mutableListOf<Uri>()
    private var appliedInitialAudioPref: Boolean = false
    private var appliedInitialSubtitlePref: Boolean = false

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    fun attachAndPlay(
        layout: VLCVideoLayout,
        sourceUri: Uri,
        settings: VeloxSettings,
        startPositionMs: Long = 0L
    ) {
        Log.i(TAG, "attachAndPlay uri=$sourceUri startPos=$startPositionMs decoder=${settings.decoderMode}")
        attachedLayout = layout
        currentSourceUri = sourceUri
        currentSettings = settings
        pendingSeekMs = startPositionMs
        pendingAudioTrackId = -2
        pendingSpuTrackId = -2
        pendingAudioDelayUs = 0L
        pendingSpuDelayUs = 0L
        loadedExternalSubtitles.clear()
        appliedInitialAudioPref = false
        appliedInitialSubtitlePref = false

        val savedAspect = runCatching { AspectMode.valueOf(settings.savedAspectMode) }
            .getOrDefault(AspectMode.FIT)
        _state.update {
            it.copy(
                playbackRate = settings.savedPlaybackRate,
                aspectMode = savedAspect
            )
        }
        normalRateBeforeHold = settings.savedPlaybackRate

        initializeVlc(settings)
        openMedia(sourceUri, settings.decoderMode)
        mediaPlayer?.rate = settings.savedPlaybackRate
    }

    fun reloadWithSettings(settings: VeloxSettings) {
        val uri = currentSourceUri ?: return
        val layout = attachedLayout ?: return
        val resumeMs = mediaPlayer?.time?.takeIf { it > 0L } ?: _state.value.positionMs
        val currentRate = _state.value.playbackRate
        val currentAspect = _state.value.aspectMode

        // Preserve active audio/subtitle tracks & delays across LibVLC reload so changing
        // subtitle style NEVER disables subtitles or resets the user's track selection!
        val prevAudio = mediaPlayer?.audioTrack
        if (prevAudio != null && prevAudio >= -1) pendingAudioTrackId = prevAudio
        val prevSpu = mediaPlayer?.spuTrack
        if (prevSpu != null && prevSpu >= -1) pendingSpuTrackId = prevSpu
        pendingAudioDelayUs = _state.value.audioDelayMs * 1000L
        pendingSpuDelayUs = _state.value.subtitleDelayMs * 1000L

        currentSettings = settings
        pendingSeekMs = resumeMs
        releaseInternal()
        initializeVlc(settings)
        attachedLayout = layout
        openMedia(uri, settings.decoderMode)
        loadedExternalSubtitles.forEach { extUri ->
            mediaPlayer?.addSlave(IMedia.Slave.Type.Subtitle, extUri, false)
        }
        setPlaybackRate(currentRate)
        setAspectMode(currentAspect)
    }

    private fun initializeVlc(settings: VeloxSettings) {
        val options = arrayListOf(
            "--network-caching=500",
            "--file-caching=500",
            "--live-caching=500",
            "--http-reconnect",
            // Pre-load scaletempo + OpenSL ES low-latency audio so 1.0x <-> 2.0x switches smoothly without AudioTrack stall!
            "--audio-time-stretch",
            "--audio-filter=scaletempo",
            "--avcodec-fast",
            "--drop-late-frames",
            "--skip-frames",
            "--aout=opensles,audiotrack",
            "--freetype-rel-fontsize=${settings.subtitleSize.vlcRelFontSize}",
            "--freetype-color=${settings.subtitleColor.hexColor}",
            "--freetype-background-color=0",
            "--freetype-background-opacity=${settings.subtitleBgOpacity}",
            "--freetype-outline-color=0",
            "--freetype-outline-thickness=${settings.subtitleOutline.thickness}",
            "--freetype-shadow-opacity=${if (settings.subtitleShadow) 150 else 0}",
            "--sub-margin=${settings.subtitlePosition.marginPx}",
            "--subsdec-align=0"
        )
        if (settings.subtitleBold) {
            options.add("--freetype-bold")
        }

        val vlc = LibVLC(context, options)
        val mp = MediaPlayer(vlc)
        libVlc = vlc
        mediaPlayer = mp

        // subtitles = false blends subtitles cleanly into the video surface, preventing stacked/ghosting lines!
        attachedLayout?.let { layout ->
            mp.attachViews(layout, null, false, false)
        }
        mp.videoScale = _state.value.aspectMode.scaleType

        _state.update { it.copy(decoderMode = settings.decoderMode, errorMessage = null) }

        mp.setEventListener { event ->
            if (event.type != MediaPlayer.Event.TimeChanged && event.type != MediaPlayer.Event.PositionChanged) {
                Log.i(TAG, "VLC Event type=${event.type} buffering=${event.buffering} length=${mp.length}")
            }
            when (event.type) {
                MediaPlayer.Event.Opening -> {
                    _state.update { it.copy(isBuffering = true, errorMessage = null) }
                }

                MediaPlayer.Event.Buffering -> {
                    val buffering = event.buffering < 99.5f
                    _state.update { it.copy(isBuffering = buffering) }
                }

                MediaPlayer.Event.Playing -> {
                    if (pendingSeekMs > 1500L) {
                        val target = pendingSeekMs
                        pendingSeekMs = 0L
                        mp.time = target
                    }
                    refreshTracks()
                    _state.update {
                        it.copy(
                            isPlaying = true,
                            isBuffering = false,
                            durationMs = mp.length.coerceAtLeast(0L)
                        )
                    }
                }

                MediaPlayer.Event.Paused -> {
                    _state.update { it.copy(isPlaying = false, isBuffering = false) }
                }

                MediaPlayer.Event.TimeChanged -> {
                    val pos = event.timeChanged.coerceAtLeast(0L)
                    val dur = mp.length.coerceAtLeast(0L)
                    _state.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = if (dur > 0L) dur else it.durationMs,
                            isBuffering = false
                        )
                    }
                }

                MediaPlayer.Event.LengthChanged -> {
                    val dur = event.lengthChanged.coerceAtLeast(0L)
                    if (dur > 0L) {
                        _state.update { it.copy(durationMs = dur) }
                    }
                }

                MediaPlayer.Event.ESAdded,
                MediaPlayer.Event.ESSelected,
                MediaPlayer.Event.ESDeleted -> {
                    refreshTracks()
                }

                MediaPlayer.Event.EndReached -> {
                    _state.update { it.copy(isPlaying = false, isBuffering = false) }
                }

                MediaPlayer.Event.EncounteredError -> {
                    Log.e(TAG, "LibVLC encountered playback error")
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            errorMessage = "Playback interrupted — tap Retry or switch Decoder mode."
                        )
                    }
                }
            }
        }
    }

    private fun openMedia(uri: Uri, decoderMode: DecoderMode) {
        val vlc = libVlc ?: return
        val mp = mediaPlayer ?: return

        runCatching { activeContentPfd?.close() }
        activeContentPfd = null

        val media = if (uri.scheme == "content") {
            val pfd = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
            if (pfd != null) {
                activeContentPfd = pfd
                Media(vlc, pfd.fileDescriptor)
            } else {
                Media(vlc, uri)
            }
        } else {
            Media(vlc, uri)
        }
        when (decoderMode) {
            DecoderMode.AUTO -> media.setHWDecoderEnabled(true, false)
            DecoderMode.HARDWARE_FULL -> media.setHWDecoderEnabled(true, true)
            DecoderMode.HARDWARE_DECODING -> {
                media.setHWDecoderEnabled(true, false)
                media.addOption(":no-mediacodec-dr")
            }
            DecoderMode.SOFTWARE -> media.setHWDecoderEnabled(false, false)
        }
        media.addOption(":network-caching=500")
        media.addOption(":http-reconnect")

        mp.media = media
        media.release()
        mp.play()
    }

    fun retry() {
        reloadWithSettings(currentSettings)
    }

    fun togglePlayPause() {
        val mp = mediaPlayer ?: return
        if (mp.isPlaying) {
            mp.pause()
        } else {
            mp.play()
        }
    }

    fun pause() {
        mediaPlayer?.pause()
    }

    fun seekToMs(targetMs: Long) {
        val mp = mediaPlayer ?: return
        val dur = mp.length.coerceAtLeast(_state.value.durationMs)
        val clamped = if (dur > 0L) targetMs.coerceIn(0L, dur) else targetMs.coerceAtLeast(0L)
        mp.time = clamped
        _state.update { it.copy(positionMs = clamped) }
    }

    fun seekByMs(deltaMs: Long) {
        val current = mediaPlayer?.time?.takeIf { it >= 0L } ?: _state.value.positionMs
        seekToMs(current + deltaMs)
    }

    fun seekToFraction(fraction: Float) {
        val dur = mediaPlayer?.length?.takeIf { it > 0L } ?: _state.value.durationMs
        if (dur > 0L) {
            seekToMs((dur * fraction.coerceIn(0f, 1f)).toLong())
        }
    }

    fun setPlaybackRate(rate: Float) {
        val safeRate = rate.coerceIn(0.25f, 4.0f)
        normalRateBeforeHold = safeRate
        mediaPlayer?.rate = safeRate
        _state.update { it.copy(playbackRate = safeRate, isHolding2x = false) }
    }

    fun startHold2x() {
        val mp = mediaPlayer ?: return
        if (_state.value.isHolding2x) return
        normalRateBeforeHold = _state.value.playbackRate
        mp.rate = 2.0f
        _state.update { it.copy(isHolding2x = true) }
    }

    fun endHold2x() {
        val mp = mediaPlayer ?: return
        if (!_state.value.isHolding2x) return
        mp.rate = normalRateBeforeHold
        _state.update { it.copy(isHolding2x = false, playbackRate = normalRateBeforeHold) }
    }

    fun selectAudioTrack(trackId: Int) {
        mediaPlayer?.audioTrack = trackId
        refreshTracks()
    }

    fun selectSubtitleTrack(trackId: Int) {
        mediaPlayer?.spuTrack = trackId
        refreshTracks()
    }

    fun addExternalSubtitle(uri: Uri) {
        if (uri !in loadedExternalSubtitles) {
            loadedExternalSubtitles.add(uri)
        }
        mediaPlayer?.addSlave(IMedia.Slave.Type.Subtitle, uri, true)
        refreshTracks()
    }

    fun adjustSubtitleDelayMs(deltaMs: Long) {
        val mp = mediaPlayer ?: return
        val nextMs = _state.value.subtitleDelayMs + deltaMs
        mp.spuDelay = nextMs * 1000L // LibVLC expects microseconds
        _state.update { it.copy(subtitleDelayMs = nextMs) }
    }

    fun resetSubtitleDelay() {
        mediaPlayer?.spuDelay = 0L
        _state.update { it.copy(subtitleDelayMs = 0L) }
    }

    fun adjustAudioDelayMs(deltaMs: Long) {
        val mp = mediaPlayer ?: return
        val nextMs = _state.value.audioDelayMs + deltaMs
        mp.audioDelay = nextMs * 1000L
        _state.update { it.copy(audioDelayMs = nextMs) }
    }

    fun resetAudioDelay() {
        mediaPlayer?.audioDelay = 0L
        _state.update { it.copy(audioDelayMs = 0L) }
    }

    fun setAspectMode(mode: AspectMode) {
        mediaPlayer?.videoScale = mode.scaleType
        _state.update { it.copy(aspectMode = mode) }
    }

    fun cycleAspectMode(): AspectMode {
        val all = AspectMode.entries
        val next = all[(_state.value.aspectMode.ordinal + 1) % all.size]
        setAspectMode(next)
        return next
    }

    fun refreshTracks() {
        val mp = mediaPlayer ?: return
        val currentAudio = mp.audioTrack
        val currentSpu = mp.spuTrack

        val audioList = mp.audioTracks?.map { desc ->
            TrackOption(id = desc.id, name = desc.name ?: "Track ${desc.id}", selected = desc.id == currentAudio)
        } ?: emptyList()

        val spuList = mp.spuTracks?.map { desc ->
            TrackOption(id = desc.id, name = desc.name ?: "Subtitle ${desc.id}", selected = desc.id == currentSpu)
        } ?: emptyList()

        // Restore exact tracks & sync delays after reloadWithSettings (e.g., changing subtitle style)
        if (pendingAudioTrackId != -2 && audioList.any { it.id == pendingAudioTrackId }) {
            val targetAudio = pendingAudioTrackId
            pendingAudioTrackId = -2
            if (targetAudio != currentAudio) {
                mp.audioTrack = targetAudio
                return
            }
        }
        if (pendingSpuTrackId != -2 && spuList.any { it.id == pendingSpuTrackId }) {
            val targetSpu = pendingSpuTrackId
            pendingSpuTrackId = -2
            if (pendingSpuDelayUs != 0L) {
                mp.spuDelay = pendingSpuDelayUs
                pendingSpuDelayUs = 0L
            }
            if (pendingAudioDelayUs != 0L) {
                mp.audioDelay = pendingAudioDelayUs
                pendingAudioDelayUs = 0L
            }
            if (targetSpu != currentSpu) {
                mp.spuTrack = targetSpu
                return
            }
        }

        // Auto-apply remembered audio language/track preference once tracks become available
        if (!appliedInitialAudioPref && audioList.size > 1 && currentSettings.preferredAudioKeyword.isNotBlank()) {
            val kw = currentSettings.preferredAudioKeyword
            val match = audioList.firstOrNull { it.id != -1 && it.name.lowercase().contains(kw) }
            if (match != null && match.id != currentAudio) {
                appliedInitialAudioPref = true
                mp.audioTrack = match.id
                return
            } else if (match != null) {
                appliedInitialAudioPref = true
            }
        }

        // Auto-apply remembered subtitle enabled/language preference once tracks become available
        if (!appliedInitialSubtitlePref && spuList.isNotEmpty()) {
            if (!currentSettings.preferredSubtitleEnabled) {
                appliedInitialSubtitlePref = true
                if (currentSpu != -1) {
                    mp.spuTrack = -1
                    return
                }
            } else if (currentSettings.preferredSubtitleKeyword.isNotBlank()) {
                val kw = currentSettings.preferredSubtitleKeyword
                val match = spuList.firstOrNull { it.id != -1 && it.name.lowercase().contains(kw) }
                if (match != null && match.id != currentSpu) {
                    appliedInitialSubtitlePref = true
                    mp.spuTrack = match.id
                    return
                } else if (match != null) {
                    appliedInitialSubtitlePref = true
                }
            }
        }

        _state.update {
            it.copy(audioTracks = audioList, subtitleTracks = spuList)
        }
    }

    private fun releaseInternal() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.detachViews()
            mediaPlayer?.release()
        }
        runCatching {
            libVlc?.release()
        }
        runCatching {
            activeContentPfd?.close()
        }
        activeContentPfd = null
        mediaPlayer = null
        libVlc = null
    }

    fun release() {
        releaseInternal()
        attachedLayout = null
    }
}
