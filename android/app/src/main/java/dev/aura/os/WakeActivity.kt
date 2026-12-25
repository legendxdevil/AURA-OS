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
    private var samples by mutableStateOf<List<Phrase>>(emptyList())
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
    private fun capture(scope: CoroutineScope) {
        if (!ready(false) || recording) return
        stopService(service())
        recording = true
        status = "Say Hey AURA now, then pause."
        task = scope.launch {
            try {
                val phrase = withContext(Dispatchers.IO) { PhraseMic.listen(applicationContext,5000L) { true } }
                if (phrase == null || !WakeMatch.consistent(samples,phrase)) {
                    status = "Too quiet, too long or inconsistent. Try again."
                } else {
                    val updated = samples + listOf(phrase)
                    if (updated.size == 3) {
                        withContext(Dispatchers.IO) { vault.saveBytes(WakeMatch.pack(updated)) }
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
    override fun onPause() {
        task?.cancel()
        samples = emptyList()
        status = ""
        super.onPause()
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            val scope = rememberCoroutineScope()
            LaunchedEffect(Unit) {
                saved = withContext(Dispatchers.IO) {
                    runCatching { vault.loadBytes()?.let { WakeMatch.unpack(it) } != null }.getOrDefault(false)
                }
            }
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Wake phrase",style=MaterialTheme.typography.headlineMedium)
                        Text("Record Hey AURA three times. Each tap listens for up to five seconds. Only encrypted sound features are saved. Leaving discards incomplete samples.")
                        Text("Experimental. Similar voices and recordings may match. A match only posts a notification. AURA never unlocks your phone.")
                        if (!saved) Button({ capture(scope) },enabled=!recording) {
                            Text("Record sample ${samples.size+1} of 3")
                        }
                        if (saved) {
                            Text("Start a one-minute microphone session. Listening can continue with the screen locked. Use Stop in the notification to end early.")
                            Button({
                                if (ready(true)) {
                                    try {
                                        startForegroundService(service().setAction("listen"))
                                        status = "Check the microphone notification for session status."
                                    } catch (_: RuntimeException) { status = "Listening unavailable." }
                                }
                            }) { Text("Listen for 1 minute") }
                        }
                        OutlinedButton({
                            task?.cancel()
                            stopService(service())
                            status = "Stopped."
                        }) { Text("Stop listening") }
                        if (status.isNotBlank()) Text(status)
                        TextButton({
                            stopService(service())
                            samples = emptyList()
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) { runCatching { vault.erase() }.isSuccess }
                                if (ok) saved = false
                                status = if (ok) "Voice profile removed." else "Removal failed."
                            }
                        },enabled=!recording) { Text("Delete voice profile") }
                        TextButton({ finish() }) { Text("Done") }
                    }
                }
            }
        }
    }
}
