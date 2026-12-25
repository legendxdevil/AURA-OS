package dev.aura.os

import java.util.Locale

/** The short-lived reference contains a label only. Repeat reads the current vault value. */
class NoteDialogState {
    data class Edit(val label: String,val value: String?,val issued: Long) {
        fun valid(now: Long) = now-issued in 0L..29999L
    }
    private var last: String? = null
    private var until = 0L
    private val write = Regex("^(?:remember|yaad rakho|याद रखो) +(.+?)(?: *= *| +as +)(.+)$",RegexOption.IGNORE_CASE)
    private val remove = Regex("^(?:forget|bhool jao|भूल जाओ) +(.+)$",RegexOption.IGNORE_CASE)
    private val repeat = setOf("repeat that","phir batao","dobara batao","फिर बताओ")
    fun reset() { last = null; until = 0 }
    fun focus(key: String,now: Long) {
        last = MemoryRule.key(key)
        until = now + 90000L
    }
    fun lookup(text: String,now: Long): String? {
        val raw = text.trim().lowercase(Locale.ROOT)
        return if (raw in repeat) last?.takeIf { now < until } else MemoryRule.lookup(raw)
    }
    fun isNote(text: String): Boolean {
        val raw = text.trim().lowercase(Locale.ROOT)
        return raw in repeat || listOf("remember","yaad rakho","याद रखो","forget","bhool jao","भूल जाओ","recall","yaad hai","याद है")
            .any { raw == it || raw.startsWith("$it ") }
    }
    fun edit(text: String,now: Long): Edit? {
        if (text.length > 256 || text.any { it.isISOControl() }) return null
        val raw = text.trim()
        write.matchEntire(raw)?.let {
            val key = MemoryRule.key(it.groupValues[1]) ?: return null
            val value = it.groupValues[2].trim()
            if (!MemoryRule.canSave(emptySet(),key,value)) return null
            return Edit(key,value,now)
        }
        val target = remove.matchEntire(raw)?.groupValues?.get(1) ?: return null
        val key = MemoryRule.key(target) ?: return null
        if (key in setOf("all","everything","sab","सब")) return null
        if (key in setOf("it","that","ise","इसे")) {
            return Edit(last?.takeIf { now < until } ?: return null,null,now)
        }
        return Edit(key,null,now)
    }
}
