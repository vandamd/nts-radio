package com.vandam.nts.light

import androidx.compose.ui.graphics.ImageBitmap
import com.thelightphone.sdk.audio.LightAudio
import com.thelightphone.sdk.audio.LightAudioItem
import com.thelightphone.sdk.audio.LightAudioPlayback
import com.thelightphone.sdk.audio.LightAudioPlayer
import com.thelightphone.sdk.audio.LightAudioSource
import com.thelightphone.sdk.audio.LightMediaMetadata
import com.thelightphone.sdk.audio.LightPlayerSpec
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class PlaybackState { Stopped, Loading, Playing }

/** What the playing screen shows for a station. */
data class NowPlaying(
    val station: Station,
    val subtitle: String,
    val coverUrl: String?,
    val programme: Programme?,
)

private const val REFRESH_INTERVAL_MS = 60_000L

// Ink's playing screen waits up to a second for a new cover; this matches it.
internal const val COVER_WAIT_MS = 1_000L

// Covers are drawn at about half the screen width.
private const val COVER_SIZE_PX = 520

object Radio {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val api = NtsApi()
    private val detailsLoaded = CompletableDeferred<Unit>()
    private val playerReady = CompletableDeferred<LightAudioPlayer>()
    private var opening: Job? = null

    private val _programmes = MutableStateFlow<Map<Int, Programme>>(emptyMap())
    private val _mixtapeTitles = MutableStateFlow<Map<String, String>>(emptyMap())
    private val _covers = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    private val _station = MutableStateFlow<Station?>(null)
    private val _playback = MutableStateFlow(PlaybackState.Stopped)
    private val _failed = MutableStateFlow(false)

    val programmes: StateFlow<Map<Int, Programme>> = _programmes.asStateFlow()
    val mixtapeTitles: StateFlow<Map<String, String>> = _mixtapeTitles.asStateFlow()
    val covers: StateFlow<Map<String, ImageBitmap>> = _covers.asStateFlow()
    val station: StateFlow<Station?> = _station.asStateFlow()
    val playback: StateFlow<PlaybackState> = _playback.asStateFlow()
    val failed: StateFlow<Boolean> = _failed.asStateFlow()

    fun start() {
        scope.launch {
            // Keep the last successful details when the network fails.
            val programmes = scope.launch { runCatching { _programmes.value = api.liveProgrammes() } }
            val titles = scope.launch { runCatching { _mixtapeTitles.value = api.mixtapeTitles() } }
            programmes.join()
            titles.join()
            detailsLoaded.complete(Unit)
            loadCovers()
            while (true) {
                delay(REFRESH_INTERVAL_MS)
                refresh()
            }
        }
        scope.launch { refreshWhenShowsEnd() }
    }

    /**
     * Connects the detached player, which LightOS keeps playing after the tool's screens close.
     * Only one detached player may exist, so the first screen creates it for the whole tool.
     */
    fun connect(audio: LightAudio) {
        if (playerReady.isCompleted) return
        val player = audio.newPlayer(LightPlayerSpec(playback = LightAudioPlayback.Detached))
        playerReady.complete(player)
        scope.launch {
            // A session that outlived the tool's process is still playing its station.
            if (player.awaitReady()) {
                val id = player.queue.value.getOrNull(player.currentMediaItemIndex.value)?.id
                if (_station.value == null) _station.value = STATIONS.find { it.id == id }
            }
        }
        scope.launch {
            combine(player.isPlaying, player.playWhenReady) { playing, requested ->
                when {
                    playing -> PlaybackState.Playing
                    requested -> PlaybackState.Loading
                    else -> PlaybackState.Stopped
                }
            }.collect { _playback.value = it }
        }
        scope.launch { player.error.collect { _failed.value = it != null } }
    }

    private suspend fun refresh() {
        runCatching { _programmes.value = api.liveProgrammes() }
        runCatching { _mixtapeTitles.value = api.mixtapeTitles() }
        loadCovers()
    }

    /** Refresh as soon as the current live show ends so the next one appears on time. */
    private suspend fun refreshWhenShowsEnd() {
        while (true) {
            val nextEnd = _programmes.value.values.minOfOrNull { it.end }
            val wait = nextEnd?.let { it.toEpochMilli() - System.currentTimeMillis() + 1_000 } ?: REFRESH_INTERVAL_MS
            delay(wait.coerceAtLeast(1_000))
            if (nextEnd != null && Instant.now() >= nextEnd) {
                runCatching { _programmes.value = api.liveProgrammes() }
                loadCovers()
            }
        }
    }

    /** Loads every station's cover up front so switching stations shows its artwork straight away. */
    private suspend fun loadCovers() = coroutineScope {
        val urls = STATIONS.mapNotNull { nowPlaying(it).coverUrl }.toSet() - _covers.value.keys
        for (url in urls) {
            launch {
                runCatching { api.cover(url, COVER_SIZE_PX) }.onSuccess { cover ->
                    _covers.update { it + (url to cover) }
                }
            }
        }
    }

    fun nowPlaying(
        station: Station,
        programmes: Map<Int, Programme> = _programmes.value,
        mixtapeTitles: Map<String, String> = _mixtapeTitles.value,
    ): NowPlaying = when (station) {
        is Station.Live -> {
            val programme = programmes[station.channel]
            NowPlaying(station, programme?.title ?: "Live now", programme?.artworkUrl, programme)
        }
        is Station.Mixtape -> NowPlaying(
            station,
            mixtapeTitles[station.alias] ?: "NTS Infinite Mixtapes",
            station.coverUrl,
            programme = null,
        )
    }

    /**
     * Starts a station and opens the playing screen once its details and cover are ready, so the
     * screen appears complete with only the audio still loading.
     */
    fun open(station: Station, showPlaying: () -> Unit) {
        play(station)
        // A newer tap replaces this one, so only one playing screen opens.
        opening?.cancel()
        opening = scope.launch {
            detailsLoaded.await()
            val cover = nowPlaying(station).coverUrl
            if (cover != null) withTimeoutOrNull(COVER_WAIT_MS) { _covers.first { cover in it } }
            showPlaying()
        }
    }

    /** Plays a station from its live edge. */
    fun play(station: Station) {
        _station.value = station
        scope.launch {
            val player = playerReady.await()
            if (!player.awaitReady()) return@launch
            // Setting the queue again drops buffered audio, so playback starts at the live edge.
            player.setMediaQueue(listOf(queueItem(station)))
            player.play()
        }
    }

    fun toggle() {
        val station = _station.value ?: return
        if (_playback.value == PlaybackState.Stopped) {
            play(station)
        } else {
            scope.launch { playerReady.await().pause() }
        }
    }

    private fun queueItem(station: Station): LightAudioItem {
        val details = nowPlaying(station)
        return LightAudioItem(
            id = station.id,
            source = LightAudioSource.UrlSource(station.url),
            metadata = LightMediaMetadata(title = station.title, artist = details.subtitle, album = "NTS Radio"),
        )
    }
}
