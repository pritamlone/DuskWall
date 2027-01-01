package com.duskwall.app.service

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.duskwall.app.DuskWallApplication
import com.duskwall.app.domain.model.DuskWallPreferences
import com.duskwall.app.domain.model.LiveAudioPolicy
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.VideoScalingMode
import com.duskwall.app.domain.model.VideoSlotConfig
import com.duskwall.app.ui.live.buildClippedMediaItem
import com.duskwall.app.wallpaper.WallpaperCacheManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.hypot

/**
 * Theme-aware Live Wallpaper service supporting:
 * 1) Dual Light/Dark Video Live Wallpapers via Media3 ExoPlayer + GLES SurfaceTexture
 *    (strictly muted with handleAudioFocus=false, Fill/Fit scaling, 0.5x-1.25x speed,
 *    Dark dimming scrim, Smooth Crossfade Loop, Battery Saver auto-pause, Double-tap pause/play).
 * 2) Pre-baked image fallback ("Instant Engine Mode") rendered via the same GLES context
 *    so Video <-> Image switches never mix lockCanvas() and EGLWindowSurface.
 */
class DuskWallLiveService : WallpaperService() {

    private val activeEngines = CopyOnWriteArrayList<DuskWallEngine>()

    override fun onCreateEngine(): Engine {
        val engine = DuskWallEngine()
        activeEngines.add(engine)
        liveEngineInstances.add(engine)
        activeEngineCount.incrementAndGet()
        return engine
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val app = application as? DuskWallApplication ?: return
        val newMode = app.container.resolveActiveThemeUseCase(newConfig)
        activeEngines.forEach { it.onSystemThemeChanged(newMode) }
    }

    inner class DuskWallEngine : Engine() {

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val mainHandler = Handler(Looper.getMainLooper())

        private val powerManager: PowerManager? by lazy {
            getSystemService(PowerManager::class.java)
        }
        private val audioManager: AudioManager? by lazy {
            getSystemService(AudioManager::class.java)
        }

        private var latestPrefs: DuskWallPreferences = DuskWallPreferences()
        private var hasLoadedInitialPrefs: Boolean = false
        private var currentHasAudioTrack: Boolean = false
        private var isExternalMediaPlaying: Boolean = false
        private var currentOutputCapabilities = LiveAudioPolicy.OutputCapabilities(
            hasBluetooth = false,
            hasWiredHeadset = false
        )
        private var audioCallbacksRegistered: Boolean = false

        @Volatile
        private var currentMode: ThemeMode = ThemeMode.DARK

        // Static image fallback bitmaps
        @Volatile
        private var lightBitmap: Bitmap? = null

        @Volatile
        private var darkBitmap: Bitmap? = null

        private var surfaceWidth: Int = 0
        private var surfaceHeight: Int = 0
        private var surfaceReady: Boolean = false

        // Image crossfade state
        private var crossfadeAnimator: ValueAnimator? = null
        private var outgoingMode: ThemeMode? = null
        private var transitionProgress: Float = 1f

        // Video player + unified GL state
        private var exoPlayer: ExoPlayer? = null
        private var glRenderer: VideoSurfaceGlRenderer? = null
        private var cachedInputSurface: Surface? = null
        private var isVideoPipelineAttached: Boolean = false
        private var loadedVideoUri: String? = null
        private var loadedVideoMode: ThemeMode? = null
        private var loadedTrimStartMs: Long = 0L
        private var loadedTrimEndMs: Long? = null
        private var isUserPaused: Boolean = false
        private var isBatterySaverPaused: Boolean = false
        private var themeFadeAlpha: Float = 1f
        private var loopFadeAlpha: Float = 1f
        private var videoThemeAnimator: ValueAnimator? = null

        // Double-tap tracking across onTouchEvent and onCommand
        private var lastTapTimeMs: Long = 0L
        private var lastTapX: Int = 0
        private var lastTapY: Int = 0
        private var lastDoubleTapToggleMs: Long = 0L

        private val gestureDetector = GestureDetector(
            this@DuskWallLiveService,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDoubleTap(e: MotionEvent): Boolean {
                    if (latestPrefs.videoDoubleTapPause && isVideoPipelineAttached) {
                        togglePlaybackOnDoubleTap("onTouchEvent")
                        return true
                    }
                    return false
                }
            },
            mainHandler
        )

        private val systemStateReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> updateBatterySaverState()
                    AudioManager.RINGER_MODE_CHANGED_ACTION -> refreshAudioVolume()
                }
            }
        }

        private val audioDeviceCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                refreshOutputCapabilitiesAndVolume()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                refreshOutputCapabilitiesAndVolume()
            }
        }

        private val audioPlaybackCallback = object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
                refreshExternalPlaybackAndVolume(configs)
            }
        }

        private val loopFadeTicker = object : Runnable {
            override fun run() {
                val player = exoPlayer
                if (player != null && isVisible && latestPrefs.videoSmoothLoopCrossfade &&
                    !isUserPaused && !isBatterySaverPaused
                ) {
                    val duration = player.duration
                    val pos = player.currentPosition
                    loopFadeAlpha = if (duration != C.TIME_UNSET && duration > 1_400L) {
                        when {
                            pos >= duration - LOOP_FADE_MS -> {
                                val remaining = (duration - pos).coerceAtLeast(0L).toFloat()
                                (0.15f + 0.85f * (remaining / LOOP_FADE_MS)).coerceIn(0.15f, 1f)
                            }
                            pos <= LOOP_FADE_MS -> {
                                (0.15f + 0.85f * (pos.toFloat() / LOOP_FADE_MS)).coerceIn(0.15f, 1f)
                            }
                            else -> 1f
                        }
                    } else {
                        1f
                    }
                    pushVideoRenderStyle()
                    mainHandler.postDelayed(this, LOOP_TICK_MS)
                } else if (loopFadeAlpha != 1f) {
                    loopFadeAlpha = 1f
                    pushVideoRenderStyle()
                }
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            val app = application as? DuskWallApplication ?: return
            val container = app.container
            currentMode = container.resolveActiveThemeUseCase(resources.configuration)

            val filter = IntentFilter().apply {
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(systemStateReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(systemStateReceiver, filter)
            }
            registerAudioCallbacks()

            scope.launch {
                reloadAllBitmaps(container.wallpaperCacheManager)
                container.preferencesRepository.preferencesFlow.collect { prefs ->
                    val prevModeSlot = latestPrefs.videoSlotFor(currentMode)
                    latestPrefs = prefs
                    hasLoadedInitialPrefs = true
                    isBatterySaverPaused = prefs.videoPauseInBatterySaver &&
                        (powerManager?.isPowerSaveMode == true)
                    val newSlot = prefs.videoSlotFor(currentMode)
                    val mediaChanged = prevModeSlot.videoUri != newSlot.videoUri ||
                        prevModeSlot.trimStartMs != newSlot.trimStartMs ||
                        prevModeSlot.trimEndMs != newSlot.trimEndMs
                    reconcilePipeline(forceReloadVideo = mediaChanged)
                }
            }

            scope.launch {
                container.wallpaperCacheManager.cacheUpdatedFlow.collect { event ->
                    if (event.isPreStage && event.mode == currentMode) return@collect
                    reloadBitmapForMode(container.wallpaperCacheManager, event.mode)
                    if (!shouldUseVideoMode() && event.mode == currentMode) {
                        drawImageFrame()
                    }
                }
            }
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            surfaceReady = true
            val frame = holder.surfaceFrame
            surfaceWidth = frame.width()
            surfaceHeight = frame.height()
            ensureGlAttached(holder)
            if (hasLoadedInitialPrefs) {
                reconcilePipeline(forceReloadVideo = true)
            } else {
                drawImageFrame()
            }
        }

        override fun onSurfaceChanged(
            holder: SurfaceHolder,
            format: Int,
            width: Int,
            height: Int
        ) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceWidth = width
            surfaceHeight = height
            ensureGlAttached(holder)
            glRenderer?.resize(width, height)
        }

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) {
            super.onSurfaceRedrawNeeded(holder)
            if (isVideoPipelineAttached) {
                pushVideoRenderStyle()
            } else {
                drawImageFrame()
            }
            glRenderer?.redraw()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            surfaceReady = false
            cachedInputSurface = null
            stopLoopTicker()
            persistPlaybackStateForMode(loadedVideoMode ?: currentMode)
            pauseVideoPipeline(persistState = false)
            glRenderer?.detachSurfaceSync()
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            if (visible) {
                val app = application as? DuskWallApplication
                if (app != null) {
                    val liveMode = app.container.resolveActiveThemeUseCase(resources.configuration)
                    if (liveMode != currentMode) {
                        onSystemThemeChanged(liveMode)
                        return
                    }
                }
                updateBatterySaverState()
                refreshAudioObserversAndState()
                if (isVideoPipelineAttached) {
                    syncVideoPlaybackState()
                } else {
                    drawImageFrame()
                }
            } else {
                stopLoopTicker()
                persistPlaybackStateForMode(loadedVideoMode ?: currentMode)
                exoPlayer?.volume = 0f
                exoPlayer?.pause()
                cancelImageCrossfadeAndSnap()
            }
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (latestPrefs.videoDoubleTapPause && isVideoPipelineAttached) {
                gestureDetector.onTouchEvent(event)
            }
            super.onTouchEvent(event)
        }

        override fun onCommand(
            action: String?,
            x: Int,
            y: Int,
            z: Int,
            extras: Bundle?,
            resultRequested: Boolean
        ): Bundle? {
            if (action == WallpaperManager.COMMAND_TAP &&
                latestPrefs.videoDoubleTapPause &&
                isVideoPipelineAttached
            ) {
                val now = SystemClock.uptimeMillis()
                val withinTime = now - lastTapTimeMs <= DOUBLE_TAP_WINDOW_MS
                val withinSlop = hypot((x - lastTapX).toDouble(), (y - lastTapY).toDouble()) <= DOUBLE_TAP_SLOP_PX
                if (withinTime && withinSlop) {
                    lastTapTimeMs = 0L
                    togglePlaybackOnDoubleTap("COMMAND_TAP")
                } else {
                    lastTapTimeMs = now
                    lastTapX = x
                    lastTapY = y
                }
            }
            return super.onCommand(action, x, y, z, extras, resultRequested)
        }

        private fun togglePlaybackOnDoubleTap(source: String) {
            val now = SystemClock.uptimeMillis()
            if (now - lastDoubleTapToggleMs < DOUBLE_TAP_DEDUP_MS) {
                return
            }
            lastDoubleTapToggleMs = now
            lastTapTimeMs = 0L
            isUserPaused = !isUserPaused
            Log.d(TAG, "Double-tap ($source) -> isUserPaused=$isUserPaused")
            persistPlaybackStateForMode(currentMode)
            syncVideoPlaybackState()
        }

        private fun persistPlaybackStateForMode(mode: ThemeMode) {
            val app = application as? DuskWallApplication ?: return
            if (!hasLoadedInitialPrefs) return
            val player = exoPlayer
            val posMs = if (player != null && loadedVideoMode == mode && loadedVideoUri != null) {
                player.currentPosition.coerceAtLeast(0L)
            } else {
                latestPrefs.livePlaybackStateFor(mode).positionMs.coerceAtLeast(0L)
            }
            val paused = if (loadedVideoMode == mode) {
                isUserPaused
            } else {
                latestPrefs.livePlaybackStateFor(mode).isPaused
            }
            persistScope.launch {
                app.container.preferencesRepository.setLivePlaybackState(
                    mode = mode,
                    isPaused = paused,
                    positionMs = posMs
                )
            }
        }

        fun requestRefresh(forceReload: Boolean = false) {
            val app = application as? DuskWallApplication ?: return
            scope.launch {
                val liveMode = app.container.resolveActiveThemeUseCase(resources.configuration)
                if (liveMode != currentMode) {
                    onSystemThemeChanged(liveMode)
                    return@launch
                }
                reloadAllBitmaps(app.container.wallpaperCacheManager)
                latestPrefs = app.container.preferencesRepository.getSnapshot()
                hasLoadedInitialPrefs = true
                reconcilePipeline(forceReloadVideo = forceReload)
            }
        }

        fun onSystemThemeChanged(newMode: ThemeMode) {
            if (currentMode == newMode) return
            val previousMode = currentMode
            persistPlaybackStateForMode(previousMode)
            currentMode = newMode

            if (shouldUseVideoMode()) {
                val folderSlot = latestPrefs.videoSlotFor(newMode)
                if (folderSlot.isFolderMode) {
                    shuffleFolderVideoOnThemeChange(newMode, folderSlot.folderUri, folderSlot.videoUri)
                }
                if (isVisible && surfaceReady) {
                    animateVideoThemeSwap()
                } else {
                    reconcilePipeline(forceReloadVideo = true)
                }
            } else {
                pauseVideoPipeline(persistState = false)
                if (isVisible && surfaceReady) {
                    startImageCrossfade(fromMode = previousMode, toMode = newMode)
                } else {
                    outgoingMode = null
                    transitionProgress = 1f
                    reconcilePipeline()
                }
            }
        }

        private fun shuffleFolderVideoOnThemeChange(
            mode: ThemeMode,
            folderUriString: String?,
            excludeUri: String?
        ) {
            val folderUri = folderUriString?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return
            val app = application as? DuskWallApplication ?: return
            scope.launch {
                val picked = app.container.wallpaperEngine.pickRandomVideoFromFolder(folderUri, excludeUri)
                    ?: return@launch
                val meta = app.container.videoMetadataInspector.inspect(picked)
                app.container.preferencesRepository.setFolderVideoWallpaper(
                    mode = mode,
                    folderUri = folderUriString,
                    pickedVideoUri = picked.toString(),
                    thumbnailUri = meta.thumbnailUri,
                    durationMs = meta.durationMs,
                    width = meta.width,
                    height = meta.height
                )
            }
        }

        private fun shouldUseVideoMode(): Boolean {
            return hasLoadedInitialPrefs &&
                !latestPrefs.videoSlotFor(currentMode).videoUri.isNullOrBlank()
        }

        private fun ensureGlAttached(holder: SurfaceHolder): VideoSurfaceGlRenderer? {
            val surface = holder.surface
            if (!surface.isValid) return null
            val renderer = glRenderer ?: VideoSurfaceGlRenderer().also { glRenderer = it }
            renderer.attachSurface(
                outputSurface = surface,
                width = surfaceWidth.coerceAtLeast(1),
                height = surfaceHeight.coerceAtLeast(1)
            ) { inputSurface ->
                mainHandler.post {
                    if (!surfaceReady) return@post
                    cachedInputSurface = inputSurface
                    if (isVideoPipelineAttached) {
                        exoPlayer?.setVideoSurface(inputSurface)
                    }
                }
            }
            return renderer
        }

        private fun reconcilePipeline(forceReloadVideo: Boolean = false) {
            if (!surfaceReady) return
            if (shouldUseVideoMode()) {
                cancelImageCrossfadeAndSnap()
                attachVideoPipeline(forceReloadVideo = forceReloadVideo)
            } else {
                pauseVideoPipeline()
                drawImageFrame()
            }
        }

        private fun attachVideoPipeline(forceReloadVideo: Boolean) {
            val holder = surfaceHolder ?: return
            if (!holder.surface.isValid) return

            val slot = latestPrefs.videoSlotFor(currentMode)
            val targetUri = slot.videoUri ?: return
            val player = ensureExoPlayer()
            val renderer = ensureGlAttached(holder) ?: return

            if (!isVideoPipelineAttached) {
                isVideoPipelineAttached = true
                cachedInputSurface?.let { player.setVideoSurface(it) }
            }
            renderer.setVideoMode()

            val trimChanged = loadedTrimStartMs != slot.trimStartMs || loadedTrimEndMs != slot.trimEndMs
            val modeChanged = loadedVideoMode != currentMode
            if (forceReloadVideo || loadedVideoUri != targetUri || trimChanged || modeChanged) {
                Log.i(
                    TAG,
                    "Preparing live video mode=$currentMode uri=$targetUri trim=[${slot.trimStartMs}, ${slot.trimEndMs}]"
                )
                if (loadedVideoUri != targetUri) {
                    renderer.resetVideoFrameState()
                }
                val savedState = latestPrefs.livePlaybackStateFor(currentMode)
                isUserPaused = savedState.isPaused
                loadedVideoMode = currentMode
                loadedVideoUri = targetUri
                loadedTrimStartMs = slot.trimStartMs
                loadedTrimEndMs = slot.trimEndMs
                player.setMediaItem(
                    buildClippedMediaItem(
                        videoUri = targetUri,
                        trimStartMs = slot.trimStartMs,
                        trimEndMs = slot.trimEndMs
                    )
                )
                player.prepare()
                if (savedState.positionMs > 0L) {
                    val maxSeek = slot.effectiveDurationMs
                        ?.takeIf { it > 0L }
                        ?: Long.MAX_VALUE
                    player.seekTo(savedState.positionMs.coerceIn(0L, maxSeek))
                }
            }

            applyPlayerSettings(player)
            pushVideoRenderStyle()
            syncVideoPlaybackState()
        }

        private fun pauseVideoPipeline(persistState: Boolean = true) {
            if (persistState) {
                persistPlaybackStateForMode(loadedVideoMode ?: currentMode)
            }
            stopLoopTicker()
            videoThemeAnimator?.cancel()
            videoThemeAnimator = null
            if (isVideoPipelineAttached) {
                isVideoPipelineAttached = false
                exoPlayer?.volume = 0f
                exoPlayer?.pause()
                exoPlayer?.clearVideoSurface()
            }
        }

        private fun ensureExoPlayer(): ExoPlayer {
            exoPlayer?.let { return it }

            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()

            return ExoPlayer.Builder(this@DuskWallLiveService)
                .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ false)
                .build()
                .apply {
                    volume = 0f
                    repeatMode = Player.REPEAT_MODE_ONE
                    addListener(object : Player.Listener {
                        override fun onVideoSizeChanged(videoSize: VideoSize) {
                            if (videoSize.width > 0 && videoSize.height > 0) {
                                glRenderer?.setVideoSize(videoSize.width, videoSize.height)
                            }
                        }

                        override fun onTracksChanged(tracks: Tracks) {
                            currentHasAudioTrack = tracks.groups.any { group ->
                                group.type == C.TRACK_TYPE_AUDIO && group.isSelected
                            }
                            refreshAudioVolume()
                        }

                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            refreshAudioVolume()
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            Log.e(
                                TAG,
                                "ExoPlayer error (${error.errorCodeName}) for uri=$loadedVideoUri",
                                error
                            )
                        }
                    })
                }.also { exoPlayer = it }
        }

        private fun applyPlayerSettings(player: ExoPlayer) {
            player.playbackParameters = PlaybackParameters(latestPrefs.videoPlaybackSpeed.multiplier)
            player.videoScalingMode = when (latestPrefs.videoScalingMode) {
                VideoScalingMode.FILL -> C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                VideoScalingMode.FIT -> C.VIDEO_SCALING_MODE_SCALE_TO_FIT
            }
            refreshAudioObserversAndState()
        }

        private fun registerAudioCallbacks() {
            val am = audioManager ?: return
            if (audioCallbacksRegistered) return
            runCatching {
                am.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)
                am.registerAudioPlaybackCallback(audioPlaybackCallback, mainHandler)
                audioCallbacksRegistered = true
            }
            refreshAudioObserversAndState()
        }

        private fun unregisterAudioCallbacks() {
            val am = audioManager ?: return
            if (!audioCallbacksRegistered) return
            audioCallbacksRegistered = false
            runCatching { am.unregisterAudioDeviceCallback(audioDeviceCallback) }
            runCatching { am.unregisterAudioPlaybackCallback(audioPlaybackCallback) }
        }

        private fun refreshAudioObserversAndState() {
            val am = audioManager
            if (am != null) {
                val devices = runCatching {
                    am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                }.getOrNull() ?: emptyArray()
                currentOutputCapabilities = LiveAudioPolicy.inspectOutputCapabilities(devices)
                val activeConfigs = runCatching { am.activePlaybackConfigurations }.getOrNull()
                isExternalMediaPlaying = computeIsExternalMediaPlaying(am, activeConfigs)
            }
            refreshAudioVolume()
        }

        private fun refreshOutputCapabilitiesAndVolume() {
            val am = audioManager ?: return
            val devices = runCatching {
                am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            }.getOrNull() ?: emptyArray()
            currentOutputCapabilities = LiveAudioPolicy.inspectOutputCapabilities(devices)
            refreshAudioVolume()
        }

        private fun refreshExternalPlaybackAndVolume(
            configs: List<AudioPlaybackConfiguration>?
        ) {
            val am = audioManager ?: return
            isExternalMediaPlaying = computeIsExternalMediaPlaying(am, configs)
            refreshAudioVolume()
        }

        private fun computeIsExternalMediaPlaying(
            am: AudioManager,
            configs: List<AudioPlaybackConfiguration>?
        ): Boolean {
            val activeList = configs ?: runCatching { am.activePlaybackConfigurations }.getOrNull()
                ?: return false

            val ownMoviePlayersCount = liveEngineInstances.count { it.isOwnAudioTrackPlaying() }
            var movieConfigsCount = 0
            for (config in activeList) {
                val attrs = config.audioAttributes ?: continue
                val usage = attrs.usage
                val contentType = attrs.contentType
                val isCallOrVoice = usage == PlatformAudioAttributes.USAGE_VOICE_COMMUNICATION ||
                    usage == PlatformAudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING
                val isMediaOrGame = usage == PlatformAudioAttributes.USAGE_MEDIA ||
                    usage == PlatformAudioAttributes.USAGE_GAME ||
                    usage == PlatformAudioAttributes.USAGE_ASSISTANT
                if (isCallOrVoice) {
                    return true
                }
                if (isMediaOrGame) {
                    if (usage == PlatformAudioAttributes.USAGE_MEDIA &&
                        contentType == PlatformAudioAttributes.CONTENT_TYPE_MOVIE
                    ) {
                        movieConfigsCount++
                    } else {
                        return true
                    }
                }
            }
            if (movieConfigsCount > ownMoviePlayersCount) {
                return true
            }
            return ownMoviePlayersCount == 0 && am.isMusicActive
        }

        private fun isOwnAudioTrackPlaying(): Boolean {
            return isVisible &&
                isVideoPipelineAttached &&
                !isUserPaused &&
                !isBatterySaverPaused &&
                currentHasAudioTrack &&
                (exoPlayer?.isPlaying == true)
        }

        private fun refreshAudioVolume() {
            val player = exoPlayer ?: return
            if (!isVisible || !isVideoPipelineAttached || isUserPaused || isBatterySaverPaused) {
                if (player.volume != 0f) {
                    player.volume = 0f
                }
                return
            }
            val am = audioManager
            val mode = am?.mode ?: AudioManager.MODE_NORMAL
            val isCallActive = mode == AudioManager.MODE_IN_CALL ||
                mode == AudioManager.MODE_IN_COMMUNICATION ||
                mode == AudioManager.MODE_RINGTONE
            val ringerMode = am?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
            val targetVolume = LiveAudioPolicy.resolveEffectiveVolume(
                prefs = latestPrefs,
                outputCapabilities = currentOutputCapabilities,
                isExternalMediaPlaying = isExternalMediaPlaying,
                isCallActive = isCallActive,
                ringerMode = ringerMode
            )
            if (player.volume != targetVolume) {
                player.volume = targetVolume
            }
        }

        private fun pushVideoRenderStyle() {
            val slot = latestPrefs.videoSlotFor(currentMode)
            val dim = if (currentMode == ThemeMode.DARK) latestPrefs.videoDarkDimmingPercent else 0f
            val combinedFade = (themeFadeAlpha * loopFadeAlpha).coerceIn(0f, 1f)
            glRenderer?.updateStyle(
                scalingMode = latestPrefs.videoScalingMode,
                dimAlpha = dim,
                fadeAlpha = combinedFade,
                cropPreset = slot.cropPreset,
                cropScale = slot.cropScale,
                cropOffsetX = slot.cropOffsetX,
                cropOffsetY = slot.cropOffsetY,
                rotationDegrees = slot.normalizedRotation,
                isMirrored = slot.isMirrored,
                flipVertical = slot.flipVertical,
                brightness = slot.brightness,
                contrast = slot.contrast,
                saturation = slot.saturation,
                blurRadius = slot.blurRadius,
                blurStyle = slot.blurStyle
            )
        }

        private fun updateBatterySaverState() {
            val shouldPause = latestPrefs.videoPauseInBatterySaver &&
                (powerManager?.isPowerSaveMode == true)
            if (isBatterySaverPaused != shouldPause) {
                persistPlaybackStateForMode(loadedVideoMode ?: currentMode)
                isBatterySaverPaused = shouldPause
                syncVideoPlaybackState()
            }
        }

        private fun syncVideoPlaybackState() {
            val player = exoPlayer ?: return
            if (!isVideoPipelineAttached) return

            val shouldPlay = isVisible && !isUserPaused && !isBatterySaverPaused
            if (shouldPlay) {
                refreshAudioVolume()
                player.play()
                startLoopTickerIfNeeded()
            } else {
                player.volume = 0f
                player.pause()
                stopLoopTicker()
            }
        }

        private fun startLoopTickerIfNeeded() {
            mainHandler.removeCallbacks(loopFadeTicker)
            if (latestPrefs.videoSmoothLoopCrossfade && isVisible && !isUserPaused && !isBatterySaverPaused) {
                mainHandler.post(loopFadeTicker)
            } else {
                loopFadeAlpha = 1f
                pushVideoRenderStyle()
            }
        }

        private fun stopLoopTicker() {
            mainHandler.removeCallbacks(loopFadeTicker)
        }

        private fun animateVideoThemeSwap() {
            videoThemeAnimator?.cancel()
            var swapped = false
            val animator = ValueAnimator.ofFloat(1f, 0.05f, 1f).apply {
                duration = VIDEO_SWAP_DURATION_MS
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener { anim ->
                    themeFadeAlpha = (anim.animatedValue as Float).coerceIn(0.05f, 1f)
                    if (!swapped && anim.animatedFraction >= 0.38f) {
                        swapped = true
                        reconcilePipeline(forceReloadVideo = true)
                    } else {
                        pushVideoRenderStyle()
                    }
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        themeFadeAlpha = 1f
                        if (!swapped) {
                            reconcilePipeline(forceReloadVideo = true)
                        } else {
                            pushVideoRenderStyle()
                        }
                    }

                    override fun onAnimationCancel(animation: Animator) {
                        themeFadeAlpha = 1f
                        pushVideoRenderStyle()
                    }
                })
            }
            videoThemeAnimator = animator
            animator.start()
        }

        // --- Static Image Fallback ("Instant Engine Mode") via GL ---

        private fun startImageCrossfade(fromMode: ThemeMode, toMode: ThemeMode) {
            crossfadeAnimator?.cancel()
            outgoingMode = fromMode
            currentMode = toMode
            transitionProgress = 0f

            val animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = IMAGE_CROSSFADE_DURATION_MS
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener { valueAnimator ->
                    transitionProgress = (valueAnimator.animatedValue as Float).coerceIn(0f, 1f)
                    drawImageFrame()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        outgoingMode = null
                        transitionProgress = 1f
                        drawImageFrame()
                    }

                    override fun onAnimationCancel(animation: Animator) {
                        outgoingMode = null
                        transitionProgress = 1f
                    }
                })
            }
            crossfadeAnimator = animator
            animator.start()
        }

        private fun cancelImageCrossfadeAndSnap() {
            crossfadeAnimator?.cancel()
            crossfadeAnimator = null
            outgoingMode = null
            transitionProgress = 1f
        }

        private suspend fun reloadAllBitmaps(cacheManager: WallpaperCacheManager) {
            reloadBitmapForMode(cacheManager, ThemeMode.LIGHT)
            reloadBitmapForMode(cacheManager, ThemeMode.DARK)
        }

        private suspend fun reloadBitmapForMode(
            cacheManager: WallpaperCacheManager,
            mode: ThemeMode
        ) {
            val decoded = cacheManager.decodeReadyBitmapForLiveEngine(mode)
            when (mode) {
                ThemeMode.LIGHT -> {
                    val old = lightBitmap
                    lightBitmap = decoded
                    if (old != null && old !== decoded) {
                        glRenderer?.postRecycle(old) ?: run { if (!old.isRecycled) old.recycle() }
                    }
                }
                ThemeMode.DARK -> {
                    val old = darkBitmap
                    darkBitmap = decoded
                    if (old != null && old !== decoded) {
                        glRenderer?.postRecycle(old) ?: run { if (!old.isRecycled) old.recycle() }
                    }
                }
            }
        }

        private fun bitmapFor(mode: ThemeMode): Bitmap? = when (mode) {
            ThemeMode.LIGHT -> lightBitmap
            ThemeMode.DARK -> darkBitmap
        }

        private fun drawImageFrame() {
            if (isVideoPipelineAttached || !surfaceReady) return
            val holder = surfaceHolder ?: return
            val renderer = ensureGlAttached(holder) ?: return
            val incomingMode = currentMode
            val prevMode = outgoingMode
            val primary = bitmapFor(incomingMode)
            val outgoing = if (prevMode != null && transitionProgress < 0.999f) {
                bitmapFor(prevMode)
            } else {
                null
            }
            renderer.renderStaticFrame(
                primary = primary,
                outgoing = outgoing,
                progress = transitionProgress,
                primaryIsDark = incomingMode == ThemeMode.DARK,
                outgoingIsDark = prevMode == ThemeMode.DARK
            )
        }

        private var destroyed: Boolean = false

        override fun onDestroy() {
            if (!destroyed) {
                destroyed = true
                activeEngineCount.updateAndGet { count -> (count - 1).coerceAtLeast(0) }
            }
            activeEngines.remove(this)
            liveEngineInstances.remove(this)
            persistPlaybackStateForMode(loadedVideoMode ?: currentMode)
            runCatching { unregisterReceiver(systemStateReceiver) }
            unregisterAudioCallbacks()
            stopLoopTicker()
            videoThemeAnimator?.cancel()
            cancelImageCrossfadeAndSnap()
            scope.cancel()
            exoPlayer?.release()
            exoPlayer = null
            glRenderer?.release()
            glRenderer = null
            cachedInputSurface = null
            lightBitmap?.let { if (!it.isRecycled) it.recycle() }
            darkBitmap?.let { if (!it.isRecycled) it.recycle() }
            lightBitmap = null
            darkBitmap = null
            super.onDestroy()
        }
    }

    companion object {
        private const val TAG = "DuskWallLiveService"
        private const val IMAGE_CROSSFADE_DURATION_MS = 300L
        private const val VIDEO_SWAP_DURATION_MS = 320L
        private const val LOOP_FADE_MS = 350L
        private const val LOOP_TICK_MS = 32L
        private const val DOUBLE_TAP_WINDOW_MS = 350L
        private const val DOUBLE_TAP_SLOP_PX = 140.0
        private const val DOUBLE_TAP_DEDUP_MS = 450L

        private val activeEngineCount = AtomicInteger(0)
        private val liveEngineInstances = CopyOnWriteArrayList<DuskWallEngine>()

        fun hasActiveEngines(): Boolean = activeEngineCount.get() > 0

        fun requestActiveRefresh(forceReload: Boolean = false) {
            liveEngineInstances.forEach { engine ->
                engine.requestRefresh(forceReload = forceReload)
            }
        }
    }
}
