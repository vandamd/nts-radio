package com.vandam.nts.light

import androidx.compose.ui.graphics.ImageBitmap
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.audio.LightAudio
import com.thelightphone.sdk.audio.LightAudioItem
import com.thelightphone.sdk.audio.LightAudioPlayback
import com.thelightphone.sdk.audio.LightAudioPlayer
import com.thelightphone.sdk.audio.LightAudioSource
import com.thelightphone.sdk.audio.LightMediaMetadata
import com.thelightphone.sdk.audio.LightPlayerSpec
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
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

private class Cover(val url: String, val image: ImageBitmap)

private const val REFRESH_INTERVAL_MS = 60_000L

// NTS keeps listing a show for a few minutes after it ends.
private const val ENDED_SHOW_RETRY_MS = 10_000L

// Ink's playing screen waits up to a second for a new cover; this matches it.
internal const val COVER_WAIT_MS = 1_000L

object Radio {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var api: NtsApi
    private val detailsLoaded = CompletableDeferred<Unit>()
    private val playerReady = CompletableDeferred<LightAudioPlayer>()
    private var opening: Job? = null
    private var refreshedAt = 0L

    private val _programmes = MutableStateFlow<Map<Int, Programme>>(emptyMap())
    private val _mixtapeTitles = MutableStateFlow<Map<String, String>>(emptyMap())
    private val coverFiles = MutableStateFlow<Map<String, ByteArray>>(emptyMap())
    private val _station = MutableStateFlow<Station?>(null)
    private val _playback = MutableStateFlow(PlaybackState.Stopped)
    private val _failed = MutableStateFlow(false)
    private val visible = MutableStateFlow(false)

    val programmes: StateFlow<Map<Int, Programme>> = _programmes.asStateFlow()
    val mixtapeTitles: StateFlow<Map<String, String>> = _mixtapeTitles.asStateFlow()
    val station: StateFlow<Station?> = _station.asStateFlow()
    val playback: StateFlow<PlaybackState> = _playback.asStateFlow()
    val failed: StateFlow<Boolean> = _failed.asStateFlow()

    // Only the current station's cover is decoded; the others stay compressed until they are shown.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val cover: StateFlow<Cover?> = combine(_station, _programmes, coverFiles) { station, programmes, files ->
        station?.let { nowPlaying(it, programmes).coverUrl }?.let { url -> files[url]?.let { url to it } }
    }
        .distinctUntilChanged()
        .mapLatest { file -> file?.let { (url, bytes) -> runCatching { Cover(url, decodeCover(bytes)) }.getOrNull() } }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** Starts loading station details, keeping downloaded covers under [files]. */
    fun start(files: File) {
        if (::api.isInitialized) return
        api = NtsApi(File(files, "covers"))
        scope.launch {
            refresh()
            detailsLoaded.complete(Unit)
            loadCovers()
        }
        scope.launch { visible.collectLatest { if (it) keepFresh() } }
    }

    /** Tells the radio whether one of its screens is showing, so details refresh only while they are seen. */
    fun setVisible(isVisible: Boolean) {
        visible.value = isVisible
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

    /** Keeps the last successful details when the network fails. */
    private suspend fun refresh() {
        refreshedAt = System.currentTimeMillis()
        coroutineScope {
            launch { runCatching { _programmes.value = api.liveProgrammes() } }
            launch { runCatching { _mixtapeTitles.value = api.mixtapeTitles() } }
        }
    }

    /** Refreshes every minute, and as soon as a live show ends so the next one appears on time. */
    private suspend fun keepFresh() {
        detailsLoaded.await()
        while (true) {
            delay(nextRefreshAt() - System.currentTimeMillis())
            // Leaving the screen mid-refresh must not drop half of it.
            scope.launch {
                refresh()
                loadCovers()
            }.join()
        }
    }

    private fun nextRefreshAt(): Long {
        val regular = refreshedAt + REFRESH_INTERVAL_MS
        val showEnd = _programmes.value.values.minOfOrNull { it.end.toEpochMilli() + 1_000 } ?: return regular
        return if (showEnd > refreshedAt) minOf(showEnd, regular) else refreshedAt + ENDED_SHOW_RETRY_MS
    }

    /**
     * Downloads every station's cover up front so switching stations shows its artwork straight away,
     * and forgets the artwork of shows that have ended.
     */
    private suspend fun loadCovers() = coroutineScope {
        val urls = STATIONS.mapNotNull { nowPlaying(it).coverUrl }.toSet()
        coverFiles.update { files -> files.filterKeys { it in urls } }
        for (url in urls - coverFiles.value.keys) {
            launch {
                runCatching { api.cover(url) }.onSuccess { bytes -> coverFiles.update { it + (url to bytes) } }
            }
        }
    }

    /** The cover at [url], if it is the current station's and already decoded. */
    fun decodedCover(url: String?): ImageBitmap? = cover.value?.takeIf { it.url == url }?.image

    /** Waits for the cover at [url] to be decoded, once it is the current station's. */
    suspend fun awaitCover(url: String): ImageBitmap = cover.filterNotNull().first { it.url == url }.image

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
     * Starts a station and opens the playing screen once its details and any cover it shows are
     * ready, so the screen appears complete with only the audio still loading.
     */
    fun open(station: Station, showPlaying: () -> Unit) {
        play(station)
        // A newer tap replaces this one, so only one playing screen opens.
        opening?.cancel()
        opening = scope.launch {
            detailsLoaded.await()
            val hideImage = SettingsStore.settings.filterNotNull().first().hidePlayingImage
            val cover = nowPlaying(station).coverUrl?.takeUnless { hideImage }
            if (cover != null) withTimeoutOrNull(COVER_WAIT_MS) { awaitCover(cover) }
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

/** A screen showing the radio, which keeps its details fresh while one is visible. */
abstract class RadioScreen(sealedActivity: SealedLightActivity) : SimpleLightScreen<Unit>(sealedActivity) {
    override fun willShow() = Radio.setVisible(true)

    override fun willHide() = Radio.setVisible(false)

    override fun onAppPause() = Radio.setVisible(false)
}
