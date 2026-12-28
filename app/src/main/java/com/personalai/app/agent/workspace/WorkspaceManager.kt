package com.personalai.app.agent.workspace

import android.content.Context
import java.io.File
import java.nio.charset.StandardCharsets

data class WorkspaceArtifact(
    val path: String,
    val name: String,
    val extension: String,
    val sizeBytes: Long,
    val modifiedAt: Long
)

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
    fun artifacts(agentId: String, maxFiles: Int = 250): List<WorkspaceArtifact> {
        require(maxFiles in 1..1000) { "Invalid artifact listing limit." }
        val base = workspaceFor(agentId)
        val results = mutableListOf<WorkspaceArtifact>()
        val visited = mutableSetOf<String>()

        fun visit(directory: File, depth: Int) {
            if (depth > 8 || results.size >= maxFiles) return
            val canonicalDirectory = runCatching { directory.canonicalFile }.getOrNull() ?: return
            if (canonicalDirectory != base && !canonicalDirectory.canonicalPath.startsWith(base.canonicalPath + File.separator)) return
            if (!visited.add(canonicalDirectory.canonicalPath)) return
            directory.listFiles().orEmpty().sortedBy { it.name.lowercase() }.forEach { child ->
                if (results.size >= maxFiles || child.name == ".nimble-tmp") return@forEach
                val canonical = runCatching { child.canonicalFile }.getOrNull() ?: return@forEach
                if (!canonical.canonicalPath.startsWith(base.canonicalPath + File.separator)) return@forEach
                if (child.isDirectory) {
                    visit(child, depth + 1)
                } else if (child.isFile) {
                    results += WorkspaceArtifact(
                        path = child.relativeTo(base).invariantSeparatorsPath,
                        name = child.name,
                        extension = child.extension.lowercase(),
                        sizeBytes = child.length(),
                        modifiedAt = child.lastModified()
                    )
                }
            }
        }

        visit(base, 0)
        return results.sortedBy { it.path.lowercase() }
    }

    fun deleteFile(agentId: String, relativePath: String): String {
        val file = resolve(agentId, relativePath)
        require(file.isFile) { "Only existing files inside the workspace can be deleted." }
        require(file.delete()) { "Could not delete $relativePath." }
        return "Deleted $relativePath."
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
