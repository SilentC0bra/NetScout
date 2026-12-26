package com.amir.netscout.feature.wifi

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class WifiScanSessionTest {
    @Test fun waitsForAndroidBeforeReadingFreshResults() = runBlocking {
        val calls = mutableListOf<String>()
        val outcome = runWifiScanSession(
            start = { calls += "start"; true },
            awaitCompletion = { calls += "broadcast"; true },
            readResults = { calls += "read"; listOf("Test AP") }
        )
        assertEquals(listOf("start", "broadcast", "read"), calls)
        assertEquals(WifiScanOutcome(WifiScanStatus.FRESH, listOf("Test AP")), outcome)
    }

    @Test fun genuineEmptyResultIsDifferentFromFailure() = runBlocking {
        assertEquals(WifiScanStatus.FRESH, runWifiScanSession({ true }, { true }, { emptyList<String>() }).status)
        assertEquals(WifiScanStatus.FAILED, runWifiScanSession({ true }, { false }, { emptyList<String>() }).status)
        assertEquals(WifiScanStatus.TIMED_OUT, runWifiScanSession({ true }, { null }, { emptyList<String>() }).status)
    }

    @Test fun refusedScanReturnsCacheWithoutWaiting() = runBlocking {
        val outcome = runWifiScanSession({ false }, { error("Must not wait") }, { listOf("Previous AP") })
        assertEquals(WifiScanOutcome(WifiScanStatus.CACHED, listOf("Previous AP")), outcome)
        assertEquals(WifiScanStatus.NOT_STARTED, runWifiScanSession({ false }, { error("Must not wait") }, { emptyList<String>() }).status)
    }

    @Test fun timeoutAndFailedCompletionLabelStaleResults() = runBlocking {
        for (signal in listOf(false, null)) {
            val outcome = runWifiScanSession({ true }, { signal }, { listOf("Previous AP") })
            assertEquals(WifiScanOutcome(WifiScanStatus.CACHED, listOf("Previous AP")), outcome)
        }
    }

    @Test fun leavingScreenWhileWaitingDoesNotReadTheCache() = runBlocking {
        var read = false
        val result = runCatching { runWifiScanSession({ true }, { throw CancellationException() }, { read = true; emptyList<String>() }) }
        assertEquals(CancellationException::class.java, result.exceptionOrNull()?.javaClass)
        assertFalse(read)
    }
}
