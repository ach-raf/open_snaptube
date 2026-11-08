package com.open.snaptube.data.repo

import android.util.Log
import com.open.snaptube.data.local.AppDatabase
import com.open.snaptube.data.local.OutboxEventEntity
import com.open.snaptube.data.remote.Api
import com.open.snaptube.data.remote.EventDto
import com.open.snaptube.data.remote.EventResult
import com.open.snaptube.domain.model.OutboxState
import kotlinx.coroutines.flow.Flow
import retrofit2.HttpException
import java.io.IOException

/**
 * Uploads the outbox oldest-first. Called by SyncWorker. An action (and any file it owns) is
 * deleted from the phone ONLY after the server acknowledged it.
 */
class SyncRepository(
    private val api: Api,
    private val db: AppDatabase,
) {
    sealed interface Outcome {
        data object Done : Outcome
        /** Network down or 5xx → WorkManager retries with backoff. */
        data object Retry : Outcome
        /** 401 → user must sign in again. */
        data object AuthExpired : Outcome
    }

    fun observePendingCount(): Flow<Int> = db.outboxDao().observePendingCount()
    fun observeOutbox(states: List<OutboxState>): Flow<List<OutboxEventEntity>> = db.outboxDao().observeByState(states)
    suspend fun dismissRejected(id: String) = db.outboxDao().dismiss(id)

    suspend fun syncOnce(): Outcome {
        for (event in db.outboxDao().pendingOldestFirst()) {
            val outcome = send(event)
            if (outcome != Outcome.Done) return outcome
        }
        return Outcome.Done
    }

    private suspend fun send(event: OutboxEventEntity): Outcome {
        db.outboxDao().markAttempt(event.id, OutboxState.SENDING, null)
        return try {
            val result = api.sendEvent(EventDto(event.id, event.type, event.itemId, event.createdAt))
            if (result.result == EventResult.ACCEPTED) {
                db.outboxDao().markAcked(event.id, System.currentTimeMillis())
            } else {
                db.outboxDao().markRejected(event.id, result.reason ?: "Rejected by the server")
                Log.w(TAG, "event ${event.id} rejected: ${result.reason}")
            }
            db.itemDao().clearPending(event.id)
            Outcome.Done
        } catch (e: IOException) {
            db.outboxDao().markAttempt(event.id, OutboxState.PENDING, e.message)
            Outcome.Retry
        } catch (e: HttpException) {
            db.outboxDao().markAttempt(event.id, OutboxState.PENDING, "HTTP ${e.code()}")
            if (e.code() == 401) Outcome.AuthExpired else Outcome.Retry
        }
    }

    private companion object {
        const val TAG = "SyncRepository"
    }
}
