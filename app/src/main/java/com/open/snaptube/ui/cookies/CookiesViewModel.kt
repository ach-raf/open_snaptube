package com.open.snaptube.ui.cookies

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.open.snaptube.OpensnaptubeApp
import com.open.snaptube.data.local.CookieItemEntity
import com.open.snaptube.data.repo.CookiesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CookiesViewModel(private val app: OpensnaptubeApp) : ViewModel() {
    private val cookiesRepository: CookiesRepository = app.container.cookiesRepository

    val cookies: StateFlow<List<CookieItemEntity>> =
        cookiesRepository.cookies
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Imports a Netscape cookies.txt file (exported by any "cookies.txt" browser extension).
     * Lines are grouped by domain: one DB row per site so they can be toggled individually.
     */
    fun importCookieFile(fileName: String, content: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val grouped = content
                .lineSequence()
                .filter { it.isNotBlank() && !it.startsWith("#") || it.startsWith("#HttpOnly_") }
                .groupBy { line ->
                    // netscape format: domain \t flag \t path \t secure \t expiry \t name \t value
                    line.removePrefix("#HttpOnly_").substringBefore("\t")
                }

            var inserted = 0
            grouped.forEach { (domain, lines) ->
                cookiesRepository.insert(
                    CookieItemEntity(
                        url = domain,
                        content = lines.joinToString("\n"),
                        description = fileName,
                    )
                )
                inserted++
            }
            cookiesRepository.updateCookieFile()
            Log.i(TAG, "imported cookie file '$fileName': $inserted site(s) from ${content.lines().size} lines")
        }
    }

    fun setEnabled(id: Long, enabled: Boolean) = viewModelScope.launch(Dispatchers.IO) {
        cookiesRepository.changeEnabledState(id, enabled)
    }

    fun delete(item: CookieItemEntity) = viewModelScope.launch(Dispatchers.IO) {
        cookiesRepository.delete(item)
    }

    fun clearAll() = viewModelScope.launch(Dispatchers.IO) {
        cookiesRepository.deleteAll()
    }

    companion object {
        private const val TAG = "CookiesViewModel"

        val Factory = viewModelFactory {
            initializer {
                CookiesViewModel(this[APPLICATION_KEY] as OpensnaptubeApp)
            }
        }
    }
}
