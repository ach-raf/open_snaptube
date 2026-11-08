package com.open.snaptube.data.remote

import com.open.snaptube.domain.model.EventType
import kotlinx.serialization.Serializable

/** Wire format. Keep in sync with docs/API.md — that file is the contract with the backend team. */

@Serializable
data class LoginRequest(val login: String, val pin: String)

@Serializable
data class LoginResponse(val token: String, val user: UserDto)

@Serializable
data class UserDto(val id: String, val name: String)

@Serializable
data class ItemDto(val id: String, val title: String, val done: Boolean)

@Serializable
data class EventDto(
    /** Phone-generated UUID: re-sending the same id must return the same result (idempotent). */
    val id: String,
    val type: EventType,
    val itemId: String,
    val createdAt: Long,
)

@Serializable
enum class EventResult { ACCEPTED, REJECTED }

@Serializable
data class EventResultDto(
    val eventId: String,
    val result: EventResult,
    /** Human-readable reason when REJECTED, shown as-is to the user. */
    val reason: String? = null,
)
