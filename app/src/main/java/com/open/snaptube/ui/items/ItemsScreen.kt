package com.open.snaptube.ui.items

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.open.snaptube.R
import com.open.snaptube.ui.components.AppTopBar
import com.open.snaptube.ui.components.PrimaryButton
import com.open.snaptube.ui.components.StatusChip
import com.open.snaptube.ui.theme.AppColors
import com.open.snaptube.ui.theme.AppTheme

/** REFERENCE list screen. Pattern: wrapper collects state → stateless Content with @Preview. */
@Composable
fun ItemsScreen(
    userName: String,
    onOpenItem: (String) -> Unit,
    vm: ItemsViewModel = viewModel(factory = ItemsViewModel.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    ItemsContent(state, userName, onOpenItem, vm::markDone, { vm.refresh() }, { vm.logout() })
}

@Composable
private fun ItemsContent(
    state: ItemsViewModel.UiState,
    userName: String,
    onOpenItem: (String) -> Unit,
    onMarkDone: (String) -> Unit,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(AppColors.Background)) {
        AppTopBar(
            title = stringResource(R.string.items_title),
            subtitle = userName,
            chip = {
                if (state.online) StatusChip(stringResource(R.string.chip_up_to_date), AppColors.Success)
                else StatusChip(stringResource(R.string.chip_offline), AppColors.Warning)
            },
        )
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { state.message?.let { Text(stringResource(it), color = AppColors.Danger, modifier = Modifier.padding(top = 12.dp)) } }
            items(state.items, key = { it.id }) { item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = AppColors.Surface),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenItem(item.id) },
                ) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            val status = when {
                                item.pending -> stringResource(R.string.items_status_pending)
                                item.done -> stringResource(R.string.items_status_done)
                                else -> item.id
                            }
                            Text(status, fontSize = 13.sp, color = if (item.pending) AppColors.Warning else AppColors.TextMuted)
                        }
                        if (item.canMarkDone) {
                            PrimaryButton(stringResource(R.string.items_mark_done), { onMarkDone(item.id) }, color = AppColors.Success)
                        }
                    }
                }
            }
            item {
                FilledTonalButton(onClick = onRefresh, enabled = !state.refreshing, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(stringResource(R.string.items_refresh))
                }
                OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(stringResource(R.string.items_logout))
                }
            }
        }
    }
}

@Preview
@Composable
private fun ItemsPreview() = AppTheme {
    ItemsContent(
        ItemsViewModel.UiState(
            items = listOf(
                ItemsViewModel.ItemUi("A-001", "First item", done = false, pending = false, canMarkDone = true),
                ItemsViewModel.ItemUi("A-002", "Second item", done = true, pending = true, canMarkDone = false),
            ),
        ),
        "User 1", {}, {}, {}, {},
    )
}
