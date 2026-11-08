package com.open.snaptube.ui.cookies

import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.open.snaptube.R
import com.open.snaptube.data.local.CookieItemEntity
import com.open.snaptube.ui.components.DepthCard
import com.open.snaptube.ui.components.EmptyState
import com.open.snaptube.ui.components.IconBadge
import com.open.snaptube.ui.components.ScreenHeader
import com.open.snaptube.ui.theme.DepthTheme
import com.open.snaptube.ui.theme.Spacing

@Composable
fun CookiesScreen(
    onOpenLogin: (String) -> Unit = {},
    viewModel: CookiesViewModel = viewModel(factory = CookiesViewModel.Factory),
) {
    val cookies by viewModel.cookies.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showLoginDialog by rememberSaveable { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val content = stream.bufferedReader().readText()
                    viewModel.importCookieFile(uri.lastPathSegment ?: "cookies.txt", content)
                } ?: error("could not open $uri")
            }.onFailure {
                Log.e("CookiesScreen", "cookie import failed", it)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(R.string.tab_cookies),
            trailing = {
                if (cookies.isNotEmpty()) {
                    TextButton(onClick = viewModel::clearAll) {
                        Text(stringResource(R.string.clear_all))
                    }
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Text(
                stringResource(R.string.cookies_hint),
                style = MaterialTheme.typography.bodySmall,
                color = DepthTheme.colors.textMuted,
                modifier = Modifier.padding(horizontal = Spacing.xs),
            )

            // the two sites people actually need logins for
            val signedIn = stringResource(R.string.accounts_signed_in)
            val notSignedIn = stringResource(R.string.accounts_not_signed_in)
            SiteCard(
                name = stringResource(R.string.accounts_youtube),
                tile = "Y",
                signedIn = cookies.any { it.url.contains("youtube.com") },
                statusSignedIn = signedIn,
                statusNotSignedIn = notSignedIn,
                onLogin = { onOpenLogin("https://www.youtube.com/") },
                onRefresh = { onOpenLogin("https://www.youtube.com/") },
            )
            SiteCard(
                name = stringResource(R.string.accounts_instagram),
                tile = "I",
                signedIn = cookies.any { it.url.contains("instagram.com") },
                statusSignedIn = signedIn,
                statusNotSignedIn = notSignedIn,
                onLogin = { onOpenLogin("https://www.instagram.com/") },
                onRefresh = { onOpenLogin("https://www.instagram.com/") },
            )

            ActionRow(
                icon = Icons.AutoMirrored.Filled.Login,
                title = stringResource(R.string.accounts_other_site),
                subtitle = stringResource(R.string.accounts_other_site_subtitle),
                onClick = { showLoginDialog = true },
            )

            com.open.snaptube.ui.components.SectionLabel(stringResource(R.string.section_advanced))
            ActionRow(
                icon = Icons.Filled.FileUpload,
                title = stringResource(R.string.import_cookies),
                subtitle = stringResource(R.string.import_cookies_subtitle),
                onClick = { importLauncher.launch(arrayOf("*/*")) },
            )

            if (cookies.isNotEmpty()) {
                com.open.snaptube.ui.components.SectionLabel(stringResource(R.string.accounts_signed_in_list))
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    cookies.forEach { item ->
                        CookieRow(
                            item = item,
                            onToggle = { viewModel.setEnabled(item.id, it) },
                            onDelete = { viewModel.delete(item) },
                        )
                    }
                }
            }
        }
    }

    if (showLoginDialog) {
        LoginUrlDialog(
            onDismiss = { showLoginDialog = false },
            onConfirm = { url ->
                showLoginDialog = false
                onOpenLogin(url)
            },
        )
    }
}

/** Brand-letter tile card for a known site: name, sign-in status, Log in / Refresh. */
@Composable
private fun SiteCard(
    name: String,
    tile: String,
    signedIn: Boolean,
    statusSignedIn: String,
    statusNotSignedIn: String,
    onLogin: () -> Unit,
    onRefresh: () -> Unit,
) {
    DepthCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.md, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(DepthTheme.colors.accentSoft, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    tile,
                    style = MaterialTheme.typography.titleMedium,
                    color = DepthTheme.colors.onAccentSoft,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleSmall,
                    color = DepthTheme.colors.text,
                )
                Text(
                    if (signedIn) statusSignedIn else statusNotSignedIn,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (signedIn) DepthTheme.colors.success else DepthTheme.colors.textFaint,
                )
            }
            androidx.compose.material3.TextButton(onClick = onRefresh) {
                androidx.compose.material3.Text(stringResource(R.string.accounts_refresh))
            }
            androidx.compose.material3.Button(onClick = onLogin) {
                androidx.compose.material3.Text(stringResource(R.string.accounts_log_in))
            }
        }
    }
}

/** One tappable action inside the grouped card: contained icon, title, quiet subtitle. */
@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        IconBadge(icon)
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = DepthTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = DepthTheme.colors.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A logged-in site: letter tile, host, optional description, enable switch, delete. */
@Composable
private fun CookieRow(
    item: CookieItemEntity,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    DepthCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.md, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(DepthTheme.colors.accentSoft, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    hostLabel(item.url).take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = DepthTheme.colors.onAccentSoft,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    hostLabel(item.url),
                    style = MaterialTheme.typography.titleSmall,
                    color = DepthTheme.colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.description.isNotBlank()) {
                    Text(
                        item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = DepthTheme.colors.textFaint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Switch(checked = item.enabled, onCheckedChange = onToggle)
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.delete),
                    tint = DepthTheme.colors.textFaint,
                )
            }
        }
    }
}

/** "https://www.instagram.com/x" -> "instagram.com" for the row title / letter tile. */
private fun hostLabel(url: String): String =
    url.removePrefix("https://").removePrefix("http://").substringBefore('/').removePrefix("www.")
