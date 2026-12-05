package com.vandam.nts.light

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.audio.DefaultLightAudio
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightLazyScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable

private const val ROW_HEIGHT_UNITS = 3.7f
private const val THUMBNAIL_UNITS = 3.2f
private const val SETTINGS_ICON_UNITS = 1.25f

@InitialScreen
class StationsScreen(sealedActivity: SealedLightActivity) : RadioScreen(sealedActivity) {

    init {
        SettingsStore.load(lightContext.dataStore)
        Radio.start(lightContext.filesDir)
        Radio.connect(DefaultLightAudio(sealedActivity))
    }

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val settings by SettingsStore.settings.collectAsState()
        val hideImages = settings?.hideListImages ?: true

        LightTheme(colors = themeColors) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(
                        icon = LightIcons.SETTINGS,
                        sizeUnits = SETTINGS_ICON_UNITS,
                        onClick = { navigateTo(::SettingsScreen) },
                    ),
                    center = LightTopBarCenter.Text("NTS Radio"),
                    rightButton = LightBarButton.Icon(
                        painter = painterResource(R.drawable.ic_graphic_eq),
                        contentDescription = "Now playing",
                        onClick = { navigateTo(::PlayingScreen) },
                    ),
                    modifier = Modifier.padding(bottom = 1f.gridUnitsAsDp()),
                )
                LightLazyScrollView(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = 1f.gridUnitsAsDp()),
                    uniformItemHeightGridUnits = ROW_HEIGHT_UNITS,
                ) {
                    items(STATIONS, key = { it.id }) { station ->
                        StationRow(station, hideImages) { Radio.open(station) { navigateTo(::PlayingScreen) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun StationRow(station: Station, hideImage: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT_UNITS.gridUnitsAsDp())
            .lightClickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!hideImage) {
            Image(
                painter = painterResource(station.thumbnail),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .padding(end = 1f.gridUnitsAsDp())
                    .size(THUMBNAIL_UNITS.gridUnitsAsDp()),
            )
        }
        LightText(
            text = station.title,
            variant = LightTextVariant.Copy,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
