package fr.spotifeur.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.pm.PackageInfoCompat
import fr.spotifeur.BuildConfig
import fr.spotifeur.data.NetworkMonitor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.coroutineContext

internal enum class FailureReason {
    OFFLINE,
    RATE_LIMITED,
    NETWORK,
    INVALID_RELEASE,
    CHECKSUM_MISMATCH,
    VERIFICATION_FAILED,
    INSTALLER_FAILED,
    UNKNOWN,
}

internal enum class CheckOutcome {
    NEVER,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    FAILED,
    RATE_LIMITED,
    OFFLINE,
}

internal data class UpdateSummary(
    val lastCheckedAtMs: Long = 0L,
    val outcome: CheckOutcome = CheckOutcome.NEVER,
    val latestRelease: GitHubRelease? = null,
    val errorReason: FailureReason? = null,
)

internal sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Current : UpdateState
    data class Available(val release: GitHubRelease) : UpdateState
    data class Downloading(val release: GitHubRelease, val done: Long, val total: Long) : UpdateState
    data class Ready(
        val release: GitHubRelease,
        val file: File,
        val installCancelled: Boolean = false,
    ) : UpdateState
    data class Failed(
        val release: GitHubRelease? = null,
        val reason: FailureReason = FailureReason.UNKNOWN,
    ) : UpdateState
    data class Notes(val release: GitHubRelease) : UpdateState
}

private class UpdateCheckException(
    val reason: FailureReason,
    message: String,
) : IOException(message)

/** Independent of the player and Spotify credentials; one operation per application process. */
internal class AppUpdater private constructor(context: Context) {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followSslRedirects(false)
        .build()
    private val mutable = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state = mutable.asStateFlow()
    private val preferences = app.getSharedPreferences("app_updates", Context.MODE_PRIVATE)
    private val summaryMutable = MutableStateFlow(loadCachedSummary())
    val summary = summaryMutable.asStateFlow()

    private var job: Job? = null
    private val activeCall = AtomicReference<Call?>()
    @Volatile private var sessionDismissedTag: String? = null
    @Volatile private var launchChecked: Boolean = false
    private val directory get() = File(app.cacheDir, "updates").apply { mkdirs() }

    init {
        cleanObsoleteUpdates()
    }

    /** Runs once when the app opens: checks GitHub without auto-downloading or auto-installing. */
    fun checkOnOpen() {
        val firstOpenCheck = !launchChecked
        launchChecked = true
        check(manual = false, onAppOpen = firstOpenCheck)
    }

    fun check(manual: Boolean = false, onAppOpen: Boolean = false) {
        if (job?.isActive == true || (!manual && mutable.value != UpdateState.Idle)) return
        val now = System.currentTimeMillis()
        val needsUpgradeNotes = preferences.getString(KEY_SEEN_VERSION, null).let {
            it != null && it != BuildConfig.VERSION_NAME
        }
        if (!manual && !onAppOpen && !needsUpgradeNotes && !UpdateReminder.shouldAutoCheck(summaryMutable.value.lastCheckedAtMs, now)) {
            return
        }
        if (!NetworkMonitor.online.value) {
            if (manual) {
                summaryMutable.value = summaryMutable.value.copy(
                    outcome = CheckOutcome.OFFLINE,
                    errorReason = FailureReason.OFFLINE,
                )
                mutable.value = UpdateState.Failed(reason = FailureReason.OFFLINE)
            }
            return
        }

        val previousSummary = summaryMutable.value
        summaryMutable.value = previousSummary.copy(outcome = CheckOutcome.CHECKING, errorReason = null)
        if (manual) mutable.value = UpdateState.Checking

        job = scope.launch {
            try {
                val release = withContext(Dispatchers.IO) { fetchLatestRelease() }
                val checkedAt = System.currentTimeMillis()
                val installedVersion = Version.parse(BuildConfig.VERSION_NAME)
                val installedCode = installedVersionCode()

                if (release != null && installedVersion != null &&
                    GitHubRelease.isUpdateEligible(release, BuildConfig.VERSION_NAME, installedCode)
                ) {
                    summaryMutable.value = UpdateSummary(
                        lastCheckedAtMs = checkedAt,
                        outcome = CheckOutcome.UPDATE_AVAILABLE,
                        latestRelease = release,
                        errorReason = null,
                    )
                    val due = if (onAppOpen) {
                        sessionDismissedTag != release.tag
                    } else {
                        UpdateReminder.shouldOfferAutomatically(
                            release = release,
                            dismissedTag = preferences.getString(KEY_DISMISSED_VERSION, null),
                            dismissedAt = preferences.getLong(KEY_DISMISSED_AT, 0L),
                            sessionDismissedTag = sessionDismissedTag,
                            nowMs = checkedAt,
                        )
                    }
                    if (manual || due) {
                        mutable.value = UpdateState.Available(release)
                    } else {
                        showNotesAfterUpgrade()
                    }
                } else {
                    cleanObsoleteUpdates()
                    summaryMutable.value = UpdateSummary(
                        lastCheckedAtMs = checkedAt,
                        outcome = CheckOutcome.UP_TO_DATE,
                        latestRelease = release,
                        errorReason = null,
                    )
                    if (manual) {
                        mutable.value = UpdateState.Current
                    } else {
                        showNotesAfterUpgrade()
                    }
                }
            } catch (cancelled: CancellationException) {
                if (summaryMutable.value.outcome == CheckOutcome.CHECKING) {
                    summaryMutable.value = previousSummary
                }
                throw cancelled
            } catch (error: Exception) {
                val reason = (error as? UpdateCheckException)?.reason ?: FailureReason.NETWORK
                val outcome = if (reason == FailureReason.RATE_LIMITED) CheckOutcome.RATE_LIMITED else CheckOutcome.FAILED
                summaryMutable.value = previousSummary.copy(
                    lastCheckedAtMs = if (previousSummary.lastCheckedAtMs > 0L) previousSummary.lastCheckedAtMs else System.currentTimeMillis(),
                    outcome = outcome,
                    errorReason = reason,
                )
                if (manual) {
                    mutable.value = UpdateState.Failed(reason = reason)
                }
            }
        }
    }

    fun openCachedUpdate() {
        val candidate = summaryMutable.value.latestRelease ?: return
        val installedCode = installedVersionCode()
        if (GitHubRelease.isUpdateEligible(candidate, BuildConfig.VERSION_NAME, installedCode)) {
            mutable.value = UpdateState.Available(candidate)
        }
    }

    private suspend fun showNotesAfterUpgrade() {
        val previous = preferences.getString(KEY_SEEN_VERSION, null)
        if (previous == null || previous == BuildConfig.VERSION_NAME) {
            preferences.edit().putString(KEY_SEEN_VERSION, BuildConfig.VERSION_NAME).apply()
            return
        }
        val installed = runCatching {
            withContext(Dispatchers.IO) { fetchRelease("${GitHubRelease.API}/tags/v${BuildConfig.VERSION_NAME}")?.first }
        }.getOrNull()
        preferences.edit().putString(KEY_SEEN_VERSION, BuildConfig.VERSION_NAME).apply()
        if (installed != null && installed.notes.isNotBlank()) {
            mutable.value = UpdateState.Notes(installed)
        }
    }

    private fun fetchLatestRelease(): GitHubRelease? {
        val fetched = fetchRelease(GitHubRelease.LATEST_API) ?: return null
        val (release, rawReleaseJson) = fetched
        var resolved = release
        var rawMetadataJson: String? = null
        val metadataUrl = release.metadataUrl
        if (metadataUrl != null) {
            val metadataBytes = fetchTextAsset(metadataUrl, MAX_METADATA_BYTES)
            val metadata = ReleaseMetadata.parse(metadataBytes)
                ?: throw UpdateCheckException(FailureReason.INVALID_RELEASE, "Invalid release metadata")
            resolved = release.mergeMetadata(metadata)
                ?: throw UpdateCheckException(FailureReason.INVALID_RELEASE, "Mismatched release metadata")
            rawMetadataJson = metadataBytes
        }
        cacheReleasePayload(rawReleaseJson, rawMetadataJson)
        return resolved
    }

    private fun fetchRelease(url: String): Pair<GitHubRelease, String>? {
        val call = client.newCall(
            request(url)
                .header("Accept", "application/vnd.github+json")
                .build(),
        )
        activeCall.set(call)
        try {
            call.execute().use { response ->
                if (response.code == 404) return null
                if (!response.isSuccessful) {
                    val reason = classifyHttpFailure(
                        code = response.code,
                        rateLimitRemaining = response.header("X-RateLimit-Remaining"),
                        retryAfter = response.header("Retry-After"),
                    )
                    throw UpdateCheckException(reason, "Release request failed with HTTP ${response.code}")
                }
                val body = response.body ?: throw UpdateCheckException(FailureReason.INVALID_RELEASE, "Missing release body")
                val json = readBoundedUtf8(body.byteStream(), body.contentLength(), MAX_RELEASE_BYTES)
                val parsed = GitHubRelease.parse(json)
                    ?: throw UpdateCheckException(FailureReason.INVALID_RELEASE, "Unsupported release payload")
                return parsed to json
            }
        } finally {
            activeCall.compareAndSet(call, null)
        }
    }

    private fun fetchTextAsset(url: String, maxBytes: Int): String {
        if (!GitHubRelease.isRepositoryUrl(url, "/releases/download/")) {
            throw UpdateCheckException(FailureReason.INVALID_RELEASE, "Untrusted asset URL")
        }
        val call = client.newCall(request(url).build())
        activeCall.set(call)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val reason = classifyHttpFailure(
                        code = response.code,
                        rateLimitRemaining = response.header("X-RateLimit-Remaining"),
                        retryAfter = response.header("Retry-After"),
                    )
                    throw UpdateCheckException(reason, "Asset request failed with HTTP ${response.code}")
                }
                val body = response.body ?: throw UpdateCheckException(FailureReason.INVALID_RELEASE, "Missing asset body")
                return readBoundedUtf8(body.byteStream(), body.contentLength(), maxBytes)
            }
        } finally {
            activeCall.compareAndSet(call, null)
        }
    }

    private fun readBoundedUtf8(
        input: java.io.InputStream,
        declaredLength: Long,
        maxBytes: Int,
    ): String {
        if (declaredLength > maxBytes) {
            throw UpdateCheckException(FailureReason.INVALID_RELEASE, "Response too large")
        }
        val bytes = input.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                if (output.size() + count > maxBytes) {
                    throw UpdateCheckException(FailureReason.INVALID_RELEASE, "Response too large")
                }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        return bytes.toString(Charsets.UTF_8)
    }

    fun download(release: GitHubRelease) {
        val asset = release.apk ?: return
        if (job?.isActive == true) return
        if (!NetworkMonitor.online.value) {
            mutable.value = UpdateState.Failed(release, FailureReason.OFFLINE)
            return
        }
        if (!GitHubRelease.isRepositoryUrl(asset.url, "/releases/download/")) {
            mutable.value = UpdateState.Failed(release, FailureReason.INVALID_RELEASE)
            return
        }
        mutable.value = UpdateState.Downloading(release, 0, asset.bytes)
        job = scope.launch {
            try {
                val (verifiedRelease, file) = withContext(Dispatchers.IO) {
                    val expectedSha256 = resolveExpectedSha256(release, asset)
                    cleanObsoleteUpdates()
                    val target = File.createTempFile("srifyy-", ".apk", directory)
                    val call = client.newCall(request(asset.url).build())
                    try {
                        activeCall.set(call)
                        call.execute().use { response ->
                            if (!response.isSuccessful) {
                                val reason = classifyHttpFailure(
                                    code = response.code,
                                    rateLimitRemaining = response.header("X-RateLimit-Remaining"),
                                    retryAfter = response.header("Retry-After"),
                                )
                                throw UpdateCheckException(reason, "APK request failed with HTTP ${response.code}")
                            }
                            val body = response.body ?: throw UpdateCheckException(FailureReason.NETWORK, "Missing APK")
                            val total = body.contentLength().takeIf { it > 0 } ?: asset.bytes
                            if (total > MAX_APK_BYTES || asset.bytes > MAX_APK_BYTES) {
                                throw UpdateCheckException(FailureReason.INVALID_RELEASE, "APK too large")
                            }
                            var done = 0L
                            var lastProgress = 0L
                            val digest = MessageDigest.getInstance("SHA-256")
                            body.byteStream().use { input ->
                                target.outputStream().buffered().use { output ->
                                    val buffer = ByteArray(64 * 1024)
                                    while (true) {
                                        coroutineContext.ensureActive()
                                        val count = input.read(buffer)
                                        if (count < 0) break
                                        done += count
                                        if (done > MAX_APK_BYTES) {
                                            throw UpdateCheckException(FailureReason.INVALID_RELEASE, "APK too large")
                                        }
                                        output.write(buffer, 0, count)
                                        digest.update(buffer, 0, count)
                                        val now = SystemClock.elapsedRealtime()
                                        if (now - lastProgress >= 150) {
                                            mutable.value = UpdateState.Downloading(release, done, total)
                                            lastProgress = now
                                        }
                                    }
                                }
                            }
                            if (done == 0L || (asset.bytes > 0 && done != asset.bytes) || (total > 0 && done != total)) {
                                throw UpdateCheckException(FailureReason.NETWORK, "Incomplete APK")
                            }
                            val actual = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
                            if (!actual.equals(expectedSha256, ignoreCase = true)) {
                                throw UpdateCheckException(FailureReason.CHECKSUM_MISMATCH, "APK SHA-256 mismatch")
                            }
                        }
                        coroutineContext.ensureActive()
                        verifyArchive(target, release)
                        release.withResolvedSha256(expectedSha256) to target
                    } catch (failure: Throwable) {
                        target.delete()
                        throw failure
                    } finally {
                        activeCall.compareAndSet(call, null)
                    }
                }
                mutable.value = UpdateState.Ready(verifiedRelease, file)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                coroutineContext.ensureActive()
                val reason = (error as? UpdateCheckException)?.reason ?: FailureReason.NETWORK
                mutable.value = UpdateState.Failed(release, reason)
            }
        }
    }

    private fun resolveExpectedSha256(release: GitHubRelease, asset: ReleaseApk): String {
        val sidecarHash = release.checksumUrl?.let { url ->
            val content = fetchTextAsset(url, MAX_CHECKSUM_BYTES)
            Sha256Checksum.parse(content, asset.name)
                ?: throw UpdateCheckException(FailureReason.CHECKSUM_MISMATCH, "Invalid .sha256 file")
        }
        val assetHash = asset.sha256
        if (assetHash != null && sidecarHash != null && !assetHash.equals(sidecarHash, ignoreCase = true)) {
            throw UpdateCheckException(FailureReason.CHECKSUM_MISMATCH, "Release checksum mismatch")
        }
        return assetHash ?: sidecarHash
            ?: throw UpdateCheckException(FailureReason.CHECKSUM_MISMATCH, "Release does not provide SHA-256 checksum")
    }

    @Suppress("DEPRECATION")
    private fun verifyArchive(file: File, release: GitHubRelease) {
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val archive = app.packageManager.getPackageArchiveInfo(file.path, flags)
            ?: throw UpdateCheckException(FailureReason.VERIFICATION_FAILED, "Invalid APK")
        val installed = app.packageManager.getPackageInfo(app.packageName, flags)
        fun signatures(info: PackageInfo): Set<String> {
            val certificates = if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else info.signatures
            return certificates.orEmpty().map { signature ->
                MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 255) }
            }.toSet()
        }

        val rejection = shouldAcceptArchive(
            archivePackage = archive.packageName,
            archiveVersionCode = PackageInfoCompat.getLongVersionCode(archive),
            archiveVersionName = archive.versionName,
            expectedPackage = app.packageName,
            installedVersionCode = PackageInfoCompat.getLongVersionCode(installed),
            releaseTag = release.tag,
            expectedVersionCode = release.versionCode,
            archiveCerts = signatures(archive),
            installedCerts = signatures(installed),
        )
        if (rejection != null) {
            throw UpdateCheckException(rejection, "APK verification rejected update")
        }
    }

    private fun installedVersionCode(): Long = runCatching {
        val info = app.packageManager.getPackageInfo(app.packageName, 0)
        PackageInfoCompat.getLongVersionCode(info)
    }.getOrDefault(BuildConfig.VERSION_CODE.toLong())

    fun installerCancelled() {
        val current = mutable.value as? UpdateState.Ready ?: return
        mutable.value = current.copy(installCancelled = true)
    }

    fun installerFailed() {
        val current = mutable.value as? UpdateState.Ready ?: return
        mutable.value = UpdateState.Failed(current.release, FailureReason.INSTALLER_FAILED)
    }

    fun dismiss() {
        val release = when (val current = mutable.value) {
            is UpdateState.Available -> current.release
            is UpdateState.Downloading -> current.release
            is UpdateState.Ready -> current.release
            is UpdateState.Failed -> current.release
            else -> null
        }
        if (release?.mandatory == true) return
        if (release != null) {
            sessionDismissedTag = release.tag
            preferences.edit()
                .putString(KEY_DISMISSED_VERSION, release.tag)
                .putLong(KEY_DISMISSED_AT, System.currentTimeMillis())
                .apply()
        }
        job?.cancel()
        activeCall.getAndSet(null)?.cancel()
        mutable.value = UpdateState.Idle
    }

    private fun cacheReleasePayload(releaseJson: String, metadataJson: String?) {
        preferences.edit()
            .putLong(KEY_LAST_CHECKED_AT, System.currentTimeMillis())
            .putString(KEY_CACHED_RELEASE_JSON, releaseJson)
            .apply {
                if (metadataJson != null) putString(KEY_CACHED_METADATA_JSON, metadataJson)
                else remove(KEY_CACHED_METADATA_JSON)
            }
            .apply()
    }

    private fun loadCachedSummary(): UpdateSummary {
        val lastCheckedAt = preferences.getLong(KEY_LAST_CHECKED_AT, 0L)
        val rawRelease = preferences.getString(KEY_CACHED_RELEASE_JSON, null)
        val rawMetadata = preferences.getString(KEY_CACHED_METADATA_JSON, null)
        val cachedRelease = rawRelease?.let { json ->
            val parsed = GitHubRelease.parse(json) ?: return@let null
            val meta = rawMetadata?.let { ReleaseMetadata.parse(it) }
            if (meta != null) parsed.mergeMetadata(meta) ?: parsed else parsed
        }
        val outcome = when {
            lastCheckedAt <= 0L -> CheckOutcome.NEVER
            cachedRelease != null && GitHubRelease.isUpdateEligible(cachedRelease, BuildConfig.VERSION_NAME, installedVersionCode()) ->
                CheckOutcome.UPDATE_AVAILABLE
            cachedRelease != null -> CheckOutcome.UP_TO_DATE
            else -> CheckOutcome.NEVER
        }
        return UpdateSummary(
            lastCheckedAtMs = lastCheckedAt,
            outcome = outcome,
            latestRelease = cachedRelease,
        )
    }

    private fun cleanObsoleteUpdates() {
        directory.listFiles()?.forEach { it.delete() }
    }

    private fun request(url: String) = Request.Builder().url(url)
        .header("User-Agent", "SRIFYY/${BuildConfig.VERSION_NAME}")

    companion object {
        private const val MAX_APK_BYTES = 512L * 1024 * 1024
        private const val MAX_RELEASE_BYTES = 2 * 1024 * 1024
        private const val MAX_METADATA_BYTES = 256 * 1024
        private const val MAX_CHECKSUM_BYTES = 8 * 1024

        private const val KEY_DISMISSED_VERSION = "dismissed_version"
        private const val KEY_DISMISSED_AT = "dismissed_at"
        private const val KEY_SEEN_VERSION = "seen_version"
        private const val KEY_LAST_CHECKED_AT = "last_checked_at"
        private const val KEY_CACHED_RELEASE_JSON = "cached_release_json"
        private const val KEY_CACHED_METADATA_JSON = "cached_metadata_json"

        @Volatile private var instance: AppUpdater? = null
        fun get(context: Context): AppUpdater = instance ?: synchronized(this) {
            instance ?: AppUpdater(context).also { instance = it }
        }

        internal fun classifyHttpFailure(
            code: Int,
            rateLimitRemaining: String?,
            retryAfter: String?,
        ): FailureReason {
            if (code == 429 || (code == 403 && (rateLimitRemaining == "0" || !retryAfter.isNullOrBlank()))) {
                return FailureReason.RATE_LIMITED
            }
            return FailureReason.NETWORK
        }

        internal fun shouldAcceptArchive(
            archivePackage: String?,
            archiveVersionCode: Long,
            archiveVersionName: String?,
            expectedPackage: String,
            installedVersionCode: Long,
            releaseTag: String,
            expectedVersionCode: Long?,
            archiveCerts: Set<String>,
            installedCerts: Set<String>,
        ): FailureReason? {
            val expectedVersion = Version.parse(releaseTag) ?: return FailureReason.INVALID_RELEASE
            val actualVersion = archiveVersionName?.let(Version::parse) ?: return FailureReason.VERIFICATION_FAILED
            if (archivePackage != expectedPackage) return FailureReason.VERIFICATION_FAILED
            if (archiveVersionCode <= installedVersionCode) return FailureReason.VERIFICATION_FAILED
            if (expectedVersionCode != null && archiveVersionCode != expectedVersionCode) return FailureReason.VERIFICATION_FAILED
            if (actualVersion.compareTo(expectedVersion) != 0) return FailureReason.VERIFICATION_FAILED
            if (installedCerts.isEmpty() || archiveCerts != installedCerts) return FailureReason.VERIFICATION_FAILED
            return null
        }
    }
}
