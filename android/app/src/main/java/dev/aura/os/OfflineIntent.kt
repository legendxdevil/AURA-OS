package dev.aura.os

object OfflineIntent {
    fun suggest(query: String): String? = LocalClassifier.suggest(query)
    // Only the two non-mutating reads can be combined without individual prompts.
    fun reads(text: String): List<String> = when (text.trim().lowercase()) {
        "battery", "बैटरी" -> listOf("battery status")
        "time", "समय" -> listOf("time batao")
        "time aur battery", "time aur battery batao", "time and battery", "समय और बैटरी" ->
            listOf("time batao", "battery status")
        else -> listOf(text)
    }
}
