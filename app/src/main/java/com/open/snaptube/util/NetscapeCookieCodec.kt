package com.open.snaptube.util

/**
 * Pure Netscape cookies.txt encoding helpers (used by the WebView cookie login harvest).
 * Format: domain \t includeSubdomains \t path \t secure \t expiry \t name \t value.
 */
object NetscapeCookieCodec {

    /** Chromium/WebKit timestamps are microseconds since 1601-01-01 UTC (Unix is seconds since 1970). */
    private const val WEBKIT_EPOCH_OFFSET_SECONDS = 11_644_473_600L

    /** Converts Chromium expires_utc to Unix epoch seconds; 0/negative (session cookie) stays 0. */
    fun chromiumExpiresToUnixEpoch(expiresUtcMicros: Long): Long {
        if (expiresUtcMicros <= 0L) return 0L
        return expiresUtcMicros / 1_000_000L - WEBKIT_EPOCH_OFFSET_SECONDS
    }

    /**
     * Builds one Netscape line. In Chromium, a host_key starting with '.' marks a domain cookie
     * (valid for subdomains) — the includeSubdomains flag is derived from that, matching what
     * real browsers export.
     */
    fun toNetscapeLine(
        hostKey: String,
        path: String,
        secure: Boolean,
        expiresUnix: Long,
        name: String,
        value: String,
    ): String =
        listOf(
            hostKey,
            hostKey.startsWith(".").toString().uppercase(),
            path.ifBlank { "/" },
            secure.toString().uppercase(),
            expiresUnix.toString(),
            name,
            value,
        ).joinToString("\t")
}
