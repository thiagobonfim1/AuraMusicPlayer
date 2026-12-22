package com.aura.music.lyrics

data class LyricLine(val timeMs: Long, val text: String)

object LrcParser {
    private val stamp = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parse(content: String): List<LyricLine> = content.lineSequence().flatMap { line ->
        val matches = stamp.findAll(line).toList()
        val text = line.replace(stamp, "").trim()
        matches.mapNotNull { match ->
            val min = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
            val sec = match.groupValues[2].toLongOrNull() ?: return@mapNotNull null
            val fractionRaw = match.groupValues[3]
            val fraction = when (fractionRaw.length) {
                1 -> fractionRaw.toLongOrNull()?.times(100) ?: 0
                2 -> fractionRaw.toLongOrNull()?.times(10) ?: 0
                3 -> fractionRaw.toLongOrNull() ?: 0
                else -> 0
            }
            LyricLine((min * 60 + sec) * 1000 + fraction, text)
        }
    }.sortedBy { it.timeMs }.toList()
}
