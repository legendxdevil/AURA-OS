package dev.aura.os

enum class SpeakerTrial(val label: String) { OWNER("Owner"), OTHER("Other"), REPLAY("Replay") }

data class TrialStats(val attempts: Int = 0,val errors: Int = 0,val unusable: Int = 0) {
    fun record(kind: SpeakerTrial, matched: Boolean?): TrialStats {
        if (matched == null) return copy(unusable=unusable+1)
        val correct = matched == (kind == SpeakerTrial.OWNER)
        return copy(attempts=attempts+1,errors=errors+if (correct) 0 else 1)
    }
}
