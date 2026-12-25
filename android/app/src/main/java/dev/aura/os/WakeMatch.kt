package dev.aura.os

import kotlin.math.*
import java.nio.ByteBuffer

typealias Phrase = List<FloatArray>

/** Experimental text-dependent wake filter. Never use this as an identity credential. */
object WakeMatch {
    const val BLOCK = 320 // 20 ms at 16 kHz
    private val bins = intArrayOf(3,4,5,6,8,10,13,16,20,26,33,42,53,67,85,108)
    private val coeff = bins.map { 2*cos(2*PI*it/BLOCK) }
    private val window = DoubleArray(BLOCK) { .5-.5*cos(2*PI*it/(BLOCK-1)) }

    fun frame(samples: ShortArray): FloatArray? {
        require(samples.size == BLOCK)
        var energy = 0L
        for (s in samples) energy += s.toLong()*s
        if (energy < BLOCK*220L*220L) return null
        val v = FloatArray(bins.size) { k ->
            var a = 0.0
            var b = 0.0
            val c = coeff[k]
            for (i in samples.indices) {
                val t = samples[i]*window[i]+c*a-b
                b = a
                a = t
            }
            ln(1.0+max(0.0,a*a+b*b-c*a*b)).toFloat()
        }
        val avg = v.average().toFloat()
        for (i in v.indices) v[i] -= avg
        val norm = sqrt(v.sumOf { it.toDouble()*it }).toFloat()
        if (norm < .01f) return null
        for (i in v.indices) v[i] /= norm
        return v
    }

    private fun distance(a: Phrase,b: Phrase): Float {
        if (a.size !in 15..100 || b.size !in 15..100 ||
            min(a.size,b.size)*2 < max(a.size,b.size)) return Float.POSITIVE_INFINITY
        var prev = FloatArray(b.size+1) { Float.POSITIVE_INFINITY }
        var next = prev.copyOf()
        prev[0] = 0f
        for (x in a) {
            next[0] = Float.POSITIVE_INFINITY
            for ((j,y) in b.withIndex()) {
                var dot = 0f
                for (i in bins.indices) dot += x[i]*y[i]
                next[j+1] = (1f-dot).coerceAtLeast(0f) + minOf(prev[j],prev[j+1]+.12f,next[j]+.12f)
            }
            val tmp = prev
            prev = next
            next = tmp
        }
        return prev.last()/max(a.size,b.size)
    }
    fun consistent(saved: List<Phrase>, trial: Phrase) =
        trial.size in 15..100 && saved.all { distance(it,trial) < .52f }

    fun matches(saved: List<Phrase>, trial: Phrase) =
        saved.size == 3 && saved.count { distance(it,trial) < .44f } >= 2

    fun pack(saved: List<Phrase>): ByteArray {
        require(saved.size == 3)
        val bytes = ByteBuffer.allocate(4*saved.sumOf { 1+it.size*bins.size })
        for (phrase in saved) {
            require(phrase.size in 15..100)
            bytes.putInt(phrase.size)
            for (v in phrase) {
                require(v.size == bins.size)
                for (x in v) bytes.putFloat(x)
            }
        }
        return bytes.array()
    }
    fun unpack(bytes: ByteArray): List<Phrase> {
        val input = ByteBuffer.wrap(bytes)
        val saved = List(3) {
            val n = input.int
            require(n in 15..100)
            List(n) {
                val v = FloatArray(bins.size) { input.float }
                require(v.sumOf { it.toDouble()*it } in .99..1.01)
                v
            }
        }
        require(!input.hasRemaining())
        return saved
    }
}

class PhraseWindow {
    private val frames = mutableListOf<FloatArray>()
    private var quiet = 0
    private var overflow = false
    fun push(frame: FloatArray?): Phrase? {
        if (frame != null) {
            quiet = 0
            if (frames.size == 100) overflow = true else frames.add(frame)
            return null
        }
        if (++quiet < 16) return null
        val result = if (!overflow && frames.size >= 15) frames.toList() else null
        frames.clear()
        overflow = false
        quiet = 0
        return result
    }
}
