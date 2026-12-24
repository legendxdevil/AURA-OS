package dev.aura.os

import org.junit.Assert.*
import org.junit.Test

class MemoryRuleTest {
    @Test fun explicitRecall() {
        assertEquals("desk color",MemoryRule.lookup(" Recall   DESK  color "))
        assertEquals("नाम",MemoryRule.lookup("याद है नाम"))
        assertNull(MemoryRule.lookup("send recall name"))
        assertNull(MemoryRule.lookup("recall name; delete"))
    }
    @Test fun limits() {
        val full = (1..32).map { it.toString() }.toSet()
        assertFalse(MemoryRule.canSave(full,"more","ok"))
        assertTrue(MemoryRule.canSave(full,"1","ok"))
        assertFalse(MemoryRule.canSave(full,"1",""))
        assertFalse(MemoryRule.canSave(emptySet(),"name","a".repeat(161)))
    }
}
