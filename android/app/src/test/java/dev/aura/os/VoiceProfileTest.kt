package dev.aura.os

import org.junit.Test
import org.junit.Assert.*

class VoiceProfileTest {
    private fun sample(word: Int=0, speaker: Int=0) = VoiceSample(
        List(40) { FloatArray(16) { if (it == word) 1f else 0f } },
        FloatArray(192) { if (it == speaker) 1f else 0f })
    private val saved = List(3) { sample() }
    @Test fun twoIndependentChecks() {
        val restored = VoiceProfile.decode(VoiceProfile.encode(saved))
        assertTrue(VoiceProfile.accepts(restored,sample()))
        assertFalse(VoiceProfile.accepts(restored,sample(speaker=1)))
        assertFalse(VoiceProfile.accepts(restored,sample(word=1)))
        assertFalse(VoiceProfile.accepts(restored.take(2),sample()))
        assertFalse(VoiceProfile.consistent(saved.take(2),sample(speaker=1)))
    }
    @Test fun invalidProfiles() {
        for (bytes in listOf(WakeMatch.pack(saved.map { it.phrase }),ByteArray(0),
            VoiceProfile.encode(saved).dropLast(1).toByteArray(),
            VoiceProfile.encode(listOf(sample(),sample(),sample(speaker=1))))) {
            assertTrue(runCatching { VoiceProfile.decode(bytes) }.isFailure)
        }
        for (v in listOf(FloatArray(192),FloatArray(191),FloatArray(192){ Float.NaN })) {
            assertTrue(runCatching { VoiceProfile.unit(v) }.isFailure)
        }
    }
}
