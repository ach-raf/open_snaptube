package com.open.snaptube.ui.cookies

import android.net.Uri
import android.webkit.URLUtil
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.open.snaptube.R
import com.open.snaptube.ui.components.PillSelector
import com.open.snaptube.ui.components.PrimaryButton
import com.open.snaptube.ui.theme.Spacing

private const val INSTAGRAM_LOGIN_URL = "https://www.instagram.com/accounts/login/"
private const val YOUTUBE_LOGIN_URL = "https://www.youtube.com/"

/**
 * Asks for the site to log into (free text or a preset pill) and hands a normalized https URL
 * to [onConfirm], which opens the login WebView.
 */
@Composable
fun LoginUrlDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var rawUrl by rememberSaveable { mutableStateOf("") }
    var invalid by rememberSaveable { mutableStateOf(false) }

    // a preset pill reads as selected while its URL sits in the field
    val selectedPreset = when (rawUrl) {
        INSTAGRAM_LOGIN_URL -> INSTAGRAM_LOGIN_URL
        YOUTUBE_LOGIN_URL -> YOUTUBE_LOGIN_URL
        else -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.login_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                OutlinedTextField(
                    value = rawUrl,
                    onValueChange = {
                        rawUrl = it
                        invalid = false
                    },
                    label = { Text(stringResource(R.string.login_dialog_hint)) },
                    isError = invalid,
                    supportingText = if (invalid) {
                        { Text(stringResource(R.string.login_invalid_url)) }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                PillSelector(
                    options = listOf(INSTAGRAM_LOGIN_URL, YOUTUBE_LOGIN_URL),
                    selected = selectedPreset,
                    onSelect = {
                        rawUrl = it
                        invalid = false
                    },
                    label = { presetLabel(it) },
                    icon = { presetIcon(it) },
                )
            }
        },
        confirmButton = {
            PrimaryButton(
                text = stringResource(R.string.login_dialog_open),
                onClick = {
                    val normalized = normalizeSiteUrl(rawUrl)
                    if (normalized == null) invalid = true else onConfirm(normalized)
                },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun presetLabel(url: String): String = when (url) {
    INSTAGRAM_LOGIN_URL -> stringResource(R.string.login_preset_instagram)
    YOUTUBE_LOGIN_URL -> stringResource(R.string.login_preset_youtube)
    else -> url
}

private fun presetIcon(url: String) = when (url) {
    INSTAGRAM_LOGIN_URL -> Icons.Filled.AlternateEmail
    else -> Icons.Filled.SmartDisplay
}

/** Accepts "instagram.com" and full URLs; returns an https URL, or null when invalid. */
fun normalizeSiteUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
    val host = Uri.parse(withScheme).host
    return if (URLUtil.isValidUrl(withScheme) && !host.isNullOrBlank() && host.contains('.')) withScheme else null
}
