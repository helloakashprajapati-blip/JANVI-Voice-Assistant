package com.heysiri.assistant.wakeword

import java.util.Locale

/**
 * Matches the wake phrase "Janvi" (e.g., "Janvi", "Hey Janvi", "Hi Janvi", "Okay Janvi")
 * along with common SpeechRecognizer phonetic spellings for Indian-English speech,
 * and extracts any inline command spoken immediately after it.
 */
object WakeWordMatcher {

    private val greetingPrefixes = setOf("hey", "hi", "hello", "ok", "okay", "yo", "aye", "ey", "oi", "suno")
    private val wakeKeywords = setOf(
        "janvi",
        "janvee",
        "jaanvi",
        "janavi",
        "jhanvi",
        "jahnvi",
        "jaanvee",
        "janvy",
        "jhanvee",
        "janbi",
        "jambi",
        "janv"
    )
    private val compactWakeKeywords = setOf(
        "heyjanvi",
        "hijanvi",
        "okayjanvi",
        "okjanvi",
        "heyjaanvi",
        "heyjanvee",
        "heyjhanvi"
    )

    data class MatchResult(
        val matched: Boolean,
        val trailingCommand: String? = null
    )

    fun match(transcript: String): MatchResult {
        val raw = transcript.trim()
        if (raw.isEmpty()) return MatchResult(false)

        val words = raw.split(Regex("\\s+"))
        val normalized = words.map { cleanToken(it) }

        for (index in normalized.indices) {
            val token = normalized[index]

            if (token in compactWakeKeywords) {
                return buildMatch(words, index + 1)
            }

            if (token in wakeKeywords) {
                val hasPrefix = index > 0 && normalized[index - 1] in greetingPrefixes
                if (hasPrefix || index == 0) {
                    return buildMatch(words, index + 1)
                }
            }
        }

        return MatchResult(false)
    }

    private fun buildMatch(originalWords: List<String>, commandStartIndex: Int): MatchResult {
        val trailing = if (commandStartIndex < originalWords.size) {
            originalWords
                .subList(commandStartIndex, originalWords.size)
                .joinToString(" ")
                .trimStart(',', '.', ':', ';', '!', '?')
                .trim()
        } else {
            ""
        }
        return MatchResult(
            matched = true,
            trailingCommand = trailing.takeIf { it.isNotEmpty() }
        )
    }

    private fun cleanToken(word: String): String =
        word.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
}
