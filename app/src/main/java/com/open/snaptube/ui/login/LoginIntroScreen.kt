package com.open.snaptube.ui.login

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.open.snaptube.R
import com.open.snaptube.ui.components.Toast
import com.open.snaptube.ui.components.PanelFoot
import com.open.snaptube.ui.components.Panel
import com.open.snaptube.ui.components.PanelHead
import com.open.snaptube.ui.components.TopBar
import com.open.snaptube.ui.components.PanelSep
import com.open.snaptube.ui.components.OIcon
import com.open.snaptube.ui.components.SiteGlyph
import com.open.snaptube.ui.components.rememberToastState
import com.open.snaptube.ui.theme.AppType
import com.open.snaptube.ui.theme.Tokens

/**
 * Sign-in intro (v5 mockup, iOS onboarding pattern): three feature rows, a site pick list
 * (Instagram / YouTube presets + a free-form custom-site field), then the WebView login
 * (LoginActivity) does the actual capture. Pushed full-screen; no bottom sheets (standing
 * user rule).
 *
 * UX rules encoded here (2026-11-08 fixes):
 *  - The custom-site FIELD is the single source of truth. The checkmark is derived from the
 *    field content — typing any custom domain instantly un-checks the presets. (The old
 *    sticky `selectedKey` kept Instagram/YouTube checked while typing, so the check lied
 *    about what would open.)
 *  - The content column pads for the IME (ime insets union nav bar) and auto-scrolls to the
 *    custom-site field on focus. The field used to sit under the keyboard with no way to
 *    know the column even scrolled.
 */
@Composable
fun LoginIntroScreen(
    presetSite: String?,
    onBack: () -> Unit,
    onOpenWebLogin: (String) -> Unit,
) {
    val t = Tokens.t
    val scrollState = rememberScrollState()
    val fieldFocus = remember { FocusRequester() }
    var fieldFocused by remember { mutableStateOf(false) }
    val toast = rememberToastState()
    val invalidUrlMessage = stringResource(R.string.login_invalid_url)

    // the field content IS the selection — presets prefill it, the checkmarks derive from it
    var site by rememberSaveable(presetSite) {
        mutableStateOf(PICKABLE.firstOrNull { it.key == presetSite }?.host ?: "")
    }

    // Scroll when the IME insets actually LAND (not on a timer — a fixed delay races the
    // IME animation and scrolls to a stale maxValue, leaving the field under the keyboard).
    // The effect re-fires on every inset change while the IME animates in, so the final
    // call lands on the settled viewport and brings field + open button above the keyboard.
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(fieldFocused, imeBottom) {
        if (fieldFocused && imeBottom > 0) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    fun open() {
        val target = normalizeSite(site)
        if (target == null) {
            Log.w(TAG, "invalid site input: '$site' — refusing to open the login WebView")
            toast.show(invalidUrlMessage)
        } else {
            Log.i(TAG, "opening web login for $target")
            onOpenWebLogin(target)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
        TopBar(title = stringResource(R.string.login_to_site), onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                // max of (nav bar, keyboard) instead of stacking both: while typing the
                // column shrinks to the space above the keyboard, so the field + button
                // can be scrolled above it
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            // feature rows: what signing in buys you
            Column(
                Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                FeatureRow(R.drawable.ic_os_lock, R.string.login_intro_1_head, R.string.login_intro_1_body)
                FeatureRow(R.drawable.ic_os_download, R.string.login_intro_2_head, R.string.login_intro_2_body)
                FeatureRow(R.drawable.ic_os_retry, R.string.login_intro_3_head, R.string.login_intro_3_body)
            }

            PanelHead(stringResource(R.string.login_choose_site))
            Panel {
                PICKABLE.forEachIndexed { i, option ->
                    if (i > 0) PanelSep(inset = 58.dp)
                    val isSelected = matchesPreset(site, option)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                site = option.host
                            }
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
                            SiteGlyph(option.key, 19.dp, tint = t.text)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(option.name), style = AppType.body17, color = t.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(stringResource(option.note), style = AppType.body13, color = t.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (isSelected) {
                            OIcon(R.drawable.ic_os_check, 20.dp, tint = t.accent)
                        }
                    }
                }
                PanelSep(inset = 0.dp)
                // custom-site row: the editable field doubles as the selection — it carries
                // the check whenever the field doesn't match a preset above
                val customSelected = PICKABLE.none { matchesPreset(site, it) }
                Row(
                    Modifier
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
                        SiteGlyph(CUSTOM_SITE_KEY, 19.dp, tint = t.text)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.login_pick_custom),
                            style = AppType.body17,
                            color = t.text,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { fieldFocus.requestFocus() },
                        )
                        Box {
                            if (site.isEmpty()) {
                                Text(
                                    stringResource(R.string.login_site_placeholder),
                                    style = AppType.body17,
                                    color = t.text3,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = site,
                                onValueChange = { site = it },
                                singleLine = true,
                                textStyle = AppType.body17.copy(color = t.accentText),
                                cursorBrush = SolidColor(t.accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { open() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(fieldFocus)
                                    .onFocusChanged { fieldFocused = it.isFocused },
                            )
                        }
                    }
                    if (customSelected) {
                        OIcon(R.drawable.ic_os_check, 20.dp, tint = t.accent)
                    }
                }
            }
            PanelFoot(stringResource(R.string.login_site_footer))

            Box(
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 22.dp)
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(t.accent)
                    .clickable { open() },
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.login_dialog_open), style = AppType.navTitle, color = t.onAccent)
            }
            Spacer(Modifier.height(26.dp))
        }
    }

        Toast(
            state = toast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 40.dp),
        )
    }
}

/** Host of the field stripped to what a preset matches: "https://www.instagram.com" -> "instagram.com". */
private fun fieldHost(raw: String): String =
    raw.trim()
        .removePrefix("https://")
        .removePrefix("http://")
        .removePrefix("www.")
        .trimEnd('/')

/** True when the field content is this preset (so the preset row may show its check). */
private fun matchesPreset(site: String, option: PickableSite): Boolean =
    fieldHost(site) == option.host.removePrefix("https://www.").removeSuffix("/")

/** "instagram.com" / "www.instagram.com/x" -> a loginable url; null when it's not a host. */
private fun normalizeSite(raw: String): String? {
    val cleaned = raw.trim()
        .removePrefix("https://").removePrefix("http://")
        .removePrefix("www.")
        .split("/").firstOrNull().orEmpty()
    if (cleaned.isBlank() || !cleaned.contains('.')) return null
    return "https://www." + cleaned + "/"
}

@Composable
private fun FeatureRow(iconRes: Int, headRes: Int, bodyRes: Int) {
    val t = Tokens.t
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(34.dp), contentAlignment = Alignment.TopStart) {
            OIcon(iconRes, 30.dp, tint = t.accent, modifier = Modifier.padding(top = 2.dp))
        }
        Column {
            Text(stringResource(headRes), style = AppType.semibold14.copy(fontSize = 15.sp), color = t.text)
            Text(
                stringResource(bodyRes),
                style = AppType.body13.copy(lineHeight = 19.sp),
                color = t.text2,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
    }
}

private const val TAG = "LoginIntroScreen"
private const val CUSTOM_SITE_KEY = "custom"

private data class PickableSite(val key: String, val host: String, val name: Int, val note: Int)

private val PICKABLE = listOf(
    PickableSite("instagram", "https://www.instagram.com/", R.string.accounts_instagram, R.string.login_pick_instagram_note),
    PickableSite("youtube", "https://www.youtube.com/", R.string.accounts_youtube, R.string.login_pick_youtube_note),
)
