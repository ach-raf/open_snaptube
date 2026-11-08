package com.open.snaptube.ui.components

import android.content.Context
import android.util.Log
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.open.snaptube.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Removal-undo window: the row a user just removed is held out of the lists for [windowMs]
 * before the delete is committed. Undo = simply never commit — the row never left the DB,
 * so nothing is ever "restored".
 *
 * Rule: opening a window while one is open COMMITS the previous row immediately. The user
 * has moved on and a second removal must respond instantly — the original bug was a second
 * removal queueing behind the first window's 4s snackbar, looking stuck, then having its
 * pending id clobbered when the first window settled.
 *
 * Pure Kotlin (no Compose, no Android imports) so the semantics are JVM-testable;
 * events are surfaced through [onEvent] for logging.
 */
class RemovalUndoWindow(
    private val scope: CoroutineScope,
    private val onDelete: (Long) -> Unit,
    private val windowMs: Long = 4_000,
    private val onEvent: (String) -> Unit = {},
) {
    private val _pending = MutableStateFlow<Long?>(null)

    /** The row currently hidden from the lists during its undo window; null = nothing pending. */
    val pending: StateFlow<Long?> = _pending.asStateFlow()

    private var timer: Job? = null

    /** Opens the undo window for [id]; whatever window was still open commits immediately. */
    fun begin(id: Long) {
        timer?.cancel()
        _pending.value?.let { previous ->
            if (previous != id) commit(previous, "displaced by $id")
        }
        _pending.value = id
        timer = scope.launch {
            delay(windowMs)
            commit(id, "window elapsed")
        }
        onEvent("begin($id), window=${windowMs}ms")
    }

    /** Undo tapped: keep the row (it was never deleted) and close the window. */
    fun undo() {
        val id = _pending.value ?: return
        timer?.cancel()
        _pending.value = null
        onEvent("undo($id): row kept, nothing deleted")
    }

    private fun commit(id: Long, why: String) {
        if (_pending.value == id) _pending.value = null
        onEvent("commit($id): $why")
        onDelete(id)
    }
}

/**
 * The app's ONE transient-message surface + removal-undo host, on the stock Material3
 * [SnackbarHostState] (already correct at queueing/timing/dismissal — the app was simply
 * fighting it with per-screen state).
 *
 * A singleton (created in AppContainer), NOT screen state: screen-owned snackbar/toast
 * state was the root cause of stuck "Removed | Undo" bars and resurrecting rows — any
 * screen leaving composition (tab switch, rotation; MainActivity is not orientation-locked)
 * cancelled the pending delete and orphaned the bar. Here the undo window and its commit
 * timer run on the app scope and the host state is shared, so every screen renders the
 * same single bar through [AppSnackbarHost] in AppNavHost, and a commit survives anything
 * short of process death (in which case the row was never deleted and just comes back —
 * benign).
 */
class UiMessenger(
    private val scope: CoroutineScope,
    private val appContext: Context,
    onDelete: (Long) -> Unit,
) {
    val removals = RemovalUndoWindow(
        scope = scope,
        onDelete = onDelete,
        onEvent = { Log.d(TAG, "undo-window: $it") },
    )

    /** The one host for the whole app — AppNavHost renders exactly one AppSnackbarHost from it. */
    val hostState = SnackbarHostState()

    /** Clearance above the screen's own bottom chrome (dock + bar vs plain page). */
    var bottomOffset by mutableStateOf(150.dp)

    /** The id hidden from the lists during its undo window; null = nothing pending. */
    val pendingRemove: StateFlow<Long?> = removals.pending

    /** Starts the removal+undo window for a download row (same repository mutation as before). */
    fun removeWithUndo(id: Long) {
        // End the current visual instantly so the new bar is never queued behind the previous
        // Indefinite undo bar — the m3 queue would otherwise wait out that whole window.
        hostState.currentSnackbarData?.dismiss()
        removals.begin(id)
        Log.d(TAG, "removeWithUndo($id), pending=${removals.pending.value}")
    }

    /** Undo tapped — the row was never deleted; it just reappears. */
    fun undo() {
        removals.undo()
        Log.d(TAG, "undo(), pending=${removals.pending.value}")
    }

    /**
     * Drives the "Removed | Undo" bar; called from AppNavHost's LaunchedEffect(pendingRemove).
     * Indefinite because the window's real clock is the RemovalUndoWindow timer — the bar is
     * the visual, not the source of truth, so it survives re-composition (rotation/tab switch).
     */
    suspend fun awaitUndoBar(): SnackbarResult = hostState.showSnackbar(
        message = appContext.getString(R.string.removed),
        actionLabel = appContext.getString(R.string.undo),
        duration = SnackbarDuration.Indefinite,
    )

    /** Plain transient message (the old hand-rolled Toast, now on the shared m3 host). */
    fun show(message: String, long: Boolean = false) {
        val current = hostState.currentSnackbarData
        if (current?.visuals?.message == message) {
            Log.d(TAG, "show(): identical message already on screen, skipped")
            return
        }
        // A plain message REPLACES a plain message instantly (the old toast's one good trait);
        // it never displaces the undo bar — that one waits for the window to close (the m3
        // queue still delivers it, worst case after 4s).
        if (current != null && current.visuals.actionLabel == null) current.dismiss()
        Log.d(TAG, "show(\"$message\", long=$long)")
        scope.launch {
            hostState.showSnackbar(
                message = message,
                duration = if (long) SnackbarDuration.Long else SnackbarDuration.Short,
            )
        }
    }

    private companion object {
        const val TAG = "UiMessenger"
    }
}
