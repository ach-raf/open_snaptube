package com.open.snaptube.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/**
 * Backend contract — see docs/API.md. Two implementations:
 *  - Retrofit (real server), built in NetworkModule
 *  - FakeApi (debug builds, demo data from assets/demo, no server)
 * Errors: HTTP 401 → session expired, IOException → offline (retry later).
 * For photo uploads use @Multipart with an "event" JSON part + a file part (references/patterns.md).
 */
interface Api {
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @GET("items")
    suspend fun items(): List<ItemDto>

    @POST("events")
    suspend fun sendEvent(@Body event: EventDto): EventResultDto
}
