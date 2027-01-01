package com.duskwall.app.domain.model

enum class UpdateSource(val label: String) {
    GITHUB("GitHub"),
    PHONEPE_APPSTORE("PhonePe Appstore")
}

data class ReleaseChangelogEntry(
    val source: UpdateSource,
    val versionName: String,
    val releaseDate: String,
    val title: String,
    val changelog: String,
    val actionUrl: String,
    val apkDownloadUrl: String? = null,
    val assetName: String? = null,
    val assetSizeBytes: Long? = null,
    val isNewerThanInstalled: Boolean = false,
    val isInstalledVersion: Boolean = false
)

data class SourceUpdateStatus(
    val source: UpdateSource,
    val latestVersion: String? = null,
    val releaseDate: String? = null,
    val actionUrl: String? = null,
    val apkDownloadUrl: String? = null,
    val assetName: String? = null,
    val hasUpdate: Boolean = false,
    val errorMessage: String? = null
)

data class UpdateCheckSummary(
    val installedVersion: String,
    val checkedAtEpochMs: Long,
    val githubStatus: SourceUpdateStatus? = null,
    val phonePeStatus: SourceUpdateStatus? = null,
    val changelogs: List<ReleaseChangelogEntry> = emptyList()
) {
    val hasAnyUpdate: Boolean
        get() = githubStatus?.hasUpdate == true || phonePeStatus?.hasUpdate == true

    val bestUpdateSource: UpdateSource?
        get() = when {
            githubStatus?.hasUpdate == true -> UpdateSource.GITHUB
            phonePeStatus?.hasUpdate == true -> UpdateSource.PHONEPE_APPSTORE
            else -> null
        }
}
