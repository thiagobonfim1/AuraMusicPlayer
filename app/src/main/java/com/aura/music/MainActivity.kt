package com.aura.music

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.ActivityResultLauncher
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.aura.music.library.MusicRepository
import com.aura.music.data.AuraPlayerStore
import com.aura.music.data.PlaylistRepository
import com.aura.music.model.AuraPlaylist
import com.aura.music.library.M3uPlaylistCodec
import com.aura.music.library.MetadataEditor
import com.aura.music.library.MetadataEditResult
import com.aura.music.model.Track
import com.aura.music.playback.PlayerConnection
import com.aura.music.lyrics.LrcParser
import com.aura.music.lyrics.LyricLine
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import com.aura.music.playback.PlayerUiState
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import android.net.Uri

private val Night = Color(0xFF100E17)
private val Panel = Color(0xFF1D1928)
private val Violet = Color(0xFFB69CFF)
private val Muted = Color(0xFFAAA4B8)

private data class PendingMetadataEdit(
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val year: Int,
    val genre: String,
    val trackNumber: String,
    val discNumber: String,
    val composer: String,
    val comment: String,
    val lyrics: String,
    val artworkUri: Uri?
)

class MainActivity : ComponentActivity() {
    private lateinit var repository: MusicRepository
    private lateinit var player: PlayerConnection
    private lateinit var playerStore: AuraPlayerStore
    private lateinit var playlistRepository: PlaylistRepository
    private var playlists by mutableStateOf<List<AuraPlaylist>>(emptyList())
    private var pendingExportText: String? = null
    private var playbackState by mutableStateOf(PlayerUiState())
    private var cachedTracks by mutableStateOf<List<Track>>(emptyList())
    private var favoriteIds by mutableStateOf<Set<Long>>(emptySet())
    private var historyIds by mutableStateOf<List<Long>>(emptyList())
    private var pendingMetadataEdit: PendingMetadataEdit? = null
    private lateinit var metadataApprovalLauncher: ActivityResultLauncher<IntentSenderRequest>
    private lateinit var metadataPermissionLauncher: ActivityResultLauncher<String>

    private fun requestMetadataEdit(
        uri: Uri, title: String, artist: String, album: String, year: Int,
        genre: String, trackNumber: String, discNumber: String, composer: String, comment: String, lyrics: String, artworkUri: Uri?
    ): Boolean {
        val edit = PendingMetadataEdit(uri, title, artist, album, year, genre, trackNumber, discNumber, composer, comment, lyrics, artworkUri)
        pendingMetadataEdit = edit
        if (Build.VERSION.SDK_INT < 29 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            metadataPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return true
        }
        return applyPendingMetadataEdit(approvalGranted = false)
    }

    private fun applyPendingMetadataEdit(approvalGranted: Boolean): Boolean {
        val edit = pendingMetadataEdit ?: return false
        when (val result = MetadataEditor(this).updateLibraryMetadata(
            edit.uri, edit.title, edit.artist, edit.album, edit.year, approvalGranted,
            edit.genre, edit.trackNumber, edit.discNumber, edit.composer, edit.comment, edit.lyrics, edit.artworkUri
        )) {
            MetadataEditResult.Updated -> {
                pendingMetadataEdit = null
                lifecycleScope.launch {
                    runCatching { repository.scan() }
                        .onSuccess {
                            cachedTracks = it
                            sendBroadcast(Intent(com.aura.music.playback.AuraPlaybackService.ACTION_LIBRARY_DATA_CHANGED).setPackage(packageName))
                        }
                        .onFailure { android.widget.Toast.makeText(this@MainActivity, "Metadados salvos, mas a biblioteca não pôde ser atualizada agora.", android.widget.Toast.LENGTH_LONG).show() }
                }
                android.widget.Toast.makeText(this, "Metadados atualizados com sucesso.", android.widget.Toast.LENGTH_SHORT).show()
                return true
            }
            is MetadataEditResult.RequiresApproval -> {
                metadataApprovalLauncher.launch(IntentSenderRequest.Builder(result.intentSender).build())
                return true
            }
            is MetadataEditResult.Failed -> {
                pendingMetadataEdit = null
                android.widget.Toast.makeText(this, result.reason, android.widget.Toast.LENGTH_LONG).show()
                return false
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = MusicRepository(this)
        player = PlayerConnection(this)
        playerStore = AuraPlayerStore(this)
        playlistRepository = PlaylistRepository(this)
        playlists = playlistRepository.all()
        metadataApprovalLauncher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (result.resultCode == RESULT_OK) applyPendingMetadataEdit(approvalGranted = true)
            else {
                pendingMetadataEdit = null
                android.widget.Toast.makeText(this, "Autorização para editar a música não concedida.", android.widget.Toast.LENGTH_LONG).show()
            }
        }
        metadataPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) applyPendingMetadataEdit(approvalGranted = false)
            else {
                pendingMetadataEdit = null
                android.widget.Toast.makeText(this, "Permissão de armazenamento necessária para editar os metadados.", android.widget.Toast.LENGTH_LONG).show()
            }
        }
        lifecycleScope.launch {
            val cached = repository.loadCache()
            if (cached.isNotEmpty()) cachedTracks = cached
            favoriteIds = playerStore.favorites()
            historyIds = playerStore.history()
            var lastCacheRefresh = 0L
            while (true) {
                runCatching { playbackState = player.snapshot() }
                favoriteIds = playerStore.favorites()
                historyIds = playerStore.history()
                if (System.currentTimeMillis() - lastCacheRefresh >= 2_500L) {
                    val latestCache = repository.loadCache()
                    if (latestCache != cachedTracks) cachedTracks = latestCache
                    lastCacheRefresh = System.currentTimeMillis()
                }
                delay(500)
            }
        }
        val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
            val content = pendingExportText
            if (uri != null && content != null) runCatching {
                requireNotNull(contentResolver.openOutputStream(uri)) { "Não foi possível abrir o arquivo de destino" }.bufferedWriter(Charsets.UTF_8).use { it.write(content) }
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "audio/x-mpegurl"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    clipData = android.content.ClipData.newUri(contentResolver, "Playlist AURA", uri)
                }
                startActivity(Intent.createChooser(send, "Compartilhar playlist"))
            }.onFailure { android.widget.Toast.makeText(this, "Falha ao exportar playlist.", android.widget.Toast.LENGTH_LONG).show() }
            pendingExportText = null
        }
        val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) runCatching {
                val content = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val imported = M3uPlaylistCodec.import(content, cachedTracks, uri.lastPathSegment ?: "Playlist importada")
                playlistRepository.upsertImported(imported.name, imported.trackIds)
                playlists = playlistRepository.all()
                android.widget.Toast.makeText(this, "Importadas ${imported.trackIds.size} músicas; ${imported.unresolved.size} não localizadas.", android.widget.Toast.LENGTH_LONG).show()
            }.onFailure { android.widget.Toast.makeText(this, "Não foi possível importar a playlist.", android.widget.Toast.LENGTH_LONG).show() }
        }
        setContent {
            AuraTheme {
                AuraApp(
                    playbackState = playbackState,
                    initialTracks = cachedTracks,
                    favoriteIds = favoriteIds,
                    historyIds = historyIds,
                    playlists = playlists,
                    onPickImportPlaylist = { importLauncher.launch(arrayOf("audio/x-mpegurl", "application/vnd.apple.mpegurl", "text/plain", "*/*")) },
                    onPlayPlaylist = { playlist ->
                        val byId = cachedTracks.associateBy { it.id }
                        val list = playlist.trackIds.mapNotNull { byId[it] }
                        if (list.isNotEmpty()) lifecycleScope.launch { runCatching { player.playQueue(list, 0) } }
                    },
                    onAddPlaylist = { playlist ->
                        val byId = cachedTracks.associateBy { it.id }
                        val list = playlist.trackIds.mapNotNull { byId[it] }
                        if (list.isNotEmpty()) lifecycleScope.launch { runCatching { player.addToQueue(list) } }
                    },
                    onCreatePlaylist = { name, ids -> playlistRepository.create(name, ids); playlists = playlistRepository.all() },
                    onDeletePlaylist = { id -> playlistRepository.delete(id); playlists = playlistRepository.all() },
                    onExportPlaylist = { playlist ->
                        val text = M3uPlaylistCodec.export(playlist, cachedTracks)
                        pendingExportText = text
                        exportLauncher.launch("${playlist.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}.m3u8")
                    },
                    onEditTrackMetadata = { track, title, artist, album, year, genre, trackNumber, discNumber, composer, comment, lyrics, artworkUri ->
                        requestMetadataEdit(track.uri, title, artist, album, year, genre, trackNumber, discNumber, composer, comment, lyrics, artworkUri)
                    },
                    onFavoriteToggle = { id ->
                        playerStore.toggleFavorite(id)
                        favoriteIds = playerStore.favorites()
                        sendBroadcast(Intent(com.aura.music.playback.AuraPlaybackService.ACTION_LIBRARY_DATA_CHANGED).setPackage(packageName))
                    },
                    seek = { position -> lifecycleScope.launch { runCatching { player.seekTo(position) } } },
                    scan = { repository.scan() },
                    play = { tracks, index -> lifecycleScope.launch { runCatching { player.playQueue(tracks, index) } } },
                    toggle = { lifecycleScope.launch { runCatching { player.toggle() } } },
                    next = { lifecycleScope.launch { runCatching { player.next() } } },
                    previous = { lifecycleScope.launch { runCatching { player.previous() } } },
                    queuePlay = { index -> lifecycleScope.launch { runCatching { player.playQueueIndex(index) } } },
                    queueMove = { from, to -> lifecycleScope.launch { runCatching { player.moveQueueItem(from, to) } } },
                    queueRemove = { index -> lifecycleScope.launch { runCatching { player.removeQueueItem(index) } } },
                    queuePlayNext = { index -> lifecycleScope.launch { runCatching { player.playNext(index) } } },
                    queueClear = { lifecycleScope.launch { runCatching { player.clearQueue() } } },
                    shuffleToggle = { lifecycleScope.launch { runCatching { player.toggleShuffle() } } },
                    repeatCycle = { lifecycleScope.launch { runCatching { player.cycleRepeat() } } }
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
    playbackState: PlayerUiState,
    initialTracks: List<Track>,
    favoriteIds: Set<Long>,
    historyIds: List<Long>,
    playlists: List<AuraPlaylist>,
    onPickImportPlaylist: () -> Unit,
    onPlayPlaylist: (AuraPlaylist) -> Unit,
    onAddPlaylist: (AuraPlaylist) -> Unit,
    onCreatePlaylist: (String, List<Long>) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onExportPlaylist: (AuraPlaylist) -> Unit,
    onEditTrackMetadata: (Track, String, String, String, Int, String, String, String, String, String, String, Uri?) -> Boolean,
    onFavoriteToggle: (Long) -> Unit,
    seek: (Long) -> Unit,
    scan: suspend () -> List<Track>,
    play: (List<Track>, Int) -> Unit,
    toggle: () -> Unit,
    next: () -> Unit,
    previous: () -> Unit,
    queuePlay: (Int) -> Unit,
    queueMove: (Int, Int) -> Unit,
    queueRemove: (Int) -> Unit,
    queuePlayNext: (Int) -> Unit,
    queueClear: () -> Unit,
    shuffleToggle: () -> Unit,
    repeatCycle: () -> Unit
) {
    var tracks by remember(initialTracks) { mutableStateOf(initialTracks) }
    var selected by remember { mutableStateOf<Track?>(null) }
    var tab by rememberSaveable { mutableStateOf(0) }
    // Mantém os filtros ao navegar entre abas e após recriação da Activity.
    var playlistArtist by rememberSaveable { mutableStateOf("Todos") }
    var playlistAlbum by rememberSaveable { mutableStateOf("Todos") }
    var playlistYear by rememberSaveable { mutableStateOf("Todos") }
    var playlistSearch by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf("Sua música, sua experiência.") }
    var scanning by remember { mutableStateOf(false) }
    val appContext = androidx.compose.ui.platform.LocalContext.current
    var audioPermissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var lyricLines by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var lyricFileName by remember { mutableStateOf("Nenhum arquivo LRC selecionado") }
    val lyricPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty() }
                .onSuccess { content -> lyricLines = LrcParser.parse(content); lyricFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "Arquivo LRC" }
                .onFailure { lyricLines = emptyList(); lyricFileName = "Falha ao abrir arquivo LRC" }
        }
    }
    LaunchedEffect(initialTracks) { tracks = initialTracks }

    val permissions = if (Build.VERSION.SDK_INT >= 33) {
        arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    } else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

    val visualizerPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        audioPermissionGranted = granted
        if (!granted) message = "A permissão de áudio é necessária para exibir o visualizador em tempo real."
    }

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
                NavigationBarItem(selected = tab == 2, onClick = {
                    tab = 2
                    if (!audioPermissionGranted) visualizerPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }, icon = { Icon(Icons.Default.Equalizer, null) }, label = { Text("Áudio") })
                NavigationBarItem(selected = tab == 3, onClick = { tab = 3 }, icon = { Icon(Icons.Default.DirectionsCar, null) }, label = { Text("Carro") })
                NavigationBarItem(selected = tab == 4, onClick = { tab = 4 }, icon = { Icon(Icons.Default.Album, null) }, label = { Text("Player") })
                NavigationBarItem(selected = tab == 5, onClick = { tab = 5 }, icon = { Icon(Icons.Default.Article, null) }, label = { Text("Letras") })
                NavigationBarItem(selected = tab == 6, onClick = { tab = 6 }, icon = { Icon(Icons.Default.PlaylistPlay, null) }, label = { Text("Listas") })
                NavigationBarItem(selected = tab == 7, onClick = { tab = 7 }, icon = { Icon(Icons.Default.QueueMusic, null) }, label = { Text("Fila") })
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("AURA", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = Violet)
                    Text("MUSIC PLAYER", style = MaterialTheme.typography.labelSmall, color = Muted)
                }
                IconButton(onClick = {
                    val readPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
                        else Manifest.permission.READ_EXTERNAL_STORAGE
                    if (ContextCompat.checkSelfPermission(appContext, readPermission) == PackageManager.PERMISSION_GRANTED) {
                        scanning = true
                    } else permissionLauncher.launch(permissions)
                }) { Icon(Icons.Default.Refresh, "Atualizar biblioteca", tint = Color.White) }
            }
            when (tab) {
                0 -> HomeScreen(tracks, selected, playbackState, message, scanning, onScan = {
                    val readPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
                        else Manifest.permission.READ_EXTERNAL_STORAGE
                    if (ContextCompat.checkSelfPermission(appContext, readPermission) == PackageManager.PERMISSION_GRANTED) {
                        scanning = true
                    } else permissionLauncher.launch(permissions)
                }, onPlay = { index -> selected = tracks.getOrNull(index); play(tracks, index) },
                    onToggle = toggle, onNext = next, onPrevious = previous)
                1 -> LibraryScreen(
                    tracks = tracks,
                    favoriteIds = favoriteIds,
                    historyIds = historyIds,
                    onOpenPlaylistFilters = { tab = 6 },
                    onFavoriteToggle = onFavoriteToggle,
                    onPlay = { track ->
                        val index = tracks.indexOfFirst { it.id == track.id }
                        if (index >= 0) { selected = track; play(tracks, index) }
                    }
                )
                2 -> AudioScreen(
                    audioSessionId = playbackState.audioSessionId,
                    isPlaying = playbackState.isPlaying,
                    visualizerPermissionGranted = audioPermissionGranted
                )
                3 -> CarScreen(onToggle = toggle, onNext = next, onPrevious = previous)
                4 -> FullPlayerScreen(playbackState, onSeek = seek, onToggle = toggle, onNext = next, onPrevious = previous)
                5 -> LyricsScreen(playbackState, lyricLines, lyricFileName, onChoose = { lyricPicker.launch(arrayOf("text/*", "application/octet-stream")) })
                6 -> PlaylistScreen(
                    tracks = tracks, playlists = playlists,
                    artist = playlistArtist, onArtistChange = { playlistArtist = it },
                    album = playlistAlbum, onAlbumChange = { playlistAlbum = it },
                    year = playlistYear, onYearChange = { playlistYear = it },
                    searchQuery = playlistSearch, onSearchQueryChange = { playlistSearch = it },
                    onEditTrack = onEditTrackMetadata,
                    onPlayTrack = { track ->
                        val index = tracks.indexOfFirst { it.id == track.id }
                        if (index >= 0) play(tracks, index)
                    },
                    onPlayPlaylist = onPlayPlaylist, onCreatePlaylist = onCreatePlaylist,
                    onDeletePlaylist = onDeletePlaylist, onImport = onPickImportPlaylist,
                    onExport = onExportPlaylist
                )
                else -> QueueScreen(
                    state = playbackState,
                    onPlay = queuePlay,
                    playlists = playlists,
                    onAddPlaylist = onAddPlaylist,
                    onMove = queueMove,
                    onRemove = queueRemove,
                    onPlayNext = queuePlayNext,
                    onClear = queueClear,
                    onShuffle = shuffleToggle,
                    onRepeat = repeatCycle
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    tracks: List<Track>, selected: Track?, playbackState: PlayerUiState, message: String, scanning: Boolean,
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
            AlbumArtwork(playbackState.artworkUri, Modifier.size(54.dp), RoundedCornerShape(14.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(playbackState.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(playbackState.artist, color = Muted, maxLines = 1)
            }
            IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, "Anterior") }
            IconButton(onClick = onToggle) { Icon(if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Reproduzir ou pausar", tint = Violet) }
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
private fun LibraryScreen(
    tracks: List<Track>, favoriteIds: Set<Long>, historyIds: List<Long>,
    onOpenPlaylistFilters: () -> Unit,
    onFavoriteToggle: (Long) -> Unit, onPlay: (Track) -> Unit
) {
    var filter by remember { mutableStateOf(0) }
    val historyTracks = remember(tracks, historyIds) { val byId = tracks.associateBy { it.id }; historyIds.mapNotNull { byId[it] } }
    val visibleTracks = when (filter) { 1 -> tracks.filter { it.id in favoriteIds }; 2 -> historyTracks; else -> tracks }
    Column(Modifier.fillMaxSize()) {
        Text("Biblioteca", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("${tracks.size} faixas encontradas", color = Muted)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onOpenPlaylistFilters, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.FilterList, null); Spacer(Modifier.width(8.dp)); Text("Filtrar por artista, álbum e ano / criar playlist")
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = filter == 0, onClick = { filter = 0 }, label = { Text("Todas") })
            FilterChip(selected = filter == 1, onClick = { filter = 1 }, label = { Text("Favoritas (${favoriteIds.size})") })
            FilterChip(selected = filter == 2, onClick = { filter = 2 }, label = { Text("Recentes") })
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
            items(visibleTracks, key = { it.id }) { track -> TrackRow(track, onClick = { onPlay(track) }, isFavorite = track.id in favoriteIds, onFavoriteToggle = { onFavoriteToggle(track.id) }) }
        }
    }
}

@Composable
private fun PlaylistScreen(
    tracks: List<Track>, playlists: List<AuraPlaylist>,
    artist: String, onArtistChange: (String) -> Unit,
    album: String, onAlbumChange: (String) -> Unit,
    year: String, onYearChange: (String) -> Unit,
    searchQuery: String, onSearchQueryChange: (String) -> Unit,
    onEditTrack: (Track, String, String, String, Int, String, String, String, String, String, String, Uri?) -> Boolean,
    onPlayTrack: (Track) -> Unit,
    onPlayPlaylist: (AuraPlaylist) -> Unit,
    onCreatePlaylist: (String, List<Long>) -> Unit, onDeletePlaylist: (String) -> Unit,
    onImport: () -> Unit, onExport: (AuraPlaylist) -> Unit
) {
    var showNameDialog by remember { mutableStateOf(false) }
    var playlistName by remember { mutableStateOf("Minha playlist") }
    var editingTrack by remember { mutableStateOf<Track?>(null) }

    // As opções disponíveis respeitam os filtros já aplicados, mas a seleção atual
    // continua guardada no estado da tela principal.
    val artists = remember(tracks, album, year) {
        listOf("Todos") + tracks.filter { (album == "Todos" || it.album == album) && (year == "Todos" || it.year.toString() == year) }
            .map { it.artist }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val albums = remember(tracks, artist, year) {
        listOf("Todos") + tracks.filter { (artist == "Todos" || it.artist == artist) && (year == "Todos" || it.year.toString() == year) }
            .map { it.album }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val years = remember(tracks, artist, album) {
        listOf("Todos") + tracks.filter { (artist == "Todos" || it.artist == artist) && (album == "Todos" || it.album == album) }
            .map { it.year }.filter { it > 0 }.distinct().sortedDescending().map { it.toString() }
    }
    val filtered = remember(tracks, artist, album, year, searchQuery) {
        tracks.filter { track ->
            (artist == "Todos" || track.artist == artist) &&
            (album == "Todos" || track.album == album) &&
            (year == "Todos" || track.year.toString() == year) &&
            (searchQuery.isBlank() || track.title.contains(searchQuery.trim(), true) || track.artist.contains(searchQuery.trim(), true) || track.album.contains(searchQuery.trim(), true))
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("Biblioteca e playlists", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold); Text("Filtros combinados e listas pessoais", color = Muted) }
            IconButton(onClick = onImport) { Icon(Icons.Default.FileOpen, "Importar M3U8", tint = Violet) }
        }
        Spacer(Modifier.height(10.dp))
        Text("FILTRAR BIBLIOTECA", color = Violet, style = MaterialTheme.typography.labelMedium)
        OutlinedTextField(
            value = searchQuery, onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp),
            singleLine = true, leadingIcon = { Icon(Icons.Default.Search, null) },
            placeholder = { Text("Buscar música por nome, artista ou álbum") },
            trailingIcon = { if (searchQuery.isNotEmpty()) IconButton(onClick = { onSearchQueryChange("") }) { Icon(Icons.Default.Close, "Limpar busca") } }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            FilterDropdown("Artista", artist, artists, onArtistChange, Modifier.weight(1f))
            FilterDropdown("Álbum", album, albums, onAlbumChange, Modifier.weight(1f))
            FilterDropdown("Ano", year, years, onYearChange, Modifier.weight(0.8f))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${filtered.size} músicas correspondentes", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            TextButton(onClick = { onArtistChange("Todos"); onAlbumChange("Todos"); onYearChange("Todos"); onSearchQueryChange("") },
                enabled = artist != "Todos" || album != "Todos" || year != "Todos" || searchQuery.isNotBlank()) {
                Icon(Icons.Default.Clear, null); Spacer(Modifier.width(4.dp)); Text("Limpar filtros")
            }
        }
        Button(onClick = { playlistName = "${if (artist != "Todos") artist else "Seleção"}${if (year != "Todos") " $year" else ""}"; showNameDialog = true }, enabled = filtered.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.PlaylistAdd, null); Spacer(Modifier.width(8.dp)); Text("Criar playlist com resultado dos filtros")
        }

        // Resultado aparece imediatamente após qualquer seleção ou alteração da biblioteca.
        Text("MÚSICAS ENCONTRADAS", color = Violet, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp, bottom = 3.dp))
        if (filtered.isEmpty()) {
            Text("Nenhuma música corresponde aos filtros. Experimente limpar ou alterar os filtros.", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            LazyColumn(Modifier.heightIn(max = 220.dp), contentPadding = PaddingValues(bottom = 6.dp)) {
                items(filtered, key = { it.id }) { track ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { TrackRow(track, onClick = { onPlayTrack(track) }) }
                        IconButton(onClick = { editingTrack = track }) { Icon(Icons.Default.Edit, "Editar informações da música", tint = Muted) }
                    }
                }
            }
        }
        Divider(color = Muted.copy(alpha = 0.25f), modifier = Modifier.padding(vertical = 6.dp))
        Text("SUAS PLAYLISTS", color = Violet, style = MaterialTheme.typography.labelMedium)
        if (playlists.isEmpty()) Text("Crie uma playlist pelos filtros ou importe um arquivo M3U/M3U8.", color = Muted, style = MaterialTheme.typography.bodySmall)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 18.dp)) {
            items(playlists, key = { it.id }) { list ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).background(Panel, RoundedCornerShape(14.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.QueueMusic, null, tint = Violet)
                    Column(Modifier.weight(1f).padding(horizontal = 9.dp)) { Text(list.name, fontWeight = FontWeight.SemiBold, maxLines = 1); Text("${list.trackIds.size} faixas", color = Muted, style = MaterialTheme.typography.bodySmall) }
                    IconButton(onClick = { onPlayPlaylist(list) }) { Icon(Icons.Default.PlayArrow, "Reproduzir playlist", tint = Violet) }
                    IconButton(onClick = { onExport(list) }) { Icon(Icons.Default.Share, "Exportar e compartilhar", tint = Muted) }
                    IconButton(onClick = { onDeletePlaylist(list.id) }) { Icon(Icons.Default.DeleteOutline, "Excluir playlist", tint = Muted) }
                }
            }
        }
        editingTrack?.let { track -> TrackMetadataDialog(track = track, onDismiss = { editingTrack = null }, onSave = { title, artistName, albumName, trackYear, genre, trackNumber, discNumber, composer, comment, lyrics, artworkUri ->
            val ok = onEditTrack(track, title, artistName, albumName, trackYear, genre, trackNumber, discNumber, composer, comment, lyrics, artworkUri)
            if (ok) editingTrack = null
            ok
        }) }
        if (showNameDialog) AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Nova playlist") },
            text = { OutlinedTextField(value = playlistName, onValueChange = { playlistName = it }, label = { Text("Nome da playlist") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { onCreatePlaylist(playlistName, filtered.map { it.id }); showNameDialog = false }) { Text("Criar") } },
            dismissButton = { TextButton(onClick = { showNameDialog = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun TrackMetadataDialog(
    track: Track,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int, String, String, String, String, String, String, Uri?) -> Boolean
) {
    var title by remember(track.id) { mutableStateOf(track.title) }
    var artist by remember(track.id) { mutableStateOf(track.artist) }
    var album by remember(track.id) { mutableStateOf(track.album) }
    var year by remember(track.id) { mutableStateOf(if (track.year > 0) track.year.toString() else "") }
    var genre by remember(track.id) { mutableStateOf("") }
    var trackNumber by remember(track.id) { mutableStateOf("") }
    var discNumber by remember(track.id) { mutableStateOf("") }
    var composer by remember(track.id) { mutableStateOf("") }
    var comment by remember(track.id) { mutableStateOf("") }
    var lyrics by remember(track.id) { mutableStateOf("") }
    var selectedArtworkUri by remember(track.id) { mutableStateOf<Uri?>(null) }
    val artworkContext = androidx.compose.ui.platform.LocalContext.current
    val artworkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        selectedArtworkUri = uri
        if (uri != null) runCatching {
            artworkContext.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }
    var error by remember(track.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar informações") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("As alterações serão gravadas nas tags do próprio arquivo. O Android pode solicitar autorização de escrita.", color = Muted, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(title, { title = it }, label = { Text("Título") }, singleLine = true)
                OutlinedTextField(artist, { artist = it }, label = { Text("Artista") }, singleLine = true)
                OutlinedTextField(album, { album = it }, label = { Text("Álbum") }, singleLine = true)
                OutlinedTextField(year, { year = it.filter(Char::isDigit).take(4) }, label = { Text("Ano") }, singleLine = true)
                OutlinedTextField(genre, { genre = it }, label = { Text("Gênero") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(trackNumber, { trackNumber = it.filter(Char::isDigit).take(3) }, label = { Text("Faixa nº") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(discNumber, { discNumber = it.filter(Char::isDigit).take(3) }, label = { Text("Disco nº") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(composer, { composer = it }, label = { Text("Compositor") }, singleLine = true)
                OutlinedTextField(comment, { comment = it }, label = { Text("Comentário") }, singleLine = true)
                OutlinedTextField(lyrics, { lyrics = it }, label = { Text("Letra incorporada") }, minLines = 2, maxLines = 4)
                Text("CAPA DO ÁLBUM", color = Violet, style = MaterialTheme.typography.labelMedium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = RoundedCornerShape(10.dp), color = Panel, modifier = Modifier.size(76.dp)) {
                        if (selectedArtworkUri != null) AsyncImage(model = selectedArtworkUri, contentDescription = "Nova capa", contentScale = ContentScale.Crop)
                        else AlbumArtwork(track.albumArtUri, Modifier.fillMaxSize(), RoundedCornerShape(10.dp), 30.dp)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(if (selectedArtworkUri == null) "Manter capa atual" else "Nova capa selecionada", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { artworkPicker.launch(arrayOf("image/*")) }) {
                            Icon(Icons.Default.Image, null); Spacer(Modifier.width(5.dp)); Text("Escolher imagem")
                        }
                    }
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsedYear = year.toIntOrNull() ?: 0
                if (title.isBlank() || artist.isBlank() || album.isBlank()) error = "Preencha título, artista e álbum."
                else if (onSave(title, artist, album, parsedYear, genre, trackNumber, discNumber, composer, comment, lyrics, selectedArtworkUri)) onDismiss()
                else error = "Não foi possível gravar. O Android pode exigir autorização para editar este arquivo."
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun FilterDropdown(
    label: String,
    selected: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var query by remember(expanded) { mutableStateOf("") }
    val matchingOptions = remember(options, query) {
        if (query.isBlank()) options
        else options.filter { it.contains(query.trim(), ignoreCase = true) }
    }
    Box(modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 8.dp)
        ) {
            Text(if (selected == "Todos") label else selected, maxLines = 1, style = MaterialTheme.typography.labelSmall)
            Icon(Icons.Default.ArrowDropDown, null)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false; query = "" },
            modifier = Modifier.widthIn(min = 190.dp, max = 280.dp).heightIn(max = 360.dp)
        ) {
            // A lista é filtrada em tempo real enquanto o usuário digita.
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                singleLine = true,
                placeholder = { Text("Buscar $label…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Pesquisar $label") },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Limpar pesquisa")
                        }
                    }
                }
            )
            if (matchingOptions.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("Nenhuma opção encontrada", color = Muted) },
                    onClick = {},
                    enabled = false
                )
            } else {
                matchingOptions.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option, maxLines = 1) },
                        onClick = {
                            onSelect(option)
                            query = ""
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumArtwork(uri: android.net.Uri?, modifier: Modifier, shape: androidx.compose.ui.graphics.Shape, fallbackSize: androidx.compose.ui.unit.Dp = 30.dp) {
    Surface(modifier = modifier, shape = shape, color = Color(0xFF33264B)) {
        if (uri != null) AsyncImage(model = uri, contentDescription = "Capa do álbum", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.MusicNote, null, tint = Violet, modifier = Modifier.size(fallbackSize)) }
    }
}

@Composable
private fun TrackRow(
    track: Track,
    onClick: () -> Unit,
    isFavorite: Boolean = false,
    onFavoriteToggle: (() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AlbumArtwork(track.albumArtUri, Modifier.size(44.dp), RoundedCornerShape(12.dp), fallbackSize = 22.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(track.title, fontWeight = FontWeight.Medium, maxLines = 1)
            Text("${track.artist} • ${track.album}", color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
        if (onFavoriteToggle != null) {
            IconButton(onClick = onFavoriteToggle) {
                Icon(if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    if (isFavorite) "Remover dos favoritos" else "Adicionar aos favoritos",
                    tint = if (isFavorite) Violet else Muted)
            }
        } else Icon(Icons.Default.PlayCircleOutline, "Reproduzir", tint = Violet)
    }
}


@Composable
private fun QueueScreen(
    state: PlayerUiState,
    playlists: List<AuraPlaylist>,
    onAddPlaylist: (AuraPlaylist) -> Unit,
    onPlay: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onPlayNext: (Int) -> Unit,
    onClear: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit
) {
    var showPlaylistPicker by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Fila de reprodução", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("${state.queue.size} músicas na fila", color = Muted)
            }
            IconButton(onClick = { showPlaylistPicker = true }, enabled = playlists.isNotEmpty()) {
                Icon(Icons.Default.PlaylistAdd, "Adicionar playlist à fila", tint = Violet)
            }
            IconButton(onClick = onShuffle) {
                Icon(Icons.Default.Shuffle, "Aleatório", tint = if (state.shuffleEnabled) Violet else Muted)
            }
            IconButton(onClick = onRepeat) {
                val repeatIcon = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat
                Icon(repeatIcon, "Modo de repetição", tint = if (state.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF) Violet else Muted)
            }
            IconButton(onClick = onClear, enabled = state.queue.isNotEmpty()) {
                Icon(Icons.Default.DeleteSweep, "Limpar fila", tint = Muted)
            }
        }
        Text(
            when (state.repeatMode) {
                androidx.media3.common.Player.REPEAT_MODE_ONE -> "Repetir música atual"
                androidx.media3.common.Player.REPEAT_MODE_ALL -> "Repetir fila"
                else -> "Repetição desativada"
            }, color = Muted, style = MaterialTheme.typography.labelSmall
        )
        Spacer(Modifier.height(12.dp))
        if (state.queue.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.QueueMusic, null, tint = Muted, modifier = Modifier.size(54.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Sua fila está vazia", color = Muted)
                    Text("Escolha músicas na Biblioteca para começar.", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(state.queue, key = { index, item -> "$index-${item.mediaId}" }) { index, item ->
                    Row(
                        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).clickable { onPlay(index) }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AlbumArtwork(item.artworkUri, Modifier.size(48.dp), RoundedCornerShape(10.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            Text(item.title, color = if (item.isCurrent) Violet else Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(if (item.isCurrent) "Tocando agora · ${item.artist}" else item.artist, color = Muted, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { onPlayNext(index) }) { Icon(Icons.Default.SkipNext, "Tocar a seguir", tint = Violet) }
                        Column {
                            IconButton(onClick = { if (index > 0) onMove(index, index - 1) }, enabled = index > 0, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.KeyboardArrowUp, "Mover para cima", tint = if (index > 0) Color.White else Muted)
                            }
                            IconButton(onClick = { if (index < state.queue.lastIndex) onMove(index, index + 1) }, enabled = index < state.queue.lastIndex, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.KeyboardArrowDown, "Mover para baixo", tint = if (index < state.queue.lastIndex) Color.White else Muted)
                            }
                        }
                        IconButton(onClick = { onRemove(index) }) { Icon(Icons.Default.Close, "Remover da fila", tint = Muted) }
                    }
                }
            }
        }
        if (showPlaylistPicker) AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            title = { Text("Adicionar playlist à fila") },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    playlists.forEach { playlist ->
                        TextButton(onClick = { onAddPlaylist(playlist); showPlaylistPicker = false }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(playlist.name, color = Color.White)
                                Text("${playlist.trackIds.size} músicas", color = Muted, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPlaylistPicker = false }) { Text("Fechar") } }
        )
    }
}

@Composable
private fun FullPlayerScreen(
    state: PlayerUiState,
    onSeek: (Long) -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit
) {
    var draggingPosition by remember(state.positionMs, state.durationMs) { mutableFloatStateOf(state.positionMs.toFloat()) }
    val maxPosition = state.durationMs.coerceAtLeast(1L).toFloat()
    Column(
        Modifier.fillMaxSize().padding(bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("REPRODUZINDO AGORA", color = Violet, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(22.dp))
        Box(
            Modifier.fillMaxWidth().weight(1f).padding(horizontal = 22.dp)
                .background(Brush.linearGradient(listOf(Color(0xFF453064), Color(0xFF171321))), RoundedCornerShape(30.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AlbumArtwork(state.artworkUri, Modifier.fillMaxWidth(0.78f).aspectRatio(1f), RoundedCornerShape(24.dp), fallbackSize = 116.dp)
                Spacer(Modifier.height(12.dp))
                Text("AURA", color = Color.White.copy(alpha = .75f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(state.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(state.artist, color = Muted, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        if (state.album.isNotBlank()) Text(state.album, color = Muted, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(16.dp))
        Slider(
            value = draggingPosition.coerceIn(0f, maxPosition),
            onValueChange = { draggingPosition = it },
            onValueChangeFinished = { onSeek(draggingPosition.toLong()) },
            valueRange = 0f..maxPosition,
            enabled = state.hasItem && state.durationMs > 0L
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(draggingPosition.toLong()), color = Muted, style = MaterialTheme.typography.labelSmall)
            Text(formatTime(state.durationMs), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious, modifier = Modifier.size(60.dp)) { Icon(Icons.Default.SkipPrevious, "Anterior", modifier = Modifier.size(36.dp)) }
            Spacer(Modifier.width(22.dp))
            Surface(shape = CircleShape, color = Violet, modifier = Modifier.size(76.dp).clickable(onClick = onToggle)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Reproduzir ou pausar", tint = Night, modifier = Modifier.size(42.dp))
                }
            }
            Spacer(Modifier.width(22.dp))
            IconButton(onClick = onNext, modifier = Modifier.size(60.dp)) { Icon(Icons.Default.SkipNext, "Próxima", modifier = Modifier.size(36.dp)) }
        }
        Spacer(Modifier.height(18.dp))
        if (!state.hasItem) Text("Selecione uma música na Biblioteca para começar.", color = Muted)
    }
}

@Composable
private fun LyricsScreen(
    state: PlayerUiState,
    lines: List<LyricLine>,
    fileName: String,
    onChoose: () -> Unit
) {
    val activeIndex = remember(state.positionMs, lines) {
        lines.indexOfLast { it.timeMs <= state.positionMs }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex, lines) {
        if (activeIndex >= 0 && activeIndex < lines.size) listState.animateScrollToItem(activeIndex)
    }
    Column(Modifier.fillMaxSize()) {
        Text("Letras sincronizadas", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text(fileName, color = Muted, maxLines = 1)
        Spacer(Modifier.height(10.dp))
        Button(onClick = onChoose) { Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(8.dp)); Text("Selecionar arquivo .LRC") }
        Spacer(Modifier.height(12.dp))
        if (!state.hasItem) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Reproduza uma música para acompanhar a letra.", color = Muted) }
        } else if (lines.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Selecione um arquivo .LRC para exibir a letra sincronizada.", color = Muted)
            }
        } else {
            LazyColumn(state = listState, contentPadding = PaddingValues(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                items(lines.size) { index ->
                    val active = index == activeIndex
                    Text(
                        lines[index].text.ifBlank { "♪" },
                        modifier = Modifier.fillMaxWidth().clickable { }.padding(horizontal = 8.dp),
                        color = if (active) Violet else Muted.copy(alpha = 0.72f),
                        style = if (active) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

private fun formatTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L) / 1000L)
    return "%d:%02d".format(totalSeconds / 60L, totalSeconds % 60L)
}

@Composable
private fun AudioScreen(audioSessionId: Int, isPlaying: Boolean, visualizerPermissionGranted: Boolean) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val eqPrefs = remember { context.getSharedPreferences("aura_equalizer_ui", android.content.Context.MODE_PRIVATE) }
    var enabled by remember { mutableStateOf(eqPrefs.getBoolean("enabled", true)) }
    var bass by remember { mutableFloatStateOf(eqPrefs.getFloat("bass", 0.35f)) }
    var space by remember { mutableFloatStateOf(eqPrefs.getFloat("space", 0.20f)) }
    val bandLabels = listOf("60 Hz", "230 Hz", "910 Hz", "3,6 kHz", "14 kHz")
    val bandValues = remember {
        mutableStateListOf(
            eqPrefs.getFloat("band_0", 0f), eqPrefs.getFloat("band_1", 0f),
            eqPrefs.getFloat("band_2", 0f), eqPrefs.getFloat("band_3", 0f),
            eqPrefs.getFloat("band_4", 0f)
        )
    }
    val presets = listOf(
        "Flat" to listOf(0, 0, 0, 0, 0),
        "Rock" to listOf(500, 250, -150, 350, 550),
        "Pop" to listOf(-100, 250, 450, 250, -50),
        "Jazz" to listOf(350, 150, -100, 200, 350),
        "Clássico" to listOf(400, 250, -100, 250, 450),
        "Eletrônica" to listOf(600, 350, -100, 400, 600)
    )
    var selectedPreset by remember { mutableStateOf(eqPrefs.getString("preset", "Flat") ?: "Flat") }

    fun send(action: String, block: Intent.() -> Unit = {}) {
        context.sendBroadcast(Intent(action).setPackage(context.packageName).apply(block))
    }

    // Reaplica as preferências guardadas sempre que uma nova sessão de áudio fica ativa.
    LaunchedEffect(audioSessionId) {
        if (audioSessionId > 0) {
            send(com.aura.music.playback.AuraPlaybackService.ACTION_EQ_ENABLE) {
                putExtra(com.aura.music.playback.AuraPlaybackService.EXTRA_ENABLED, enabled)
            }
            send(com.aura.music.playback.AuraPlaybackService.ACTION_EQ_BASS) {
                putExtra(com.aura.music.playback.AuraPlaybackService.EXTRA_STRENGTH, (bass * 1000).toInt())
            }
            send(com.aura.music.playback.AuraPlaybackService.ACTION_EQ_VIRTUALIZER) {
                putExtra(com.aura.music.playback.AuraPlaybackService.EXTRA_STRENGTH, (space * 1000).toInt())
            }
            bandValues.forEachIndexed { index, level ->
                send(com.aura.music.playback.AuraPlaybackService.ACTION_EQ_BAND) {
                    putExtra(com.aura.music.playback.AuraPlaybackService.EXTRA_INDEX, index)
                    putExtra(com.aura.music.playback.AuraPlaybackService.EXTRA_LEVEL, level.toInt())
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // O visualizador agora é o primeiro elemento da aba Áudio e ocupa uma área de destaque.
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("VISUALIZAÇÃO EM TEMPO REAL", color = Violet, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text("Sinta o ritmo", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("Espectro de frequência e forma de onda da música em reprodução.", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(14.dp))
        LiveAudioVisualizer(
            audioSessionId = audioSessionId,
            isPlaying = isPlaying,
            permissionGranted = visualizerPermissionGranted,
            modifier = Modifier.fillMaxWidth().height(250.dp)
        )
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Equalizador", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Ajustes aplicados à sessão de áudio ativa", color = Muted)
            }
            Switch(checked = enabled, onCheckedChange = {
                enabled = it
                eqPrefs.edit().putBoolean("enabled", it).apply()
                send(com.aura.music.playback.AuraPlaybackService.ACTION_EQ_ENABLE) {
                    putExtra(com.aura.music.playback.AuraPlaybackService.EXTRA_ENABLED, it)
                }
            })
        }
        Spacer(Modifier.height(14.dp))
        Text("PRESETS", color = Violet, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(8.dp))
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(presets) { preset ->
                FilterChip(
                    selected = selectedPreset == preset.first,
                    onClick = {
                        selectedPreset = preset.first
                        eqPrefs.edit().putString("preset", preset.first).apply()
                        preset.second.forEachIndexed { index, level -> bandValues[index] = level.toFloat(); eqPrefs.edit().putFloat("band_$index", level.toFloat()).apply() }
                        send(com.aura.music.playback.AuraPlaybackService.ACTION_EQ_PRESET) {
                            putExtra(com.aura.music.playback.AuraPlaybackService.EXTRA_LEVELS, preset.second.toIntArray())
                        }
                    },
                    label = { Text(preset.first) }
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("EQUALIZAÇÃO DE 5 BANDAS", color = Violet, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(6.dp))
        bandLabels.forEachIndexed { index, label ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, modifier = Modifier.width(62.dp), color = Muted, style = MaterialTheme.typography.labelSmall)
                Slider(
                    modifier = Modifier.weight(1f),
                    value = bandValues[index].coerceIn(-1500f, 1500f),
                    onValueChange = { value ->
                        bandValues[index] = value
                        selectedPreset = "Personalizado"
                        eqPrefs.edit().putFloat("band_$index", value).putString("preset", "Personalizado").apply()
                        send(com.aura.music.playback.AuraPlaybackService.ACTION_EQ_BAND) {
                            putExtra(com.aura.music.playback.AuraPlaybackService.EXTRA_INDEX, index)
                            putExtra(com.aura.music.playback.AuraPlaybackService.EXTRA_LEVEL, value.toInt())
                        }
                    },
                    valueRange = -1500f..1500f,
                    enabled = enabled
                )
                Text("${(bandValues[index] / 100f).toInt()} dB", modifier = Modifier.width(48.dp), color = Muted, style = MaterialTheme.typography.labelSmall)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Reforço de graves", fontWeight = FontWeight.SemiBold)
        Slider(value = bass, onValueChange = {
            bass = it
            eqPrefs.edit().putFloat("bass", it).apply()
            send(com.aura.music.playback.AuraPlaybackService.ACTION_EQ_BASS) {
                putExtra(com.aura.music.playback.AuraPlaybackService.EXTRA_STRENGTH, (it * 1000).toInt())
            }
        }, enabled = enabled)
        Text("Ambiência / espacialidade", fontWeight = FontWeight.SemiBold)
        Slider(value = space, onValueChange = {
            space = it
            eqPrefs.edit().putFloat("space", it).apply()
            send(com.aura.music.playback.AuraPlaybackService.ACTION_EQ_VIRTUALIZER) {
                putExtra(com.aura.music.playback.AuraPlaybackService.EXTRA_STRENGTH, (it * 1000).toInt())
            }
        }, enabled = enabled)
        Spacer(Modifier.height(12.dp))
        Text(
            "O visualizador captura o sinal da sessão do player. A disponibilidade pode variar conforme o Android, o fabricante e a saída de áudio.",
            color = Muted, style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(24.dp))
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
