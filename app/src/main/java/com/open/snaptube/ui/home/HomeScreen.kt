package com.open.snaptube.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.open.snaptube.R
import com.open.snaptube.data.local.DownloadItemEntity
import com.open.snaptube.domain.model.DownloadStatus
import com.open.snaptube.domain.model.DownloadType
import com.open.snaptube.download.CommandBuilder
import com.open.snaptube.download.FriendlyError
import com.open.snaptube.download.LinkMeta
import com.open.snaptube.ui.components.AppBottomBar
import com.open.snaptube.ui.components.ArtworkThumb
import com.open.snaptube.ui.components.ConfirmDialog
import com.open.snaptube.ui.components.TAB_HOME
import com.open.snaptube.ui.components.PanelFoot
import com.open.snaptube.ui.components.Panel
import com.open.snaptube.ui.components.Pill
import com.open.snaptube.ui.components.Segmented
import com.open.snaptube.ui.components.PanelSep
import com.open.snaptube.ui.components.Chip
import com.open.snaptube.ui.components.Toast
import com.open.snaptube.ui.components.LargeTitle
import com.open.snaptube.ui.components.OIcon
import com.open.snaptube.ui.components.ProgressRing
import com.open.snaptube.ui.components.SectionHead
import com.open.snaptube.ui.components.SiteGlyph
import com.open.snaptube.ui.components.hostOf
import com.open.snaptube.ui.components.AppSnackbarHost
import com.open.snaptube.ui.components.rememberReducedMotion
import com.open.snaptube.ui.components.rememberToastState
import com.open.snaptube.ui.components.siteKey
import com.open.snaptube.ui.theme.AppType
import com.open.snaptube.ui.theme.Tokens

/**
 * Home (v5 mockup): LargeTitle + gear, the live download as an App Store-style hero card,
 * the Up Next queue as an inset grouped list, the Works With site list when idle — and the
 * real paste field docked above the tab bar. Every control lives in the dock.
 */

private data class WorksWithSite(val key: String, val nameRes: Int, val noteRes: Int)

private val WORKS_WITH = listOf(
    WorksWithSite("youtube", R.string.accounts_youtube, R.string.site_note_youtube),
    WorksWithSite("instagram", R.string.accounts_instagram, R.string.site_note_instagram),
    WorksWithSite("x", R.string.accounts_x, R.string.site_note_x),
    WorksWithSite("tiktok", R.string.accounts_tiktok, R.string.site_note_tiktok),
    WorksWithSite("reddit", R.string.accounts_reddit, R.string.site_note_reddit),
    WorksWithSite("vimeo", R.string.accounts_vimeo, R.string.site_note_vimeo),
)

@Composable
fun HomeScreen(
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
    onOpenHome: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenLogin: (String?) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val signed by viewModel.signedSites.collectAsStateWithLifecycle()
    val toast = rememberToastState()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var failAlert by remember { mutableStateOf<DownloadItemEntity?>(null) }
    // Row awaiting removal (Undo window) — the delete is deferred until the snackbar settles,
    // mirroring the Downloads screen's swipe-remove so the mutation path stays identical.
    var pendingRemove by remember { mutableStateOf<DownloadItemEntity?>(null) }
    val snackbarHost = remember { SnackbarHostState() }

    // queued -> toast (mockup: "Queued — see it in Downloads"); the VM clears the field itself
    LaunchedEffect(state.queuedTitle) {
        if (state.queuedTitle != null) toast.show(context.getString(R.string.queued_toast))
    }

    /** Stash a failed row out of the strip with an Undo window; on timeout really delete it. */
    fun requestRemove(item: DownloadItemEntity) {
        if (pendingRemove != null) return // one Undo window at a time (same rule as Downloads)
        pendingRemove = item
        scope.launch {
            val result = snackbarHost.showSnackbar(
                message = context.getString(R.string.removed),
                actionLabel = context.getString(R.string.undo),
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                pendingRemove = null // restored, nothing deleted
            } else {
                pendingRemove?.let { viewModel.remove(it.id) }
                pendingRemove = null
            }
        }
    }

    val hiddenId = pendingRemove?.id
    val live = downloads.firstOrNull { it.status == DownloadStatus.ACTIVE && it.id != hiddenId }
    val rest = downloads.filter {
        (it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.ERROR) && it.id != hiddenId
    }
    val isEmpty = live == null && rest.isEmpty()
    val badge = downloads.count {
        (it.status == DownloadStatus.ACTIVE || it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.ERROR) &&
            it.id != hiddenId
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                LargeTitle(stringResource(R.string.app_name)) {
                    // 36dp circular gear button -> pushed Settings page
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Tokens.t.fill)
                            .clickable(onClick = onOpenSettings),
                        contentAlignment = Alignment.Center,
                    ) {
                        OIcon(R.drawable.ic_os_gear, 20.dp, tint = Tokens.t.accent)
                    }
                }

                if (!isEmpty) {
                    live?.let { item ->
                        SectionHead(
                            stringResource(R.string.section_now_downloading),
                            action = stringResource(R.string.see_all),
                            onAction = onOpenDownloads,
                        )
                        LiveCard(item = item, onCancel = { viewModel.cancel(item.id) })
                    }
                    if (rest.isNotEmpty()) {
                        SectionHead(stringResource(R.string.section_up_next), count = rest.size)
                        Panel {
                            rest.forEachIndexed { i, row ->
                                if (i > 0) PanelSep(inset = 92.dp)
                                QueueRow(
                                    item = row,
                                    onCancel = { viewModel.cancel(row.id) },
                                    onRemove = { requestRemove(row) },
                                    onSignIn = { onOpenLogin(siteKey(row.url)) },
                                    onDetails = { failAlert = row },
                                )
                            }
                        }
                        PanelFoot(stringResource(R.string.home_queue_footer))
                    }
                }

                if (live == null) {
                    if (isEmpty) EmptyHero()
                    SectionHead(stringResource(R.string.works_with))
                    Panel {
                        WORKS_WITH.forEachIndexed { i, site ->
                            if (i > 0) PanelSep(inset = 58.dp)
                            SiteRow(site = site, signed = site.key in signed)
                        }
                    }
                    PanelFoot(stringResource(R.string.works_with_footer))
                }

                Spacer(Modifier.height(22.dp))
            }

            FieldDock(
                state = state,
                onType = viewModel::setUrl,
                onClear = { viewModel.setUrl("") },
                onPaste = {
                    clipboard.getText()?.toString()?.trim()?.let { url ->
                        viewModel.setUrl(url)
                        toast.show(context.getString(R.string.paste_toast))
                    }
                },
                onSetType = viewModel::setType,
                onSetQuality = viewModel::setQuality,
                onSetContainer = viewModel::setContainer,
                onSetAudioFormat = viewModel::setAudioFormat,
                onSetAudioBitrate = viewModel::setAudioBitrate,
                onDownload = viewModel::queueDownload,
            )

            // the tab bar never hides: keyboard lifts dock + bar together (imePadding above)
            AppBottomBar(
                selected = TAB_HOME,
                downloadsBadge = badge,
                onHome = onOpenHome,
                onDownloads = onOpenDownloads,
            )
        }

        // toast + removal snackbar float above the dock (mockup: bottom 150)
        Toast(
            state = toast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 150.dp),
        )
        AppSnackbarHost(
            hostState = snackbarHost,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 150.dp),
        )
    }

    failAlert?.let { row ->
        val (kind, _) = remember(row.error) { FriendlyError.parseStored(row.error) }
        ConfirmDialog(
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

/* ===================== live hero card ===================== */

/** Full-bleed 250dp card with a frosted info panel + circular stop button (App Store Today). */
@Composable
private fun LiveCard(item: DownloadItemEntity, onCancel: () -> Unit) {
    val t = Tokens.t
    val pct = item.progress.coerceIn(0, 100)
    Box(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(250.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(t.fill),
    ) {
        if (!item.thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(item.thumbnailUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                OIcon(R.drawable.ic_os_photo, 44.dp, tint = t.text3)
            }
        }

        // site chip, top-left, frosted dark
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(t.scrim)
                .padding(start = 8.dp, end = 11.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SiteGlyph(siteKey(item.url), 15.dp)
            Text(hostOf(item.url), style = AppType.semibold12, color = Color.White, maxLines = 1)
        }

        // frosted info panel, bottom
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(t.scrimStrong)
                .padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    item.title,
                    style = AppType.semibold16,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    buildString {
                        append(pct).append("%")
                        item.sizeLabel?.let { append(" · ").append(it) }
                    },
                    style = AppType.medium13,
                    color = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            ProgressRing(
                pct = pct,
                onClick = onCancel,
                size = 34.dp,
                onDark = true,
                cancelLabel = stringResource(R.string.cancel),
            )
        }
    }

    // speed / time left / size readout in an inset grouped card
    val speedEtaParts = item.speedEta?.split(" · ") ?: emptyList()
    Panel(modifier = Modifier.padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            StatCell(speedEtaParts.getOrNull(0) ?: "—", stringResource(R.string.stat_speed))
            CellDivider()
            StatCell(
                speedEtaParts.getOrNull(1)?.removeSuffix(" left") ?: "—",
                stringResource(R.string.stat_time_left),
            )
            CellDivider()
            StatCell(item.sizeLabel ?: "—", stringResource(R.string.stat_size))
        }
    }
}

@Composable
private fun RowScope.StatCell(value: String, label: String) {
    val t = Tokens.t
    Column(
        Modifier
            .weight(1f)
            .padding(vertical = 11.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = AppType.medium17, color = t.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = AppType.footnote12, color = t.text2, modifier = Modifier.padding(top = 1.dp))
    }
}

@Composable
private fun RowScope.CellDivider() {
    val t = Tokens.t
    Box(
        Modifier
            .width(0.5.dp)
            .height(40.dp)
            .background(t.hairline)
            .align(Alignment.CenterVertically),
    ) {}
}

/* ===================== up next ===================== */

@Composable
private fun QueueRow(
    item: DownloadItemEntity,
    onCancel: () -> Unit,
    onRemove: () -> Unit,
    onSignIn: () -> Unit,
    onDetails: () -> Unit,
) {
    val t = Tokens.t
    val (kind, _) = FriendlyError.parseStored(item.error)
    val login = item.status == DownloadStatus.ERROR && kind == FriendlyError.Kind.LOGIN_REQUIRED
    val failed = item.status == DownloadStatus.ERROR
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ArtworkThumb(item.thumbnailUrl, item.type, 64.dp, 38.dp, 7.dp)
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                style = AppType.medium15,
                color = t.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                when {
                    login -> stringResource(R.string.needs_signin)
                    failed -> stringResource(R.string.status_error)
                    else -> stringResource(R.string.queue_waiting)
                },
                style = AppType.body13,
                color = when {
                    login -> t.accentText
                    failed -> t.danger
                    else -> t.text2
                },
                modifier = Modifier.padding(top = 1.dp),
            )
        }
        when {
            login -> Pill(stringResource(R.string.accounts_log_in), onClick = onSignIn)
            failed -> Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Pill(stringResource(R.string.err_details), onClick = onDetails)
                // failed rows can finally leave the Home strip — same remove+Undo as Downloads
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(t.fill)
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) {
                    OIcon(R.drawable.ic_os_xmark, 13.dp, tint = t.text2)
                }
            }
            else -> Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(t.fill)
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                OIcon(R.drawable.ic_os_xmark, 13.dp, tint = t.text2)
            }
        }
    }
}

/* ===================== empty + works with ===================== */

@Composable
private fun EmptyHero() {
    val t = Tokens.t
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 40.dp, end = 40.dp, top = 34.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(t.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            OIcon(R.drawable.ic_os_link, 34.dp, tint = t.accent)
        }
        Text(
            stringResource(R.string.hero_paste_title),
            style = AppType.sectionHead.copy(fontSize = 22.sp, letterSpacing = (-0.66).sp),
            color = t.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp),
        )
        Text(
            stringResource(R.string.hero_paste_body),
            style = AppType.medium15.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal, lineHeight = 21.sp),
            color = t.text2,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun SiteRow(site: WorksWithSite, signed: Boolean) {
    val t = Tokens.t
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(t.fill),
            contentAlignment = Alignment.Center,
        ) {
            SiteGlyph(site.key, 19.dp, tint = t.text)
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(site.nameRes), style = AppType.semibold16.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = t.text, maxLines = 1)
            Text(stringResource(site.noteRes), style = AppType.body13, color = t.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (signed) {
            Text(stringResource(R.string.accounts_signed_in), style = AppType.semibold13, color = t.success)
        }
    }
}

/* ===================== field dock ===================== */

private data class DockCallbacks(
    val onSetType: (DownloadType) -> Unit,
    val onSetQuality: (String) -> Unit,
    val onSetContainer: (String) -> Unit,
    val onSetAudioFormat: (String) -> Unit,
    val onSetAudioBitrate: (String) -> Unit,
)

@Composable
private fun FieldDock(
    state: HomeUiState,
    onType: (String) -> Unit,
    onClear: () -> Unit,
    onPaste: () -> Unit,
    onSetType: (DownloadType) -> Unit,
    onSetQuality: (String) -> Unit,
    onSetContainer: (String) -> Unit,
    onSetAudioFormat: (String) -> Unit,
    onSetAudioBitrate: (String) -> Unit,
    onDownload: () -> Unit,
) {
    val t = Tokens.t
    val has = state.url.isNotBlank()
    val callbacks = remember(onSetType, onSetQuality, onSetContainer, onSetAudioFormat, onSetAudioBitrate) {
        DockCallbacks(onSetType, onSetQuality, onSetContainer, onSetAudioFormat, onSetAudioBitrate)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(t.bar)
            .drawBehind {
                drawRect(t.hairline, size = androidx.compose.ui.geometry.Size(size.width, 0.5f))
            },
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            AnimatedVisibility(visible = has, enter = fadeIn(), exit = fadeOut()) {
                Column {
                    Panel(groupMargin = 0.dp) {
                        // link preview once metadata is in (mockup: thumb + title + channel)
                        when (val preview = state.preview) {
                            is PreviewState.Ready -> PreviewRow(preview.meta)
                            PreviewState.Loading -> PreviewSkeletonRow()
                            else -> Unit
                        }
                        if (state.preview is PreviewState.Ready || state.preview is PreviewState.Loading) {
                            PanelSep(inset = 0.dp)
                        }
                        FormatRow(state = state, callbacks = callbacks)
                    }
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(t.accent)
                            .clickable(onClick = onDownload),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.download), style = AppType.navTitle, color = t.onAccent)
                    }
                }
            }

            // the field itself — always visible, the paste target
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(t.fill)
                    .padding(start = 12.dp, end = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OIcon(R.drawable.ic_os_link, 18.dp, tint = t.text3)
                Box(Modifier.weight(1f)) {
                    if (!has) {
                        Text(
                            stringResource(R.string.url_placeholder),
                            style = AppType.body17,
                            color = t.text3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = state.url,
                        onValueChange = onType,
                        singleLine = true,
                        textStyle = AppType.body17.copy(color = t.text),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(t.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (has) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clickable(onClick = onClear),
                        contentAlignment = Alignment.Center,
                    ) {
                        OIcon(R.drawable.ic_os_xmark, 14.dp, tint = t.text3)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(t.accent)
                            .clickable(onClick = onPaste)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.paste), style = AppType.semibold14.copy(fontSize = 15.sp), color = t.onAccent)
                    }
                }
            }
        }
    }
}

/** "Format — Best · 1080p mp4" disclosure row; expanded shows the segmented mode + tags. */
@Composable
private fun FormatRow(state: HomeUiState, callbacks: DockCallbacks) {
    val t = Tokens.t
    var expanded by remember { mutableStateOf(false) }
    val videoLabel = stringResource(R.string.mode_video)
    val audioLabel = stringResource(R.string.mode_audio)
    val imageLabel = stringResource(R.string.mode_image)
    val galleryLabel = stringResource(R.string.mode_gallery)
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.format_label), style = AppType.medium15.copy(fontSize = 15.sp), color = t.text)
            Spacer(Modifier.weight(1f))
            Text(formatLabel(state), style = AppType.medium15.copy(fontSize = 15.sp), color = t.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            OIcon(
                R.drawable.ic_os_chevron,
                15.dp,
                tint = t.text3,
                modifier = Modifier.rotate(if (expanded) 90f else 0f),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                Segmented(
                    options = listOf(videoLabel, audioLabel, imageLabel, galleryLabel),
                    selected = when (state.type) {
                        DownloadType.VIDEO -> videoLabel
                        DownloadType.AUDIO -> audioLabel
                        DownloadType.IMAGE -> imageLabel
                        DownloadType.GALLERY -> galleryLabel
                    },
                    onSelect = { label ->
                        when (label) {
                            videoLabel -> callbacks.onSetType(DownloadType.VIDEO)
                            audioLabel -> callbacks.onSetType(DownloadType.AUDIO)
                            imageLabel -> callbacks.onSetType(DownloadType.IMAGE)
                            galleryLabel -> callbacks.onSetType(DownloadType.GALLERY)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                when (state.type) {
                    DownloadType.VIDEO -> Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            // chips follow the URL: the heights yt-dlp reported, Auto last
                            qualityChoices(state).forEach { q ->
                                val label = if (q == "best") stringResource(R.string.quality_auto) else q + "p"
                                Chip(label, active = state.quality == q, onClick = { callbacks.onSetQuality(q) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            CommandBuilder.VIDEO_CONTAINERS.forEach { c ->
                                Chip(c, active = state.container == c, onClick = { callbacks.onSetContainer(c) })
                            }
                        }
                    }
                    DownloadType.AUDIO -> Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            CommandBuilder.AUDIO_FORMATS.forEach { f ->
                                Chip(f, active = state.audioFormat == f, onClick = { callbacks.onSetAudioFormat(f) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            CommandBuilder.AUDIO_BITRATES.forEach { b ->
                                val label = if (b == "best") stringResource(R.string.quality_auto) else b + " " + stringResource(R.string.kbps)
                                Chip(label, active = state.audioBitrate == b, onClick = { callbacks.onSetAudioBitrate(b) })
                            }
                        }
                    }
                    DownloadType.IMAGE -> Text(
                        stringResource(R.string.image_hint),
                        style = AppType.body13,
                        color = t.text2,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    DownloadType.GALLERY -> Text(
                        stringResource(R.string.gallery_hint),
                        style = AppType.body13,
                        color = t.text2,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
        }
    }
}

/**
 * Quality chips for the dock: the heights the URL actually offers (desc, capped at 5, Auto last),
 * falling back to the default ladder when there is no preview (galleries, direct images…).
 */
private fun qualityChoices(state: HomeUiState): List<String> {
    val heights = state.availableHeights
        .sortedDescending()
        .take(5)
        .map { it.toString() }
    return if (heights.isEmpty()) CommandBuilder.VIDEO_QUALITIES else heights + "best"
}

/** Dock summary label: "Best · 1080p mp4" / "mp3 · 320 kbps" / "Original resolution" / "All media in post". */
@Composable
private fun formatLabel(state: HomeUiState): String {
    val best = stringResource(R.string.quality_auto)
    val kbps = stringResource(R.string.kbps)
    return when (state.type) {
        DownloadType.VIDEO ->
            stringResource(R.string.best_prefix) + " · " +
                state.quality.let { if (it == "best") best else it + "p" } + " " + state.container
        DownloadType.AUDIO ->
            state.audioFormat + " · " + state.audioBitrate.let { if (it == "best") best else "$it $kbps" }
        DownloadType.IMAGE -> stringResource(R.string.format_image_label)
        DownloadType.GALLERY -> stringResource(R.string.format_gallery_label)
    }
}

@Composable
private fun PreviewRow(meta: LinkMeta) {
    val t = Tokens.t
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ArtworkThumb(
            meta.thumbnail,
            if (meta.isGallery) DownloadType.GALLERY else DownloadType.VIDEO,
            98.dp, 58.dp, 8.dp,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                meta.title,
                style = AppType.semibold15,
                color = t.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(
                    meta.uploader,
                    meta.durationSec?.takeIf { it > 0 }?.let { formatDuration(it) },
                ).joinToString(" · "),
                style = AppType.body13,
                color = t.text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

/** Explicit fetch feedback: pulsing artwork slot + "Fetching link…" + activity spinner. */
@Composable
private fun PreviewSkeletonRow() {
    val t = Tokens.t
    val reducedMotion = rememberReducedMotion()
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "preview-fetch")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(700),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "preview-fetch-alpha",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(98.dp, 58.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(t.fill),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(R.string.preview_fetching),
                style = AppType.semibold15,
                color = t.text2,
                modifier = Modifier.alpha(if (reducedMotion) 0.6f else alpha),
            )
            Text(
                stringResource(R.string.preview_fetching_hint),
                style = AppType.body13,
                color = t.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        androidx.compose.material3.CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = t.accent,
        )
    }
}

private fun formatDuration(seconds: Long): String {
    val m = seconds / 60
    val s = seconds % 60
    return "%d:%02d".format(java.util.Locale.US, m, s)
}
