package dev.aura.os

/** The Binder endpoint supplies both UIDs and current Android state, never the request. */
internal object ReaderPolicy {
    fun sameCaller(uid: Int, self: Int) = uid >= 0 && uid == self
    fun readable(firstUnlock: Boolean?, locked: Boolean?) = firstUnlock == true && locked == false
    fun capacity(raw: Int?) = raw?.takeIf { it in 0..100 }
    fun valid(text: String?) = !text.isNullOrBlank() && text.length <= 256
}
