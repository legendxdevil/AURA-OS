package dev.aura.os

import java.util.Locale

object MemoryRule {
    const val LIMIT = 32
    private val spaces = Regex(" +")
    private val keyChars = Regex("[a-z0-9\\u0900-\\u097f _-]{1,40}")
    fun key(input: String): String? {
        val label = input.trim().lowercase(Locale.ROOT).replace(spaces," ")
        return label.takeIf { keyChars.matches(it) }
    }
    fun lookup(command: String): String? {
        val raw = command.trim().lowercase(Locale.ROOT)
        val prefix = listOf("recall ", "yaad hai ", "याद है ").find(raw::startsWith) ?: return null
        return key(raw.removePrefix(prefix))
    }
    fun canSave(keys: Set<String>, name: String, value: String): Boolean {
        val k = key(name) ?: return false
        return (k in keys || keys.size < LIMIT) && value.isNotBlank() && value.length <= 160 &&
            value.none { it.isISOControl() }
    }
}
