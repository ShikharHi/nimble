package com.personalai.app.agent.terminal

import com.personalai.app.agent.tools.AgentTool
import com.personalai.app.agent.tools.ToolContext
import com.personalai.app.agent.tools.ToolDefinition
import com.personalai.app.agent.tools.ToolParameter
import org.json.JSONObject

/** Agent-facing command tool; every agent-invoked command requires user approval. */
class TerminalExecTool(private val runner: AndroidTerminalRunner) : AgentTool {
    override val definition = ToolDefinition(
        name = "terminal_exec",
        description = "Run one restricted Android system command inside the agent's private workspace. Supports pwd, cd, ls, cat, head, tail, grep, find, wc, echo, date, id, uname, mkdir, touch, cp, mv, rm. No shell scripts, pipes, redirection, command substitution, package installation, root, or access outside the workspace. A user approval is required for each command. Save deliverables under the workspace so they appear in Artifacts & Canvas.",
        parameters = listOf(
            ToolParameter("command", description = "One command, e.g. ls -la or grep -n TODO src/Main.kt."),
            ToolParameter("working_directory", description = "Optional workspace-relative current directory.", required = false)
        ),
        requiresApproval = true
    )

    override suspend fun execute(arguments: JSONObject, context: ToolContext): String {
        val result = runner.execute(
            agentId = context.task.agentId,
            command = arguments.getString("command"),
            workingDirectory = arguments.optString("working_directory", ".").ifBlank { "." }
        )
        return "Exit code: ${result.exitCode}\nWorking directory: workspace:/${result.workingDirectory}\n${result.output}".take(24_000)
    }
}
