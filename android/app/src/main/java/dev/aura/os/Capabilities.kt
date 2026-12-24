package dev.aura.os

enum class Capability { DISPLAY, BATTERY, WIFI, BLUETOOTH, CAMERA, PLAY_STORE }
data class Availability(val hardware: Boolean, val handler: Boolean, val unlocked: Boolean) {
    val usable get() = hardware && handler && unlocked
}

object Capabilities {
    fun match(text: String): Capability? = when (text.trim().lowercase()) {
        "display settings", "brightness settings kholo" -> Capability.DISPLAY
        "battery settings", "battery settings kholo" -> Capability.BATTERY
        "wifi settings", "wifi settings kholo" -> Capability.WIFI
        "bluetooth settings", "bluetooth settings kholo" -> Capability.BLUETOOTH
        "camera kholo", "open camera" -> Capability.CAMERA
        "play store kholo", "open play store" -> Capability.PLAY_STORE
        else -> null
    }
}
