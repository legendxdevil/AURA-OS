package dev.aura.os

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.os.RemoteException
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private val vault by lazy { LocalVault(applicationContext) }
    private var memoryVisible by mutableStateOf(false)
    private var draft by mutableStateOf("")
    private var listening by mutableStateOf(false)
    private var language by mutableStateOf("en-IN")
    private val dictation by lazy { Dictation(this) { value, message ->
        listening = false
        if (value != null) draft = value
        answer = message
    } }
    private val permission = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        answer = if (granted) "Tap Speak to start." else "Mic denied. Type instead."
    }
    private fun toggleMic() {
        if (listening) {
            dictation.stop()
            listening = false
            answer = ""
            return
        }
        when (dictation.gate()) {
            VoiceGate.LOCKED -> answer = getString(R.string.locked)
            VoiceGate.NO_ENGINE -> answer = "No on-device speech service. Type instead."
            VoiceGate.NEED_PERMISSION -> permission.launch(android.Manifest.permission.RECORD_AUDIO)
            VoiceGate.READY -> {
                suggestion = null
                listening = true
                answer = "Listening on device · " + dictation.budget().description
                dictation.start(language)
            }
        }
    }

    override fun onPause() {
        memoryVisible = false
        answer = ""
        generation++
        busy = false
        dictation.stop()
        if (listening) answer = ""
        listening = false
        super.onPause()
    }

    private val actions by lazy { DeviceActions(this) }
    private var choices by mutableStateOf<Map<Capability, Availability>>(emptyMap())
    private var pending by mutableStateOf<Capability?>(null)

    override fun onResume() {
        super.onResume()
        choices = Capability.entries.associateWith { actions.availability(it) }
    }

    private fun request(c: Capability) {
        if (actions.availability(c).usable) pending = c
        else answer = getString(R.string.unavailable)
    }

    private var reader by mutableStateOf<IAuraReader?>(null)
    private var suggestion by mutableStateOf<String?>(null)
    private var answer by mutableStateOf("")
    private var busy by mutableStateOf(false)
    private val worker = Executors.newSingleThreadExecutor()
    private var bound = false
    private var generation = 0

    private fun reset(message: String) {
        suggestion = null
        generation++
        reader = null
        busy = false
        answer = message
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            reset("")
            reader = IAuraReader.Stub.asInterface(service)
        }
        override fun onServiceDisconnected(name: ComponentName) = reset(getString(R.string.connecting))
        override fun onBindingDied(name: ComponentName) = reset(getString(R.string.unavailable))
        override fun onNullBinding(name: ComponentName) = reset(getString(R.string.unavailable))
    }

    override fun onStart() {
        super.onStart()
        reset(getString(R.string.connecting))
        bound = try {
            bindService(Intent(this, AuraService::class.java), connection, Context.BIND_AUTO_CREATE)
        } catch (_: SecurityException) { false }
        if (!bound) reset(getString(R.string.unavailable))
    }

    override fun onStop() {
        if (bound) unbindService(connection)
        pending = null
        bound = false
        draft = ""
        reset("")
        super.onStop()
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun ask(text: String) {
        suggestion = null
        Capabilities.match(text)?.let { request(it); return }
        val api = reader ?: return
        if (busy) return
        val token = generation
        busy = true
        answer = ""
        worker.execute {
            val lookup = MemoryRule.lookup(text)
            val result = if (lookup != null) {
                try { vault.read()[lookup] ?: "No saved entry for that label." }
                catch (_: Exception) { "Private memory unavailable." }
            } else try {
                OfflineIntent.reads(text).joinToString("\n") { api.read(it) ?: getString(R.string.unavailable) }
            }
                catch (_: RemoteException) { getString(R.string.unavailable) }
                catch (_: SecurityException) { getString(R.string.unavailable) }
            val hint = if (lookup == null && result == getString(R.string.unsupported)) OfflineIntent.suggest(text) else null
            runOnUiThread {
                if (token == generation) {
                    suggestion = if (text == draft) hint else null
                    answer = result
                    busy = false
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            val colors = if (isSystemInDarkTheme()) dynamicDarkColorScheme(this@MainActivity)
                else dynamicLightColorScheme(this@MainActivity)
            MaterialTheme(colorScheme = colors) {
                Surface(Modifier.fillMaxSize()) {
                    DevicePanel(reader != null && !busy && !listening, busy, answer, suggestion,
                        ::ask, choices, ::request, draft, { draft = it; suggestion = null },
                        { answer = ""; memoryVisible = true }, listening, ::toggleMic, language, { language = if (language == "en-IN") "hi-IN" else "en-IN" })
                    if (memoryVisible) MemoryPanel(vault) { memoryVisible = false }
                    pending?.let { item ->
                        AlertDialog(onDismissRequest = { pending = null },
                            title = { Text("Open " + item.label() + "?") },
                            text = { Text("AURA will open this screen. You control any changes.") },
                            confirmButton = { TextButton(onClick = {
                                pending = null
                                if (!actions.open(item)) answer = getString(R.string.unavailable)
                            }) { Text("Open") } },
                            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } })
                    }
                }
            }
        }
    }
}

@Composable
private fun DevicePanel(ready: Boolean, busy: Boolean, result: String, suggestion: String?, ask: (String) -> Unit, choices: Map<Capability, Availability>, request: (Capability) -> Unit,
    text: String, edit: (String) -> Unit, memory: () -> Unit, listening: Boolean, toggle: () -> Unit,
    language: String, changeLanguage: () -> Unit) {
    Column(Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState())
        .padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.heading), style = MaterialTheme.typography.headlineLarge)
        Text(stringResource(R.string.subtitle))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledTonalButton({ ask("time batao") }, enabled = ready) { Text(stringResource(R.string.time)) }
            FilledTonalButton({ ask("battery kitni hai") }, enabled = ready) { Text(stringResource(R.string.battery)) }
        }
        OutlinedTextField(value = text, onValueChange = { edit(it.take(256)) }, enabled = !listening,
            label = { Text(stringResource(R.string.prompt)) },
            supportingText = { Text(stringResource(R.string.example)) },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(toggle, enabled = ready || listening) { Text(if (listening) "Stop" else "Speak") }
            TextButton(changeLanguage, enabled = !listening) { Text(if (language == "hi-IN") "Hindi" else "English (India)") }
        }
        Button({ ask(text) }, enabled = ready && text.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.ask))
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (result.isNotBlank()) {
            Card(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(result, Modifier.padding(20.dp), style = MaterialTheme.typography.titleLarge)
            }
        }
        if (suggestion != null && !listening) {
            OutlinedButton({ ask(suggestion) }, enabled = ready) { Text("Did you mean: " + suggestion + "?") }
        }
        OutlinedButton(memory, enabled = !busy && !listening) { Text("Memory") }
        Text("Device shortcuts", style = MaterialTheme.typography.titleMedium)
        choices.forEach { (item, state) ->
            OutlinedButton({ request(item) }, enabled = state.usable && !busy && !listening,
                modifier = Modifier.fillMaxWidth()) {
                Text(item.label() + if (state.usable) "" else " (unavailable)")
            }
        }
        Text(stringResource(R.string.mic_off), style = MaterialTheme.typography.bodySmall)
    }
}

private fun Capability.label() = when (this) {
    Capability.DISPLAY -> "Display settings"
    Capability.BATTERY -> "Battery saver"
    Capability.WIFI -> "Wi-Fi settings"
    Capability.BLUETOOTH -> "Bluetooth settings"
    Capability.CAMERA -> "Camera"
    Capability.PLAY_STORE -> "Play Store"
}
