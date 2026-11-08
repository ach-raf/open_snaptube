package com.open.snaptube.ui.components

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.open.snaptube.R
import com.open.snaptube.domain.model.DownloadType
import com.open.snaptube.ui.theme.Depth
import com.open.snaptube.ui.theme.DepthTheme
import com.open.snaptube.ui.theme.Radius
import com.open.snaptube.ui.theme.Spacing
import com.open.snaptube.ui.theme.raised
import com.open.snaptube.ui.theme.tabular
import com.open.snaptube.ui.theme.trough

/**
 * The working-app kit additions (plan Phase 2): media-aware controls on top of the house depth
 * system. Solid accent fills only — NO gradients, NO violet (user rule 2026-11-08).
 */

/** True when the user disabled system animations — motion must respect that. */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * Three-segment mode switch (Video · Audio · Photos). Photos stands for IMAGE + GALLERY:
 * tapping Photos selects IMAGE; galleries are auto-promoted from the link preview, never
 * by the switch itself. GALLERY in [selected] lights the Photos segment.
 */
@Composable
fun ModeSwitch(
    selected: DownloadType,
    onSelect: (DownloadType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val segments = remember {
        listOf(
            Triple("Video", Icons.Filled.Movie, DownloadType.VIDEO),
            Triple("Audio", Icons.Filled.MusicNote, DownloadType.AUDIO),
            Triple("Photos", Icons.Filled.Image, DownloadType.IMAGE),
        )
    }
    val reducedMotion = rememberReducedMotion()
    val trackShape = RoundedCornerShape(Radius.pill)
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val segmentWidth = (maxWidth - Spacing.sm * 2) / 3
        val selectedIndex = if (selected == DownloadType.GALLERY) 2
        else segments.indexOfFirst { it.third == selected }.coerceAtLeast(0)
        val thumbX by animateDpAsState(
            targetValue = Spacing.sm + segmentWidth * selectedIndex,
            animationSpec = if (reducedMotion) tween(0) else tween(220),
            label = "mode-thumb",
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .trough(trackShape, DepthTheme.colors.inset)
                .padding(Spacing.sm),
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbX)
                    .width(segmentWidth)
                    .fillMaxSize()
                    .background(DepthTheme.colors.accentSoft, trackShape),
            )
            Row(Modifier.fillMaxSize()) {
                segments.forEach { (labelText, icon, type) ->
                    val isSelected = type == selected ||
                        (type == DownloadType.IMAGE && selected == DownloadType.GALLERY)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(trackShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = LocalIndication.current,
                            ) { onSelect(type) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (isSelected) DepthTheme.colors.accent else DepthTheme.colors.textMuted,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            labelText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) DepthTheme.colors.accent else DepthTheme.colors.textMuted,
                            modifier = Modifier.padding(start = Spacing.xs),
                        )
                    }
                }
            }
        }
    }
}

/** Horizontally scrollable single-select chips (quality, formats, filters). */
@Composable
fun <T> ChipRow(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        items(options) { option ->
            val isSelected = option == selected
            val shape = RoundedCornerShape(Radius.pill)
            Text(
                label(option),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isSelected) DepthTheme.colors.accent else DepthTheme.colors.textMuted,
                maxLines = 1,
                modifier = Modifier
                    .raised(shape, Depth.SMALL, if (isSelected) DepthTheme.colors.accentSoft else DepthTheme.colors.elevated)
                    .clip(shape)
                    .clickable { onSelect(option) }
                    .padding(horizontal = Spacing.md + 2.dp, vertical = Spacing.sm + 2.dp),
            )
        }
    }
}

/**
 * Media thumbnail (Coil): 16:9, radius 16, crossfade, type glyph while loading/failed,
 * optional bottom-end corner chip (duration "0:19", "12 photos").
 */
@Composable
fun Thumbnail(
    url: String?,
    type: DownloadType,
    modifier: Modifier = Modifier,
    cornerText: String? = null,
) {
    val shape = RoundedCornerShape(Radius.thumb)
    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .background(DepthTheme.colors.inset, shape)
            .clip(shape),
    ) {
        // placeholder glyph sits under the image; Coil draws over it once loaded (and on error)
        Icon(
            typeIcon(type),
            contentDescription = null,
            tint = DepthTheme.colors.textFaint,
            modifier = Modifier.align(Alignment.Center).size(28.dp),
        )
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(url)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (cornerText != null) {
            Text(
                cornerText,
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = DepthTheme.colors.text,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(Spacing.xs)
                    .background(DepthTheme.colors.bg.copy(alpha = 0.85f), RoundedCornerShape(Radius.pill))
                    .padding(horizontal = Spacing.sm, vertical = 2.dp),
            )
        }
    }
}

private fun typeIcon(type: DownloadType): ImageVector = when (type) {
    DownloadType.VIDEO -> Icons.Filled.Movie
    DownloadType.AUDIO -> Icons.Filled.MusicNote
    DownloadType.IMAGE, DownloadType.GALLERY -> Icons.Filled.PhotoLibrary
}

/** Skeleton loading block: soft pulsing surface block (respects reduced motion). */
@Composable
fun Shimmer(modifier: Modifier = Modifier, radius: Dp = Radius.row) {
    val reducedMotion = rememberReducedMotion()
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "skeleton-alpha",
    )
    Box(
        modifier = modifier
            .background(DepthTheme.colors.inset, RoundedCornerShape(radius))
            .alpha(if (reducedMotion) 0.6f else alpha),
    )
}

/**
 * Determinate accent progress on a sunken 6dp track (fill = SOLID accent — never a gradient).
 * progress == null → thin indeterminate sweep.
 */
@Composable
fun AccentProgress(progress: Float?, modifier: Modifier = Modifier) {
    val trackShape = RoundedCornerShape(Radius.pill)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(trackShape)
            .background(DepthTheme.colors.inset),
    ) {
        if (progress == null) {
            val transition = rememberInfiniteTransition(label = "accent-progress")
            val shift by transition.animateFloat(
                initialValue = -1f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(1100)),
                label = "accent-shift",
            )
            val reducedMotion = rememberReducedMotion()
            Box(
                Modifier
                    .fillMaxWidth(0.35f)
                    .fillMaxSize()
                    .graphicsLayer {
                        if (!reducedMotion) {
                            // fill is 35% of the track; shift moves it across the empty track
                            translationX = shift * size.width
                        }
                    }
                    .background(DepthTheme.colors.accent, trackShape),
            )
        } else {
            Box(
                Modifier
                    .fillMaxWidth(fraction = progress.coerceIn(0f, 1f))
                    .fillMaxSize()
                    .background(DepthTheme.colors.accent, trackShape),
            )
        }
    }
}

/** 56dp URL field: elevated fill, hairline → accent border on focus, link glyph + clear/paste. */
@Composable
fun UrlBar(
    value: String,
    onValueChange: (String) -> Unit,
    onPaste: () -> Unit,
    modifier: Modifier = Modifier,
    placeholderText: String = "",
) {
    val shape = RoundedCornerShape(Radius.control)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = if (focused) DepthTheme.colors.accent else DepthTheme.colors.hairline,
        label = "url-border",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .raised(shape, Depth.SMALL, DepthTheme.colors.elevated)
            .border(1.dp, borderColor, shape)
            .clip(shape)
            .padding(horizontal = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Icon(
            Icons.Filled.Link,
            contentDescription = null,
            tint = DepthTheme.colors.textMuted,
            modifier = Modifier.size(20.dp),
        )
        Box(Modifier.weight(1f)) {
            if (value.isEmpty() && placeholderText.isNotEmpty()) {
                Text(
                    placeholderText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = DepthTheme.colors.textFaint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = DepthTheme.colors.text),
                modifier = Modifier.fillMaxWidth(),
                interactionSource = interaction,
                cursorBrush = androidx.compose.ui.graphics.SolidColor(DepthTheme.colors.accent),
            )
        }
        if (value.isNotEmpty()) {
            IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.url_clear),
                    tint = DepthTheme.colors.textMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            IconButton(onClick = onPaste, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Filled.ContentPaste,
                    contentDescription = stringResource(R.string.paste),
                    tint = DepthTheme.colors.accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/** Bottom sheet for secondary options (container, audio format, bitrate). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionsSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(Radius.sheet),
        containerColor = DepthTheme.colors.base,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = DepthTheme.colors.text,
            )
            content(this)
        }
    }
}

/** Floating snackbar above the nav bar: rounded, one action. */
@Composable
fun AppSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(hostState, modifier) { data ->
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = DepthTheme.colors.elevated,
            tonalElevation = 0.dp,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm + 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Text(
                    data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = DepthTheme.colors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                data.visuals.actionLabel?.let { actionLabel ->
                    Text(
                        actionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = DepthTheme.colors.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(Radius.pill))
                            .clickable { data.performAction() }
                            .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                    )
                }
            }
        }
    }
}
