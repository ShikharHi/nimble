package com.personalai.app.agent

import com.personalai.app.agent.terminal.TerminalCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TerminalCommandParserTest {
    @Test fun parsesQuotedArgumentsWithoutShellExpansion() {
        val command = TerminalCommandParser.parse("ls -la \"project files\"")
        assertEquals("ls", command.name)
        assertEquals(listOf("-la", "project files"), command.arguments)
    }

    @Test fun rejectsPipesAndCommandChaining() {
        assertThrows(IllegalArgumentException::class.java) {
            TerminalCommandParser.parse("ls; rm file")
        }
        assertThrows(IllegalArgumentException::class.java) {
            TerminalCommandParser.parse("cat file | grep secret")
        }
    }

    @Test fun rejectsSubstitutionAndUnknownExecutables() {
        assertThrows(IllegalArgumentException::class.java) {
            TerminalCommandParser.parse("sh -c \"whoami\"")
        }
        assertThrows(IllegalArgumentException::class.java) {
            TerminalCommandParser.parse("python3 -c print(1)")
        }
    }

    @Test fun rejectsUnclosedQuotesAndMultilineCommands() {
        assertThrows(IllegalArgumentException::class.java) {
            TerminalCommandParser.parse("cat \"unfinished")
        }
        assertThrows(IllegalArgumentException::class.java) {
            TerminalCommandParser.parse("ls\nrm file")
        }
    }
}
