package com.personalai.app.agent.terminal

internal data class ParsedTerminalCommand(val name: String, val arguments: List<String>)

/** Tokenizes a small command grammar without invoking a shell or performing expansions. */
internal object TerminalCommandParser {
    private val commands = setOf(
        "help", "cd", "pwd", "ls", "cat", "head", "tail", "grep", "find", "wc", "echo",
        "date", "id", "uname", "mkdir", "touch", "cp", "mv", "rm"
    )

    fun parse(input: String): ParsedTerminalCommand {
        require(input.length in 1..1200) { "Enter a command (maximum 1,200 characters)." }
        require(input.none { it == '\n' || it == '\r' || it == '\u0000' }) {
            "One command at a time. Newlines are not supported."
        }
        require(input.none { it in setOf(';', '|', '&', '>', '<', '`', '$') }) {
            "Shell operators and command substitution are disabled. Run one command at a time."
        }
        val tokens = tokenize(input)
        require(tokens.isNotEmpty()) { "Enter a command." }
        val name = tokens.first()
        require(name.matches(Regex("[a-z][a-z0-9_-]{0,30}")) && name in commands) {
            "Command '$name' is not available. Type help to see supported commands."
        }
        return ParsedTerminalCommand(name, tokens.drop(1))
    }

    private fun tokenize(input: String): List<String> {
        val result = mutableListOf<String>()
        val token = StringBuilder()
        var quote: Char? = null
        var started = false
        for (character in input) {
            when {
                quote != null && character == quote -> quote = null
                quote != null -> { token.append(character); started = true }
                character == '\'' || character == '"' -> { quote = character; started = true }
                character.isWhitespace() -> {
                    if (started) { result += token.toString(); token.setLength(0); started = false }
                }
                character == '\\' -> throw IllegalArgumentException("Backslash escapes are disabled. Use simple quoted arguments.")
                else -> { token.append(character); started = true }
            }
        }
        require(quote == null) { "Unclosed quote in command." }
        if (started) result += token.toString()
        return result
    }
}
