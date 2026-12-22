package com.aura.music.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class LrcParserTest {
    @Test fun parsesSingleTimestamp() {
        val lines = LrcParser.parse("[00:12.50]Hello world")
        assertEquals(1, lines.size)
        assertEquals(12_500L, lines[0].timeMs)
        assertEquals("Hello world", lines[0].text)
    }

    @Test fun parsesMultipleTimestampsAndSorts() {
        val lines = LrcParser.parse("[00:20.00]Second\n[00:05.25][00:06.00]First")
        assertEquals(listOf(5_250L, 6_000L, 20_000L), lines.map { it.timeMs })
        assertEquals("First", lines[0].text)
    }
}
