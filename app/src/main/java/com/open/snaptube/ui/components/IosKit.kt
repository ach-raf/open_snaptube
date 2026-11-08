package com.open.snaptube.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.open.snaptube.ui.theme.IosType
import com.open.snaptube.ui.theme.Tokens
import kotlinx.coroutines.delay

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
 * The v5 kit — Apple language primitives from design-mockups/OpenSnaptube-Redesign-v5.html.
 * Every screen composes from THESE components; geometry/colour values mirror the mockup 1:1
 * (inset grouped lists radius 12 / margin 16, 0.5dp separators, 30dp capsules, 51x31 switch,
 * circular stop-progress ring, frosted bars as near-opaque fills, iOS alerts).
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

/* ===================== grouped-list chrome ===================== */

/** Inset grouped list card (iOS): card fill, radius 12, 16dp side margins (override for docks). */
@Composable
fun IosGroup(modifier: Modifier = Modifier, groupMargin: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    val t = Tokens.t
    Column(
        modifier = modifier
            .padding(horizontal = groupMargin)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(t.card)
            .drawBehind { if (!t.isDark) drawRect(t.shadow) },
        content = content,
    )
}

/** 0.5dp separator, inset to start after the artwork (iOS list rule). */
@Composable
fun IosSep(inset: Dp = 16.dp) {
    val t = Tokens.t
    Box(
        Modifier
            .padding(start = inset)
            .fillMaxWidth()
            .height(0.5.dp)
            .background(t.hairline),
    ) {}
}

/** Uppercase 13sp section header above a group (iOS Settings). */
@Composable
fun IosHeader(text: String) {
    val t = Tokens.t
    Text(
        text,
        style = IosType.medium13.copy(letterSpacing = 0.sp),
        color = t.text2,
        modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 24.dp, bottom = 7.dp),
    )
}

/** 13sp footnote under a group. */
@Composable
fun IosFooter(text: String, modifier: Modifier = Modifier) {
    val t = Tokens.t
    Text(
        text,
        style = IosType.body13,
        color = t.text2,
        modifier = modifier.padding(start = 32.dp, end = 32.dp, top = 8.dp),
    )
}

/** Large title page header (34sp bold) with optional trailing control. */
@Composable
fun LargeTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    val t = Tokens.t
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = IosType.largeTitle,
            color = t.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke(this)
    }
}

/** Bold 20/21sp section header with optional count and a right-aligned text action ("See All"). */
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
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = IosType.sectionHead, color = t.text, modifier = Modifier.weight(1f))
        if (count != null) {
            Text(
                count.toString(),
                style = IosType.sectionHead,
                color = t.text3,
                modifier = Modifier.padding(start = 7.dp),
            )
        }
        if (action != null) {
            Text(
                action,
                style = IosType.body17,
                color = t.accentText,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = onAction != null, onClick = { onAction?.invoke() })
                    .padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            )
        }
    }
}

/** Frosted navigation bar with centred title + back button — pushed full-screen pages. */
@Composable
fun IosNavBar(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier) {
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
                    OIcon(R.drawable.ic_os_chevron, 22.dp, tint = t.accent, modifier = Modifier.rotate(180f))
                    Text(backLabel, style = IosType.body17, color = t.accent)
                }
            }
        }
        Text(
            title,
            style = IosType.navTitle,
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

/** App Store "Get"-style tinted capsule (30dp, bold 14sp). */
@Composable
fun IosPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    solid: Boolean = false,
    danger: Boolean = false,
) {
    val t = Tokens.t
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (solid) t.accent else t.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = IosType.capsule14,
            color = when {
                solid -> t.onAccent
                danger -> t.danger
                else -> t.accentText
            },
            maxLines = 1,
        )
    }
}

/** Selectable tag chip (30dp pill, accent when active). */
@Composable
fun IosTag(label: String, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = Tokens.t
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) t.accent else t.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = IosType.tag,
            color = if (active) t.onAccent else t.text,
            maxLines = 1,
        )
    }
}

/** iOS segmented control: track fill radius 9, selected segment card/gray with shadow. */
@Composable
fun IosSegmented(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = Tokens.t
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(t.fill)
            .padding(2.dp),
    ) {
        options.forEach { option ->
            val on = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(
                        when {
                            on && t.isDark -> Color(0xFF636366)
                            on -> t.card
                            else -> Color.Transparent
                        },
                    )
                    .clickable { onSelect(option) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    option,
                    style = if (on) IosType.semibold13 else IosType.medium13,
                    color = if (on) t.text else t.text,
                    maxLines = 1,
                )
            }
        }
    }
}

/** iOS switch: 51x31, green when on. */
@Composable
fun IosSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, contentLabel: String? = null) {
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
                .background(Color.White, CircleShape),
        )
    }
}

/** 29dp rounded-square icon tile (iOS Settings rows). */
@Composable
fun IosTile(color: Color, iconRes: Int, modifier: Modifier = Modifier) {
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

/** App Store-style circular progress ring with a stop square; tap = cancel. */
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
    val track = if (onDark) Color.White.copy(alpha = 0.3f) else t.fillHi
    val col = if (onDark) Color.White else t.accent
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

/** 4dp rounded linear progress (Downloads active rows). */
@Composable
fun IosBar(pct: Int, modifier: Modifier = Modifier) {
    val t = Tokens.t
    Row(modifier = modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)).background(t.fillHi)) {
        Box(
            Modifier
                .fillMaxWidth((pct.coerceIn(0, 100)) / 100f)
                .height(4.dp)
                .background(t.accent, RoundedCornerShape(999.dp)),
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
            tint = t.accent,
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

/** Simple toast state — one text, auto-clears (mockup: 2.4s). */
class ToastState {
    var text by mutableStateOf<String?>(null)
        private set

    fun show(message: String) {
        text = message
    }

    fun clear() {
        text = null
    }
}

@Composable
fun rememberToastState(): ToastState {
    val state = remember { ToastState() }
    LaunchedEffect(state.text) {
        state.text?.let {
            delay(2400)
            state.clear()
        }
    }
    return state
}

/** Frosted dark capsule toast, docked above the tab bar. */
@Composable
fun IosToast(state: ToastState, modifier: Modifier = Modifier) {
    state.text?.let { message ->
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xEE28282A))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(message, style = IosType.semibold14, color = Color.White, maxLines = 2)
            }
        }
    }
}

/** Snackbar restyled as the same dark capsule, with an accent action (Undo). */
@Composable
fun IosSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState, modifier) { data ->
        Box(
            Modifier
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xEE28282A))
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    data.visuals.message,
                    style = IosType.semibold14,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                data.visuals.actionLabel?.let { action ->
                    Text(
                        action,
                        style = IosType.semibold14,
                        color = Color(0xFF409CFF),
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

/** iOS alert: dim scrim, 270dp frosted card, centred text, hairline-split button row. */
@Composable
fun IosAlertDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    dismissLabel: String? = null,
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
                .clip(RoundedCornerShape(14.dp))
                .background(if (t.isDark) Color(0xEB2C2C2E) else Color(0xEBF8F8F8)),
        ) {
            Column {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 19.dp)) {
                    Text(title, style = IosType.alertTitle, color = t.text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Text(message, style = IosType.alertMessage, color = t.text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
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
                        Text(dismissLabel ?: stringResource(R.string.cancel), style = IosType.alertButton, color = t.accentText)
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
                            style = IosType.alertButtonBold,
                            color = if (destructive) t.red else t.accentText,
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

/** Translucent iOS tab bar: Home + Downloads, red badge on Downloads. */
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
                tint = if (selected == TAB_HOME) t.accent else t.gray,
                onClick = onHome,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.weight(1f)) {
                TabItem(
                    label = downloadsLabel,
                    iconRes = R.drawable.ic_os_download,
                    selected = selected == TAB_DOWNLOADS,
                    tint = if (selected == TAB_DOWNLOADS) t.accent else t.gray,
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
                            style = IosType.semibold12.copy(fontSize = 12.sp),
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
        Text(label, style = IosType.tabLabel, color = tint, maxLines = 1)
    }
}
