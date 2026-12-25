package dev.aura.os
import org.junit.Assert.*
import org.junit.Test

class RelayPolicyTest {
    @Test fun httpsOnly() {
        assertEquals("https://relay.example/v1/ask",RelayPolicy.endpoint("https://relay.example/").toString())
        listOf("http://relay.example","https://a@evil.example","https://host.example/path",
            "https://host.example?key=foo","https://host.example#bad","file:///abc",
            "https://a.example:9000","").forEach { assertNull(it,RelayPolicy.endpoint(it)) }
        assertFalse(RelayPolicy.valid("short"))
        assertTrue(RelayPolicy.valid("a".repeat(40)))
    }
}
