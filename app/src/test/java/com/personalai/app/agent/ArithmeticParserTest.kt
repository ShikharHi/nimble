package com.personalai.app.agent

import com.personalai.app.agent.model.AgentTask
import com.personalai.app.agent.tools.CalculatorTool
import com.personalai.app.agent.tools.ToolContext
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ArithmeticParserTest {
    private val tool = CalculatorTool()
    private val context = ToolContext(AgentTask(conversationId = "test", userMessage = "calculate"), java.io.File("."))

    @Test fun respectsOperatorPrecedenceAndParentheses(): Unit {
        runBlocking {
            assertEquals("17.0", tool.execute(JSONObject().put("expression", "(3 + 4) * 2 + 3"), context))
        }
    }

    @Test fun rejectsCodeAndUnknownCharacters(): Unit {
        val failure = runCatching {
            runBlocking { tool.execute(JSONObject().put("expression", "Runtime.getRuntime()"), context) }
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
    }
}
