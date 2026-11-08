package com.open.snaptube.ui.items

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.open.snaptube.R
import com.open.snaptube.data.local.ItemEntity
import com.open.snaptube.data.repo.AuthRepository
import com.open.snaptube.data.repo.ItemRepository
import com.open.snaptube.domain.rules.Rules
import com.open.snaptube.ui.container
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * REFERENCE for an offline-first list: Room Flow (source of truth) combined with transient UI
 * state; refresh is best-effort; user actions go through the repository outbox.
 */
class ItemsViewModel(
    private val items: ItemRepository,
    private val auth: AuthRepository,
    private val online: StateFlow<Boolean>,
) : ViewModel() {

    data class ItemUi(val id: String, val title: String, val done: Boolean, val pending: Boolean, val canMarkDone: Boolean)

    data class UiState(
        val items: List<ItemUi> = emptyList(),
        val online: Boolean = true,
        val refreshing: Boolean = false,
        @param:StringRes val message: Int? = null,
    )

    private val transient = MutableStateFlow(UiState())

    val state: StateFlow<UiState> = combine(transient, items.observeItems(), online) { t, list, isOnline ->
        t.copy(items = list.map { it.toUi() }, online = isOnline)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        transient.update { it.copy(refreshing = true, message = null) }
        val msg = try { items.refresh(); null } catch (e: IOException) { R.string.items_offline }
        transient.update { it.copy(refreshing = false, message = msg) }
    }

    fun markDone(id: String) = viewModelScope.launch {
        runCatching { items.markDone(id) }
    }

    fun logout() = viewModelScope.launch { auth.logout() }

    private fun ItemEntity.toUi() = ItemUi(
        id = id,
        title = title,
        done = done,
        pending = pendingEventId != null,
        canMarkDone = Rules.canMarkDone(done, pendingEventId != null),
    )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = container()
                ItemsViewModel(c.itemRepository, c.authRepository, c.connectivity.online)
            }
        }
    }
}
