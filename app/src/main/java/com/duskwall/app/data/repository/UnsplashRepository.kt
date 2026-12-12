package com.duskwall.app.data.repository

import android.net.Uri
import com.duskwall.app.BuildConfig
import com.duskwall.app.data.local.LocalMediaManager
import com.duskwall.app.data.local.db.BookmarkedWallpaperDao
import com.duskwall.app.data.local.db.BookmarkedWallpaperEntity
import com.duskwall.app.data.preferences.DuskWallPreferencesRepository
import com.duskwall.app.data.remote.UnsplashApiService
import com.duskwall.app.domain.model.SavedUnsplashWallpaper
import com.duskwall.app.domain.model.ThemeMode
import com.duskwall.app.domain.model.UnsplashPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class UnsplashRepository(
    private val preferencesRepository: DuskWallPreferencesRepository,
    private val localMediaManager: LocalMediaManager,
    private val bookmarkedDao: BookmarkedWallpaperDao,
    private val okHttpClient: OkHttpClient
) {
    sealed interface AuthStrategy {
        data class Proxy(val baseUrl: String) : AuthStrategy
        data class Direct(val accessKey: String) : AuthStrategy
        data object Unavailable : AuthStrategy
    }

    private val json = Json { ignoreUnknownKeys = true }

    fun observeBookmarks(): Flow<List<UnsplashPhoto>> {
        return bookmarkedDao.observeAll().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun observeSavedWallpapers(): Flow<List<SavedUnsplashWallpaper>> {
        return bookmarkedDao.observeAll().map { entities ->
            entities.map { it.toSavedDomain() }
        }
    }

    fun observeBookmarkedIds(): Flow<Set<String>> {
        return bookmarkedDao.observeBookmarkedIds().map { it.toSet() }
    }

    suspend fun toggleBookmark(photo: UnsplashPhoto): Boolean {
        val existing = bookmarkedDao.getById(photo.id)
        if (existing != null) {
            bookmarkedDao.deleteById(photo.id)
            return false
        } else {
            bookmarkedDao.upsert(BookmarkedWallpaperEntity.fromDomain(photo))
            return true
        }
    }

    suspend fun toggleFavoriteBookmark(photoId: String): Boolean {
        val existing = bookmarkedDao.getById(photoId) ?: return false
        val newState = !existing.isFavorite
        bookmarkedDao.setFavorite(photoId, newState)
        return newState
    }

    suspend fun toggleFavoritePhoto(photo: UnsplashPhoto): Boolean {
        val existing = bookmarkedDao.getById(photo.id)
        return if (existing == null) {
            bookmarkedDao.upsert(BookmarkedWallpaperEntity.fromDomain(photo, isFavorite = true))
            true
        } else {
            val newState = !existing.isFavorite
            bookmarkedDao.setFavorite(photo.id, newState)
            newState
        }
    }

    suspend fun removeBookmark(photoId: String) {
        bookmarkedDao.deleteById(photoId)
    }

    suspend fun resolveAuthStrategy(): AuthStrategy {
        val proxyUrl = normalizedBaseUrl(BuildConfig.UNSPLASH_PROXY_BASE_URL)
        if (proxyUrl != null) {
            return AuthStrategy.Proxy(proxyUrl)
        }

        val customKey = preferencesRepository.getCustomUnsplashKey()?.trim().orEmpty()
        if (customKey.isNotEmpty()) {
            return AuthStrategy.Direct(customKey)
        }

        val debugKey = BuildConfig.UNSPLASH_ACCESS_KEY.trim()
        if (debugKey.isNotEmpty()) {
            return AuthStrategy.Direct(debugKey)
        }

        return AuthStrategy.Unavailable
    }

    suspend fun searchWallpapers(query: String, page: Int = 1): Result<List<UnsplashPhoto>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val strategy = resolveAuthStrategy()
                val (service, authHeader) = buildServiceAndHeader(strategy)
                val response = service.searchPhotos(
                    authorization = authHeader,
                    query = query.ifBlank { "minimalist wallpaper" },
                    page = page,
                    perPage = 24,
                    orientation = "portrait"
                )
                response.results.map { it.toDomain() }
            }
        }

    suspend fun downloadAndPrepareForSlot(
        photo: UnsplashPhoto,
        mode: ThemeMode
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val imageUrl = photo.regularUrl.ifBlank { photo.fullUrl }
            val request = Request.Builder().url(imageUrl).build()
            val response = okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                error("Failed to download Unsplash image (HTTP ${response.code})")
            }

            val body = response.body ?: error("Empty image response body")
            val persistedUri = body.byteStream().use { stream ->
                localMediaManager.persistInputStream(
                    input = stream,
                    prefix = "unsplash_${mode.name.lowercase()}_${photo.id}"
                )
            } ?: error("Failed to save wallpaper locally")

            // Trigger Unsplash API download tracking guideline (best-effort)
            triggerDownloadTracking(photo.downloadLocationUrl)

            persistedUri
        }
    }

    private suspend fun triggerDownloadTracking(downloadLocationUrl: String) {
        if (downloadLocationUrl.isBlank()) return
        runCatching {
            val strategy = resolveAuthStrategy()
            val (service, authHeader) = buildServiceAndHeader(strategy)
            val targetUrl = rewriteDownloadUrlForStrategy(downloadLocationUrl, strategy)
            if (targetUrl != null) {
                service.triggerDownloadLocation(
                    url = targetUrl,
                    authorization = authHeader
                )
            }
        }
    }

    private fun buildServiceAndHeader(strategy: AuthStrategy): Pair<UnsplashApiService, String?> {
        return when (strategy) {
            is AuthStrategy.Proxy -> createService(strategy.baseUrl) to null
            is AuthStrategy.Direct -> createService(UNSPLASH_API_BASE_URL) to "Client-ID ${strategy.accessKey}"
            AuthStrategy.Unavailable -> error("Unsplash is not configured. Add a proxy URL or personal Access Key in Settings.")
        }
    }

    private fun createService(baseUrl: String): UnsplashApiService {
        val contentType = "application/json".toMediaType()
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
            .create(UnsplashApiService::class.java)
    }

    companion object {
        const val UNSPLASH_API_BASE_URL = "https://api.unsplash.com/"

        fun normalizedBaseUrl(raw: String?): String? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) return null
            return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        }

        fun rewriteDownloadUrlForStrategy(
            downloadLocationUrl: String,
            strategy: AuthStrategy
        ): String? {
            return when (strategy) {
                is AuthStrategy.Direct -> downloadLocationUrl
                is AuthStrategy.Proxy -> {
                    val uri = runCatching { Uri.parse(downloadLocationUrl) }.getOrNull()
                    if (uri != null) {
                        val path = uri.encodedPath?.trimStart('/') ?: return null
                        val query = uri.encodedQuery?.let { "?$it" }.orEmpty()
                        "${strategy.baseUrl}$path$query"
                    } else {
                        downloadLocationUrl.replaceFirst(UNSPLASH_API_BASE_URL, strategy.baseUrl)
                    }
                }
                AuthStrategy.Unavailable -> null
            }
        }
    }
}
