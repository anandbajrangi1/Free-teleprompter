package com.example

import com.example.data.repository.ScriptRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun testPauseRemovalRegex() {
        val sample = "Hello world! [PAUSE 2s] Welcome to the studio. [PAUSE 1s] Enjoy recording."
        val cleaned = sample.replace(Regex("\\[PAUSE[^\\]]*\\]"), "")
        assertTrue(cleaned.contains("Hello world!"))
        assertTrue(cleaned.contains("Welcome to the studio."))
        assertTrue(!cleaned.contains("[PAUSE"))
    }

    @Test
    fun testWordCountWithPauses() {
        val text = "Welcome to Prompter Pro! [PAUSE 2s] Speak clearly and naturally. [PAUSE 1s]"
        val count = ScriptRepository.calculateWordCount(text)
        assertEquals(8, count)
    }
}
