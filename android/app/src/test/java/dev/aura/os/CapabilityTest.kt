package dev.aura.os
import org.junit.Assert.*
import org.junit.Test

class CapabilityTest {
    @Test fun requireAllChecks() {
        for (mask in 0..7) assertEquals(mask == 7,
            Availability(mask and 1 != 0, mask and 2 != 0, mask and 4 != 0).usable)
    }
    @Test fun exactPhrasesOnly() {
        val commands = listOf("display settings","battery settings","wifi settings",
            "bluetooth settings","camera kholo","open play store")
        assertEquals(Capability.entries.toList(),commands.map(Capabilities::match))
        for (text in commands) assertNull(Capabilities.match("mat " + text))
        assertNull(Capabilities.match("camera kholo aur photo lo"))
        assertNull(Capabilities.match("intent://other"))
    }
}
