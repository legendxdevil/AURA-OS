package dev.aura.os
import org.junit.Assert.*
import org.junit.Test
class PowerBudgetTest {
    @Test fun boundaries() {
        assertEquals(12000L,PowerBudget.choose(false,21,0,false).listeningMs)
        assertEquals(6000L,PowerBudget.choose(false,20,0,false).listeningMs)
        assertEquals(6000L,PowerBudget.choose(true,80,0,true).listeningMs)
        assertEquals(6000L,PowerBudget.choose(false,null,0,false).listeningMs)
        assertEquals(6000L,PowerBudget.choose(false,65,2,true).listeningMs)
        assertEquals(0L,PowerBudget.choose(false,5,1,false).listeningMs)
        assertEquals(12000L,PowerBudget.choose(false,5,1,true).listeningMs)
    }
    @Test fun severeAlwaysStops() {
        for (temperature in 3..6) for (battery in 0..100) for (charging in listOf(true,false))
            assertEquals(PowerBudget.TYPE_ONLY, PowerBudget.choose(false,battery,temperature,charging))
    }
}
