package dev.aura.os

import org.junit.Test
import org.junit.Assert.*

class ReplayWindowTest {
    private fun sample(bit: Int=1, speaker: Int=0) = VoiceSample(
        List(40) { FloatArray(16) { if (it==0) .98f else if (it==bit) .15f else -.02f } },
        FloatArray(192) { if (it==speaker) 1f else 0f })
    private val saved = listOf(sample(1),sample(2),sample(3))
    @Test fun duplicateAndExpiry() {
        val gate = ReplayWindow()
        assertFalse(gate.acceptOnce(saved,sample(1),1))
        assertFalse(gate.acceptOnce(saved,sample(5,1),2))
        assertTrue(gate.acceptOnce(saved,sample(5),3))
        assertFalse(gate.acceptOnce(saved,sample(5),4))
        val shifted = sample(5).let { it.copy(phrase=it.phrase.drop(1)) }
        assertFalse(gate.acceptOnce(saved,shifted,5))
        assertTrue(gate.acceptOnce(saved,sample(5),600003))
        gate.clear()
        assertTrue(gate.acceptOnce(saved,sample(5),600004))
    }
    @Test fun boundedRetention() {
        val gate = ReplayWindow()
        for (i in 4..8) assertTrue(gate.acceptOnce(saved,sample(i),i.toLong()))
        assertTrue(gate.acceptOnce(saved,sample(4),9))
    }
    @Test fun capAndDelay() {
        val budget = WakeBudget()
        assertTrue(budget.allow(100))
        assertFalse(budget.allow(3099))
        for (i in 1L..4L) assertTrue(budget.allow(100+i*3000))
        assertFalse(budget.allow(50000))
    }
}
