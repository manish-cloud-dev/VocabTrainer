package com.example.toefl400

import java.io.BufferedReader

data class ParsedWord(
    val word: String,
    val definition: String,
    val example: String
)

object ToeflTextCodec {
    private val headerRegex = Regex("^(\\d+)\\.\\s+(.+)$")

    /** Strictly parses the TOEFL Numbered Format */
    fun parseStream(reader: BufferedReader): List<ParsedWord> {
        val results = mutableListOf<ParsedWord>()
        var currentWord = ""
        var currentDef = ""
        var currentEx = ""

        reader.forEachLine { rawLine ->
            val line = rawLine.trim()
            val match = headerRegex.matchEntire(line)
            when {
                match != null -> {
                    if (currentWord.isNotEmpty() && currentDef.isNotEmpty()) {
                        results.add(ParsedWord(currentWord, currentDef, currentEx))
                    }
                    currentWord = match.groupValues[2].trim()
                    currentDef = ""
                    currentEx = ""
                }
                line.startsWith("Definition:", ignoreCase = true) -> {
                    currentDef = line.substringAfter(":").trim()
                }
                line.startsWith("Example:", ignoreCase = true) -> {
                    currentEx = line.substringAfter(":").trim()
                }
            }
        }
        if (currentWord.isNotEmpty() && currentDef.isNotEmpty()) {
            results.add(ParsedWord(currentWord, currentDef, currentEx))
        }
        return results
    }

    /** Formats a deck of words back into the strict TOEFL Numbered .txt format */
    fun formatToText(deckName: String, words: List<WordEntity>): String {
        val sb = StringBuilder()
        sb.appendLine(deckName)
        sb.appendLine("=".repeat(deckName.length.coerceAtLeast(10)))
        sb.appendLine()
        words.forEachIndexed { idx, item ->
            sb.appendLine("${idx + 1}. ${item.word}")
            sb.appendLine("   Definition: ${item.definition}")
            sb.appendLine("   Example: ${item.example}")
            sb.appendLine()
        }
        return sb.toString()
    }
}
