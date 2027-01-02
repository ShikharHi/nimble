package com.personalai.app.agent.tools

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Validates a small, declarative UI description before it is attached to an assistant message.
 * This is intentionally not an HTML, JavaScript, or arbitrary-code execution surface.
 */
class PresentUiTool : AgentTool {
    override val definition = ToolDefinition(
        name = "present_ui",
        description = """
            Present a small interactive native UI inside your current assistant reply when it makes the answer easier to use.
            Pass spec as a JSON string. Schema: {"version":1,"title":"optional title","components":[...]}.
            Supported components:
            - {"type":"text","text":"...","style":"title|body|caption"}
            - {"type":"stat","label":"...","value":"...","caption":"optional"}
            - {"type":"bullets","items":["...","..."]}
            - {"type":"button","label":"...","action":"send_prompt","prompt":"follow-up prompt"}
            - {"type":"button","label":"...","action":"open_artifact","path":"existing workspace-relative file"}
            - {"type":"divider"}
            Use at most 12 components. Keep text concise. Only use a button when its action is useful.
            The UI is rendered with native, allowlisted Compose components; do not include HTML, JavaScript, stylesheets, or code.
        """.trimIndent(),
        parameters = listOf(
            ToolParameter(
                name = "spec",
                description = "Version 1 JSON UI description using only the supported component types.",
                required = true
            )
        )
    )

    override suspend fun execute(arguments: JSONObject, context: ToolContext): String {
        return InlineUiSpecValidator.normalize(arguments.getString("spec"), context.workspace)
    }
}

internal object InlineUiSpecValidator {
    private const val MAX_SPEC_CHARS = 16_000
    private const val MAX_COMPONENTS = 12

    fun normalize(raw: String, workspace: File): String {
        require(raw.length <= MAX_SPEC_CHARS) { "UI description is too large." }
        val input = JSONObject(raw)
        require(input.optInt("version", -1) == 1) { "Unsupported UI description version." }
        val source = input.optJSONArray("components") ?: throw IllegalArgumentException("UI components are required.")
        require(source.length() in 1..MAX_COMPONENTS) { "A UI must contain between 1 and $MAX_COMPONENTS components." }

        val output = JSONObject().put("version", 1)
        input.optString("title").trim().takeIf { it.isNotEmpty() }?.let {
            output.put("title", bounded(it, 100, "UI title"))
        }
        val components = JSONArray()
        for (index in 0 until source.length()) {
            val item = source.optJSONObject(index)
                ?: throw IllegalArgumentException("UI component #${index + 1} must be an object.")
            val type = item.optString("type")
            val normalized = when (type) {
                "text" -> JSONObject()
                    .put("type", "text")
                    .put("text", bounded(item.optString("text").trim(), 800, "Text"))
                    .put("style", item.optString("style", "body").takeIf { it in setOf("title", "body", "caption") } ?: "body")
                "stat" -> JSONObject()
                    .put("type", "stat")
                    .put("label", bounded(item.optString("label").trim(), 80, "Stat label"))
                    .put("value", bounded(item.optString("value").trim(), 120, "Stat value"))
                    .put("caption", bounded(item.optString("caption").trim(), 160, "Stat caption", allowEmpty = true))
                "bullets" -> {
                    val sourceItems = item.optJSONArray("items")
                        ?: throw IllegalArgumentException("Bullet items are required.")
                    require(sourceItems.length() in 1..8) { "A bullet list must contain 1 to 8 items." }
                    val bulletItems = JSONArray()
                    for (bulletIndex in 0 until sourceItems.length()) {
                        bulletItems.put(bounded(sourceItems.optString(bulletIndex).trim(), 180, "Bullet item"))
                    }
                    JSONObject().put("type", "bullets").put("items", bulletItems)
                }
                "button" -> {
                    val label = bounded(item.optString("label").trim(), 48, "Button label")
                    when (item.optString("action")) {
                        "send_prompt" -> JSONObject()
                            .put("type", "button")
                            .put("label", label)
                            .put("action", "send_prompt")
                            .put("prompt", bounded(item.optString("prompt").trim(), 600, "Button prompt"))
                        "open_artifact" -> {
                            val relativePath = bounded(item.optString("path").trim(), 240, "Artifact path")
                            val base = workspace.canonicalFile
                            val target = File(base, relativePath).canonicalFile
                            require(!File(relativePath).isAbsolute) { "Artifact paths must be relative." }
                            require(target.path.startsWith(base.path + File.separator) && target.isFile) {
                                "The requested artifact does not exist in this workspace."
                            }
                            JSONObject()
                                .put("type", "button")
                                .put("label", label)
                                .put("action", "open_artifact")
                                .put("path", relativePath)
                        }
                        else -> throw IllegalArgumentException("Unsupported UI button action.")
                    }
                }
                "divider" -> JSONObject().put("type", "divider")
                else -> throw IllegalArgumentException("Unsupported UI component type: $type")
            }
            components.put(normalized)
        }
        output.put("components", components)
        return output.toString()
    }

    private fun bounded(value: String, maxLength: Int, label: String, allowEmpty: Boolean = false): String {
        require((allowEmpty || value.isNotBlank()) && value.length <= maxLength) { "$label is empty or too long." }
        return value
    }
}
