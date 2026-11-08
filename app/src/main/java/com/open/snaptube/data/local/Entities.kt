package com.open.snaptube.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.open.snaptube.domain.model.EventType
import com.open.snaptube.domain.model.OutboxState

/**
 * Local copy of server data + the outbox. Room stores enums by name.
 * Changing a column = bump AppDatabase.version AND add a Migration (never destructive: the
 * outbox may contain un-sent user actions).
 */

@Entity(tableName = "item")
data class ItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val done: Boolean,
    /** Outbox event that changed this row locally and is not acknowledged yet. */
    val pendingEventId: String? = null,
)

@Entity(tableName = "outbox_event", indices = [Index("state")])
data class OutboxEventEntity(
    /** UUID generated on the phone = idempotency key on the server. */
    @PrimaryKey val id: String,
    val type: EventType,
    val itemId: String,
    val createdAt: Long,
    val state: OutboxState = OutboxState.PENDING,
    val attempts: Int = 0,
    val lastError: String? = null,
    val rejectReason: String? = null,
    val ackedAt: Long? = null,
)
