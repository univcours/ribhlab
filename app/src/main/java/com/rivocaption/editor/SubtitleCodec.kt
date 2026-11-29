package com.rivocaption.editor

import java.util.Locale

/** UTF-8 SRT encoder/decoder with millisecond-precision timecodes. */
object SubtitleCodec {
    fun exportSrt(captions: List<Caption>): String =
        captions.sortedWith(compareBy(Caption::startMs, Caption::id))
            .mapIndexed { index, caption ->
                (index + 1).toString() + "\n" + formatTime(caption.startMs) +
                    " --> " + formatTime(caption.endMs) + "\n" + caption.text.trim()
            }
            .joinToString("\n\n", postfix = if (captions.isEmpty()) "" else "\n")

    fun importSrt(input: String): List<Caption> {
        val normalized = input.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        return normalized.trim().split(Regex("\n\\s*\n"))
            .mapNotNull { block ->
                val lines = block.lines()
                val timeIndex = lines.indexOfFirst { "-->" in it }
                if (timeIndex < 0) return@mapNotNull null
                val stamps = lines[timeIndex].split("-->", limit = 2)
                if (stamps.size != 2) return@mapNotNull null
                val start = parseTime(stamps[0].trim()) ?: return@mapNotNull null
                val end = parseTime(stamps[1].trim().substringBefore(' ')) ?: return@mapNotNull null
                val text = lines.drop(timeIndex + 1).joinToString("\n").trim()
                if (end <= start || text.isBlank()) return@mapNotNull null
                Caption(
                    id = start + block.hashCode().toLong(),
                    startMs = start,
                    endMs = end,
                    text = text
                )
            }.distinctBy { Triple(it.startMs, it.endMs, it.text) }
    }


    /** WebVTT cues use periods (not commas), optional cue numbers, and UTF-8 text. */
    fun exportVtt(captions: List<Caption>): String {
        val cues = captions.sortedWith(compareBy(Caption::startMs, Caption::id))
            .map { caption ->
                formatTime(caption.startMs).replace(',', '.') + " --> " +
                    formatTime(caption.endMs).replace(',', '.') + "\n" + caption.text.trim()
            }
        return "WEBVTT\n\n" + cues.joinToString("\n\n") +
            if (cues.isEmpty()) "" else "\n"
    }

    fun importVtt(input: String): List<Caption> {
        val text = input.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        if (text.lineSequence().firstOrNull()?.trim()?.startsWith("WEBVTT") != true) {
            return emptyList()
        }
        val body = text.substringAfter('\n', "")
        return importSrt(body)
    }

    /** Plain transcript: line breaks between cues, never invented timestamps. */
    fun exportTxt(captions: List<Caption>): String =
        captions.sortedWith(compareBy(Caption::startMs, Caption::id))
            .joinToString("\n") { it.text.trim() }
            .let { if (it.isBlank()) "" else "$it\n" }

    fun formatTime(ms: Long): String {
        val safe = ms.coerceAtLeast(0)
        return String.format(
            Locale.US, "%02d:%02d:%02d,%03d",
            safe / 3_600_000, (safe / 60_000) % 60, (safe / 1_000) % 60, safe % 1_000
        )
    }

    fun parseTime(text: String): Long? {
        val match = Regex("""(\d+):([0-5]\d):([0-5]\d)[,.](\d{3})""")
            .matchEntire(text.trim()) ?: return null
        val (h, m, s, ms) = match.destructured
        return try {
            Math.addExact(
                Math.addExact(
                    Math.addExact(Math.multiplyExact(h.toLong(), 3_600_000L), m.toLong() * 60_000L),
                    s.toLong() * 1_000L
                ),
                ms.toLong()
            )
        } catch (_: ArithmeticException) {
            null
        }
    }
}
