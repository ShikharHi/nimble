package com.personalai.app.agent.workspace

import android.content.Context
import java.io.File
import java.nio.charset.StandardCharsets

/** Private per-agent files, constrained to the app's workspace directory. */
class WorkspaceManager(context: Context) {
    private val root = File(context.filesDir, "nimble/workspaces").canonicalFile.apply { mkdirs() }
    fun workspaceFor(agentId: String): File {
        require(agentId.matches(Regex("[a-zA-Z0-9_-]{1,80}"))) { "Invalid workspace ID." }
        return File(root, agentId).canonicalFile.apply { mkdirs() }.also(::ensureInsideRoot)
    }
    fun resolve(agentId: String, relativePath: String): File {
        require(relativePath.isNotBlank()) { "A workspace path is required." }
        val base = workspaceFor(agentId)
        val target = File(base, relativePath).canonicalFile
        require(target.canonicalPath.startsWith(base.canonicalPath + File.separator) || target == base) {
            "Path escapes the workspace."
        }
        return target
    }
    fun list(agentId: String, relativePath: String = "."): List<String> {
        val directory = if (relativePath == ".") workspaceFor(agentId) else resolve(agentId, relativePath)
        require(directory.isDirectory) { "Directory does not exist." }
        return directory.listFiles().orEmpty().sortedBy { it.name }.map {
            (if (it.isDirectory) "directory" else "file") + "\t" + it.name + (if (it.isFile) "\t" + it.length() else "")
        }
    }
    fun read(agentId: String, relativePath: String, maxBytes: Int = 128 * 1024): String {
        val file = resolve(agentId, relativePath)
        require(file.isFile) { "File does not exist." }
        require(file.length() <= maxBytes) { "File is too large to read (limit $maxBytes bytes)." }
        return file.readText(StandardCharsets.UTF_8)
    }
    fun write(agentId: String, relativePath: String, content: String): String {
        require(content.toByteArray(StandardCharsets.UTF_8).size <= 256 * 1024) { "File is too large (limit 256 KB)." }
        val file = resolve(agentId, relativePath)
        file.parentFile?.mkdirs()
        file.writeText(content, StandardCharsets.UTF_8)
        return "Saved $relativePath (${file.length()} bytes)."
    }
    fun createDirectory(agentId: String, relativePath: String): String {
        val directory = resolve(agentId, relativePath)
        require(directory.mkdirs() || directory.isDirectory) { "Could not create directory." }
        return "Created directory $relativePath."
    }
    private fun ensureInsideRoot(file: File) {
        require(file.canonicalPath.startsWith(root.canonicalPath + File.separator)) { "Workspace path escapes app data." }
    }
}
