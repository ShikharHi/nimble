package com.personalai.app

import java.util.Locale

/** Conservative text matching: a few repeated facts are preferable to false duplicates. */
object MemoryDeduplicator {
    @JvmStatic fun isDuplicate(existingFacts: List<String>, candidate: String): Boolean {
        val candidateTokens = tokens(candidate)
        val normalized = normalize(candidate)
        if (normalized.isEmpty()) return true
        if (candidateTokens.isEmpty()) return existingFacts.any { normalize(it) == normalized }
        for (existingFact in existingFacts) {
            if (existingFact.isBlank()) continue
            if (normalize(existingFact) == normalized) return true
            val existingTokens = tokens(existingFact)
            if (existingTokens.size < 3 || candidateTokens.size < 3) continue
            val common = candidateTokens.count { it in existingTokens }
            val dice = (2.0 * common) / (candidateTokens.size + existingTokens.size)
            if (dice >= 0.90) return true
        }
        return false
    }

    @JvmStatic fun tokens(value: String?): Set<String> {
        if (value == null) return emptySet()
        return value.lowercase(Locale.ROOT).split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length > 2 && it !in STOP_WORDS }.toSet()
    }

    private fun normalize(value: String?): String =
        value.orEmpty().lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim().replace(Regex("\\s+"), " ")

    private val STOP_WORDS = setOf("the","a","an","and","or","but","if","then","than","to","of","in",
        "on","at","for","from","with","about","into","is","are","was","were","be","been","being",
        "i","me","my","mine","we","our","you","your","he","she","they","it","this","that")
}
