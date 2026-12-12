package com.duskwall.app.domain.model

data class AppSetupStatus(
    val notificationsEnabled: Boolean = false,
    val unrestrictedBatteryEnabled: Boolean = false,
    val autoRevokeExempt: Boolean = false,
    val autoRevokeSupported: Boolean = true,
    val lockScreenCarouselReviewed: Boolean = false
) {
    val completedCount: Int
        get() = listOf(
            notificationsEnabled,
            unrestrictedBatteryEnabled,
            autoRevokeExempt,
            lockScreenCarouselReviewed
        ).count { it }

    val totalCount: Int
        get() = 4

    val allDone: Boolean
        get() = completedCount == totalCount

    val summaryLabel: String
        get() = if (allDone) "All Set" else "$completedCount of $totalCount Done"
}
