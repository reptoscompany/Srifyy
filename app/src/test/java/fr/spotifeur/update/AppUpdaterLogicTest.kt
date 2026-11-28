package fr.spotifeur.update

import org.junit.Assert.*
import org.junit.Test

class AppUpdaterLogicTest {
    private val trustedCerts = setOf("aa".repeat(32))

    @Test fun classifiesGitHubRateLimitsDistinctlyFromGenericNetworkErrors() {
        assertEquals(FailureReason.RATE_LIMITED, AppUpdater.classifyHttpFailure(429, "10", null))
        assertEquals(FailureReason.RATE_LIMITED, AppUpdater.classifyHttpFailure(403, "0", null))
        assertEquals(FailureReason.RATE_LIMITED, AppUpdater.classifyHttpFailure(403, "5", "60"))
        assertEquals(FailureReason.NETWORK, AppUpdater.classifyHttpFailure(403, "12", null))
        assertEquals(FailureReason.NETWORK, AppUpdater.classifyHttpFailure(500, null, null))
    }

    @Test fun acceptsMatchingArchiveAndRejectsIdentityDowngradeOrSignatureMismatch() {
        assertNull(
            AppUpdater.shouldAcceptArchive(
                archivePackage = "fr.spotifeur",
                archiveVersionCode = 24L,
                archiveVersionName = "1.6.1",
                expectedPackage = "fr.spotifeur",
                installedVersionCode = 23L,
                releaseTag = "v1.6.1",
                expectedVersionCode = 24L,
                archiveCerts = trustedCerts,
                installedCerts = trustedCerts,
            ),
        )

        assertEquals(
            FailureReason.VERIFICATION_FAILED,
            AppUpdater.shouldAcceptArchive(
                archivePackage = "com.example.spoof",
                archiveVersionCode = 24L,
                archiveVersionName = "1.6.1",
                expectedPackage = "fr.spotifeur",
                installedVersionCode = 23L,
                releaseTag = "v1.6.1",
                expectedVersionCode = 24L,
                archiveCerts = trustedCerts,
                installedCerts = trustedCerts,
            ),
        )

        assertEquals(
            FailureReason.VERIFICATION_FAILED,
            AppUpdater.shouldAcceptArchive(
                archivePackage = "fr.spotifeur",
                archiveVersionCode = 23L,
                archiveVersionName = "1.6.1",
                expectedPackage = "fr.spotifeur",
                installedVersionCode = 23L,
                releaseTag = "v1.6.1",
                expectedVersionCode = null,
                archiveCerts = trustedCerts,
                installedCerts = trustedCerts,
            ),
        )

        assertEquals(
            FailureReason.VERIFICATION_FAILED,
            AppUpdater.shouldAcceptArchive(
                archivePackage = "fr.spotifeur",
                archiveVersionCode = 25L,
                archiveVersionName = "1.6.1",
                expectedPackage = "fr.spotifeur",
                installedVersionCode = 23L,
                releaseTag = "v1.6.1",
                expectedVersionCode = 24L,
                archiveCerts = trustedCerts,
                installedCerts = trustedCerts,
            ),
        )

        assertEquals(
            FailureReason.VERIFICATION_FAILED,
            AppUpdater.shouldAcceptArchive(
                archivePackage = "fr.spotifeur",
                archiveVersionCode = 24L,
                archiveVersionName = "1.6.2",
                expectedPackage = "fr.spotifeur",
                installedVersionCode = 23L,
                releaseTag = "v1.6.1",
                expectedVersionCode = 24L,
                archiveCerts = trustedCerts,
                installedCerts = trustedCerts,
            ),
        )

        assertEquals(
            FailureReason.VERIFICATION_FAILED,
            AppUpdater.shouldAcceptArchive(
                archivePackage = "fr.spotifeur",
                archiveVersionCode = 24L,
                archiveVersionName = "1.6.1",
                expectedPackage = "fr.spotifeur",
                installedVersionCode = 23L,
                releaseTag = "v1.6.1",
                expectedVersionCode = 24L,
                archiveCerts = setOf("bb".repeat(32)),
                installedCerts = trustedCerts,
            ),
        )
    }
}
