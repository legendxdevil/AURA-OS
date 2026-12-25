package dev.aura.os

import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

/** SystemUI owns tile placement and the confirmation sheet. */
@Composable
fun AddAuraTile(enabled: Boolean) {
    val host = LocalContext.current
    var pending by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val manual = "Open Quick Settings, tap Edit and add AURA."
    OutlinedButton({
        if (Build.VERSION.SDK_INT < 33) {
            status = manual
        } else {
            val manager = host.getSystemService(StatusBarManager::class.java)
            if (manager==null) status=manual
            else try {
                pending=true
                manager.requestAddTileService(ComponentName(host,AuraTile::class.java),
                    host.getString(R.string.app_name),Icon.createWithResource(host,R.drawable.ic_tile),
                    host.mainExecutor) { code ->
                        pending=false
                        status=when (code) {
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "AURA added to Quick Settings."
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "AURA is already in Quick Settings."
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> "Quick Settings unchanged."
                            else -> manual
                        }
                    }
            } catch (_: RuntimeException) {
                pending=false
                status=manual
            }
        }
    },enabled=enabled && !pending) { Text("Add Quick Settings tile") }
    if (status.isNotBlank()) Text(status,style=MaterialTheme.typography.bodySmall)
}
