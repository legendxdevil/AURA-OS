package dev.aura.os

import org.junit.Assert.*
import org.junit.Test

class ReaderPolicyTest {
    @Test fun uidBoundary() {
        assertTrue(ReaderPolicy.sameCaller(10001, 10001))
        assertFalse(ReaderPolicy.sameCaller(110001, 10001))
        assertFalse(ReaderPolicy.sameCaller(-1, -1))
    }
    @Test fun lockedOrUnknownFailsClosed() {
        for (first in listOf(true,false,null)) for (locked in listOf(true,false,null))
            assertEquals(first == true && locked == false, ReaderPolicy.readable(first, locked))
    }
    @Test fun batteryRange() {
        for (x in listOf(null, Int.MIN_VALUE, -1, 101)) assertNull(ReaderPolicy.capacity(x))
        for (x in 0..100) assertEquals(x, ReaderPolicy.capacity(x))
    }
    @Test fun boundedText() {
        for (q in listOf(null, "", "  ", "a".repeat(257))) assertFalse(ReaderPolicy.valid(q))
        assertTrue(ReaderPolicy.valid("a".repeat(256)))
    }
}
