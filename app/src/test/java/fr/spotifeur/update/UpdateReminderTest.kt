package fr.spotifeur.update

import org.junit.Assert.*
import org.junit.Test

class UpdateReminderTest {
    private val dismissedAt = 1_800_000_000_000L

    @Test fun firstOfferAndNewerReleaseAreImmediate() {
        assertTrue(UpdateReminder.isDue("v1.6.1", null, 0, dismissedAt))
        assertTrue(UpdateReminder.isDue("v1.6.2", "v1.6.1", dismissedAt, dismissedAt + 1))
    }

    @Test fun sameReleaseStaysDeferredUntilExactlyTwentyFourHours() {
        assertFalse(UpdateReminder.isDue("v1.6.1", "v1.6.1", dismissedAt, dismissedAt))
        assertFalse(UpdateReminder.isDue("1.6.1", "v1.6.1", dismissedAt, dismissedAt + UpdateReminder.DELAY_MS - 1))
        assertTrue(UpdateReminder.isDue("v1.6.1", "1.6.1", dismissedAt, dismissedAt + UpdateReminder.DELAY_MS))
        assertTrue(UpdateReminder.isDue("v1.6.1", "v1.6.1", dismissedAt, dismissedAt + 2 * UpdateReminder.DELAY_MS))
    }

    @Test fun clockCorrectionAndInvalidStoredTimestampDoNotBlockReminders() {
        assertTrue(UpdateReminder.isDue("v1.6.1", "v1.6.1", dismissedAt, dismissedAt - 1))
        assertTrue(UpdateReminder.isDue("v1.6.1", "v1.6.1", 0, dismissedAt))
    }

    @Test fun startupAutoCheckRespectsCooldownAndClockCorrections() {
        assertTrue(UpdateReminder.shouldAutoCheck(0L, dismissedAt))
        assertFalse(UpdateReminder.shouldAutoCheck(dismissedAt, dismissedAt + UpdateReminder.AUTO_CHECK_INTERVAL_MS - 1))
        assertTrue(UpdateReminder.shouldAutoCheck(dismissedAt, dismissedAt + UpdateReminder.AUTO_CHECK_INTERVAL_MS))
        assertTrue(UpdateReminder.shouldAutoCheck(dismissedAt, dismissedAt - 5000L))
    }

    @Test fun sessionDismissalDefersOptionalUpdatesButNeverMandatoryOnes() {
        val optional = GitHubRelease("v1.6.1", "", GitHubRelease.LATEST_PAGE, null, mandatory = false)
        val mandatory = optional.copy(mandatory = true)

        assertFalse(
            UpdateReminder.shouldOfferAutomatically(
                release = optional,
                dismissedTag = null,
                dismissedAt = 0L,
                sessionDismissedTag = "v1.6.1",
                nowMs = dismissedAt,
            ),
        )
        assertTrue(
            UpdateReminder.shouldOfferAutomatically(
                release = mandatory,
                dismissedTag = "v1.6.1",
                dismissedAt = dismissedAt,
                sessionDismissedTag = "v1.6.1",
                nowMs = dismissedAt + 1000L,
            ),
        )
    }
}
