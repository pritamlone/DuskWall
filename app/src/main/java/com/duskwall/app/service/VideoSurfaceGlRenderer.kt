package com.duskwall.app.service

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import com.duskwall.app.domain.model.StaticCropPreset
import com.duskwall.app.domain.model.StaticImageEdit
import com.duskwall.app.domain.model.VideoBlurStyle
import com.duskwall.app.domain.model.VideoScalingMode
import com.duskwall.app.domain.model.VideoSlotConfig
import com.duskwall.app.wallpaper.WallpaperEngine
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Unified OpenGL ES 2.0 renderer for DuskWallLiveService.
 * Owns the WallpaperService SurfaceHolder EGLSurface for both:
 *  1) Hardware-decoded Media3 ExoPlayer video frames via SurfaceTexture (GL_TEXTURE_EXTERNAL_OES)
 *  2) Pre-baked static Light/Dark fallback bitmaps with crossfade via GL_TEXTURE_2D
 * Keeping all rendering in GL prevents Surface.lockCanvas() (NATIVE_WINDOW_API_CPU) from
 * tainting the WindowSurface and causing EGL_BAD_ALLOC on subsequent video switches.
 */
class VideoSurfaceGlRenderer {

    private enum class RenderMode {
        IDLE,
        VIDEO,
        STATIC_BITMAP
    }

    private var glThread: HandlerThread? = null
    private var glHandler: Handler? = null

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglConfig: EGLConfig? = null
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var attachedOutputSurface: Surface? = null

    // OES video shader handles (zero-blur fast path + tone/dim/fade)
    private var videoProgramId: Int = 0
    private var videoTextureId: Int = 0
    private var videoPositionHandle: Int = -1
    private var videoTexCoordHandle: Int = -1
    private var videoMvpMatrixHandle: Int = -1
    private var videoTexMatrixHandle: Int = -1
    private var videoDimAlphaHandle: Int = -1
    private var videoFadeAlphaHandle: Int = -1
    private var videoBrightnessHandle: Int = -1
    private var videoContrastHandle: Int = -1
    private var videoSaturationHandle: Int = -1

    // Downsampled OES -> FBO pass handles (1 tap per downsampled texel)
    private var downsampleProgramId: Int = 0
    private var downsamplePositionHandle: Int = -1
    private var downsampleTexCoordHandle: Int = -1
    private var downsampleMvpMatrixHandle: Int = -1
    private var downsampleTexMatrixHandle: Int = -1

    // Separable horizontal blur pass (sampler2D -> sampler2D)
    private var blurPassProgramId: Int = 0
    private var blurPassPositionHandle: Int = -1
    private var blurPassTexCoordHandle: Int = -1
    private var blurPassOffsetHandle: Int = -1

    // Vertical blur + tone/dim/fade composite pass (sampler2D -> screen)
    private var blurCompositeProgramId: Int = 0
    private var blurCompositePositionHandle: Int = -1
    private var blurCompositeTexCoordHandle: Int = -1
    private var blurCompositeOffsetHandle: Int = -1
    private var blurCompositeDimAlphaHandle: Int = -1
    private var blurCompositeFadeAlphaHandle: Int = -1
    private var blurCompositeBrightnessHandle: Int = -1
    private var blurCompositeContrastHandle: Int = -1
    private var blurCompositeSaturationHandle: Int = -1
    private var blurCompositeLiquidGlassHandle: Int = -1
    private var blurCompositeBlurStrengthHandle: Int = -1

    // Offscreen ping-pong FBOs for scalable cross-device blur
    private var blurFboA: Int = 0
    private var blurTexA: Int = 0
    private var blurFboB: Int = 0
    private var blurTexB: Int = 0
    private var blurFboWidth: Int = 0
    private var blurFboHeight: Int = 0
    private var blurFboFailed: Boolean = false

    // 2D static bitmap shader handles
    private var bitmapProgramId: Int = 0
    private var bitmapPositionHandle: Int = -1
    private var bitmapTexCoordHandle: Int = -1
    private var bitmapMvpMatrixHandle: Int = -1
    private var bitmapAlphaHandle: Int = -1

    private var primaryBitmapTexId: Int = 0
    private var outgoingBitmapTexId: Int = 0
    private var uploadedPrimaryRef: Bitmap? = null
    private var uploadedOutgoingRef: Bitmap? = null
    private var uploadedPrimaryW: Int = 1080
    private var uploadedPrimaryH: Int = 1920
    private var uploadedOutgoingW: Int = 1080
    private var uploadedOutgoingH: Int = 1920

    private var staticPrimaryBitmap: Bitmap? = null
    private var staticOutgoingBitmap: Bitmap? = null
    private var staticProgress: Float = 1f
    private var staticPrimaryIsDark: Boolean = true
    private var staticOutgoingIsDark: Boolean = true

    private var surfaceTexture: SurfaceTexture? = null
    private var videoInputSurface: Surface? = null

    private val vertexBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(QUAD_VERTICES.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(QUAD_VERTICES)
        .apply { position(0) }

    private val texCoordBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(QUAD_TEX_COORDS.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(QUAD_TEX_COORDS)
        .apply { position(0) }

    private val mvpMatrix = FloatArray(16)
    private val texMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }

    @Volatile
    private var renderMode: RenderMode = RenderMode.IDLE

    @Volatile
    private var surfaceWidth: Int = 0

    @Volatile
    private var surfaceHeight: Int = 0

    @Volatile
    private var videoWidth: Int = 1080

    @Volatile
    private var videoHeight: Int = 1920

    @Volatile
    private var scalingMode: VideoScalingMode = VideoScalingMode.FILL

    @Volatile
    private var dimAlpha: Float = 0f

    @Volatile
    private var fadeAlpha: Float = 1f

    @Volatile
    private var cropScale: Float = 1f

    @Volatile
    private var cropOffsetX: Float = 0f

    @Volatile
    private var cropOffsetY: Float = 0f

    @Volatile
    private var rotationDegrees: Int = 0

    @Volatile
    private var isMirrored: Boolean = false

    @Volatile
    private var flipVertical: Boolean = false

    @Volatile
    private var cropPreset: StaticCropPreset = StaticCropPreset.FILL_CROP

    @Volatile
    private var brightness: Float = 0f

    @Volatile
    private var contrast: Float = 1f

    @Volatile
    private var saturation: Float = 1f

    @Volatile
    private var blurRadius: Float = 0f

    @Volatile
    private var blurStyle: VideoBlurStyle = VideoBlurStyle.NORMAL

    @Volatile
    private var hasVideoFrame: Boolean = false

    @Volatile
    private var loggedFirstVideoFrame: Boolean = false

    fun attachSurface(
        outputSurface: Surface,
        width: Int,
        height: Int,
        onInputSurfaceReady: (Surface) -> Unit
    ) {
        ensureThread()
        glHandler?.post {
            if (!outputSurface.isValid) {
                Log.w(TAG, "attachSurface skipped: outputSurface is invalid")
                return@post
            }
            if (!initEglIfNeeded()) return@post

            val needNewWindowSurface =
                attachedOutputSurface !== outputSurface || eglSurface == EGL14.EGL_NO_SURFACE
            if (needNewWindowSurface) {
                destroyWindowSurface()
                val attrs = intArrayOf(EGL14.EGL_NONE)
                val config = eglConfig ?: return@post
                val newSurface = EGL14.eglCreateWindowSurface(
                    eglDisplay,
                    config,
                    outputSurface,
                    attrs,
                    0
                )
                if (newSurface == EGL14.EGL_NO_SURFACE) {
                    val err = EGL14.eglGetError()
                    Log.e(TAG, "eglCreateWindowSurface failed: 0x${err.toString(16)}")
                    return@post
                }
                eglSurface = newSurface
                attachedOutputSurface = outputSurface
                loggedFirstVideoFrame = false
            }

            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                val err = EGL14.eglGetError()
                Log.e(TAG, "eglMakeCurrent failed: 0x${err.toString(16)}")
                return@post
            }

            surfaceWidth = width.coerceAtLeast(1)
            surfaceHeight = height.coerceAtLeast(1)
            initGlProgramsIfNeeded()
            ensureInputTexture()

            drawActiveContent()
            videoInputSurface?.let { onInputSurfaceReady(it) }
        }
    }

    fun setVideoMode() {
        glHandler?.post {
            renderMode = RenderMode.VIDEO
            if (hasVideoFrame) {
                drawVideoFrame()
            } else {
                drawFallbackClear(staticPrimaryIsDark)
            }
        }
    }

    fun resetVideoFrameState() {
        glHandler?.post {
            hasVideoFrame = false
            loggedFirstVideoFrame = false
        }
    }

    fun renderStaticFrame(
        primary: Bitmap?,
        outgoing: Bitmap?,
        progress: Float,
        primaryIsDark: Boolean,
        outgoingIsDark: Boolean
    ) {
        ensureThread()
        glHandler?.post {
            renderMode = RenderMode.STATIC_BITMAP
            staticPrimaryBitmap = primary
            staticOutgoingBitmap = outgoing
            staticProgress = progress.coerceIn(0f, 1f)
            staticPrimaryIsDark = primaryIsDark
            staticOutgoingIsDark = outgoingIsDark
            drawStaticFrame()
        }
    }

    fun redraw() {
        glHandler?.post {
            drawActiveContent()
        }
    }

    fun resize(width: Int, height: Int) {
        glHandler?.post {
            surfaceWidth = width.coerceAtLeast(1)
            surfaceHeight = height.coerceAtLeast(1)
            drawActiveContent()
        }
    }

    fun setVideoSize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        glHandler?.post {
            videoWidth = width
            videoHeight = height
            if (renderMode == RenderMode.VIDEO && hasVideoFrame) {
                drawVideoFrame()
            }
        }
    }

    fun updateStyle(
        scalingMode: VideoScalingMode,
        dimAlpha: Float,
        fadeAlpha: Float,
        cropPreset: StaticCropPreset = StaticCropPreset.FILL_CROP,
        cropScale: Float = 1f,
        cropOffsetX: Float = 0f,
        cropOffsetY: Float = 0f,
        rotationDegrees: Int = 0,
        isMirrored: Boolean = false,
        flipVertical: Boolean = false,
        brightness: Float = 0f,
        contrast: Float = 1f,
        saturation: Float = 1f,
        blurRadius: Float = 0f,
        blurStyle: VideoBlurStyle = VideoBlurStyle.NORMAL
    ) {
        val minScale = if (cropPreset == StaticCropPreset.FREE) StaticImageEdit.MIN_FREE_SCALE else 1f
        this.scalingMode = scalingMode
        this.dimAlpha = dimAlpha.coerceIn(0f, 0.60f)
        this.fadeAlpha = fadeAlpha.coerceIn(0f, 1f)
        this.cropPreset = cropPreset
        this.cropScale = cropScale.coerceIn(minScale, StaticImageEdit.MAX_CROP_SCALE)
        this.cropOffsetX = cropOffsetX.coerceIn(-StaticImageEdit.MAX_CROP_OFFSET, StaticImageEdit.MAX_CROP_OFFSET)
        this.cropOffsetY = cropOffsetY.coerceIn(-StaticImageEdit.MAX_CROP_OFFSET, StaticImageEdit.MAX_CROP_OFFSET)
        this.rotationDegrees = VideoSlotConfig.normalizeRotationDegrees(rotationDegrees)
        this.isMirrored = isMirrored
        this.flipVertical = flipVertical
        this.brightness = brightness.coerceIn(StaticImageEdit.MIN_BRIGHTNESS, StaticImageEdit.MAX_BRIGHTNESS)
        this.contrast = contrast.coerceIn(StaticImageEdit.MIN_CONTRAST, StaticImageEdit.MAX_CONTRAST)
        this.saturation = saturation.coerceIn(StaticImageEdit.MIN_SATURATION, StaticImageEdit.MAX_SATURATION)
        this.blurRadius = blurRadius.coerceIn(0f, StaticImageEdit.MAX_BLUR_RADIUS)
        this.blurStyle = blurStyle
        glHandler?.post {
            if (renderMode == RenderMode.VIDEO && hasVideoFrame) {
                drawVideoFrame()
            }
        }
    }

    fun postRecycle(bitmap: Bitmap?) {
        if (bitmap == null) return
        val handler = glHandler
        if (handler == null) {
            if (!bitmap.isRecycled) bitmap.recycle()
            return
        }
        handler.post {
            if (uploadedPrimaryRef === bitmap) {
                uploadedPrimaryRef = null
            }
            if (uploadedOutgoingRef === bitmap) {
                uploadedOutgoingRef = null
            }
            if (staticPrimaryBitmap === bitmap) {
                staticPrimaryBitmap = null
            }
            if (staticOutgoingBitmap === bitmap) {
                staticOutgoingBitmap = null
            }
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    fun detachSurfaceSync() {
        val handler = glHandler ?: return
        val latch = CountDownLatch(1)
        handler.post {
            try {
                hasVideoFrame = false
                loggedFirstVideoFrame = false
                ensureCurrentContextForCleanup()
                destroyInputTexture()
                destroyBlurFbos()
                destroyStaticTextures()
                destroyWindowSurface()
                attachedOutputSurface = null
                blurFboFailed = false
            } finally {
                latch.countDown()
            }
        }
        runCatching { latch.await(400, TimeUnit.MILLISECONDS) }
    }

    fun release() {
        val handler = glHandler
        if (handler != null) {
            val latch = CountDownLatch(1)
            handler.post {
                try {
                    hasVideoFrame = false
                    loggedFirstVideoFrame = false
                    ensureCurrentContextForCleanup()
                    destroyInputTexture()
                    destroyBlurFbos()
                    destroyStaticTextures()
                    val hasContext = EGL14.eglGetCurrentContext() != EGL14.EGL_NO_CONTEXT
                    if (videoProgramId != 0) {
                        if (hasContext) GLES20.glDeleteProgram(videoProgramId)
                        videoProgramId = 0
                    }
                    if (downsampleProgramId != 0) {
                        if (hasContext) GLES20.glDeleteProgram(downsampleProgramId)
                        downsampleProgramId = 0
                    }
                    if (blurPassProgramId != 0) {
                        if (hasContext) GLES20.glDeleteProgram(blurPassProgramId)
                        blurPassProgramId = 0
                    }
                    if (blurCompositeProgramId != 0) {
                        if (hasContext) GLES20.glDeleteProgram(blurCompositeProgramId)
                        blurCompositeProgramId = 0
                    }
                    if (bitmapProgramId != 0) {
                        if (hasContext) GLES20.glDeleteProgram(bitmapProgramId)
                        bitmapProgramId = 0
                    }
                    destroyWindowSurface()
                    attachedOutputSurface = null
                    if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                        EGL14.eglMakeCurrent(
                            eglDisplay,
                            EGL14.EGL_NO_SURFACE,
                            EGL14.EGL_NO_SURFACE,
                            EGL14.EGL_NO_CONTEXT
                        )
                        if (eglContext != EGL14.EGL_NO_CONTEXT) {
                            EGL14.eglDestroyContext(eglDisplay, eglContext)
                            eglContext = EGL14.EGL_NO_CONTEXT
                        }
                        EGL14.eglTerminate(eglDisplay)
                        eglDisplay = EGL14.EGL_NO_DISPLAY
                    }
                } finally {
                    latch.countDown()
                }
            }
            runCatching { latch.await(500, TimeUnit.MILLISECONDS) }
        }
        glThread?.quitSafely()
        glThread = null
        glHandler = null
    }

    private fun ensureCurrentContextForCleanup() {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY &&
            eglContext != EGL14.EGL_NO_CONTEXT &&
            eglSurface != EGL14.EGL_NO_SURFACE
        ) {
            EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
        }
    }

    private fun ensureThread() {
        if (glThread == null) {
            val thread = HandlerThread("DuskWallVideoGL").apply { start() }
            glThread = thread
            glHandler = Handler(thread.looper)
        }
    }

    private fun initEglIfNeeded(): Boolean {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY && eglContext != EGL14.EGL_NO_CONTEXT) return true

        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
            Log.e(TAG, "eglGetDisplay failed")
            return false
        }
        val version = IntArray(2)
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
            Log.e(TAG, "eglInitialize failed")
            eglDisplay = EGL14.EGL_NO_DISPLAY
            return false
        }

        val configAttribs = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        if (!EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0) ||
            configs[0] == null
        ) {
            Log.e(TAG, "eglChooseConfig failed")
            return false
        }
        eglConfig = configs[0]

        val contextAttribs = intArrayOf(
            EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
            EGL14.EGL_NONE
        )
        eglContext = EGL14.eglCreateContext(
            eglDisplay,
            eglConfig,
            EGL14.EGL_NO_CONTEXT,
            contextAttribs,
            0
        )
        if (eglContext == EGL14.EGL_NO_CONTEXT) {
            Log.e(TAG, "eglCreateContext failed: 0x${EGL14.eglGetError().toString(16)}")
            return false
        }
        return true
    }

    private fun initGlProgramsIfNeeded() {
        if (videoProgramId == 0) {
            val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, VIDEO_VERTEX_SHADER)
            val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, VIDEO_FRAGMENT_SHADER)
            videoProgramId = GLES20.glCreateProgram().also { prog ->
                GLES20.glAttachShader(prog, vertexShader)
                GLES20.glAttachShader(prog, fragmentShader)
                GLES20.glLinkProgram(prog)
            }
            GLES20.glDeleteShader(vertexShader)
            GLES20.glDeleteShader(fragmentShader)

            videoPositionHandle = GLES20.glGetAttribLocation(videoProgramId, "aPosition")
            videoTexCoordHandle = GLES20.glGetAttribLocation(videoProgramId, "aTexCoord")
            videoMvpMatrixHandle = GLES20.glGetUniformLocation(videoProgramId, "uMvpMatrix")
            videoTexMatrixHandle = GLES20.glGetUniformLocation(videoProgramId, "uTexMatrix")
            videoDimAlphaHandle = GLES20.glGetUniformLocation(videoProgramId, "uDimAlpha")
            videoFadeAlphaHandle = GLES20.glGetUniformLocation(videoProgramId, "uFadeAlpha")
            videoBrightnessHandle = GLES20.glGetUniformLocation(videoProgramId, "uBrightness")
            videoContrastHandle = GLES20.glGetUniformLocation(videoProgramId, "uContrast")
            videoSaturationHandle = GLES20.glGetUniformLocation(videoProgramId, "uSaturation")
        }

        if (downsampleProgramId == 0) {
            val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, VIDEO_VERTEX_SHADER)
            val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, DOWNSAMPLE_FRAGMENT_SHADER)
            downsampleProgramId = GLES20.glCreateProgram().also { prog ->
                GLES20.glAttachShader(prog, vertexShader)
                GLES20.glAttachShader(prog, fragmentShader)
                GLES20.glLinkProgram(prog)
            }
            GLES20.glDeleteShader(vertexShader)
            GLES20.glDeleteShader(fragmentShader)

            downsamplePositionHandle = GLES20.glGetAttribLocation(downsampleProgramId, "aPosition")
            downsampleTexCoordHandle = GLES20.glGetAttribLocation(downsampleProgramId, "aTexCoord")
            downsampleMvpMatrixHandle = GLES20.glGetUniformLocation(downsampleProgramId, "uMvpMatrix")
            downsampleTexMatrixHandle = GLES20.glGetUniformLocation(downsampleProgramId, "uTexMatrix")
        }

        if (blurPassProgramId == 0) {
            val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, FULLSCREEN_VERTEX_SHADER)
            val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, BLUR_PASS_FRAGMENT_SHADER)
            blurPassProgramId = GLES20.glCreateProgram().also { prog ->
                GLES20.glAttachShader(prog, vertexShader)
                GLES20.glAttachShader(prog, fragmentShader)
                GLES20.glLinkProgram(prog)
            }
            GLES20.glDeleteShader(vertexShader)
            GLES20.glDeleteShader(fragmentShader)

            blurPassPositionHandle = GLES20.glGetAttribLocation(blurPassProgramId, "aPosition")
            blurPassTexCoordHandle = GLES20.glGetAttribLocation(blurPassProgramId, "aTexCoord")
            blurPassOffsetHandle = GLES20.glGetUniformLocation(blurPassProgramId, "uBlurOffset")
        }

        if (blurCompositeProgramId == 0) {
            val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, FULLSCREEN_VERTEX_SHADER)
            val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, BLUR_COMPOSITE_FRAGMENT_SHADER)
            blurCompositeProgramId = GLES20.glCreateProgram().also { prog ->
                GLES20.glAttachShader(prog, vertexShader)
                GLES20.glAttachShader(prog, fragmentShader)
                GLES20.glLinkProgram(prog)
            }
            GLES20.glDeleteShader(vertexShader)
            GLES20.glDeleteShader(fragmentShader)

            blurCompositePositionHandle = GLES20.glGetAttribLocation(blurCompositeProgramId, "aPosition")
            blurCompositeTexCoordHandle = GLES20.glGetAttribLocation(blurCompositeProgramId, "aTexCoord")
            blurCompositeOffsetHandle = GLES20.glGetUniformLocation(blurCompositeProgramId, "uBlurOffset")
            blurCompositeDimAlphaHandle = GLES20.glGetUniformLocation(blurCompositeProgramId, "uDimAlpha")
            blurCompositeFadeAlphaHandle = GLES20.glGetUniformLocation(blurCompositeProgramId, "uFadeAlpha")
            blurCompositeBrightnessHandle = GLES20.glGetUniformLocation(blurCompositeProgramId, "uBrightness")
            blurCompositeContrastHandle = GLES20.glGetUniformLocation(blurCompositeProgramId, "uContrast")
            blurCompositeSaturationHandle = GLES20.glGetUniformLocation(blurCompositeProgramId, "uSaturation")
            blurCompositeLiquidGlassHandle = GLES20.glGetUniformLocation(blurCompositeProgramId, "uLiquidGlass")
            blurCompositeBlurStrengthHandle = GLES20.glGetUniformLocation(blurCompositeProgramId, "uBlurStrength")
        }

        if (bitmapProgramId == 0) {
            val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, BITMAP_VERTEX_SHADER)
            val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, BITMAP_FRAGMENT_SHADER)
            bitmapProgramId = GLES20.glCreateProgram().also { prog ->
                GLES20.glAttachShader(prog, vertexShader)
                GLES20.glAttachShader(prog, fragmentShader)
                GLES20.glLinkProgram(prog)
            }
            GLES20.glDeleteShader(vertexShader)
            GLES20.glDeleteShader(fragmentShader)

            bitmapPositionHandle = GLES20.glGetAttribLocation(bitmapProgramId, "aPosition")
            bitmapTexCoordHandle = GLES20.glGetAttribLocation(bitmapProgramId, "aTexCoord")
            bitmapMvpMatrixHandle = GLES20.glGetUniformLocation(bitmapProgramId, "uMvpMatrix")
            bitmapAlphaHandle = GLES20.glGetUniformLocation(bitmapProgramId, "uAlpha")
        }
    }

    private fun ensureInputTexture() {
        if (surfaceTexture != null) return

        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        videoTextureId = textures[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, videoTextureId)
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MIN_FILTER,
            GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MAG_FILTER,
            GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_S,
            GLES20.GL_CLAMP_TO_EDGE
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_T,
            GLES20.GL_CLAMP_TO_EDGE
        )

        val st = SurfaceTexture(videoTextureId)
        st.setOnFrameAvailableListener {
            glHandler?.post {
                runCatching {
                    st.updateTexImage()
                    st.getTransformMatrix(texMatrix)
                    hasVideoFrame = true
                    if (renderMode == RenderMode.VIDEO) {
                        drawVideoFrame()
                    }
                }.onFailure { err ->
                    Log.w(TAG, "onFrameAvailable error", err)
                }
            }
        }
        surfaceTexture = st
        videoInputSurface = Surface(st)
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        return shader
    }

    private fun drawActiveContent() {
        when (renderMode) {
            RenderMode.VIDEO -> {
                if (hasVideoFrame) drawVideoFrame() else drawFallbackClear(staticPrimaryIsDark)
            }
            RenderMode.STATIC_BITMAP -> drawStaticFrame()
            RenderMode.IDLE -> drawFallbackClear(staticPrimaryIsDark)
        }
    }

    private fun drawFallbackClear(isDark: Boolean) {
        if (eglSurface == EGL14.EGL_NO_SURFACE) return
        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
        if (isDark) {
            GLES20.glClearColor(0.047f, 0.051f, 0.071f, 1f)
        } else {
            GLES20.glClearColor(0.957f, 0.961f, 0.976f, 1f)
        }
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    private fun drawVideoFrame() {
        if (eglSurface == EGL14.EGL_NO_SURFACE || videoProgramId == 0 || videoTextureId == 0) return
        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return

        GLES20.glDisable(GLES20.GL_BLEND)
        updateMvpMatrix(videoWidth, videoHeight, scalingMode, applyCrop = true)

        val wantsBlur = blurRadius > 0.25f && !blurFboFailed
        val renderedBlurred = if (wantsBlur) drawVideoFrameBlurred() else false
        if (!renderedBlurred) {
            drawVideoFrameDirect()
        }

        EGL14.eglSwapBuffers(eglDisplay, eglSurface)

        if (!loggedFirstVideoFrame) {
            loggedFirstVideoFrame = true
            Log.i(TAG, "First video GL frame rendered (${videoWidth}x${videoHeight} -> ${surfaceWidth}x${surfaceHeight})")
        }
    }

    private fun drawVideoFrameDirect() {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        GLES20.glUseProgram(videoProgramId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, videoTextureId)

        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(videoPositionHandle)
        GLES20.glVertexAttribPointer(videoPositionHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        texCoordBuffer.position(0)
        GLES20.glEnableVertexAttribArray(videoTexCoordHandle)
        GLES20.glVertexAttribPointer(videoTexCoordHandle, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

        GLES20.glUniformMatrix4fv(videoMvpMatrixHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(videoTexMatrixHandle, 1, false, texMatrix, 0)
        GLES20.glUniform1f(videoDimAlphaHandle, dimAlpha)
        GLES20.glUniform1f(videoFadeAlphaHandle, fadeAlpha)
        GLES20.glUniform1f(videoBrightnessHandle, brightness)
        GLES20.glUniform1f(videoContrastHandle, contrast)
        GLES20.glUniform1f(videoSaturationHandle, saturation)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(videoPositionHandle)
        GLES20.glDisableVertexAttribArray(videoTexCoordHandle)
    }

    /**
     * Scalable 3-pass downsampled separable Gaussian blur:
     * 1) Downsample OES video frame once into small GL_TEXTURE_2D FBO (max 360px long edge).
     * 2) Horizontal 5-tap bilinear Gaussian blur (FBO A -> FBO B).
     * 3) Vertical 5-tap bilinear Gaussian blur + tone/dim/fade directly to screen (FBO B -> screen).
     * Cuts OES YUV->RGB conversions by ~140x compared to full-res 9-tap OES sampling.
     */
    private fun drawVideoFrameBlurred(): Boolean {
        if (downsampleProgramId == 0 || blurPassProgramId == 0 || blurCompositeProgramId == 0) {
            return false
        }
        val (fboW, fboH) = computeBlurBufferSize(surfaceWidth, surfaceHeight)
        if (!ensureBlurFbos(fboW, fboH)) {
            return false
        }

        val normBlur = (blurRadius / StaticImageEdit.MAX_BLUR_RADIUS).coerceIn(0f, 1f)
        val radiusScale = 0.6f + normBlur * 1.9f
        val stepX = radiusScale / fboW.toFloat()
        val stepY = radiusScale / fboH.toFloat()

        // Pass 1: Downsample OES -> blurFboA (single tap per downsampled texel, applies crop/rotate/mirror)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, blurFboA)
        GLES20.glViewport(0, 0, fboW, fboH)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        GLES20.glUseProgram(downsampleProgramId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, videoTextureId)

        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(downsamplePositionHandle)
        GLES20.glVertexAttribPointer(downsamplePositionHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        texCoordBuffer.position(0)
        GLES20.glEnableVertexAttribArray(downsampleTexCoordHandle)
        GLES20.glVertexAttribPointer(downsampleTexCoordHandle, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

        GLES20.glUniformMatrix4fv(downsampleMvpMatrixHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(downsampleTexMatrixHandle, 1, false, texMatrix, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(downsamplePositionHandle)
        GLES20.glDisableVertexAttribArray(downsampleTexCoordHandle)

        // Pass 2: Horizontal 5-tap separable Gaussian (blurTexA -> blurFboB)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, blurFboB)
        GLES20.glViewport(0, 0, fboW, fboH)

        GLES20.glUseProgram(blurPassProgramId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, blurTexA)

        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(blurPassPositionHandle)
        GLES20.glVertexAttribPointer(blurPassPositionHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        texCoordBuffer.position(0)
        GLES20.glEnableVertexAttribArray(blurPassTexCoordHandle)
        GLES20.glVertexAttribPointer(blurPassTexCoordHandle, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

        GLES20.glUniform2f(blurPassOffsetHandle, stepX, 0f)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(blurPassPositionHandle)
        GLES20.glDisableVertexAttribArray(blurPassTexCoordHandle)

        // Pass 3: Vertical 5-tap separable Gaussian + tone/dim/fade (blurTexB -> screen)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)

        GLES20.glUseProgram(blurCompositeProgramId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, blurTexB)

        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(blurCompositePositionHandle)
        GLES20.glVertexAttribPointer(blurCompositePositionHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        texCoordBuffer.position(0)
        GLES20.glEnableVertexAttribArray(blurCompositeTexCoordHandle)
        GLES20.glVertexAttribPointer(blurCompositeTexCoordHandle, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

        GLES20.glUniform2f(blurCompositeOffsetHandle, 0f, stepY)
        GLES20.glUniform1f(blurCompositeDimAlphaHandle, dimAlpha)
        GLES20.glUniform1f(blurCompositeFadeAlphaHandle, fadeAlpha)
        GLES20.glUniform1f(blurCompositeBrightnessHandle, brightness)
        GLES20.glUniform1f(blurCompositeContrastHandle, contrast)
        GLES20.glUniform1f(blurCompositeSaturationHandle, saturation)
        GLES20.glUniform1f(
            blurCompositeLiquidGlassHandle,
            if (blurStyle == VideoBlurStyle.LIQUID_GLASS) 1f else 0f
        )
        GLES20.glUniform1f(blurCompositeBlurStrengthHandle, normBlur)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(blurCompositePositionHandle)
        GLES20.glDisableVertexAttribArray(blurCompositeTexCoordHandle)
        return true
    }

    private fun computeBlurBufferSize(width: Int, height: Int): Pair<Int, Int> {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        val quarterW = (safeW / 4).coerceAtLeast(64)
        val quarterH = (safeH / 4).coerceAtLeast(64)
        val longest = maxOf(quarterW, quarterH)
        return if (longest > MAX_BLUR_BUFFER_EDGE_PX) {
            val scale = MAX_BLUR_BUFFER_EDGE_PX.toFloat() / longest.toFloat()
            val w = (quarterW * scale).toInt().coerceAtLeast(64)
            val h = (quarterH * scale).toInt().coerceAtLeast(64)
            w to h
        } else {
            quarterW to quarterH
        }
    }

    private fun ensureBlurFbos(width: Int, height: Int): Boolean {
        if (blurFboA != 0 && blurFboB != 0 && blurFboWidth == width && blurFboHeight == height) {
            return true
        }
        destroyBlurFbos()

        val fboIds = IntArray(2)
        val texIds = IntArray(2)
        GLES20.glGenFramebuffers(2, fboIds, 0)
        GLES20.glGenTextures(2, texIds, 0)

        for (i in 0..1) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texIds[i])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D,
                0,
                GLES20.GL_RGBA,
                width,
                height,
                0,
                GLES20.GL_RGBA,
                GLES20.GL_UNSIGNED_BYTE,
                null
            )
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboIds[i])
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER,
                GLES20.GL_COLOR_ATTACHMENT0,
                GLES20.GL_TEXTURE_2D,
                texIds[i],
                0
            )
            val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
            if (status != GLES20.GL_FRAMEBUFFER_COMPLETE) {
                Log.w(TAG, "Blur FBO[$i] incomplete (0x${status.toString(16)}), falling back to direct render")
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
                GLES20.glDeleteFramebuffers(2, fboIds, 0)
                GLES20.glDeleteTextures(2, texIds, 0)
                blurFboFailed = true
                return false
            }
        }

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        blurFboA = fboIds[0]
        blurTexA = texIds[0]
        blurFboB = fboIds[1]
        blurTexB = texIds[1]
        blurFboWidth = width
        blurFboHeight = height
        return true
    }

    private fun destroyBlurFbos() {
        val hasContext = EGL14.eglGetCurrentContext() != EGL14.EGL_NO_CONTEXT
        if (blurFboA != 0 || blurFboB != 0) {
            if (hasContext) {
                GLES20.glDeleteFramebuffers(2, intArrayOf(blurFboA, blurFboB), 0)
            }
            blurFboA = 0
            blurFboB = 0
        }
        if (blurTexA != 0 || blurTexB != 0) {
            if (hasContext) {
                GLES20.glDeleteTextures(2, intArrayOf(blurTexA, blurTexB), 0)
            }
            blurTexA = 0
            blurTexB = 0
        }
        blurFboWidth = 0
        blurFboHeight = 0
    }

    private fun drawStaticFrame() {
        if (eglSurface == EGL14.EGL_NO_SURFACE || bitmapProgramId == 0) return
        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return

        val primary = staticPrimaryBitmap?.takeUnless { it.isRecycled }
        val outgoing = staticOutgoingBitmap?.takeUnless { it.isRecycled }

        if (primary == null && outgoing == null) {
            drawFallbackClear(staticPrimaryIsDark)
            return
        }

        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
        if (staticPrimaryIsDark) {
            GLES20.glClearColor(0.047f, 0.051f, 0.071f, 1f)
        } else {
            GLES20.glClearColor(0.957f, 0.961f, 0.976f, 1f)
        }
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        if (outgoing != null && staticProgress < 0.999f) {
            val outTex = syncBitmapTexture(outgoing, isPrimary = false)
            if (outTex != 0) {
                drawBitmapLayer(outTex, uploadedOutgoingW, uploadedOutgoingH, alpha = 1f)
            }
            if (primary != null) {
                val priTex = syncBitmapTexture(primary, isPrimary = true)
                if (priTex != 0) {
                    drawBitmapLayer(priTex, uploadedPrimaryW, uploadedPrimaryH, alpha = staticProgress)
                }
            }
        } else if (primary != null) {
            val priTex = syncBitmapTexture(primary, isPrimary = true)
            if (priTex != 0) {
                drawBitmapLayer(priTex, uploadedPrimaryW, uploadedPrimaryH, alpha = 1f)
            }
        }

        GLES20.glDisable(GLES20.GL_BLEND)
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    private fun syncBitmapTexture(bitmap: Bitmap, isPrimary: Boolean): Int {
        if (bitmap.isRecycled) return 0
        val currentRef = if (isPrimary) uploadedPrimaryRef else uploadedOutgoingRef
        var texId = if (isPrimary) primaryBitmapTexId else outgoingBitmapTexId

        if (texId != 0 && currentRef === bitmap) {
            return texId
        }

        if (texId == 0) {
            val textures = IntArray(1)
            GLES20.glGenTextures(1, textures, 0)
            texId = textures[0]
            if (isPrimary) primaryBitmapTexId = texId else outgoingBitmapTexId = texId
        }

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)

        if (isPrimary) {
            uploadedPrimaryRef = bitmap
            uploadedPrimaryW = bitmap.width.coerceAtLeast(1)
            uploadedPrimaryH = bitmap.height.coerceAtLeast(1)
        } else {
            uploadedOutgoingRef = bitmap
            uploadedOutgoingW = bitmap.width.coerceAtLeast(1)
            uploadedOutgoingH = bitmap.height.coerceAtLeast(1)
        }
        return texId
    }

    private fun drawBitmapLayer(texId: Int, width: Int, height: Int, alpha: Float) {
        updateMvpMatrix(width, height, VideoScalingMode.FILL, applyCrop = false)

        GLES20.glUseProgram(bitmapProgramId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)

        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(bitmapPositionHandle)
        GLES20.glVertexAttribPointer(bitmapPositionHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        texCoordBuffer.position(0)
        GLES20.glEnableVertexAttribArray(bitmapTexCoordHandle)
        GLES20.glVertexAttribPointer(bitmapTexCoordHandle, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

        GLES20.glUniformMatrix4fv(bitmapMvpMatrixHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(bitmapAlphaHandle, alpha.coerceIn(0f, 1f))

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(bitmapPositionHandle)
        GLES20.glDisableVertexAttribArray(bitmapTexCoordHandle)
    }

    private fun updateMvpMatrix(
        contentWidth: Int,
        contentHeight: Int,
        mode: VideoScalingMode,
        applyCrop: Boolean
    ) {
        Matrix.setIdentityM(mvpMatrix, 0)
        val sW = surfaceWidth.toFloat().coerceAtLeast(1f)
        val sH = surfaceHeight.toFloat().coerceAtLeast(1f)
        val cW = contentWidth.toFloat().coerceAtLeast(1f)
        val cH = contentHeight.toFloat().coerceAtLeast(1f)

        val safeRot = if (applyCrop) VideoSlotConfig.normalizeRotationDegrees(rotationDegrees) else 0
        val effectiveW = if (safeRot == 90 || safeRot == 270) cH else cW
        val effectiveH = if (safeRot == 90 || safeRot == 270) cW else cH

        val k = when (mode) {
            VideoScalingMode.FILL -> maxOf(sW / effectiveW, sH / effectiveH)
            VideoScalingMode.FIT -> minOf(sW / effectiveW, sH / effectiveH)
        }

        if (applyCrop) {
            val (frameW, frameH) = WallpaperEngine.computeStaticFrameSize(cropPreset, sW, sH)
            val baseScale = when {
                cropPreset == StaticCropPreset.SCREEN_FIT ->
                    minOf(frameW / effectiveW, frameH / effectiveH)
                cropPreset == StaticCropPreset.RATIO_9_16 || cropPreset == StaticCropPreset.RATIO_16_9 ->
                    maxOf(frameW / effectiveW, frameH / effectiveH)
                else -> k
            }
            Matrix.translateM(mvpMatrix, 0, cropOffsetX, -cropOffsetY, 0f)
            Matrix.scaleM(mvpMatrix, 0, (baseScale * cropScale) / sW, (baseScale * cropScale) / sH, 1f)
            Matrix.scaleM(
                mvpMatrix,
                0,
                if (isMirrored) -1f else 1f,
                if (flipVertical) -1f else 1f,
                1f
            )
            if (safeRot != 0) {
                Matrix.rotateM(mvpMatrix, 0, -safeRot.toFloat(), 0f, 0f, 1f)
            }
        } else {
            Matrix.scaleM(mvpMatrix, 0, k / sW, k / sH, 1f)
        }
        Matrix.scaleM(mvpMatrix, 0, cW, cH, 1f)
    }

    private fun destroyInputTexture() {
        val hasContext = EGL14.eglGetCurrentContext() != EGL14.EGL_NO_CONTEXT
        videoInputSurface?.release()
        videoInputSurface = null
        surfaceTexture?.setOnFrameAvailableListener(null)
        surfaceTexture?.release()
        surfaceTexture = null
        if (videoTextureId != 0) {
            if (hasContext) GLES20.glDeleteTextures(1, intArrayOf(videoTextureId), 0)
            videoTextureId = 0
        }
    }

    private fun destroyStaticTextures() {
        val hasContext = EGL14.eglGetCurrentContext() != EGL14.EGL_NO_CONTEXT
        uploadedPrimaryRef = null
        uploadedOutgoingRef = null
        if (primaryBitmapTexId != 0) {
            if (hasContext) GLES20.glDeleteTextures(1, intArrayOf(primaryBitmapTexId), 0)
            primaryBitmapTexId = 0
        }
        if (outgoingBitmapTexId != 0) {
            if (hasContext) GLES20.glDeleteTextures(1, intArrayOf(outgoingBitmapTexId), 0)
            outgoingBitmapTexId = 0
        }
    }

    private fun destroyWindowSurface() {
        if (eglSurface != EGL14.EGL_NO_SURFACE) {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(
                    eglDisplay,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT
                )
                EGL14.eglDestroySurface(eglDisplay, eglSurface)
            }
            eglSurface = EGL14.EGL_NO_SURFACE
        }
    }

    companion object {
        private const val TAG = "VideoSurfaceGlRenderer"
        private const val MAX_BLUR_BUFFER_EDGE_PX = 360

        private val QUAD_VERTICES = floatArrayOf(
            -1f, -1f,
            1f, -1f,
            -1f, 1f,
            1f, 1f
        )

        private val QUAD_TEX_COORDS = floatArrayOf(
            0f, 0f,
            1f, 0f,
            0f, 1f,
            1f, 1f
        )

        private const val VIDEO_VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec4 aTexCoord;
            uniform mat4 uMvpMatrix;
            uniform mat4 uTexMatrix;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = uMvpMatrix * aPosition;
                vTexCoord = (uTexMatrix * aTexCoord).xy;
            }
        """

        private const val VIDEO_FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTexCoord;
            uniform samplerExternalOES uTexture;
            uniform float uDimAlpha;
            uniform float uFadeAlpha;
            uniform float uBrightness;
            uniform float uContrast;
            uniform float uSaturation;
            void main() {
                vec3 rgb = texture2D(uTexture, vTexCoord).rgb;
                rgb = (rgb - 0.5) * uContrast + 0.5 + uBrightness;
                float luma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
                rgb = clamp(mix(vec3(luma), rgb, uSaturation), 0.0, 1.0);
                vec3 dimmed = rgb * (1.0 - uDimAlpha);
                gl_FragColor = vec4(dimmed * uFadeAlpha, 1.0);
            }
        """

        private const val DOWNSAMPLE_FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTexCoord;
            uniform samplerExternalOES uTexture;
            void main() {
                gl_FragColor = vec4(texture2D(uTexture, vTexCoord).rgb, 1.0);
            }
        """

        private const val FULLSCREEN_VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec4 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aPosition;
                vTexCoord = aTexCoord.xy;
            }
        """

        private const val BLUR_PASS_FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vTexCoord;
            uniform sampler2D uTexture;
            uniform vec2 uBlurOffset;
            void main() {
                vec3 sum = texture2D(uTexture, vTexCoord).rgb * 0.22702703;
                vec2 o1 = uBlurOffset * 1.38461538;
                vec2 o2 = uBlurOffset * 3.23076923;
                sum += texture2D(uTexture, clamp(vTexCoord + o1, 0.0, 1.0)).rgb * 0.31621622;
                sum += texture2D(uTexture, clamp(vTexCoord - o1, 0.0, 1.0)).rgb * 0.31621622;
                sum += texture2D(uTexture, clamp(vTexCoord + o2, 0.0, 1.0)).rgb * 0.07027027;
                sum += texture2D(uTexture, clamp(vTexCoord - o2, 0.0, 1.0)).rgb * 0.07027027;
                gl_FragColor = vec4(sum, 1.0);
            }
        """

        private const val BLUR_COMPOSITE_FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vTexCoord;
            uniform sampler2D uTexture;
            uniform vec2 uBlurOffset;
            uniform float uDimAlpha;
            uniform float uFadeAlpha;
            uniform float uBrightness;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uLiquidGlass;
            uniform float uBlurStrength;
            void main() {
                vec3 rgb = texture2D(uTexture, vTexCoord).rgb * 0.22702703;
                vec2 o1 = uBlurOffset * 1.38461538;
                vec2 o2 = uBlurOffset * 3.23076923;
                rgb += texture2D(uTexture, clamp(vTexCoord + o1, 0.0, 1.0)).rgb * 0.31621622;
                rgb += texture2D(uTexture, clamp(vTexCoord - o1, 0.0, 1.0)).rgb * 0.31621622;
                rgb += texture2D(uTexture, clamp(vTexCoord + o2, 0.0, 1.0)).rgb * 0.07027027;
                rgb += texture2D(uTexture, clamp(vTexCoord - o2, 0.0, 1.0)).rgb * 0.07027027;
                rgb = (rgb - 0.5) * uContrast + 0.5 + uBrightness;
                float luma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
                float sat = uSaturation * (1.0 + 0.14 * uLiquidGlass * uBlurStrength);
                rgb = clamp(mix(vec3(luma), rgb, sat), 0.0, 1.0);
                if (uLiquidGlass > 0.5) {
                    vec3 frostTint = vec3(0.88, 0.93, 1.0);
                    float diag = clamp(1.0 - abs((vTexCoord.x + vTexCoord.y) - 0.92) * 1.9, 0.0, 1.0);
                    float topSheen = smoothstep(0.35, 1.0, vTexCoord.y) * 0.11;
                    float frostMix = (0.10 + 0.12 * uBlurStrength);
                    rgb = clamp(mix(rgb, frostTint, frostMix) + vec3(diag * 0.12 * uBlurStrength + topSheen * uBlurStrength), 0.0, 1.0);
                }
                vec3 dimmed = rgb * (1.0 - uDimAlpha);
                gl_FragColor = vec4(dimmed * uFadeAlpha, 1.0);
            }
        """

        private const val BITMAP_VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec4 aTexCoord;
            uniform mat4 uMvpMatrix;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = uMvpMatrix * aPosition;
                vTexCoord = vec2(aTexCoord.x, 1.0 - aTexCoord.y);
            }
        """

        private const val BITMAP_FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vTexCoord;
            uniform sampler2D uTexture;
            uniform float uAlpha;
            void main() {
                vec4 color = texture2D(uTexture, vTexCoord);
                gl_FragColor = vec4(color.rgb, color.a * uAlpha);
            }
        """
    }
}
