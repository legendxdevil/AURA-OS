package dev.aura.os

import android.app.role.RoleManager
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

@Composable
fun AssistantRoleButton(enabled: Boolean) {
    val context = LocalContext.current
    val manager = context.getSystemService(RoleManager::class.java)
    fun active() = manager?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
    var held by remember { mutableStateOf(active()) }
    var unavailable by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        held = active()
    }
    OutlinedButton({
        unavailable = false
        try {
            if (!active() && manager?.isRoleAvailable(RoleManager.ROLE_ASSISTANT) == true)
                picker.launch(manager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT))
            else picker.launch(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
        } catch (_: RuntimeException) { unavailable = true }
    },enabled = enabled) {
        Text(if (held) "Assistant settings" else "Choose default assistant")
    }
    if (unavailable) Text("Open Default apps in system settings to check available assistants.")
}
