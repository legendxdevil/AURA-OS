package dev.aura.os

import java.util.concurrent.atomic.AtomicBoolean

/** At most one native inference session per app process. */
object ModelBudget {
    private val occupied = AtomicBoolean()
    private const val MIB = 1048576L

    fun threads(available: Long, lowThreshold: Long, low: Boolean): Int {
        if (low || lowThreshold < 0 || available < lowThreshold) return 0
        val spare = available-lowThreshold
        return when {
            spare < 320*MIB -> 0
            spare < 768*MIB -> 1
            else -> 2
        }
    }
    fun acquire(count: Int): Lease? {
        if (count !in 1..2 || !occupied.compareAndSet(false,true)) return null
        return Lease(count)
    }
    class Lease internal constructor(val threads: Int): java.io.Closeable {
        private val closed = AtomicBoolean()
        override fun close() {
            if (closed.compareAndSet(false,true)) occupied.set(false)
        }
    }
}
