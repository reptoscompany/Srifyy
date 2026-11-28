package fr.spotifeur

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.UUID

class EmailLoginFlowTest {
    @Test
    fun separateAttemptsGenerateDistinctValidUuids() = runBlocking {
        val coordinator = EmailLoginCoordinator()
        val seen = mutableListOf<String>()

        repeat(3) {
            coordinator.runAttempt { flowId ->
                // Validate standard UUID format.
                UUID.fromString(flowId)
                seen += flowId
            }
        }

        assertEquals(3, seen.distinct().size)
        assertNull(coordinator.activeFlowId)
    }

    @Test
    fun singleAttemptRetainsSameFlowIdAcrossCodeVerification() = runBlocking {
        val coordinator = EmailLoginCoordinator()
        val codePrompt = CompletableDeferred<String>()
        val capturedAtStart = CompletableDeferred<String>()

        val attempt = async {
            coordinator.runAttempt { flowId ->
                capturedAtStart.complete(flowId)
                assertEquals(flowId, coordinator.activeFlowId)
                val code = codePrompt.await()
                assertEquals("123456", code)
                assertEquals(flowId, coordinator.activeFlowId)
                flowId
            }
        }

        val initialFlowId = capturedAtStart.await()
        assertEquals(initialFlowId, coordinator.activeFlowId)
        codePrompt.complete("123456")

        assertEquals(initialFlowId, attempt.await())
        assertNull(coordinator.activeFlowId)
    }

    @Test
    fun failedAttemptReleasesFlowIdAndNextAttemptGetsFreshOne() = runBlocking {
        val coordinator = EmailLoginCoordinator()
        var firstFlowId: String? = null

        val failure = runCatching {
            coordinator.runAttempt { flowId ->
                firstFlowId = flowId
                throw IOException("Rejected code")
            }
        }
        assertTrue(failure.isFailure)
        assertNull(coordinator.activeFlowId)

        val secondFlowId = coordinator.runAttempt { it }
        assertNotEquals(firstFlowId, secondFlowId)
        assertNull(coordinator.activeFlowId)
    }

    @Test
    fun cancelledAttemptRethrowsCancellationAndNextAttemptGetsFreshOne() = runBlocking {
        val coordinator = EmailLoginCoordinator()
        var firstFlowId: String? = null

        var caughtCancellation = false
        try {
            coordinator.runAttempt { flowId ->
                firstFlowId = flowId
                throw CancellationException("User cancelled")
            }
        } catch (_: CancellationException) {
            caughtCancellation = true
        }

        assertTrue(caughtCancellation)
        assertNull(coordinator.activeFlowId)

        val secondFlowId = coordinator.runAttempt { it }
        assertNotEquals(firstFlowId, secondFlowId)
        assertNull(coordinator.activeFlowId)
    }
}
