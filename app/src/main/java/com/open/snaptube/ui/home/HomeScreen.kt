package com.open.snaptube.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.open.snaptube.download.LinkEntry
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
import com.open.snaptube.ui.components.LargeTitle
import com.open.snaptube.ui.components.OIcon
import com.open.snaptube.ui.components.ProgressRing
import com.open.snaptube.ui.components.SectionHead
import com.open.snaptube.ui.components.SiteGlyph
import com.open.snaptube.ui.components.TopBar
import com.open.snaptube.ui.components.UiMessenger
import com.open.snaptube.ui.components.formatDuration
import com.open.snaptube.ui.components.hostOf
import com.open.snaptube.ui.components.rememberReducedMotion
import com.open.snaptube.ui.components.siteKey
import com.open.snaptube.ui.theme.AppType
import com.open.snaptube.ui.theme.Tokens

/**
 * Home (v5 mockup): LargeTitle + gear, the live download as an App Store-style hero card,
 * the Up Next queue as an inset grouped list, the Works With site list when idle — and the
 * real paste field docked above the tab bar. Every control lives in the dock.
 */

private data class WorksWithSite(val key: String, val nameRes: Int)

private val WORKS_WITH = listOf(
    WorksWithSite("youtube", R.string.accounts_youtube),
    WorksWithSite("instagram", R.string.accounts_instagram),
    WorksWithSite("x", R.string.accounts_x),
    WorksWithSite("tiktok", R.string.accounts_tiktok),
    WorksWithSite("reddit", R.string.accounts_reddit),
    WorksWithSite("vimeo", R.string.accounts_vimeo),
)

@Composable
fun HomeScreen(
    messenger: UiMessenger,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
    onOpenHome: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenLogin: (String?) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val signed by viewModel.signedSites.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    var failAlert by remember { mutableStateOf<DownloadItemEntity?>(null) }
    // rows in their undo window are hidden from the strip but still live in the DB — the
    // window (and its commit) lives in the messenger singleton, not in this composition
    val hiddenId by messenger.pendingRemove.collectAsStateWithLifecycle()

    // this screen's chrome is the tallest (dock + bar) — the shared message host clears it
    LaunchedEffect(Unit) { messenger.bottomOffset = 150.dp }

    // queued -> toast (mockup: "Queued — see it in Downloads"). The VM raises a one-way
    // event counter; the counter consumed last time is saved, so rotation re-composition
    // does NOT re-fire the toast (the old sticky-flag re-pop bug).
    var queuedToastShownFor by rememberSaveable { mutableStateOf(0L) }
    LaunchedEffect(state.queuedEvent) {
        if (state.queuedEvent > queuedToastShownFor) {
            queuedToastShownFor = state.queuedEvent
            messenger.show(context.getString(R.string.queued_toast))
        }
    }

    val live = downloads.firstOrNull { it.status == DownloadStatus.ACTIVE && it.id != hiddenId }
    val rest = downloads.filter {
        (it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.ERROR) && it.id != hiddenId
    }
    val isEmpty = live == null && rest.isEmpty()
    val badge = downloads.count {
        (it.status == DownloadStatus.ACTIVE || it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.ERROR) &&
            it.id != hiddenId
    }

    // Two-mode content: while a link is in the field the screen IS the preview (metadata card,
    // gallery tiles, fetch feedback); idle it shows the live queue. The dock keeps the field
    // and the Download button pinned — both modes fit without scrolling.
    val composing = state.url.isNotBlank()

    // gallery picker: a full-screen page rendered in place (user-ruled: no bottom sheets), so
    // the selection state stays local to this screen; system back closes it
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = pickerOpen) { pickerOpen = false }
    LaunchedEffect(state.url) { if (state.url.isBlank()) pickerOpen = false }
    val pickerMeta = (state.preview as? PreviewState.Ready)?.meta?.takeIf { it.isGallery }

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
                        OIcon(R.drawable.ic_os_gear, 20.dp, tint = Tokens.t.accentText)
                    }
                }

                if (composing) {
                    // both tabs start content 10dp under the title block (Downloads' search
                    // field rhythm) — the preview card must not sit glued to the title
                    Spacer(Modifier.height(10.dp))
                    when (val preview = state.preview) {
                        is PreviewState.Ready -> PreviewCard(
                            meta = preview.meta,
                            selected = state.selectedEntries,
                            onToggleEntry = viewModel::toggleEntry,
                            onOpenPicker = { pickerOpen = true },
                        )
                        PreviewState.Loading -> PreviewSkeletonCard()
                        is PreviewState.Failed -> PreviewFailedCard(
                            kind = preview.kind,
                            onRetry = viewModel::retryPreview,
                        )
                        PreviewState.Idle -> Unit
                    }
                } else if (!isEmpty) {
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
                            // the strip shows at most 3 rows; the rest lives under Downloads
                            rest.take(3).forEachIndexed { i, row ->
                                if (i > 0) PanelSep(inset = 92.dp)
                                // key per row id: no positional SwipeToDismissBoxState/state bleed
                                // between neighbors when a row leaves the strip
                                key(row.id) {
                                    QueueRow(
                                        item = row,
                                        onCancel = { viewModel.cancel(row.id) },
                                        onRemove = { messenger.removeWithUndo(row.id) },
                                        onSignIn = { onOpenLogin(siteKey(row.url)) },
                                        onDetails = { failAlert = row },
                                    )
                                }
                            }
                        }
                        PanelFoot(
                            if (rest.size > 3) stringResource(R.string.queue_more, rest.size - 3)
                            else stringResource(R.string.home_queue_footer)
                        )
                    }
                } else {
                    EmptyHero()
                    SectionHead(stringResource(R.string.works_with))
                    WorksWithChipsRow(signed)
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
                        messenger.show(context.getString(R.string.paste_toast))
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

        // full-screen gallery item picker, rendered over everything (incl. tab bar)
        val pickerMetaNonNull = pickerMeta
        if (pickerOpen && pickerMetaNonNull != null) {
            GalleryPickerOverlay(
                meta = pickerMetaNonNull,
                selected = state.selectedEntries,
                onToggle = viewModel::toggleEntry,
                onAll = viewModel::selectAllEntries,
                onNone = viewModel::selectNoEntries,
                onClose = { pickerOpen = false },
                onDownload = {
                    viewModel.queueDownload()
                    pickerOpen = false
                },
            )
        }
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

/** Full-bleed 220dp card with a frosted info panel + circular stop button (App Store Today). */
@Composable
private fun LiveCard(item: DownloadItemEntity, onCancel: () -> Unit) {
    val t = Tokens.t
    val pct = item.progress.coerceIn(0, 100)
    Box(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(220.dp)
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

        // site chip, top-left, frosted dark (same paddings as the preview card chip)
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(t.scrim)
                .padding(start = 8.dp, end = 11.dp, top = 4.dp, bottom = 4.dp),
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
        Text(label, style = AppType.footnote12, color = t.text2, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun RowScope.CellDivider() {
    val t = Tokens.t
    Box(
        Modifier
            .width(0.5.dp)
            .height(40.dp)
            .background(if (t.isDark) t.hairline else t.hairline.copy(alpha = 0.55f))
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
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ArtworkThumb(item.thumbnailUrl, item.type, 64.dp, 38.dp, 8.dp)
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
                    login -> t.importantText
                    failed -> t.danger
                    else -> t.text2
                },
                modifier = Modifier.padding(top = 1.dp),
            )
        }
        when {
            login -> Pill(stringResource(R.string.accounts_log_in), onClick = onSignIn, important = true)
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
            .padding(start = 40.dp, end = 40.dp, top = 14.dp, bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(t.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            OIcon(R.drawable.ic_os_link, 24.dp, tint = t.accentText)
        }
        Text(
            stringResource(R.string.hero_paste_title),
            style = AppType.emptyTitle,
            color = t.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            stringResource(R.string.hero_paste_body),
            style = AppType.body13,
            color = t.text2,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** One horizontally scrollable chip row instead of the old six-row site panel — the idle
 *  screen now fits without scrolling. Signed sites get a green status dot. */
@Composable
private fun WorksWithChipsRow(signed: Set<String>) {
    val t = Tokens.t
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WORKS_WITH.forEach { site ->
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(t.fill)
                    .padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SiteGlyph(site.key, 16.dp, tint = t.text)
                Text(stringResource(site.nameRes), style = AppType.semibold13, color = t.text, maxLines = 1)
                if (site.key in signed) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(t.success))
                }
            }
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
                        FormatRow(state = state, callbacks = callbacks)
                    }
                    // selection-aware label: "Download 5 of 12" for a subset gallery pick
                    val buttonState = downloadButtonState(state)
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (buttonState.enabled) t.important else t.important.copy(alpha = 0.4f))
                            .clickable(enabled = buttonState.enabled, onClick = onDownload),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(buttonState.label, style = AppType.navTitle, color = t.onImportant)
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
                            .clip(RoundedCornerShape(999.dp))
                            .background(t.important)
                            .clickable(onClick = onPaste)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.paste), style = AppType.semibold15, color = t.onImportant)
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
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.format_label), style = AppType.medium15, color = t.text)
            Spacer(Modifier.weight(1f))
            Text(formatLabel(state), style = AppType.medium15, color = t.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            OIcon(
                R.drawable.ic_os_chevron,
                15.dp,
                tint = t.text3,
                modifier = Modifier.rotate(if (expanded) 90f else 0f),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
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
                    DownloadType.VIDEO -> Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // chips follow the URL: the heights yt-dlp reported, Auto last
                            qualityChoices(state).forEach { q ->
                                val label = if (q == "best") stringResource(R.string.quality_auto) else q + "p"
                                Chip(label, active = state.quality == q, onClick = { callbacks.onSetQuality(q) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CommandBuilder.VIDEO_CONTAINERS.forEach { c ->
                                Chip(c, active = state.container == c, onClick = { callbacks.onSetContainer(c) })
                            }
                        }
                    }
                    DownloadType.AUDIO -> Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CommandBuilder.AUDIO_FORMATS.forEach { f ->
                                Chip(f, active = state.audioFormat == f, onClick = { callbacks.onSetAudioFormat(f) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

/* ===================== link preview (composing mode) ===================== */

private data class DownloadButtonState(val label: String, val enabled: Boolean)

/** "Download" normally; "Download 5 of 12" for a gallery subset; disabled at zero selected. */
@Composable
private fun downloadButtonState(state: HomeUiState): DownloadButtonState {
    val meta = (state.preview as? PreviewState.Ready)?.meta
    if (state.type == DownloadType.GALLERY && meta != null && meta.isGallery) {
        val sel = state.selectedEntries
        return when {
            sel.isEmpty() -> DownloadButtonState(stringResource(R.string.select_at_least_one), enabled = false)
            sel.size < meta.entryCount ->
                DownloadButtonState(stringResource(R.string.download_n_of_m, sel.size, meta.entryCount), enabled = true)
            else -> DownloadButtonState(stringResource(R.string.download), enabled = true)
        }
    }
    return DownloadButtonState(stringResource(R.string.download), enabled = true)
}

/** Rich metadata card: hero artwork, title, uploader · duration · size — plus the gallery
 *  tile strip with per-item selection when the link is a gallery. */
@Composable
private fun PreviewCard(
    meta: LinkMeta,
    selected: Set<Int>,
    onToggleEntry: (Int) -> Unit,
    onOpenPicker: () -> Unit,
) {
    val t = Tokens.t
    Panel(modifier = Modifier.padding(horizontal = 16.dp), groupMargin = 0.dp) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(t.fill),
            ) {
                if (!meta.thumbnail.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(meta.thumbnail)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        OIcon(R.drawable.ic_os_photo, 36.dp, tint = t.text3)
                    }
                }

                // site chip, top-left, frosted dark (same treatment as the live hero)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(t.scrim)
                        .padding(start = 8.dp, end = 11.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SiteGlyph(siteKeyOfMeta(meta), 14.dp)
                    Text(meta.site ?: hostOfFallback(meta), style = AppType.semibold12, color = Color.White, maxLines = 1)
                }

                // gallery size badge, top-right
                if (meta.isGallery) {
                    Text(
                        stringResource(R.string.items_count, meta.entryCount),
                        style = AppType.semibold12,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(t.scrim)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }

                // duration badge, bottom-right
                meta.durationSec?.takeIf { it > 0 }?.let { dur ->
                    Text(
                        formatDuration(dur),
                        style = AppType.semibold12,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(t.scrim)
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }

            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
                Text(
                    meta.title,
                    style = AppType.semibold16,
                    color = t.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        meta.uploader,
                        meta.durationSec?.takeIf { it > 0 }?.let { formatDuration(it) },
                        meta.approxBytes?.takeIf { it > 0 }?.let { "≈ " + approxSizeLabel(it) },
                    ).joinToString(" · "),
                    style = AppType.body13,
                    color = t.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            if (meta.isGallery) GalleryEntryStrip(meta, selected, onToggleEntry, onOpenPicker)
        }
    }
}

private fun siteKeyOfMeta(meta: LinkMeta): String = meta.site?.lowercase()?.let { siteKeyGuess(it) } ?: "generic"

private fun siteKeyGuess(site: String): String = when {
    site.contains("instagram") -> "instagram"
    site.contains("youtube") -> "youtube"
    site.contains("tiktok") -> "tiktok"
    site.contains("reddit") -> "reddit"
    site.contains("vimeo") -> "vimeo"
    site.contains("twitter") || site == "x" -> "x"
    else -> site
}

private fun hostOfFallback(meta: LinkMeta): String = meta.site ?: ""

/** "yt-dlp style" size readout for the preview meta line: 4.51MiB. */
private fun approxSizeLabel(bytes: Long): String {
    val kib = bytes / 1024.0
    val mib = kib / 1024.0
    val gib = mib / 1024.0
    return when {
        gib >= 1 -> "%.2fGiB".format(java.util.Locale.US, gib)
        mib >= 1 -> "%.2fMiB".format(java.util.Locale.US, mib)
        kib >= 1 -> "%.0fKiB".format(java.util.Locale.US, kib)
        else -> "${bytes}B"
    }
}

/** First row of gallery tiles (3 thumbs + a Choose tile); the full picker is one tap away. */
@Composable
private fun GalleryEntryStrip(
    meta: LinkMeta,
    selected: Set<Int>,
    onToggleEntry: (Int) -> Unit,
    onOpenPicker: () -> Unit,
) {
    val t = Tokens.t
    PanelSep(inset = 0.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        meta.entries.take(3).forEach { entry ->
            key(entry.index) {
                EntryTile(
                    entry = entry,
                    selected = entry.index in selected,
                    onToggle = { onToggleEntry(entry.index) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(t.accentSoft)
                .clickable(onClick = onOpenPicker),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OIcon(R.drawable.ic_os_check, 18.dp, tint = t.accentText)
                Text(stringResource(R.string.choose_items), style = AppType.semibold13, color = t.accentText, maxLines = 1)
                Text(stringResource(R.string.items_count, meta.entries.size), style = AppType.footnote12, color = t.text2, maxLines = 1)
            }
        }
    }
}

/** One selectable gallery tile: thumbnail, position badge, check mark; deselected = dimmed. */
@Composable
private fun EntryTile(entry: LinkEntry, selected: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val t = Tokens.t
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(t.fill)
            .clickable(onClick = onToggle),
    ) {
        if (!entry.thumbnail.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(entry.thumbnail)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // placeholder until hydration fills the tile (Instagram carousels hydrate in
            // place): a deliberate big position number, not an empty-looking grey box
            Box(Modifier.fillMaxSize().background(t.fill), contentAlignment = Alignment.Center) {
                Text(
                    entry.index.toString(),
                    style = AppType.semibold16,
                    color = t.text2,
                )
            }
        }
        if (!selected) {
            Box(Modifier.fillMaxSize().background(t.scrim.copy(alpha = 0.5f)))
        }
        Text(
            entry.index.toString(),
            style = AppType.semibold12,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(t.scrim)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(if (selected) t.accent else t.scrim),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) OIcon(R.drawable.ic_os_check, 12.dp, tint = Color.White)
        }
    }
}

/** Fetch feedback: 16:9 pulsing slot + spinner, same copy as the old dock row. */
@Composable
private fun PreviewSkeletonCard() {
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
    Panel(modifier = Modifier.padding(horizontal = 16.dp), groupMargin = 0.dp) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(t.fill),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = t.accent,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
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
            }
        }
    }
}

/** A failed fetch is a real card now (it used to render nothing): reason + retry, and the
 *  hint that downloading still works without the preview. */
@Composable
private fun PreviewFailedCard(kind: FriendlyError.Kind, onRetry: () -> Unit) {
    val t = Tokens.t
    Panel(modifier = Modifier.padding(horizontal = 16.dp), groupMargin = 0.dp) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(t.fill),
                    contentAlignment = Alignment.Center,
                ) {
                    OIcon(R.drawable.ic_os_xmark, 17.dp, tint = t.danger)
                }
                Column(Modifier.weight(1f)) {
                    Text(kindMessage(kind), style = AppType.semibold15, color = t.text)
                    Text(
                        stringResource(R.string.preview_failed_try_anyway),
                        style = AppType.body13,
                        color = t.text2,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Row(Modifier.padding(top = 12.dp)) {
                Pill(stringResource(R.string.retry_fetch), onClick = onRetry, important = true)
            }
        }
    }
}

/* ===================== gallery picker (full-screen page) ===================== */

/** Full-screen item picker (user-ruled: pages, never bottom sheets). Rendered over the whole
 *  Home chrome; system back and the TopBar back both close it. */
@Composable
private fun GalleryPickerOverlay(
    meta: LinkMeta,
    selected: Set<Int>,
    onToggle: (Int) -> Unit,
    onAll: () -> Unit,
    onNone: () -> Unit,
    onClose: () -> Unit,
    onDownload: () -> Unit,
) {
    val t = Tokens.t
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(t.bg)
            .navigationBarsPadding(),
    ) {
        TopBar(title = stringResource(R.string.picker_title), onBack = onClose)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.picker_selected_count, selected.size, meta.entryCount),
                style = AppType.medium15,
                color = t.text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Pill(stringResource(R.string.picker_all), onClick = onAll)
            Spacer(Modifier.width(8.dp))
            Pill(stringResource(R.string.picker_none), onClick = onNone)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(meta.entries, key = { it.index }) { entry ->
                EntryTile(
                    entry = entry,
                    selected = entry.index in selected,
                    onToggle = { onToggle(entry.index) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        val enabled = selected.isNotEmpty()
        val label = if (enabled && selected.size < meta.entryCount) {
            stringResource(R.string.download_n_of_m, selected.size, meta.entryCount)
        } else {
            stringResource(R.string.download)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .height(50.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (enabled) t.important else t.important.copy(alpha = 0.4f))
                .clickable(enabled = enabled, onClick = onDownload),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = AppType.navTitle, color = t.onImportant)
        }
    }
}
