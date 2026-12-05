package com.vandam.nts.light

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable

private const val TOGGLE_HEIGHT_UNITS = 3f
private const val TOGGLE_GAP_UNITS = 2.95f
private const val TOGGLE_INSET_UNITS = 2.65f

class SettingsScreen(sealedActivity: SealedLightActivity) : SimpleLightScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val settings by SettingsStore.settings.collectAsState()

        LightTheme(colors = themeColors) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = { goBack() }),
                    center = LightTopBarCenter.Text("Settings"),
                    modifier = Modifier.padding(bottom = 0.54f.gridUnitsAsDp()),
                )
                settings?.let {
                    Column(verticalArrangement = Arrangement.spacedBy(TOGGLE_GAP_UNITS.gridUnitsAsDp())) {
                        Toggle("Hide list images", it.hideListImages, SettingsStore::setHideListImages)
                        Toggle("Hide player image", it.hidePlayingImage, SettingsStore::setHidePlayingImage)
                    }
                }
            }
        }
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(TOGGLE_HEIGHT_UNITS.gridUnitsAsDp())
            .padding(start = TOGGLE_INSET_UNITS.gridUnitsAsDp())
            .lightClickable { onChange(!on) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightIcon(icon = if (on) LightIcons.TOGGLE_STATE_ON else LightIcons.TOGGLE_STATE_OFF)
        Spacer(Modifier.width(1f.gridUnitsAsDp()))
        LightText(text = label, variant = LightTextVariant.Heading, maxLines = 1)
    }
}
