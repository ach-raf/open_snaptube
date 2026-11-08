package com.open.snaptube.ui.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.open.snaptube.ui.components.AppSnackbarHost
import com.open.snaptube.ui.components.ChipRow
import com.open.snaptube.ui.components.DepthCard
import com.open.snaptube.ui.components.IconBadge
import com.open.snaptube.ui.components.ScreenHeader
import com.open.snaptube.ui.components.StatusChip
import com.open.snaptube.ui.components.Thumbnail
import com.open.snaptube.ui.components.AccentProgress
import com.open.snaptube.ui.components.Shimmer
import com.open.snaptube.ui.theme.DepthTheme
import com.open.snaptube.ui.theme.Radius
import com.open.snaptube.ui.theme.Spacing
import com.open.snaptube.ui.theme.tabular
import com.open.snaptube.ui.theme.trough
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Downloads: filter chips, thumbnail rows with live progress, swipe-to-remove with Undo,
 * per-row overflow (open/share/show/remove/delete file).
 */
@Composable
fun DownloadsScreen(viewModel: DownloadsViewModel = viewModel(factory = DownloadsViewModel.Factory)) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(DownloadsFilter.ALL) }
    // rows hidden pending either Undo expiry (-> real delete) or Undo (-> shown again)
    var pendingRemove by remember { mutableStateOf<Long?>(null) }
    var itemToDeleteWithFile by remember { mutableStateOf<DownloadItemEntity?>(null) }
    var confirmClearFinished by remember { mutableStateOf(false) }
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    val counts = remember(downloads) {
        mapOf(
            DownloadsFilter.ALL to downloads.size,
            DownloadsFilter.ACTIVE to downloads.count { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.ACTIVE },
            DownloadsFilter.DONE to downloads.count { it.status == DownloadStatus.DONE },
            DownloadsFilter.FAILED to downloads.count { it.status == DownloadStatus.ERROR || it.status == DownloadStatus.CANCELLED },
        )
    }
    val visible = remember(downloads, filter, pendingRemove) {
        downloads
            .filter { it.id != pendingRemove }
            .filter { item ->
                when (filter) {
                    DownloadsFilter.ALL -> true
                    DownloadsFilter.ACTIVE -> item.status == DownloadStatus.QUEUED || item.status == DownloadStatus.ACTIVE
                    DownloadsFilter.DONE -> item.status == DownloadStatus.DONE
                    DownloadsFilter.FAILED -> item.status == DownloadStatus.ERROR || item.status == DownloadStatus.CANCELLED
                }
            }
            .sortedWith(
                compareBy<DownloadItemEntity> { it.status != DownloadStatus.ACTIVE && it.status != DownloadStatus.QUEUED }
                    .thenByDescending { it.createdAt },
            )
    }

    fun removeFromList(item: DownloadItemEntity) {
        pendingRemove = item.id
        scope.launch {
            val result = snackbar.showSnackbar(
                message = context.getString(R.string.removed),
                actionLabel = context.getString(R.string.undo),
                duration = androidx.compose.material3.SnackbarDuration.Short,
            )
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                pendingRemove = null   // Undo: show the row again
            } else {
                viewModel.delete(item.id)
                pendingRemove = null
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(R.string.tab_downloads),
            trailing = {
                if (counts[DownloadsFilter.DONE]!! + counts[DownloadsFilter.FAILED]!! > 0) {
                    TextButton(onClick = { confirmClearFinished = true }) {
                        Text(stringResource(R.string.clear_finished))
                    }
                }
            },
        )

        Box(Modifier.padding(horizontal = Spacing.lg)) {
            ChipRow(
                options = DownloadsFilter.entries.toList(),
                selected = filter,
                onSelect = { filter = it },
                label = { f ->
                    when (f) {
                        DownloadsFilter.ALL -> stringResource(R.string.filter_all) + " (${counts[f]})"
                        DownloadsFilter.ACTIVE -> stringResource(R.string.filter_active) + " (${counts[f]})"
                        DownloadsFilter.DONE -> stringResource(R.string.filter_done) + " (${counts[f]})"
                        DownloadsFilter.FAILED -> stringResource(R.string.filter_failed) + " (${counts[f]})"
                    }
                },
            )
        }

        if (visible.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (downloads.isEmpty()) {
                    DownloadsEmptyArt()
                } else {
                    com.open.snaptube.ui.components.EmptyState(
                        icon = Icons.Filled.Download,
                        title = stringResource(R.string.downloads_empty_title),
                        body = stringResource(R.string.downloads_empty_body_new),
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                items(visible, key = { it.id }) { item ->
                    SwipeToRemove(
                        enabled = item.status == DownloadStatus.DONE ||
                            item.status == DownloadStatus.ERROR ||
                            item.status == DownloadStatus.CANCELLED,
                        onRemove = { removeFromList(item) },
                    ) {
                        DownloadRow(
                            item = item,
                            onCancel = { viewModel.cancel(item.id) },
                            onRetry = { viewModel.retry(item.id) },
                            onUpdateAndRetry = { viewModel.updateAndRetry(item.id) },
                            onDelete = { viewModel.delete(item.id) },
                            onDeleteWithFile = { itemToDeleteWithFile = item },
                            onOpen = { viewModel.openFile(item) },
                            onShare = { viewModel.shareFile(item) },
                            onShowInFiles = viewModel::showInFiles,
                        )
                    }
                }
            }
        }

        AppSnackbarHost(hostState = snackbar, modifier = Modifier.padding(Spacing.lg))
    }

    if (confirmClearFinished) {
        AlertDialog(
            onDismissRequest = { confirmClearFinished = false },
            title = { Text(stringResource(R.string.clear_finished)) },
            text = { Text(stringResource(R.string.clear_finished_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearFinished()
                    confirmClearFinished = false
                }) { Text(stringResource(R.string.confirm), color = DepthTheme.colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearFinished = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    itemToDeleteWithFile?.let { doomed ->
        AlertDialog(
            onDismissRequest = { itemToDeleteWithFile = null },
            title = { Text(stringResource(R.string.delete_file_confirm_title)) },
            text = { Text(stringResource(R.string.delete_file_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteWithFile(doomed)
                    itemToDeleteWithFile = null
                }) { Text(stringResource(R.string.confirm), color = DepthTheme.colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { itemToDeleteWithFile = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** Swipe end→start on finished rows removes them from the list (Undo snackbar follows). */
@Composable
private fun SwipeToRemove(
    enabled: Boolean,
    onRemove: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        content()
        return
    }
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onRemove()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(Radius.panel))
                    .background(DepthTheme.colors.danger.copy(alpha = 0.15f)),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.action_remove),
                    tint = DepthTheme.colors.danger,
                    modifier = Modifier.padding(end = Spacing.xl).size(22.dp),
                )
            }
        },
    ) {
        content()
    }
}

@Composable
private fun DownloadRow(
    item: DownloadItemEntity,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onUpdateAndRetry: () -> Unit,
    onDelete: () -> Unit,
    onDeleteWithFile: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onShowInFiles: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val finished = item.status == DownloadStatus.DONE
    DepthCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = finished, onClick = onOpen)
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Thumbnail(
                    url = item.thumbnailUrl,
                    type = item.type,
                    cornerText = item.durationSec?.takeIf { it > 0 }?.let { formatDuration(it) },
                    modifier = Modifier.size(width = 96.dp, height = 54.dp),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = DepthTheme.colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(
                        item.uploader,
                        dateFormat.format(Date(item.createdAt)),
                    ).joinToString(" · ")
                    if (meta.isNotEmpty()) {
                        Text(
                            meta,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = DepthTheme.colors.textFaint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    StatusChip(
                        text = statusLabel(item.status),
                        color = statusColor(item.status),
                    )
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.more_options),
                            tint = DepthTheme.colors.textMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (finished) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_open)) },
                                onClick = { menuOpen = false; onOpen() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_share)) },
                                onClick = { menuOpen = false; onShare() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_show_in_files)) },
                                onClick = { menuOpen = false; onShowInFiles() },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_remove)) },
                            onClick = { menuOpen = false; onDelete() },
                        )
                        if (finished) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_delete_file_too), color = DepthTheme.colors.danger) },
                                onClick = { menuOpen = false; onDeleteWithFile() },
                            )
                        }
                    }
                }
            }

            when (item.status) {
                DownloadStatus.QUEUED -> {
                    Text(
                        stringResource(R.string.status_waiting),
                        style = MaterialTheme.typography.labelMedium,
                        color = DepthTheme.colors.textFaint,
                    )
                    Shimmer(Modifier.fillMaxWidth().height(6.dp), radius = Radius.pill)
                }
                DownloadStatus.ACTIVE -> {
                    AccentProgress(
                        progress = item.progress.takeIf { it in 0..100 }?.div(100f),
                    )
                    val caption = buildString {
                        if (item.progress in 0..100) append("${item.progress}%")
                        item.speedEta?.let { if (isNotEmpty()) append(" · "); append(it) }
                    }
                    if (caption.isNotEmpty()) {
                        Text(
                            caption,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = DepthTheme.colors.textFaint,
                        )
                    }
                }
                DownloadStatus.DONE -> {
                    Text(
                        stringResource(R.string.row_tap_to_open),
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = DepthTheme.colors.textMuted,
                    )
                }
                DownloadStatus.ERROR -> ErrorBody(item.error, onRetry, onUpdateAndRetry)
                DownloadStatus.CANCELLED -> Unit
            }

            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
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

/** Friendly one-liner from the stored `KIND|technical` error + collapsible Details + retry actions. */
@Composable
private fun ErrorBody(stored: String?, onRetry: () -> Unit, onUpdateAndRetry: () -> Unit) {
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
        if (kind == FriendlyError.Kind.OUTDATED_ENGINE) {
            TextButton(onClick = onUpdateAndRetry, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                Text(stringResource(R.string.update_and_retry), color = DepthTheme.colors.accent)
            }
        }
        TextButton(
            onClick = { showDetails = !showDetails },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        ) {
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

/** Hand-drawn empty state: a stack of finished downloads + the download arrow. No external assets. */
@Composable
private fun DownloadsEmptyArt() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(Modifier.size(120.dp, 88.dp)) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .size(72.dp, 46.dp)
                    .background(DepthTheme.colors.inset, RoundedCornerShape(Radius.row)),
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(64.dp, 42.dp)
                    .background(DepthTheme.colors.elevated, RoundedCornerShape(Radius.row)),
            )
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .size(84.dp, 52.dp)
                    .background(DepthTheme.colors.accentSoft, RoundedCornerShape(Radius.row)),
            ) {
                Icon(
                    Icons.Filled.Download,
                    contentDescription = null,
                    tint = DepthTheme.colors.accent,
                    modifier = Modifier.align(Alignment.Center).size(24.dp),
                )
            }
        }
        Text(
            stringResource(R.string.downloads_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = DepthTheme.colors.text,
        )
        Text(
            stringResource(R.string.downloads_empty_body_new),
            style = MaterialTheme.typography.bodySmall,
            color = DepthTheme.colors.textMuted,
        )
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
private fun statusColor(status: DownloadStatus): Color = when (status) {
    DownloadStatus.QUEUED -> DepthTheme.colors.textFaint
    DownloadStatus.ACTIVE -> DepthTheme.colors.accent
    DownloadStatus.DONE -> DepthTheme.colors.success
    DownloadStatus.ERROR -> DepthTheme.colors.danger
    DownloadStatus.CANCELLED -> DepthTheme.colors.textFaint
}

private val dateFormat = SimpleDateFormat("d MMM", Locale.getDefault())

private fun formatDuration(seconds: Long): String {
    val m = seconds / 60
    val s = seconds % 60
    return "%d:%02d".format(Locale.US, m, s)
}
