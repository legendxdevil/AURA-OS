package dev.aura.os
import org.junit.Assert.*
import org.junit.Test

class OfflineIntentTest {
    @Test fun suggestions() {
        val queries = mapOf(
            "please show camera" to "open camera", "kitne baje hain abhi" to "time batao",
            "battery kitni bachi hai abhi" to "battery status", "कैमरा खोलो" to "open camera",
            "play store khol do please" to "open play store", "bluetooth menu" to "bluetooth settings",
            "power saving mode" to "battery settings", "wifi ki setting" to "wifi settings",
            "screen ki roshni" to "display settings")
        for ((q, expected) in queries) assertEquals(q, expected, OfflineIntent.suggest(q))
    }
    @Test fun noGuess() {
        for (q in listOf("camera mat kholo","never show camera","play store aur camera",
                "कैमरा मत खोलो","बैटरी नहीं","show camera; pay","phone","a".repeat(180),
                "play store delete","call mummy","wifi or bluetooth",""))
            assertNull(q,OfflineIntent.suggest(q))
    }
}
