package dev.aura.os

enum class PowerBudget(val listeningMs: Long, val description: String) {
    NORMAL(12000L, "Standard"),
    ECONOMY(6000L, "Short listening window"),
    TYPE_ONLY(0L, "Voice paused to protect battery or temperature");

    companion object {
        // Android thermal levels 2 and 3 correspond to moderate and severe.
        fun choose(saver: Boolean, battery: Int?, thermal: Int, charging: Boolean): PowerBudget {
            if (thermal >= 3 || (!charging && battery != null && battery in 0..5)) return TYPE_ONLY
            if (thermal !in 0..1 || saver || battery == null || battery !in 0..100 ||
                (!charging && battery <= 20)) return ECONOMY
            return NORMAL
        }
    }
}
