package com.duskwall.app.data.repository

import android.app.WallpaperManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Log
import com.duskwall.app.data.local.LocalMediaManager
import com.duskwall.app.data.local.VideoMetadataInspector
import com.duskwall.app.data.preferences.DuskWallPreferencesRepository
import com.duskwall.app.domain.model.StaticImageEdit
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.WallpaperSlotConfig
import com.duskwall.app.domain.model.WallpaperTarget
import com.duskwall.app.domain.usecase.ResolveActiveThemeUseCase
import com.duskwall.app.service.DuskWallLiveService
import com.duskwall.app.wallpaper.WallpaperCacheManager
import com.duskwall.app.wallpaper.WallpaperEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Single serialized repository governing all wallpaper cache baking and
 * WallpaperManager.setStream() writes so concurrent theme flips never race,
 * drop an update, or roll back to a stale wallpaper.
 */
class WallpaperRepository(
    private val context: Context,
    private val preferencesRepository: DuskWallPreferencesRepository,
    private val localMediaManager: LocalMediaManager,
    private val wallpaperEngine: WallpaperEngine,
    private val cacheManager: WallpaperCacheManager,
    private val resolveActiveThemeUseCase: ResolveActiveThemeUseCase,
    private val videoMetadataInspector: VideoMetadataInspector? = null
) {
    sealed interface ApplyOutcome {
        data class Applied(val mode: ThemeMode) : ApplyOutcome
        data class SkippedUnchanged(val mode: ThemeMode) : ApplyOutcome
        data class SkippedDisabled(val mode: ThemeMode) : ApplyOutcome
        data class SkippedUnconfigured(val mode: ThemeMode) : ApplyOutcome
        data class Failed(val mode: ThemeMode, val error: Throwable) : ApplyOutcome
    }

    private val applyMutex = Mutex()
    private val preStageScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun saveAndBakeSingleWallpaper(
        mode: ThemeMode,
        persistedUri: Uri,
        photographerName: String? = null,
        photographerUrl: String? = null
    ): Result<String> {
        val prefs = preferencesRepository.getSnapshot()
        val dimming = if (mode == ThemeMode.DARK) prefs.darkDimmingPercent else 0f
        val hashResult = cacheManager.bakeToCache(
            mode = mode,
            sourceUri = persistedUri,
            dimmingPercent = dimming,
            target = prefs.target,
            edit = StaticImageEdit(),
            isPreStage = false
        )
        return hashResult.onSuccess { assetHash ->
            preferencesRepository.setSingleWallpaper(
                mode = mode,
                imageUri = persistedUri.toString(),
                assetHash = assetHash,
                photographerName = photographerName,
                photographerUrl = photographerUrl
            )
        }
    }

    suspend fun saveAndBakeFolderWallpaper(
        mode: ThemeMode,
        folderUri: Uri
    ): Result<Boolean> = runCatching {
        val prefs = preferencesRepository.getSnapshot()
        localMediaManager.deleteOwnedFileIfAny(prefs.slotFor(mode).imageUri)
        preferencesRepository.setFolderWallpaper(mode, folderUri.toString())

        val picked = wallpaperEngine.pickRandomImageFromFolder(folderUri)
        if (picked == null) {
            cacheManager.clearCache(mode)
            return@runCatching false
        }

        val dimming = if (mode == ThemeMode.DARK) prefs.darkDimmingPercent else 0f
        val assetHash = cacheManager.bakeToCache(
            mode = mode,
            sourceUri = picked,
            dimmingPercent = dimming,
            target = prefs.target,
            edit = StaticImageEdit(),
            isPreStage = false
        ).getOrThrow()

        preferencesRepository.updateStagedFolderAsset(
            mode = mode,
            imageUri = picked.toString(),
            assetHash = assetHash,
            invalidateApplied = true
        )
        true
    }

    suspend fun shuffleAndBakeSlot(mode: ThemeMode): Result<Boolean> = runCatching {
        val prefs = preferencesRepository.getSnapshot()
        val slot = prefs.slotFor(mode)
        val folderUri = slot.folderUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: return@runCatching false

        val picked = wallpaperEngine.pickRandomImageFromFolder(folderUri, excludeUri = slot.imageUri)
            ?: return@runCatching false

        val dimming = if (mode == ThemeMode.DARK) prefs.darkDimmingPercent else 0f
        val assetHash = cacheManager.bakeToCache(
            mode = mode,
            sourceUri = picked,
            dimmingPercent = dimming,
            target = prefs.target,
            edit = slot.edit,
            isPreStage = false
        ).getOrThrow()

        preferencesRepository.updateStagedFolderAsset(
            mode = mode,
            imageUri = picked.toString(),
            assetHash = assetHash,
            invalidateApplied = true
        )
        true
    }

    suspend fun clearSlotAndCache(mode: ThemeMode, keepOwnedFileIfSaved: suspend (String?) -> Boolean = { false }) {
        val previousUri = preferencesRepository.getSnapshot().slotFor(mode).imageUri
        if (!keepOwnedFileIfSaved(previousUri)) {
            localMediaManager.deleteOwnedFileIfAny(previousUri)
        }
        preferencesRepository.clearSlot(mode)
        cacheManager.clearCache(mode)
    }

    suspend fun updateDarkDimmingAndRebake(dimmingPercent: Float) {
        val prefs = preferencesRepository.getSnapshot()
        val darkUriString = prefs.darkSlot.imageUri
        val darkUri = darkUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val newHash = if (darkUri != null) {
            cacheManager.bakeToCache(
                mode = ThemeMode.DARK,
                sourceUri = darkUri,
                dimmingPercent = dimmingPercent,
                target = prefs.target,
                edit = prefs.darkSlot.edit,
                isPreStage = false
            ).getOrNull()
        } else {
            null
        }
        preferencesRepository.setDarkDimmingPercent(dimmingPercent, newHash)
    }

    suspend fun saveStaticImageEditAndRebake(
        mode: ThemeMode,
        edit: StaticImageEdit
    ): Result<Unit> = runCatching {
        val prefs = preferencesRepository.getSnapshot()
        val slot = prefs.slotFor(mode)
        val sourceUri = resolveSourceUri(slot)
        val dimming = if (mode == ThemeMode.DARK) prefs.darkDimmingPercent else 0f
        val newHash = if (sourceUri != null) {
            cacheManager.bakeToCache(
                mode = mode,
                sourceUri = sourceUri,
                dimmingPercent = dimming,
                target = prefs.target,
                edit = edit,
                isPreStage = false
            ).getOrThrow()
        } else {
            null
        }
        preferencesRepository.setStaticImageEdit(mode, edit, newHash)
    }

    suspend fun updateTargetAndRefreshHashes(target: WallpaperTarget) {
        val prefs = preferencesRepository.getSnapshot()
        preferencesRepository.setWallpaperTarget(target)

        prefs.lightSlot.imageUri?.let { uri ->
            val lightHash = WallpaperCacheManager.computeAssetHash(uri, 0f, target, prefs.lightSlot.edit)
            preferencesRepository.updateAssetHash(ThemeMode.LIGHT, lightHash)
        }
        prefs.darkSlot.imageUri?.let { uri ->
            val darkHash = WallpaperCacheManager.computeAssetHash(
                uri,
                prefs.darkDimmingPercent,
                target,
                prefs.darkSlot.edit
            )
            preferencesRepository.updateAssetHash(ThemeMode.DARK, darkHash)
        }
    }

    fun isSystemLiveWallpaperActive(): Boolean {
        return isDuskWallLiveActiveOnHome() || isDuskWallLiveActiveOnLock()
    }

    fun isDuskWallLiveServiceExactTargetActive(
        target: WallpaperTarget,
        lastConfirmedLiveTarget: WallpaperTarget? = null
    ): Boolean {
        val activeOnHome = isDuskWallLiveActiveOnHome()
        val activeOnLock = isDuskWallLiveActiveOnLock(lastConfirmedLiveTarget)
        val matched = doesSystemLiveStateMatchTarget(
            requestedTarget = target,
            activeOnHome = activeOnHome,
            activeOnLock = activeOnLock,
            isApi34OrHigher = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            lastConfirmedLiveTarget = lastConfirmedLiveTarget
        )
        Log.d(
            TAG,
            "Exact live target check: requested=$target activeOnHome=$activeOnHome " +
                "activeOnLock=$activeOnLock lastConfirmed=$lastConfirmedLiveTarget matched=$matched"
        )
        return matched
    }

    fun resolveObservedSystemLiveTarget(
        lastOrPendingTarget: WallpaperTarget? = null
    ): WallpaperTarget? {
        val activeOnHome = isDuskWallLiveActiveOnHome()
        val activeOnLock = isDuskWallLiveActiveOnLock(lastOrPendingTarget)
        if (!activeOnHome && !activeOnLock) return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return when {
                activeOnHome && activeOnLock -> WallpaperTarget.BOTH
                activeOnHome -> WallpaperTarget.HOME_ONLY
                else -> WallpaperTarget.LOCK_ONLY
            }
        }
        return lastOrPendingTarget ?: if (activeOnLock) WallpaperTarget.BOTH else WallpaperTarget.HOME_ONLY
    }

    fun isDuskWallLiveServiceActiveForTarget(target: WallpaperTarget): Boolean {
        val activeOnHome = isDuskWallLiveActiveOnHome()
        val activeOnLock = isDuskWallLiveActiveOnLock()
        val fallbackEngineActive = !activeOnHome && !activeOnLock && DuskWallLiveService.hasActiveEngines()
        return when (target) {
            WallpaperTarget.HOME_ONLY -> activeOnHome || fallbackEngineActive
            WallpaperTarget.LOCK_ONLY -> activeOnLock
            WallpaperTarget.BOTH -> activeOnHome || activeOnLock || fallbackEngineActive
        }
    }

    private fun isDuskWallLiveActiveOnHome(): Boolean {
        val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull() ?: return false
        val systemInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching { wm.getWallpaperInfo(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
        } else {
            runCatching { wm.wallpaperInfo }.getOrNull()
        }
        return systemInfo?.packageName == context.packageName
    }

    private fun isDuskWallLiveActiveOnLock(
        lastConfirmedLiveTarget: WallpaperTarget? = null
    ): Boolean {
        val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull() ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val lockInfo = runCatching { wm.getWallpaperInfo(WallpaperManager.FLAG_LOCK) }.getOrNull()
            if (lockInfo != null) {
                return lockInfo.packageName == context.packageName
            }
            val hasSeparateLockStaticWallpaper = runCatching {
                wm.getWallpaperId(WallpaperManager.FLAG_LOCK) >= 0
            }.getOrDefault(false)
            if (hasSeparateLockStaticWallpaper) return false
            // If Lock has neither an independent lock ID nor lockInfo on API 34+,
            // only treat it as live when the confirmed target was BOTH.
            return lastConfirmedLiveTarget == WallpaperTarget.BOTH && isDuskWallLiveActiveOnHome()
        }
        // When Lock has no independent static wallpaper ID (< 0), it mirrors Home's live engine.
        val hasSeparateLockStaticWallpaper = runCatching {
            wm.getWallpaperId(WallpaperManager.FLAG_LOCK) >= 0
        }.getOrDefault(false)
        return !hasSeparateLockStaticWallpaper && isDuskWallLiveActiveOnHome()
    }

    /**
     * Entry point for Home Screen Sync widget and Quick Settings Tile.
     * Preserves DuskWallLiveService whenever DuskWall is the active live wallpaper for a screen,
     * refreshing/shuffling the active live wallpaper state instead of overwriting it with static art.
     * If Live Wallpaper is active on Home only while Static targets Lock only, also syncs Lock.
     */
    suspend fun syncFromSystemSurface(shuffleFolder: Boolean = true): ApplyOutcome {
        val prefs = preferencesRepository.getSnapshot()
        val liveActiveAnywhere = isSystemLiveWallpaperActive()
        if (!liveActiveAnywhere) {
            return applyCurrentLiveWallpaper(force = true, shuffleFolder = shuffleFolder)
        }

        val liveMode = resolveActiveThemeUseCase(context.resources.configuration)
        val videoSlot = prefs.videoSlotFor(liveMode)
        val staticSlot = prefs.slotFor(liveMode)
        val liveCoversTarget = isDuskWallLiveServiceActiveForTarget(prefs.target)

        if (shuffleFolder && videoSlot.isFolderMode && !videoSlot.folderUri.isNullOrBlank()) {
            val folderUri = runCatching { Uri.parse(videoSlot.folderUri) }.getOrNull()
            if (folderUri != null) {
                val picked = wallpaperEngine.pickRandomVideoFromFolder(
                    folderUri = folderUri,
                    excludeUri = videoSlot.videoUri
                )
                if (picked != null) {
                    val meta = videoMetadataInspector?.inspect(picked)
                    preferencesRepository.setFolderVideoWallpaper(
                        mode = liveMode,
                        folderUri = videoSlot.folderUri,
                        pickedVideoUri = picked.toString(),
                        thumbnailUri = meta?.thumbnailUri,
                        durationMs = meta?.durationMs,
                        width = meta?.width,
                        height = meta?.height
                    )
                }
            }
            DuskWallLiveService.requestActiveRefresh()
            Log.i(TAG, "Shuffled/refreshed active live video for $liveMode without static overwrite")
            if (!liveCoversTarget && prefs.target == WallpaperTarget.LOCK_ONLY && staticSlot.isConfigured) {
                return applyCurrentLiveWallpaper(force = true, shuffleFolder = shuffleFolder)
            }
            return ApplyOutcome.Applied(liveMode)
        }

        if (!liveCoversTarget && prefs.target == WallpaperTarget.LOCK_ONLY && staticSlot.isConfigured) {
            DuskWallLiveService.requestActiveRefresh()
            return applyCurrentLiveWallpaper(force = true, shuffleFolder = shuffleFolder)
        }

        if (shuffleFolder && staticSlot.isFolderMode && !staticSlot.folderUri.isNullOrBlank()) {
            val folderUri = runCatching { Uri.parse(staticSlot.folderUri) }.getOrNull()
            if (folderUri != null) {
                val picked = wallpaperEngine.pickRandomImageFromFolder(
                    folderUri = folderUri,
                    excludeUri = staticSlot.imageUri
                )
                if (picked != null) {
                    val dimming = if (liveMode == ThemeMode.DARK) prefs.darkDimmingPercent else 0f
                    cacheManager.bakeToCache(
                        mode = liveMode,
                        sourceUri = picked,
                        dimmingPercent = dimming,
                        target = prefs.target,
                        edit = staticSlot.edit,
                        isPreStage = false
                    ).onSuccess { newHash ->
                        preferencesRepository.updateStagedFolderAsset(
                            mode = liveMode,
                            imageUri = picked.toString(),
                            assetHash = newHash,
                            invalidateApplied = false
                        )
                    }
                }
            }
            DuskWallLiveService.requestActiveRefresh()
            Log.i(TAG, "Shuffled/refreshed active live static folder for $liveMode without static overwrite")
            return ApplyOutcome.Applied(liveMode)
        }

        if (!videoSlot.videoUri.isNullOrBlank() || staticSlot.isConfigured) {
            DuskWallLiveService.requestActiveRefresh()
            Log.i(TAG, "Refreshed active DuskWallLiveService state for $liveMode without static overwrite")
            return ApplyOutcome.Applied(liveMode)
        }

        return ApplyOutcome.SkippedUnconfigured(liveMode)
    }

    /**
     * Serialized atomic wallpaper application:
     * 1. Acquires single Mutex.
     * 2. Re-reads live device UI_MODE_NIGHT_MASK inside the lock.
     * 3. Streams pre-baked PNG directly to WallpaperManager.
     * 4. Commits lastAppliedMode & lastAppliedAssetHash ONLY after setStream() succeeds.
     * 5. Pre-stages the next folder shuffle image asynchronously if in folder mode.
     */
    suspend fun applyCurrentLiveWallpaper(
        force: Boolean = false,
        shuffleFolder: Boolean = false,
        allowReplaceLive: Boolean = false
    ): ApplyOutcome = applyMutex.withLock {
        applyUnderLock(
            force = force,
            shuffleFolder = shuffleFolder,
            allowReplaceLive = allowReplaceLive,
            depth = 0
        )
    }

    private suspend fun applyUnderLock(
        force: Boolean,
        shuffleFolder: Boolean,
        allowReplaceLive: Boolean,
        depth: Int
    ): ApplyOutcome {
        val liveMode = resolveActiveThemeUseCase(context.resources.configuration)
        val prefs = preferencesRepository.getSnapshot()
        if (isDuskWallLiveServiceActiveForTarget(prefs.target) && (!force || !allowReplaceLive)) {
            Log.d(
                TAG,
                "Preserving active DuskWallLiveService; skipping static write " +
                    "(target=${prefs.target}, force=$force, allowReplaceLive=$allowReplaceLive, mode=$liveMode)"
            )
            return ApplyOutcome.SkippedUnchanged(liveMode)
        }

        if (!force && !prefs.autoSyncEnabled) {
            return ApplyOutcome.SkippedDisabled(liveMode)
        }

        val slot = prefs.slotFor(liveMode)
        if (!slot.isConfigured) {
            return ApplyOutcome.SkippedUnconfigured(liveMode)
        }

        val readyFile = cacheManager.getReadyFile(liveMode)
        var currentHash = prefs.assetHashFor(liveMode)
        var currentUriString = slot.imageUri

        if (shuffleFolder && slot.isFolderMode) {
            val needFreshPick = !readyFile.exists() ||
                readyFile.length() == 0L ||
                prefs.isAlreadyApplied(liveMode, currentHash, prefs.target)

            if (needFreshPick) {
                val folderUri = slot.folderUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                if (folderUri != null) {
                    val picked = wallpaperEngine.pickRandomImageFromFolder(
                        folderUri = folderUri,
                        excludeUri = slot.imageUri
                    )
                    if (picked != null) {
                        val dimming = if (liveMode == ThemeMode.DARK) prefs.darkDimmingPercent else 0f
                        val bakedHash = cacheManager.bakeToCache(
                            mode = liveMode,
                            sourceUri = picked,
                            dimmingPercent = dimming,
                            target = prefs.target,
                            edit = slot.edit,
                            isPreStage = false
                        ).getOrElse { error ->
                            return ApplyOutcome.Failed(liveMode, error)
                        }
                        currentHash = bakedHash
                        currentUriString = picked.toString()
                        preferencesRepository.updateStagedFolderAsset(
                            mode = liveMode,
                            imageUri = currentUriString,
                            assetHash = currentHash,
                            invalidateApplied = false
                        )
                    }
                }
            }
        } else if (!readyFile.exists() || readyFile.length() == 0L || currentHash.isNullOrBlank()) {
            val fallbackUri = resolveSourceUri(slot)
                ?: return ApplyOutcome.SkippedUnconfigured(liveMode)
            val dimming = if (liveMode == ThemeMode.DARK) prefs.darkDimmingPercent else 0f
            val bakedHash = cacheManager.bakeToCache(
                mode = liveMode,
                sourceUri = fallbackUri,
                dimmingPercent = dimming,
                target = prefs.target,
                edit = slot.edit,
                isPreStage = false
            ).getOrElse { error ->
                return ApplyOutcome.Failed(liveMode, error)
            }
            currentHash = bakedHash
            currentUriString = fallbackUri.toString()
            if (slot.isFolderMode) {
                preferencesRepository.updateStagedFolderAsset(
                    mode = liveMode,
                    imageUri = currentUriString,
                    assetHash = currentHash,
                    invalidateApplied = false
                )
            } else {
                preferencesRepository.updateAssetHash(liveMode, currentHash)
            }
        }

        val resolvedHash = currentHash
            ?: return ApplyOutcome.Failed(liveMode, IllegalStateException("Missing asset hash"))

        if (!force && !shuffleFolder && prefs.isAlreadyApplied(liveMode, resolvedHash, prefs.target)) {
            return ApplyOutcome.SkippedUnchanged(liveMode)
        }

        // Live Mode Re-Check right before WallpaperManager.setStream():
        // If system theme flipped while baking fallback cache, discard stale work and apply live mode.
        val recheckedMode = resolveActiveThemeUseCase(context.resources.configuration)
        if (recheckedMode != liveMode && depth < 1) {
            return applyUnderLock(
                force = force,
                shuffleFolder = shuffleFolder,
                allowReplaceLive = allowReplaceLive,
                depth = depth + 1
            )
        }

        val writeResult = cacheManager.withReadyFileReadLock(liveMode) { file ->
            if (!file.exists() || file.length() == 0L) {
                Result.failure(IllegalStateException("Pre-baked cache missing for $liveMode"))
            } else {
                wallpaperEngine.applyPreBakedStream(file, prefs.target)
            }
        }

        writeResult.onFailure { error ->
            Log.w(TAG, "Failed to apply $liveMode wallpaper to ${prefs.target}", error)
            return ApplyOutcome.Failed(liveMode, error)
        }

        // Post-Write State Commit: ONLY executed after WallpaperManager.setStream() succeeds
        preferencesRepository.recordAppliedState(
            target = prefs.target,
            mode = liveMode,
            assetHash = resolvedHash
        )
        Log.i(TAG, "Applied $liveMode wallpaper (target=${prefs.target}, hash=${resolvedHash.take(8)})")

        if (slot.isFolderMode && !slot.folderUri.isNullOrBlank()) {
            preStageNextFolderImageAsync(
                mode = liveMode,
                folderUriString = slot.folderUri,
                justAppliedUriString = currentUriString,
                darkDimmingPercent = prefs.darkDimmingPercent,
                target = prefs.target,
                edit = slot.edit
            )
        }

        return ApplyOutcome.Applied(liveMode)
    }

    private fun preStageNextFolderImageAsync(
        mode: ThemeMode,
        folderUriString: String,
        justAppliedUriString: String?,
        darkDimmingPercent: Float,
        target: WallpaperTarget,
        edit: StaticImageEdit
    ) {
        preStageScope.launch {
            val folderUri = runCatching { Uri.parse(folderUriString) }.getOrNull() ?: return@launch
            val nextUri = wallpaperEngine.pickRandomImageFromFolder(
                folderUri = folderUri,
                excludeUri = justAppliedUriString
            ) ?: return@launch

            val dimming = if (mode == ThemeMode.DARK) darkDimmingPercent else 0f
            cacheManager.bakeToCache(
                mode = mode,
                sourceUri = nextUri,
                dimmingPercent = dimming,
                target = target,
                edit = edit,
                isPreStage = true
            ).onSuccess { nextHash ->
                // Update staged URI & hash WITHOUT calling recordAppliedState,
                // so the next theme toggle sees nextHash != lastAppliedHash and applies instantly.
                preferencesRepository.updateStagedFolderAsset(
                    mode = mode,
                    imageUri = nextUri.toString(),
                    assetHash = nextHash,
                    invalidateApplied = false
                )
            }
        }
    }

    private suspend fun resolveSourceUri(slot: WallpaperSlotConfig): Uri? {
        slot.imageUri?.let { uriStr ->
            val parsed = runCatching { Uri.parse(uriStr) }.getOrNull()
            if (parsed != null) return parsed
        }
        val folderUri = slot.folderUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: return null
        return wallpaperEngine.pickRandomImageFromFolder(folderUri)
    }

    companion object {
        private const val TAG = "DuskWallRepo"

        internal fun doesSystemLiveStateMatchTarget(
            requestedTarget: WallpaperTarget,
            activeOnHome: Boolean,
            activeOnLock: Boolean,
            isApi34OrHigher: Boolean,
            lastConfirmedLiveTarget: WallpaperTarget? = null
        ): Boolean {
            if (!activeOnHome && !activeOnLock) return false
            val screenMatch = when (requestedTarget) {
                WallpaperTarget.HOME_ONLY -> activeOnHome && !activeOnLock
                WallpaperTarget.LOCK_ONLY -> !activeOnHome && activeOnLock
                WallpaperTarget.BOTH -> activeOnHome && activeOnLock
            }
            if (!screenMatch) return false
            if (!isApi34OrHigher &&
                lastConfirmedLiveTarget != null &&
                lastConfirmedLiveTarget != requestedTarget
            ) {
                return false
            }
            return true
        }
    }
}
