package dev.aura.os

import android.app.KeyguardManager
import android.content.Context
import android.os.SystemClock
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject
import org.json.JSONArray
import java.io.File
import java.nio.LongBuffer

private fun JSONArray.ids() = List(length()) { getLong(it) }

private suspend fun classify(ctx: Context, query: String): String {
    val meta = JSONObject(ctx.assets.open("intent/tokens.json").bufferedReader().use { it.readText() })
    val lexicon = meta.getJSONObject("words")
    val tokens = meta.getJSONArray("prefix").ids().toMutableList()
    for (word in query.split(" ")) {
        if (!lexicon.has(word)) return "Unknown word. Try a shorter command."
        tokens += lexicon.getJSONArray(word).ids()
    }
    tokens += meta.getJSONArray("suffix").ids()
    val size = meta.getInt("size")
    require(size == 96)
    if (tokens.size > size) return "Too many tokens."
    val input = tokens.toLongArray().copyOf(size)
    val lease = ModelResources.reserve(ctx) ?: return "Model busy or memory low. Local commands still work."
    return lease.use { access ->
        val started = SystemClock.elapsedRealtime()
        val file = File.createTempFile("intent-", ".onnx",ctx.cacheDir)
        try {
            ctx.assets.open("intent/intent.onnx").use { src -> file.outputStream().use { src.copyTo(it) } }
            currentCoroutineContext().ensureActive()
            val env = OrtEnvironment.getEnvironment()
            OrtSession.SessionOptions().use { options ->
                options.setIntraOpNumThreads(access.threads)
                options.setInterOpNumThreads(1)
                env.createSession(file.absolutePath,options).use { session ->
                    currentCoroutineContext().ensureActive()
                    OnnxTensor.createTensor(env,LongBuffer.wrap(input),longArrayOf(1,size.toLong())).use { ids ->
                        val start = SystemClock.elapsedRealtime()
                        session.run(mapOf("ids" to ids)).use { output ->
                            val now = SystemClock.elapsedRealtime()
                            val buf = (output[0] as OnnxTensor).floatBuffer
                            require(buf.remaining() == size*9)
                            val scores = FloatArray(9) { buf.get((tokens.size-1)*9+it) }
                            val label = LabPolicy.label(query,scores)
                            val winner = scores.indices.maxBy { scores[it] }
                            if (query == "time batao") check(winner == meta.getInt("probe"))
                            "INT4 finished · $label\nInference ${now-start} ms · Total ${now-started} ms"
                        }
                    }
                }
            }
        } finally { file.delete() }
    }
}

@Composable
fun IntentLab(enabled: Boolean) {
    val ctx = LocalContext.current
    var available by remember { mutableStateOf(false) }
    LaunchedEffect(ctx) {
        available = withContext(Dispatchers.IO) {
            runCatching { ctx.assets.list("intent")?.contains("intent.onnx") == true }.getOrDefault(false)
        }
    }
    if (!available) return
    var show by remember { mutableStateOf(false) }
    OutlinedButton({ show=true },enabled=enabled) { Text("Intent lab") }
    if (!show) return
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("time batao") }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) show=false
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    AlertDialog(onDismissRequest={ show=false },title={ Text("Offline intent lab") },
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text("SmolLM2 · limited vocabulary. This test only displays a label. No actions or cloud access.")
                OutlinedTextField(input,{ input=it.take(160); result="" },singleLine=true,enabled=!running)
                if (running) LinearProgressIndicator()
                if (result.isNotBlank()) Text(result)
            }
        },
        confirmButton={
            val focus = LocalFocusManager.current
            TextButton({
                focus.clearFocus()
                val q = LabPolicy.normalize(input)
                result = ""
                if (q == null) result = "Please clarify. No model call."
                else {
                    running = true
                    scope.launch {
                        try {
                            val guard = ctx.getSystemService(KeyguardManager::class.java)
                            val answer = withContext(Dispatchers.IO) {
                                check(guard?.isDeviceLocked == false)
                                val pm = ctx.getSystemService(android.os.PowerManager::class.java)
                                if (pm == null || pm.isPowerSaveMode || pm.currentThermalStatus >= 2)
                                    "Model paused for battery or temperature."
                                else classify(ctx,q)
                            }
                            if (guard?.isDeviceLocked == false) result = answer
                        } catch (e: CancellationException) { throw e }
                          catch (_: Exception) { result = "Offline model unavailable." }
                        finally { running = false }
                    }
                }
            },enabled=!running && input.isNotBlank()) { Text("Run INT4") }
        },dismissButton={ TextButton({ show=false }) { Text("Close lab") } })
}
