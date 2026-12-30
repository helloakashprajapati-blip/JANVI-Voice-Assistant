package com.heysiri.assistant

import com.heysiri.assistant.wakeword.WakeWordMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordMatcherTest {

    @Test
    fun detectsPlainWakePhrase() {
        val result = WakeWordMatcher.match("Janvi")
        assertTrue(result.matched)
        assertNull(result.trailingCommand)
    }

    @Test
    fun detectsHeyJanviWithInlineCommand() {
        val result = WakeWordMatcher.match("Hey Janvi, open YouTube!")
        assertTrue(result.matched)
        assertEquals("open YouTube!", result.trailingCommand)
    }

    @Test
    fun detectsPhoneticVariants() {
        val result = WakeWordMatcher.match("okay jaanvi turn on flashlight")
        assertTrue(result.matched)
        assertEquals("turn on flashlight", result.trailingCommand)

        val variant2 = WakeWordMatcher.match("suno janvee set an alarm for 7 am")
        assertTrue(variant2.matched)
        assertEquals("set an alarm for 7 am", variant2.trailingCommand)
    }

    @Test
    fun detectsCompactWakePhrase() {
        val result = WakeWordMatcher.match("heyjanvi set an alarm for 7 am")
        assertTrue(result.matched)
        assertEquals("set an alarm for 7 am", result.trailingCommand)
    }

    @Test
    fun ignoresOldOrUnrelatedSpeech() {
        assertFalse(WakeWordMatcher.match("Please turn on the living room lights").matched)
        assertFalse(WakeWordMatcher.match("Hey Siri open YouTube").matched)
    }
}
