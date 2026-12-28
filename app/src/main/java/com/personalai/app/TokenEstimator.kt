package com.personalai.app

import java.nio.charset.StandardCharsets
import kotlin.math.ceil
import kotlin.math.max

/** Conservative dependency-free token budgeting for arbitrary provider models. */
object TokenEstimator {
    @JvmStatic fun estimate(text: String?): Int {
        if (text.isNullOrEmpty()) return 0
        val bytes = text.toByteArray(StandardCharsets.UTF_8).size
        val words = if (text.isBlank()) 0 else text.trim().split(Regex("\\s+")).size
        return max(1, max((bytes + 2) / 3, ceil(words * 1.25).toInt()))
    }

    @JvmStatic fun limit(text: String?, tokenBudget: Int): String {
        if (text.isNullOrEmpty() || tokenBudget <= 0) return ""
        if (estimate(text) <= tokenBudget) return text
        var low = 0; var high = text.length
        while (low < high) {
            val mid = (low + high + 1) ushr 1
            if (estimate(text.substring(0, mid)) <= max(0, tokenBudget - 8)) low = mid else high = mid - 1
        }
        return text.substring(0, low).trim() + " … [trimmed to fit the model context]"
    }

    @JvmStatic fun limitTail(text: String?, tokenBudget: Int): String {
        if (text.isNullOrEmpty() || tokenBudget <= 0) return ""
        if (estimate(text) <= tokenBudget) return text
        val marker = "[earlier part of this message omitted] … "
        var low = 0; var high = text.length
        while (low < high) {
            val mid = (low + high + 1) ushr 1
            if (estimate(marker + text.substring(text.length - mid)) <= tokenBudget) low = mid else high = mid - 1
        }
        return marker + text.substring(text.length - low)
    }
}
