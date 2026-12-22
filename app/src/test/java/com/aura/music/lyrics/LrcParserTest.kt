package com.aura.music.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class LrcParserTest {
    @Test fun parsesAndSortsTimestampedLines() {
        val result = LrcParser.parse("[00:02.50]Second line\n[00:01.2]First line\n[ar:Artist]")
        assertEquals(2, result.size)
        assertEquals(1200L, result[0].timeMs)
        assertEquals("First line", result[0].text)
        assertEquals(2500L, result[1].timeMs)
    }

    @Test fun supportsMultipleTimestampsOnOneLine() {
        val result = LrcParser.parse("[00:01.00][00:03.00]Repeated")
        assertEquals(listOf(1000L, 3000L), result.map { it.timeMs })
    }
}
