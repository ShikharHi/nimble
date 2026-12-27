package com.personalai.app;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Conservative text matching for saved memories. False duplicates are worse than a few repeats. */
final class MemoryDeduplicator {
    static boolean isDuplicate(List<String> existingFacts, String candidate) {
        Set<String> candidateTokens = tokens(candidate);
        String normalized = normalize(candidate);
        if (normalized.isEmpty()) return true;
        if (candidateTokens.isEmpty()) {
            for (String existingFact : existingFacts) {
                if (existingFact != null && normalize(existingFact).equals(normalized)) return true;
            }
            return false;
        }
        for (String existingFact : existingFacts) {
            if (existingFact == null || existingFact.trim().isEmpty()) continue;
            if (normalize(existingFact).equals(normalized)) return true;
            Set<String> existingTokens = tokens(existingFact);
            if (existingTokens.size() < 3 || candidateTokens.size() < 3) continue;
            int common = 0;
            for (String token : candidateTokens) if (existingTokens.contains(token)) common++;
            double dice = (2.0 * common) / (candidateTokens.size() + existingTokens.size());
            if (dice >= 0.90) return true;
        }
        return false;
    }

    static Set<String> tokens(String value) {
        HashSet<String> result = new HashSet<>();
        if (value == null) return result;
        String[] parts = value.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+");
        for (String part : parts) {
            if (part.length() > 2 && !isStopWord(part)) result.add(part);
        }
        return result;
    }

    private static boolean isStopWord(String word) {
        return " the a an and or but if then than to of in on at for from with about into is are was were be been being i me my mine we our you your he she they it this that ".contains(" " + word + " ");
    }

    private static String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ").trim().replaceAll("\\s+", " ");
    }

    private MemoryDeduplicator() {}
}
