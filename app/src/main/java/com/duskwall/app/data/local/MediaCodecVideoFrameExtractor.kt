package com.duskwall.app.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.Matrix
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

internal data class ExtractedVideoStreamInfo(
    val durationMs: Long?,
    val width: Int?,
    val height: Int?,
    val frame: Bitmap?
)

/**
 * Fallback frame & metadata extractor using MediaExtractor + MediaCodec rendering onto an offscreen
 * EGL Pbuffer SurfaceTexture. Handles high-resolution portrait streams (e.g. 1440x2560 VP9/AV1/HEVC)
 * where StagefrightMetadataRetriever fails with "all codecs failed to extract frame".
 */
internal object MediaCodecVideoFrameExtractor {

    private const val TAG = "DuskWallThumb"
    private const val TIMEOUT_US = 10_000L
    private const val FRAME_WAIT_MS = 1_500L
    private const val MAX_DECODE_ITERATIONS = 800
    private const val MAX_BLANK_FRAMES_TO_SKIP = 8

    fun extract(
        context: Context,
        uri: Uri,
        maxEdgePx: Int,
        needFrame: Boolean = true
    ): ExtractedVideoStreamInfo? {
        val extractor = MediaExtractor()
        try {
            if (!setDataSourceSafely(extractor, context, uri)) return null
            val trackIndex = findVideoTrackIndex(extractor)
            if (trackIndex < 0) return null

            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val rawW = if (format.containsKey(MediaFormat.KEY_WIDTH)) {
                format.getInteger(MediaFormat.KEY_WIDTH)
            } else {
                0
            }
            val rawH = if (format.containsKey(MediaFormat.KEY_HEIGHT)) {
                format.getInteger(MediaFormat.KEY_HEIGHT)
            } else {
                0
            }
            val rotation = if (format.containsKey(MediaFormat.KEY_ROTATION)) {
                format.getInteger(MediaFormat.KEY_ROTATION)
            } else {
                0
            }
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(0L)
            } else {
                0L
            }

            val (displayW, displayH) = if (rotation == 90 || rotation == 270) {
                rawH to rawW
            } else {
                rawW to rawH
            }
            val safeW = displayW.takeIf { it > 0 }
            val safeH = displayH.takeIf { it > 0 }
            val durationMs = durationUs.takeIf { it > 0L }?.div(1_000L)

            if (!needFrame || safeW == null || safeH == null) {
                return ExtractedVideoStreamInfo(durationMs, safeW, safeH, frame = null)
            }

            val (targetW, targetH) = computeScaledEvenSize(safeW, safeH, maxEdgePx)
            val targetPtsUs = if (durationUs > 0L) minOf(durationUs / 5L, 1_500_000L) else 500_000L

            for (decoderName in candidateDecoderNames(mime)) {
                extractor.seekTo(targetPtsUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                val frame = runCatching {
                    decodeFrameAtPtsWithCodec(
                        extractor = extractor,
                        format = format,
                        mime = mime,
                        decoderName = decoderName,
                        targetPtsUs = targetPtsUs,
                        targetW = targetW,
                        targetH = targetH
                    )
                }.getOrNull()
                if (frame != null) {
                    return ExtractedVideoStreamInfo(durationMs, safeW, safeH, frame)
                }
            }

            return ExtractedVideoStreamInfo(durationMs, safeW, safeH, frame = null)
        } catch (_: Throwable) {
            return null
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun setDataSourceSafely(
        extractor: MediaExtractor,
        context: Context,
        uri: Uri
    ): Boolean {
        if (runCatching { extractor.setDataSource(context, uri, null); true }.getOrDefault(false)) {
            return true
        }
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.declaredLength >= 0L) {
                    extractor.setDataSource(afd.fileDescriptor, afd.startOffset, afd.declaredLength)
                } else {
                    extractor.setDataSource(afd.fileDescriptor)
                }
                true
            } ?: false
        }.getOrDefault(false)
    }

    private fun findVideoTrackIndex(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("video/")) return i
        }
        return -1
    }

    private fun candidateDecoderNames(mime: String): List<String?> {
        val matching = runCatching {
            MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.filter { info ->
                !info.isEncoder && info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
            }
        }.getOrDefault(emptyList())

        val software = matching.filter { isSoftwareCodec(it) }.map { it.name }
        val hardware = matching.filterNot { isSoftwareCodec(it) }.map { it.name }
        // Try software decoders first to avoid OEM hardware single-frame SurfaceTexture blackouts
        // on >1080p portrait VP9/HEVC/AV1 streams, then default/hardware decoders.
        return (software + listOf<String?>(null) + hardware).distinct()
    }

    private fun isSoftwareCodec(info: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return info.isSoftwareOnly
        }
        val lower = info.name.lowercase()
        return lower.startsWith("c2.android.") || lower.startsWith("omx.google.")
    }

    private fun computeScaledEvenSize(width: Int, height: Int, maxEdge: Int): Pair<Int, Int> {
        val longest = maxOf(width, height).coerceAtLeast(1)
        val scale = if (longest > maxEdge) maxEdge.toFloat() / longest.toFloat() else 1f
        val scaledW = ((width * scale).toInt() and 0x7FFFFFFE.toInt()).coerceAtLeast(2)
        val scaledH = ((height * scale).toInt() and 0x7FFFFFFE.toInt()).coerceAtLeast(2)
        return scaledW to scaledH
    }

    private fun decodeFrameAtPtsWithCodec(
        extractor: MediaExtractor,
        format: MediaFormat,
        mime: String,
        decoderName: String?,
        targetPtsUs: Long,
        targetW: Int,
        targetH: Int
    ): Bitmap? {
        val pbufferSurface = OffscreenOesFrameGrabber(targetW, targetH)
        var codec: MediaCodec? = null
        try {
            val outputSurface = pbufferSurface.init() ?: return null
            codec = if (decoderName != null) {
                MediaCodec.createByCodecName(decoderName)
            } else {
                MediaCodec.createDecoderByType(mime)
            }
            codec.configure(format, outputSurface, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var iterations = 0
            var renderedFrames = 0
            var lastNonNullFrame: Bitmap? = null

            while (!outputDone && iterations < MAX_DECODE_ITERATIONS) {
                iterations++
                if (!inputDone) {
                    val inputIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (inputIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputIndex)
                        if (inputBuffer != null) {
                            val sampleSize = extractor.readSampleData(inputBuffer, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(
                                    inputIndex, 0, sampleSize, extractor.sampleTime, 0
                                )
                                extractor.advance()
                            }
                        }
                    }
                }

                val outputIndex = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                when {
                    outputIndex >= 0 -> {
                        val hasFrame = bufferInfo.size > 0 &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                        val eos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        val reachedTarget = bufferInfo.presentationTimeUs >= targetPtsUs || eos
                        if (hasFrame && reachedTarget) {
                            pbufferSurface.prepareWait()
                            codec.releaseOutputBuffer(outputIndex, true)
                            val captured = pbufferSurface.awaitAndReadBitmap(FRAME_WAIT_MS)
                            if (captured != null) {
                                renderedFrames++
                                if (hasVisibleContent(captured)) {
                                    Log.d(
                                        TAG,
                                        "Captured frame#$renderedFrames at ${bufferInfo.presentationTimeUs}us via ${codec.name} (${captured.width}x${captured.height})"
                                    )
                                    if (lastNonNullFrame != null && lastNonNullFrame !== captured && !lastNonNullFrame.isRecycled) {
                                        lastNonNullFrame.recycle()
                                    }
                                    return captured
                                }
                                Log.d(TAG, "Skipping near-black frame#$renderedFrames at ${bufferInfo.presentationTimeUs}us via ${codec.name}")
                                if (lastNonNullFrame != null && !lastNonNullFrame.isRecycled) {
                                    lastNonNullFrame.recycle()
                                }
                                lastNonNullFrame = captured
                                if (renderedFrames >= MAX_BLANK_FRAMES_TO_SKIP) {
                                    outputDone = true
                                }
                            }
                        } else {
                            // Fast-skip pre-roll frames prior to targetPtsUs without GL readback.
                            codec.releaseOutputBuffer(outputIndex, false)
                        }
                        if (eos) outputDone = true
                    }
                    outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                    outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> Unit
                }
            }
            if (lastNonNullFrame != null && !lastNonNullFrame.isRecycled) {
                lastNonNullFrame.recycle()
            }
            Log.w(TAG, "Decoder ${decoderName ?: "default"} yielded no visible frame (rendered=$renderedFrames)")
            return null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            pbufferSurface.release()
        }
    }

    private fun hasVisibleContent(bitmap: Bitmap): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return false
        val cols = 6
        val rows = 6
        var brightSamples = 0
        for (ry in 1..rows) {
            val y = (h * ry / (rows + 1)).coerceIn(0, h - 1)
            for (cx in 1..cols) {
                val x = (w * cx / (cols + 1)).coerceIn(0, w - 1)
                val px = bitmap.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                if (r > 24 || g > 24 || b > 24) {
                    brightSamples++
                    if (brightSamples >= 2) return true
                }
            }
        }
        return false
    }

    private class OffscreenOesFrameGrabber(
        private val width: Int,
        private val height: Int
    ) {
        private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        private var programId: Int = 0
        private var textureId: Int = 0
        private var positionHandle: Int = -1
        private var texCoordHandle: Int = -1
        private var mvpHandle: Int = -1
        private var stMatrixHandle: Int = -1

        private var callbackThread: HandlerThread? = null
        private var surfaceTexture: SurfaceTexture? = null
        private var inputSurface: Surface? = null

        @Volatile
        private var frameLatch: CountDownLatch? = null
        private val frameReady = AtomicBoolean(false)

        private val stMatrix = FloatArray(16)
        private val mvpMatrix = FloatArray(16).apply {
            Matrix.setIdentityM(this, 0)
            // Invert Y when drawing into the Pbuffer so glReadPixels returns top-down bitmap rows.
            Matrix.scaleM(this, 0, 1f, -1f, 1f)
        }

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

        fun init(): Surface? {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) return null
            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return null

            val configAttrs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(eglDisplay, configAttrs, 0, configs, 0, 1, numConfigs, 0) ||
                numConfigs[0] <= 0
            ) {
                return null
            }
            val config = configs[0] ?: return null

            val contextAttrs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, contextAttrs, 0)
            if (eglContext == EGL14.EGL_NO_CONTEXT) return null

            val surfaceAttrs = intArrayOf(
                EGL14.EGL_WIDTH, width,
                EGL14.EGL_HEIGHT, height,
                EGL14.EGL_NONE
            )
            eglSurface = EGL14.eglCreatePbufferSurface(eglDisplay, config, surfaceAttrs, 0)
            if (eglSurface == EGL14.EGL_NO_SURFACE) return null

            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return null

            programId = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            if (programId == 0) return null

            positionHandle = GLES20.glGetAttribLocation(programId, "aPosition")
            texCoordHandle = GLES20.glGetAttribLocation(programId, "aTexCoord")
            mvpHandle = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
            stMatrixHandle = GLES20.glGetUniformLocation(programId, "uStMatrix")

            val textures = IntArray(1)
            GLES20.glGenTextures(1, textures, 0)
            textureId = textures[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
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

            val thread = HandlerThread("DuskWallThumbOes").apply { start() }
            callbackThread = thread
            val handler = Handler(thread.looper)

            val st = SurfaceTexture(textureId).apply {
                setDefaultBufferSize(width, height)
                setOnFrameAvailableListener({
                    frameReady.set(true)
                    frameLatch?.countDown()
                }, handler)
            }
            surfaceTexture = st
            inputSurface = Surface(st)
            return inputSurface
        }

        fun prepareWait() {
            frameReady.set(false)
            frameLatch = CountDownLatch(1)
        }

        fun awaitAndReadBitmap(timeoutMs: Long): Bitmap? {
            val latch = frameLatch ?: return null
            if (!frameReady.get()) {
                runCatching { latch.await(timeoutMs, TimeUnit.MILLISECONDS) }
            }
            if (!frameReady.get()) return null
            val st = surfaceTexture ?: return null
            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return null

            st.updateTexImage()
            st.getTransformMatrix(stMatrix)

            GLES20.glViewport(0, 0, width, height)
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

            GLES20.glUseProgram(programId)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)

            vertexBuffer.position(0)
            GLES20.glEnableVertexAttribArray(positionHandle)
            GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)

            texCoordBuffer.position(0)
            GLES20.glEnableVertexAttribArray(texCoordHandle)
            GLES20.glVertexAttribPointer(texCoordHandle, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

            GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvpMatrix, 0)
            GLES20.glUniformMatrix4fv(stMatrixHandle, 1, false, stMatrix, 0)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glDisableVertexAttribArray(positionHandle)
            GLES20.glDisableVertexAttribArray(texCoordHandle)
            GLES20.glFinish()

            val pixelBuf = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.LITTLE_ENDIAN)
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixelBuf)
            pixelBuf.rewind()

            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.copyPixelsFromBuffer(pixelBuf)
            return bitmap
        }

        fun release() {
            runCatching { inputSurface?.release() }
            inputSurface = null
            runCatching { surfaceTexture?.release() }
            surfaceTexture = null
            callbackThread?.quitSafely()
            callbackThread = null

            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                runCatching {
                    EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
                    if (textureId != 0) GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
                    if (programId != 0) GLES20.glDeleteProgram(programId)
                    EGL14.eglMakeCurrent(
                        eglDisplay,
                        EGL14.EGL_NO_SURFACE,
                        EGL14.EGL_NO_SURFACE,
                        EGL14.EGL_NO_CONTEXT
                    )
                    if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
                    if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
                    EGL14.eglTerminate(eglDisplay)
                }
            }
            textureId = 0
            programId = 0
            eglSurface = EGL14.EGL_NO_SURFACE
            eglContext = EGL14.EGL_NO_CONTEXT
            eglDisplay = EGL14.EGL_NO_DISPLAY
        }

        private fun createProgram(vertexSrc: String, fragmentSrc: String): Int {
            val vertexShader = loadShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
            val fragmentShader = loadShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
            if (vertexShader == 0 || fragmentShader == 0) return 0
            val program = GLES20.glCreateProgram()
            GLES20.glAttachShader(program, vertexShader)
            GLES20.glAttachShader(program, fragmentShader)
            GLES20.glLinkProgram(program)
            GLES20.glDeleteShader(vertexShader)
            GLES20.glDeleteShader(fragmentShader)
            val linkStatus = IntArray(1)
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
            if (linkStatus[0] == 0) {
                GLES20.glDeleteProgram(program)
                return 0
            }
            return program
        }

        private fun loadShader(type: Int, source: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val compiled = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
            if (compiled[0] == 0) {
                GLES20.glDeleteShader(shader)
                return 0
            }
            return shader
        }

        companion object {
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

            private const val VERTEX_SHADER = """
                attribute vec4 aPosition;
                attribute vec4 aTexCoord;
                uniform mat4 uMvpMatrix;
                uniform mat4 uStMatrix;
                varying vec2 vTexCoord;
                void main() {
                    gl_Position = uMvpMatrix * aPosition;
                    vTexCoord = (uStMatrix * aTexCoord).xy;
                }
            """

            private const val FRAGMENT_SHADER = """
                #extension GL_OES_EGL_image_external : require
                precision mediump float;
                uniform samplerExternalOES sTexture;
                varying vec2 vTexCoord;
                void main() {
                    gl_FragColor = texture2D(sTexture, vTexCoord);
                }
            """
        }
    }
}
