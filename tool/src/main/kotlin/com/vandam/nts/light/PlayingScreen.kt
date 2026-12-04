package com.vandam.nts.light

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.gridUnitsAsDp
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private const val COVER_UNITS = 12.75f
private const val SIDE_UNITS = 2.35f
private const val BAR_UNITS = 0.375f
private const val TRACK_UNITS = 0.125f
private const val CONTROL_UNITS = 1.74f

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())

class PlayingScreen(sealedActivity: SealedLightActivity) : SimpleLightScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val station by Radio.station.collectAsState()

        LightTheme(colors = themeColors) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LightTopBar(leftButton = LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = { goBack() }))
                val current = station
                if (current == null) NothingPlaying() else Playing(current)
            }
        }
    }
}

@Composable
private fun NothingPlaying() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        LightText(text = "No stream playing", variant = LightTextVariant.Copy)
        Spacer(Modifier.height(1f.gridUnitsAsDp()))
        LightText(text = "Go back and play something!", variant = LightTextVariant.Copy)
    }
}

@Composable
private fun Playing(station: Station) {
    val programmes by Radio.programmes.collectAsState()
    val mixtapeTitles by Radio.mixtapeTitles.collectAsState()
    val covers by Radio.covers.collectAsState()
    val playback by Radio.playback.collectAsState()
    val failed by Radio.failed.collectAsState()

    // Show new details once their cover is ready (or after a second), so the screen changes together.
    val target = Radio.nowPlaying(station, programmes, mixtapeTitles)
    var shown by remember { mutableStateOf(target) }
    LaunchedEffect(target) {
        target.coverUrl?.let { url -> withTimeoutOrNull(COVER_WAIT_MS) { Radio.covers.first { url in it } } }
        shown = target
    }

    Spacer(Modifier.height(0.2f.gridUnitsAsDp()))
    Box(Modifier.size(COVER_UNITS.gridUnitsAsDp())) {
        shown.coverUrl?.let { covers[it] }?.let { cover ->
            Image(
                bitmap = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
    Spacer(Modifier.height(1f.gridUnitsAsDp()))
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = SIDE_UNITS.gridUnitsAsDp()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LightText(
            text = shown.station.title,
            variant = LightTextVariant.Copy,
            align = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        LightText(
            text = if (failed) "Couldn't play this stream" else shown.subtitle,
            variant = LightTextVariant.Detail,
            align = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(0.975f.gridUnitsAsDp()))
        // Mixtapes have no schedule; the empty space keeps play and pause in the same place.
        ShowProgress(shown.programme)
        Spacer(Modifier.height(1.075f.gridUnitsAsDp()))
        Box(
            modifier = Modifier.height(CONTROL_UNITS.gridUnitsAsDp()),
            contentAlignment = Alignment.Center,
        ) {
            if (playback == PlaybackState.Loading) {
                LightText(text = "Loading...", variant = LightTextVariant.Detail)
            } else {
                LightIcon(
                    icon = if (playback == PlaybackState.Playing) LightIcons.PAUSE else LightIcons.PLAY,
                    size = CONTROL_UNITS,
                    modifier = Modifier.clickable { Radio.toggle() },
                )
            }
        }
    }
}

/** A live show's progress through its scheduled time, with its start and end times. */
@Composable
private fun ShowProgress(programme: Programme?) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(programme) {
        while (programme != null) {
            now = Instant.now()
            delay(1_000)
        }
    }
    val fraction = programme?.let {
        val length = Duration.between(it.start, it.end).toMillis().coerceAtLeast(1)
        (Duration.between(it.start, now).toMillis().toFloat() / length).coerceIn(0f, 1f)
    }
    Column(Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier.fillMaxWidth().height(BAR_UNITS.gridUnitsAsDp()),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (fraction != null) {
                Box(
                    Modifier.fillMaxWidth()
                        .height(TRACK_UNITS.gridUnitsAsDp())
                        .background(LightThemeTokens.colors.content),
                )
                Box(
                    Modifier.fillMaxWidth(fraction)
                        .height(BAR_UNITS.gridUnitsAsDp())
                        .background(LightThemeTokens.colors.content),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 0.025f.gridUnitsAsDp()),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            LightText(text = programme?.let { CLOCK.format(it.start) } ?: " ", variant = LightTextVariant.Superfine)
            LightText(text = programme?.let { CLOCK.format(it.end) } ?: " ", variant = LightTextVariant.Superfine)
        }
    }
}
