package com.duskwall.app.data.remote

import com.duskwall.app.BuildConfig
import com.duskwall.app.domain.model.ReleaseChangelogEntry
import com.duskwall.app.domain.model.SourceUpdateStatus
import com.duskwall.app.domain.model.UpdateCheckSummary
import com.duskwall.app.domain.model.UpdateSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Fetches release versions and changelogs from GitHub Releases and the public
 * PhonePe Appstore web listing without embedding publisher/devtools API keys.
 */
class AppUpdateRepository(
    private val okHttpClient: OkHttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdates(
        checkGithub: Boolean,
        checkPhonePe: Boolean,
        installedVersion: String = BuildConfig.VERSION_NAME
    ): UpdateCheckSummary = withContext(Dispatchers.IO) {
        coroutineScope {
            val githubDeferred = if (checkGithub) {
                async { fetchGithubReleases(installedVersion) }
            } else {
                null
            }
            val phonePeDeferred = if (checkPhonePe) {
                async { fetchPhonePeListing(installedVersion) }
            } else {
                null
            }

            val githubResult = githubDeferred?.await()
            val phonePeResult = phonePeDeferred?.await()

            val combinedChangelogs = buildList {
                if (phonePeResult != null) addAll(phonePeResult.second)
                if (githubResult != null) addAll(githubResult.second)
            }.sortedWith(
                compareByDescending<ReleaseChangelogEntry> { it.isNewerThanInstalled }
                    .thenComparator { a, b -> compareSemanticVersions(b.versionName, a.versionName) }
                    .thenBy { it.source.ordinal }
            )

            UpdateCheckSummary(
                installedVersion = installedVersion,
                checkedAtEpochMs = System.currentTimeMillis(),
                githubStatus = githubResult?.first,
                phonePeStatus = phonePeResult?.first,
                changelogs = combinedChangelogs
            )
        }
    }

    private fun fetchGithubReleases(
        installedVersion: String
    ): Pair<SourceUpdateStatus, List<ReleaseChangelogEntry>> {
        return runCatching {
            val request = Request.Builder()
                .url(GITHUB_RELEASES_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", USER_AGENT)
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                parseGitHubReleases(body, installedVersion)
            }
        }.getOrElse { error ->
            SourceUpdateStatus(
                source = UpdateSource.GITHUB,
                actionUrl = GITHUB_RELEASES_WEB_URL,
                errorMessage = "GitHub check failed: ${error.message ?: "network error"}"
            ) to emptyList()
        }
    }

    private fun fetchPhonePeListing(
        installedVersion: String
    ): Pair<SourceUpdateStatus, List<ReleaseChangelogEntry>> {
        return runCatching {
            val request = Request.Builder()
                .url(PHONEPE_APPSTORE_MARKDOWN_URL)
                .header("User-Agent", USER_AGENT)
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                parsePhonePeMarkdown(body, installedVersion)
            }
        }.getOrElse { error ->
            SourceUpdateStatus(
                source = UpdateSource.PHONEPE_APPSTORE,
                actionUrl = PHONEPE_APPSTORE_WEB_URL,
                errorMessage = "PhonePe Appstore check failed: ${error.message ?: "network error"}"
            ) to emptyList()
        }
    }

    @Serializable
    private data class GitHubReleaseDto(
        @SerialName("tag_name") val tagName: String = "",
        val name: String? = null,
        val body: String? = null,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        @SerialName("published_at") val publishedAt: String? = null,
        @SerialName("html_url") val htmlUrl: String = GITHUB_RELEASES_WEB_URL,
        val assets: List<GitHubAssetDto> = emptyList()
    )

    @Serializable
    private data class GitHubAssetDto(
        val name: String = "",
        val size: Long = 0L,
        @SerialName("browser_download_url") val browserDownloadUrl: String = ""
    )

    companion object {
        const val GITHUB_RELEASES_API_URL =
            "https://api.github.com/repos/pritamlone/DuskWall/releases?per_page=10"
        const val GITHUB_RELEASES_WEB_URL =
            "https://github.com/pritamlone/DuskWall/releases"
        const val PHONEPE_APPSTORE_MARKDOWN_URL =
            "https://www.phonepeappstore.com/apps/personalization/duskwall/com.duskwall.app.md"
        const val PHONEPE_APPSTORE_WEB_URL =
            "https://www.phonepeappstore.com/apps/personalization/duskwall/com.duskwall.app/?page=details&id=com.duskwall.app"
        const val WEBSITE_URL = "https://pritamlone.github.io/DuskWall/"
        const val PRIVACY_POLICY_URL = "https://pritamlone.github.io/DuskWall/privacy-policy.html"
        private const val USER_AGENT = "DuskWall-Android"

        private val jsonParser = Json { ignoreUnknownKeys = true }

        fun parseGitHubReleases(
            rawJson: String,
            installedVersion: String
        ): Pair<SourceUpdateStatus, List<ReleaseChangelogEntry>> {
            val dtos = jsonParser.decodeFromString<List<GitHubReleaseDto>>(rawJson)
                .filter { !it.draft && !it.prerelease }

            val entries = dtos.map { release ->
                val cleanVersion = normalizeVersion(release.tagName)
                val apkAsset = release.assets.firstOrNull {
                    it.name.endsWith("-release.apk", ignoreCase = true)
                } ?: release.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true)
                }
                val dateLabel = release.publishedAt?.take(10).orEmpty().ifBlank { "Unknown date" }
                val notes = release.body?.trim().orEmpty()
                    .ifBlank { "Release $cleanVersion published on GitHub." }
                val comparison = compareSemanticVersions(cleanVersion, installedVersion)

                ReleaseChangelogEntry(
                    source = UpdateSource.GITHUB,
                    versionName = cleanVersion,
                    releaseDate = dateLabel,
                    title = release.name?.takeIf { it.isNotBlank() } ?: "DuskWall v$cleanVersion",
                    changelog = notes,
                    actionUrl = release.htmlUrl.ifBlank { GITHUB_RELEASES_WEB_URL },
                    apkDownloadUrl = apkAsset?.browserDownloadUrl,
                    assetName = apkAsset?.name,
                    assetSizeBytes = apkAsset?.size?.takeIf { it > 0L },
                    isNewerThanInstalled = comparison > 0,
                    isInstalledVersion = comparison == 0
                )
            }

            val latest = entries.maxWithOrNull { a, b ->
                compareSemanticVersions(a.versionName, b.versionName)
            }
            val status = SourceUpdateStatus(
                source = UpdateSource.GITHUB,
                latestVersion = latest?.versionName,
                releaseDate = latest?.releaseDate,
                actionUrl = latest?.actionUrl ?: GITHUB_RELEASES_WEB_URL,
                apkDownloadUrl = latest?.apkDownloadUrl,
                assetName = latest?.assetName,
                hasUpdate = latest?.isNewerThanInstalled == true
            )
            return status to entries
        }

        fun parsePhonePeMarkdown(
            markdown: String,
            installedVersion: String
        ): Pair<SourceUpdateStatus, List<ReleaseChangelogEntry>> {
            val versionRegex = Regex("""(?im)^-\s*Version:\s*([^\r\n]+)""")
            val updatedRegex = Regex("""(?im)^-\s*Updated:\s*([^\r\n]+)""")
            val sizeRegex = Regex("""(?im)^-\s*Download size:\s*([^\r\n]+)""")

            val rawVersion = versionRegex.find(markdown)?.groupValues?.getOrNull(1)?.trim()
            val cleanVersion = rawVersion?.let(::normalizeVersion)?.takeIf { it.isNotBlank() }
            val updatedDate = updatedRegex.find(markdown)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                .ifBlank { "Listed on store" }
            val sizeText = sizeRegex.find(markdown)?.groupValues?.getOrNull(1)?.trim()

            // Extract "What's New" block if present in store listing text, otherwise short summary.
            val descriptionIdx = markdown.indexOf("## Description", ignoreCase = true)
            val bodyAfterDetails = if (descriptionIdx >= 0) {
                markdown.substring(descriptionIdx + "## Description".length)
            } else {
                markdown
            }
            val whatsNewIdx = bodyAfterDetails.indexOf("What's New", ignoreCase = true)
            val changelogBlock = if (whatsNewIdx >= 0) {
                bodyAfterDetails.substring(whatsNewIdx)
                    .lineSequence()
                    .take(14)
                    .map { it.removePrefix(">").trim() }
                    .filter { it.isNotBlank() }
                    .joinToString("\n")
            } else {
                buildString {
                    append("PhonePe Appstore listing")
                    if (!sizeText.isNullOrBlank()) append(" • Download size: $sizeText")
                }
            }

            if (cleanVersion == null) {
                return SourceUpdateStatus(
                    source = UpdateSource.PHONEPE_APPSTORE,
                    actionUrl = PHONEPE_APPSTORE_WEB_URL,
                    errorMessage = "Could not read PhonePe Appstore version."
                ) to emptyList()
            }

            val cmp = compareSemanticVersions(cleanVersion, installedVersion)
            val entry = ReleaseChangelogEntry(
                source = UpdateSource.PHONEPE_APPSTORE,
                versionName = cleanVersion,
                releaseDate = updatedDate,
                title = "PhonePe Appstore • v$cleanVersion",
                changelog = changelogBlock.ifBlank {
                    "Latest published build on PhonePe Appstore${if (!sizeText.isNullOrBlank()) " ($sizeText)" else ""}."
                },
                actionUrl = PHONEPE_APPSTORE_WEB_URL,
                isNewerThanInstalled = cmp > 0,
                isInstalledVersion = cmp == 0
            )
            val status = SourceUpdateStatus(
                source = UpdateSource.PHONEPE_APPSTORE,
                latestVersion = cleanVersion,
                releaseDate = updatedDate,
                actionUrl = PHONEPE_APPSTORE_WEB_URL,
                hasUpdate = cmp > 0
            )
            return status to listOf(entry)
        }

        fun normalizeVersion(version: String): String {
            return version.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .trim()
        }

        /**
         * Compares dotted numeric semantic versions (e.g., "2.0.1" > "2.0.0" > "1.0.0").
         */
        fun compareSemanticVersions(left: String, right: String): Int {
            val lParts = normalizeVersion(left).split('.').map { it.toIntOrNull() ?: 0 }
            val rParts = normalizeVersion(right).split('.').map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(lParts.size, rParts.size)
            for (i in 0 until maxLen) {
                val l = lParts.getOrElse(i) { 0 }
                val r = rParts.getOrElse(i) { 0 }
                if (l != r) return l.compareTo(r)
            }
            return 0
        }
    }
}
