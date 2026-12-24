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
    private var reader by mutableStateOf<IAuraReader?>(null)
    private var answer by mutableStateOf("")
    private var busy by mutableStateOf(false)
    private val worker = Executors.newSingleThreadExecutor()
    private var bound = false
    private var generation = 0

    private fun reset(message: String) {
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
        bound = false
        reset("")
        super.onStop()
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun ask(text: String) {
        val api = reader ?: return
        if (busy) return
        val token = generation
        busy = true
        answer = ""
        worker.execute {
            val result = try { api.read(text) ?: getString(R.string.unavailable) }
                catch (_: RemoteException) { getString(R.string.unavailable) }
                catch (_: SecurityException) { getString(R.string.unavailable) }
            runOnUiThread {
                if (token == generation) {
                    answer = result
                    busy = false
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val colors = if (isSystemInDarkTheme()) dynamicDarkColorScheme(this@MainActivity)
                else dynamicLightColorScheme(this@MainActivity)
            MaterialTheme(colorScheme = colors) {
                Surface(Modifier.fillMaxSize()) {
                    DevicePanel(reader != null && !busy, busy, answer, ::ask)
                }
            }
        }
    }
}

@Composable
private fun DevicePanel(ready: Boolean, busy: Boolean, result: String, ask: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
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
        OutlinedTextField(value = text, onValueChange = { text = it.take(256) },
            label = { Text(stringResource(R.string.prompt)) },
            supportingText = { Text(stringResource(R.string.example)) },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Button({ ask(text) }, enabled = ready && text.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.ask))
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (result.isNotBlank()) {
            Card(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(result, Modifier.padding(20.dp), style = MaterialTheme.typography.titleLarge)
            }
        }
        Text(stringResource(R.string.mic_off), style = MaterialTheme.typography.bodySmall)
    }
}
