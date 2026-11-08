package com.open.snaptube.download

/** Maps raw yt-dlp stderr to something a human can act on. `technical` keeps the raw text for "Details". */
object FriendlyError {
    enum class Kind { LOGIN_REQUIRED, UNAVAILABLE, UNSUPPORTED, NETWORK, OUTDATED_ENGINE, UNKNOWN }
    data class Result(val kind: Kind, val technical: String)

    fun classify(raw: String): Result {
        val t = raw.lowercase()
        val kind = when {
            "sign in to confirm" in t || "login required" in t || "log in" in t ||
                "cookies" in t && "authentication" in t || "private" in t && "login" in t -> Kind.LOGIN_REQUIRED
            "video unavailable" in t || "private video" in t || "has been removed" in t ||
                "not available in your country" in t || "this video is private" in t -> Kind.UNAVAILABLE
            "unsupported url" in t -> Kind.UNSUPPORTED
            "unable to download webpage" in t || "no address associated" in t ||
                "timed out" in t || "network is unreachable" in t || "connection reset" in t -> Kind.NETWORK
            "http error 403" in t || "nsig" in t || "http error 429" in t ||
                "please report this issue" in t -> Kind.OUTDATED_ENGINE
            else -> Kind.UNKNOWN
        }
        return Result(kind, raw)
    }

    /**
     * Parses a stored DB error of the form `KIND|technical` (rows written before v2 store plain
     * text). The single parser for this format — the Downloads row and the notification both go
     * through here, never their own split.
     */
    fun parseStored(raw: String?): Pair<Kind?, String> {
        if (raw.isNullOrEmpty()) return null to ""
        val idx = raw.indexOf('|')
        if (idx <= 0) return null to raw
        val kind = Kind.entries.firstOrNull { it.name == raw.substring(0, idx) }
        return kind to raw.substring(idx + 1)
    }

    /** The technical part of a stored error — used where there is no UI localization (notifications). */
    fun technicalOf(raw: String?): String = parseStored(raw).second
}
