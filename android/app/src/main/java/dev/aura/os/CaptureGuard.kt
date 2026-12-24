package dev.aura.os

class CaptureGuard {
    private var ticket = 0L
    private var pending: Long? = null
    fun arm(seconds: Int): Long? {
        if (pending != null || seconds !in setOf(0,3,5,10)) return null
        return (++ticket).also { pending = it }
    }
    fun cancel() { pending = null }
    fun consume(id: Long, visible: Boolean, unlocked: Boolean, permission: Boolean): Boolean {
        if (pending != id) return false
        pending = null
        return visible && unlocked && permission
    }
}
