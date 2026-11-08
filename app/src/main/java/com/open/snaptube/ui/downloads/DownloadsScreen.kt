package com.open.snaptube.ui.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.open.snaptube.R
import com.open.snaptube.data.local.DownloadItemEntity
import com.open.snaptube.domain.model.DownloadStatus
import com.open.snaptube.domain.model.DownloadType
import com.open.snaptube.download.FriendlyError
import com.open.snaptube.ui.components.AppBottomBar
import com.open.snaptube.ui.components.ArtworkThumb
import com.open.snaptube.ui.components.IosAlertDialog
import com.open.snaptube.ui.components.TAB_DOWNLOADS
import com.open.snaptube.ui.components.IosBar
import com.open.snaptube.ui.components.IosGroup
import com.open.snaptube.ui.components.IosPill
import com.open.snaptube.ui.components.IosSegmented
import com.open.snaptube.ui.components.IosSep
import com.open.snaptube.ui.components.IosSnackbarHost
import com.open.snaptube.ui.components.LargeTitle
import com.open.snaptube.ui.components.OIcon
import com.open.snaptube.ui.components.ProgressRing
import com.open.snaptube.ui.components.SectionHead
import com.open.snaptube.ui.components.hostOf
import com.open.snaptube.ui.theme.IosType
import com.open.snaptube.ui.theme.Tokens
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Downloads (v5 mockup, Files/Podcasts library pattern): large title with Clear, search field,
 * All/Videos/Audio/Images segmented filter, Active/Queue block + day sections for finished rows.
 * Swipe-to-remove with Undo survives from the working-app plan (confirm-gated Clear alert kept).
 */

/** Segmented filter: All / Videos / Audio / Images (Images = IMAGE + GALLERY). */
private enum class DlFilter { ALL, VIDEOS, AUDIO, IMAGES }

@Composable
fun DownloadsScreen(
    onOpenHome: () -> Unit = {},
    onOpenLogin: (String?) -> Unit = {},
    viewModel: DownloadsViewModel = viewModel(factory = DownloadsViewModel.Factory),
) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(DlFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var pendingRemove by remember { mutableStateOf<Long?>(null) }
    var confirmClearFinished by remember { mutableStateOf(false) }
    var failAlert by remember { mutableStateOf<DownloadItemEntity?>(null) }
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    val filtered = remember(downloads, filter, query, pendingRemove) {
        val q = query.trim().lowercase()
        downloads
            .filter { it.id != pendingRemove }
            .filter { item ->
                val kindOk = when (filter) {
                    DlFilter.ALL -> true
                    DlFilter.VIDEOS -> item.type == DownloadType.VIDEO
                    DlFilter.AUDIO -> item.type == DownloadType.AUDIO
                    DlFilter.IMAGES -> item.type == DownloadType.IMAGE || item.type == DownloadType.GALLERY
                }
                kindOk && (q.isEmpty() || item.title.lowercase().contains(q))
            }
            .sortedByDescending { it.createdAt }
    }
    val active = filtered.filter { it.status != DownloadStatus.DONE }
    val done = filtered.filter { it.status == DownloadStatus.DONE }
    val doneAll = downloads.count { it.status == DownloadStatus.DONE }
    val live = downloads.any { it.status == DownloadStatus.ACTIVE }

    fun removeFromList(item: DownloadItemEntity) {
        pendingRemove = item.id
        scope.launch {
            val result = snackbar.showSnackbar(
                message = context.getString(R.string.removed),
                actionLabel = context.getString(R.string.undo),
                duration = androidx.compose.material3.SnackbarDuration.Short,
            )
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                pendingRemove = null // Undo: show the row again
            } else {
                viewModel.delete(item.id)
                pendingRemove = null
            }
        }
    }

    val badge = downloads.count {
        it.status == DownloadStatus.ACTIVE || it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.ERROR
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                LargeTitle(stringResource(R.string.tab_downloads)) {
                    if (doneAll > 0) {
                        Text(
                            stringResource(R.string.clear_short),
                            style = IosType.body17,
                            color = Tokens.t.accentText,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { confirmClearFinished = true }
                                .padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                        )
                    }
                }

                // search field
                Row(
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 10.dp)
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Tokens.t.fill)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    OIcon(R.drawable.ic_os_search, 17.dp, tint = Tokens.t.text3)
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(stringResource(R.string.search), style = IosType.body17, color = Tokens.t.text3, maxLines = 1)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = IosType.body17.copy(color = Tokens.t.text),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(Tokens.t.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Box(
                            Modifier
                                .size(26.dp)
                                .clickable { query = "" },
                            contentAlignment = Alignment.Center,
                        ) {
                            OIcon(R.drawable.ic_os_xmark, 14.dp, tint = Tokens.t.text3)
                        }
                    }
                }

                val filterLabels = listOf(
                    stringResource(R.string.filter_all),
                    stringResource(R.string.filter_videos),
                    stringResource(R.string.filter_audio),
                    stringResource(R.string.filter_images),
                )
                IosSegmented(
                    options = filterLabels,
                    selected = filterLabels[filter.ordinal],
                    onSelect = { label -> filter = DlFilter.entries[filterLabels.indexOf(label)] },
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 10.dp)
                        .fillMaxWidth(),
                )

                if (filtered.isEmpty()) {
                    DownloadsEmpty(query.isNotBlank())
                } else {
                    if (active.isNotEmpty()) {
                        SectionHead(
                            if (live) stringResource(R.string.downloads_section_active) else stringResource(R.string.downloads_section_queue),
                            count = active.size,
                        )
                        IosGroup {
                            active.forEachIndexed { i, item ->
                                if (i > 0) IosSep(inset = 106.dp)
                                SwipeToRemove(
                                    enabled = item.status != DownloadStatus.ACTIVE && item.status != DownloadStatus.QUEUED,
                                    onRemove = { removeFromList(item) },
                                ) {
                                    DownloadRow(
                                        item = item,
                                        onCancel = { viewModel.cancel(item.id) },
                                        onRetry = { viewModel.retry(item.id) },
                                        onSignIn = { onOpenLogin(siteKeyOf(item.url)) },
                                        onDetails = { failAlert = item },
                                    )
                                }
                            }
                        }
                    }
                    dayGroups(done).forEach { (label, items) ->
                        if (items.isEmpty()) return@forEach
                        SectionHead(dayLabel(label), count = items.size)
                        IosGroup {
                            items.forEachIndexed { i, item ->
                                if (i > 0) IosSep(inset = 106.dp)
                                SwipeToRemove(
                                    enabled = true,
                                    onRemove = { removeFromList(item) },
                                ) {
                                    DownloadRow(
                                        item = item,
                                        onCancel = {},
                                        onRetry = {},
                                        onSignIn = {},
                                        onDetails = {},
                                        onOpen = { viewModel.openFile(item) },
                                        onShare = { viewModel.shareFile(item) },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                }
            }

            // the tab bar never hides (Home mirrors this — one shared component)
            AppBottomBar(
                selected = TAB_DOWNLOADS,
                downloadsBadge = badge,
                onHome = onOpenHome,
                onDownloads = {},
            )
        }

        IosSnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 120.dp),
        )
    }

    if (confirmClearFinished) {
        IosAlertDialog(
            title = stringResource(R.string.clear_finished_confirm_title),
            message = stringResource(R.string.clear_finished_confirm_body),
            confirmLabel = stringResource(R.string.clear_short),
            destructive = true,
            onConfirm = {
                viewModel.clearFinished()
                confirmClearFinished = false
            },
            onDismiss = { confirmClearFinished = false },
        )
    }

    failAlert?.let { row ->
        val (kind, technical) = remember(row.error) { FriendlyError.parseStored(row.error) }
        IosAlertDialog(
            title = stringResource(R.string.failed_title),
            message = kindMessage(kind),
            confirmLabel = stringResource(R.string.retry),
            onConfirm = {
                viewModel.retry(row.id)
                failAlert = null
            },
            onDismiss = { failAlert = null },
        )
    }
}

/** Localised friendly one-liner per error kind (alert body). */
@Composable
private fun kindMessage(kind: FriendlyError.Kind?): String = when (kind) {
    FriendlyError.Kind.LOGIN_REQUIRED -> stringResource(R.string.err_login_required)
    FriendlyError.Kind.UNAVAILABLE -> stringResource(R.string.err_unavailable)
    FriendlyError.Kind.UNSUPPORTED -> stringResource(R.string.err_unsupported)
    FriendlyError.Kind.NETWORK -> stringResource(R.string.err_network)
    FriendlyError.Kind.OUTDATED_ENGINE -> stringResource(R.string.err_outdated)
    FriendlyError.Kind.UNKNOWN, null -> stringResource(R.string.err_unknown)
}

/** Today / Yesterday / dated sections for finished rows. */
private fun dayGroups(items: List<DownloadItemEntity>): List<Pair<String, List<DownloadItemEntity>>> {
    val today = Calendar.getInstance().apply { timeInMillis = System.currentTimeMillis() }
    val yesterday = Calendar.getInstance().apply { timeInMillis = System.currentTimeMillis(); add(Calendar.DAY_OF_YEAR, -1) }
    val fmt = SimpleDateFormat("d MMM", Locale.getDefault())
    val grouped = LinkedHashMap<String, MutableList<DownloadItemEntity>>()
    items.forEach { item ->
        val ts = item.finishedAt ?: item.createdAt
        val cal = Calendar.getInstance().apply { timeInMillis = ts }
        val label = when {
            sameDay(cal, today) -> "today"
            sameDay(cal, yesterday) -> "yesterday"
            else -> fmt.format(Date(ts))
        }
        grouped.getOrPut(label) { mutableListOf() }.add(item)
    }
    return grouped.map { (key, list) -> key to list }
}

private fun sameDay(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

@Composable
private fun dayLabel(key: String): String = when (key) {
    "today" -> stringResource(R.string.day_today)
    "yesterday" -> stringResource(R.string.day_yesterday)
    else -> key
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToRemove(enabled: Boolean, onRemove: () -> Unit, content: @Composable () -> Unit) {
    if (!enabled) {
        content()
        return
    }
    val t = Tokens.t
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
            // danger wash only while a swipe is in progress; settled rows stay card-white
            if (state.targetValue != SwipeToDismissBoxValue.Settled) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(t.red.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    OIcon(
                        R.drawable.ic_os_xmark,
                        18.dp,
                        tint = t.red,
                        modifier = Modifier.padding(end = 24.dp),
                    )
                }
            }
        },
    ) {
        content()
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun DownloadRow(
    item: DownloadItemEntity,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onSignIn: () -> Unit,
    onDetails: () -> Unit,
    onOpen: () -> Unit = {},
    onShare: () -> Unit = {},
) {
    val t = Tokens.t
    val (kind, _) = FriendlyError.parseStored(item.error)
    val failed = item.status == DownloadStatus.ERROR
    val login = failed && kind == FriendlyError.Kind.LOGIN_REQUIRED
    val done = item.status == DownloadStatus.DONE
    val body = @Composable {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ArtworkThumb(item.thumbnailUrl, item.type, 80.dp, 46.dp, 8.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    item.title,
                    style = IosType.semibold15,
                    color = if (failed) t.text2 else t.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                when (item.status) {
                    DownloadStatus.DONE -> {
                        Text(
                            hostOf(item.url) + " · " + finishedDate(item),
                            style = IosType.body13,
                            color = t.text2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        Text(
                            stringResource(R.string.row_tap_to_open),
                            style = IosType.body13,
                            color = t.accentText,
                            modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                    DownloadStatus.ACTIVE -> {
                        IosBar(item.progress, modifier = Modifier.padding(top = 6.dp))
                        val caption = buildString {
                            if (item.progress in 0..100) append(item.progress).append("%")
                            item.speedEta?.let { if (isNotEmpty()) append(" · "); append(it) }
                        }
                        if (caption.isNotEmpty()) {
                            Text(
                                caption,
                                style = IosType.footnote12,
                                color = t.text2,
                                modifier = Modifier.padding(top = 5.dp),
                            )
                        }
                    }
                    DownloadStatus.QUEUED -> Text(
                        stringResource(R.string.queue_waiting),
                        style = IosType.body13,
                        color = t.text2,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    DownloadStatus.CANCELLED -> Text(
                        stringResource(R.string.status_cancelled),
                        style = IosType.body13,
                        color = t.text2,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    DownloadStatus.ERROR -> {
                        Text(
                            if (login) stringResource(R.string.needs_signin) else kindMessage(kind),
                            style = IosType.body13.copy(lineHeight = 18.sp),
                            color = if (login) t.accentText else t.danger,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        Row(
                            Modifier.padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (login) {
                                IosPill(stringResource(R.string.accounts_log_in), solid = true, onClick = onSignIn)
                            } else {
                                IosPill(stringResource(R.string.retry), solid = true, onClick = onRetry)
                                IosPill(stringResource(R.string.err_details), onClick = onDetails)
                            }
                        }
                    }
                }
            }
            if (item.status == DownloadStatus.ACTIVE) {
                ProgressRing(
                    pct = item.progress,
                    onClick = onCancel,
                    size = 28.dp,
                    cancelLabel = stringResource(R.string.cancel),
                )
            }
            if (done) {
                OIcon(R.drawable.ic_os_chevron, 15.dp, tint = t.fillHi)
            }
        }
    }
    if (done) {
        // tap opens the file; long-press shares it (kept from the working-app plan)
        Box(
            Modifier.combinedClickable(onClick = onOpen, onLongClick = onShare),
        ) {
            body()
        }
    } else {
        body()
    }
}

@Composable
private fun finishedDate(item: DownloadItemEntity): String {
    val fmt = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }
    return fmt.format(Date(item.finishedAt ?: item.createdAt))
}

/** "siteKey" for a download url (works with "youtube" / "instagram" / host). */
private fun siteKeyOf(url: String): String = com.open.snaptube.ui.components.siteKey(url)

@Composable
private fun DownloadsEmpty(searching: Boolean) {
    val t = Tokens.t
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 40.dp, end = 40.dp, top = 70.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(t.fill),
            contentAlignment = Alignment.Center,
        ) {
            OIcon(
                if (searching) R.drawable.ic_os_search else R.drawable.ic_os_download,
                32.dp,
                tint = t.text3,
            )
        }
        Text(
            if (searching) stringResource(R.string.no_results) else stringResource(R.string.downloads_empty_title),
            style = IosType.sectionHead.copy(fontSize = 22.sp, letterSpacing = (-0.66).sp),
            color = t.text,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp),
        )
        Text(
            if (searching) stringResource(R.string.no_results_body) else stringResource(R.string.downloads_empty_body_new),
            style = IosType.medium15.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal, lineHeight = 21.sp),
            color = t.text2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
