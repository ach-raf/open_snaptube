package com.open.snaptube.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.LocalIndication
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.open.snaptube.ui.theme.Depth
import com.open.snaptube.ui.theme.DepthTheme
import com.open.snaptube.ui.theme.Radius
import com.open.snaptube.ui.theme.Spacing
import com.open.snaptube.ui.theme.raised
import com.open.snaptube.ui.theme.tabular
import com.open.snaptube.ui.theme.trough

/**
 * The shared kit. Every screen composes from THESE components — no screen-local button/card/chip
 * variants. Visual rules live here so the app stays consistent: one accent, depth via the house
 * system, spacing from the 4dp grid, semantic colour only for status.
 */

/** Content-first header: big title on the page background (no heavy slab), optional back + action. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(40.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .raised(CircleShape, Depth.SMALL, DepthTheme.colors.elevated),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = DepthTheme.colors.text,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = DepthTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = DepthTheme.colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke(this)
    }
}

/**
 * Button base implementing the depth state machine: raised tone at rest, tone step on press
 * (accent darkens / neutral lifts), inset tone + no shadow when disabled.
 */
@Composable
private fun DepthButton(
    text: String,
    onClick: () -> Unit,
    minHeight: androidx.compose.ui.unit.Dp,
    fill: Color,
    pressedFill: Color,
    disabledFill: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(Radius.control)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val surfaceFill = when {
        !enabled -> disabledFill
        pressed -> pressedFill
        else -> fill
    }
    Box(
        modifier = modifier
            .heightIn(min = minHeight)
            .raised(shape, Depth.SMALL, surfaceFill)
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm + 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) contentColor else DepthTheme.colors.textMuted,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** The CTA — the one loud element per screen. Solid accent fill (no gradients), 56dp, press-scale. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    subtitle: String? = null,
    loading: Boolean = false,
) {
    val shape = RoundedCornerShape(Radius.control)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(stiffness = 600f),
        label = "cta-press",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .raised(
                shape,
                Depth.SMALL,
                when {
                    !enabled -> DepthTheme.colors.inset
                    else -> DepthTheme.colors.accent
                },
            )
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled && !loading,
                onClick = onClick,
            )
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        contentAlignment = Alignment.Center,
    ) {
        when {
            loading -> CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = DepthTheme.colors.onAccent,
            )
            subtitle != null -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DepthTheme.colors.onAccent,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = DepthTheme.colors.onAccent.copy(alpha = 0.75f),
                        maxLines = 1,
                    )
                }
            }
            else -> Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) DepthTheme.colors.onAccent else DepthTheme.colors.textMuted,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

/** Neutral secondary action: elevated tone + hairline, no accent. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    DepthButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        minHeight = 48.dp,
        fill = DepthTheme.colors.elevated,
        pressedFill = DepthTheme.colors.elevatedHover,
        disabledFill = DepthTheme.colors.inset,
        contentColor = DepthTheme.colors.text,
    )
}

/** The default container: base tone, panel radius, MEDIUM depth. Content pads itself. */
@Composable
fun DepthCard(
    modifier: Modifier = Modifier,
    fill: Color? = null,
    depth: Depth = Depth.MEDIUM,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .raised(RoundedCornerShape(Radius.panel), depth, fill ?: DepthTheme.colors.base),
        content = content,
    )
}

/** Uppercase micro-label that groups content by typography instead of by boxes. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = DepthTheme.colors.textFaint,
        modifier = modifier.padding(start = Spacing.md, top = Spacing.lg, bottom = Spacing.sm),
    )
}

/** Status pill — semantic colour ONLY (success/warning/danger/accent), soft wash not solid neon. */
@Composable
fun StatusChip(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        maxLines = 1,
        modifier = modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(Radius.pill))
            .padding(horizontal = Spacing.sm + 2.dp, vertical = 3.dp),
    )
}

/** Icon inside a contained tile — icons must stay readable over any content (never floating raw). */
@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    fill: Color? = null,
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .raised(RoundedCornerShape(Radius.row), Depth.SMALL, fill ?: DepthTheme.colors.inset),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = tint ?: DepthTheme.colors.textMuted,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Empty-state: contained icon, specific headline, one-line explanation. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Box(
            modifier = Modifier.size(64.dp).trough(CircleShape, DepthTheme.colors.inset),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = DepthTheme.colors.textFaint, modifier = Modifier.size(28.dp))
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = DepthTheme.colors.text,
            textAlign = TextAlign.Center,
        )
        Text(
            body,
            style = MaterialTheme.typography.bodySmall,
            color = DepthTheme.colors.textMuted,
            textAlign = TextAlign.Center,
        )
    }
}

/** A labelled dropdown field, restyled as a raised control (label inside, value + chevron). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MenuField(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = RoundedCornerShape(Radius.control),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = DepthTheme.colors.elevated,
                unfocusedContainerColor = DepthTheme.colors.elevated,
            ),
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** Settings group: one raised card whose rows are separated by hairlines (grouped list). */
@Composable
fun SettingsGroup(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .raised(RoundedCornerShape(Radius.panel), Depth.MEDIUM, DepthTheme.colors.base),
    ) {
        content()
    }
}

/** Hairline divider between rows of a [SettingsGroup], inset to align with row text. */
@Composable
fun SettingsDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(start = Spacing.lg)
            .fillMaxWidth()
            .height(1.dp)
            .background(DepthTheme.colors.hairline),
    )
}

/** A settings row whose trailing value opens a dropdown menu. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SettingsMenuRow(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .menuAnchor()
                .padding(horizontal = Spacing.lg, vertical = Spacing.md + 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                color = DepthTheme.colors.text,
                modifier = Modifier.weight(1f),
            )
            Text(
                selected,
                style = MaterialTheme.typography.bodyMedium.tabular(),
                color = DepthTheme.colors.textMuted,
            )
            ExposedDropdownMenuDefaults.TrailingIcon(
                expanded = expanded,
                modifier = Modifier.padding(start = Spacing.xs),
            )
        }
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** Horizontal row of selectable pills with icons (type selectors, presets). Selection optional. */
@Composable
fun <T> PillSelector(
    options: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    icon: (T) -> ImageVector,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        options.forEach { option ->
            val isSelected = option == selected
            val shape = RoundedCornerShape(Radius.control)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .raised(
                        shape,
                        Depth.SMALL,
                        if (isSelected) DepthTheme.colors.accentSoft else DepthTheme.colors.elevated,
                    )
                    .clip(shape)
                    .clickable { onSelect(option) }
                    .padding(horizontal = Spacing.sm, vertical = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    icon(option),
                    contentDescription = null,
                    tint = if (isSelected) DepthTheme.colors.accent else DepthTheme.colors.textMuted,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    label(option),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isSelected) DepthTheme.colors.accent else DepthTheme.colors.textMuted,
                    maxLines = 1,
                    modifier = Modifier.padding(start = Spacing.xs + 2.dp),
                )
            }
        }
    }
}
