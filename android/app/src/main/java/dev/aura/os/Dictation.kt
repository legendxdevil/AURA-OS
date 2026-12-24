package dev.aura.os

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/** Foreground-only transcription. Never substitute a network speech engine. */
class Dictation(private val host: Activity, private val output: (String?, String) -> Unit) {
    private val session = VoiceSession()
    private val timer = Handler(Looper.getMainLooper())
    private var current: SpeechRecognizer? = null
    fun gate() = voiceGate(
        ReaderPolicy.readable(host.getSystemService(UserManager::class.java)?.isUserUnlocked,
            host.getSystemService(KeyguardManager::class.java)?.isDeviceLocked),
        SpeechRecognizer.isOnDeviceRecognitionAvailable(host),
        host.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    fun stop() {
        timer.removeCallbacksAndMessages(null)
        session.cancel()
        val old = current
        current = null
        if (watching) {
            watching = false
            host.getSystemService(android.os.PowerManager::class.java)?.removeThermalStatusListener(heat)
        }
        old?.destroy()
    }
    fun budget(): PowerBudget {
        val pm = host.getSystemService(android.os.PowerManager::class.java)
        val bm = host.getSystemService(android.os.BatteryManager::class.java)
        val raw = bm?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return PowerBudget.choose(pm?.isPowerSaveMode != false, ReaderPolicy.capacity(raw),
            pm?.currentThermalStatus ?: -1, bm?.isCharging == true)
    }
    private var watching = false
    private val heat = android.os.PowerManager.OnThermalStatusChangedListener { level ->
        if (level >= android.os.PowerManager.THERMAL_STATUS_SEVERE && current != null) {
            stop()
            output(null, "Phone is warm. Type instead.")
        }
    }
    fun start(language: String) {
        stop()
        if (gate() != VoiceGate.READY) return output(null, "Voice unavailable")
        val mode = budget()
        if (mode == PowerBudget.TYPE_ONLY) return output(null, mode.description)
        val token = session.begin()
        try {
            val engine = SpeechRecognizer.createOnDeviceSpeechRecognizer(host)
            current = engine
            host.getSystemService(android.os.PowerManager::class.java)?.let {
                it.addThermalStatusListener(host.mainExecutor, heat)
                watching = true
            }
            fun finish(text: String?, message: String) {
                if (current !== engine) return
                val accepted = if (gate() == VoiceGate.READY) session.accept(token, text) else null
                stop()
                output(accepted, if (accepted == null) message else "Review the text and tap Ask AURA.")
            }
            engine.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    val reason = when (error) {
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Offline language unavailable. Try another language."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                        else -> "Could not hear a command. Try again or type."
                    }
                    finish(null, reason)
                }
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    finish(text, "No usable speech. Try typing.")
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            timer.postDelayed({ finish(null, "Listening timed out.") }, mode.listeningMs)
            engine.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            })
        } catch (_: RuntimeException) {
            stop()
            output(null, "Offline speech unavailable. Type instead.")
        }
    }
}
