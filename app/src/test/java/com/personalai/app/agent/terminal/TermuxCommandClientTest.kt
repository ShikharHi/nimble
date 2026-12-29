package com.personalai.app.agent.terminal

import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class TermuxCommandClientTest {
    @Test fun reportsTermuxMissingWhenPackageIsNotInstalled() {
        val client = TermuxCommandClient(RuntimeEnvironment.getApplication())
        assertFalse(client.isInstalled())
    }

    @Test fun combinesStandardOutputAndErrorWithoutEmptyLines() {
        val result = TermuxCommandResult("python found\n", "warning\n", 0)
        assertEquals("python found\nwarning", result.combinedOutput)
    }

    @Test fun receiverCompletesTheMatchingCommandRequest() = runBlocking {
        val requestId = "termux-test-request"
        val deferred = CompletableDeferred<TermuxCommandResult>()
        TermuxPendingResults.register(requestId, deferred)
        val bundle = Bundle().apply {
            putString(TermuxCommandClient.RESULT_STDOUT, "NIMBLE_TERMUX_READY")
            putString(TermuxCommandClient.RESULT_STDERR, "")
            putInt(TermuxCommandClient.RESULT_EXIT_CODE, 0)
            putInt(TermuxCommandClient.RESULT_ERR, -1)
        }
        val intent = Intent().apply {
            action = TermuxCommandClient.RESULT_ACTION_PREFIX + requestId
            putExtra(TermuxResultReceiver.EXTRA_REQUEST_ID, requestId)
            putExtra(TermuxCommandClient.RESULT_BUNDLE, bundle)
        }
        TermuxResultReceiver().onReceive(RuntimeEnvironment.getApplication(), intent)
        val result = deferred.await()
        assertEquals("NIMBLE_TERMUX_READY", result.stdout)
        assertEquals(0, result.exitCode)
        assertTrue(result.errorMessage.isEmpty())
        TermuxPendingResults.remove(requestId)
    }

    @Test fun receiverSurfacesTermuxInternalErrors() = runBlocking {
        val requestId = "termux-error-request"
        val deferred = CompletableDeferred<TermuxCommandResult>()
        TermuxPendingResults.register(requestId, deferred)
        val bundle = Bundle().apply {
            putInt(TermuxCommandClient.RESULT_ERR, 1)
            putString(TermuxCommandClient.RESULT_ERRMSG, "External commands are disabled")
        }
        val intent = Intent().apply {
            action = TermuxCommandClient.RESULT_ACTION_PREFIX + requestId
            putExtra(TermuxResultReceiver.EXTRA_REQUEST_ID, requestId)
            putExtra(TermuxCommandClient.RESULT_BUNDLE, bundle)
        }
        TermuxResultReceiver().onReceive(RuntimeEnvironment.getApplication(), intent)
        assertEquals("External commands are disabled", deferred.await().errorMessage)
        TermuxPendingResults.remove(requestId)
    }
}