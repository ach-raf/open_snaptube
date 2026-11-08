package com.open.snaptube.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.open.snaptube.R
import com.open.snaptube.download.CommandBuilder
import com.open.snaptube.download.MediaStorePublisher
import com.open.snaptube.ui.components.ScreenHeader
import com.open.snaptube.ui.components.SecondaryButton
import com.open.snaptube.ui.components.SectionLabel
import com.open.snaptube.ui.components.SettingsDivider
import com.open.snaptube.ui.components.SettingsGroup
import com.open.snaptube.ui.components.SettingsMenuRow
import com.open.snaptube.ui.theme.DepthTheme
import com.open.snaptube.ui.theme.Spacing
import com.open.snaptube.ui.theme.ThemeMode
import com.open.snaptube.ui.theme.tabular

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings = state.settings

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.tab_settings))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            SectionLabel(stringResource(R.string.section_download))
            if (settings != null) {
                SettingsGroup {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            stringResource(R.string.settings_saved_to),
                            style = MaterialTheme.typography.bodyMedium,
                            color = DepthTheme.colors.text,
                        )
                        Text(
                            "Downloads/" + MediaStorePublisher.FOLDER,
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            color = DepthTheme.colors.textMuted,
                        )
                    }
                    SettingsDivider()
                    SettingsMenuRow(
                        label = stringResource(R.string.default_video_quality),
                        options = CommandBuilder.VIDEO_QUALITIES,
                        selected = settings.videoQuality,
                        onSelect = viewModel::setVideoQuality,
                    )
                    SettingsDivider()
                    SettingsMenuRow(
                        label = stringResource(R.string.default_audio_format),
                        options = CommandBuilder.AUDIO_FORMATS,
                        selected = settings.audioFormat,
                        onSelect = viewModel::setAudioFormat,
                    )
                    SettingsDivider()
                    SettingsMenuRow(
                        label = stringResource(R.string.audio_bitrate),
                        options = CommandBuilder.AUDIO_BITRATES,
                        selected = settings.audioBitrate,
                        onSelect = viewModel::setAudioBitrate,
                    )
                }
            }

            SectionLabel(stringResource(R.string.settings_appearance))
            SettingsGroup {
                val themeLabels = mapOf(
                    ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                    ThemeMode.DARK to stringResource(R.string.theme_dark),
                    ThemeMode.LIGHT to stringResource(R.string.theme_light),
                )
                SettingsMenuRow(
                    label = stringResource(R.string.settings_theme),
                    options = themeLabels.values.toList(),
                    selected = themeLabels[state.themeMode] ?: themeLabels[ThemeMode.DARK]!!,
                    onSelect = { label ->
                        viewModel.setThemeMode(
                            themeLabels.firstNotNullOfOrNull { (mode, text) -> if (text == label) mode else null }
                                ?: ThemeMode.DARK,
                        )
                    },
                )
            }

            SectionLabel(stringResource(R.string.section_engine))
            SettingsGroup {
                Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        stringResource(R.string.ytdlp_version, state.ytdlpVersion ?: stringResource(R.string.ytdlp_version_bundled)),
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = DepthTheme.colors.text,
                    )
                    Text(
                        stringResource(
                            R.string.settings_last_checked,
                            if (state.lastUpdateCheck > 0L) lastCheckedFormat.format(java.util.Date(state.lastUpdateCheck))
                            else stringResource(R.string.settings_last_checked_never),
                        ),
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = DepthTheme.colors.textMuted,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.settings_auto_update),
                            style = MaterialTheme.typography.bodyMedium,
                            color = DepthTheme.colors.text,
                        )
                        Switch(
                            checked = state.autoUpdate,
                            onCheckedChange = viewModel::setAutoUpdate,
                        )
                    }
                    if (state.engineError != null) {
                        Text(
                            state.engineError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = DepthTheme.colors.danger,
                        )
                    }
                    if (state.updating) {
                        IndeterminateLine()
                    }
                    state.updateMessage?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = DepthTheme.colors.textMuted)
                    }
                    SecondaryButton(
                        text = stringResource(R.string.update_ytdlp),
                        onClick = viewModel::updateYtDlp,
                        enabled = !state.updating,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun IndeterminateLine() {
    androidx.compose.material3.LinearProgressIndicator(
        modifier = Modifier.fillMaxWidth(),
        color = DepthTheme.colors.accent,
        trackColor = Color.Transparent,
    )
}

private val lastCheckedFormat = java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault())
