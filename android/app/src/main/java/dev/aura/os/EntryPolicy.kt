package dev.aura.os
enum class Entry { DENY, SHOW_UNLOCK, OPEN }
fun entryPolicy(assist: Boolean, locked: Boolean?): Entry = when {
    !assist -> Entry.DENY
    locked == false -> Entry.OPEN
    else -> Entry.SHOW_UNLOCK
}
