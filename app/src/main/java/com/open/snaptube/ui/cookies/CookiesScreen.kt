package com.open.snaptube.ui.cookies

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.open.snaptube.R
import com.open.snaptube.ui.components.AppTopBar

@Composable
fun CookiesScreen(onOpenLogin: (String) -> Unit = {}, viewModel: CookiesViewModel = viewModel(factory = CookiesViewModel.Factory)) {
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
                android.util.Log.e("CookiesScreen", "cookie import failed", it)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AppTopBar(
            title = stringResource(R.string.tab_cookies),
            chip = {
                if (cookies.isNotEmpty()) {
                    TextButton(onClick = viewModel::clearAll) {
                        Text(stringResource(R.string.clear_all))
                    }
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.cookies_hint),
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = { importLauncher.launch(arrayOf("*/*")) }) {
                Text(stringResource(R.string.import_cookies))
            }
            Button(onClick = { showLoginDialog = true }) {
                Text(stringResource(R.string.login_to_site))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(cookies, key = { it.id }) { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 8.dp),
                        ) {
                            Text(item.url, style = MaterialTheme.typography.titleSmall)
                            if (item.description.isNotBlank()) {
                                Text(
                                    item.description,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                        Switch(
                            checked = item.enabled,
                            onCheckedChange = { viewModel.setEnabled(item.id, it) },
                        )
                        IconButton(onClick = { viewModel.delete(item) }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                        }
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
