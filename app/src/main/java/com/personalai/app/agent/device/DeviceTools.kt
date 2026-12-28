package com.personalai.app.agent.device

import com.personalai.app.agent.tools.AgentTool
import com.personalai.app.agent.tools.ToolContext
import com.personalai.app.agent.tools.ToolDefinition
import com.personalai.app.agent.tools.ToolParameter
import org.json.JSONObject

class ScreenSnapshotTool : AgentTool {
    override val definition = ToolDefinition("device_screen", "Read a structured snapshot of the currently visible Android screen. Requires the user to enable Nimble's Accessibility service.")
    override suspend fun execute(arguments: JSONObject, context: ToolContext) = NimbleAccessibilityService.snapshotOnMain()
}

class TapScreenElementTool : AgentTool {
    override val definition = ToolDefinition("device_tap", "Tap a visible screen element by its index from the latest device_screen result. This performs an action in another app.",
        listOf(ToolParameter("index", "integer", "Element index from the latest screen snapshot.")), requiresApproval = true)
    override suspend fun execute(arguments: JSONObject, context: ToolContext) =
        NimbleAccessibilityService.clickOnMain(arguments.getInt("index"))
}

class TypeScreenTextTool : AgentTool {
    override val definition = ToolDefinition("device_type", "Enter text into an editable field identified in the latest device_screen result. This sends text into another app.",
        listOf(ToolParameter("index", "integer", "Editable element index."),
            ToolParameter("text", description = "Text to enter.")), requiresApproval = true)
    override suspend fun execute(arguments: JSONObject, context: ToolContext) =
        NimbleAccessibilityService.typeOnMain(arguments.getInt("index"), arguments.getString("text"))
}

class ScrollScreenTool : AgentTool {
    override val definition = ToolDefinition("device_scroll", "Scroll the current Android screen forward or backward.",
        listOf(ToolParameter("direction", description = "Scroll direction.", enumValues = listOf("forward", "backward"))), requiresApproval = true)
    override suspend fun execute(arguments: JSONObject, context: ToolContext) =
        NimbleAccessibilityService.scrollOnMain(arguments.getString("direction"))
}

class LaunchAndroidAppTool : AgentTool {
    override val definition = ToolDefinition("device_launch_app", "Open an installed Android app using its package name.",
        listOf(ToolParameter("package_name", description = "Android package name, such as com.android.settings.")), requiresApproval = true)
    override suspend fun execute(arguments: JSONObject, context: ToolContext) =
        NimbleAccessibilityService.launchOnMain(arguments.getString("package_name"))
}
