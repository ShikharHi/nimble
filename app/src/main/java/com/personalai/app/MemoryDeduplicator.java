package com.personalai.app;

import java.util.List;
import java.util.Locale;

final class MemoryDeduplicator {
    static boolean isDuplicate(List<String> existingFacts, String candidate) {
        if (candidate == null || candidate.trim().isEmpty()) return true;
        String normalized = candidate.trim().toLowerCase(Locale.ROOT);
        for (String existingFact : existingFacts) {
            if (existingFact == null) continue;
            String existing = existingFact.trim().toLowerCase(Locale.ROOT);
            if (!existing.isEmpty() && (existing.equals(normalized)
                    || existing.contains(normalized) || normalized.contains(existing))) return true;
        }
        return false;
    }
    private MemoryDeduplicator() {}
}
