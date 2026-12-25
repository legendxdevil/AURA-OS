package dev.aura.os

import android.Manifest
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

class WakeActivity : ComponentActivity() {
    private val vault by lazy { LocalVault(applicationContext,true) }
    private var status by mutableStateOf("")
    private var samples by mutableStateOf<List<VoiceSample>>(emptyList())
    private var saved by mutableStateOf(false)
    private var recording by mutableStateOf(false)
    private var task: Job? = null
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        status = if (it.values.all { ok -> ok }) "Ready. Tap again to start." else "Permission denied."
    }
    private fun ready(background: Boolean): Boolean {
        if (getSystemService(KeyguardManager::class.java)?.isDeviceLocked != false || !PhraseMic.allowed(this)) {
            status = "Unlock and check battery, heat and power saver."
            return false
        }
        val required = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (background && Build.VERSION.SDK_INT >= 33) required.add(Manifest.permission.POST_NOTIFICATIONS)
        if (required.any { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }) {
            permissions.launch(required.toTypedArray())
            return false
        }
        if (background && getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() != true) {
            status = "Enable notifications before starting."
            return false
        }
        return true
    }
    private fun service() = Intent(this,WakeService::class.java)
    private var approvedUntil = 0L
    private var auth: android.os.CancellationSignal? = null
    private fun authenticate(confirmed: () -> Unit) {
        if (auth != null) return
        if (getSystemService(KeyguardManager::class.java)?.isDeviceSecure != true) {
            status = "Set up a secure screen lock first."
            return
        }
        val signal = android.os.CancellationSignal()
        auth = signal
        val prompt = android.hardware.biometrics.BiometricPrompt.Builder(this)
            .setTitle("Manage AURA voice profile")
            .setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            .build()
        prompt.authenticate(signal,mainExecutor,object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult) {
                if (auth !== signal || signal.isCanceled) return
                auth = null
                if (!isFinishing && !isDestroyed) confirmed()
            }
            override fun onAuthenticationError(code: Int, message: CharSequence) {
                if (auth === signal) { auth = null; status = "No changes made." }
            }
        })
    }
    private fun capture(scope: CoroutineScope, authorized: Boolean = false) {
        if (!ready(false) || recording) return
        if (samples.isEmpty() && !authorized) {
            authenticate {
                status = "Verified. Tap Record again to start."
                approvedUntil = android.os.SystemClock.elapsedRealtime()+30000
            }
            return
        }
        approvedUntil = 0L
        stopService(service())
        recording = true
        status = "Say Hey AURA now, then pause."
        task = scope.launch {
            try {
                val phrase = withContext(Dispatchers.IO) { PhraseMic.listen(applicationContext,5000L,{ true }) { true } }
                if (phrase == null || trialWindow.copied(samples,phrase.phrase) || !VoiceProfile.consistent(samples,phrase)) {
                    status = "Too quiet, too long, repeated or inconsistent. Say it again."
                } else {
                    val updated = samples + listOf(phrase)
                    if (updated.size == 3) {
                        withContext(Dispatchers.IO) { vault.saveBytes(VoiceProfile.encode(updated)) }
                        ReplayWindow.wakes.clear()
                        saved = true
                        samples = emptyList()
                        status = "Saved on this device."
                    } else {
                        samples = updated
                        status = "Sample accepted. Repeat in the same voice."
                    }
                }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { status = "Could not record or save. Try again." }
            finally { recording = false }
        }
    }
    private val trialWindow = ReplayWindow()
    private var history by mutableStateOf<Map<SpeakerTrial,TrialStats>>(emptyMap())
    private fun trial(scope: CoroutineScope, kind: SpeakerTrial) {
        if (recording || !ready(false)) return
        stopService(service())
        recording = true
        status = "Testing ${kind.label}. Say Hey AURA once."
        task = scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val profile = VoiceProfile.decode(requireNotNull(vault.loadBytes()))
                    val sample = PhraseMic.listen(applicationContext,5000L,{ true }) { true }
                    sample?.let { trialWindow.acceptOnce(profile,it,android.os.SystemClock.elapsedRealtime()) }
                }
                val stats = (history[kind] ?: TrialStats()).record(kind,result)
                history = history + (kind to stats)
                status = when (result) {
                    true -> "Matched. No action taken."
                    false -> "Did not match."
                    null -> "No usable phrase. Retry."
                }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { status = "Test unavailable." }
            finally { recording = false }
        }
    }
    override fun onPause() {
        approvedUntil = 0L
        history = emptyMap()
        trialWindow.clear()
        task?.cancel()
        samples = emptyList()
        status = ""
        super.onPause()
    }
    override fun onDestroy() {
        auth?.cancel()
        auth = null
        super.onDestroy()
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            val scope = rememberCoroutineScope()
            LaunchedEffect(Unit) {
                saved = withContext(Dispatchers.IO) {
                    runCatching { vault.loadBytes()?.let { VoiceProfile.decode(it) } != null }.getOrDefault(false)
                }
            }
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Wake phrase",style=MaterialTheme.typography.headlineMedium)
                        Text("Say Hey AURA slowly three times. Use 1–2 seconds per sample. Each recording lasts up to five seconds. Only encrypted voice features are saved. Enroll again after upgrading from 0.10.")
                        Text("Experimental. Phrase and speaker must match. Four recent matches can be checked for repeats for 10 minutes in memory. Playback can still trigger a notification. No voice unlock.")
                        if (!saved) Button({ capture(scope,android.os.SystemClock.elapsedRealtime()<approvedUntil) },enabled=!recording) {
                            Text("Record sample ${samples.size+1} of 3")
                        }
                        if (saved) {
                            Text("Start a one-minute microphone session. Listening can continue with the screen locked. Use Stop in the notification to end early. Up to five speaker checks.")
                            Button({
                                if (ready(true)) {
                                    try {
                                        startForegroundService(service().setAction("listen"))
                                        status = "Check the microphone notification for session status."
                                    } catch (_: RuntimeException) { status = "Listening unavailable." }
                                }
                            },enabled=!recording) { Text("Listen for 1 minute") }
                            Text("Private tests · 5 seconds each. Use only consenting speakers and recordings. Counts clear when you leave.")
                            Row {
                                for (kind in SpeakerTrial.entries) {
                                    TextButton({ trial(scope,kind) },enabled=!recording) { Text(kind.label) }
                                }
                            }
                            for ((kind,stats) in history) {
                                val error = if (kind == SpeakerTrial.OWNER) "rejected" else "accepted"
                                Text("${kind.label} · $error ${stats.errors}/${stats.attempts} · unusable ${stats.unusable}")
                            }
                        }
                        OutlinedButton({
                            task?.cancel()
                            stopService(service())
                            status = "Stopped."
                        }) { Text("Stop listening") }
                        if (status.isNotBlank()) Text(status)
                        OutlinedButton({
                            recording = true
                            status = "Checking model…"
                            task = scope.launch {
                                try {
                                    val size = withContext(Dispatchers.IO) {
                                        SpeakerEngine(applicationContext).use { it.vector(FloatArray(16000),16000).size }
                                    }
                                    status = "Model ready · $size features"
                                } catch (e: CancellationException) { throw e }
                                  catch (_: Exception) { status = "Model unavailable." }
                                finally { recording = false }
                            }
                        }, enabled=!recording) { Text("Check model") }
                        TextButton({
                            stopService(service())
                            samples = emptyList()
                            authenticate { scope.launch {
                                val ok = withContext(Dispatchers.IO) { runCatching { vault.erase() }.isSuccess }
                                if (ok) { saved = false; history = emptyMap(); trialWindow.clear(); ReplayWindow.wakes.clear() }
                                status = if (ok) "Voice profile removed." else "Removal failed."
                            }
                        } },enabled=!recording) { Text("Delete voice profile") }
                        TextButton({ finish() }) { Text("Done") }
                    }
                }
            }
        }
    }
}
