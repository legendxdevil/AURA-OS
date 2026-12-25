package dev.aura.os

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.io.Closeable
import java.io.File
import java.nio.FloatBuffer

/** One session per capture. No raw audio leaves memory. */
class SpeakerEngine(private val ctx: Context) : Closeable {
    private val env = OrtEnvironment.getEnvironment()
    private val session = lazy {
        val file = File.createTempFile("ecapa-", ".onnx", ctx.cacheDir)
        try {
            ctx.assets.open("speaker.onnx").use { src -> file.outputStream().use { src.copyTo(it) } }
            OrtSession.SessionOptions().use {
                it.setIntraOpNumThreads(2)
                it.setInterOpNumThreads(1)
                env.createSession(file.absolutePath,it)
            }
        } finally { file.delete() }
    }
    fun vector(pcm: FloatArray, n: Int): FloatArray {
        require(n in 12800..32000 && n <= pcm.size)
        OnnxTensor.createTensor(env,FloatBuffer.wrap(pcm,0,n),longArrayOf(1,n.toLong())).use { wav ->
            OnnxTensor.createTensor(env,floatArrayOf(1f)).use { lens ->
                session.value.run(mapOf("wav" to wav,"lens" to lens)).use { result ->
                    val output = (result[0] as OnnxTensor).floatBuffer
                    require(output.remaining()==192)
                    return VoiceProfile.unit(FloatArray(192).also { output.get(it) })
                }
            }
        }
    }
    override fun close() { if (session.isInitialized()) session.value.close() }
}
