package dev.aura.os

enum class VoiceGate { LOCKED, NO_ENGINE, NEED_PERMISSION, READY }
fun voiceGate(unlocked: Boolean, onDevice: Boolean, permission: Boolean): VoiceGate = when {
    !unlocked -> VoiceGate.LOCKED
    !onDevice -> VoiceGate.NO_ENGINE
    !permission -> VoiceGate.NEED_PERMISSION
    else -> VoiceGate.READY
}

class VoiceSession {
    private var revision = 0L
    fun begin(): Long = ++revision
    fun cancel() { revision++ }
    fun accept(token: Long, transcript: String?): String? {
        if (token != revision) return null
        cancel()
        return transcript?.trim()?.takeIf { ReaderPolicy.valid(it) }
    }
}
