package com.rivocaption.editor

/**
 * Mechanical transcript cleanup only. Never guesses, translates or replaces recognized words.
 * Keeps Arabic letters/diacritics and Latin code-switching unchanged.
 */
object TranscriptQuality {
    fun clean(raw: String): String = raw
        .replace(Regex("[\\u200B\\u200C\\u200D\\uFEFF]"), "")
        .replace(Regex("[\\t\\r\\n ]+"), " ")
        .replace(Regex(" +([،؛؟,.;:!?])"), "$1")
        .replace(Regex("([،؛؟,.;:!?])(?=[^\\s،؛؟,.;:!?])"), "$1 ")
        .trim()

    /** Drop duplicate / empty ASR outputs without confusing identical words said later. */
    fun captions(segments: List<Caption>): List<Caption> {
        val normalized = segments.sortedWith(compareBy<Caption> { it.startMs }.thenBy { it.endMs })
        val output = mutableListOf<Caption>()
        for (segment in normalized) {
            val text = clean(segment.text)
            if (text.isEmpty()) continue
            val previous = output.lastOrNull()
            if (previous != null && previous.text == text &&
                segment.startMs <= previous.endMs && segment.startMs >= previous.startMs) {
                output[output.lastIndex] = previous.copy(endMs = maxOf(previous.endMs, segment.endMs))
                continue
            }
            output.add(segment.copy(id = (output.size + 1).toLong(), text = text))
        }
        return output
    }
}
