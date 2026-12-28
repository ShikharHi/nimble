package com.personalai.app.agent.terminal

import android.content.Context
import com.personalai.app.agent.workspace.WorkspaceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.InputStream
import java.io.InputStreamReader
import java.io.IOException
import java.io.File
import java.util.concurrent.TimeUnit

data class TerminalResult(
    val output: String,
    val exitCode: Int,
    val workingDirectory: String
)

/**
 * Non-interactive, workspace-confined Android command runner.
 * It launches toybox directly through ProcessBuilder; it never invokes /system/bin/sh.
 */
class AndroidTerminalRunner(
    context: Context,
    private val workspace: WorkspaceManager
) {
    @Suppress("unused")
    private val applicationContext = context.applicationContext

    suspend fun execute(agentId: String, command: String, workingDirectory: String = "."): TerminalResult =
        withContext(Dispatchers.IO) {
            val parsed = TerminalCommandParser.parse(command)
            val root = workspace.workspaceFor(agentId)
            val current = workspace.resolve(agentId, workingDirectory.ifBlank { "." })
            require(current.isDirectory) { "Working directory does not exist in this agent workspace." }
            val currentRelative = relativePath(root, current)

            when (parsed.name) {
                "help" -> {
                    require(parsed.arguments.isEmpty()) { "Usage: help" }
                    return@withContext TerminalResult(HELP_TEXT, 0, currentRelative)
                }
                "pwd" -> {
                    require(parsed.arguments.isEmpty()) { "Usage: pwd" }
                    return@withContext TerminalResult("workspace:/" + currentRelative.removePrefix("./"), 0, currentRelative)
                }
                "cd" -> {
                    require(parsed.arguments.size <= 1) { "Usage: cd [directory]" }
                    val target = if (parsed.arguments.isEmpty()) root else resolveArgument(agentId, currentRelative, parsed.arguments.single())
                    require(target.isDirectory) { "Directory does not exist in this workspace." }
                    val updated = relativePath(root, target)
                    return@withContext TerminalResult("Changed directory to workspace:/$updated", 0, updated)
                }
            }

            val arguments = buildArguments(parsed, agentId, currentRelative)
            val toybox = File("/system/bin/toybox")
            require(toybox.isFile && toybox.canExecute()) {
                "Android system command runner is unavailable on this device."
            }

            val tempDirectory = File(root, ".nimble-tmp").canonicalFile.apply { mkdirs() }
            require(tempDirectory.canonicalPath.startsWith(root.canonicalPath + File.separator)) {
                "Temporary directory escaped the workspace."
            }
            val builder = ProcessBuilder(listOf(toybox.absolutePath, parsed.name) + arguments)
                .directory(current)
                .redirectErrorStream(true)
            // Keep Android's runtime linker and system environment intact; no model/provider
            // credentials are stored in environment variables.
            builder.environment()["HOME"] = root.absolutePath
            builder.environment()["TMPDIR"] = tempDirectory.absolutePath
            builder.environment()["PATH"] = "/system/bin"
            builder.environment()["LANG"] = "C"
            builder.environment()["PWD"] = current.absolutePath

            val process = builder.start()
            try {
                coroutineScope {
                    val outputJob = async(Dispatchers.IO) { readBounded(process.inputStream, process) }
                    val completed = process.waitFor(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    if (!completed) process.destroyForcibly()
                    val captured = withTimeoutOrNull(2_000L) { outputJob.await() }
                        ?: "[Output capture stopped.]"
                    val status = if (completed) process.exitValue() else 124
                    val timeoutNote = if (completed) "" else "\n[Command timed out after ${COMMAND_TIMEOUT_SECONDS}s and was stopped.]"
                    TerminalResult((captured + timeoutNote).take(MAX_OUTPUT_CHARS + 256), status, currentRelative)
                }
            } finally {
                if (process.isAlive) process.destroyForcibly()
            }
        }

    private fun buildArguments(
        command: ParsedTerminalCommand,
        agentId: String,
        currentDirectory: String
    ): List<String> {
        val args = command.arguments
        fun path(value: String): String = resolveArgument(agentId, currentDirectory, value).absolutePath
        fun requireNoArgs() { require(args.isEmpty()) { "Usage: ${command.name}" } }
        fun flagsAndPaths(allowedFlags: Set<String>): List<String> = args.map { value ->
            if (value.startsWith("-")) {
                require(value in allowedFlags) { "Unsupported option '$value' for ${command.name}." }
                value
            } else path(value)
        }

        return when (command.name) {
            "ls" -> flagsAndPaths(setOf("-a", "-l", "-la", "-al", "-1", "-h", "-lh", "-lah"))
            "cat" -> {
                require(args.isNotEmpty()) { "Usage: cat file [file…]" }
                args.map(::path)
            }
            "head", "tail" -> {
                val prefix = if (args.firstOrNull() == "-n") {
                    require(args.size >= 3) { "Usage: ${command.name} [-n lines] file" }
                    val count = args[1].toIntOrNull()
                    require(count != null && count in 1..100) { "Line count must be between 1 and 100." }
                    listOf("-n", count.toString())
                } else emptyList()
                val fileArgs = args.drop(prefix.size)
                require(fileArgs.isNotEmpty()) { "Usage: ${command.name} [-n lines] file" }
                prefix + fileArgs.map(::path)
            }
            "grep" -> {
                var index = 0
                val output = mutableListOf<String>()
                while (index < args.size && args[index].startsWith("-")) {
                    val flag = args[index++]
                    require(flag in setOf("-n", "-i", "-F", "-r", "-l", "-w", "-v")) {
                        "Unsupported grep option '$flag'."
                    }
                    output += flag
                }
                require(index < args.size) { "Usage: grep [options] pattern file…" }
                output += args[index++]
                require(index < args.size) { "grep needs at least one file or directory inside the workspace." }
                while (index < args.size) output += path(args[index++])
                output
            }
            "find" -> {
                var index = 0
                val output = mutableListOf<String>()
                if (args.firstOrNull()?.startsWith("-") == false) output += path(args[index++])
                else output += path(".")
                while (index < args.size) {
                    val flag = args[index++]
                    require(flag in setOf("-name", "-type", "-maxdepth")) { "Unsupported find option '$flag'." }
                    require(index < args.size) { "Missing value for $flag." }
                    val value = args[index++]
                    when (flag) {
                        "-type" -> require(value == "f" || value == "d") { "find -type supports f or d." }
                        "-maxdepth" -> {
                            val depth = value.toIntOrNull()
                            require(depth != null && depth in 1..8) { "find max depth must be between 1 and 8." }
                        }
                        "-name" -> require(value.length <= 120 && !value.contains("/")) { "Invalid find name pattern." }
                    }
                    output += flag
                    output += value
                }
                output
            }
            "wc" -> flagsAndPaths(setOf("-l", "-w", "-c")).also {
                require(it.any { value -> !value.startsWith("-") }) { "Usage: wc [options] file…" }
            }
            "mkdir" -> flagsAndPaths(setOf("-p")).also {
                require(it.any { value -> !value.startsWith("-") }) { "Usage: mkdir [-p] directory…" }
            }
            "touch" -> args.map(::path).also { require(it.isNotEmpty()) { "Usage: touch file…" } }
            "rm" -> {
                require(args.size == 1 && !args[0].startsWith("-")) {
                    "Usage: rm file (directories and recursive deletion are disabled)."
                }
                val target = resolveArgument(agentId, currentDirectory, args.single())
                require(target != workspace.workspaceFor(agentId) && (!target.exists() || target.isFile)) {
                    "Only individual files inside the workspace can be removed."
                }
                listOf(target.absolutePath)
            }
            "cp", "mv" -> {
                require(args.size == 2 && args.none { it.startsWith("-") }) {
                    "Usage: ${command.name} source-file destination-file"
                }
                val source = resolveArgument(agentId, currentDirectory, args[0])
                val destination = resolveArgument(agentId, currentDirectory, args[1])
                require(source.isFile) { "Source must be an existing workspace file." }
                require(!destination.exists() || destination.isFile) {
                    "Destination must be a file path inside the workspace."
                }
                listOf(source.absolutePath, destination.absolutePath)
            }
            "echo" -> args
            "date", "id", "uname" -> { requireNoArgs(); emptyList() }
            else -> throw IllegalArgumentException("Command is not available.")
        }
    }

    private fun resolveArgument(agentId: String, currentDirectory: String, value: String): File {
        require(value.isNotBlank() && !value.startsWith("/")) { "Use a relative path inside the workspace." }
        val combined = if (currentDirectory == ".") value else "$currentDirectory/$value"
        return workspace.resolve(agentId, combined)
    }

    private fun relativePath(root: File, file: File): String =
        file.canonicalPath.removePrefix(root.canonicalPath).trimStart(File.separatorChar).ifBlank { "." }

    private fun readBounded(input: InputStream, process: Process): String {
        val reader = InputStreamReader(input, Charsets.UTF_8)
        val output = StringBuilder()
        val buffer = CharArray(2048)
        var truncated = false
        while (true) {
            val count = try {
                reader.read(buffer)
            } catch (_: IOException) {
                break
            }
            if (count < 0) break
            val remaining = MAX_OUTPUT_CHARS - output.length
            if (count <= remaining) output.append(buffer, 0, count)
            else {
                if (remaining > 0) output.append(buffer, 0, remaining)
                truncated = true
                process.destroyForcibly()
                break
            }
        }
        if (truncated) output.append("\n[Output truncated at ").append(MAX_OUTPUT_CHARS).append(" characters.]")
        return output.toString()
    }

    companion object {
        private const val COMMAND_TIMEOUT_SECONDS = 10L
        private const val MAX_OUTPUT_CHARS = 24_000
        private const val HELP_TEXT = """Nimble workspace terminal

        Commands: pwd, cd, ls, cat, head, tail, grep, find, wc, echo, date, id, uname,
        mkdir, touch, cp, mv, rm.

        Commands run as the app user inside the current agent's private workspace.
        Pipes, redirections, shell scripts, command substitution, package installation, root access, and
        paths outside this workspace are disabled. Commands stop after 10 seconds.
        """
    }
}
