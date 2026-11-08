package com.open.snaptube.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.open.snaptube.R
import com.open.snaptube.download.CommandBuilder
import com.open.snaptube.domain.model.DownloadType
import com.open.snaptube.ui.components.AppTopBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    // pick up a share-intent URL whenever the tab becomes visible again
    LaunchedEffect(Unit) { viewModel.consumeSharedUrl() }

    Column(modifier = Modifier.fillMaxSize()) {
        AppTopBar(title = stringResource(R.string.app_name))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = state.url,
                onValueChange = viewModel::setUrl,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.url_label)) },
                placeholder = { Text("https://…") },
                singleLine = true,
                trailingIcon = {
                    AssistChip(
                        onClick = {
                            clipboard.getText()?.toString()?.let { viewModel.setUrl(it.trim()) }
                        },
                        label = { Text(stringResource(R.string.paste)) },
                    )
                },
            )

            // download type
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DownloadType.entries.forEach { type ->
                    FilterChip(
                        selected = state.type == type,
                        onClick = { viewModel.setType(type) },
                        label = { Text(type.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }

            when (state.type) {
                DownloadType.VIDEO -> {
                    Dropdown(
                        label = stringResource(R.string.quality),
                        options = CommandBuilder.VIDEO_QUALITIES,
                        selected = state.quality,
                        onSelect = viewModel::setQuality,
                    )
                    Dropdown(
                        label = stringResource(R.string.container),
                        options = CommandBuilder.VIDEO_CONTAINERS,
                        selected = state.container,
                        onSelect = viewModel::setContainer,
                    )
                }
                DownloadType.AUDIO -> {
                    Dropdown(
                        label = stringResource(R.string.audio_format),
                        options = CommandBuilder.AUDIO_FORMATS,
                        selected = state.audioFormat,
                        onSelect = viewModel::setAudioFormat,
                    )
                    Dropdown(
                        label = stringResource(R.string.audio_bitrate),
                        options = CommandBuilder.AUDIO_BITRATES,
                        selected = state.audioBitrate,
                        onSelect = viewModel::setAudioBitrate,
                    )
                }
                DownloadType.IMAGE -> {
                    Text(
                        stringResource(R.string.image_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                DownloadType.GALLERY -> {
                    Text(
                        stringResource(R.string.gallery_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Button(
                onClick = viewModel::queueDownload,
                enabled = state.url.isNotBlank() && state.engineReady,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.download))
            }

            if (!state.engineReady) {
                Text(
                    state.engineError ?: stringResource(R.string.engine_preparing),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.engineError != null) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            state.queuedMessage?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Dropdown(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            modifier = Modifier.width(200.dp),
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
}
