package com.open.snaptube.domain.model

import kotlinx.serialization.Serializable

/** Domain vocabulary. Enum constant names are the wire format with the server: never rename one. */

/** Kind of user action stored in the outbox and sent to the server. Add one constant per action. */
@Serializable
enum class EventType { MARK_DONE }

/** Lifecycle of an outbox event on the phone. */
enum class OutboxState { PENDING, SENDING, ACKED, REJECTED, DISMISSED }
