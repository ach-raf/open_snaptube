package com.open.snaptube.util

/**
 * Extracts the first http(s) URL from a shared text blob (browsers append page titles,
 * shares from some apps add junk around the link).
 */
fun String.extractUrl(): String? {
    val regex = Regex("""https?://\S+""")
    return regex.find(this)?.value?.trimEnd(',', ')', ']', '>')
}
