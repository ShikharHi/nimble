package com.personalai.app.agent

import android.app.Application
import com.personalai.app.agent.workspace.WorkspaceManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class WorkspaceArtifactsTest {
    @Test fun listsNestedWorkspaceFilesWithRelativePaths() {
        val manager = WorkspaceManager(RuntimeEnvironment.getApplication<Application>())
        val agentId = "artifact-test"
        manager.write(agentId, "notes/plan.md", "# Plan")
        manager.write(agentId, "src/Main.kt", "fun main() {}")

        val files = manager.artifacts(agentId)
        assertEquals(listOf("notes/plan.md", "src/Main.kt"), files.map { it.path })
        assertEquals("md", files.first().extension)
        assertTrue(files.first().sizeBytes > 0)
    }

    @Test fun deletesOnlyFilesInsideWorkspace() {
        val manager = WorkspaceManager(RuntimeEnvironment.getApplication<Application>())
        val agentId = "artifact-delete-test"
        manager.write(agentId, "draft.txt", "draft")
        assertEquals("Deleted draft.txt.", manager.deleteFile(agentId, "draft.txt"))
        assertTrue(manager.artifacts(agentId).isEmpty())
        assertThrows(IllegalArgumentException::class.java) {
            manager.resolve(agentId, "../../outside.txt")
        }
    }

    @Test fun temporaryTerminalFilesAreNotShownAsArtifacts() {
        val manager = WorkspaceManager(RuntimeEnvironment.getApplication<Application>())
        val agentId = "artifact-temp-test"
        manager.createDirectory(agentId, ".nimble-tmp")
        manager.write(agentId, ".nimble-tmp/command.log", "not an artifact")
        manager.write(agentId, "result.txt", "visible")
        assertEquals(listOf("result.txt"), manager.artifacts(agentId).map { it.path })
    }
}
