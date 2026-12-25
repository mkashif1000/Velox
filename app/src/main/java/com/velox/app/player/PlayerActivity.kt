package com.velox.app.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.filterNotNull
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.velox.app.VeloxApp
import com.velox.app.data.DecoderMode
import com.velox.app.data.DownloadEntity
import com.velox.app.data.DownloadStatus
import com.velox.app.data.SubtitleColor
import com.velox.app.data.SubtitleOutline
import com.velox.app.data.SubtitlePosition
import com.velox.app.data.SubtitlePreset
import com.velox.app.data.SubtitleSize
import com.velox.app.data.VeloxSettings
import com.velox.app.ui.components.VeloxSeekBar
import com.velox.app.ui.theme.CinemaAmber
import com.velox.app.ui.theme.CinemaAmberDim
import com.velox.app.ui.theme.ElectricTeal
import com.velox.app.ui.theme.ElectricTealDim
import com.velox.app.ui.theme.ObsidianBorder
import com.velox.app.ui.theme.ObsidianCard
import com.velox.app.ui.theme.ObsidianCardElevated
import com.velox.app.ui.theme.ObsidianSurface
import com.velox.app.ui.theme.ObsidianVoid
import com.velox.app.ui.theme.TextMuted
import com.velox.app.ui.theme.TextPrimary
import com.velox.app.ui.theme.TextSecondary
import com.velox.app.ui.theme.VeloxTheme
import com.velox.app.ui.theme.VermilionContainer
import com.velox.app.ui.theme.VermilionPrimary
import com.velox.app.util.FormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.videolan.libvlc.util.VLCVideoLayout
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class PlayerSheet { NONE, AUDIO, SUBTITLES, DECODER_SPEED }

private sealed class GestureHud {
    data class Brightness(val fraction: Float) : GestureHud()
    data class Volume(val fraction: Float) : GestureHud()
    data class Seek(val targetMs: Long, val deltaMs: Long) : GestureHud()
    data class QuickMessage(val text: String) : GestureHud()
}

class PlayerActivity : ComponentActivity() {

    companion object {
        const val EXTRA_DOWNLOAD_ID = "extra_download_id"
        const val EXTRA_LOCAL_URI = "extra_local_uri"
        const val EXTRA_TITLE = "extra_title"

        fun createDownloadIntent(context: Context, downloadId: Long): Intent =
            Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            }

        fun createLocalIntent(context: Context, uri: Uri, title: String): Intent =
            Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_LOCAL_URI, uri.toString())
                putExtra(EXTRA_TITLE, title)
            }
    }

    private lateinit var controller: VeloxPlayerController
    private var downloadId: Long = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        hideSystemBars()

        val app = application as VeloxApp
        controller = VeloxPlayerController(this)
        downloadId = intent.getLongExtra(EXTRA_DOWNLOAD_ID, -1L)
        val localUriStr = intent.getStringExtra(EXTRA_LOCAL_URI)
        val fallbackTitle = intent.getStringExtra(EXTRA_TITLE) ?: "Velox Player"

        // Restore remembered brightness & volume across all videos
        lifecycleScope.launch {
            val saved = app.preferences.settingsFlow.first()
            if (saved.savedBrightness >= 0f) {
                val lp = window.attributes
                lp.screenBrightness = saved.savedBrightness
                window.attributes = lp
            }
            if (saved.savedVolume >= 0f) {
                val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val target = (saved.savedVolume * maxVol).roundToInt().coerceIn(0, maxVol)
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            }
        }

        setContent {
            VeloxTheme {
                PlayerScreen(
                    app = app,
                    controller = controller,
                    downloadId = downloadId,
                    localUri = localUriStr?.let { Uri.parse(it) },
                    fallbackTitle = fallbackTitle,
                    onBack = { finish() },
                    onToggleOrientation = { toggleOrientation() },
                    onEnterPip = { enterPipIfSupported() },
                    onAdjustBrightness = { target -> setBrightnessExact(target) },
                    onAdjustVolume = { target -> setVolumeExact(target) },
                    onGetCurrentBrightness = { getCurrentBrightness() },
                    onGetCurrentVolume = { getCurrentVolume() }
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        savePlaybackPosition()
        if (!isInPictureInPictureMode) {
            controller.pause()
        }
    }

    override fun onDestroy() {
        savePlaybackPosition()
        controller.release()
        super.onDestroy()
    }

    private fun savePlaybackPosition() {
        if (downloadId <= 0L) return
        val state = controller.state.value
        if (state.positionMs > 0L) {
            val app = application as VeloxApp
            app.appScope.launch {
                app.database.downloadDao().updatePlaybackPosition(
                    id = downloadId,
                    positionMs = state.positionMs,
                    durationMs = state.durationMs
                )
            }
        }
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val insets = WindowInsetsControllerCompat(window, window.decorView)
        insets.hide(WindowInsetsCompat.Type.systemBars())
        insets.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun toggleOrientation() {
        requestedOrientation = if (resources.configuration.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
        ) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    private fun enterPipIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }

    private fun getCurrentBrightness(): Float {
        val b = window.attributes.screenBrightness
        return if (b < 0f) 0.5f else b.coerceIn(0.02f, 1.0f)
    }

    private fun setBrightnessExact(target: Float): Float {
        val next = target.coerceIn(0.02f, 1.0f)
        val lp = window.attributes
        lp.screenBrightness = next
        window.attributes = lp
        val app = application as VeloxApp
        app.appScope.launch { app.preferences.setSavedBrightness(next) }
        return next
    }

    private fun getCurrentVolume(): Float {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol.toFloat()
    }

    private fun setVolumeExact(target: Float): Float {
        val clamped = target.coerceIn(0f, 1f)
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val targetVol = (clamped * maxVol).roundToInt().coerceIn(0, maxVol)
        if (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) != targetVol) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
        }
        val app = application as VeloxApp
        app.appScope.launch { app.preferences.setSavedVolume(clamped) }
        return clamped
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PlayerScreen(
    app: VeloxApp,
    controller: VeloxPlayerController,
    downloadId: Long,
    localUri: Uri?,
    fallbackTitle: String,
    onBack: () -> Unit,
    onToggleOrientation: () -> Unit,
    onEnterPip: () -> Unit,
    onAdjustBrightness: (Float) -> Float,
    onAdjustVolume: (Float) -> Float,
    onGetCurrentBrightness: () -> Float,
    onGetCurrentVolume: () -> Float
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playerState by controller.state.collectAsState()
    val settings by app.preferences.settingsFlow.collectAsState(initial = VeloxSettings())
    val downloadEntity: DownloadEntity? by remember(downloadId) {
        if (downloadId > 0L) app.database.downloadDao().observeById(downloadId)
        else kotlinx.coroutines.flow.flowOf(null)
    }.collectAsState(initial = null)

    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(PlayerSheet.NONE) }
    var gestureHud by remember { mutableStateOf<GestureHud?>(null) }
    var scrubPreviewMs by remember { mutableLongStateOf(-1L) }
    var cumulativeSkipSec by remember { mutableStateOf(0) }
    var lastSkipTimeMs by remember { mutableLongStateOf(0L) }
    var videoLayoutRef by remember { mutableStateOf<VLCVideoLayout?>(null) }
    var hasStartedPlayback by remember { mutableStateOf(false) }

    fun performCumulativeSkip(deltaSec: Int) {
        val now = System.currentTimeMillis()
        val sameDirection = (cumulativeSkipSec > 0 && deltaSec > 0) || (cumulativeSkipSec < 0 && deltaSec < 0)
        cumulativeSkipSec = if (now - lastSkipTimeMs < 1400L && sameDirection) {
            cumulativeSkipSec + deltaSec
        } else {
            deltaSec
        }
        lastSkipTimeMs = now
        controller.seekByMs(deltaSec * 1000L)
        val label = if (cumulativeSkipSec > 0) "+${cumulativeSkipSec}s ▸▸" else "◂◂ ${cumulativeSkipSec}s"
        gestureHud = GestureHud.QuickMessage(label)
    }

    // External subtitle file picker (.srt, .ass, .ssa, .vtt, .sub)
    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            controller.addExternalSubtitle(uri)
            Toast.makeText(context, "External subtitle loaded", Toast.LENGTH_SHORT).show()
        }
    }

    // Start playback once the VLCVideoLayout is created AND initial head bytes (512KB) are buffered!
    LaunchedEffect(downloadId, localUri) {
        val layout = snapshotFlow { videoLayoutRef }.filterNotNull().first()
        if (hasStartedPlayback) return@LaunchedEffect

        val initialSettings = app.preferences.settingsFlow.first()
        if (downloadId > 0L) {
            val initialEntity = app.database.downloadDao().getById(downloadId)
            if (initialEntity != null) {
                var currentEntity: DownloadEntity = initialEntity
                // Ensure download is running if not already completed
                if (currentEntity.downloadStatus != DownloadStatus.COMPLETED &&
                    !app.downloadEngine.isActivelyDownloading(downloadId)
                ) {
                    app.downloadEngine.startOrResume(downloadId)
                }

                // Wait smoothly until at least 512KB of Chunk 0 is on disk (prevents LibVLC 0-byte EOF!)
                if (currentEntity.downloadStatus != DownloadStatus.COMPLETED) {
                    var waited = 0
                    while (waited < 120) { // up to 12 seconds max
                        val liveFile = app.downloadEngine.getLiveFile(downloadId) ?: File(currentEntity.filePath)
                        val headBytes = app.downloadEngine.availableReadableBytesAt(downloadId, 0L, liveFile)
                        if (headBytes >= 512L * 1024L && app.downloadEngine.getLiveTotalBytes(downloadId) > 0L) {
                            break
                        }
                        delay(100)
                        waited++
                        currentEntity = app.database.downloadDao().getById(downloadId) ?: currentEntity
                    }
                }

                val latest = app.database.downloadDao().getById(downloadId) ?: currentEntity
                val file = app.downloadEngine.getLiveFile(downloadId) ?: File(latest.filePath)
                val playUri = when {
                    latest.filePath.startsWith("content://") -> Uri.parse(latest.filePath)
                    latest.downloadStatus == DownloadStatus.COMPLETED && file.exists() -> Uri.fromFile(file)
                    else -> Uri.parse(app.streamProxy.getStreamUrl(downloadId))
                }
                hasStartedPlayback = true
                layout.post {
                    controller.attachAndPlay(
                        layout = layout,
                        sourceUri = playUri,
                        settings = initialSettings,
                        startPositionMs = latest.lastPositionMs
                    )
                }
            }
        } else if (localUri != null) {
            hasStartedPlayback = true
            layout.post {
                controller.attachAndPlay(
                    layout = layout,
                    sourceUri = localUri,
                    settings = initialSettings
                )
            }
        }
    }

    // Auto-save watch progress every 5 seconds while playing so progress is never lost
    LaunchedEffect(downloadId, playerState.isPlaying) {
        if (downloadId <= 0L || !playerState.isPlaying) return@LaunchedEffect
        while (true) {
            delay(5000)
            val s = controller.state.value
            if (s.positionMs > 0L) {
                app.database.downloadDao().updatePlaybackPosition(
                    id = downloadId,
                    positionMs = s.positionMs,
                    durationMs = s.durationMs
                )
            }
        }
    }

    // Auto-hide controls after 4 seconds of playback
    LaunchedEffect(showControls, playerState.isPlaying, activeSheet) {
        if (showControls && playerState.isPlaying && activeSheet == PlayerSheet.NONE) {
            delay(4000)
            showControls = false
        }
    }

    // Auto-clear transient gesture HUD
    LaunchedEffect(gestureHud) {
        if (gestureHud != null) {
            delay(900)
            gestureHud = null
        }
    }

    DisposableEffect(Unit) {
        onDispose { }
    }

    val title = downloadEntity?.fileName ?: fallbackTitle
    val downloadFraction = downloadEntity?.progressFraction ?: 1f
    val playbackFraction = if (playerState.durationMs > 0L) {
        val pos = if (scrubPreviewMs >= 0L) scrubPreviewMs else playerState.positionMs
        (pos.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. Open-Source LibVLC Video Surface
        AndroidView(
            factory = { ctx ->
                VLCVideoLayout(ctx).also { videoLayoutRef = it }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Unified, Conflict-Free Gesture Layer (Tap, Double-Tap, Fast 260ms Hold-to-2x, Brightness, Volume, Seek)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLocked, settings.doubleTapSeekSec) {
                    var lastTapTimeMs = 0L
                    var lastTapX = 0f
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startX = down.position.x
                        val startY = down.position.y
                        val downTimeMs = System.currentTimeMillis()
                        val isLeftHalf = startX < size.width / 2f

                        var mode = 0 // 0=pending, 1=vertical, 2=horizontal, 3=hold2x
                        var seekAccumMs = 0L
                        val initialPos = controller.state.value.positionMs
                        var brightAccum = onGetCurrentBrightness()
                        var volAccum = onGetCurrentVolume()

                        val holdJob = if (!isLocked) {
                            scope.launch {
                                delay(260L)
                                if (mode == 0) {
                                    mode = 3
                                    controller.startHold2x()
                                }
                            }
                        } else null

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                if (!change.pressed) {
                                    holdJob?.cancel()
                                    when (mode) {
                                        3 -> controller.endHold2x()
                                        2 -> if (!isLocked) {
                                            controller.seekToMs((initialPos + seekAccumMs).coerceAtLeast(0L))
                                        }
                                        0 -> {
                                            val tapDuration = System.currentTimeMillis() - downTimeMs
                                            if (tapDuration < 260L) {
                                                val now = System.currentTimeMillis()
                                                val isDoubleTap = !isLocked &&
                                                    (now - lastTapTimeMs < 320L) &&
                                                    (abs(startX - lastTapX) < size.width * 0.35f)
                                                if (isDoubleTap) {
                                                    lastTapTimeMs = 0L
                                                    val seekSec = settings.doubleTapSeekSec
                                                    val deltaSec = if (isLeftHalf) -seekSec else seekSec
                                                    performCumulativeSkip(deltaSec)
                                                } else {
                                                    lastTapTimeMs = now
                                                    lastTapX = startX
                                                    showControls = !showControls
                                                }
                                            }
                                        }
                                    }
                                    break
                                }

                                if (isLocked || mode == 3) continue

                                val dx = change.position.x - change.previousPosition.x
                                val dy = change.position.y - change.previousPosition.y
                                val totalDx = change.position.x - startX
                                val totalDy = change.position.y - startY

                                if (mode == 0 && (abs(totalDx) > 26f || abs(totalDy) > 26f)) {
                                    holdJob?.cancel()
                                    mode = if (abs(totalDy) > abs(totalDx)) 1 else 2
                                }

                                if (mode == 1) {
                                    change.consume()
                                    val delta = -dy / (size.height * 0.72f)
                                    gestureHud = if (isLeftHalf) {
                                        brightAccum = (brightAccum + delta).coerceIn(0.02f, 1.0f)
                                        GestureHud.Brightness(onAdjustBrightness(brightAccum))
                                    } else {
                                        volAccum = (volAccum + delta).coerceIn(0f, 1f)
                                        GestureHud.Volume(onAdjustVolume(volAccum))
                                    }
                                } else if (mode == 2) {
                                    change.consume()
                                    seekAccumMs += (dx * 120f).toLong()
                                    val target = (initialPos + seekAccumMs).coerceAtLeast(0L)
                                    gestureHud = GestureHud.Seek(target, seekAccumMs)
                                }
                            }
                        } finally {
                            holdJob?.cancel()
                            if (mode == 3) {
                                controller.endHold2x()
                            }
                        }
                    }
                }
        )

        // 3. Hold-to-2x Speed Pill Indicator
        AnimatedVisibility(
            visible = playerState.isHolding2x,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 20.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(CinemaAmberDim.copy(alpha = 0.92f))
                    .border(1.dp, CinemaAmber, RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Rounded.FastForward,
                    contentDescription = null,
                    tint = CinemaAmber,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "2.0x SPEED",
                    color = CinemaAmber,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }
        }

        // 4. Center Gesture HUD (Brightness / Volume / Seek / Quick Message)
        AnimatedVisibility(
            visible = gestureHud != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            when (val hud = gestureHud) {
                is GestureHud.Brightness -> CenterLevelHud(
                    icon = Icons.Rounded.Brightness6,
                    label = "${(hud.fraction * 100).roundToInt()}%",
                    fraction = hud.fraction,
                    accent = CinemaAmber
                )
                is GestureHud.Volume -> CenterLevelHud(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    label = "${(hud.fraction * 100).roundToInt()}%",
                    fraction = hud.fraction,
                    accent = ElectricTeal
                )
                is GestureHud.Seek -> {
                    val sign = if (hud.deltaMs >= 0) "+" else "-"
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(ObsidianVoid.copy(alpha = 0.85f))
                            .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
                            .padding(horizontal = 22.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "${FormatUtils.formatDuration(hud.targetMs)}  ($sign${abs(hud.deltaMs) / 1000}s)",
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                is GestureHud.QuickMessage -> {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ObsidianVoid.copy(alpha = 0.85f))
                            .border(1.dp, ObsidianBorder, RoundedCornerShape(50))
                            .padding(horizontal = 22.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = hud.text,
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                null -> Unit
            }
        }

        // 5. Buffering Indicator or Error Overlay
        if (playerState.isBuffering && playerState.errorMessage == null) {
            CircularProgressIndicator(
                color = VermilionPrimary,
                trackColor = ElectricTeal.copy(alpha = 0.25f),
                strokeWidth = 3.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp)
            )
        }

        if (playerState.errorMessage != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianSurface.copy(alpha = 0.94f))
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = playerState.errorMessage ?: "",
                    color = TextPrimary,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PlayerPillButton(
                        icon = Icons.Rounded.Refresh,
                        label = "Retry",
                        highlight = true,
                        onClick = { controller.retry() }
                    )
                    PlayerPillButton(
                        icon = Icons.Rounded.Memory,
                        label = "Decoder",
                        onClick = { activeSheet = PlayerSheet.DECODER_SPEED }
                    )
                }
            }
        }

        // 6. Locked State Overlay (Only Unlock Button)
        AnimatedVisibility(
            visible = isLocked && showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 24.dp)
        ) {
            PlayerPillButton(
                icon = Icons.Rounded.Lock,
                label = "Unlock",
                highlight = true,
                onClick = { isLocked = false }
            )
        }

        // 7. Full Cinema Controls HUD
        AnimatedVisibility(
            visible = showControls && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Gradient Bar — Clean Apple TV / Infuse style
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                            )
                        )
                        .displayCutoutPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title.substringBeforeLast('.').replace('.', ' ').replace('_', ' ').trim().ifBlank { title },
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (downloadEntity != null) {
                            val entity = downloadEntity!!
                            val isActive = entity.downloadStatus == DownloadStatus.DOWNLOADING
                            Text(
                                text = if (isActive) {
                                    "Downloading ${(entity.progressFraction * 100).roundToInt()}%  ·  ${FormatUtils.formatSpeed(entity.speedBytesPerSec)}"
                                } else if (entity.downloadStatus == DownloadStatus.COMPLETED) {
                                    "Offline  ·  ${FormatUtils.formatBytes(entity.totalBytes)}"
                                } else {
                                    "${entity.downloadStatus.name.lowercase().replaceFirstChar { it.uppercase() }}  ·  ${(entity.progressFraction * 100).roundToInt()}%"
                                },
                                color = if (isActive) ElectricTeal else Color.White.copy(alpha = 0.65f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Quiet borderless top-right actions
                    IconButton(onClick = onEnterPip) {
                        Icon(
                            Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "PiP",
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(onClick = onToggleOrientation) {
                        Icon(
                            Icons.Rounded.ScreenRotation,
                            contentDescription = "Rotate",
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(onClick = { isLocked = true }) {
                        Icon(
                            Icons.Rounded.LockOpen,
                            contentDescription = "Lock",
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                // Center Play / Pause / Skip Row — Frosted Glass Cinema Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(42.dp)
                ) {
                    IconButton(
                        onClick = { performCumulativeSkip(-settings.doubleTapSeekSec) },
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.36f))
                    ) {
                        Icon(
                            Icons.Rounded.Replay10,
                            contentDescription = "Rewind",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    IconButton(
                        onClick = { controller.togglePlayPause() },
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.52f))
                            .border(1.5.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                    ) {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }

                    IconButton(
                        onClick = { performCumulativeSkip(settings.doubleTapSeekSec) },
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.36f))
                    ) {
                        Icon(
                            Icons.Rounded.Forward10,
                            contentDescription = "Forward",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                // Bottom Gradient Controls + Dual-Layer Seek Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                            )
                        )
                        .displayCutoutPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val shownPos = if (scrubPreviewMs >= 0L) scrubPreviewMs else playerState.positionMs
                        Text(
                            text = "${FormatUtils.formatDuration(shownPos)}  /  ${FormatUtils.formatDuration(playerState.durationMs)}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (downloadEntity != null && downloadEntity!!.downloadStatus != DownloadStatus.COMPLETED) {
                            Text(
                                text = "Buffered ${(downloadFraction * 100).roundToInt()}%",
                                color = ElectricTeal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    VeloxSeekBar(
                        playbackFraction = playbackFraction,
                        downloadFraction = downloadFraction,
                        onSeekPreview = { frac ->
                            scrubPreviewMs = (playerState.durationMs * frac).toLong()
                        },
                        onSeekFinished = { frac ->
                            scrubPreviewMs = -1L
                            controller.seekToFraction(frac)
                        }
                    )

                    Spacer(Modifier.height(6.dp))

                    // Bottom Feature Bar: Audio, Subtitles, Speed/Decoder, Aspect
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerPillButton(
                            icon = Icons.Rounded.Audiotrack,
                            label = "Audio",
                            onClick = {
                                controller.refreshTracks()
                                activeSheet = PlayerSheet.AUDIO
                            }
                        )
                        PlayerPillButton(
                            icon = Icons.Rounded.Subtitles,
                            label = "Subtitles",
                            onClick = {
                                controller.refreshTracks()
                                activeSheet = PlayerSheet.SUBTITLES
                            }
                        )
                        PlayerPillButton(
                            icon = Icons.Rounded.Speed,
                            label = "${playerState.playbackRate}x",
                            onClick = { activeSheet = PlayerSheet.DECODER_SPEED }
                        )
                        PlayerPillButton(
                            icon = Icons.Rounded.Memory,
                            label = when (playerState.decoderMode) {
                                DecoderMode.AUTO -> "Auto HW"
                                DecoderMode.HARDWARE_FULL -> "HW+"
                                DecoderMode.HARDWARE_DECODING -> "HW"
                                DecoderMode.SOFTWARE -> "SW"
                            },
                            onClick = { activeSheet = PlayerSheet.DECODER_SPEED }
                        )
                        PlayerPillButton(
                            icon = Icons.Rounded.AspectRatio,
                            label = playerState.aspectMode.label,
                            onClick = {
                                val next = controller.cycleAspectMode()
                                scope.launch { app.preferences.setSavedAspectMode(next.name) }
                                gestureHud = GestureHud.QuickMessage("Aspect: ${next.label}")
                            }
                        )
                    }
                }
            }
        }

        // --- Sleek Right-Side Frosted Glass Panel for Audio, Subtitles, Decoder & Speed ---
        AnimatedVisibility(
            visible = activeSheet != PlayerSheet.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable(onClick = { activeSheet = PlayerSheet.NONE })
            )
        }

        AnimatedVisibility(
            visible = activeSheet != PlayerSheet.NONE,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(370.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianSurface.copy(alpha = 0.96f))
                    .displayCutoutPadding()
                    .navigationBarsPadding()
            ) {
                // Panel Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when (activeSheet) {
                            PlayerSheet.AUDIO -> "Audio & Sync"
                            PlayerSheet.SUBTITLES -> "Subtitles"
                            PlayerSheet.DECODER_SPEED -> "Speed & Decoder"
                            PlayerSheet.NONE -> ""
                        },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    IconButton(onClick = { activeSheet = PlayerSheet.NONE }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp)
                ) {
                    when (activeSheet) {
                        PlayerSheet.AUDIO -> {
                            Text("AUDIO TRACKS", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                            Spacer(Modifier.height(8.dp))
                            if (playerState.audioTracks.isEmpty()) {
                                Text("No selectable audio tracks detected yet.", color = TextSecondary, fontSize = 13.sp)
                            } else {
                                playerState.audioTracks.forEach { track ->
                                    TrackRow(
                                        name = track.name,
                                        selected = track.selected,
                                        onClick = {
                                            controller.selectAudioTrack(track.id)
                                            if (track.id != -1) {
                                                val keyword = Regex("\\[([^\\]]+)\\]").find(track.name)?.groupValues?.getOrNull(1)
                                                    ?: track.name
                                                scope.launch { app.preferences.setPreferredAudioKeyword(keyword) }
                                            }
                                        }
                                    )
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            DelayControlRow(
                                title = "Audio Sync Delay",
                                delayMs = playerState.audioDelayMs,
                                onMinus100 = { controller.adjustAudioDelayMs(-100) },
                                onMinus50 = { controller.adjustAudioDelayMs(-50) },
                                onReset = { controller.resetAudioDelay() },
                                onPlus50 = { controller.adjustAudioDelayMs(50) },
                                onPlus100 = { controller.adjustAudioDelayMs(100) }
                            )
                        }

                        PlayerSheet.SUBTITLES -> {
                            // Load External Subtitle CTA
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(VermilionPrimary)
                                    .clickable { subtitlePicker.launch(arrayOf("*/*")) }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Load External Subtitle (.srt, .ass, .vtt)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }

                            Spacer(Modifier.height(14.dp))
                            Text("TRACKS", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                            Spacer(Modifier.height(6.dp))
                            if (playerState.subtitleTracks.isEmpty()) {
                                Text("No embedded subtitles found.", color = TextSecondary, fontSize = 13.sp)
                            } else {
                                playerState.subtitleTracks.forEach { track ->
                                    TrackRow(
                                        name = track.name,
                                        selected = track.selected,
                                        onClick = {
                                            controller.selectSubtitleTrack(track.id)
                                            if (track.id == -1) {
                                                scope.launch { app.preferences.setPreferredSubtitle(enabled = false) }
                                            } else {
                                                val keyword = Regex("\\[([^\\]]+)\\]").find(track.name)?.groupValues?.getOrNull(1)
                                                    ?: track.name
                                                scope.launch { app.preferences.setPreferredSubtitle(enabled = true, keyword = keyword) }
                                            }
                                        }
                                    )
                                }
                            }

                            Spacer(Modifier.height(16.dp))
                            DelayControlRow(
                                title = "Subtitle Sync Delay",
                                delayMs = playerState.subtitleDelayMs,
                                onMinus100 = { controller.adjustSubtitleDelayMs(-100) },
                                onMinus50 = { controller.adjustSubtitleDelayMs(-50) },
                                onReset = { controller.resetSubtitleDelay() },
                                onPlus50 = { controller.adjustSubtitleDelayMs(50) },
                                onPlus100 = { controller.adjustSubtitleDelayMs(100) }
                            )

                            Spacer(Modifier.height(18.dp))
                            Text("APPEARANCE", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                            Spacer(Modifier.height(8.dp))

                            // Live Subtitle Preview Box
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(74.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF0A0C12)),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.Black.copy(alpha = settings.subtitleBgOpacity / 255f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "Subtitle Style Preview",
                                        color = Color(0xFF000000 or settings.subtitleColor.hexColor.toLong()),
                                        fontSize = settings.subtitleSize.previewSp.sp,
                                        fontWeight = if (settings.subtitleBold) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Text("Style Presets", fontSize = 12.sp, color = TextSecondary)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SubtitlePreset.entries.forEach { preset ->
                                    val isPresetMatch = settings.subtitleSize == preset.size &&
                                        settings.subtitleColor == preset.color &&
                                        settings.subtitleBgOpacity == preset.bgOpacity &&
                                        settings.subtitleOutline == preset.outline &&
                                        settings.subtitleBold == preset.bold
                                    SelectableChip(
                                        label = preset.label,
                                        selected = isPresetMatch,
                                        onClick = {
                                            scope.launch {
                                                app.preferences.applySubtitlePreset(preset)
                                                controller.reloadWithSettings(
                                                    settings.copy(
                                                        subtitleSize = preset.size,
                                                        subtitleColor = preset.color,
                                                        subtitleBgOpacity = preset.bgOpacity,
                                                        subtitleOutline = preset.outline,
                                                        subtitleShadow = preset.shadow,
                                                        subtitleBold = preset.bold,
                                                        subtitlePosition = preset.position
                                                    )
                                                )
                                            }
                                        }
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Text("Font Size", fontSize = 12.sp, color = TextSecondary)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SubtitleSize.entries.forEach { sizeOption ->
                                    SelectableChip(
                                        label = sizeOption.label,
                                        selected = settings.subtitleSize == sizeOption,
                                        onClick = {
                                            scope.launch {
                                                app.preferences.setSubtitleSize(sizeOption)
                                                controller.reloadWithSettings(settings.copy(subtitleSize = sizeOption))
                                            }
                                        }
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Text("Text Color", fontSize = 12.sp, color = TextSecondary)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SubtitleColor.entries.forEach { colorOption ->
                                    SelectableChip(
                                        label = colorOption.label,
                                        selected = settings.subtitleColor == colorOption,
                                        onClick = {
                                            scope.launch {
                                                app.preferences.setSubtitleColor(colorOption)
                                                controller.reloadWithSettings(settings.copy(subtitleColor = colorOption))
                                            }
                                        }
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Text("Outline Edge", fontSize = 12.sp, color = TextSecondary)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SubtitleOutline.entries.forEach { outline ->
                                    SelectableChip(
                                        label = outline.label,
                                        selected = settings.subtitleOutline == outline,
                                        onClick = {
                                            scope.launch {
                                                app.preferences.setSubtitleOutline(outline)
                                                controller.reloadWithSettings(settings.copy(subtitleOutline = outline))
                                            }
                                        }
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Text("Vertical Position", fontSize = 12.sp, color = TextSecondary)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SubtitlePosition.entries.forEach { pos ->
                                    SelectableChip(
                                        label = pos.label,
                                        selected = settings.subtitlePosition == pos,
                                        onClick = {
                                            scope.launch {
                                                app.preferences.setSubtitlePosition(pos)
                                                controller.reloadWithSettings(settings.copy(subtitlePosition = pos))
                                            }
                                        }
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Text("Background Opacity (${(settings.subtitleBgOpacity * 100) / 255}%)", fontSize = 12.sp, color = TextSecondary)
                            Slider(
                                value = settings.subtitleBgOpacity.toFloat(),
                                onValueChange = { v -> scope.launch { app.preferences.setSubtitleBgOpacity(v.roundToInt()) } },
                                onValueChangeFinished = { controller.reloadWithSettings(settings) },
                                valueRange = 0f..255f,
                                colors = SliderDefaults.colors(
                                    thumbColor = VermilionPrimary,
                                    activeTrackColor = VermilionPrimary,
                                    inactiveTrackColor = ObsidianCardElevated
                                )
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Bold Text", fontSize = 13.sp, color = TextPrimary)
                                Switch(
                                    checked = settings.subtitleBold,
                                    onCheckedChange = { bold ->
                                        scope.launch {
                                            app.preferences.setSubtitleBold(bold)
                                            controller.reloadWithSettings(settings.copy(subtitleBold = bold))
                                        }
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = VermilionPrimary)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Drop Shadow", fontSize = 13.sp, color = TextPrimary)
                                Switch(
                                    checked = settings.subtitleShadow,
                                    onCheckedChange = { shadow ->
                                        scope.launch {
                                            app.preferences.setSubtitleShadow(shadow)
                                            controller.reloadWithSettings(settings.copy(subtitleShadow = shadow))
                                        }
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = VermilionPrimary)
                                )
                            }
                        }

                        PlayerSheet.DECODER_SPEED -> {
                            Text("PLAYBACK SPEED", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                            Text("Hold anywhere on the screen for instant 2.0x", fontSize = 11.sp, color = TextSecondary)
                            Spacer(Modifier.height(10.dp))
                            val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                speeds.forEach { sp ->
                                    SelectableChip(
                                        label = "${sp}x",
                                        selected = abs(playerState.playbackRate - sp) < 0.01f,
                                        onClick = {
                                            controller.setPlaybackRate(sp)
                                            scope.launch { app.preferences.setSavedPlaybackRate(sp) }
                                        }
                                    )
                                }
                            }

                            Spacer(Modifier.height(20.dp))
                            Text("VIDEO DECODER", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                            Spacer(Modifier.height(8.dp))
                            DecoderMode.entries.forEach { mode ->
                                val isSelected = settings.decoderMode == mode
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) ObsidianCardElevated else ObsidianCard)
                                        .clickable {
                                            scope.launch {
                                                app.preferences.setDecoderMode(mode)
                                                controller.reloadWithSettings(settings.copy(decoderMode = mode))
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(mode.label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Text(mode.description, color = TextSecondary, fontSize = 11.sp)
                                    }
                                    if (isSelected) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = VermilionPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        PlayerSheet.NONE -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterLevelHud(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    fraction: Float,
    accent: Color
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(ObsidianVoid.copy(alpha = 0.86f))
            .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 22.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .width(120.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.18f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(accent)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PlayerPillButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlight: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (highlight) VermilionPrimary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (highlight) Color.White else Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            color = if (highlight) Color.White else Color.White.copy(alpha = 0.9f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun TrackRow(
    name: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) ObsidianCardElevated else ObsidianCard)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            color = if (selected) TextPrimary else TextSecondary,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = VermilionPrimary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun DelayControlRow(
    title: String,
    delayMs: Long,
    onMinus100: () -> Unit,
    onMinus50: () -> Unit,
    onReset: () -> Unit,
    onPlus50: () -> Unit,
    onPlus100: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianCard)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = "${if (delayMs >= 0) "+" else ""}${delayMs} ms",
                color = ElectricTeal,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SmallActionChip("-100", onMinus100, Modifier.weight(1f))
            SmallActionChip("-50", onMinus50, Modifier.weight(1f))
            SmallActionChip("0", onReset, Modifier.weight(0.8f))
            SmallActionChip("+50", onPlus50, Modifier.weight(1f))
            SmallActionChip("+100", onPlus100, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SmallActionChip(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianCardElevated)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) VermilionPrimary else ObsidianCard)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}
