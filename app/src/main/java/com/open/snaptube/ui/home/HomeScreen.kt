package com.open.snaptube.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.open.snaptube.R
import com.open.snaptube.download.CommandBuilder
import com.open.snaptube.domain.model.DownloadType
import com.open.snaptube.ui.components.MenuField
import com.open.snaptube.ui.components.PillSelector
import com.open.snaptube.ui.components.PrimaryButton
import com.open.snaptube.ui.components.ScreenHeader
import com.open.snaptube.ui.theme.Depth
import com.open.snaptube.ui.theme.DepthTheme
import com.open.snaptube.ui.theme.Radius
import com.open.snaptube.ui.theme.Spacing
import com.open.snaptube.ui.theme.raised
import com.open.snaptube.ui.theme.trough

@Composable
fun HomeScreen(viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    // pick up a share-intent URL whenever the tab becomes visible again
    LaunchedEffect(Unit) { viewModel.consumeSharedUrl() }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.app_name))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            if (!state.engineReady) {
                EngineBanner(error = state.engineError)
            }

            UrlField(
                value = state.url,
                onValueChange = viewModel::setUrl,
                onPaste = { clipboard.getText()?.toString()?.let { viewModel.setUrl(it.trim()) } },
            )

            PillSelector(
                options = DownloadType.entries,
                selected = state.type,
                onSelect = viewModel::setType,
                label = { typeLabel(it) },
                icon = { typeIcon(it) },
            )

            when (state.type) {
                DownloadType.VIDEO -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        MenuField(
                            label = stringResource(R.string.quality),
                            options = CommandBuilder.VIDEO_QUALITIES,
                            selected = state.quality,
                            onSelect = viewModel::setQuality,
                            modifier = Modifier.weight(1f),
                        )
                        MenuField(
                            label = stringResource(R.string.container),
                            options = CommandBuilder.VIDEO_CONTAINERS,
                            selected = state.container,
                            onSelect = viewModel::setContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                DownloadType.AUDIO -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        MenuField(
                            label = stringResource(R.string.audio_format),
                            options = CommandBuilder.AUDIO_FORMATS,
                            selected = state.audioFormat,
                            onSelect = viewModel::setAudioFormat,
                            modifier = Modifier.weight(1f),
                        )
                        MenuField(
                            label = stringResource(R.string.audio_bitrate),
                            options = CommandBuilder.AUDIO_BITRATES,
                            selected = state.audioBitrate,
                            onSelect = viewModel::setAudioBitrate,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                DownloadType.IMAGE -> HintLine(stringResource(R.string.image_hint))
                DownloadType.GALLERY -> HintLine(stringResource(R.string.gallery_hint))
            }

            state.queuedTitle?.let { title ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = DepthTheme.colors.success,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        stringResource(R.string.queued, title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = DepthTheme.colors.success,
                    )
                }
            }
        }

        // pinned CTA: always reachable, the one loud element on the screen
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(DepthTheme.colors.bg),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(DepthTheme.colors.hairline),
            )
            Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md).navigationBarsPadding()) {
                PrimaryButton(
                    text = stringResource(R.string.download),
                    onClick = viewModel::queueDownload,
                    enabled = state.url.isNotBlank() && state.engineReady,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun typeLabel(type: DownloadType): String =
    type.name.lowercase().replaceFirstChar { it.uppercase() }

private fun typeIcon(type: DownloadType): ImageVector = when (type) {
    DownloadType.VIDEO -> Icons.Filled.Movie
    DownloadType.AUDIO -> Icons.Filled.MusicNote
    DownloadType.IMAGE -> Icons.Filled.Image
    DownloadType.GALLERY -> Icons.Filled.PhotoLibrary
}

/** The hero input — the main feature of the screen, so it gets the loudest container. */
@Composable
private fun UrlField(
    value: String,
    onValueChange: (String) -> Unit,
    onPaste: () -> Unit,
) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .raised(RoundedCornerShape(Radius.panel), Depth.MEDIUM, DepthTheme.colors.elevated),
        placeholder = { Text(stringResource(R.string.url_placeholder), color = DepthTheme.colors.textFaint) },
        singleLine = true,
        shape = RoundedCornerShape(Radius.panel),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
            cursorColor = DepthTheme.colors.accent,
            focusedTextColor = DepthTheme.colors.text,
            unfocusedTextColor = DepthTheme.colors.text,
        ),
        trailingIcon = {
            TextButton(onClick = onPaste) { Text(stringResource(R.string.paste)) }
        },
    )
}

/** Loading / error state for the engine — never a silent wait. */
@Composable
private fun EngineBanner(error: String?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .trough(RoundedCornerShape(Radius.row), DepthTheme.colors.inset)
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        if (error != null) {
            Text(
                error,
                style = MaterialTheme.typography.bodySmall,
                color = DepthTheme.colors.danger,
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = DepthTheme.colors.accent,
                )
                Text(
                    stringResource(R.string.engine_preparing),
                    style = MaterialTheme.typography.bodySmall,
                    color = DepthTheme.colors.textMuted,
                )
            }
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = DepthTheme.colors.accent,
                trackColor = Color.Transparent,
            )
        }
    }
}

@Composable
private fun HintLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = DepthTheme.colors.textMuted,
        modifier = Modifier.padding(horizontal = Spacing.xs),
    )
}
