package com.personalai.app
import org.junit.Assert.*
import org.junit.Test
class LocalEmbeddingEngineTest {
 @Test fun tensorInputBuffersAreDirectAndPreserveValues() {
  val buffer=LocalEmbeddingEngine.directLongBuffer(longArrayOf(101L,202L,303L))
  assertTrue(buffer.isDirect); assertEquals(101L,buffer.get()); assertEquals(202L,buffer.get()); assertEquals(303L,buffer.get())
 }
}
