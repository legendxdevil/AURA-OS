package dev.aura.os
import org.junit.Assert.*
import org.junit.Test

class EntryPolicyTest {
    @Test fun externalEntry() {
        for (state in listOf(true,false,null)) assertEquals(Entry.DENY,entryPolicy(false,state))
        assertEquals(Entry.OPEN,entryPolicy(true,false))
        assertEquals(Entry.SHOW_UNLOCK,entryPolicy(true,true))
        assertEquals(Entry.SHOW_UNLOCK,entryPolicy(true,null))
    }
}
