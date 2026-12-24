package dev.aura.os

import java.security.SecureRandom
import java.util.Locale

/** A fresh spoken prompt reduces accidental input and reuse of old recordings.
 * This checks words only. It never authenticates or unlocks a user. */
object SpokenPrompt {
    private val rng = SecureRandom()
    private val words = listOf("zero one two three four five six seven eight nine",
        "शून्य एक दो तीन चार पांच छह सात आठ नौ",
        "zero ek do teen char paanch chhe saat aath nau")
        .flatMap { it.split(" ").mapIndexed { index, word -> word to index.toString() } }.toMap() +
        mapOf("पाँच" to "5", "छः" to "6", "छह" to "6", "chaar" to "4")
    private val start = Regex("^(?:hey|हे) +(?:aura|ora|ऑरा|ओरा)[,।: ]+", RegexOption.IGNORE_CASE)
    fun fresh(): String = (1000 + rng.nextInt(9000)).toString()
    fun parse(input: String, code: String): String? {
        if (input.length > 256 || !code.matches(Regex("[1-9][0-9]{3}"))) return null
        val raw = input.trim()
        val prefix = start.find(raw) ?: return null
        var rest = raw.drop(prefix.value.length)
        var digits = ""
        while (rest.isNotBlank()) {
            val separator = Regex("[,।: ]+").find(rest) ?: return null
            val part = rest.substring(0,separator.range.first).lowercase(Locale.ROOT)
            rest = rest.substring(separator.range.last+1)
            digits += words[part] ?: part.map { it.digitToIntOrNull() ?: return null }.joinToString("")
            if (!code.startsWith(digits)) return null
            if (digits == code) {
                val command = rest.trim()
                return command.takeIf { it.isNotBlank() && it.first().isLetter() }
            }
        }
        return null
    }
}
