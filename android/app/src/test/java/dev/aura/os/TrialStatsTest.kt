package dev.aura.os
import org.junit.Test
import org.junit.Assert.assertEquals

class TrialStatsTest {
    @Test fun rejectedOwnerAndAcceptedOutsiderAreErrors() {
        val start = TrialStats()
        assertEquals(TrialStats(1,1),start.record(SpeakerTrial.OWNER,false))
        assertEquals(TrialStats(1,0),start.record(SpeakerTrial.OWNER,true))
        for (type in listOf(SpeakerTrial.OTHER,SpeakerTrial.REPLAY)) {
            assertEquals(TrialStats(1,1),start.record(type,true))
            assertEquals(TrialStats(1,0),start.record(type,false))
            assertEquals(TrialStats(0,0,1),start.record(type,null))
        }
    }
}
