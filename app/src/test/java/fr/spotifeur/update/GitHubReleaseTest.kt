package fr.spotifeur.update

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class GitHubReleaseTest {
    @Test fun comparesVersionsNumericallyAndPadsMissingComponents() {
        assertTrue(Version.parse("v1.10.0")!! > Version.parse("1.9.9")!!)
        assertTrue(Version.parse("v2")!! > Version.parse("1.99.99")!!)
        assertEquals(0, Version.parse("1.2.0")!!.compareTo(Version.parse("1.2")!!))
        assertEquals(Version.parse("1.2.0"), Version.parse("1.2"))
        assertTrue(Version.parse("1.2.2")!! < Version.parse("1.2.3")!!)
        listOf("", "v", "1.2-beta", "1..2", "-1.2", "1.2.999999999999999999999999").forEach {
            assertNull(it, Version.parse(it))
        }
    }

    @Test fun selectsSrifyyReleaseApkMetadataAndChecksumSidecar() {
        val digest = "ab".repeat(32)
        val apk = asset("SRIFYY-v1.6.1.apk").put("digest", "sha256:$digest")
        val checksum = asset("SRIFYY-v1.6.1.apk.sha256")
        val metadata = asset("srifyy-release.json")
        val release = GitHubRelease.parse(release(apk, checksum, metadata).toString())!!

        assertEquals("SRIFYY-v1.6.1.apk", release.apk!!.name)
        assertEquals(digest, release.apk!!.sha256)
        assertEquals(
            "https://github.com/reptoscompany/Srifyy/releases/download/v1.6.1/SRIFYY-v1.6.1.apk.sha256",
            release.checksumUrl,
        )
        assertEquals(
            "https://github.com/reptoscompany/Srifyy/releases/download/v1.6.1/srifyy-release.json",
            release.metadataUrl,
        )
        assertEquals("## Added\n- Updates", release.notes)
    }

    @Test fun excludesDraftsPrereleasesAndInvalidVersions() {
        assertNull(GitHubRelease.parse(release().put("draft", true).toString()))
        assertNull(GitHubRelease.parse(release().put("prerelease", true).toString()))
        assertNull(GitHubRelease.parse(release().put("tag_name", "v1.6.1-rc1").toString()))
        assertNull(GitHubRelease.parse("not-json"))
    }

    @Test fun neverDownloadsFromAnotherRepositoryOrUntrustedUrl() {
        listOf(
            "http://github.com/reptoscompany/Srifyy/releases/download/v1.6.1/SRIFYY-v1.6.1.apk",
            "https://github.com.evil.test/reptoscompany/Srifyy/releases/download/v1.6.1/SRIFYY-v1.6.1.apk",
            "https://github.com/attacker/Srifyy/releases/download/v1.6.1/SRIFYY-v1.6.1.apk",
            "https://github.com/reptoscompany/Srifyy-other/releases/download/v1.6.1/SRIFYY-v1.6.1.apk",
            "https://github.com:444/reptoscompany/Srifyy/releases/download/v1.6.1/SRIFYY-v1.6.1.apk",
        ).forEach { url ->
            val parsed = GitHubRelease.parse(release(asset("SRIFYY-v1.6.1.apk").put("browser_download_url", url)).toString())!!
            assertNull(url, parsed.apk)
        }
    }

    @Test fun rejectsBadDigestsAndDoesNotGuessBetweenAlternativeBuilds() {
        assertNull(GitHubRelease.parse(release(asset("SRIFYY-v1.6.1.apk").put("digest", "sha256:abc")).toString())!!.apk)
        assertNull(GitHubRelease.parse(release(asset("arm.apk"), asset("x86.apk")).toString())!!.apk)
        assertEquals(
            "SRIFYY-v1.6.1.apk",
            GitHubRelease.parse(release(asset("arm.apk"), asset("SRIFYY-v1.6.1.apk")).toString())!!.apk!!.name,
        )
        assertEquals(
            "custom-signed-release.apk",
            GitHubRelease.parse(release(asset("app-debug.apk"), asset("custom-signed-release.apk")).toString())!!.apk!!.name,
        )
        assertEquals(
            "SRIFYY-universal.apk",
            GitHubRelease.parse(release(asset("SRIFYY-arm64.apk"), asset("SRIFYY-universal.apk")).toString())!!.apk!!.name,
        )
        assertNull(GitHubRelease.parse(release(asset("SRIFYY-v1.6.1.apk").put("state", "new")).toString())!!.apk)
        assertNull(GitHubRelease.parse(release(asset("SRIFYY-v1.6.1.zip")).toString())!!.apk)
    }

    @Test fun missingApkKeepsReleasePageAvailable() {
        val release = GitHubRelease.parse(release().put("html_url", "https://evil.test/").toString())!!
        assertNull(release.apk)
        assertEquals(GitHubRelease.LATEST_PAGE, release.page)
    }

    @Test fun parsesAndCrossValidatesReleaseMetadataAndMandatoryFlag() {
        val digest = "cd".repeat(32)
        val rawRelease = GitHubRelease.parse(release(asset("SRIFYY-v1.6.1.apk")).toString())!!
        val metaJson = JSONObject()
            .put("versionName", "1.6.1")
            .put("versionCode", 24)
            .put("tag", "v1.6.1")
            .put("apkAssetName", "SRIFYY-v1.6.1.apk")
            .put("apkDownloadUrl", "https://github.com/reptoscompany/Srifyy/releases/download/v1.6.1/SRIFYY-v1.6.1.apk")
            .put("sha256", digest)
            .put("releaseNotes", "Bug fixes")
            .put("mandatory", true)
            .toString()

        val metadata = ReleaseMetadata.parse(metaJson)!!
        val merged = rawRelease.mergeMetadata(metadata)!!
        assertEquals(24L, merged.versionCode)
        assertTrue(merged.mandatory)
        assertEquals(digest, merged.apk!!.sha256)
        assertEquals("## Added\n- Updates", merged.notes)

        val mismatchTag = ReleaseMetadata.parse(
            JSONObject(metaJson).put("versionName", "1.6.2").put("tag", "v1.6.2").toString(),
        )!!
        assertNull(rawRelease.mergeMetadata(mismatchTag))

        val mismatchAsset = ReleaseMetadata.parse(
            JSONObject(metaJson).put("apkAssetName", "Other.apk").toString(),
        )!!
        assertNull(rawRelease.mergeMetadata(mismatchAsset))

        val untrustedUrl = JSONObject(metaJson)
            .put("apkDownloadUrl", "https://evil.example/SRIFYY-v1.6.1.apk")
            .toString()
        assertNull(ReleaseMetadata.parse(untrustedUrl))
    }

    @Test fun parsesSha256SidecarsAndEnforcesNoDowngrades() {
        val hash = "ef".repeat(32)
        assertEquals(hash, Sha256Checksum.parse("$hash  SRIFYY-v1.6.1.apk\n", "SRIFYY-v1.6.1.apk"))
        assertEquals(hash, Sha256Checksum.parse("${hash.uppercase()} *dist/SRIFYY-v1.6.1.apk", "SRIFYY-v1.6.1.apk"))
        assertEquals(hash, Sha256Checksum.parse(hash, "SRIFYY-v1.6.1.apk"))
        assertNull(Sha256Checksum.parse("$hash  wrong.apk", "SRIFYY-v1.6.1.apk"))
        assertNull(Sha256Checksum.parse("not-a-hash", "SRIFYY-v1.6.1.apk"))

        val newer = GitHubRelease("v1.6.1", "", GitHubRelease.LATEST_PAGE, null, versionCode = 24L)
        assertTrue(GitHubRelease.isUpdateEligible(newer, "1.6.0", 23L))
        assertFalse(GitHubRelease.isUpdateEligible(newer.copy(versionCode = 23L), "1.6.0", 23L))
        assertFalse(GitHubRelease.isUpdateEligible(newer.copy(tag = "v1.6.0"), "1.6.0", 23L))
        assertFalse(GitHubRelease.isUpdateEligible(newer.copy(tag = "v1.5.9"), "1.6.0", 23L))
    }

    private fun release(vararg assets: JSONObject) = JSONObject().put("tag_name", "v1.6.1")
        .put("name", "SRIFYY v1.6.1")
        .put("body", "## Added\n- Updates").put("draft", false).put("prerelease", false)
        .put("html_url", "https://github.com/reptoscompany/Srifyy/releases/tag/v1.6.1")
        .put("assets", JSONArray(assets.toList()))

    private fun asset(name: String) = JSONObject().put("name", name).put("size", 12345)
        .put("browser_download_url", "https://github.com/reptoscompany/Srifyy/releases/download/v1.6.1/$name")
}
