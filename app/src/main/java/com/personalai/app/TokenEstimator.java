package com.personalai.app;

import java.nio.charset.StandardCharsets;

/** Conservative, dependency-free token estimate for budgeting arbitrary provider models. */
final class TokenEstimator {
    static int estimate(String text) {
        if (text == null || text.isEmpty()) return 0;
        int bytes = text.getBytes(StandardCharsets.UTF_8).length;
        int words = text.trim().isEmpty() ? 0 : text.trim().split("\\s+").length;
        return Math.max(1, Math.max((bytes + 2) / 3, (int) Math.ceil(words * 1.25)));
    }

    static String limit(String text, int tokenBudget) {
        if (text == null || text.isEmpty() || tokenBudget <= 0) return "";
        if (estimate(text) <= tokenBudget) return text;
        int low = 0, high = text.length();
        while (low < high) {
            int mid = (low + high + 1) >>> 1;
            if (estimate(text.substring(0, mid)) <= Math.max(0, tokenBudget - 8)) low = mid;
            else high = mid - 1;
        }
        return text.substring(0, low).trim() + " … [trimmed to fit the model context]";
    }

    static String limitTail(String text, int tokenBudget) {
        if (text == null || text.isEmpty() || tokenBudget <= 0) return "";
        if (estimate(text) <= tokenBudget) return text;
        String marker = "[earlier part of this message omitted] … ";
        int low = 0, high = text.length();
        while (low < high) {
            int mid = (low + high + 1) >>> 1;
            String candidate = marker + text.substring(text.length() - mid);
            if (estimate(candidate) <= tokenBudget) low = mid;
            else high = mid - 1;
        }
        return marker + text.substring(text.length() - low);
    }

    private TokenEstimator() {}
}
