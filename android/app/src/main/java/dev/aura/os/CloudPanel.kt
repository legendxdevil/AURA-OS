package dev.aura.os

import android.app.KeyguardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import java.net.URI
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.*
import org.json.JSONObject

object RelayPolicy {
    fun endpoint(origin: String): URI? = runCatching {
        val u = URI(origin)
        require(u.scheme == "https" && !u.host.isNullOrBlank() && u.rawUserInfo == null &&
            u.port in listOf(-1,443) && u.rawPath in listOf("","/") &&
            u.rawQuery == null && u.rawFragment == null && u.rawAuthority == u.host + (if(u.port == 443) ":443" else ""))
        u.resolve("/v1/ask")
    }.getOrNull()
    fun valid(key: String) = Regex("[A-Za-z0-9_-]{32,128}").matches(key)
}

private suspend fun query(ctx: Context, endpoint: URI, key: String, provider: String, prompt: String): String {
    require(provider == "openai" || provider == "anthropic")
    require(prompt.isNotBlank() && prompt.length <= 256 && RelayPolicy.valid(key))
    val conn = endpoint.toURL().openConnection() as HttpsURLConnection
    try {
        conn.instanceFollowRedirects = false
        conn.useCaches = false
        conn.connectTimeout = 8000
        conn.readTimeout = 25000
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.setRequestProperty("Authorization","Bearer $key")
        conn.setRequestProperty("Content-Type","application/json")
        val body = JSONObject().put("provider",provider).put("prompt",prompt).toString().toByteArray()
        conn.setFixedLengthStreamingMode(body.size)
        currentCoroutineContext().ensureActive()
        check(ctx.getSystemService(KeyguardManager::class.java)?.isDeviceLocked == false)
        conn.outputStream.use { it.write(body) }
        check(conn.responseCode == 200)
        val bytes = ByteArray(65537)
        var n = 0
        conn.inputStream.use { stream ->
            while (n < bytes.size) {
                currentCoroutineContext().ensureActive()
                val length = stream.read(bytes,n,bytes.size-n)
                if (length < 0) break
                n += length
            }
        }
        check(n in 1..65536)
        check(ctx.getSystemService(KeyguardManager::class.java)?.isDeviceLocked == false)
        return JSONObject(String(bytes,0,n,Charsets.UTF_8)).getString("answer").also {
            require(it.isNotBlank() && it.length <= 4096)
        }
    } finally { conn.disconnect() }
}

@Composable
fun CloudPanel(prompt: String, close: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var origin by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var provider by remember { mutableStateOf("openai") }
    var waiting by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    val endpoint = RelayPolicy.endpoint(origin)
    AlertDialog(onDismissRequest = close,
        title = { Text("Ask online") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Only the following prompt goes to your relay and selected API. Charges may apply.")
                Text(prompt,style=MaterialTheme.typography.titleMedium)
                if (result.isBlank() && !waiting) {
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        FilterChip(provider=="openai",{ provider="openai" },{ Text("OpenAI") })
                        FilterChip(provider=="anthropic",{ provider="anthropic" },{ Text("Claude") })
                    }
                    Text("Use your own trusted HTTPS relay. Never enter a provider API key.")
                    OutlinedTextField(origin,{ origin=it.take(255) },label={Text("https://relay.example")},singleLine=true)
                    OutlinedTextField(key,{ key=it.take(128) },label={Text("AURA relay token")},
                        visualTransformation=PasswordVisualTransformation(),singleLine=true)
                    if (endpoint != null) Text("Send to ${endpoint.host} → $provider")
                }
                if (waiting) {
                    LinearProgressIndicator()
                    Text("Closing hides the reply. A sent request cannot be undone.")
                }
                if (result.isNotBlank()) {
                    Text("Online reply · read only",style=MaterialTheme.typography.labelLarge)
                    Text(result)
                }
            }
        },confirmButton = {
            if (!waiting && result.isBlank()) TextButton(onClick={
                val destination = endpoint ?: return@TextButton
                val secret = key
                key = ""
                waiting = true
                scope.launch {
                    result = try {
                        withContext(Dispatchers.IO) { query(ctx,destination,secret,provider,prompt) }
                    } catch (e: CancellationException) { throw e }
                      catch (_: Exception) { "Online request failed. Check the relay and credentials." }
                    waiting = false
                }
            },enabled=endpoint != null && RelayPolicy.valid(key)) { Text("Send once") }
        },dismissButton={ TextButton(close) { Text("Close") } })
}
