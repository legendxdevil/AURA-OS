package dev.aura.os

import android.app.KeyguardManager
import android.app.Service
import android.content.Intent
import android.os.BatteryManager
import android.os.Binder
import android.os.Process
import android.os.UserManager
import android.text.format.DateFormat
import java.util.Date

class AuraService : Service() {
    private external fun authorize(phrase: String, unlockedOnce: Boolean, locked: Boolean): Int
    private val nativeReady by lazy {
        try { System.loadLibrary("aura"); true } catch (_: UnsatisfiedLinkError) { false }
    }

    private val endpoint = object : IAuraReader.Stub() {
        override fun read(phrase: String?): String {
            if (!ReaderPolicy.sameCaller(Binder.getCallingUid(), Process.myUid())) throw SecurityException("Caller denied")
            if (phrase == null || !ReaderPolicy.valid(phrase)) return getString(R.string.unsupported)
            val users = getSystemService(UserManager::class.java)
            val guard = getSystemService(KeyguardManager::class.java)
            if (users == null || guard == null || !ReaderPolicy.readable(users.isUserUnlocked, guard.isDeviceLocked))
                return getString(R.string.locked)
            if (!nativeReady) return getString(R.string.unavailable)
            val result = when (authorize(phrase, users.isUserUnlocked, guard.isDeviceLocked)) {
                1 -> getString(R.string.clock_result,
                    DateFormat.getTimeFormat(this@AuraService).format(Date()))
                2 -> {
                    val level = getSystemService(BatteryManager::class.java)
                        ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    if (ReaderPolicy.capacity(level) != null) getString(R.string.battery_result, level)
                    else getString(R.string.unavailable)
                }
                else -> getString(R.string.unsupported)
            }
            return if (!ReaderPolicy.readable(users.isUserUnlocked, guard.isDeviceLocked)) getString(R.string.locked) else result
        }
    }

    override fun onBind(intent: Intent) = endpoint
}
