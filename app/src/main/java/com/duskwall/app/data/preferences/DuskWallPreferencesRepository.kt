package com.duskwall.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.duskwall.app.domain.model.DuskWallPreferences
import com.duskwall.app.domain.model.StaticCropPreset
import com.duskwall.app.domain.model.StaticImageEdit
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.VideoPlaybackSpeed
import com.duskwall.app.domain.model.VideoScalingMode
import com.duskwall.app.domain.model.VideoSlotConfig
import com.duskwall.app.domain.model.WallpaperSlotConfig
import com.duskwall.app.domain.model.WallpaperTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.duskWallDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "duskwall_preferences"
)

class DuskWallPreferencesRepository(
    context: Context,
    private val cryptoManager: KeystoreCryptoManager
) {
    private val dataStore = context.applicationContext.duskWallDataStore

    val preferencesFlow: Flow<DuskWallPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs -> mapPreferences(prefs) }

    suspend fun getSnapshot(): DuskWallPreferences = preferencesFlow.first()

    suspend fun setSingleWallpaper(
        mode: ThemeMode,
        imageUri: String,
        assetHash: String? = null,
        photographerName: String? = null,
        photographerUrl: String? = null
    ) {
        dataStore.edit { prefs ->
            when (mode) {
                ThemeMode.LIGHT -> {
                    prefs[KEY_LIGHT_IMAGE_URI] = imageUri
                    prefs -= KEY_LIGHT_FOLDER_URI
                    setOptionalString(prefs, KEY_LIGHT_ASSET_HASH, assetHash)
                    setOptionalString(prefs, KEY_LIGHT_PHOTOGRAPHER_NAME, photographerName)
                    setOptionalString(prefs, KEY_LIGHT_PHOTOGRAPHER_URL, photographerUrl)
                    clearStaticEdit(prefs, ThemeMode.LIGHT)
                }
                ThemeMode.DARK -> {
                    prefs[KEY_DARK_IMAGE_URI] = imageUri
                    prefs -= KEY_DARK_FOLDER_URI
                    setOptionalString(prefs, KEY_DARK_ASSET_HASH, assetHash)
                    setOptionalString(prefs, KEY_DARK_PHOTOGRAPHER_NAME, photographerName)
                    setOptionalString(prefs, KEY_DARK_PHOTOGRAPHER_URL, photographerUrl)
                    clearStaticEdit(prefs, ThemeMode.DARK)
                }
            }
            invalidateAppliedStateForMode(prefs, mode)
        }
    }

    suspend fun setFolderWallpaper(mode: ThemeMode, folderUri: String) {
        dataStore.edit { prefs ->
            when (mode) {
                ThemeMode.LIGHT -> {
                    prefs[KEY_LIGHT_FOLDER_URI] = folderUri
                    prefs -= KEY_LIGHT_IMAGE_URI
                    prefs -= KEY_LIGHT_ASSET_HASH
                    prefs -= KEY_LIGHT_PHOTOGRAPHER_NAME
                    prefs -= KEY_LIGHT_PHOTOGRAPHER_URL
                    clearStaticEdit(prefs, ThemeMode.LIGHT)
                }
                ThemeMode.DARK -> {
                    prefs[KEY_DARK_FOLDER_URI] = folderUri
                    prefs -= KEY_DARK_IMAGE_URI
                    prefs -= KEY_DARK_ASSET_HASH
                    prefs -= KEY_DARK_PHOTOGRAPHER_NAME
                    prefs -= KEY_DARK_PHOTOGRAPHER_URL
                    clearStaticEdit(prefs, ThemeMode.DARK)
                }
            }
            invalidateAppliedStateForMode(prefs, mode)
        }
    }

    suspend fun updateStagedFolderAsset(
        mode: ThemeMode,
        imageUri: String,
        assetHash: String,
        invalidateApplied: Boolean = true
    ) {
        dataStore.edit { prefs ->
            when (mode) {
                ThemeMode.LIGHT -> {
                    prefs[KEY_LIGHT_IMAGE_URI] = imageUri
                    prefs[KEY_LIGHT_ASSET_HASH] = assetHash
                }
                ThemeMode.DARK -> {
                    prefs[KEY_DARK_IMAGE_URI] = imageUri
                    prefs[KEY_DARK_ASSET_HASH] = assetHash
                }
            }
            if (invalidateApplied) {
                invalidateAppliedStateForMode(prefs, mode)
            }
        }
    }

    suspend fun updateAssetHash(mode: ThemeMode, assetHash: String) {
        dataStore.edit { prefs ->
            when (mode) {
                ThemeMode.LIGHT -> prefs[KEY_LIGHT_ASSET_HASH] = assetHash
                ThemeMode.DARK -> prefs[KEY_DARK_ASSET_HASH] = assetHash
            }
        }
    }

    suspend fun clearSlot(mode: ThemeMode) {
        dataStore.edit { prefs ->
            when (mode) {
                ThemeMode.LIGHT -> {
                    prefs -= KEY_LIGHT_IMAGE_URI
                    prefs -= KEY_LIGHT_FOLDER_URI
                    prefs -= KEY_LIGHT_ASSET_HASH
                    prefs -= KEY_LIGHT_PHOTOGRAPHER_NAME
                    prefs -= KEY_LIGHT_PHOTOGRAPHER_URL
                    clearStaticEdit(prefs, ThemeMode.LIGHT)
                }
                ThemeMode.DARK -> {
                    prefs -= KEY_DARK_IMAGE_URI
                    prefs -= KEY_DARK_FOLDER_URI
                    prefs -= KEY_DARK_ASSET_HASH
                    prefs -= KEY_DARK_PHOTOGRAPHER_NAME
                    prefs -= KEY_DARK_PHOTOGRAPHER_URL
                    clearStaticEdit(prefs, ThemeMode.DARK)
                }
            }
            invalidateAppliedStateForMode(prefs, mode)
        }
    }

    suspend fun setStaticImageEdit(
        mode: ThemeMode,
        edit: StaticImageEdit,
        newAssetHash: String? = null
    ) {
        val safe = edit.clamped()
        dataStore.edit { prefs ->
            when (mode) {
                ThemeMode.LIGHT -> {
                    prefs[KEY_LIGHT_CROP_PRESET] = safe.cropPreset.name
                    prefs[KEY_LIGHT_CROP_SCALE] = safe.cropScale
                    prefs[KEY_LIGHT_CROP_OFFSET_X] = safe.cropOffsetX
                    prefs[KEY_LIGHT_CROP_OFFSET_Y] = safe.cropOffsetY
                    prefs[KEY_LIGHT_ROTATION_DEGREES] = safe.normalizedRotation
                    prefs[KEY_LIGHT_FLIP_HORIZONTAL] = safe.flipHorizontal
                    prefs[KEY_LIGHT_FLIP_VERTICAL] = safe.flipVertical
                    prefs[KEY_LIGHT_BRIGHTNESS] = safe.brightness
                    prefs[KEY_LIGHT_CONTRAST] = safe.contrast
                    prefs[KEY_LIGHT_SATURATION] = safe.saturation
                    prefs[KEY_LIGHT_BLUR_RADIUS] = safe.blurRadius
                    if (!newAssetHash.isNullOrBlank()) {
                        prefs[KEY_LIGHT_ASSET_HASH] = newAssetHash
                    }
                }
                ThemeMode.DARK -> {
                    prefs[KEY_DARK_CROP_PRESET] = safe.cropPreset.name
                    prefs[KEY_DARK_CROP_SCALE] = safe.cropScale
                    prefs[KEY_DARK_CROP_OFFSET_X] = safe.cropOffsetX
                    prefs[KEY_DARK_CROP_OFFSET_Y] = safe.cropOffsetY
                    prefs[KEY_DARK_ROTATION_DEGREES] = safe.normalizedRotation
                    prefs[KEY_DARK_FLIP_HORIZONTAL] = safe.flipHorizontal
                    prefs[KEY_DARK_FLIP_VERTICAL] = safe.flipVertical
                    prefs[KEY_DARK_BRIGHTNESS] = safe.brightness
                    prefs[KEY_DARK_CONTRAST] = safe.contrast
                    prefs[KEY_DARK_SATURATION] = safe.saturation
                    prefs[KEY_DARK_BLUR_RADIUS] = safe.blurRadius
                    if (!newAssetHash.isNullOrBlank()) {
                        prefs[KEY_DARK_ASSET_HASH] = newAssetHash
                    }
                }
            }
            invalidateAppliedStateForMode(prefs, mode)
        }
    }

    private fun clearStaticEdit(prefs: MutablePreferences, mode: ThemeMode) {
        when (mode) {
            ThemeMode.LIGHT -> {
                prefs -= KEY_LIGHT_CROP_PRESET
                prefs -= KEY_LIGHT_CROP_SCALE
                prefs -= KEY_LIGHT_CROP_OFFSET_X
                prefs -= KEY_LIGHT_CROP_OFFSET_Y
                prefs -= KEY_LIGHT_ROTATION_DEGREES
                prefs -= KEY_LIGHT_FLIP_HORIZONTAL
                prefs -= KEY_LIGHT_FLIP_VERTICAL
                prefs -= KEY_LIGHT_BRIGHTNESS
                prefs -= KEY_LIGHT_CONTRAST
                prefs -= KEY_LIGHT_SATURATION
                prefs -= KEY_LIGHT_BLUR_RADIUS
            }
            ThemeMode.DARK -> {
                prefs -= KEY_DARK_CROP_PRESET
                prefs -= KEY_DARK_CROP_SCALE
                prefs -= KEY_DARK_CROP_OFFSET_X
                prefs -= KEY_DARK_CROP_OFFSET_Y
                prefs -= KEY_DARK_ROTATION_DEGREES
                prefs -= KEY_DARK_FLIP_HORIZONTAL
                prefs -= KEY_DARK_FLIP_VERTICAL
                prefs -= KEY_DARK_BRIGHTNESS
                prefs -= KEY_DARK_CONTRAST
                prefs -= KEY_DARK_SATURATION
                prefs -= KEY_DARK_BLUR_RADIUS
            }
        }
    }

    // --- Live Video Wallpaper Mutations ---

    suspend fun setSingleVideoWallpaper(
        mode: ThemeMode,
        videoUri: String,
        thumbnailUri: String?,
        durationMs: Long?,
        width: Int?,
        height: Int?
    ) {
        dataStore.edit { prefs ->
            when (mode) {
                ThemeMode.LIGHT -> {
                    prefs[KEY_LIVE_LIGHT_VIDEO_URI] = videoUri
                    prefs -= KEY_LIVE_LIGHT_FOLDER_URI
                    setOptionalString(prefs, KEY_LIVE_LIGHT_THUMB_URI, thumbnailUri)
                    setOptionalLong(prefs, KEY_LIVE_LIGHT_DURATION_MS, durationMs)
                    setOptionalInt(prefs, KEY_LIVE_LIGHT_WIDTH, width)
                    setOptionalInt(prefs, KEY_LIVE_LIGHT_HEIGHT, height)
                    clearVideoTrimAndCrop(prefs, ThemeMode.LIGHT)
                }
                ThemeMode.DARK -> {
                    prefs[KEY_LIVE_DARK_VIDEO_URI] = videoUri
                    prefs -= KEY_LIVE_DARK_FOLDER_URI
                    setOptionalString(prefs, KEY_LIVE_DARK_THUMB_URI, thumbnailUri)
                    setOptionalLong(prefs, KEY_LIVE_DARK_DURATION_MS, durationMs)
                    setOptionalInt(prefs, KEY_LIVE_DARK_WIDTH, width)
                    setOptionalInt(prefs, KEY_LIVE_DARK_HEIGHT, height)
                    clearVideoTrimAndCrop(prefs, ThemeMode.DARK)
                }
            }
        }
    }

    suspend fun setFolderVideoWallpaper(
        mode: ThemeMode,
        folderUri: String,
        pickedVideoUri: String?,
        thumbnailUri: String?,
        durationMs: Long?,
        width: Int?,
        height: Int?
    ) {
        dataStore.edit { prefs ->
            when (mode) {
                ThemeMode.LIGHT -> {
                    prefs[KEY_LIVE_LIGHT_FOLDER_URI] = folderUri
                    setOptionalString(prefs, KEY_LIVE_LIGHT_VIDEO_URI, pickedVideoUri)
                    setOptionalString(prefs, KEY_LIVE_LIGHT_THUMB_URI, thumbnailUri)
                    setOptionalLong(prefs, KEY_LIVE_LIGHT_DURATION_MS, durationMs)
                    setOptionalInt(prefs, KEY_LIVE_LIGHT_WIDTH, width)
                    setOptionalInt(prefs, KEY_LIVE_LIGHT_HEIGHT, height)
                    clearVideoTrimAndCrop(prefs, ThemeMode.LIGHT)
                }
                ThemeMode.DARK -> {
                    prefs[KEY_LIVE_DARK_FOLDER_URI] = folderUri
                    setOptionalString(prefs, KEY_LIVE_DARK_VIDEO_URI, pickedVideoUri)
                    setOptionalString(prefs, KEY_LIVE_DARK_THUMB_URI, thumbnailUri)
                    setOptionalLong(prefs, KEY_LIVE_DARK_DURATION_MS, durationMs)
                    setOptionalInt(prefs, KEY_LIVE_DARK_WIDTH, width)
                    setOptionalInt(prefs, KEY_LIVE_DARK_HEIGHT, height)
                    clearVideoTrimAndCrop(prefs, ThemeMode.DARK)
                }
            }
        }
    }

    suspend fun clearVideoSlot(mode: ThemeMode) {
        dataStore.edit { prefs ->
            when (mode) {
                ThemeMode.LIGHT -> {
                    prefs -= KEY_LIVE_LIGHT_VIDEO_URI
                    prefs -= KEY_LIVE_LIGHT_FOLDER_URI
                    prefs -= KEY_LIVE_LIGHT_THUMB_URI
                    prefs -= KEY_LIVE_LIGHT_DURATION_MS
                    prefs -= KEY_LIVE_LIGHT_WIDTH
                    prefs -= KEY_LIVE_LIGHT_HEIGHT
                    clearVideoTrimAndCrop(prefs, ThemeMode.LIGHT)
                }
                ThemeMode.DARK -> {
                    prefs -= KEY_LIVE_DARK_VIDEO_URI
                    prefs -= KEY_LIVE_DARK_FOLDER_URI
                    prefs -= KEY_LIVE_DARK_THUMB_URI
                    prefs -= KEY_LIVE_DARK_DURATION_MS
                    prefs -= KEY_LIVE_DARK_WIDTH
                    prefs -= KEY_LIVE_DARK_HEIGHT
                    clearVideoTrimAndCrop(prefs, ThemeMode.DARK)
                }
            }
        }
    }

    suspend fun updateVideoSlotMetadata(
        mode: ThemeMode,
        expectedVideoUri: String,
        thumbnailUri: String?,
        durationMs: Long?,
        width: Int?,
        height: Int?
    ) {
        dataStore.edit { prefs ->
            when (mode) {
                ThemeMode.LIGHT -> {
                    if (prefs[KEY_LIVE_LIGHT_VIDEO_URI] != expectedVideoUri) return@edit
                    if (!thumbnailUri.isNullOrBlank()) prefs[KEY_LIVE_LIGHT_THUMB_URI] = thumbnailUri
                    if (durationMs != null) prefs[KEY_LIVE_LIGHT_DURATION_MS] = durationMs
                    if (width != null) prefs[KEY_LIVE_LIGHT_WIDTH] = width
                    if (height != null) prefs[KEY_LIVE_LIGHT_HEIGHT] = height
                }
                ThemeMode.DARK -> {
                    if (prefs[KEY_LIVE_DARK_VIDEO_URI] != expectedVideoUri) return@edit
                    if (!thumbnailUri.isNullOrBlank()) prefs[KEY_LIVE_DARK_THUMB_URI] = thumbnailUri
                    if (durationMs != null) prefs[KEY_LIVE_DARK_DURATION_MS] = durationMs
                    if (width != null) prefs[KEY_LIVE_DARK_WIDTH] = width
                    if (height != null) prefs[KEY_LIVE_DARK_HEIGHT] = height
                }
            }
        }
    }

    suspend fun setVideoTrimAndCrop(
        mode: ThemeMode,
        trimStartMs: Long,
        trimEndMs: Long?,
        cropScale: Float,
        cropOffsetX: Float,
        cropOffsetY: Float,
        rotationDegrees: Int = 0,
        isMirrored: Boolean = false
    ) {
        val safeStart = trimStartMs.coerceAtLeast(0L)
        val safeEnd = trimEndMs?.takeIf { it > safeStart + VideoSlotConfig.MIN_TRIM_DURATION_MS }
        val safeScale = cropScale.coerceIn(1f, VideoSlotConfig.MAX_CROP_SCALE)
        val safeOffsetX = cropOffsetX.coerceIn(-VideoSlotConfig.MAX_CROP_OFFSET, VideoSlotConfig.MAX_CROP_OFFSET)
        val safeOffsetY = cropOffsetY.coerceIn(-VideoSlotConfig.MAX_CROP_OFFSET, VideoSlotConfig.MAX_CROP_OFFSET)
        val safeRotation = VideoSlotConfig.normalizeRotationDegrees(rotationDegrees)

        dataStore.edit { prefs ->
            when (mode) {
                ThemeMode.LIGHT -> {
                    prefs[KEY_LIVE_LIGHT_TRIM_START_MS] = safeStart
                    setOptionalLong(prefs, KEY_LIVE_LIGHT_TRIM_END_MS, safeEnd)
                    prefs[KEY_LIVE_LIGHT_CROP_SCALE] = safeScale
                    prefs[KEY_LIVE_LIGHT_CROP_OFFSET_X] = safeOffsetX
                    prefs[KEY_LIVE_LIGHT_CROP_OFFSET_Y] = safeOffsetY
                    prefs[KEY_LIVE_LIGHT_ROTATION_DEGREES] = safeRotation
                    prefs[KEY_LIVE_LIGHT_IS_MIRRORED] = isMirrored
                }
                ThemeMode.DARK -> {
                    prefs[KEY_LIVE_DARK_TRIM_START_MS] = safeStart
                    setOptionalLong(prefs, KEY_LIVE_DARK_TRIM_END_MS, safeEnd)
                    prefs[KEY_LIVE_DARK_CROP_SCALE] = safeScale
                    prefs[KEY_LIVE_DARK_CROP_OFFSET_X] = safeOffsetX
                    prefs[KEY_LIVE_DARK_CROP_OFFSET_Y] = safeOffsetY
                    prefs[KEY_LIVE_DARK_ROTATION_DEGREES] = safeRotation
                    prefs[KEY_LIVE_DARK_IS_MIRRORED] = isMirrored
                }
            }
        }
    }

    private fun clearVideoTrimAndCrop(prefs: MutablePreferences, mode: ThemeMode) {
        when (mode) {
            ThemeMode.LIGHT -> {
                prefs -= KEY_LIVE_LIGHT_TRIM_START_MS
                prefs -= KEY_LIVE_LIGHT_TRIM_END_MS
                prefs -= KEY_LIVE_LIGHT_CROP_SCALE
                prefs -= KEY_LIVE_LIGHT_CROP_OFFSET_X
                prefs -= KEY_LIVE_LIGHT_CROP_OFFSET_Y
                prefs -= KEY_LIVE_LIGHT_ROTATION_DEGREES
                prefs -= KEY_LIVE_LIGHT_IS_MIRRORED
            }
            ThemeMode.DARK -> {
                prefs -= KEY_LIVE_DARK_TRIM_START_MS
                prefs -= KEY_LIVE_DARK_TRIM_END_MS
                prefs -= KEY_LIVE_DARK_CROP_SCALE
                prefs -= KEY_LIVE_DARK_CROP_OFFSET_X
                prefs -= KEY_LIVE_DARK_CROP_OFFSET_Y
                prefs -= KEY_LIVE_DARK_ROTATION_DEGREES
                prefs -= KEY_LIVE_DARK_IS_MIRRORED
            }
        }
    }

    suspend fun setVideoScalingMode(scalingMode: VideoScalingMode) {
        dataStore.edit { prefs ->
            prefs[KEY_VIDEO_SCALING_MODE] = scalingMode.name
        }
    }

    suspend fun setVideoPlaybackSpeed(speed: VideoPlaybackSpeed) {
        dataStore.edit { prefs ->
            prefs[KEY_VIDEO_PLAYBACK_SPEED] = speed.multiplier
        }
    }

    suspend fun setVideoDarkDimmingPercent(percent: Float) {
        dataStore.edit { prefs ->
            prefs[KEY_VIDEO_DARK_DIMMING_PERCENT] = percent.coerceIn(0f, MAX_DARK_DIMMING)
        }
    }

    suspend fun setVideoSmoothLoopCrossfade(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_VIDEO_SMOOTH_LOOP_CROSSFADE] = enabled
        }
    }

    suspend fun setVideoPauseInBatterySaver(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_VIDEO_PAUSE_IN_BATTERY_SAVER] = enabled
        }
    }

    suspend fun setVideoDoubleTapPause(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_VIDEO_DOUBLE_TAP_PAUSE] = enabled
        }
    }

    suspend fun setLiveWallpaperTarget(target: WallpaperTarget) {
        dataStore.edit { prefs ->
            prefs[KEY_LIVE_WALLPAPER_TARGET] = target.name
        }
    }

    suspend fun setLastConfirmedLiveTarget(target: WallpaperTarget?) {
        dataStore.edit { prefs ->
            if (target == null) {
                prefs -= KEY_LAST_CONFIRMED_LIVE_TARGET
            } else {
                prefs[KEY_LAST_CONFIRMED_LIVE_TARGET] = target.name
            }
        }
    }

    suspend fun setLiveAudioEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_LIVE_AUDIO_ENABLED] = enabled
        }
    }

    suspend fun setLiveAudioVolume(volume: Float) {
        dataStore.edit { prefs ->
            prefs[KEY_LIVE_AUDIO_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setLiveAudioMuteWhenMediaPlaying(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_LIVE_AUDIO_MUTE_WHEN_MEDIA_PLAYING] = enabled
        }
    }

    suspend fun setLiveAudioMuteOnBluetooth(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_LIVE_AUDIO_MUTE_ON_BLUETOOTH] = enabled
        }
    }

    suspend fun setLiveAudioMuteOnWiredHeadset(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_LIVE_AUDIO_MUTE_ON_WIRED_HEADSET] = enabled
        }
    }

    suspend fun setLiveAudioMuteOnPhoneSpeaker(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_LIVE_AUDIO_MUTE_ON_PHONE_SPEAKER] = enabled
        }
    }

    suspend fun setLiveAudioMuteInSilentOrVibrate(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_LIVE_AUDIO_MUTE_IN_SILENT_VIBRATE] = enabled
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setLockScreenCarouselReviewed(reviewed: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_LOCK_CAROUSEL_REVIEWED] = reviewed
        }
    }

    suspend fun setDarkDimmingPercent(percent: Float, newDarkAssetHash: String? = null) {
        val clamped = percent.coerceIn(0f, MAX_DARK_DIMMING)
        dataStore.edit { prefs ->
            prefs[KEY_DARK_DIMMING_PERCENT] = clamped
            if (!newDarkAssetHash.isNullOrBlank()) {
                prefs[KEY_DARK_ASSET_HASH] = newDarkAssetHash
            }
            invalidateAppliedStateForMode(prefs, ThemeMode.DARK)
        }
    }

    suspend fun setWallpaperTarget(target: WallpaperTarget) {
        dataStore.edit { prefs ->
            prefs[KEY_WALLPAPER_TARGET] = target.name
            invalidateAppliedStateForTarget(prefs, target)
        }
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_SYNC_ENABLED] = enabled
        }
    }

    suspend fun recordAppliedState(
        target: WallpaperTarget,
        mode: ThemeMode,
        assetHash: String
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_APPLIED_MODE] = mode.name
            prefs[KEY_LAST_APPLIED_ASSET_HASH] = assetHash
            when (target) {
                WallpaperTarget.HOME_ONLY -> {
                    prefs[KEY_LAST_APPLIED_HOME_MODE] = mode.name
                    prefs[KEY_LAST_APPLIED_HOME_HASH] = assetHash
                }
                WallpaperTarget.LOCK_ONLY -> {
                    prefs[KEY_LAST_APPLIED_LOCK_MODE] = mode.name
                    prefs[KEY_LAST_APPLIED_LOCK_HASH] = assetHash
                }
                WallpaperTarget.BOTH -> {
                    prefs[KEY_LAST_APPLIED_HOME_MODE] = mode.name
                    prefs[KEY_LAST_APPLIED_HOME_HASH] = assetHash
                    prefs[KEY_LAST_APPLIED_LOCK_MODE] = mode.name
                    prefs[KEY_LAST_APPLIED_LOCK_HASH] = assetHash
                }
            }
        }
    }

    suspend fun saveCustomUnsplashKey(accessKey: String) {
        val trimmed = accessKey.trim()
        dataStore.edit { prefs ->
            if (trimmed.isEmpty()) {
                prefs -= KEY_ENCRYPTED_UNSPLASH_KEY
                prefs -= KEY_UNSPLASH_KEY_IV
            } else {
                val encrypted = cryptoManager.encrypt(trimmed)
                if (encrypted != null) {
                    prefs[KEY_ENCRYPTED_UNSPLASH_KEY] = encrypted.ciphertextBase64
                    prefs[KEY_UNSPLASH_KEY_IV] = encrypted.ivBase64
                }
            }
        }
    }

    suspend fun getCustomUnsplashKey(): String? {
        val prefs = dataStore.data.first()
        return cryptoManager.decrypt(
            ciphertextBase64 = prefs[KEY_ENCRYPTED_UNSPLASH_KEY],
            ivBase64 = prefs[KEY_UNSPLASH_KEY_IV]
        )
    }

    private fun invalidateAppliedStateForMode(prefs: MutablePreferences, mode: ThemeMode) {
        if (prefs[KEY_LAST_APPLIED_MODE] == mode.name) {
            prefs -= KEY_LAST_APPLIED_MODE
            prefs -= KEY_LAST_APPLIED_ASSET_HASH
        }
        val activeTarget = prefs[KEY_WALLPAPER_TARGET]
            ?.let { runCatching { WallpaperTarget.valueOf(it) }.getOrNull() }
            ?: WallpaperTarget.BOTH
        if ((activeTarget == WallpaperTarget.HOME_ONLY || activeTarget == WallpaperTarget.BOTH) &&
            prefs[KEY_LAST_APPLIED_HOME_MODE] == mode.name
        ) {
            prefs -= KEY_LAST_APPLIED_HOME_MODE
            prefs -= KEY_LAST_APPLIED_HOME_HASH
        }
        if ((activeTarget == WallpaperTarget.LOCK_ONLY || activeTarget == WallpaperTarget.BOTH) &&
            prefs[KEY_LAST_APPLIED_LOCK_MODE] == mode.name
        ) {
            prefs -= KEY_LAST_APPLIED_LOCK_MODE
            prefs -= KEY_LAST_APPLIED_LOCK_HASH
        }
    }

    private fun invalidateAppliedStateForTarget(
        prefs: MutablePreferences,
        target: WallpaperTarget
    ) {
        prefs -= KEY_LAST_APPLIED_MODE
        prefs -= KEY_LAST_APPLIED_ASSET_HASH
        when (target) {
            WallpaperTarget.HOME_ONLY -> {
                prefs -= KEY_LAST_APPLIED_HOME_MODE
                prefs -= KEY_LAST_APPLIED_HOME_HASH
            }
            WallpaperTarget.LOCK_ONLY -> {
                prefs -= KEY_LAST_APPLIED_LOCK_MODE
                prefs -= KEY_LAST_APPLIED_LOCK_HASH
            }
            WallpaperTarget.BOTH -> invalidateAllAppliedState(prefs)
        }
    }

    private fun invalidateAllAppliedState(prefs: MutablePreferences) {
        prefs -= KEY_LAST_APPLIED_MODE
        prefs -= KEY_LAST_APPLIED_ASSET_HASH
        prefs -= KEY_LAST_APPLIED_HOME_MODE
        prefs -= KEY_LAST_APPLIED_HOME_HASH
        prefs -= KEY_LAST_APPLIED_LOCK_MODE
        prefs -= KEY_LAST_APPLIED_LOCK_HASH
    }

    private fun setOptionalString(
        prefs: MutablePreferences,
        key: Preferences.Key<String>,
        value: String?
    ) {
        if (value.isNullOrBlank()) prefs -= key else prefs[key] = value
    }

    private fun setOptionalLong(
        prefs: MutablePreferences,
        key: Preferences.Key<Long>,
        value: Long?
    ) {
        if (value == null) prefs -= key else prefs[key] = value
    }

    private fun setOptionalInt(
        prefs: MutablePreferences,
        key: Preferences.Key<Int>,
        value: Int?
    ) {
        if (value == null) prefs -= key else prefs[key] = value
    }

    private fun readStaticEdit(prefs: Preferences, mode: ThemeMode): StaticImageEdit {
        return when (mode) {
            ThemeMode.LIGHT -> StaticImageEdit(
                cropPreset = prefs[KEY_LIGHT_CROP_PRESET]
                    ?.let { runCatching { StaticCropPreset.valueOf(it) }.getOrNull() }
                    ?: StaticCropPreset.FILL_CROP,
                cropScale = prefs[KEY_LIGHT_CROP_SCALE] ?: 1f,
                cropOffsetX = prefs[KEY_LIGHT_CROP_OFFSET_X] ?: 0f,
                cropOffsetY = prefs[KEY_LIGHT_CROP_OFFSET_Y] ?: 0f,
                rotationDegrees = prefs[KEY_LIGHT_ROTATION_DEGREES] ?: 0,
                flipHorizontal = prefs[KEY_LIGHT_FLIP_HORIZONTAL] ?: false,
                flipVertical = prefs[KEY_LIGHT_FLIP_VERTICAL] ?: false,
                brightness = prefs[KEY_LIGHT_BRIGHTNESS] ?: 0f,
                contrast = prefs[KEY_LIGHT_CONTRAST] ?: 1f,
                saturation = prefs[KEY_LIGHT_SATURATION] ?: 1f,
                blurRadius = prefs[KEY_LIGHT_BLUR_RADIUS] ?: 0f
            ).clamped()
            ThemeMode.DARK -> StaticImageEdit(
                cropPreset = prefs[KEY_DARK_CROP_PRESET]
                    ?.let { runCatching { StaticCropPreset.valueOf(it) }.getOrNull() }
                    ?: StaticCropPreset.FILL_CROP,
                cropScale = prefs[KEY_DARK_CROP_SCALE] ?: 1f,
                cropOffsetX = prefs[KEY_DARK_CROP_OFFSET_X] ?: 0f,
                cropOffsetY = prefs[KEY_DARK_CROP_OFFSET_Y] ?: 0f,
                rotationDegrees = prefs[KEY_DARK_ROTATION_DEGREES] ?: 0,
                flipHorizontal = prefs[KEY_DARK_FLIP_HORIZONTAL] ?: false,
                flipVertical = prefs[KEY_DARK_FLIP_VERTICAL] ?: false,
                brightness = prefs[KEY_DARK_BRIGHTNESS] ?: 0f,
                contrast = prefs[KEY_DARK_CONTRAST] ?: 1f,
                saturation = prefs[KEY_DARK_SATURATION] ?: 1f,
                blurRadius = prefs[KEY_DARK_BLUR_RADIUS] ?: 0f
            ).clamped()
        }
    }

    private fun mapPreferences(prefs: Preferences): DuskWallPreferences {
        val lightSlot = WallpaperSlotConfig(
            imageUri = prefs[KEY_LIGHT_IMAGE_URI],
            folderUri = prefs[KEY_LIGHT_FOLDER_URI],
            photographerName = prefs[KEY_LIGHT_PHOTOGRAPHER_NAME],
            photographerUrl = prefs[KEY_LIGHT_PHOTOGRAPHER_URL],
            edit = readStaticEdit(prefs, ThemeMode.LIGHT)
        )
        val darkSlot = WallpaperSlotConfig(
            imageUri = prefs[KEY_DARK_IMAGE_URI],
            folderUri = prefs[KEY_DARK_FOLDER_URI],
            photographerName = prefs[KEY_DARK_PHOTOGRAPHER_NAME],
            photographerUrl = prefs[KEY_DARK_PHOTOGRAPHER_URL],
            edit = readStaticEdit(prefs, ThemeMode.DARK)
        )
        val liveLightSlot = VideoSlotConfig(
            videoUri = prefs[KEY_LIVE_LIGHT_VIDEO_URI],
            folderUri = prefs[KEY_LIVE_LIGHT_FOLDER_URI],
            thumbnailUri = prefs[KEY_LIVE_LIGHT_THUMB_URI],
            durationMs = prefs[KEY_LIVE_LIGHT_DURATION_MS],
            width = prefs[KEY_LIVE_LIGHT_WIDTH],
            height = prefs[KEY_LIVE_LIGHT_HEIGHT],
            trimStartMs = (prefs[KEY_LIVE_LIGHT_TRIM_START_MS] ?: 0L).coerceAtLeast(0L),
            trimEndMs = prefs[KEY_LIVE_LIGHT_TRIM_END_MS],
            cropScale = (prefs[KEY_LIVE_LIGHT_CROP_SCALE] ?: 1f).coerceIn(1f, VideoSlotConfig.MAX_CROP_SCALE),
            cropOffsetX = (prefs[KEY_LIVE_LIGHT_CROP_OFFSET_X] ?: 0f)
                .coerceIn(-VideoSlotConfig.MAX_CROP_OFFSET, VideoSlotConfig.MAX_CROP_OFFSET),
            cropOffsetY = (prefs[KEY_LIVE_LIGHT_CROP_OFFSET_Y] ?: 0f)
                .coerceIn(-VideoSlotConfig.MAX_CROP_OFFSET, VideoSlotConfig.MAX_CROP_OFFSET),
            rotationDegrees = VideoSlotConfig.normalizeRotationDegrees(
                prefs[KEY_LIVE_LIGHT_ROTATION_DEGREES] ?: 0
            ),
            isMirrored = prefs[KEY_LIVE_LIGHT_IS_MIRRORED] ?: false
        )
        val liveDarkSlot = VideoSlotConfig(
            videoUri = prefs[KEY_LIVE_DARK_VIDEO_URI],
            folderUri = prefs[KEY_LIVE_DARK_FOLDER_URI],
            thumbnailUri = prefs[KEY_LIVE_DARK_THUMB_URI],
            durationMs = prefs[KEY_LIVE_DARK_DURATION_MS],
            width = prefs[KEY_LIVE_DARK_WIDTH],
            height = prefs[KEY_LIVE_DARK_HEIGHT],
            trimStartMs = (prefs[KEY_LIVE_DARK_TRIM_START_MS] ?: 0L).coerceAtLeast(0L),
            trimEndMs = prefs[KEY_LIVE_DARK_TRIM_END_MS],
            cropScale = (prefs[KEY_LIVE_DARK_CROP_SCALE] ?: 1f).coerceIn(1f, VideoSlotConfig.MAX_CROP_SCALE),
            cropOffsetX = (prefs[KEY_LIVE_DARK_CROP_OFFSET_X] ?: 0f)
                .coerceIn(-VideoSlotConfig.MAX_CROP_OFFSET, VideoSlotConfig.MAX_CROP_OFFSET),
            cropOffsetY = (prefs[KEY_LIVE_DARK_CROP_OFFSET_Y] ?: 0f)
                .coerceIn(-VideoSlotConfig.MAX_CROP_OFFSET, VideoSlotConfig.MAX_CROP_OFFSET),
            rotationDegrees = VideoSlotConfig.normalizeRotationDegrees(
                prefs[KEY_LIVE_DARK_ROTATION_DEGREES] ?: 0
            ),
            isMirrored = prefs[KEY_LIVE_DARK_IS_MIRRORED] ?: false
        )
        val target = prefs[KEY_WALLPAPER_TARGET]
            ?.let { runCatching { WallpaperTarget.valueOf(it) }.getOrNull() }
            ?: WallpaperTarget.BOTH
        val liveTarget = prefs[KEY_LIVE_WALLPAPER_TARGET]
            ?.let { runCatching { WallpaperTarget.valueOf(it) }.getOrNull() }
            ?: WallpaperTarget.BOTH
        val lastConfirmedLiveTarget = prefs[KEY_LAST_CONFIRMED_LIVE_TARGET]
            ?.let { runCatching { WallpaperTarget.valueOf(it) }.getOrNull() }
        val lastMode = prefs[KEY_LAST_APPLIED_MODE]
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
        val lastHomeMode = prefs[KEY_LAST_APPLIED_HOME_MODE]
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
        val lastLockMode = prefs[KEY_LAST_APPLIED_LOCK_MODE]
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
        val scalingMode = prefs[KEY_VIDEO_SCALING_MODE]
            ?.let { runCatching { VideoScalingMode.valueOf(it) }.getOrNull() }
            ?: VideoScalingMode.FILL
        val speed = prefs[KEY_VIDEO_PLAYBACK_SPEED]
            ?.let { VideoPlaybackSpeed.fromMultiplier(it) }
            ?: VideoPlaybackSpeed.SPEED_1_0
        val hasCustomKey = !prefs[KEY_ENCRYPTED_UNSPLASH_KEY].isNullOrBlank() &&
            !prefs[KEY_UNSPLASH_KEY_IV].isNullOrBlank()

        return DuskWallPreferences(
            lightSlot = lightSlot,
            darkSlot = darkSlot,
            lightAssetHash = prefs[KEY_LIGHT_ASSET_HASH],
            darkAssetHash = prefs[KEY_DARK_ASSET_HASH],
            darkDimmingPercent = (prefs[KEY_DARK_DIMMING_PERCENT] ?: 0.15f).coerceIn(0f, MAX_DARK_DIMMING),
            target = target,
            autoSyncEnabled = prefs[KEY_AUTO_SYNC_ENABLED] ?: true,
            lastAppliedMode = lastMode,
            lastAppliedAssetHash = prefs[KEY_LAST_APPLIED_ASSET_HASH],
            lastAppliedHomeMode = lastHomeMode,
            lastAppliedHomeHash = prefs[KEY_LAST_APPLIED_HOME_HASH],
            lastAppliedLockMode = lastLockMode,
            lastAppliedLockHash = prefs[KEY_LAST_APPLIED_LOCK_HASH],
            hasCustomUnsplashKey = hasCustomKey,
            liveLightSlot = liveLightSlot,
            liveDarkSlot = liveDarkSlot,
            liveWallpaperTarget = liveTarget,
            lastConfirmedLiveTarget = lastConfirmedLiveTarget,
            videoScalingMode = scalingMode,
            videoPlaybackSpeed = speed,
            videoDarkDimmingPercent = (prefs[KEY_VIDEO_DARK_DIMMING_PERCENT] ?: 0.15f).coerceIn(0f, MAX_DARK_DIMMING),
            videoSmoothLoopCrossfade = prefs[KEY_VIDEO_SMOOTH_LOOP_CROSSFADE] ?: true,
            videoPauseInBatterySaver = prefs[KEY_VIDEO_PAUSE_IN_BATTERY_SAVER] ?: true,
            videoDoubleTapPause = prefs[KEY_VIDEO_DOUBLE_TAP_PAUSE] ?: true,
            isLiveAudioEnabled = prefs[KEY_LIVE_AUDIO_ENABLED] ?: false,
            liveAudioVolume = (prefs[KEY_LIVE_AUDIO_VOLUME] ?: 0.70f).coerceIn(0f, 1f),
            liveAudioMuteWhenMediaPlaying = prefs[KEY_LIVE_AUDIO_MUTE_WHEN_MEDIA_PLAYING] ?: true,
            liveAudioMuteOnBluetooth = prefs[KEY_LIVE_AUDIO_MUTE_ON_BLUETOOTH] ?: true,
            liveAudioMuteOnWiredHeadset = prefs[KEY_LIVE_AUDIO_MUTE_ON_WIRED_HEADSET] ?: true,
            liveAudioMuteOnPhoneSpeaker = prefs[KEY_LIVE_AUDIO_MUTE_ON_PHONE_SPEAKER] ?: false,
            liveAudioMuteInSilentOrVibrate = prefs[KEY_LIVE_AUDIO_MUTE_IN_SILENT_VIBRATE] ?: true,
            onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
            lockScreenCarouselReviewed = prefs[KEY_LOCK_CAROUSEL_REVIEWED] ?: false
        )
    }

    companion object {
        const val MAX_DARK_DIMMING = 0.60f

        private val KEY_LIGHT_IMAGE_URI = stringPreferencesKey("light_image_uri")
        private val KEY_LIGHT_FOLDER_URI = stringPreferencesKey("light_folder_uri")
        private val KEY_LIGHT_ASSET_HASH = stringPreferencesKey("light_asset_hash")
        private val KEY_LIGHT_PHOTOGRAPHER_NAME = stringPreferencesKey("light_photographer_name")
        private val KEY_LIGHT_PHOTOGRAPHER_URL = stringPreferencesKey("light_photographer_url")
        private val KEY_LIGHT_CROP_PRESET = stringPreferencesKey("light_crop_preset")
        private val KEY_LIGHT_CROP_SCALE = floatPreferencesKey("light_crop_scale")
        private val KEY_LIGHT_CROP_OFFSET_X = floatPreferencesKey("light_crop_offset_x")
        private val KEY_LIGHT_CROP_OFFSET_Y = floatPreferencesKey("light_crop_offset_y")
        private val KEY_LIGHT_ROTATION_DEGREES = intPreferencesKey("light_rotation_degrees")
        private val KEY_LIGHT_FLIP_HORIZONTAL = booleanPreferencesKey("light_flip_horizontal")
        private val KEY_LIGHT_FLIP_VERTICAL = booleanPreferencesKey("light_flip_vertical")
        private val KEY_LIGHT_BRIGHTNESS = floatPreferencesKey("light_brightness")
        private val KEY_LIGHT_CONTRAST = floatPreferencesKey("light_contrast")
        private val KEY_LIGHT_SATURATION = floatPreferencesKey("light_saturation")
        private val KEY_LIGHT_BLUR_RADIUS = floatPreferencesKey("light_blur_radius")

        private val KEY_DARK_IMAGE_URI = stringPreferencesKey("dark_image_uri")
        private val KEY_DARK_FOLDER_URI = stringPreferencesKey("dark_folder_uri")
        private val KEY_DARK_ASSET_HASH = stringPreferencesKey("dark_asset_hash")
        private val KEY_DARK_PHOTOGRAPHER_NAME = stringPreferencesKey("dark_photographer_name")
        private val KEY_DARK_PHOTOGRAPHER_URL = stringPreferencesKey("dark_photographer_url")
        private val KEY_DARK_CROP_PRESET = stringPreferencesKey("dark_crop_preset")
        private val KEY_DARK_CROP_SCALE = floatPreferencesKey("dark_crop_scale")
        private val KEY_DARK_CROP_OFFSET_X = floatPreferencesKey("dark_crop_offset_x")
        private val KEY_DARK_CROP_OFFSET_Y = floatPreferencesKey("dark_crop_offset_y")
        private val KEY_DARK_ROTATION_DEGREES = intPreferencesKey("dark_rotation_degrees")
        private val KEY_DARK_FLIP_HORIZONTAL = booleanPreferencesKey("dark_flip_horizontal")
        private val KEY_DARK_FLIP_VERTICAL = booleanPreferencesKey("dark_flip_vertical")
        private val KEY_DARK_BRIGHTNESS = floatPreferencesKey("dark_brightness")
        private val KEY_DARK_CONTRAST = floatPreferencesKey("dark_contrast")
        private val KEY_DARK_SATURATION = floatPreferencesKey("dark_saturation")
        private val KEY_DARK_BLUR_RADIUS = floatPreferencesKey("dark_blur_radius")

        private val KEY_DARK_DIMMING_PERCENT = floatPreferencesKey("dark_dimming_percent")
        private val KEY_WALLPAPER_TARGET = stringPreferencesKey("wallpaper_target")
        private val KEY_AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")

        private val KEY_LAST_APPLIED_MODE = stringPreferencesKey("last_applied_mode")
        private val KEY_LAST_APPLIED_ASSET_HASH = stringPreferencesKey("last_applied_asset_hash")
        private val KEY_LAST_APPLIED_HOME_MODE = stringPreferencesKey("last_applied_home_mode")
        private val KEY_LAST_APPLIED_HOME_HASH = stringPreferencesKey("last_applied_home_hash")
        private val KEY_LAST_APPLIED_LOCK_MODE = stringPreferencesKey("last_applied_lock_mode")
        private val KEY_LAST_APPLIED_LOCK_HASH = stringPreferencesKey("last_applied_lock_hash")

        private val KEY_ENCRYPTED_UNSPLASH_KEY = stringPreferencesKey("encrypted_unsplash_key")
        private val KEY_UNSPLASH_KEY_IV = stringPreferencesKey("unsplash_key_iv")

        private val KEY_LIVE_LIGHT_VIDEO_URI = stringPreferencesKey("live_light_video_uri")
        private val KEY_LIVE_LIGHT_FOLDER_URI = stringPreferencesKey("live_light_folder_uri")
        private val KEY_LIVE_LIGHT_THUMB_URI = stringPreferencesKey("live_light_thumb_uri")
        private val KEY_LIVE_LIGHT_DURATION_MS = longPreferencesKey("live_light_duration_ms")
        private val KEY_LIVE_LIGHT_WIDTH = intPreferencesKey("live_light_width")
        private val KEY_LIVE_LIGHT_HEIGHT = intPreferencesKey("live_light_height")
        private val KEY_LIVE_LIGHT_TRIM_START_MS = longPreferencesKey("live_light_trim_start_ms")
        private val KEY_LIVE_LIGHT_TRIM_END_MS = longPreferencesKey("live_light_trim_end_ms")
        private val KEY_LIVE_LIGHT_CROP_SCALE = floatPreferencesKey("live_light_crop_scale")
        private val KEY_LIVE_LIGHT_CROP_OFFSET_X = floatPreferencesKey("live_light_crop_offset_x")
        private val KEY_LIVE_LIGHT_CROP_OFFSET_Y = floatPreferencesKey("live_light_crop_offset_y")
        private val KEY_LIVE_LIGHT_ROTATION_DEGREES = intPreferencesKey("live_light_rotation_degrees")
        private val KEY_LIVE_LIGHT_IS_MIRRORED = booleanPreferencesKey("live_light_is_mirrored")

        private val KEY_LIVE_DARK_VIDEO_URI = stringPreferencesKey("live_dark_video_uri")
        private val KEY_LIVE_DARK_FOLDER_URI = stringPreferencesKey("live_dark_folder_uri")
        private val KEY_LIVE_DARK_THUMB_URI = stringPreferencesKey("live_dark_thumb_uri")
        private val KEY_LIVE_DARK_DURATION_MS = longPreferencesKey("live_dark_duration_ms")
        private val KEY_LIVE_DARK_WIDTH = intPreferencesKey("live_dark_width")
        private val KEY_LIVE_DARK_HEIGHT = intPreferencesKey("live_dark_height")
        private val KEY_LIVE_DARK_TRIM_START_MS = longPreferencesKey("live_dark_trim_start_ms")
        private val KEY_LIVE_DARK_TRIM_END_MS = longPreferencesKey("live_dark_trim_end_ms")
        private val KEY_LIVE_DARK_CROP_SCALE = floatPreferencesKey("live_dark_crop_scale")
        private val KEY_LIVE_DARK_CROP_OFFSET_X = floatPreferencesKey("live_dark_crop_offset_x")
        private val KEY_LIVE_DARK_CROP_OFFSET_Y = floatPreferencesKey("live_dark_crop_offset_y")
        private val KEY_LIVE_DARK_ROTATION_DEGREES = intPreferencesKey("live_dark_rotation_degrees")
        private val KEY_LIVE_DARK_IS_MIRRORED = booleanPreferencesKey("live_dark_is_mirrored")

        private val KEY_VIDEO_SCALING_MODE = stringPreferencesKey("video_scaling_mode")
        private val KEY_LIVE_WALLPAPER_TARGET = stringPreferencesKey("live_wallpaper_target")
        private val KEY_LAST_CONFIRMED_LIVE_TARGET = stringPreferencesKey("last_confirmed_live_target")
        private val KEY_VIDEO_PLAYBACK_SPEED = floatPreferencesKey("video_playback_speed")
        private val KEY_VIDEO_DARK_DIMMING_PERCENT = floatPreferencesKey("video_dark_dimming_percent")
        private val KEY_VIDEO_SMOOTH_LOOP_CROSSFADE = booleanPreferencesKey("video_smooth_loop_crossfade")
        private val KEY_VIDEO_PAUSE_IN_BATTERY_SAVER = booleanPreferencesKey("video_pause_in_battery_saver")
        private val KEY_VIDEO_DOUBLE_TAP_PAUSE = booleanPreferencesKey("video_double_tap_pause")

        private val KEY_LIVE_AUDIO_ENABLED = booleanPreferencesKey("live_audio_enabled")
        private val KEY_LIVE_AUDIO_VOLUME = floatPreferencesKey("live_audio_volume")
        private val KEY_LIVE_AUDIO_MUTE_WHEN_MEDIA_PLAYING = booleanPreferencesKey("live_audio_mute_when_media_playing")
        private val KEY_LIVE_AUDIO_MUTE_ON_BLUETOOTH = booleanPreferencesKey("live_audio_mute_on_bluetooth")
        private val KEY_LIVE_AUDIO_MUTE_ON_WIRED_HEADSET = booleanPreferencesKey("live_audio_mute_on_wired_headset")
        private val KEY_LIVE_AUDIO_MUTE_ON_PHONE_SPEAKER = booleanPreferencesKey("live_audio_mute_on_phone_speaker")
        private val KEY_LIVE_AUDIO_MUTE_IN_SILENT_VIBRATE = booleanPreferencesKey("live_audio_mute_in_silent_vibrate")

        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        private val KEY_LOCK_CAROUSEL_REVIEWED = booleanPreferencesKey("lock_screen_carousel_reviewed")
    }
}
