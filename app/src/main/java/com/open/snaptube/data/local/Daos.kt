package com.open.snaptube.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.open.snaptube.domain.model.OutboxState
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {
    @Query("SELECT * FROM item ORDER BY id")
    fun observeAll(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM item WHERE id = :id")
    suspend fun get(id: String): ItemEntity?

    @Upsert
    suspend fun upsert(items: List<ItemEntity>)

    /** Refresh replaces server data but never rows with an un-sent local change. */
    @Query("DELETE FROM item WHERE pendingEventId IS NULL")
    suspend fun deleteSynced()

    @Query("UPDATE item SET pendingEventId = NULL WHERE pendingEventId = :eventId")
    suspend fun clearPending(eventId: String)
}

@Dao
interface OutboxDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(event: OutboxEventEntity)

    @Query("SELECT * FROM outbox_event WHERE state = 'PENDING' OR state = 'SENDING' ORDER BY createdAt")
    suspend fun pendingOldestFirst(): List<OutboxEventEntity>

    @Query("SELECT COUNT(*) FROM outbox_event WHERE state = 'PENDING' OR state = 'SENDING'")
    suspend fun countPending(): Int

    @Query("SELECT COUNT(*) FROM outbox_event WHERE state = 'PENDING' OR state = 'SENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM outbox_event WHERE state IN (:states) ORDER BY createdAt DESC")
    fun observeByState(states: List<OutboxState>): Flow<List<OutboxEventEntity>>

    @Query("UPDATE outbox_event SET state = :state, attempts = attempts + 1, lastError = :error WHERE id = :id")
    suspend fun markAttempt(id: String, state: OutboxState, error: String?)

    @Query("UPDATE outbox_event SET state = 'ACKED', ackedAt = :at, lastError = NULL WHERE id = :id")
    suspend fun markAcked(id: String, at: Long)

    @Query("UPDATE outbox_event SET state = 'REJECTED', rejectReason = :reason WHERE id = :id")
    suspend fun markRejected(id: String, reason: String)

    @Query("UPDATE outbox_event SET state = 'DISMISSED' WHERE id = :id")
    suspend fun dismiss(id: String)
}
