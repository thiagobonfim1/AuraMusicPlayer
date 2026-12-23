package com.aura.music

import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.ln

private enum class VisualizerMode { SPECTRUM, WAVEFORM }

/** Real-time audio visualization attached to the active ExoPlayer audio session. */
@Composable
internal fun LiveAudioVisualizer(
    audioSessionId: Int,
    isPlaying: Boolean,
    permissionGranted: Boolean,
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf(VisualizerMode.SPECTRUM) }
    var spectrum by remember { mutableStateOf(List(40) { 0f }) }
    var waveform by remember { mutableStateOf(List(96) { 0f }) }
    var available by remember(audioSessionId, isPlaying, permissionGranted) { mutableStateOf(false) }
    var receivedData by remember(audioSessionId, isPlaying, permissionGranted) { mutableStateOf(false) }
    var failure by remember(audioSessionId, isPlaying, permissionGranted) { mutableStateOf<String?>(null) }

    DisposableEffect(audioSessionId, isPlaying, permissionGranted) {
        var visualizer: Visualizer? = null
        var active = true
        val mainHandler = Handler(Looper.getMainLooper())

        if (!permissionGranted) {
            spectrum = List(40) { 0f }
            waveform = List(96) { 0f }
            failure = "Permita o acesso ao áudio para ativar o visualizador"
        } else if (audioSessionId <= 0) {
            spectrum = List(40) { 0f }
            waveform = List(96) { 0f }
            failure = "Aguardando sessão de áudio"
        } else if (!isPlaying) {
            spectrum = List(40) { 0f }
            waveform = List(96) { 0f }
            failure = "Inicie a reprodução para visualizar o áudio"
        } else {
            try {
                val captureSize = Visualizer.getCaptureSizeRange()[1]
                val instance = Visualizer(audioSessionId)
                visualizer = instance
                instance.captureSize = captureSize
                instance.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(
                        visualizer: Visualizer?, data: ByteArray?, samplingRate: Int
                    ) {
                        if (!active || data == null || data.isEmpty()) return
                        val points = List(96) { index ->
                            val sourceIndex = (index.toFloat() / 95f * (data.size - 1)).toInt()
                            ((data[sourceIndex].toInt() and 0xFF) - 128) / 128f
                        }
                        mainHandler.post { if (active) { waveform = points; receivedData = true } }
                    }

                    override fun onFftDataCapture(
                        visualizer: Visualizer?, data: ByteArray?, samplingRate: Int
                    ) {
                        if (!active || data == null || data.size < 4) return
                        val bins = 40
                        val values = List(bins) { index ->
                            // Logarithmic bin spacing gives more useful detail in low frequencies.
                            val normalized = (index + 1).toFloat() / bins
                            val bin = (1 + (data.size / 2f - 2) * normalized * normalized).toInt()
                                .coerceIn(1, data.size / 2 - 1)
                            val real = data[2 * bin].toInt()
                            val imaginary = data[2 * bin + 1].toInt()
                            val magnitude = hypot(real.toFloat(), imaginary.toFloat())
                            (ln(1f + magnitude) / ln(181f)).coerceIn(0f, 1f)
                        }
                        mainHandler.post { if (active) { spectrum = values; receivedData = true } }
                    }
                }, (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(1), true, true)
                instance.enabled = true
                available = true
                receivedData = false
                failure = null
            } catch (error: Throwable) {
                available = false
                failure = when (error) {
                    is SecurityException -> "Permissão de captura de áudio não disponível neste aparelho"
                    else -> "Visualizador indisponível nesta sessão de áudio"
                }
                runCatching { visualizer?.release() }
                visualizer = null
            }
        }

        onDispose {
            active = false
            runCatching { visualizer?.enabled = false }
            runCatching { visualizer?.setDataCaptureListener(null, 0, false, false) }
            runCatching { visualizer?.release() }
        }
    }

    Column(
        modifier = modifier
            .background(Color(0xFF1D1928), RoundedCornerShape(18.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("AURA • VISUALIZADOR", color = Color(0xFFB69CFF), style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            FilterChip(
                selected = mode == VisualizerMode.SPECTRUM,
                onClick = { mode = VisualizerMode.SPECTRUM },
                label = { Text("Espectro") }
            )
            Spacer(Modifier.width(6.dp))
            FilterChip(
                selected = mode == VisualizerMode.WAVEFORM,
                onClick = { mode = VisualizerMode.WAVEFORM },
                label = { Text("Onda") }
            )
        }
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val centerY = size.height / 2f
                drawLine(Color(0xFF514766), Offset(0f, centerY), Offset(size.width, centerY), 1.dp.toPx())
                if (mode == VisualizerMode.SPECTRUM) {
                    val count = spectrum.size
                    val gap = size.width * 0.008f
                    val barWidth = (size.width - gap * (count - 1)) / count
                    spectrum.forEachIndexed { index, value ->
                        val height = (size.height * (0.06f + value * 0.88f)).coerceAtLeast(2.dp.toPx())
                        val x = index * (barWidth + gap)
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFFE2CEFF), Color(0xFF7046C6))
                            ),
                            topLeft = Offset(x, (size.height - height) / 2f),
                            size = Size(barWidth, height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f)
                        )
                    }
                } else {
                    val step = size.width / (waveform.size - 1).coerceAtLeast(1)
                    val points = waveform.mapIndexed { index, value ->
                        Offset(index * step, centerY - value * size.height * 0.43f)
                    }
                    points.zipWithNext().forEach { (a, b) ->
                        drawLine(
                            brush = Brush.horizontalGradient(listOf(Color(0xFF7046C6), Color(0xFFE2CEFF))),
                            start = a, end = b, strokeWidth = 2.dp.toPx()
                        )
                    }
                }
            }
            if (!available) {
                Text(failure ?: "Aguardando áudio", color = Color(0xFFAAA4B8), style = MaterialTheme.typography.bodySmall)
            }
        }
        Text(
            when {
                !available -> failure ?: "Sem sinal de áudio"
                receivedData -> "Sinal de áudio recebido • sessão $audioSessionId"
                else -> "Conectado à sessão $audioSessionId • aguardando amostras de áudio"
            },
            color = if (receivedData) Color(0xFFB9F6CA) else Color(0xFFAAA4B8),
            style = MaterialTheme.typography.labelSmall
        )
    }
}
