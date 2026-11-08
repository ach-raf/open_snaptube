package com.open.snaptube.engine.packages

/**
 * JavaScript runtime required by recent yt-dlp versions for YouTube extraction.
 * Bundled only for arm64-v8a and x86_64; on other ABIs yt-dlp runs without a JS runtime
 * (YouTube extraction may fail there).
 */
object Deno : PackageBase() {
    override val executableName: String get() = "deno"
    override val packageFolderName: String get() = "deno"
    override val bundledZipName: String get() = "libdeno.zip.so"
    override val bundledVersion: String get() = "v2.7.7"
}
