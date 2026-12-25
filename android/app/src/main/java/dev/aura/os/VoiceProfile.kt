package dev.aura.os

import java.nio.ByteBuffer
import kotlin.math.sqrt

data class VoiceSample(val phrase: Phrase,val embedding: FloatArray)

/** Pinned ECAPA space. These conservative experimental thresholds require device calibration. */
object VoiceProfile {
    private const val VERSION = 0x41555232
    private const val DIM = 192
    fun unit(v: FloatArray): FloatArray {
        require(v.size == DIM)
        val norm = sqrt(v.sumOf { it.toDouble()*it })
        require(norm.isFinite() && norm > 1e-7)
        return FloatArray(DIM) { (v[it]/norm).toFloat() }
    }
    private fun cosine(a: FloatArray,b: FloatArray) =
        a.indices.sumOf { a[it].toDouble()*b[it] }
    fun consistent(samples: List<VoiceSample>, trial: VoiceSample): Boolean {
        val v = unit(trial.embedding)
        return samples.size < 3 && WakeMatch.consistent(samples.map { it.phrase },trial.phrase) &&
            samples.all { cosine(unit(it.embedding),v) >= .55 }
    }
    fun accepts(saved: List<VoiceSample>, trial: VoiceSample): Boolean {
        if (saved.size != 3 || !WakeMatch.matches(saved.map { it.phrase },trial.phrase)) return false
        val v = unit(trial.embedding)
        val scores = saved.map { cosine(unit(it.embedding),v) }
        return scores.count { it >= .6 } >= 2 && scores.min() >= .45
    }
    fun encode(samples: List<VoiceSample>): ByteArray {
        val raw = WakeMatch.pack(samples.map { it.phrase })
        val out = ByteBuffer.allocate(4+3*DIM*4+raw.size).putInt(VERSION)
        for (sample in samples) for (x in unit(sample.embedding)) out.putFloat(x)
        return out.put(raw).array()
    }
    fun decode(bytes: ByteArray): List<VoiceSample> {
        val input = ByteBuffer.wrap(bytes)
        require(input.int == VERSION)
        val vectors = List(3) { unit(FloatArray(DIM) { input.float }) }
        val templates = WakeMatch.unpack(bytes.copyOfRange(input.position(),bytes.size))
        val result = templates.mapIndexed { i,t -> VoiceSample(t,vectors[i]) }
        for (i in result.indices) require(consistent(result.take(i),result[i]))
        return result
    }
}
