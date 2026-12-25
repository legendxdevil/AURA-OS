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
    suspend fun listen(ctx: Context, duration: Long, accept: (Phrase) -> Boolean): Phrase? {
        require(duration in 1L..60000L && allowed(ctx))
        val mono = AudioFormat.CHANNEL_IN_MONO
        val pcm = AudioFormat.ENCODING_PCM_16BIT
        val size = AudioRecord.getMinBufferSize(16000,mono,pcm)
        check(size > 0)
        val buffer = ShortArray(WakeMatch.BLOCK)
        val stream = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,mono,pcm,maxOf(6400,size))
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
                    check(allowed(ctx))
                    nextCheck = SystemClock.elapsedRealtime()+1000
                }
                val n = stream.read(buffer,offset,buffer.size-offset,AudioRecord.READ_NON_BLOCKING)
                check(n >= 0)
                if (n == 0) { delay(40); continue }
                offset += n
                if (offset != buffer.size) continue
                offset = 0
                val phrase = window.push(WakeMatch.frame(buffer)) ?: continue
                if (accept(phrase)) return phrase
            }
            return null
        } finally {
            buffer.fill(0)
            stream.release()
        }
    }
}
