package dev.aura.os

import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** No caller extras, text, voice recordings or device data cross the keyguard. */
class AssistantEntry : ComponentActivity() {
    private val guard by lazy { getSystemService(KeyguardManager::class.java) }
    private var waiting by mutableStateOf(false)
    private var opened = false
    private fun launchPanel() {
        if (opened || isFinishing || isDestroyed || guard?.isDeviceLocked != false) return
        opened = true
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        finish()
    }
    private fun unlock() {
        val manager = guard ?: return
        if (!manager.isDeviceLocked) { launchPanel(); return }
        waiting = true
        manager.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() { waiting = false; launchPanel() }
            override fun onDismissCancelled() { waiting = false }
            override fun onDismissError() { waiting = false }
        })
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        when (entryPolicy(intent.action == Intent.ACTION_ASSIST, guard?.isDeviceLocked)) {
            Entry.DENY -> { finish(); return }
            Entry.OPEN -> { launchPanel(); if (!opened) finish(); return }
            Entry.SHOW_UNLOCK -> Unit
        }
        setContent {
            MaterialTheme(colorScheme = dynamicDarkColorScheme(this@AssistantEntry)) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().padding(28.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("AURA", style = MaterialTheme.typography.displayMedium)
                        Spacer(Modifier.height(24.dp))
                        Text("Unlock to use your assistant.")
                        Spacer(Modifier.height(16.dp))
                        Button({ unlock() }, enabled = !waiting && guard != null) { Text("Unlock") }
                        TextButton({ finish() }) { Text("Cancel") }
                    }
                }
            }
        }
    }
}
