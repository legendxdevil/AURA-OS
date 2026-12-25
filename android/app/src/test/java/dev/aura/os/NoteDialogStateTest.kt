package dev.aura.os

import org.junit.Assert.*
import org.junit.Test

class NoteDialogStateTest {
    @Test fun bounded() {
        val state=NoteDialogState()
        val save=checkNotNull(state.edit("Yaad rakho City = New Delhi",100))
        assertEquals("city",save.label)
        assertEquals("New Delhi",save.value)
        assertTrue(save.valid(30099))
        assertFalse(save.valid(30100))
        assertNull(state.lookup("repeat that",110))
        state.focus(save.label,150)
        assertEquals("city",state.lookup("phir batao",90149))
        assertEquals("city",state.edit("forget it",200)?.label)
        assertNull(state.edit("forget it",90150))
        state.reset()
        assertNull(state.lookup("repeat that",300))
    }
    @Test fun singleExplicitEdits() {
        val state=NoteDialogState()
        assertEquals("Jaipur",state.edit("remember city as Jaipur",0)?.value)
        assertEquals("दिल्ली",state.edit("याद रखो शहर = दिल्ली",0)?.value)
        for (q in listOf("forget all","forget everything","forget it","remember = empty","remember a =  ","remember a = "+"b".repeat(161),"forget x!"))
            assertNull(q,state.edit(q,0))
    }
}
