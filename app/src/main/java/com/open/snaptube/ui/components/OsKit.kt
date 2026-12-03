package com.open.snaptube.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius as GeoCornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.open.snaptube.R
import com.open.snaptube.domain.model.DownloadType
import com.open.snaptube.ui.theme.AppType
import com.open.snaptube.ui.theme.Tokens
import com.open.snaptube.ui.theme.raised
import com.open.snaptube.ui.theme.sunk

/** True when the user disabled system animations — motion must respect that. */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
}

/**
 * The house kit — primitives of the "Daylight & Basalt" identity (2026-11-09 redesign).
 * Every screen composes from THESE components. What we kept from the Apple school: 16dp
 * margins, restrained type ramp, single accent, grouped content, generous radii. What is
 * ours: elevation = discrete palette tone steps via Modifier.raised/sunk (Depth.kt),
 * coffee-blue interaction accents on both grounds (tangerine reserved for the important
 * actions), and graphite "abyss" capsules for transient surfaces (toast, snackbar).
 */

/** Stroke icon from the shared vector set, tinted. */
@Composable
fun OIcon(res: Int, size: Dp = 22.dp, tint: Color? = null, modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(res),
        contentDescription = null,
        tint = tint ?: Tokens.t.text,
        modifier = modifier.size(size),
    )
}

/** Site brand glyph: fixed-colour YouTube/Instagram, tintable X, globe fallback. */
@Composable
fun SiteGlyph(site: String, size: Dp = 22.dp, tint: Color? = null) {
    val t = Tokens.t
    when (site) {
        "youtube" -> Image(
            painter = painterResource(R.drawable.glyph_youtube),
            contentDescription = null,
            modifier = Modifier.size(size),
        )
        "instagram" -> Image(
            painter = painterResource(R.drawable.glyph_instagram),
            contentDescription = null,
            modifier = Modifier.size(size),
        )
        "x" -> OIcon(R.drawable.glyph_x, size, tint = tint ?: t.text)
        else -> OIcon(R.drawable.ic_os_globe, size, tint = tint ?: t.text, )
    }
}

/** Host of a stored cookie url: "https://www.instagram.com/x" -> "instagram". */
fun siteKey(url: String): String {
    val host = url.removePrefix("https://").removePrefix("http://")
        .substringBefore('/').removePrefix("www.").substringBefore(':')
    return when {
        host.contains("youtu") -> "youtube"
        host.contains("instagr") -> "instagram"
        host == "x.com" || host.contains("twitter") -> "x"
        host.contains("tiktok") -> "tiktok"
        host.contains("reddit") -> "reddit"
        host.contains("vimeo") -> "vimeo"
        else -> host
    }
}

/** Display host for a download row: "https://www.youtube.com/watch.." -> "youtube.com". */
fun hostOf(url: String): String {
    val host = url.removePrefix("https://").removePrefix("http://").substringBefore('/')
        .removePrefix("www.")
    return host.ifBlank { url.take(24) }
}

/** "m:ss" duration label shared by Home preview and Downloads rows. */
fun formatDuration(seconds: Long): String {
    val m = seconds / 60
    val s = seconds % 60
    return "%d:%02d".format(java.util.Locale.US, m, s)
}

/* ===================== grouped-content chrome ===================== */

/** Grouped content card: one raised depth step (tone + tight shadow), radius from shapes, 16dp margins. */
@Composable
fun Panel(modifier: Modifier = Modifier, groupMargin: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .padding(horizontal = groupMargin)
            .fillMaxWidth()
            .raised(MaterialTheme.shapes.medium),
        content = content,
    )
}

/** 0.5dp separator, inset to start after the artwork (list rule kept from the Apple school).
 *  In-card lines run at SOFT strength (half the light hairline) — full hairline is for real
 *  surface edges (bars, card borders), not for lines inside a card. */
@Composable
fun PanelSep(inset: Dp = 16.dp) {
    val t = Tokens.t
    Box(
        Modifier
            .padding(start = inset)
            .fillMaxWidth()
            .height(0.5.dp)
            .background(if (t.isDark) t.hairline else t.hairline.copy(alpha = 0.55f)),
    ) {}
}

/** 13sp medium group header above a panel group. Slight tracking for label legibility;
 *  x = 32dp = 16dp page margin + 16dp card inset — it aligns with the text inside rows. */
@Composable
fun PanelHead(text: String) {
    val t = Tokens.t
    Text(
        text,
        style = AppType.medium13.copy(letterSpacing = 0.2.sp),
        color = t.text2,
        modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 24.dp, bottom = 7.dp),
    )
}

/** 13sp footnote under a panel group. */
@Composable
fun PanelFoot(text: String, modifier: Modifier = Modifier) {
    val t = Tokens.t
    Text(
        text,
        style = AppType.body13,
        color = t.text2,
        modifier = modifier.padding(start = 32.dp, end = 32.dp, top = 8.dp),
    )
}

/** Large title page header (34sp bold) with optional trailing control. x = the 16dp page
 *  margin — titles, section heads, cards and fields all share ONE vertical grid line. */
@Composable
fun LargeTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    val t = Tokens.t
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = AppType.largeTitle,
            color = t.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke(this)
    }
}

/** Bold 20/21sp section header with optional count and a right-aligned text action. */
@Composable
fun SectionHead(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val t = Tokens.t
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = AppType.sectionHead, color = t.text, modifier = Modifier.weight(1f))
        if (count != null) {
            Text(
                count.toString(),
                style = AppType.sectionHead,
                color = t.text3,
                modifier = Modifier.padding(start = 7.dp),
            )
        }
        if (action != null) {
            Text(
                action,
                style = AppType.body17,
                color = t.accentText,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = onAction != null, onClick = { onAction?.invoke() })
                    .padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            )
        }
    }
}

/** Chrome top bar for pushed full-screen pages: bar fill + hairline bottom, centred title + back. */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier) {
    val t = Tokens.t
    val backLabel = stringResource(R.string.back)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(t.bar)
            .drawBehind {
                drawRect(t.hairline, topLeft = Offset(0f, size.height - 0.5f), size = androidx.compose.ui.geometry.Size(size.width, 0.5f))
            }
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onBack)
                        .padding(end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OIcon(R.drawable.ic_os_chevron, 22.dp, tint = t.accentText, modifier = Modifier.rotate(180f))
                    Text(backLabel, style = AppType.body17, color = t.accentText)
                }
            }
        }
        Text(
            title,
            style = AppType.navTitle,
            color = t.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 80.dp),
        )
    }
}

/* ===================== controls ===================== */

/**
 * Capsule button (30dp-ish, bold 14sp). solid=true is THE accent fill of the screen — use
 * once. important=true marks an IMPORTANT action (log in / retry): the tangerine fill,
 * in both themes.
 */
@Composable
fun Pill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    solid: Boolean = false,
    danger: Boolean = false,
    important: Boolean = false,
) {
    val t = Tokens.t
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (solid) (if (important) t.important else t.accent) else t.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = AppType.capsule14,
            color = when {
                solid && important -> t.onImportant
                solid -> t.onAccent
                danger -> t.danger
                important -> t.importantText
                else -> t.accentText
            },
            maxLines = 1,
        )
    }
}

/**
 * Selectable chip. Active = quiet accent wash + accent ink (NOT a solid accent fill) so the
 * screen keeps exactly ONE accent-filled control (the primary CTA).
 */
@Composable
fun Chip(label: String, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = Tokens.t
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) t.accentSoft else t.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = AppType.tag,
            color = if (active) t.accentText else t.text,
            maxLines = 1,
        )
    }
}

/**
 * Segmented control as a depth well: the track is a sunken trough, the selected segment is
 * a raised card step. Selection literally lifts out of the surface.
 */
@Composable
fun Segmented(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = Tokens.t
    Row(
        modifier = modifier
            .sunk(RoundedCornerShape(10.dp))
            .padding(2.dp),
    ) {
        options.forEach { option ->
            val on = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (on) Modifier.raised(RoundedCornerShape(8.dp))
                        else Modifier.clip(RoundedCornerShape(8.dp))
                    )
                    .clickable { onSelect(option) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    option,
                    style = if (on) AppType.semibold13 else AppType.medium13,
                    color = t.text,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Switch: accent track when on, thumb in the palette's on-ink. */
@Composable
fun Toggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit, contentLabel: String? = null) {
    val t = Tokens.t
    val thumbShift = 20.dp
    val description = contentLabel
    Box(
        modifier = Modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (checked) t.green else t.fillHi)
            .clickable { onCheckedChange(!checked) }
            .semantics { if (description != null) contentDescription = description }
            .padding(2.dp),
    ) {
        Box(
            Modifier
                .offset(x = if (checked) thumbShift else 0.dp)
                .size(27.dp)
                .background(t.onAccent, CircleShape),
        )
    }
}

/** Rounded-square icon tile for settings/account rows (caller supplies the fill colour). */
@Composable
fun IconTile(color: Color, iconRes: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(29.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        OIcon(iconRes, 17.dp, tint = Color.White)
    }
}

/** Circular progress ring with a stop square; tap = cancel. Stroke uses the contrast-safe accent grade. */
@Composable
fun ProgressRing(
    pct: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    onDark: Boolean = false,
    cancelLabel: String? = null,
) {
    val t = Tokens.t
    val track = if (onDark) Color.White.copy(alpha = 0.3f) else t.trough
    val col = if (onDark) Color.White else t.accentText
    val description = cancelLabel
    Box(
        modifier = modifier
            .size(size + 8.dp)
            .clickable(onClick = onClick)
            .semantics { if (description != null) contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val stroke = 3.dp.toPx()
            val r = (this.size.minDimension - stroke) / 2
            val mid = Offset(this.size.minDimension / 2, this.size.minDimension / 2)
            drawCircle(color = track, radius = r, center = mid, style = Stroke(stroke))
            val frac = (pct.coerceIn(0, 100)) / 100f
            if (frac > 0f) {
                rotate(-90f, pivot = mid) {
                    drawArc(
                        color = col,
                        startAngle = 0f,
                        sweepAngle = 360f * frac,
                        useCenter = false,
                        topLeft = Offset(mid.x - r, mid.y - r),
                        size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
            }
            val sq = this.size.minDimension * 0.28f
            drawRoundRect(
                color = col,
                topLeft = Offset(mid.x - sq / 2, mid.y - sq / 2),
                size = androidx.compose.ui.geometry.Size(sq, sq),
                cornerRadius = GeoCornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
        }
    }
}

/** 4dp rounded linear progress in a sunken track (Downloads active rows). */
@Composable
fun ProgressBar(pct: Int, modifier: Modifier = Modifier) {
    val t = Tokens.t
    Row(modifier = modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)).background(t.trough)) {
        Box(
            Modifier
                .fillMaxWidth((pct.coerceIn(0, 100)) / 100f)
                .height(4.dp)
                .background(t.accentText, RoundedCornerShape(999.dp)),
        )
    }
}

/* ===================== media ===================== */

/** Thumbnail box with Coil image and a kind-glyph fallback on the accent wash. */
@Composable
fun ArtworkThumb(
    url: String?,
    kind: DownloadType,
    width: Dp,
    height: Dp,
    radius: Dp,
    modifier: Modifier = Modifier,
) {
    val t = Tokens.t
    val shape = RoundedCornerShape(radius)
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(shape)
            .background(t.accentSoft),
        contentAlignment = Alignment.Center,
    ) {
        OIcon(
            if (kind == DownloadType.AUDIO) R.drawable.ic_os_note else R.drawable.ic_os_photo,
            size = minOf(width, height) * 0.42f,
            tint = t.accentText,
        )
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/* ===================== feedback ===================== */

// The hand-rolled ToastState/Toast (a per-screen 2.4s delay timer) is gone: every transient
// message now goes through UiMessenger (AppContainer singleton) on the stock Material3
// SnackbarHostState — correct queueing/timing that survives tab switches and rotation.

/** Ink that reads on the abyss surface (dark coffee in light mode, near-white in dark). */
@Composable
private fun onAbyss(): Color {
    val t = Tokens.t
    return if (t.isDark) t.text else t.bg
}

/** Snackbar as the same abyss capsule, with an accent action (Undo). */
@Composable
fun AppSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val t = Tokens.t
    SnackbarHost(hostState, modifier) { data ->
        Box(
            Modifier
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(t.abyss)
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    data.visuals.message,
                    style = AppType.semibold14,
                    color = onAbyss(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                data.visuals.actionLabel?.let { action ->
                    Text(
                        action,
                        style = AppType.semibold14,
                        // accentAbyss is the text-grade accent that survives the abyss
                        // capsule in BOTH themes (accentText is tuned for cards).
                        color = t.accentAbyss,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { data.performAction() }
                            .padding(start = 14.dp),
                    )
                }
            }
        }
    }
}

/** Confirm dialog: step-2 surface, hairline-split button row, destructive in the danger ink.
 *  [details] renders an optional tap-to-copy technical block under the message (error reports). */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    dismissLabel: String? = null,
    details: String? = null,
    onCopyDetails: (() -> Unit)? = null,
) {
    val t = Tokens.t
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 280.dp)
                .raised(MaterialTheme.shapes.large, level = 2),
        ) {
            Column {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 19.dp)) {
                    Text(title, style = AppType.alertTitle, color = t.text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Text(message, style = AppType.alertMessage, color = t.text2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    if (details != null) {
                        Column(
                            Modifier
                                .padding(top = 10.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(t.fill)
                                .clickable { onCopyDetails?.invoke() }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text(
                                details,
                                style = AppType.footnote12,
                                color = t.text2,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                stringResource(R.string.tap_to_copy),
                                style = AppType.footnote12,
                                color = t.accentText,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().height(0.5.dp).background(t.hairline)) {}
                Row(Modifier.fillMaxWidth().height(44.dp)) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(dismissLabel ?: stringResource(R.string.cancel), style = AppType.alertButton, color = t.accentText)
                    }
                    Box(
                        Modifier
                            .width(0.5.dp)
                            .fillMaxSize()
                            .background(t.hairline),
                    ) {}
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable(onClick = onConfirm),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            confirmLabel,
                            style = AppType.alertButtonBold,
                            color = if (destructive) t.red else t.accentText,
                        )
                    }
                }
            }
        }
    }
}

/**
 * ConfirmDialog with a single text field — same chrome (raised card, hairline-split 44dp
 * button row). [onConfirm] is only reachable while [valid]; the footer line is a live
 * hint (e.g. the resolved target path).
 */
@Composable
fun TextFieldDialog(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    valid: Boolean,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    hint: String? = null,
    placeholder: String = "",
) {
    val t = Tokens.t
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 320.dp)
                .raised(MaterialTheme.shapes.large, level = 2),
        ) {
            Column {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 19.dp)) {
                    Text(title, style = AppType.alertTitle, color = t.text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(t.fill)
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                    ) {
                        BasicTextField(
                            value = value,
                            onValueChange = onValueChange,
                            singleLine = true,
                            textStyle = AppType.body17.copy(color = t.text),
                            cursorBrush = SolidColor(t.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { if (valid) onConfirm() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (value.isEmpty()) {
                            Text(placeholder, style = AppType.body17, color = t.text3, maxLines = 1)
                        }
                    }
                    if (hint != null) {
                        Text(
                            hint,
                            style = AppType.footnote12,
                            color = t.text3,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().height(0.5.dp).background(t.hairline)) {}
                Row(Modifier.fillMaxWidth().height(44.dp)) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.cancel), style = AppType.alertButton, color = t.accentText)
                    }
                    Box(
                        Modifier
                            .width(0.5.dp)
                            .fillMaxSize()
                            .background(t.hairline),
                    ) {}
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable(enabled = valid, onClick = onConfirm),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            confirmLabel,
                            style = AppType.alertButtonBold,
                            color = if (valid) t.accentText else t.text3,
                        )
                    }
                }
            }
        }
    }
}

/* ===================== tab bar ===================== */

const val TAB_HOME = 0
const val TAB_DOWNLOADS = 1

/** Docked tab bar: Home + Downloads, danger badge on Downloads. Active tab wears the accent. */
@Composable
fun AppBottomBar(
    selected: Int,
    downloadsBadge: Int,
    onHome: () -> Unit,
    onDownloads: () -> Unit,
) {
    val t = Tokens.t
    val homeLabel = stringResource(R.string.tab_home)
    val downloadsLabel = stringResource(R.string.tab_downloads)
    Box(
        Modifier
            .fillMaxWidth()
            .background(t.bar)
            .drawBehind {
                drawRect(t.hairline, size = androidx.compose.ui.geometry.Size(size.width, 0.5f))
            }
            // bar fill reaches the screen edge; items stay clear of the gesture pill / nav bar
            .navigationBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
            TabItem(
                label = homeLabel,
                iconRes = R.drawable.ic_os_home,
                selected = selected == TAB_HOME,
                tint = if (selected == TAB_HOME) t.accentText else t.gray,
                onClick = onHome,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.weight(1f)) {
                TabItem(
                    label = downloadsLabel,
                    iconRes = R.drawable.ic_os_download,
                    selected = selected == TAB_DOWNLOADS,
                    tint = if (selected == TAB_DOWNLOADS) t.accentText else t.gray,
                    onClick = onDownloads,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (downloadsBadge > 0) {
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .offset(x = 8.dp, y = (-1).dp)
                            .widthIn(min = 18.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(t.red)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (downloadsBadge > 99) "99+" else downloadsBadge.toString(),
                            style = AppType.semibold12,
                            color = Color.White,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun TabItem(
    label: String,
    iconRes: Int,
    selected: Boolean,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(top = 3.dp, bottom = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OIcon(iconRes, 25.dp, tint = tint)
        Spacer(Modifier.height(2.dp))
        Text(label, style = AppType.tabLabel, color = tint, maxLines = 1)
    }
}
