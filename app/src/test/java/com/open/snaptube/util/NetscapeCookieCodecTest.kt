package com.open.snaptube.util

import org.junit.Assert.assertEquals
import org.junit.Test

class NetscapeCookieCodecTest {

    @Test
    fun `webKit timestamp converts to unix epoch`() {
        // 2026-01-01T00:00:00Z = unix 1767225600 = webkit (1767225600 + 11644473600) * 1e6 µs
        val webkitMicros = (1_767_225_600L + 11_644_473_600L) * 1_000_000L
        assertEquals(1_767_225_600L, NetscapeCookieCodec.chromiumExpiresToUnixEpoch(webkitMicros))
    }

    @Test
    fun `session cookies keep zero expiry`() {
        assertEquals(0L, NetscapeCookieCodec.chromiumExpiresToUnixEpoch(0L))
        assertEquals(0L, NetscapeCookieCodec.chromiumExpiresToUnixEpoch(-5L))
    }

    @Test
    fun `domain cookies include subdomains`() {
        val line = NetscapeCookieCodec.toNetscapeLine(".youtube.com", "/", true, 1_767_225_600L, "SID", "abc")
        assertEquals(".youtube.com\tTRUE\t/\tTRUE\t1767225600\tSID\tabc", line)
    }

    @Test
    fun `host-only cookies exclude subdomains`() {
        val line = NetscapeCookieCodec.toNetscapeLine("example.com", "/app", false, 0L, "k", "v")
        assertEquals("example.com\tFALSE\t/app\tFALSE\t0\tk\tv", line)
    }

    @Test
    fun `blank path falls back to root`() {
        val line = NetscapeCookieCodec.toNetscapeLine(".example.com", "", false, 0L, "k", "v")
        // leading dot in hostKey still means includeSubdomains=TRUE, independent of path
        assertEquals(".example.com\tTRUE\t/\tFALSE\t0\tk\tv", line)
    }
}
