package com.aura.music.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer

/** Keeps the user's DSP choices when ExoPlayer changes its audio session. */
class EqualizerController {
    private var equalizer: Equalizer? = null
    private var bass: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var enabled = true
    private var bassStrength = 0
    private var virtualizerStrength = 0
    private val mappedBands = mutableMapOf<Pair<Int, Int>, Int>()

    fun attach(audioSessionId: Int) {
        releaseEffects()
        if (audioSessionId <= 0) return
        // Effects are independent: an unsupported Virtualizer must not disable the EQ/BassBoost.
        equalizer = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
        bass = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
        virtualizer = runCatching { Virtualizer(0, audioSessionId) }.getOrNull()
        mappedBands.forEach { (mapping, level) ->
            applyMappedBand(mapping.first, mapping.second, level)
        }
        runCatching { bass?.setStrength(bassStrength.toShort()) }
        runCatching { virtualizer?.setStrength(virtualizerStrength.toShort()) }
        applyEnabledState()
    }

    fun bandCount(): Int = runCatching { equalizer?.numberOfBands?.toInt() ?: 0 }.getOrDefault(0)

    fun bandRange(): Pair<Int, Int> = runCatching {
        equalizer?.bandLevelRange?.let { it[0].toInt() to it[1].toInt() } ?: (0 to 0)
    }.getOrDefault(0 to 0)

    fun setEnabled(value: Boolean) {
        enabled = value
        applyEnabledState()
    }

    fun setMappedBand(uiIndex: Int, uiBandCount: Int, level: Int) {
        if (uiBandCount <= 0) return
        val safeIndex = uiIndex.coerceIn(0, uiBandCount - 1)
        mappedBands[safeIndex to uiBandCount] = level
        applyMappedBand(safeIndex, uiBandCount, level)
    }

    private fun applyMappedBand(uiIndex: Int, uiBandCount: Int, level: Int) {
        val eq = equalizer ?: return
        val count = runCatching { eq.numberOfBands.toInt() }.getOrDefault(0)
        if (count <= 0 || uiBandCount <= 0) return
        val mapped = if (uiBandCount == 1) 0 else
            ((uiIndex.coerceIn(0, uiBandCount - 1).toFloat() / (uiBandCount - 1)) * (count - 1)).toInt()
        runCatching {
            val range = eq.bandLevelRange
            eq.setBandLevel(mapped.toShort(), level.coerceIn(range[0].toInt(), range[1].toInt()).toShort())
        }
    }

    fun bandCenterFrequencyHz(index: Int): Int? = runCatching {
        equalizer?.getCenterFreq(index.toShort())?.div(1000)
    }.getOrNull()

    fun setBand(index: Int, level: Int) {
        val eq = equalizer ?: return
        runCatching {
            if (index in 0 until eq.numberOfBands.toInt()) {
                val range = eq.bandLevelRange
                eq.setBandLevel(index.toShort(), level.coerceIn(range[0].toInt(), range[1].toInt()).toShort())
            }
        }
    }

    fun setBass(value: Int) {
        bassStrength = value.coerceIn(0, 1000)
        runCatching { bass?.setStrength(bassStrength.toShort()) }
    }

    fun setVirtualizer(value: Int) {
        virtualizerStrength = value.coerceIn(0, 1000)
        runCatching { virtualizer?.setStrength(virtualizerStrength.toShort()) }
    }

    private fun applyEnabledState() {
        runCatching { equalizer?.enabled = enabled }
        runCatching { bass?.enabled = enabled }
        runCatching { virtualizer?.enabled = enabled }
    }

    private fun releaseEffects() {
        runCatching { equalizer?.release() }; equalizer = null
        runCatching { bass?.release() }; bass = null
        runCatching { virtualizer?.release() }; virtualizer = null
    }

    fun release() = releaseEffects()
}
