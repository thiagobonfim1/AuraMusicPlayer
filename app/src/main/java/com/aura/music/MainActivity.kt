package com.aura.music

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.aura.music.library.MusicRepository
import com.aura.music.model.Track
import com.aura.music.playback.PlayerConnection
import kotlinx.coroutines.launch
import kotlin.math.sin

private val Night = Color(0xFF100E17)
private val Panel = Color(0xFF1D1928)
private val Violet = Color(0xFFB69CFF)
private val Muted = Color(0xFFAAA4B8)

class MainActivity : ComponentActivity() {
    private lateinit var repository: MusicRepository
    private lateinit var player: PlayerConnection

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = MusicRepository(this)
        player = PlayerConnection(this)
        setContent {
            AuraTheme {
                AuraApp(
                    scan = { repository.scan() },
                    play = { tracks, index -> lifecycleScope.launch { runCatching { player.playQueue(tracks, index) } } },
                    toggle = { lifecycleScope.launch { runCatching { player.toggle() } } },
                    next = { lifecycleScope.launch { runCatching { player.next() } } },
                    previous = { lifecycleScope.launch { runCatching { player.previous() } } }
                )
            }
        }
    }
}

@Composable
private fun AuraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Violet, secondary = Color(0xFF7E61C9),
            background = Night, surface = Panel, onBackground = Color.White,
            onSurface = Color.White
        ),
        content = content
    )
}

@Composable
private fun AuraApp(
    scan: suspend () -> List<Track>,
    play: (List<Track>, Int) -> Unit,
    toggle: () -> Unit,
    next: () -> Unit,
    previous: () -> Unit
) {
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var selected by remember { mutableStateOf<Track?>(null) }
    var tab by remember { mutableStateOf(0) }
    var message by remember { mutableStateOf("Sua música, sua experiência.") }
    var scanning by remember { mutableStateOf(false) }

    val permissions = if (Build.VERSION.SDK_INT >= 33) {
        arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    } else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.READ_MEDIA_AUDIO] == true ||
            result[Manifest.permission.READ_EXTERNAL_STORAGE] == true) {
            scanning = true
        } else message = "Permissão de áudio necessária para localizar suas músicas."
    }

    LaunchedEffect(scanning) {
        if (scanning) {
            tracks = runCatching { scan() }.getOrElse { message = "Não foi possível ler a biblioteca."; emptyList() }
            scanning = false
        }
    }

    Scaffold(
        containerColor = Night,
        bottomBar = {
            NavigationBar(containerColor = Panel) {
                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Início") })
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.LibraryMusic, null) }, label = { Text("Biblioteca") })
                NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Icon(Icons.Default.Equalizer, null) }, label = { Text("Áudio") })
                NavigationBarItem(selected = tab == 3, onClick = { tab = 3 }, icon = { Icon(Icons.Default.DirectionsCar, null) }, label = { Text("Carro") })
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("AURA", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = Violet)
                    Text("MUSIC PLAYER", style = MaterialTheme.typography.labelSmall, color = Muted)
                }
                IconButton(onClick = { scanning = true }) { Icon(Icons.Default.Refresh, "Atualizar biblioteca", tint = Color.White) }
            }
            when (tab) {
                0 -> HomeScreen(tracks, selected, message, scanning, onScan = {
                    if (tracks.isEmpty()) permissionLauncher.launch(permissions) else scanning = true
                }, onPlay = { index -> selected = tracks.getOrNull(index); play(tracks, index) },
                    onToggle = toggle, onNext = next, onPrevious = previous)
                1 -> LibraryScreen(tracks, onPlay = { index -> selected = tracks[index]; play(tracks, index) })
                2 -> AudioScreen()
                else -> CarScreen(onToggle = toggle, onNext = next, onPrevious = previous)
            }
        }
    }
}

@Composable
private fun HomeScreen(
    tracks: List<Track>, selected: Track?, message: String, scanning: Boolean,
    onScan: () -> Unit, onPlay: (Int) -> Unit, onToggle: () -> Unit,
    onNext: () -> Unit, onPrevious: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Text("Boa noite.", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text(message, color = Muted)
        Spacer(Modifier.height(18.dp))
        Box(
            Modifier.fillMaxWidth().height(190.dp)
                .background(Brush.linearGradient(listOf(Color(0xFF3A285E), Color(0xFF171321))), RoundedCornerShape(26.dp))
                .padding(20.dp)
        ) {
            Column(Modifier.align(Alignment.CenterStart)) {
                Text("A SUA BIBLIOTECA", color = Violet, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(8.dp))
                Text("${tracks.size} músicas", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Som local. Sem interrupções.", color = Muted)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onScan, enabled = !scanning) {
                    if (scanning) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text(if (tracks.isEmpty()) "Encontrar músicas" else "Atualizar")
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Tocando agora", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(20.dp)).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(54.dp).background(Color(0xFF33264B), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.MusicNote, null, tint = Violet, modifier = Modifier.size(30.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(selected?.title ?: "Nenhuma música selecionada", fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(selected?.artist ?: "Escolha uma faixa da biblioteca", color = Muted, maxLines = 1)
            }
            IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, "Anterior") }
            IconButton(onClick = onToggle) { Icon(Icons.Default.PlayArrow, "Reproduzir ou pausar", tint = Violet) }
            IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, "Próxima") }
        }
        Spacer(Modifier.height(18.dp))
        Text("Adicionadas à biblioteca", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (tracks.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("Permita o acesso aos arquivos de áudio para começar.", color = Muted)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(tracks.take(8), key = { it.id }) { track ->
                    TrackRow(track, onClick = { onPlay(tracks.indexOf(track)) })
                }
            }
        }
    }
}

@Composable
private fun LibraryScreen(tracks: List<Track>, onPlay: (Int) -> Unit) {
    Column {
        Text("Biblioteca", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("${tracks.size} faixas encontradas", color = Muted)
        Spacer(Modifier.height(12.dp))
        if (tracks.isEmpty()) Text("Volte ao Início e permita a leitura das músicas.", color = Muted)
        LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
            items(tracks, key = { it.id }) { track -> TrackRow(track, onClick = { onPlay(tracks.indexOf(track)) }) }
        }
    }
}

@Composable
private fun TrackRow(track: Track, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(44.dp).background(Panel, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.MusicNote, null, tint = Violet)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(track.title, fontWeight = FontWeight.Medium, maxLines = 1)
            Text("${track.artist} • ${track.album}", color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
        Icon(Icons.Default.PlayCircleOutline, "Reproduzir", tint = Violet)
    }
}

@Composable
private fun AudioScreen() {
    var bass by remember { mutableFloatStateOf(0.35f) }
    var clarity by remember { mutableFloatStateOf(0.55f) }
    Column(Modifier.fillMaxSize()) {
        Text("Áudio", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("Painel de configuração do som", color = Muted)
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().height(170.dp).background(Panel, RoundedCornerShape(22.dp)).padding(16.dp)) {
            SpectrumPreview(Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(18.dp))
        Text("Graves", fontWeight = FontWeight.SemiBold)
        Slider(value = bass, onValueChange = { bass = it })
        Text("Clareza", fontWeight = FontWeight.SemiBold)
        Slider(value = clarity, onValueChange = { clarity = it })
        Text("Nota: os controles visuais desta tela são uma prévia. A ligação com o Equalizer Android depende da sessão de áudio ativa.", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SpectrumPreview(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val count = 32
        val gap = size.width / (count * 1.7f)
        for (i in 0 until count) {
            val h = size.height * (0.18f + 0.68f * kotlin.math.abs(sin(i * 0.48)).toFloat())
            val x = i * gap * 1.7f
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFDBBFFF), Color(0xFF7046C6))),
                topLeft = Offset(x, (size.height - h) / 2),
                size = androidx.compose.ui.geometry.Size(gap, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(gap / 2)
            )
        }
    }
}

@Composable
private fun CarScreen(onToggle: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Modo automotivo", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("Controles ampliados para uso com o veículo parado ou por comandos seguros.", color = Muted)
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            CarButton(Icons.Default.SkipPrevious, "Anterior", onPrevious)
            CarButton(Icons.Default.PlayArrow, "Reproduzir / Pausar", onToggle)
            CarButton(Icons.Default.SkipNext, "Próxima", onNext)
        }
        Spacer(Modifier.height(24.dp))
        Text("Dica: conecte o telefone ao Android Auto para usar a interface compatível do sistema do veículo.", color = Muted)
    }
}

@Composable
private fun CarButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(shape = CircleShape, color = Panel, modifier = Modifier.size(82.dp).clickable(onClick = onClick)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, label, tint = Violet, modifier = Modifier.size(38.dp)) }
        }
        Spacer(Modifier.height(8.dp))
        Text(label, color = Color.White)
    }
}
