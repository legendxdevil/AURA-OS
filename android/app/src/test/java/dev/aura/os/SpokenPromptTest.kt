package dev.aura.os

import org.junit.Assert.*
import org.junit.Test

class SpokenPromptTest {
    @Test fun mixedLanguages() {
        assertEquals("Battery kitni hai",SpokenPrompt.parse("Hey Aura, one two three four Battery kitni hai","1234"))
        assertEquals("समय बताओ",SpokenPrompt.parse("हे ऑरा १२३४ समय बताओ","1234"))
        assertEquals("Wi-Fi",SpokenPrompt.parse("Hey Ora 12 three ४ Wi-Fi","1234"))
        assertEquals("कैमरा खोलो",SpokenPrompt.parse("हे ऑरा एक दो तीन चार कैमरा खोलो","1234"))
        repeat(100) { assertTrue(SpokenPrompt.fresh().toInt() in 1000..9999) }
    }
    @Test fun rejectStaleAndMalformed() {
        listOf("Hey Aura 4321 camera", "1234 camera","Hey Aura camera","Hey Aura 1234",
            "Hey Aura 1234 5 camera","Hey Aura 12345 camera","Hey Aura 1234camera",
            "Hey Aura 1234 "+"a".repeat(256)).forEach { assertNull(SpokenPrompt.parse(it,"1234")) }
    }
}
