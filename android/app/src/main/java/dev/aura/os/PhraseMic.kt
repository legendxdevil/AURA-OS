package dev.aura.os

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import android.os.BatteryManager
import android.os.PowerManager
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay

object PhraseMic {
    fun allowed(ctx: Context): Boolean {
        val power = ctx.getSystemService(PowerManager::class.java) ?: return false
        val battery = ctx.getSystemService(BatteryManager::class.java) ?: return false
        val level = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return PowerBudget.choose(power.isPowerSaveMode,level,power.currentThermalStatus,
            battery.isCharging) == PowerBudget.NORMAL
    }
    @android.annotation.SuppressLint("MissingPermission")
    suspend fun listen(ctx: Context, duration: Long, candidate: (Phrase) -> Boolean, accept: (VoiceSample) -> Boolean): VoiceSample? {
        require(duration in 1L..60000L && allowed(ctx))
        val mono = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val size = AudioRecord.getMinBufferSize(16000,mono,encoding)
        check(size > 0)
        val buffer = ShortArray(WakeMatch.BLOCK)
        val pcm = FloatArray(32000)
        var length = 0
        var quiet = 0
        var over = false
        val engine = SpeakerEngine(ctx)
        val stream = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,mono,encoding,maxOf(12800,size))
        try {
            stream.startRecording()
            check(stream.recordingState == AudioRecord.RECORDSTATE_RECORDING)
            val end = SystemClock.elapsedRealtime()+duration
            val window = PhraseWindow()
            var nextCheck = 0L
            var offset = 0
            while (SystemClock.elapsedRealtime() < end) {
                currentCoroutineContext().ensureActive()
                if (SystemClock.elapsedRealtime() >= nextCheck) {
                    check(allowed(ctx) && ModelResources.threads(ctx)>0)
                    nextCheck = SystemClock.elapsedRealtime()+1000
                }
                val n = stream.read(buffer,offset,buffer.size-offset,AudioRecord.READ_NON_BLOCKING)
                check(n >= 0)
                if (n == 0) { delay(if (length == 0 && duration > 5000L) 100L else 40L); continue }
                offset += n
                if (offset != buffer.size) continue
                offset = 0
                val frame = WakeMatch.frame(buffer)
                val phrase = window.push(frame)
                if (frame != null) quiet = 0 else quiet++
                if (frame != null || (length > 0 && quiet <= 15)) {
                    if (length+buffer.size <= pcm.size) {
                        for (s in buffer) pcm[length++] = s / 32768f
                    } else if (frame != null) over = true
                }
                if (quiet < 16) continue
                quiet = 0
                if (!over && phrase != null && phrase.size >= 25 && length >= 12800 && candidate(phrase)) {
                    val sample = VoiceSample(phrase,engine.vector(pcm,length))
                    currentCoroutineContext().ensureActive()
                    if (SystemClock.elapsedRealtime() < end && allowed(ctx) && accept(sample)) return sample
                }
                if (length > 0) pcm.fill(0f,0,length)
                length = 0
                over = false
            }
            return null
        } finally {
            pcm.fill(0f)
            buffer.fill(0)
            stream.release()
            engine.close()
        }
    }
}
