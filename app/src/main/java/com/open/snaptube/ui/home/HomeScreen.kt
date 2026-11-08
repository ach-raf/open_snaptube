package com.open.snaptube.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.open.snaptube.R
import com.open.snaptube.data.local.DownloadItemEntity
import com.open.snaptube.download.CommandBuilder
import com.open.snaptube.domain.model.DownloadType
import com.open.snaptube.download.FriendlyError
import com.open.snaptube.download.LinkMeta
import com.open.snaptube.ui.components.AccentProgress
import com.open.snaptube.ui.components.AppSnackbarHost
import com.open.snaptube.ui.components.ChipRow
import com.open.snaptube.ui.components.DepthCard
import com.open.snaptube.ui.components.IconBadge
import com.open.snaptube.ui.components.MenuField
import com.open.snaptube.ui.components.ModeSwitch
import com.open.snaptube.ui.components.OptionsSheet
import com.open.snaptube.ui.components.PrimaryButton
import com.open.snaptube.ui.components.PillSelector
import com.open.snaptube.ui.components.Shimmer
import com.open.snaptube.ui.components.SecondaryButton
import com.open.snaptube.ui.components.StatusChip
import com.open.snaptube.ui.components.Thumbnail
import com.open.snaptube.ui.components.UrlBar
import com.open.snaptube.ui.components.rememberReducedMotion
import com.open.snaptube.ui.theme.Depth
import com.open.snaptube.ui.theme.DepthTheme
import com.open.snaptube.ui.theme.Radius
import com.open.snaptube.ui.theme.Spacing
import com.open.snaptube.ui.theme.tabular
import com.open.snaptube.ui.theme.trough
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Home: paste/share a link, see it understood (preview), pick a mode, hit the pinned CTA.
 * No title band — the wordmark is one 20sp row; the link preview is the hero.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
    onOpenDownloads: () -> Unit = {},
    onOpenAccounts: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val offline by viewModel.offline.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val snackbarHost = remember { androidx.compose.material3.SnackbarHostState() }

    // clipboard suggestion, refreshed each time the screen resumes
    var clipboardUrl by remember { mutableStateOf<String?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        clipboardUrl = clipboard.getText()?.toString()?.trim()
            ?.takeIf { it.startsWith("http", ignoreCase = true) && it != state.url }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(state.queuedTitle) {
        state.queuedTitle?.let {
            val result = snackbarHost.showSnackbar(
                message = context.getString(R.string.added_to_queue),
                actionLabel = context.getString(R.string.view),
            )
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) onOpenDownloads()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
        ) {
            HeaderRow(state = state, onRetryEngine = viewModel::retryEngine)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                UrlBar(
                    value = state.url,
                    onValueChange = viewModel::setUrl,
                    onPaste = { clipboard.getText()?.toString()?.trim()?.let(viewModel::setUrl) },
                    placeholderText = stringResource(R.string.url_placeholder),
                )
                clipboardUrl?.takeIf { state.url.isBlank() }?.let { suggested ->
                    PasteChip(url = suggested) {
                        viewModel.setUrl(suggested)
                        clipboardUrl = null
                    }
                }

                val reducedMotion = rememberReducedMotion()
                AnimatedContent(
                    targetState = state.preview,
                    transitionSpec = {
                        if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else fadeIn(tween(220)) togetherWith fadeOut(tween(120))
                    },
                    label = "preview",
                ) { preview ->
                    when (preview) {
                        PreviewState.Idle -> if (state.url.isBlank()) {
                            Onboarding(recent = recent, onOpenDownloads = onOpenDownloads)
                        } else Unit
                        PreviewState.Loading -> PreviewSkeleton()
                        is PreviewState.Ready -> PreviewCard(meta = preview.meta)
                        is PreviewState.Failed -> PreviewFailed(
                            kind = preview.kind,
                            onOpenAccounts = onOpenAccounts,
                        )
                    }
                }

                ModeSwitch(selected = state.type, onSelect = viewModel::setType)

                OptionsRow(state = state, viewModel = viewModel)
            }

            // pinned CTA — the one loud element, above the nav bar, IME aware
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
                if (offline) {
                    OfflineStrip()
                }
                AppSnackbarHost(
                    hostState = snackbarHost,
                    modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                )
                Column(
                    Modifier
                        .padding(horizontal = Spacing.lg, vertical = Spacing.md)
                        .navigationBarsPadding(),
                ) {
                    PrimaryButton(
                        text = stringResource(R.string.download),
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.queueDownload()
                        },
                        enabled = state.url.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Wordmark row + engine status dot on the right. */
@Composable
private fun HeaderRow(state: HomeUiState, onRetryEngine: () -> Unit) {
    var showEngineSheet by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // the app glyph doubles as the wordmark icon
        Icon(
            painter = androidx.compose.ui.res.painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            tint = DepthTheme.colors.accent,
            modifier = Modifier.size(22.dp),
        )
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            color = DepthTheme.colors.text,
            modifier = Modifier.weight(1f),
        )
        EngineDot(state = state, onClick = { showEngineSheet = true })
    }
    if (showEngineSheet) {
        EngineSheet(state = state, onRetry = onRetryEngine, onDismiss = { showEngineSheet = false })
    }
}

@Composable
private fun EngineDot(state: HomeUiState, onClick: () -> Unit) {
    val color = when {
        state.engineError != null -> DepthTheme.colors.danger
        !state.engineReady -> DepthTheme.colors.warning
        else -> DepthTheme.colors.success
    }
    val description = when {
        state.engineError != null -> state.engineError ?: ""
        !state.engineReady -> stringResource(R.string.engine_status_preparing)
        else -> stringResource(R.string.engine_status_ready)
    }
    val pulse = if (!state.engineReady && state.engineError == null && !rememberReducedMotion()) {
        val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "engine-pulse")
        val alpha by transition.animateFloat(
            initialValue = 0.15f,
            targetValue = 0.45f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                androidx.compose.animation.core.tween(700),
                androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "engine-halo",
        )
        alpha
    } else {
        0.15f
    }
    Box(
        modifier = Modifier
            .size(36.dp)
            .semantics { contentDescription = description }
            .background(color.copy(alpha = pulse), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(9.dp).background(color, CircleShape))
    }
}

@Composable
private fun EngineSheet(state: HomeUiState, onRetry: () -> Unit, onDismiss: () -> Unit) {
    OptionsSheet(title = stringResource(R.string.engine_error_title), onDismiss = onDismiss) {
        Text(
            text = state.engineError ?: stringResource(R.string.engine_status_ready),
            style = MaterialTheme.typography.bodyMedium,
            color = if (state.engineError != null) DepthTheme.colors.danger else DepthTheme.colors.textMuted,
        )
        SecondaryButton(
            text = stringResource(R.string.retry_engine),
            onClick = { onRetry(); onDismiss() },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Quiet inline offline notice; the CTA stays enabled — WorkManager waits for a connection. */
@Composable
private fun OfflineStrip() {
    Text(
        stringResource(R.string.offline_notice),
        style = MaterialTheme.typography.labelMedium,
        color = DepthTheme.colors.warning,
        maxLines = 1,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .background(DepthTheme.colors.warning.copy(alpha = 0.10f))
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
    )
}

@Composable
private fun PasteChip(url: String, onPaste: () -> Unit) {
    val host = remember(url) {
        url.substringAfter("://", missingDelimiterValue = url).substringBefore("/")
    }
    Text(
        text = stringResource(R.string.paste_copied_link) + " · " + host,
        style = MaterialTheme.typography.labelMedium,
        color = DepthTheme.colors.accent,
        maxLines = 1,
        modifier = Modifier
            .fillMaxWidth()
            .trough(RoundedCornerShape(Radius.pill), DepthTheme.colors.accentSoft)
            .clickable(onClick = onPaste)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm + 2.dp),
    )
}

// ---------- preview states ----------

@Composable
private fun Onboarding(recent: List<DownloadItemEntity>, onOpenDownloads: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        Text(
            stringResource(R.string.home_onboard_line),
            style = MaterialTheme.typography.bodyLarge,
            color = DepthTheme.colors.textMuted,
        )
        if (recent.isNotEmpty()) {
            Text(
                stringResource(R.string.home_recent),
                style = MaterialTheme.typography.labelMedium,
                color = DepthTheme.colors.textFaint,
            )
            recent.forEach { item ->
                RecentRow(item = item, onClick = onOpenDownloads)
            }
        }
    }
}

@Composable
private fun RecentRow(item: DownloadItemEntity, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.row))
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        IconBadge(icon(item.type))
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleSmall,
                color = DepthTheme.colors.text,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Text(
                item.type.name.lowercase() + " · " + dateFormat.format(Date(item.createdAt)),
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = DepthTheme.colors.textFaint,
            )
        }
    }
}

@Composable
private fun PreviewSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Shimmer(modifier = Modifier.fillMaxWidth().height(200.dp), radius = Radius.panel)
        Shimmer(modifier = Modifier.fillMaxWidth(0.7f).height(18.dp))
        Shimmer(modifier = Modifier.fillMaxWidth(0.45f).height(14.dp))
    }
}

@Composable
private fun PreviewCard(meta: LinkMeta) {
    DepthCard {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Box {
                Thumbnail(
                    url = meta.thumbnail,
                    type = if (meta.isGallery) DownloadType.GALLERY else DownloadType.VIDEO,
                    cornerText = when {
                        meta.isGallery -> stringResource(R.string.gallery_photos, meta.entryCount)
                        meta.durationSec != null && meta.durationSec > 0 -> formatDuration(meta.durationSec)
                        else -> null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                meta.title,
                style = MaterialTheme.typography.titleMedium,
                color = DepthTheme.colors.text,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            val who = listOfNotNull(meta.uploader, meta.site).joinToString(" · ")
            if (who.isNotEmpty()) {
                Text(
                    who,
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = DepthTheme.colors.textFaint,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PreviewFailed(kind: FriendlyError.Kind, onOpenAccounts: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .trough(RoundedCornerShape(Radius.row), DepthTheme.colors.inset)
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(
            when (kind) {
                FriendlyError.Kind.LOGIN_REQUIRED -> stringResource(R.string.err_login_required)
                FriendlyError.Kind.UNAVAILABLE -> stringResource(R.string.err_unavailable)
                FriendlyError.Kind.UNSUPPORTED -> stringResource(R.string.err_unsupported)
                FriendlyError.Kind.NETWORK -> stringResource(R.string.err_network)
                FriendlyError.Kind.OUTDATED_ENGINE -> stringResource(R.string.err_outdated)
                FriendlyError.Kind.UNKNOWN -> stringResource(R.string.err_unknown)
            },
            style = MaterialTheme.typography.bodySmall,
            color = DepthTheme.colors.danger,
        )
        Text(
            stringResource(R.string.preview_failed_try_anyway),
            style = MaterialTheme.typography.bodySmall,
            color = DepthTheme.colors.textMuted,
        )
        if (kind == FriendlyError.Kind.LOGIN_REQUIRED) {
            SecondaryButton(
                text = stringResource(R.string.open_accounts),
                onClick = onOpenAccounts,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ---------- options ----------

@Composable
private fun OptionsRow(state: HomeUiState, viewModel: HomeViewModel) {
    var showSheet by remember { mutableStateOf(false) }
    when (state.type) {
        DownloadType.VIDEO -> {
            ChipRow(
                options = CommandBuilder.VIDEO_QUALITIES,
                selected = state.quality,
                onSelect = viewModel::setQuality,
                label = { it },
            )
            TextButton(onClick = { showSheet = true }) {
                Text(stringResource(R.string.more_options), color = DepthTheme.colors.accent)
            }
            if (showSheet) {
                OptionsSheet(title = stringResource(R.string.more_options), onDismiss = { showSheet = false }) {
                    MenuField(
                        label = stringResource(R.string.container),
                        options = CommandBuilder.VIDEO_CONTAINERS,
                        selected = state.container,
                        onSelect = viewModel::setContainer,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        DownloadType.AUDIO -> {
            ChipRow(
                options = CommandBuilder.AUDIO_FORMATS,
                selected = state.audioFormat,
                onSelect = viewModel::setAudioFormat,
                label = { it },
            )
            TextButton(onClick = { showSheet = true }) {
                Text(stringResource(R.string.more_options), color = DepthTheme.colors.accent)
            }
            if (showSheet) {
                OptionsSheet(title = stringResource(R.string.more_options), onDismiss = { showSheet = false }) {
                    MenuField(
                        label = stringResource(R.string.audio_bitrate),
                        options = CommandBuilder.AUDIO_BITRATES,
                        selected = state.audioBitrate,
                        onSelect = viewModel::setAudioBitrate,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        DownloadType.IMAGE -> HintLine(stringResource(R.string.image_hint))
        DownloadType.GALLERY -> HintLine(stringResource(R.string.gallery_hint))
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

// ---------- helpers ----------

private val dateFormat = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault())

private fun icon(type: DownloadType) = when (type) {
    DownloadType.VIDEO -> Icons.Filled.Movie
    DownloadType.AUDIO -> Icons.Filled.MusicNote
    DownloadType.IMAGE -> Icons.Filled.Image
    DownloadType.GALLERY -> Icons.Filled.PhotoLibrary
}

private fun formatDuration(seconds: Long): String {
    val m = seconds / 60
    val s = seconds % 60
    return "%d:%02d".format(Locale.US, m, s)
}
