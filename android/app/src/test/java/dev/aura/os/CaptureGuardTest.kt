package dev.aura.os
import org.junit.Assert.*
import org.junit.Test
class CaptureGuardTest {
    @Test fun onlyOneShutterPerVisibleAuthorizedRequest() {
        val guard = CaptureGuard()
        for (i in 0..7) {
            val ticket = guard.arm(5)!!
            assertNull(guard.arm(5))
            assertEquals(i == 7, guard.consume(ticket,i and 1 != 0,i and 2 != 0,i and 4 != 0))
            assertFalse(guard.consume(ticket,true,true,true))
        }
    }
    @Test fun cancellation() {
        val guard = CaptureGuard()
        assertNull(guard.arm(-1))
        assertNull(guard.arm(300))
        val old = guard.arm(10)!!
        guard.cancel()
        val latest = guard.arm(0)!!
        assertFalse(guard.consume(old,true,true,true))
        assertTrue(guard.consume(latest,true,true,true))
    }
}
