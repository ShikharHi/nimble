package com.personalai.app.agent.terminal

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Receives one-shot command results returned by Termux RUN_COMMAND. */
class TermuxResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val requestId = intent.getStringExtra(EXTRA_REQUEST_ID)
            ?: intent.action?.substringAfter(TermuxCommandClient.RESULT_ACTION_PREFIX)?.takeIf { it.isNotBlank() }
            ?: return
        val bundle = intent.getBundleExtra(TermuxCommandClient.RESULT_BUNDLE)
        if (bundle == null) {
            TermuxPendingResults.complete(
                requestId,
                TermuxCommandResult("", "", 1, "Termux returned no result bundle. Update Termux and retry.")
            )
            return
        }

        val errorCode = bundle.getInt(TermuxCommandClient.RESULT_ERR, -1)
        val errorMessage = bundle.getString(TermuxCommandClient.RESULT_ERRMSG).orEmpty()
        val result = TermuxCommandResult(
            stdout = bundle.getString(TermuxCommandClient.RESULT_STDOUT).orEmpty(),
            stderr = bundle.getString(TermuxCommandClient.RESULT_STDERR).orEmpty(),
            exitCode = bundle.getInt(TermuxCommandClient.RESULT_EXIT_CODE, 1),
            errorMessage = if (errorCode == -1) "" else errorMessage.ifBlank {
                "Termux could not execute the command (error $errorCode). Check allow-external-apps=true in ~/.termux/termux.properties."
            }
        )
        TermuxPendingResults.complete(requestId, result)
    }

    companion object {
        const val EXTRA_REQUEST_ID = "nimble_termux_request_id"
    }
}
