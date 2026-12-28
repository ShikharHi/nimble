package com.personalai.app
import org.junit.Assert.*
import org.junit.Test
class MemoryDeduplicatorTest {
 @Test fun exactDuplicateIsIgnoredRegardlessOfCase() { assertTrue(MemoryDeduplicator.isDuplicate(listOf("Prefers concise answers"),"prefers concise answers")) }
 @Test fun reorderedNearDuplicateIsIgnored() { assertTrue(MemoryDeduplicator.isDuplicate(listOf("Prefers concise and clear answers"),"Answers concise clear prefers")) }
 @Test fun partialFactDoesNotEraseUsefulNewFact() { assertFalse(MemoryDeduplicator.isDuplicate(listOf("Lives in India"),"Lives in India and studies computer science")) }
 @Test fun unrelatedFactsAreNotDuplicates() { assertFalse(MemoryDeduplicator.isDuplicate(listOf("Prefers concise answers","Builds Android applications"),"Studies mathematics and physics")) }
 @Test fun blankCandidateIsRejected() { assertTrue(MemoryDeduplicator.isDuplicate(emptyList(),"   ")) }
 @Test fun shortFactsAreHandledCorrectly() { assertFalse(MemoryDeduplicator.isDuplicate(emptyList(),"AI")); assertTrue(MemoryDeduplicator.isDuplicate(listOf("AI"),"AI")) }
}
