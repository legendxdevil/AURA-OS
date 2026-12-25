package dev.aura.os

/** Best-effort duplicate rejection. A changing playback channel can defeat this check.
 * Keep at most four short sign sketches in this process, never the recording.
 */
class ReplayWindow {
    private data class Entry(val time: Long, val sketch: IntArray)
    private val recent = ArrayDeque<Entry>()
    private fun sketch(phrase: Phrase): IntArray {
        require(phrase.size in 15..100)
        return IntArray(phrase.size) { i ->
            val v = phrase[i]
            require(v.size==16 && v.all { it.isFinite() })
            var bits = 0
            for (k in v.indices) if (v[k]>0f) bits = bits or (1 shl k)
            bits
        }
    }
    private fun similar(a: IntArray,b: IntArray): Boolean {
        if (kotlin.math.abs(a.size-b.size)>2) return false
        for (shift in -2..2) {
            val from = maxOf(0,-shift)
            val end = minOf(a.size,b.size-shift)
            val allowed = ((end-from)*16)/64
            var differences = 0
            for (i in from until end) {
                differences += (a[i] xor b[i+shift]).countOneBits()
                if (differences>allowed) break
            }
            if (differences<=allowed) return true
        }
        return false
    }
    fun copied(known: List<VoiceSample>,phrase: Phrase): Boolean {
        val fingerprint = sketch(phrase)
        return known.any { similar(sketch(it.phrase),fingerprint) }
    }
    @Synchronized fun expire(now: Long) {
        while (recent.isNotEmpty() && now-recent.first().time >= 600000L) recent.removeFirst().sketch.fill(0)
    }
    @Synchronized fun acceptOnce(known: List<VoiceSample>,trial: VoiceSample,now: Long): Boolean {
        expire(now)
        if (copied(known,trial.phrase) || !VoiceProfile.accepts(known,trial)) return false
        val fingerprint = sketch(trial.phrase)
        if (recent.any { similar(it.sketch,fingerprint) }) return false
        if (recent.size==4) recent.removeFirst().sketch.fill(0)
        recent.addLast(Entry(now,fingerprint))
        return true
    }
    @Synchronized fun clear() {
        recent.forEach { it.sketch.fill(0) }
        recent.clear()
    }
    companion object { val wakes = ReplayWindow() }
}

/** Limit the expensive speaker network, while retaining the cheap phrase prefilter. */
class WakeBudget {
    private var next = 0L
    private var attempts = 0
    fun allow(now: Long): Boolean {
        if (now < next || attempts >= 5) return false
        attempts++
        next = now+3000L
        return true
    }
}
