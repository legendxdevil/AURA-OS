package dev.aura.os

import java.util.Locale
import kotlin.math.sqrt

/** Small in-memory nearest-example model. A prediction can only populate a suggestion. */
object OfflineIntent {
    private val examples = mapOf(
        "time batao" to listOf("abhi kitna time hua", "what is the time", "kitne baje hain", "samay batao", "समय बताओ", "अभी कितने बजे हैं"),
        "battery status" to listOf("battery kitni bachi hai", "phone charge kitna hai", "battery percentage batao", "remaining battery", "बैटरी कितनी है"),
        "display settings" to listOf("screen brightness settings", "screen ki roshni", "display ki setting", "ब्राइटनेस सेटिंग"),
        "battery settings" to listOf("power saving settings", "battery saver kholo", "power saving mode"),
        "wifi settings" to listOf("wifi ki setting", "wireless network settings", "wi fi menu", "वाईफाई सेटिंग"),
        "bluetooth settings" to listOf("bluetooth ki setting", "bluetooth menu", "pair bluetooth headphones"),
        "open camera" to listOf("show camera", "camera open kar do", "camera dikhao", "कैमरा खोलो"),
        "open play store" to listOf("google play store dikhao", "playstore open kar do", "play store khol do", "प्ले स्टोर खोलो")
    )
    private val blocked = setOf("mat","nahi","nahin","nai","na","never","not","dont","no","stop",
        "cancel","aur","and","then","or","ya","without","मत","नहीं","और","या","न","बिना")
    private val safe = Regex("[a-z0-9\\u0900-\\u097f ]+")
    private val spaces = Regex(" +")
    private fun features(text: String): Set<String> =
        text.split(" ").flatMap { ("^" + it + "$").windowed(3) }.toSet()
    private val model = examples.flatMap { (label, samples) -> samples.map { label to features(it) } }
    private val vocabulary = examples.values.flatten().flatMap { it.split(" ") }.toSet() +
        setOf("please","aura","hey","mujhe","mera","abhi","show","me","my","zara","karo","the")
    fun suggest(query: String): String? {
        if (query.length !in 3..160) return null
        val s = query.trim().lowercase(Locale.ROOT).replace(spaces," ")
        if (!safe.matches(s)) return null
        val words = s.split(" ")
        if (words.size > 10 || words.any { it in blocked || it !in vocabulary }) return null
        val q = features(s)
        if (q.isEmpty()) return null
        val scores = mutableMapOf<String,Double>()
        for ((label, x) in model) {
            val score = x.count { it in q } / sqrt(x.size.toDouble() * q.size)
            scores[label] = maxOf(scores[label] ?: 0.0, score)
        }
        val ranked = scores.entries.sortedByDescending { it.value }
        return ranked[0].key.takeIf { ranked[0].value >= 0.68 && ranked[0].value - ranked[1].value >= 0.16 }
    }
}
