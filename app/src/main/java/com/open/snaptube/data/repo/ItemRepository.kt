package com.open.snaptube.data.repo

import androidx.room.withTransaction
import com.open.snaptube.data.local.AppDatabase
import com.open.snaptube.data.local.ItemEntity
import com.open.snaptube.data.local.OutboxEventEntity
import com.open.snaptube.data.remote.Api
import com.open.snaptube.domain.model.EventType
import com.open.snaptube.domain.rules.Rules
import com.open.snaptube.sync.SyncScheduler
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * THE OUTBOX PATTERN (copy it for every user action):
 * one Room transaction = insert an outbox row + update the local row (pendingEventId set),
 * then SyncScheduler.requestSync(). The UI never waits for the network to record an action.
 */
class ItemRepository(
    private val api: Api,
    private val db: AppDatabase,
    private val syncScheduler: SyncScheduler,
) {
    class ActionRefused(message: String) : Exception(message)

    fun observeItems(): Flow<List<ItemEntity>> = db.itemDao().observeAll()

    /** Throws IOException when offline — callers show a message and keep the local data. */
    suspend fun refresh() {
        val remote = api.items()
        db.withTransaction {
            db.itemDao().deleteSynced()
            val pending = remote.filter { db.itemDao().get(it.id)?.pendingEventId != null }.map { it.id }.toSet()
            db.itemDao().upsert(
                remote.filter { it.id !in pending }.map { ItemEntity(it.id, it.title, it.done) },
            )
        }
    }

    suspend fun markDone(itemId: String): String {
        val id = UUID.randomUUID().toString()
        db.withTransaction {
            val item = db.itemDao().get(itemId) ?: throw ActionRefused("Unknown item $itemId")
            if (!Rules.canMarkDone(item.done, item.pendingEventId != null)) throw ActionRefused("Already done")
            db.outboxDao().insert(
                OutboxEventEntity(id = id, type = EventType.MARK_DONE, itemId = itemId, createdAt = System.currentTimeMillis()),
            )
            db.itemDao().upsert(listOf(item.copy(done = true, pendingEventId = id)))
        }
        syncScheduler.requestSync()
        return id
    }
}
