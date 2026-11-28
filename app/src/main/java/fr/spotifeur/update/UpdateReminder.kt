package fr.spotifeur.update

/** A dismissal defers automatic reminders for an optional version for 24 hours. */
internal object UpdateReminder {
    const val DELAY_MS = 24L * 60 * 60 * 1000
    const val AUTO_CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000

    fun isDue(tag: String, dismissedTag: String?, dismissedAt: Long, now: Long): Boolean {
        val release = Version.parse(tag)
        val dismissed = dismissedTag?.let(Version::parse)
        if (release == null || dismissed == null || release.compareTo(dismissed) != 0) return true
        // A clock correction must not defer an update indefinitely.
        if (dismissedAt <= 0 || now < dismissedAt) return true
        return now - dismissedAt >= DELAY_MS
    }

    fun shouldAutoCheck(
        lastCheckedAtMs: Long,
        nowMs: Long,
        intervalMs: Long = AUTO_CHECK_INTERVAL_MS,
    ): Boolean {
        if (lastCheckedAtMs <= 0L || nowMs < lastCheckedAtMs) return true
        return nowMs - lastCheckedAtMs >= intervalMs
    }

    fun shouldOfferAutomatically(
        release: GitHubRelease,
        dismissedTag: String?,
        dismissedAt: Long,
        sessionDismissedTag: String?,
        nowMs: Long,
    ): Boolean {
        if (release.mandatory) return true
        val candidate = Version.parse(release.tag) ?: return false
        val sessionDismissed = sessionDismissedTag?.let(Version::parse)
        if (sessionDismissed != null && candidate.compareTo(sessionDismissed) == 0) return false
        return isDue(release.tag, dismissedTag, dismissedAt, nowMs)
    }
}
