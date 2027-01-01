package com.duskwall.app

import android.content.Context
import com.duskwall.app.data.local.LocalMediaManager
import com.duskwall.app.data.local.VideoMetadataInspector
import com.duskwall.app.data.local.db.DuskWallDatabase
import com.duskwall.app.data.preferences.DuskWallPreferencesRepository
import com.duskwall.app.data.preferences.KeystoreCryptoManager
import com.duskwall.app.data.remote.AppUpdateRepository
import com.duskwall.app.data.repository.LocalWallpaperRepository
import com.duskwall.app.data.repository.UnsplashRepository
import com.duskwall.app.data.repository.WallpaperRepository
import com.duskwall.app.domain.usecase.ResolveActiveThemeUseCase
import com.duskwall.app.domain.usecase.SyncWallpaperUseCase
import com.duskwall.app.wallpaper.ThemeDetectionManager
import com.duskwall.app.wallpaper.WallpaperCacheManager
import com.duskwall.app.wallpaper.WallpaperEngine
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

class AppContainer(private val context: Context) {

    val okHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
        if (BuildConfig.DEBUG) {
            val logger = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            builder.addInterceptor(logger)
        }
        builder.build()
    }

    val database: DuskWallDatabase by lazy {
        DuskWallDatabase.create(context.applicationContext)
    }

    val cryptoManager: KeystoreCryptoManager by lazy {
        KeystoreCryptoManager()
    }

    val preferencesRepository: DuskWallPreferencesRepository by lazy {
        DuskWallPreferencesRepository(
            context = context.applicationContext,
            cryptoManager = cryptoManager
        )
    }

    val localMediaManager: LocalMediaManager by lazy {
        LocalMediaManager(context.applicationContext)
    }

    val videoMetadataInspector: VideoMetadataInspector by lazy {
        VideoMetadataInspector(context.applicationContext)
    }

    val wallpaperEngine: WallpaperEngine by lazy {
        WallpaperEngine(context.applicationContext)
    }

    val wallpaperCacheManager: WallpaperCacheManager by lazy {
        WallpaperCacheManager(
            context = context.applicationContext,
            wallpaperEngine = wallpaperEngine
        )
    }

    val resolveActiveThemeUseCase: ResolveActiveThemeUseCase by lazy {
        ResolveActiveThemeUseCase()
    }

    val wallpaperRepository: WallpaperRepository by lazy {
        WallpaperRepository(
            context = context.applicationContext,
            preferencesRepository = preferencesRepository,
            localMediaManager = localMediaManager,
            wallpaperEngine = wallpaperEngine,
            cacheManager = wallpaperCacheManager,
            resolveActiveThemeUseCase = resolveActiveThemeUseCase,
            videoMetadataInspector = videoMetadataInspector
        )
    }

    val unsplashRepository: UnsplashRepository by lazy {
        UnsplashRepository(
            preferencesRepository = preferencesRepository,
            localMediaManager = localMediaManager,
            bookmarkedDao = database.bookmarkedWallpaperDao(),
            okHttpClient = okHttpClient
        )
    }

    val appUpdateRepository: AppUpdateRepository by lazy {
        AppUpdateRepository(okHttpClient = okHttpClient)
    }

    val localWallpaperRepository: LocalWallpaperRepository by lazy {
        LocalWallpaperRepository(
            context = context.applicationContext,
            localWallpaperDao = database.localWallpaperDao(),
            preferencesRepository = preferencesRepository,
            localMediaManager = localMediaManager,
            videoMetadataInspector = videoMetadataInspector
        )
    }

    val syncWallpaperUseCase: SyncWallpaperUseCase by lazy {
        SyncWallpaperUseCase(wallpaperRepository = wallpaperRepository)
    }

    val themeDetectionManager: ThemeDetectionManager by lazy {
        ThemeDetectionManager(
            context = context.applicationContext,
            preferencesRepository = preferencesRepository,
            wallpaperRepository = wallpaperRepository,
            resolveActiveThemeUseCase = resolveActiveThemeUseCase,
            onApplied = { notifySystemSurfacesUpdated() }
        )
    }

    @Volatile
    var onSystemSurfacesInvalidated: (() -> Unit)? = null

    fun notifySystemSurfacesUpdated() {
        onSystemSurfacesInvalidated?.invoke()
    }
}
