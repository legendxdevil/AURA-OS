package dev.aura.os

import org.junit.Assert.*
import org.junit.Test

class WakeMatchTest {
    private fun feature(k: Int) = FloatArray(16) { if (it == k) 1f else 0f }
    private fun phrase(k: Int,n: Int=25) = List(n) { feature(k) }
    @Test fun matching() {
        val saved = List(3) { phrase(0) }
        val restored = WakeMatch.unpack(WakeMatch.pack(saved))
        assertTrue(WakeMatch.matches(restored,phrase(0,28)))
        assertFalse(WakeMatch.matches(restored,phrase(1)))
        assertFalse(WakeMatch.matches(restored,phrase(0,90)))
        assertFalse(WakeMatch.matches(restored.take(2),phrase(0)))
        assertFalse(WakeMatch.consistent(restored,phrase(1)))
        assertTrue(runCatching { WakeMatch.unpack(ByteArray(12)) }.isFailure)
        assertNull(WakeMatch.frame(ShortArray(320)))
    }
    @Test fun boundedWindow() {
        val w = PhraseWindow()
        repeat(101) { w.push(feature(1)) }
        repeat(16) { assertNull(w.push(null)) }
        repeat(25) { w.push(feature(1)) }
        repeat(15) { assertNull(w.push(null)) }
        assertEquals(25,w.push(null)?.size)
        assertNull(w.push(null))
    }
}
