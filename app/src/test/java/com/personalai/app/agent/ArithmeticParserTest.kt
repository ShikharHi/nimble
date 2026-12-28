package com.personalai.app.agent

import com.personalai.app.agent.tools.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ArithmeticParserTest {
    private val tool = CalculatorTool()
    private val context = ToolContext(
        com.personalai.app.agent.model.AgentTask(conversationId = "test", userMessage = "calculate"),
        java.io.File(".")
    )

    @Test fun respectsOperatorPrecedenceAndParentheses() = runBlocking {
        assertEquals("17.0", tool.execute(JSONObject().put("expression", "(3 + 4) * 2 + 3"), context))
    }

    @Test fun rejectsCodeAndUnknownCharacters() = runBlocking {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { tool.execute(JSONObject().put("expression", "Runtime.getRuntime()"), context) }
        }
    }
}
