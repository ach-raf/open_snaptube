package com.open.snaptube.ui.login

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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.open.snaptube.R
import com.open.snaptube.ui.components.IosFooter
import com.open.snaptube.ui.components.IosGroup
import com.open.snaptube.ui.components.IosHeader
import com.open.snaptube.ui.components.IosNavBar
import com.open.snaptube.ui.components.IosSep
import com.open.snaptube.ui.components.OIcon
import com.open.snaptube.ui.components.SiteGlyph
import com.open.snaptube.ui.theme.IosType
import com.open.snaptube.ui.theme.Tokens

/**
 * Sign-in intro (v5 mockup, iOS onboarding pattern): three feature rows, a site pick list,
 * a free-form site field — then the WebView login (LoginActivity) does the actual capture.
 * Pushed full-screen; no bottom sheets (standing user rule).
 */

private data class PickableSite(val key: String, val host: String, val name: Int, val note: Int)

private val PICKABLE = listOf(
    PickableSite("instagram", "https://www.instagram.com/", R.string.accounts_instagram, R.string.login_pick_instagram_note),
    PickableSite("youtube", "https://www.youtube.com/", R.string.accounts_youtube, R.string.login_pick_youtube_note),
)

@Composable
fun LoginIntroScreen(
    presetSite: String?,
    onBack: () -> Unit,
    onOpenWebLogin: (String) -> Unit,
) {
    val t = Tokens.t
    // rememberSaveable can only hold Bundle types — persist the KEY, derive the site object
    var selectedKey by rememberSaveable(presetSite) {
        mutableStateOf(PICKABLE.firstOrNull { it.key == presetSite }?.key ?: PICKABLE.first().key)
    }
    val selected = PICKABLE.firstOrNull { it.key == selectedKey } ?: PICKABLE.first()
    var site by rememberSaveable(presetSite) { mutableStateOf(selected.host) }

    Column(Modifier.fillMaxSize()) {
        IosNavBar(title = stringResource(R.string.login_to_site), onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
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

            IosHeader(stringResource(R.string.login_choose_site))
            IosGroup {
                PICKABLE.forEachIndexed { i, option ->
                    if (i > 0) IosSep(inset = 58.dp)
                    val isSelected = selected.key == option.key
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedKey = option.key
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
                            Text(stringResource(option.name), style = IosType.body17, color = t.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(stringResource(option.note), style = IosType.body13, color = t.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (isSelected) {
                            OIcon(R.drawable.ic_os_check, 20.dp, tint = t.accent)
                        }
                    }
                }
                IosSep(inset = 0.dp)
                // free-form site row (mockup: "Site" + right-aligned accent value)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(stringResource(R.string.login_site_label), style = IosType.body17, color = t.text)
                    Spacer(Modifier.weight(1f))
                    Box {
                        if (site.isEmpty()) {
                            Text("instagram.com", style = IosType.body17, color = t.text3)
                        }
                        BasicTextField(
                            value = site,
                            onValueChange = { site = it },
                            singleLine = true,
                            textStyle = IosType.body17.copy(color = t.accentText, textAlign = TextAlign.Right),
                            cursorBrush = SolidColor(t.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            IosFooter(stringResource(R.string.login_site_footer))

            Box(
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 22.dp)
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(t.accent)
                    .clickable {
                        val target = normalizeSite(site)
                        if (target != null) onOpenWebLogin(target)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.login_dialog_open), style = IosType.navTitle, color = t.onAccent)
            }
            Spacer(Modifier.height(26.dp))
        }
    }
}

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
            Text(stringResource(headRes), style = IosType.semibold14.copy(fontSize = 15.sp), color = t.text)
            Text(
                stringResource(bodyRes),
                style = IosType.body13.copy(lineHeight = 19.sp),
                color = t.text2,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
    }
}
