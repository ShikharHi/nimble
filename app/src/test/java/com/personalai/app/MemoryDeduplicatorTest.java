package com.personalai.app;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class MemoryDeduplicatorTest {
    @Test public void exactDuplicateIsIgnoredRegardlessOfCase() {
        assertTrue(MemoryDeduplicator.isDuplicate(
                Collections.singletonList("Prefers concise answers"), "prefers concise answers"));
    }

    @Test public void nearDuplicateWithReorderedWordsIsIgnored() {
        assertTrue(MemoryDeduplicator.isDuplicate(
                Collections.singletonList("Prefers concise and clear answers"),
                "Clear concise answers are preferred"));
    }

    @Test public void partialFactDoesNotEraseAUsefulNewFact() {
        assertFalse(MemoryDeduplicator.isDuplicate(
                Collections.singletonList("Lives in India"),
                "Lives in India and studies computer science"));
    }

    @Test public void unrelatedFactsAreNotDuplicates() {
        assertFalse(MemoryDeduplicator.isDuplicate(
                Arrays.asList("Prefers concise answers", "Builds Android applications"),
                "Studies mathematics and physics"));
    }

    @Test public void blankCandidateIsRejected() {
        assertTrue(MemoryDeduplicator.isDuplicate(Collections.emptyList(), "   "));
    }
}
