package com.open.snaptube.ui.downloads

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.open.snaptube.R
import com.open.snaptube.data.local.DownloadItemEntity
import com.open.snaptube.download.FriendlyError
import com.open.snaptube.domain.model.DownloadStatus
import com.open.snaptube.domain.model.DownloadType
import com.open.snaptube.ui.components.DepthCard
import com.open.snaptube.ui.components.EmptyState
import com.open.snaptube.ui.components.IconBadge
import com.open.snaptube.ui.components.ScreenHeader
import com.open.snaptube.ui.components.StatusChip
import com.open.snaptube.ui.theme.DepthTheme
import com.open.snaptube.ui.theme.Radius
import com.open.snaptube.ui.theme.Spacing
import com.open.snaptube.ui.theme.tabular
import com.open.snaptube.ui.theme.trough
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DownloadsScreen(viewModel: DownloadsViewModel = viewModel(factory = DownloadsViewModel.Factory)) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(R.string.tab_downloads),
            trailing = {
                if (downloads.any { it.status in FinishedStatuses }) {
                    TextButton(onClick = viewModel::clearFinished) {
                        Text(stringResource(R.string.clear_finished))
                    }
                }
            },
        )

        if (downloads.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Filled.Download,
                    title = stringResource(R.string.downloads_empty_title),
                    body = stringResource(R.string.downloads_empty_body),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                items(downloads, key = { it.id }) { item ->
                    DownloadRow(
                        item = item,
                        onCancel = { viewModel.cancel(item.id) },
                        onRetry = { viewModel.retry(item.id) },
                        onDelete = { viewModel.delete(item.id) },
                        onOpen = { viewModel.openFile(item) },
                    )
                }
            }
        }
    }
}

private val FinishedStatuses = listOf(DownloadStatus.DONE, DownloadStatus.ERROR, DownloadStatus.CANCELLED)

private val dateFormat = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault())

@Composable
private fun DownloadRow(
    item: DownloadItemEntity,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    onOpen: () -> Unit,
) {
    DepthCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = item.status == DownloadStatus.DONE, onClick = onOpen)
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBadge(typeIcon(item.type))
                Column(Modifier.weight(1f)) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = DepthTheme.colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${item.type.name.lowercase()} · ${dateFormat.format(Date(item.createdAt))}",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = DepthTheme.colors.textFaint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                StatusChip(
                    text = statusLabel(item.status),
                    color = statusColor(item.status),
                )
            }

            when (item.status) {
                DownloadStatus.QUEUED, DownloadStatus.ACTIVE -> {
                    if (item.progress in 0..100 || item.speedEta != null) {
                        item.progress.takeIf { it in 0..100 }?.let { pct ->
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(Radius.pill))
                                    .background(DepthTheme.colors.inset),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(fraction = pct / 100f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(Radius.pill))
                                        .background(DepthTheme.colors.accent, RoundedCornerShape(Radius.pill)),
                                )
                            }
                        }
                        val caption = buildString {
                            if (item.progress in 0..100) append("${item.progress}%")
                            if (item.speedEta != null) {
                                if (isNotEmpty()) append(" · ")
                                append(item.speedEta)
                            }
                        }
                        if (caption.isNotEmpty()) {
                            Text(
                                caption,
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = DepthTheme.colors.textFaint,
                            )
                        }
                    } else {
                        IndeterminateTrack()
                    }
                }
                DownloadStatus.DONE -> {
                    item.outputPath?.let { path ->
                        Text(
                            if (path.startsWith("content://")) stringResource(R.string.row_tap_to_open)
                            else fileLabel(path),
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = DepthTheme.colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                DownloadStatus.ERROR -> ErrorBody(item.error)
                DownloadStatus.CANCELLED -> Unit
            }

            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Box(Modifier.weight(1f))
                when (item.status) {
                    DownloadStatus.QUEUED, DownloadStatus.ACTIVE ->
                        RowAction(Icons.Filled.Close, stringResource(R.string.cancel), onCancel)
                    DownloadStatus.DONE ->
                        RowAction(Icons.Filled.Refresh, stringResource(R.string.retry), onRetry)
                    DownloadStatus.ERROR, DownloadStatus.CANCELLED ->
                        RowAction(Icons.Filled.Refresh, stringResource(R.string.retry), onRetry)
                }
                RowAction(Icons.Filled.Delete, stringResource(R.string.delete), onDelete)
            }
        }
    }
}

/** Contained circular icon action — same shape/size for every row action, right-aligned. */
@Composable
private fun RowAction(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .trough(CircleShape, DepthTheme.colors.inset),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = description,
                tint = DepthTheme.colors.textMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Progress inside a sunken track — fill animates so the wait reads as movement, not a freeze. */
@Composable
private fun IndeterminateTrack() {
    val transition = rememberInfiniteTransition(label = "download-progress")
    val shift by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shift",
    )
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(Radius.pill))
            .background(DepthTheme.colors.inset),
    ) {
        val trackWidth = maxWidth
        val barWidth = trackWidth * 0.35f
        val travel = trackWidth + barWidth
        val progress = (shift + 1f) / 2f
        Box(
            modifier = Modifier
                .width(barWidth)
                .height(6.dp)
                .graphicsLayer {
                    translationX = -barWidth.toPx() + travel.toPx() * progress
                }
                .background(DepthTheme.colors.accent, RoundedCornerShape(Radius.pill)),
        )
    }
}

/** Friendly one-liner from the stored `KIND|technical` error, with a collapsible technical Details. */
@Composable
private fun ErrorBody(stored: String?) {
    val (kind, technical) = remember(stored) { FriendlyError.parseStored(stored) }
    var showDetails by remember(stored) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            when (kind) {
                FriendlyError.Kind.LOGIN_REQUIRED -> stringResource(R.string.err_login_required)
                FriendlyError.Kind.UNAVAILABLE -> stringResource(R.string.err_unavailable)
                FriendlyError.Kind.UNSUPPORTED -> stringResource(R.string.err_unsupported)
                FriendlyError.Kind.NETWORK -> stringResource(R.string.err_network)
                FriendlyError.Kind.OUTDATED_ENGINE -> stringResource(R.string.err_outdated)
                FriendlyError.Kind.UNKNOWN, null -> stringResource(R.string.err_unknown)
            },
            style = MaterialTheme.typography.bodySmall,
            color = DepthTheme.colors.danger,
        )
        TextButton(onClick = { showDetails = !showDetails }) {
            Text(
                stringResource(R.string.err_details),
                style = MaterialTheme.typography.labelMedium,
                color = DepthTheme.colors.textMuted,
            )
        }
        if (showDetails) {
            Text(
                technical,
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = DepthTheme.colors.textMuted,
            )
        }
    }
}

@Composable
private fun statusLabel(status: DownloadStatus): String = when (status) {
    DownloadStatus.QUEUED -> stringResource(R.string.status_queued)
    DownloadStatus.ACTIVE -> stringResource(R.string.status_active)
    DownloadStatus.DONE -> stringResource(R.string.status_done)
    DownloadStatus.ERROR -> stringResource(R.string.status_error)
    DownloadStatus.CANCELLED -> stringResource(R.string.status_cancelled)
}

@Composable
private fun statusColor(status: DownloadStatus) = when (status) {
    DownloadStatus.QUEUED -> DepthTheme.colors.textFaint
    DownloadStatus.ACTIVE -> DepthTheme.colors.accent
    DownloadStatus.DONE -> DepthTheme.colors.success
    DownloadStatus.ERROR -> DepthTheme.colors.danger
    DownloadStatus.CANCELLED -> DepthTheme.colors.textFaint
}

private fun typeIcon(type: DownloadType): ImageVector = when (type) {
    DownloadType.VIDEO -> Icons.Filled.Movie
    DownloadType.AUDIO -> Icons.Filled.MusicNote
    DownloadType.IMAGE -> Icons.Filled.Image
    DownloadType.GALLERY -> Icons.Filled.PhotoLibrary
}

private fun fileLabel(path: String): String =
    path.substringAfterLast('/').substringAfterLast('\\')
