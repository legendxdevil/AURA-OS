package dev.aura.os

/** Exact local grammar. An unsupported clause rejects the entire plan. */
object TaskPlan {
    private val separator = Regex(" +(and then|and|then|aur phir|aur|phir|fir|और फिर|और|फिर) +")
    fun parse(raw: String): List<String>? {
        if (raw.length !in 1..256) return null
        val text = raw.trim().lowercase(java.util.Locale.ROOT)
        val parts = text.split(separator)
        if (parts.size !in 2..4) return null
        val commands = parts.map {
            when (it) {
                "time","time batao","समय","समय बताओ" -> "time batao"
                "battery","battery status","battery kitni hai","battery batao","बैटरी" -> "battery status"
                else -> {
                    val action = Capabilities.match(it) ?: return null
                    when (action) {
                        Capability.DISPLAY -> "display settings"
                        Capability.BATTERY -> "battery settings"
                        Capability.WIFI -> "wifi settings"
                        Capability.BLUETOOTH -> "bluetooth settings"
                        Capability.CAMERA -> "open camera"
                        Capability.PLAY_STORE -> "open play store"
                    }
                }
            }
        }
        return commands.takeIf { it.distinct().size == it.size }
    }
}
