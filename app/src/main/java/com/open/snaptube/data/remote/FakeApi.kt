package com.open.snaptube.data.remote

import android.content.Context
import kotlinx.coroutines.delay
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response

/**
 * In-memory server for debug builds (BuildConfig.USE_FAKE_API). Data: assets/demo.
 * Logins: any login with PIN "1234". Simulates the server rules (idempotency, rejections) so the
 * whole app — including the outbox — is testable with no backend.
 * Toggle [offline] to simulate a network failure (throws IOException like the real thing).
 */
class FakeApi(private val context: Context) : Api {
    var offline = false
    private var items: MutableList<ItemDto>? = null
    private val results = mutableMapOf<String, EventResultDto>()

    private fun data(): MutableList<ItemDto> = items ?: run {
        val text = context.assets.open("demo/items.json").bufferedReader().use { it.readText() }
        NetworkModule.json.decodeFromString<List<ItemDto>>(text).toMutableList().also { items = it }
    }

    private suspend fun network() {
        delay(300)
        if (offline) throw java.io.IOException("Fake offline")
    }

    override suspend fun login(body: LoginRequest): LoginResponse {
        network()
        if (body.pin != "1234") throw HttpException(Response.error<Any>(401, "".toResponseBody()))
        return LoginResponse(token = "fake-token", user = UserDto(body.login, "User ${body.login}"))
    }

    override suspend fun items(): List<ItemDto> {
        network()
        return data().toList()
    }

    override suspend fun sendEvent(event: EventDto): EventResultDto {
        network()
        results[event.id]?.let { return it } // idempotent
        val list = data()
        val index = list.indexOfFirst { it.id == event.itemId }
        val result = when {
            index < 0 -> EventResultDto(event.id, EventResult.REJECTED, "Unknown item ${event.itemId}")
            list[index].done -> EventResultDto(event.id, EventResult.REJECTED, "Item ${event.itemId} is already done")
            else -> {
                list[index] = list[index].copy(done = true)
                EventResultDto(event.id, EventResult.ACCEPTED)
            }
        }
        results[event.id] = result
        return result
    }
}
