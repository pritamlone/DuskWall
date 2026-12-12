package com.duskwall.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSetupStatusTest {

    @Test
    fun `summaryLabel and counts reflect completed checklist items`() {
        val none = AppSetupStatus()
        assertEquals(0, none.completedCount)
        assertEquals("0 of 4 Done", none.summaryLabel)
        assertFalse(none.allDone)

        val partial = AppSetupStatus(
            notificationsEnabled = true,
            unrestrictedBatteryEnabled = true,
            autoRevokeExempt = false,
            lockScreenCarouselReviewed = true
        )
        assertEquals(3, partial.completedCount)
        assertEquals("3 of 4 Done", partial.summaryLabel)
        assertFalse(partial.allDone)

        val complete = partial.copy(autoRevokeExempt = true)
        assertEquals(4, complete.completedCount)
        assertEquals("All Set", complete.summaryLabel)
        assertTrue(complete.allDone)
    }
}
