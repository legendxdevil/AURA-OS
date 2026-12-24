package dev.aura.os
import org.junit.Assert.*
import org.junit.Test
class VoiceGateTest {
    @Test fun microphoneRequiresAllConditions() {
        for (n in 0..7) assertEquals(n == 7,
            voiceGate(n and 1 != 0,n and 2 != 0,n and 4 != 0) == VoiceGate.READY)
    }
    @Test fun staleOrDuplicateTranscriptCannotBeConsumed() {
        val s = VoiceSession()
        val first = s.begin()
        s.cancel()
        val second = s.begin()
        assertNull(s.accept(first,"open camera"))
        assertEquals("time batao",s.accept(second," time batao "))
        assertNull(s.accept(second,"open camera"))
        assertNull(s.accept(s.begin(),"  "))
        assertNull(s.accept(s.begin(),"x".repeat(257)))
    }
}
