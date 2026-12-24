package dev.aura.os

import android.app.Activity
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.UserManager
import android.provider.MediaStore
import android.provider.Settings

class DeviceActions(private val host: Activity) {
    private val pm = host.packageManager
    private fun target(c: Capability): Intent? = when (c) {
        Capability.DISPLAY -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
        Capability.BATTERY -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
        Capability.WIFI -> Intent(Settings.ACTION_WIFI_SETTINGS)
        Capability.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        Capability.CAMERA -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        Capability.PLAY_STORE -> pm.getLaunchIntentForPackage("com.android.vending")
    }
    fun availability(c: Capability): Availability {
        val feature = when (c) {
            Capability.WIFI -> PackageManager.FEATURE_WIFI
            Capability.BLUETOOTH -> PackageManager.FEATURE_BLUETOOTH
            Capability.CAMERA -> PackageManager.FEATURE_CAMERA_ANY
            else -> null
        }
        val unlocked = ReaderPolicy.readable(host.getSystemService(UserManager::class.java)?.isUserUnlocked,
            host.getSystemService(KeyguardManager::class.java)?.isDeviceLocked)
        return Availability(feature == null || pm.hasSystemFeature(feature),
            target(c)?.resolveActivity(pm) != null, unlocked)
    }
    fun open(c: Capability): Boolean {
        if (!availability(c).usable) return false
        val intent = target(c) ?: return false
        return try { host.startActivity(intent); true }
        catch (_: SecurityException) { false }
        catch (_: ActivityNotFoundException) { false }
    }
}
