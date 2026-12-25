package dev.aura.os

import java.util.Locale
import kotlin.math.exp

/** Display only. Reject non-single requests before opening model assets. */
object LabPolicy {
    private val commands = listOf("time batao","battery status","display settings","battery settings",
        "wifi settings","bluetooth settings","open camera","open play store")
    private val names = listOf("Time","Battery","Display","Power saver","Wi-Fi","Bluetooth","Camera","Play Store")
    private val block = ("no never not dont cancel stop mat na nahi nhi nahin bina rehne band off on disable enable " +
        "reset send record delete switch reboot install uninstall download buy take photo click payment " +
        "aur fir phir then and or ya except without मत नहीं और या बंद कम बढ़ाओ हटाओ भेजो डाउनलोड").split(" ").toSet()
    fun normalize(raw: String): String? {
        if (raw.length !in 3..160) return null
        val text = raw.lowercase(Locale.ROOT).trim().replace(Regex(" +")," ")
        if (!text.matches(Regex("[a-z\\u0900-\\u097f ]+"))) return null
        val words = text.split(" ")
        if (words.size > 10 || words.any { it in block }) return null
        return text
    }
    fun label(query: String,scores: FloatArray): String {
        val reject = "Please clarify"
        if (normalize(query)!=query || scores.size!=9 || scores.any { !it.isFinite() }) return reject
        val i = scores.indices.maxBy { scores[it] }
        if (i !in commands.indices || (query!=commands[i] && LocalClassifier.suggest(query)!=commands[i])) return reject
        val mass = scores.sumOf { exp((it-scores[i]).toDouble()) }
        return if (1.0/mass >= .90) names[i] else reject
    }
}
