package com.open.snaptube.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.open.snaptube.R
import com.open.snaptube.download.CommandBuilder
import com.open.snaptube.ui.components.ScreenHeader
import com.open.snaptube.ui.components.SecondaryButton
import com.open.snaptube.ui.components.SectionLabel
import com.open.snaptube.ui.components.SettingsDivider
import com.open.snaptube.ui.components.SettingsGroup
import com.open.snaptube.ui.components.SettingsMenuRow
import com.open.snaptube.ui.theme.DepthTheme
import com.open.snaptube.ui.theme.Radius
import com.open.snaptube.ui.theme.Spacing
import com.open.snaptube.ui.theme.tabular
import com.open.snaptube.ui.theme.trough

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
            if (!viewModel.allFilesGranted()) {
                WarningCard(
                    text = stringResource(R.string.storage_permission_needed),
                    actionLabel = stringResource(R.string.grant_all_files),
                    onAction = viewModel::openAllFilesAccessSettings,
                )
            }

            SectionLabel(stringResource(R.string.section_download))
            if (settings != null) {
                SettingsGroup {
                    Box(Modifier.padding(Spacing.md)) {
                        OutlinedTextField(
                            value = settings.downloadPath,
                            onValueChange = viewModel::setDownloadPath,
                            label = { Text(stringResource(R.string.download_path)) },
                            singleLine = true,
                            shape = RoundedCornerShape(Radius.control),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = DepthTheme.colors.elevated,
                                unfocusedContainerColor = DepthTheme.colors.elevated,
                            ),
                            modifier = Modifier.fillMaxWidth(),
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

            SectionLabel(stringResource(R.string.section_engine))
            SettingsGroup {
                Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        stringResource(R.string.ytdlp_version, state.ytdlpVersion ?: "…"),
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = DepthTheme.colors.text,
                    )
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

/** Permission/storage warnings: warning-toned trough card, never a silent blocker. */
@Composable
private fun WarningCard(text: String, actionLabel: String, onAction: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .trough(RoundedCornerShape(Radius.row), DepthTheme.colors.warning.copy(alpha = 0.12f))
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.Folder,
                contentDescription = null,
                tint = DepthTheme.colors.warning,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = DepthTheme.colors.text,
            )
        }
        SecondaryButton(text = actionLabel, onClick = onAction, modifier = Modifier.fillMaxWidth())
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
