package com.personalai.app;

import org.junit.Test;
import java.nio.LongBuffer;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class LocalEmbeddingEngineTest {
    @Test public void tensorInputBuffersAreDirectAndPreserveValues() {
        LongBuffer buffer = LocalEmbeddingEngine.directLongBuffer(new long[]{101L, 202L, 303L});
        assertTrue(buffer.isDirect());
        assertEquals(101L, buffer.get());
        assertEquals(202L, buffer.get());
        assertEquals(303L, buffer.get());
    }
}
