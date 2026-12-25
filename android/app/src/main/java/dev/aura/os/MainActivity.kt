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
    private var plan by mutableStateOf<List<String>>(emptyList())
    private var online by mutableStateOf<String?>(null)
    private var preview by mutableStateOf<String?>(null)
    private val contextNote = NoteDialogState()
    private var editNote by mutableStateOf<NoteDialogState.Edit?>(null)
    private fun now() = android.os.SystemClock.elapsedRealtime()
    private var memoryVisible by mutableStateOf(false)
    private var draft by mutableStateOf("")
    private var listening by mutableStateOf(false)
    private var language by mutableStateOf("en-IN")
    private val preferences by lazy { getSharedPreferences("voice", Context.MODE_PRIVATE) }
    private var challengeEnabled by mutableStateOf(false)
    private var challenge: String? = null
    private val dictation by lazy { Dictation(this) { value, message ->
        listening = false
        val code = challenge
        challenge = null
        val accepted = if (code != null && value != null) SpokenPrompt.parse(value,code) else value
        if (accepted != null) draft = accepted
        answer = if (value != null && accepted == null) "Spoken code mismatch. Tap Speak to retry." else message
    } }
    private val permission = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        answer = if (granted) "Tap Speak to start." else "Mic denied. Type instead."
    }
    private fun toggleMic() {
        if (listening) {
            challenge = null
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
                stopService(Intent(this,WakeService::class.java))
                suggestion = null
                listening = true
                val code = if (challengeEnabled) SpokenPrompt.fresh() else null
                challenge = code
                if (code != null) draft = ""
                answer = if (code == null) "Listening on device · " + dictation.budget().description
                    else "Say Hey AURA " + code.toList().joinToString(" ") + " followed by your command."
                dictation.start(language)
            }
        }
    }

    override fun onPause() {
        challenge = null
        plan = emptyList()
        pending = null
        online = null
        preview = null
        contextNote.reset()
        editNote = null
        memoryVisible = false
        if (contextNote.isNote(draft)) draft = ""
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

    private fun confirmNote(change: NoteDialogState.Edit) {
        if (change !== editNote || busy || listening) return
        editNote=null
        draft=""
        answer=""
        contextNote.reset()
        val token = generation
        if (!change.valid(now())) { answer="Confirmation expired."; return }
        busy=true
        worker.execute {
            val ok=runCatching {
                check(change.valid(now()))
                vault.change(change.label,change.value)
            }.isSuccess
            runOnUiThread {
                if (token == generation) {
                    if (ok && change.value!=null) contextNote.focus(change.label,now())
                    busy=false
                    answer=when {
                        !ok -> "Could not change private memory. Check the lock and available space."
                        change.value==null -> "Entry removed."
                        else -> "Entry saved. Try phir batao."
                    }
                }
            }
        }
    }

    private fun ask(text: String) {
        suggestion = null
        if (busy || listening) return
        contextNote.edit(text,now())?.let {
            editNote=it
            answer=""
            return
        }
        val lookup = contextNote.lookup(text,now())
        if (contextNote.isNote(text) && lookup==null) {
            answer="Specify one label. Try remember city as Jaipur or recall city."
            return
        }
        if (lookup==null) contextNote.reset()
        val steps = if (lookup==null) TaskPlan.parse(text) else null
        if (steps != null && steps.any { Capabilities.match(it) != null }) {
            answer = ""
            plan = steps
            return
        }
        Capabilities.match(text)?.let { request(it); return }
        val api = reader ?: return
        if (busy) return
        val token = generation
        busy = true
        answer = ""
        worker.execute {
            var found=false
            val result = if (lookup != null) {
                try { vault.read()[lookup]?.also { found=true } ?: "No saved entry for that label." }
                catch (_: Exception) { "Private memory unavailable." }
            } else try {
                (steps ?: OfflineIntent.reads(text)).joinToString("\n") { api.read(it) ?: getString(R.string.unavailable) }
            }
                catch (_: RemoteException) { getString(R.string.unavailable) }
                catch (_: SecurityException) { getString(R.string.unavailable) }
            val hint = if (lookup == null && result == getString(R.string.unsupported)) OfflineIntent.suggest(text) else null
            runOnUiThread {
                if (token == generation) {
                    if (lookup!=null) {
                        if (found) contextNote.focus(lookup,now()) else contextNote.reset()
                    }
                    suggestion = if (text == draft) hint else null
                    answer = result
                    busy = false
                }
            }
        }
    }

    private fun sharePrompt(prompt: String): Boolean {
        if (prompt != draft || prompt.isBlank() || listening || busy || isFinishing || isDestroyed) return false
        if (getSystemService(android.app.KeyguardManager::class.java)?.isDeviceLocked != false) return false
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT,prompt)
        }
        return try {
            startActivity(Intent.createChooser(send,"Share prompt"))
            true
        } catch (_: android.content.ActivityNotFoundException) { false }
          catch (_: SecurityException) { false }
    }

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        challengeEnabled = preferences.getBoolean("challenge",false)
        enableEdgeToEdge()
        setContent {
            val colors = if (isSystemInDarkTheme()) dynamicDarkColorScheme(this@MainActivity)
                else dynamicLightColorScheme(this@MainActivity)
            MaterialTheme(colorScheme = colors) {
                Surface(Modifier.fillMaxSize()) {
                    DevicePanel(reader != null && !busy && !listening, busy, answer, suggestion,
                        ::ask, choices, ::request, draft, { draft = it; suggestion = null },
                        { contextNote.reset(); answer = ""; memoryVisible = true }, { preview = draft }, { online = draft }, challengeEnabled, {
                            challengeEnabled = it
                            preferences.edit().putBoolean("challenge",it).apply()
                        }, listening, ::toggleMic, language, { language = if (language == "en-IN") "hi-IN" else "en-IN" })
                    editNote?.let { change ->
                        LaunchedEffect(change) {
                            kotlinx.coroutines.delay(30000L)
                            if (editNote===change) { editNote=null; answer="Confirmation expired." }
                        }
                        AlertDialog(onDismissRequest={ editNote=null },
                            title={ Text(if (change.value==null) "Delete one entry?" else "Save private entry?") },
                            text={ Column(Modifier.verticalScroll(rememberScrollState())) {
                                Text(change.label,style=MaterialTheme.typography.titleMedium)
                                change.value?.let {
                                    Text(it)
                                    Text("Replaces any existing value for this label on this device.")
                                }
                            } },
                            confirmButton={ TextButton({ confirmNote(change) }) {
                                Text(if(change.value==null) "Confirm deletion" else "Save entry")
                            } },
                            dismissButton={ TextButton({ editNote=null }) { Text("Cancel") } })
                    }
                    if (plan.isNotEmpty()) AlertDialog(
                        onDismissRequest = { plan = emptyList() },
                        title = { Text("Review steps") },
                        text = {
                            Column(Modifier.verticalScroll(rememberScrollState())) {
                                Text("Run one step at a time. Leaving AURA clears this list.")
                                plan.forEachIndexed { index, step ->
                                    OutlinedButton(onClick = {
                                        plan = plan.drop(1)
                                        ask(step)
                                    }, enabled = index == 0 && !busy && reader != null) {
                                        Text("Step ${index+1} · $step")
                                    }
                                }
                                if (answer.isNotBlank()) Text(answer)
                            }
                        },
                        confirmButton = { TextButton({ plan = emptyList() }) { Text("Discard steps") } })
                    online?.let { CloudPanel(it) { online = null } }
                    preview?.let { prompt ->
                        AlertDialog(onDismissRequest = { preview = null },
                            title = { Text("Share this prompt?") },
                            text = {
                                Column(Modifier.verticalScroll(rememberScrollState())) {
                                    Text(prompt,style=MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(12.dp))
                                    Text("Only this text goes to Android’s share sheet. Choose a trusted app such as ChatGPT or Claude if available. It may send your text online.")
                                }
                            },
                            confirmButton = { TextButton({
                                preview = null
                                if (!sharePrompt(prompt)) answer = "Sharing unavailable. Check your screen lock and installed apps."
                            }) { Text("Choose app") } },
                            dismissButton = { TextButton({ preview = null }) { Text("Cancel") } })
                    }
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
    text: String, edit: (String) -> Unit, memory: () -> Unit, share: () -> Unit, cloud: () -> Unit, challengeEnabled: Boolean, setChallenge: (Boolean) -> Unit, listening: Boolean, toggle: () -> Unit,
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
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Checkbox(challengeEnabled,setChallenge,enabled = !listening)
            Text("Require Hey AURA + fresh code",style = MaterialTheme.typography.bodyMedium)
        }
        if (challengeEnabled) Text("Checks spoken words only. Anyone who sees the code can say it.",
            style = MaterialTheme.typography.bodySmall)
        val focus = androidx.compose.ui.platform.LocalFocusManager.current
        Button({ focus.clearFocus(); ask(text) }, enabled = ready && text.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(memory, enabled = !busy && !listening) { Text("Memory") }
            OutlinedButton(share, enabled = ready && text.isNotBlank()) { Text("Share prompt") }
        }
        val context = androidx.compose.ui.platform.LocalContext.current
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ context.startActivity(Intent(context,WakeActivity::class.java)) },
                enabled = !busy && !listening) { Text("Wake phrase") }
            OutlinedButton(cloud, enabled=ready && text.isNotBlank()) { Text("Ask online") }
        }
        IntentLab(!busy && !listening)
        AssistantRoleButton(!busy && !listening)
        AddAuraTile(!busy && !listening)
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
