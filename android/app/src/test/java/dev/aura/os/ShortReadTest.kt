package dev.aura.os
import org.junit.Test
import org.junit.Assert.assertEquals

class ShortReadTest {
    @Test fun directReads() {
        assertEquals(listOf("battery status"),OfflineIntent.reads("battery"))
        assertEquals(listOf("time batao"),OfflineIntent.reads("समय"))
        assertEquals(listOf("battery mat dikhao"),OfflineIntent.reads("battery mat dikhao"))
    }
}
