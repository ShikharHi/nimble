package com.personalai.app.agent.terminal

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class TermuxCommandResult(
    val stdout: String,
    val stderr: String,
    val exitCode: Int,
    val errorMessage: String = ""
) {
    val combinedOutput: String
        get() = listOf(stdout.trimEnd(), stderr.trimEnd(), errorMessage.trim())
            .filter { it.isNotBlank() }.joinToString("\n")
}

/**
 * Small client for Termux's documented RUN_COMMAND integration.
 *
 * This connection probe is intentionally separate from Nimble's terminal runner until
 * the shared workspace bridge is configured. It never silently changes the active
 * terminal backend.
 */
class TermuxCommandClient(context: Context) {
    private val appContext = context.applicationContext

    fun isInstalled(): Boolean = try {
        @Suppress("DEPRECATION")
        appContext.packageManager.getPackageInfo(TERMUX_PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    fun hasRunCommandPermission(): Boolean =
        appContext.checkSelfPermission(RUN_COMMAND_PERMISSION) == PackageManager.PERMISSION_GRANTED

    suspend fun run(command: String, timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS): TermuxCommandResult {
        require(command.isNotBlank()) { "Enter a command to run in Termux." }
        require(command.length <= MAX_COMMAND_LENGTH) { "Termux command is too long." }
        require(isInstalled()) {
            "Termux is not installed. Install the official Termux app, open it once, then return here."
        }
        require(hasRunCommandPermission()) {
            "Nimble needs the 'Run commands in Termux environment' permission. Open Android Settings → Apps → Nimble → Permissions."
        }

        val requestId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<TermuxCommandResult>()
        TermuxPendingResults.register(requestId, deferred)

        val resultIntent = Intent(appContext, TermuxResultReceiver::class.java).apply {
            action = RESULT_ACTION_PREFIX + requestId
            putExtra(TermuxResultReceiver.EXTRA_REQUEST_ID, requestId)
        }
        val flags = PendingIntent.FLAG_ONE_SHOT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        val callback = PendingIntent.getBroadcast(
            appContext,
            requestId.hashCode(),
            resultIntent,
            flags
        )

        val runIntent = Intent(ACTION_RUN_COMMAND).apply {
            setClassName(TERMUX_PACKAGE, TERMUX_RUN_COMMAND_SERVICE)
            putExtra(EXTRA_COMMAND_PATH, TERMUX_BASH_PATH)
            putExtra(EXTRA_ARGUMENTS, arrayOf("-lc", command))
            putExtra(EXTRA_WORKDIR, TERMUX_HOME_PATH)
            putExtra(EXTRA_BACKGROUND, true)
            putExtra(EXTRA_PENDING_INTENT, callback)
            putExtra(EXTRA_COMMAND_LABEL, "Nimble connection check")
            putExtra(EXTRA_COMMAND_DESCRIPTION, "A user-requested diagnostic command from Nimble.")
        }

        try {
            appContext.startService(runIntent)
        } catch (error: SecurityException) {
            TermuxPendingResults.remove(requestId)
            throw IllegalStateException(
                "Termux denied the request. Check Nimble's Run commands in Termux permission and set allow-external-apps=true in Termux settings.",
                error
            )
        } catch (error: Exception) {
            TermuxPendingResults.remove(requestId)
            throw IllegalStateException(
                "Could not start Termux. Open Termux once and check its external-app command setting.",
                error
            )
        }

        return try {
            withTimeout(timeoutMillis) { deferred.await() }.also { result ->
                if (result.errorMessage.isNotBlank()) {
                    throw IllegalStateException(result.errorMessage)
                }
            }
        } finally {
            TermuxPendingResults.remove(requestId)
            callback.cancel()
        }
    }

    companion object {
        const val TERMUX_PACKAGE = "com.termux"
        const val RUN_COMMAND_PERMISSION = "com.termux.permission.RUN_COMMAND"
        const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"
        const val TERMUX_RUN_COMMAND_SERVICE = "com.termux.app.RunCommandService"
        const val TERMUX_BASH_PATH = "/data/data/com.termux/files/usr/bin/bash"
        const val TERMUX_HOME_PATH = "/data/data/com.termux/files/home"

        const val EXTRA_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
        const val EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS"
        const val EXTRA_WORKDIR = "com.termux.RUN_COMMAND_WORKDIR"
        const val EXTRA_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"
        const val EXTRA_PENDING_INTENT = "com.termux.RUN_COMMAND_PENDING_INTENT"
        const val EXTRA_COMMAND_LABEL = "com.termux.RUN_COMMAND_COMMAND_LABEL"
        const val EXTRA_COMMAND_DESCRIPTION = "com.termux.RUN_COMMAND_COMMAND_DESCRIPTION"

        const val RESULT_BUNDLE = "result"
        const val RESULT_STDOUT = "stdout"
        const val RESULT_STDERR = "stderr"
        const val RESULT_EXIT_CODE = "exitCode"
        const val RESULT_ERR = "err"
        const val RESULT_ERRMSG = "errmsg"
        const val RESULT_ACTION_PREFIX = "com.personalai.app.TERMUX_RESULT:"
        const val DEFAULT_TIMEOUT_MILLIS = 30_000L
        const val MAX_COMMAND_LENGTH = 8_000
    }
}

internal object TermuxPendingResults {
    private val pending = ConcurrentHashMap<String, CompletableDeferred<TermuxCommandResult>>()

    fun register(id: String, result: CompletableDeferred<TermuxCommandResult>) {
        pending[id] = result
    }

    fun complete(id: String, result: TermuxCommandResult) {
        pending.remove(id)?.complete(result)
    }

    fun remove(id: String) {
        pending.remove(id)?.cancel()
    }
}
