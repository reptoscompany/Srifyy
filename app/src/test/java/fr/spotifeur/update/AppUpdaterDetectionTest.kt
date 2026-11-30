package fr.spotifeur.update

import com.sun.net.httpserver.HttpServer
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket

class AppUpdaterDetectionTest {

    private class CapturingLogger : UpdateLogger {
        val entries = mutableListOf<String>()
        override fun info(message: String) { entries += "INFO:$message" }
        override fun error(message: String, throwable: Throwable?) { entries += "ERROR:$message" }
    }

    private fun withHttpServer(
        handler: (path: String) -> Triple<Int, Map<String, String>, String>,
        block: (baseUrl: String) -> Unit,
    ) {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") { exchange ->
            val path = exchange.requestURI.path
            val (status, headers, body) = handler(path)
            headers.forEach { (k, v) -> exchange.responseHeaders.add(k, v) }
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            block("http://127.0.0.1:${server.address.port}")
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun detectsNewerReleaseWithVersionCodeAndCustomApkAsset() {
        val digest = "ab".repeat(32)
        val logger = CapturingLogger()
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        server.createContext("/") { exchange ->
            val (status, headers, body) = when (exchange.requestURI.path) {
                "/releases/latest" -> Triple(
                    200,
                    mapOf("X-RateLimit-Remaining" to "58"),
                    releaseJson(
                        tag = "v1.9.0",
                        assets = listOf(
                            assetJson("app-debug.apk", "$baseUrl/releases/download/v1.9.0/app-debug.apk"),
                            assetJson("srifyy-signed-1.9.0.apk", "$baseUrl/releases/download/v1.9.0/srifyy-signed-1.9.0.apk"),
                            assetJson("srifyy-release.json", "$baseUrl/releases/download/v1.9.0/srifyy-release.json"),
                        ),
                    ),
                )
                "/releases/download/v1.9.0/srifyy-release.json" -> Triple(
                    200,
                    emptyMap(),
                    JSONObject()
                        .put("versionName", "1.9.0")
                        .put("versionCode", 26)
                        .put("tag", "v1.9.0")
                        .put("apkAssetName", "srifyy-signed-1.9.0.apk")
                        .put("sha256", digest)
                        .toString(),
                )
                else -> Triple(404, emptyMap(), "{}")
            }
            headers.forEach { (k, v) -> exchange.responseHeaders.add(k, v) }
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val result = GitHubReleaseChecker.checkLatest(
                client = OkHttpClient(),
                latestApiUrl = "$baseUrl/releases/latest",
                installedVersionName = "1.8.0",
                installedVersionCode = 25L,
                enforceRepoHost = false,
                logger = logger,
            )
            assertTrue(result is ReleaseCheckResult.UpdateAvailable)
            val available = result as ReleaseCheckResult.UpdateAvailable
            assertEquals("v1.9.0", available.release.tag)
            assertEquals(26L, available.release.versionCode)
            assertEquals("srifyy-signed-1.9.0.apk", available.release.apk?.name)
            assertEquals(digest, available.release.apk?.sha256)
            assertTrue(logger.entries.any { it.contains("Update check started") && it.contains("installedVersionCode=25") })
            assertTrue(logger.entries.any { it.contains("GitHub API response code=200") })
            assertTrue(logger.entries.any { it.contains("latestVersionCode=26") && it.contains("srifyy-signed-1.9.0.apk") })
            assertTrue(logger.entries.any { it.contains("decision=UPDATE_AVAILABLE") })
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun returnsNoUpdateWhenSameOrOlderVersionInstalled() {
        withHttpServer({ _ ->
            Triple(
                200,
                emptyMap(),
                releaseJson(
                    tag = "v1.8.0",
                    body = "Release notes\nversionCode: 25",
                    assets = listOf(assetJson("SRIFYY-v1.8.0.apk", "https://github.com/reptoscompany/Srifyy/releases/download/v1.8.0/SRIFYY-v1.8.0.apk")),
                ),
            )
        }) { baseUrl ->
            val sameVersionLogger = CapturingLogger()
            val sameResult = GitHubReleaseChecker.checkLatest(
                client = OkHttpClient(),
                latestApiUrl = "$baseUrl/releases/latest",
                installedVersionName = "1.8.0",
                installedVersionCode = 25L,
                enforceRepoHost = false,
                logger = sameVersionLogger,
            )
            assertTrue(sameResult is ReleaseCheckResult.NoUpdate)
            assertEquals("UP_TO_DATE", (sameResult as ReleaseCheckResult.NoUpdate).reason)
            assertTrue(sameVersionLogger.entries.any { it.contains("decision=UP_TO_DATE") })

            val olderLogger = CapturingLogger()
            val olderResult = GitHubReleaseChecker.checkLatest(
                client = OkHttpClient(),
                latestApiUrl = "$baseUrl/releases/latest",
                installedVersionName = "1.9.0",
                installedVersionCode = 26L,
                enforceRepoHost = false,
                logger = olderLogger,
            )
            assertTrue(olderResult is ReleaseCheckResult.NoUpdate)
            assertEquals("UP_TO_DATE", (olderResult as ReleaseCheckResult.NoUpdate).reason)
        }
    }

    @Test
    fun reportsMissingApkAssetCleanlyWithoutAssumingFilename() {
        val logger = CapturingLogger()
        withHttpServer({ _ ->
            Triple(
                200,
                emptyMap(),
                releaseJson(tag = "v1.9.0", assets = listOf(assetJson("checksums.txt", "http://127.0.0.1/checksums.txt"))),
            )
        }) { baseUrl ->
            val result = GitHubReleaseChecker.checkLatest(
                client = OkHttpClient(),
                latestApiUrl = "$baseUrl/releases/latest",
                installedVersionName = "1.8.0",
                installedVersionCode = 25L,
                enforceRepoHost = false,
                logger = logger,
            )
            assertTrue(result is ReleaseCheckResult.UpdateAvailable)
            val available = result as ReleaseCheckResult.UpdateAvailable
            assertNull(available.release.apk)
            assertTrue(logger.entries.any { it.contains("apk=MISSING") })
            assertTrue(logger.entries.any { it.contains("apkPresent=false") })
        }
    }

    @Test
    fun ignoresDraftAndPrereleaseResponses() {
        listOf(true to false, false to true).forEach { (isDraft, isPrerelease) ->
            val logger = CapturingLogger()
            withHttpServer({ _ ->
                Triple(
                    200,
                    emptyMap(),
                    releaseJson(tag = "v2.0.0", draft = isDraft, prerelease = isPrerelease),
                )
            }) { baseUrl ->
                val result = GitHubReleaseChecker.checkLatest(
                    client = OkHttpClient(),
                    latestApiUrl = "$baseUrl/releases/latest",
                    installedVersionName = "1.8.0",
                    installedVersionCode = 25L,
                    enforceRepoHost = false,
                    logger = logger,
                )
                assertTrue(result is ReleaseCheckResult.NoUpdate)
                assertEquals("IGNORED_UNSTABLE", (result as ReleaseCheckResult.NoUpdate).reason)
                assertTrue(logger.entries.any { it.contains("decision=IGNORED_UNSTABLE") })
            }
        }
    }

    @Test
    fun handlesInvalidJsonMissingReleasesAndRateLimitsWithoutSwallowing() {
        val invalidLogger = CapturingLogger()
        withHttpServer({ _ -> Triple(200, emptyMap(), "{not-valid-json") }) { baseUrl ->
            val invalid = GitHubReleaseChecker.checkLatest(
                client = OkHttpClient(),
                latestApiUrl = "$baseUrl/releases/latest",
                installedVersionName = "1.8.0",
                installedVersionCode = 25L,
                enforceRepoHost = false,
                logger = invalidLogger,
            )
            assertTrue(invalid is ReleaseCheckResult.Failed)
            assertEquals(FailureReason.INVALID_RELEASE, (invalid as ReleaseCheckResult.Failed).reason)
            assertTrue(invalidLogger.entries.any { it.contains("ERROR:") && it.contains("INVALID_RELEASE") })
        }

        val notFoundLogger = CapturingLogger()
        withHttpServer({ _ -> Triple(404, emptyMap(), """{"message":"Not Found"}""") }) { baseUrl ->
            val missing = GitHubReleaseChecker.checkLatest(
                client = OkHttpClient(),
                latestApiUrl = "$baseUrl/releases/latest",
                installedVersionName = "1.8.0",
                installedVersionCode = 25L,
                enforceRepoHost = false,
                logger = notFoundLogger,
            )
            assertTrue(missing is ReleaseCheckResult.NoUpdate)
            assertEquals("NO_PUBLISHED_RELEASE", (missing as ReleaseCheckResult.NoUpdate).reason)
            assertTrue(notFoundLogger.entries.any { it.contains("HTTP 404") && it.contains("NO_PUBLISHED_RELEASE") })
        }

        val rateLogger = CapturingLogger()
        withHttpServer({ _ -> Triple(403, mapOf("X-RateLimit-Remaining" to "0"), """{"message":"API rate limit exceeded"}""") }) { baseUrl ->
            val rateLimited = GitHubReleaseChecker.checkLatest(
                client = OkHttpClient(),
                latestApiUrl = "$baseUrl/releases/latest",
                installedVersionName = "1.8.0",
                installedVersionCode = 25L,
                enforceRepoHost = false,
                logger = rateLogger,
            )
            assertTrue(rateLimited is ReleaseCheckResult.Failed)
            assertEquals(FailureReason.RATE_LIMITED, (rateLimited as ReleaseCheckResult.Failed).reason)
            assertTrue(rateLogger.entries.any { it.contains("ERROR:") && it.contains("RATE_LIMITED") })
        }
    }

    @Test
    fun reportsNetworkFailureWithExactReason() {
        val unusedPort = ServerSocket(0).use { it.localPort }
        val logger = CapturingLogger()
        val result = GitHubReleaseChecker.checkLatest(
            client = OkHttpClient(),
            latestApiUrl = "http://127.0.0.1:$unusedPort/releases/latest",
            installedVersionName = "1.8.0",
            installedVersionCode = 25L,
            enforceRepoHost = false,
            logger = logger,
        )
        assertTrue(result is ReleaseCheckResult.Failed)
        assertEquals(FailureReason.NETWORK, (result as ReleaseCheckResult.Failed).reason)
        assertTrue(logger.entries.any { it.contains("ERROR:") && it.contains("NETWORK") })
    }

    private fun releaseJson(
        tag: String,
        body: String = "Release notes",
        draft: Boolean = false,
        prerelease: Boolean = false,
        assets: List<JSONObject> = emptyList(),
    ): String = JSONObject()
        .put("tag_name", tag)
        .put("name", "SRIFYY $tag")
        .put("body", body)
        .put("draft", draft)
        .put("prerelease", prerelease)
        .put("html_url", "https://github.com/reptoscompany/Srifyy/releases/tag/$tag")
        .put("assets", JSONArray(assets))
        .toString()

    private fun assetJson(name: String, url: String): JSONObject = JSONObject()
        .put("name", name)
        .put("size", 24_000_000L)
        .put("state", "uploaded")
        .put("browser_download_url", url)
}
