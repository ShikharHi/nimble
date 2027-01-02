package com.personalai.app.agent.tools

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PresentUiToolTest {
    @Test
    fun normalizesSupportedNativeComponents() {
        val workspace = Files.createTempDirectory("nimble-present-ui").toFile()
        val raw = """{"version":1,"title":"Quick actions","components":[{"type":"text","text":"Choose an action.","style":"body"},{"type":"stat","label":"Tasks","value":"4","caption":"Open items"},{"type":"button","label":"Continue","action":"send_prompt","prompt":"Continue with the next step."}]}"""

        val normalized = InlineUiSpecValidator.normalize(raw, workspace)
        val json = JSONObject(normalized)
        assertEquals(1, json.getInt("version"))
        assertEquals("Quick actions", json.getString("title"))
        assertEquals(3, json.getJSONArray("components").length())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsArbitraryWebOrExecutableComponents() {
        val workspace = Files.createTempDirectory("nimble-present-ui-invalid").toFile()
        val raw = """{"version":1,"components":[{"type":"webview","html":"<script>alert(1)</script>"}]}"""
        InlineUiSpecValidator.normalize(raw, workspace)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWorkspacePathTraversalActions() {
        val workspace = Files.createTempDirectory("nimble-present-ui-path").toFile()
        val raw = """{"version":1,"components":[{"type":"button","label":"Open","action":"open_artifact","path":"../outside.txt"}]}"""
        InlineUiSpecValidator.normalize(raw, workspace)
    }
}
