package dev.aura.os

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MemoryPanel(vault: LocalVault, close: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf<Map<String,String>>(emptyMap()) }
    var working by remember { mutableStateOf(true) }
    var erase by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    fun run(change: () -> Map<String,String>) {
        working = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching(change) }
            status = if (result.isFailure) "Memory unavailable. Unlock and try again." else ""
            notes = result.getOrDefault(emptyMap())
            if (result.isSuccess) { name = ""; value = "" }
            working = false
        }
    }
    LaunchedEffect(vault) { run { vault.read() } }
    AlertDialog(onDismissRequest = { if (!working) close() }, title = { Text("Private memory") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Try “remember city as Jaipur”, “recall city” or “forget city”. Say “phir batao” within 90 seconds to repeat. Avoid passwords and codes.")
                OutlinedTextField(name,{ name=it.take(40) },label={Text("Label")},singleLine=true,enabled=!working)
                OutlinedTextField(value,{ value=it.take(160) },label={Text("Value")},singleLine=true,enabled=!working)
                Button(onClick={ val n=name; val v=value; run { vault.change(n,v) } },
                    enabled=!working && MemoryRule.canSave(notes.keys,name,value)) {
                    Text(if (notes.containsKey(MemoryRule.key(name) ?: "")) "Update" else "Save")
                }
                if (working) LinearProgressIndicator()
                if (status.isNotEmpty()) Text(status)
                for ((k,v) in notes) {
                    Text(k,style=MaterialTheme.typography.labelLarge)
                    Text(v)
                    Row {
                        TextButton({ name=k; value=v },enabled=!working) { Text("Edit") }
                        TextButton({ run { vault.change(k,null) } },enabled=!working) { Text("Delete") }
                    }
                }
                if (notes.isNotEmpty() || status.isNotEmpty()) {
                    TextButton({ erase=true },enabled=!working) { Text("Erase all") }
                }
            }
        }, confirmButton={ TextButton(close,enabled=!working) { Text("Done") } })
    if (erase) AlertDialog(onDismissRequest={ erase=false },title={ Text("Erase all saved entries?") },
        confirmButton={ TextButton({ erase=false; run { vault.erase(); emptyMap() } }) { Text("Erase") } },
        dismissButton={ TextButton({ erase=false }) { Text("Cancel") } })
}
