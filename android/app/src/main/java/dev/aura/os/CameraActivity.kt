package dev.aura.os

import android.Manifest
import android.app.KeyguardManager
import android.content.ContentValues
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class CameraActivity : ComponentActivity() {
    private val guard = CaptureGuard()
    private var countdown: Job? = null
    private var provider: ProcessCameraProvider? = null
    private var capture by mutableStateOf<ImageCapture?>(null)
    private var status by mutableStateOf("Opening camera")
    private var seconds by mutableIntStateOf(0)
    private var remaining by mutableIntStateOf(0)
    private var saving by mutableStateOf(false)
    private var front by mutableStateOf(false)
    private var flash by mutableStateOf(false)
    private var canFlash by mutableStateOf(false)
    private var switchable by mutableStateOf(false)
    private var permitted by mutableStateOf(false)
    private lateinit var preview: PreviewView
    private val request = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        permitted = it
        if (!it) status = "Camera permission required for preview."
        else connect()
    }
    private fun allowed() = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    private fun unlocked() = getSystemService(KeyguardManager::class.java)?.isDeviceLocked == false
    private fun visible() = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    private fun connect() {
        val p = provider ?: return
        if (!visible() || !allowed() || !unlocked()) return
        capture = null
        flash = false
        try {
            p.unbindAll()
            val rear = p.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
            val selfie = p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
            switchable = rear && selfie
            if (!switchable) front = !rear
            val lens = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            val view = Preview.Builder().build().also { it.setSurfaceProvider(preview.surfaceProvider) }
            val photo = ImageCapture.Builder().setFlashMode(ImageCapture.FLASH_MODE_OFF).build()
            val camera = p.bindToLifecycle(this, lens, view, photo)
            canFlash = camera.cameraInfo.hasFlashUnit()
            capture = photo
            status = "Preview only. Tap Shutter to save."
        } catch (_: Exception) { status = "Camera unavailable. Close other camera apps and retry." }
    }
    private fun cancelTimer() {
        countdown?.cancel()
        guard.cancel()
        remaining = 0
    }
    private fun shoot() {
        val photo = capture ?: return
        if (saving) return
        val ticket = guard.arm(seconds) ?: return
        countdown = lifecycleScope.launch {
            for (i in seconds downTo 1) { remaining = i; delay(1000) }
            remaining = 0
            if (!guard.consume(ticket, visible(), unlocked(), allowed()) || photo !== capture) {
                status = "Capture cancelled"
                return@launch
            }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "AURA_" + System.currentTimeMillis() + ".jpg")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/AURA")
            }
            val output = ImageCapture.OutputFileOptions.Builder(contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values).build()
            saving = true
            status = "Saving..."
            try {
                photo.flashMode = if (flash && canFlash) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                photo.takePicture(output, mainExecutor, object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                        saving = false
                        status = if (result.savedUri != null) "Saved to Pictures/AURA" else "Save not confirmed"
                    }
                    override fun onError(error: ImageCaptureException) {
                        saving = false
                        status = "Could not save photo"
                    }
                })
            } catch (_: RuntimeException) { saving = false; status = "Capture failed" }
        }
    }
    override fun onResume() {
        super.onResume()
        permitted = allowed()
        if (permitted) connect() else status = "Allow camera to see a preview."
    }
    override fun onPause() {
        cancelTimer()
        capture = null
        provider?.unbindAll()
        super.onPause()
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        preview = PreviewView(this)
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (!isDestroyed && !isFinishing) {
                try { provider = future.get(); connect() }
                catch (_: Exception) { status = "Camera initialization failed" }
            }
        },mainExecutor)
        setContent {
            MaterialTheme(colorScheme = dynamicDarkColorScheme(this@CameraActivity)) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().padding(16.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("AURA Camera", style = MaterialTheme.typography.headlineMedium)
                        if (permitted) AndroidView(factory = { preview }, modifier = Modifier.fillMaxWidth().height(320.dp))
                        Text(if (remaining > 0) "Photo in " + remaining else status)
                        val ready = capture != null && !saving && remaining == 0
                        if (!permitted) Button({ request.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
                        else {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton({ front = !front; connect() },enabled = ready && switchable) { Text("Flip") }
                                TextButton({ flash = !flash },enabled = ready && canFlash) { Text(if (flash) "Flash on" else "Flash off") }
                                TextButton({ seconds = when(seconds) { 0 -> 3; 3 -> 5; 5 -> 10; else -> 0 } },enabled = ready) { Text("Timer " + seconds + "s") }
                            }
                            if (remaining > 0) Button({ cancelTimer() }) { Text("Cancel timer") }
                            else Button({ shoot() },enabled = ready,modifier = Modifier.fillMaxWidth()) { Text("Shutter") }
                        }
                        TextButton({ finish() }) { Text("Back") }
                    }
                }
            }
        }
    }
}
