package com.open.snaptube.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.open.snaptube.R
import com.open.snaptube.data.prefs.SettingsStore
import com.open.snaptube.ui.components.PanelFoot
import com.open.snaptube.ui.components.Panel
import com.open.snaptube.ui.components.PanelHead
import com.open.snaptube.ui.components.ConfirmDialog
import com.open.snaptube.ui.components.TextFieldDialog
import com.open.snaptube.ui.components.TopBar
import com.open.snaptube.ui.components.Pill
import com.open.snaptube.ui.components.PanelSep
import com.open.snaptube.ui.components.Segmented
import com.open.snaptube.ui.components.Toggle
import com.open.snaptube.ui.components.IconTile
import com.open.snaptube.ui.components.OIcon
import com.open.snaptube.ui.components.ProgressRing
import com.open.snaptube.ui.components.SiteGlyph
import com.open.snaptube.ui.components.UiMessenger
import com.open.snaptube.ui.theme.AppType
import com.open.snaptube.ui.theme.ThemeMode
import com.open.snaptube.ui.theme.Tokens

/**
 * Settings (v5 mockup, iOS Settings pattern): pushed full-screen page with a back button.
 * Appearance segment, engine rows (Saved to / Auto-update switch / Check now) and the
 * Accounts group driven by the saved cookies — Remove is confirm-gated.
 */
@Composable
fun SettingsScreen(
    messenger: UiMessenger,
    onBack: () -> Unit = {},
    onOpenLogin: (String?) -> Unit = {},
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmSignOut by remember { mutableStateOf<AccountUi?>(null) }
    var editFolder by remember { mutableStateOf(false) }
    var folderDraft by remember { mutableStateOf("") }

    // plain pushed page: the shared message host needs less clearance here than on the tabs
    LaunchedEffect(Unit) { messenger.bottomOffset = 40.dp }

    // engine update results surface on the shared host (mockup: "yt-dlp is up to date")
    LaunchedEffect(state.updateOutcome) {
        state.updateOutcome?.let { outcome ->
            messenger.show(
                message = when (outcome) {
                    EngineUpdateOutcome.UP_TO_DATE -> context.getString(R.string.update_up_to_date)
                    EngineUpdateOutcome.UPDATED -> context.getString(R.string.update_done)
                    EngineUpdateOutcome.FAILED -> context.getString(R.string.update_failed)
                },
                long = outcome == EngineUpdateOutcome.FAILED,
            )
            viewModel.consumeUpdateOutcome()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(title = stringResource(R.string.tab_settings), onBack = onBack)
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding(),
            ) {
                // ---- appearance ----
                PanelHead(stringResource(R.string.settings_appearance))
                Panel {
                    val light = stringResource(R.string.theme_light)
                    val dark = stringResource(R.string.theme_dark)
                    val system = stringResource(R.string.theme_system)
                    Segmented(
                        options = listOf(light, dark, system),
                        selected = when (state.themeMode) {
                            ThemeMode.LIGHT -> light
                            ThemeMode.DARK -> dark
                            ThemeMode.SYSTEM -> system
                        },
                        onSelect = { label ->
                            viewModel.setThemeMode(
                                when (label) {
                                    light -> ThemeMode.LIGHT
                                    dark -> ThemeMode.DARK
                                    else -> ThemeMode.SYSTEM
                                },
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                    )
                }

                // ---- download engine ----
                PanelHead(stringResource(R.string.settings_engine_header))
                Panel {
                    val savedFolder =
                        state.settings?.downloadFolder ?: SettingsStore.DEFAULT_DOWNLOAD_FOLDER
                    // label keeps its intrinsic width; the WEIGHT sits on the value so a long
                    // folder ellipsizes instead of crushing "Saved to" into 3 wrapped rows
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                folderDraft = savedFolder
                                editFolder = true
                            }
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IconTile(Tokens.t.accent, R.drawable.ic_os_folder)
                        Text(
                            stringResource(R.string.settings_saved_to),
                            style = AppType.body17,
                            color = Tokens.t.text,
                        )
                        Text(
                            stringResource(R.string.saved_to_value, savedFolder),
                            style = AppType.body17,
                            color = Tokens.t.text2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    PanelSep(inset = 57.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IconTile(Tokens.t.green, R.drawable.ic_os_retry)
                        Text(
                            stringResource(R.string.settings_auto_update),
                            style = AppType.body17,
                            color = Tokens.t.text,
                            modifier = Modifier.weight(1f),
                        )
                        Toggle(
                            checked = state.autoUpdate,
                            onCheckedChange = viewModel::setAutoUpdate,
                            contentLabel = stringResource(R.string.settings_auto_update),
                        )
                    }
                    PanelSep(inset = 57.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !state.updating) { viewModel.checkForUpdates() }
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IconTile(Tokens.t.gray, R.drawable.ic_os_download)
                        Text(
                            stringResource(R.string.settings_check_updates),
                            style = AppType.body17,
                            color = Tokens.t.text,
                            modifier = Modifier.weight(1f),
                        )
                        if (state.updating) {
                            ProgressRing(pct = 25, onClick = {}, size = 22.dp, cancelLabel = null)
                        } else {
                            OIcon(R.drawable.ic_os_chevron, 15.dp, tint = Tokens.t.text3)
                        }
                    }
                    PanelSep(inset = 57.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IconTile(Tokens.t.gray, R.drawable.ic_os_note)
                        Text(
                            stringResource(R.string.settings_engine_version),
                            style = AppType.body17,
                            color = Tokens.t.text,
                        )
                        Text(
                            state.ytdlpVersion.ifBlank { "…" },
                            style = AppType.body17,
                            color = Tokens.t.text2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                PanelFoot(stringResource(R.string.engine_bundled_footer))

                // ---- accounts ----
                PanelHead(stringResource(R.string.settings_accounts_header))
                Panel {
                    accounts.forEachIndexed { index, account ->
                        if (index > 0) PanelSep(inset = 64.dp)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Tokens.t.fill),
                                contentAlignment = Alignment.Center,
                            ) {
                                SiteGlyph(account.key, 21.dp, tint = Tokens.t.text)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(account.name, style = AppType.body17, color = Tokens.t.text, maxLines = 1)
                                Text(
                                    stringResource(
                                        if (account.signed) R.string.accounts_signed_in else R.string.accounts_not_signed_in,
                                    ),
                                    style = AppType.body13,
                                    color = if (account.signed) Tokens.t.success else Tokens.t.text2,
                                )
                            }
                            if (account.signed) {
                                Pill(
                                    stringResource(R.string.accounts_remove),
                                    danger = true,
                                    onClick = { confirmSignOut = account },
                                )
                            } else {
                                // Sign-in is an IMPORTANT action: the tangerine fill,
                                // in both themes (mockup: accounts group, Log in pill).
                                Pill(
                                    stringResource(R.string.accounts_log_in),
                                    solid = true,
                                    important = true,
                                    onClick = { onOpenLogin(account.key) },
                                )
                            }
                        }
                    }
                    PanelSep(inset = 0.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpenLogin(null) }
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IconTile(Tokens.t.accent, R.drawable.ic_os_plus)
                        Text(
                            stringResource(R.string.settings_log_in_another),
                            style = AppType.body17,
                            color = Tokens.t.text,
                            modifier = Modifier.weight(1f),
                        )
                        OIcon(R.drawable.ic_os_chevron, 15.dp, tint = Tokens.t.text3)
                    }
                }
                PanelFoot(stringResource(R.string.cookies_footer))

                // ---- version ----
                val versionName = remember {
                    try {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
                    } catch (e: Exception) {
                        android.util.Log.w("SettingsScreen", "could not read version name", e)
                        ""
                    }
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 26.dp, bottom = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.app_name) + " " + versionName,
                        style = AppType.body13,
                        color = Tokens.t.text3,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.version_tagline),
                        style = AppType.body13,
                        color = Tokens.t.text3,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    confirmSignOut?.let { account ->
        ConfirmDialog(
            title = stringResource(R.string.remove_cookies_title),
            message = stringResource(R.string.remove_cookies_body),
            confirmLabel = stringResource(R.string.accounts_remove),
            destructive = true,
            onConfirm = {
                viewModel.removeCookiesForHost(account.key)
                messenger.show(context.getString(R.string.cookies_removed_toast))
                confirmSignOut = null
            },
            onDismiss = { confirmSignOut = null },
        )
    }

    if (editFolder) {
        val sanitized = SettingsStore.sanitizeDownloadFolder(folderDraft)
        TextFieldDialog(
            title = stringResource(R.string.settings_saved_to),
            value = folderDraft,
            onValueChange = { folderDraft = it },
            valid = sanitized.isNotEmpty(),
            confirmLabel = stringResource(R.string.save),
            onConfirm = {
                viewModel.setDownloadFolder(folderDraft)
                editFolder = false
            },
            onDismiss = { editFolder = false },
            placeholder = stringResource(R.string.saved_to_placeholder),
            hint = if (sanitized.isEmpty()) {
                stringResource(R.string.saved_to_invalid)
            } else {
                stringResource(R.string.saved_to_resolved, "Downloads/" + sanitized)
            },
        )
    }
}
