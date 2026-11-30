package fr.spotifeur.update

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject

internal sealed interface ReleaseInspectionResult {
    data class Valid(val release: GitHubRelease) : ReleaseInspectionResult
    data class IgnoredUnstable(val tag: String, val draft: Boolean, val prerelease: Boolean) : ReleaseInspectionResult
    data class Invalid(val reason: String) : ReleaseInspectionResult
}

internal data class GitHubRelease(
    val tag: String,
    val notes: String,
    val page: String,
    val apk: ReleaseApk?,
    val title: String = "",
    val metadataUrl: String? = null,
    val checksumUrl: String? = null,
    val versionCode: Long? = null,
    val mandatory: Boolean = false,
    val publishedAt: String = "",
    val versionName: String = Version.parse(tag)?.toString()
        ?: tag.trim().removePrefix("v").removePrefix("V"),
) {
    fun withResolvedSha256(sha256: String): GitHubRelease {
        val currentApk = apk ?: return this
        return copy(apk = currentApk.copy(sha256 = sha256.lowercase()))
    }

    fun mergeMetadata(metadata: ReleaseMetadata): GitHubRelease? {
        val releaseVersion = Version.parse(tag) ?: return null
        val metadataVersion = Version.parse(metadata.tag) ?: return null
        if (releaseVersion.compareTo(metadataVersion) != 0) return null

        val mergedApk = if (apk != null) {
            if (!metadata.apkAssetName.equals(apk.name, ignoreCase = true)) return null
            if (metadata.apkDownloadUrl != null && !metadata.apkDownloadUrl.equals(apk.url, ignoreCase = true)) return null
            if (apk.sha256 != null && metadata.sha256 != null && apk.sha256 != metadata.sha256) return null
            apk.copy(sha256 = apk.sha256 ?: metadata.sha256)
        } else {
            null
        }

        return copy(
            apk = mergedApk,
            notes = notes.ifBlank { metadata.releaseNotes.orEmpty() },
            versionCode = metadata.versionCode,
            mandatory = metadata.mandatory,
            versionName = metadata.versionName,
        )
    }

    companion object {
        const val REPOSITORY = "reptoscompany/Srifyy"
        const val LATEST_PAGE = "https://github.com/$REPOSITORY/releases/latest"
        const val RELEASES_PAGE = "https://github.com/$REPOSITORY/releases"
        const val API = "https://api.github.com/repos/$REPOSITORY/releases"
        const val LATEST_API = "$API/latest"

        private val METADATA_ASSET_NAMES = setOf(
            "srifyy-release.json",
            "release-metadata.json",
            "metadata.json",
        )
        private val SHA256_HEX = Regex("^[0-9a-fA-F]{64}$")
        private val BODY_VERSION_CODE_PATTERN = Regex(
            "(?im)(?:versionCode|version_code)\\s*[:=]\\s*([0-9]{1,9})\\b",
        )

        fun inspect(json: String, trustedRepoOnly: Boolean = true): ReleaseInspectionResult {
            val root = runCatching { JSONObject(json) }.getOrNull()
                ?: return ReleaseInspectionResult.Invalid("Malformed JSON release payload")
            val tag = root.optString("tag_name").trim()
            val isDraft = root.optBoolean("draft", false)
            val isPrerelease = root.optBoolean("prerelease", false)
            if (isDraft || isPrerelease) {
                return ReleaseInspectionResult.IgnoredUnstable(tag = tag, draft = isDraft, prerelease = isPrerelease)
            }
            if (tag.isEmpty()) {
                return ReleaseInspectionResult.Invalid("Missing tag_name in GitHub release response")
            }
            val version = Version.parse(tag)
                ?: return ReleaseInspectionResult.Invalid("Unsupported release tag version format: $tag")

            val htmlUrl = root.optString("html_url")
            val page = if (!trustedRepoOnly && htmlUrl.startsWith("http")) {
                htmlUrl
            } else {
                htmlUrl.takeIf { isRepositoryUrl(it, "/releases/tag/") } ?: LATEST_PAGE
            }
            val assets = root.optJSONArray("assets")

            val apks = mutableListOf<ReleaseApk>()
            val checksums = mutableListOf<Pair<String, String>>()
            var metadataUrl: String? = null

            for (index in 0 until (assets?.length() ?: 0)) {
                val asset = assets?.optJSONObject(index) ?: continue
                val name = asset.optString("name").trim()
                val url = asset.optString("browser_download_url").trim()
                if (name.isEmpty() || url.isEmpty()) continue
                if (trustedRepoOnly && !isRepositoryUrl(url, "/releases/download/")) continue
                if (asset.optString("state", "uploaded") != "uploaded") continue

                when {
                    name.endsWith(".apk", ignoreCase = true) -> {
                        val digest = asset.optString("digest").takeUnless { it.isBlank() || it == "null" }
                        if (digest != null) {
                            val rawHash = digest.removePrefix("sha256:").takeIf { digest.startsWith("sha256:") }
                            if (rawHash == null || !rawHash.matches(SHA256_HEX)) continue
                        }
                        apks += ReleaseApk(
                            name = name,
                            url = url,
                            bytes = asset.optLong("size", -1),
                            sha256 = digest?.substringAfter(':')?.lowercase(),
                        )
                    }
                    name.endsWith(".sha256", ignoreCase = true) -> checksums += name to url
                    name.lowercase() in METADATA_ASSET_NAMES && metadataUrl == null -> metadataUrl = url
                }
            }

            val apk = selectBestApkAsset(apks, version)
            val checksumUrl = if (apk != null) {
                checksums.firstOrNull { it.first.equals("${apk.name}.sha256", ignoreCase = true) }?.second
                    ?: checksums.singleOrNull()?.second
            } else {
                null
            }
            val notes = root.optString("body").takeUnless { it == "null" }.orEmpty()
            val bodyVersionCode = BODY_VERSION_CODE_PATTERN.find(notes)
                ?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }

            return ReleaseInspectionResult.Valid(
                GitHubRelease(
                    tag = tag,
                    notes = notes,
                    page = page,
                    apk = apk,
                    title = root.optString("name").takeUnless { it == "null" }.orEmpty(),
                    metadataUrl = metadataUrl,
                    checksumUrl = checksumUrl,
                    versionCode = bodyVersionCode,
                    publishedAt = root.optString("published_at").takeUnless { it == "null" }.orEmpty(),
                    versionName = version.toString(),
                )
            )
        }

        internal fun selectBestApkAsset(apks: List<ReleaseApk>, version: Version): ReleaseApk? {
            if (apks.isEmpty()) return null
            val expected = "SRIFYY-v$version.apk"
            apks.singleOrNull { it.name.equals(expected, ignoreCase = true) }?.let { return it }

            val releaseCandidates = apks.filterNot { asset ->
                val lower = asset.name.lowercase()
                lower.contains("-debug") || lower.contains("_debug") || lower.contains("androidtest")
            }
            if (releaseCandidates.size == 1) return releaseCandidates.first()

            val universalCandidates = releaseCandidates.filter { it.name.contains("universal", ignoreCase = true) }
            if (universalCandidates.size == 1) return universalCandidates.first()

            return apks.singleOrNull()
        }

        fun parse(json: String): GitHubRelease? =
            (inspect(json, trustedRepoOnly = true) as? ReleaseInspectionResult.Valid)?.release

        fun isUpdateEligible(
            release: GitHubRelease,
            installedVersionName: String,
            installedVersionCode: Long,
        ): Boolean {
            val candidateVersion = Version.parse(release.tag) ?: return false
            val installedVersion = Version.parse(installedVersionName) ?: return false
            if (candidateVersion <= installedVersion) return false
            val remoteCode = release.versionCode
            if (remoteCode != null && remoteCode <= installedVersionCode) return false
            return true
        }

        internal fun isRepositoryUrl(raw: String, suffix: String): Boolean {
            val url = raw.toHttpUrlOrNull() ?: return false
            return url.isHttps &&
                url.host.equals("github.com", ignoreCase = true) &&
                url.port == 443 &&
                url.encodedPath.startsWith("/$REPOSITORY$suffix", ignoreCase = true)
        }
    }
}

internal data class ReleaseMetadata(
    val versionName: String,
    val versionCode: Long?,
    val tag: String,
    val apkAssetName: String,
    val apkDownloadUrl: String?,
    val sha256: String?,
    val releaseNotes: String?,
    val mandatory: Boolean = false,
) {
    companion object {
        private val SHA256_HEX = Regex("^[0-9a-fA-F]{64}$")

        fun parse(json: String): ReleaseMetadata? {
            val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
            val versionName = root.optString("versionName").trim()
            val parsedName = Version.parse(versionName) ?: return null
            val tag = root.optString("tag").trim().ifBlank { "v$parsedName" }
            val parsedTag = Version.parse(tag) ?: return null
            if (parsedName.compareTo(parsedTag) != 0) return null

            val versionCode = if (root.has("versionCode") && !root.isNull("versionCode")) {
                val parsed = root.optLong("versionCode", -1L)
                if (parsed <= 0L) return null
                parsed
            } else {
                null
            }

            val apkAssetName = (root.optString("apkAssetName").takeIf { it.isNotBlank() && it != "null" }
                ?: root.optString("apkName").takeIf { it.isNotBlank() && it != "null" })
                ?.trim()
                ?: return null
            if (!apkAssetName.endsWith(".apk", ignoreCase = true) || apkAssetName.contains('/') || apkAssetName.contains('\\')) {
                return null
            }

            val rawDownloadUrl = (root.optString("apkDownloadUrl").takeIf { it.isNotBlank() && it != "null" }
                ?: root.optString("downloadUrl").takeIf { it.isNotBlank() && it != "null" })
                ?.trim()
            if (rawDownloadUrl != null && !GitHubRelease.isRepositoryUrl(rawDownloadUrl, "/releases/download/")) {
                return null
            }

            val rawSha256 = root.optString("sha256").takeIf { it.isNotBlank() && it != "null" }?.trim()
            val normalizedSha256 = if (rawSha256 != null) {
                val stripped = rawSha256.removePrefix("sha256:").trim()
                if (!stripped.matches(SHA256_HEX)) return null
                stripped.lowercase()
            } else {
                null
            }

            val releaseNotes = (root.optString("releaseNotes").takeUnless { it == "null" || it.isBlank() }
                ?: root.optString("notes").takeUnless { it == "null" || it.isBlank() })

            return ReleaseMetadata(
                versionName = versionName,
                versionCode = versionCode,
                tag = tag,
                apkAssetName = apkAssetName,
                apkDownloadUrl = rawDownloadUrl,
                sha256 = normalizedSha256,
                releaseNotes = releaseNotes,
                mandatory = root.optBoolean("mandatory", false),
            )
        }
    }
}

internal object Sha256Checksum {
    private val LINE_PATTERN = Regex("^([0-9a-fA-F]{64})(?:\\s+\\*?(.+))?$")

    fun parse(content: String, expectedAssetName: String? = null): String? {
        val firstLine = content.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: return null
        val match = LINE_PATTERN.matchEntire(firstLine) ?: return null
        val hash = match.groupValues[1].lowercase()
        val fileName = match.groupValues.getOrNull(2)?.trim()?.takeIf { it.isNotEmpty() }
        if (fileName != null && expectedAssetName != null) {
            val normalizedFile = fileName.substringAfterLast('/').substringAfterLast('\\')
            if (!normalizedFile.equals(expectedAssetName, ignoreCase = true)) return null
        }
        return hash
    }
}

internal data class ReleaseApk(val name: String, val url: String, val bytes: Long, val sha256: String?)

/** Numeric release tags only; prereleases are deliberately outside the stable channel. */
internal class Version private constructor(private val parts: List<Long>) : Comparable<Version> {
    override fun compareTo(other: Version): Int {
        for (index in 0 until maxOf(parts.size, other.parts.size)) {
            val comparison = (parts.getOrNull(index) ?: 0).compareTo(other.parts.getOrNull(index) ?: 0)
            if (comparison != 0) return comparison
        }
        return 0
    }

    override fun equals(other: Any?): Boolean = other is Version && compareTo(other) == 0

    override fun hashCode(): Int = parts.dropLastWhile { it == 0L }.hashCode()

    override fun toString() = parts.joinToString(".")

    companion object {
        fun parse(value: String): Version? {
            val normalized = value.trim().removePrefix("v").removePrefix("V")
            if (!normalized.matches(Regex("[0-9]+(\\.[0-9]+)*"))) return null
            val parts = normalized.split('.').map { it.toLongOrNull() ?: return null }
            return Version(parts)
        }
    }
}
