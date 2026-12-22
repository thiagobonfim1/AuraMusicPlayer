package com.aura.music.audio

import android.media.audiofx.Equalizer
import android.media.audiofx.BassBoost
import android.media.audiofx.Virtualizer

/**
 * Android effects are device/route dependent. Call attach() with the active audio session id.
 * Always release when playback session changes or this controller is no longer used.
 */
class EqualizerController {
    private var equalizer: Equalizer? = null
    private var bass: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    fun attach(audioSessionId: Int) {
        release()
        if (audioSessionId <= 0) return
        runCatching {
            equalizer = Equalizer(0, audioSessionId).apply { enabled = true }
            bass = BassBoost(0, audioSessionId).apply { enabled = true }
            virtualizer = Virtualizer(0, audioSessionId).apply { enabled = true }
        }.onFailure { release() }
    }

    fun bandCount(): Int = runCatching { equalizer?.numberOfBands?.toInt() ?: 0 }.getOrDefault(0)
    fun bandRange(): Pair<Int, Int> = runCatching {
        equalizer?.bandLevelRange?.let { it[0].toInt() to it[1].toInt() } ?: (0 to 0)
    }.getOrDefault(0 to 0)

    fun setEnabled(enabled: Boolean) {
        runCatching { equalizer?.enabled = enabled }
        runCatching { bass?.enabled = enabled }
        runCatching { virtualizer?.enabled = enabled }
    }

    fun setMappedBand(uiIndex: Int, uiBandCount: Int, level: Int) {
        val count = bandCount()
        if (count <= 0 || uiBandCount <= 0) return
        val mapped = if (uiBandCount == 1) 0 else
            ((uiIndex.coerceIn(0, uiBandCount - 1).toFloat() / (uiBandCount - 1)) * (count - 1)).toInt()
        setBand(mapped, level)
    }

    fun bandCenterFrequencyHz(index: Int): Int? = runCatching {
        equalizer?.getCenterFreq(index.toShort())?.div(1000)
    }.getOrNull()

    fun setBand(index: Int, level: Int) {
        runCatching {
            val eq = equalizer ?: return
            if (index in 0 until eq.numberOfBands.toInt()) {
                val range = eq.bandLevelRange
                eq.setBandLevel(index.toShort(), level.coerceIn(range[0].toInt(), range[1].toInt()).toShort())
            }
        }
    }

    fun setBass(value: Int) { runCatching { bass?.setStrength(value.coerceIn(0, 1000).toShort()) } }
    fun setVirtualizer(value: Int) { runCatching { virtualizer?.setStrength(value.coerceIn(0, 1000).toShort()) } }

    fun release() {
        runCatching { equalizer?.release() }; equalizer = null
        runCatching { bass?.release() }; bass = null
        runCatching { virtualizer?.release() }; virtualizer = null
    }
}
