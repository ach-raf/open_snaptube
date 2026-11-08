package com.open.snaptube.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.open.snaptube.R
import com.open.snaptube.download.CommandBuilder
import com.open.snaptube.ui.components.AppTopBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings = state.settings

    Column(modifier = Modifier.fillMaxSize()) {
        AppTopBar(title = stringResource(R.string.tab_settings))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!viewModel.allFilesGranted()) {
                Card {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.storage_permission_needed),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(onClick = viewModel::openAllFilesAccessSettings) {
                            Text(stringResource(R.string.grant_all_files))
                        }
                    }
                }
            }

            OutlinedTextField(
                value = settings?.downloadPath ?: "",
                onValueChange = viewModel::setDownloadPath,
                label = { Text(stringResource(R.string.download_path)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (settings != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Dropdown(
                        label = stringResource(R.string.default_video_quality),
                        options = CommandBuilder.VIDEO_QUALITIES,
                        selected = settings.videoQuality,
                        onSelect = viewModel::setVideoQuality,
                        modifier = Modifier.weight(1f),
                    )
                    Dropdown(
                        label = stringResource(R.string.default_audio_format),
                        options = CommandBuilder.AUDIO_FORMATS,
                        selected = settings.audioFormat,
                        onSelect = viewModel::setAudioFormat,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Dropdown(
                        label = stringResource(R.string.audio_bitrate),
                        options = CommandBuilder.AUDIO_BITRATES,
                        selected = settings.audioBitrate,
                        onSelect = viewModel::setAudioBitrate,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Section(stringResource(R.string.section_engine)) {
                Text(
                    stringResource(R.string.ytdlp_version, state.ytdlpVersion ?: "…"),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (state.engineError != null) {
                    Text(
                        state.engineError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (state.updating) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                state.updateMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(onClick = viewModel::updateYtDlp, enabled = !state.updating) {
                    Text(stringResource(R.string.update_ytdlp))
                }
            }
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) { Column { content() } }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Dropdown(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}
