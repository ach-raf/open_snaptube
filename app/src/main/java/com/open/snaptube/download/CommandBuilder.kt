package com.open.snaptube.download

import com.open.snaptube.data.local.DownloadItemEntity
import com.open.snaptube.engine.models.YTDLRequest
import com.open.snaptube.domain.model.DownloadType
import java.util.Locale

/**
 * Builds yt-dlp requests for a download item. Pure functions on purpose:
 * the format-selection rules have JVM unit tests (CommandBuilderTest).
 *
 * Unlike YTDLnis this builder treats images as first-class downloads: no format
 * selection (so the generic extractor's single image format wins), no audio/video
 * post-processing that would fail on a still image.
 */
object CommandBuilder {

    /** Output template shared by all single-item downloads. */
    const val OUTPUT_TEMPLATE = "%(uploader,channel,uploader_id|).30B - %(title).170B.%(ext)s"
    /** Galleries go into a subfolder with a numbered prefix per entry. */
    const val GALLERY_OUTPUT_TEMPLATE = "%(playlist_title,title).100B/%(playlist_index)s - %(title).100B.%(ext)s"

    val VIDEO_QUALITIES = listOf("best", "1080", "720", "480")
    val AUDIO_FORMATS = listOf("m4a", "mp3", "opus")
    val AUDIO_BITRATES = listOf("best", "320", "192", "128")
    val VIDEO_CONTAINERS = listOf("mp4", "mkv", "webm")

    private val IMAGE_EXT_REGEX = Regex("""\.(jpe?g|png|webp|gif|avif|bmp|tiff?)([?#].*)?$""", RegexOption.IGNORE_CASE)

    /** Post/reel/tv permalinks — the only Instagram URLs whose images the shim applies to. */
    private val INSTAGRAM_POST_URL_REGEX = Regex(
        """^https?://(?:www\.|m\.)?instagram\.com/(?:p|reel|tv)/[A-Za-z0-9_-]+""",
        RegexOption.IGNORE_CASE,
    )

    /** Best-effort type detection from the URL shape; the user can always override in the UI. */
    fun detectType(url: String): DownloadType = when {
        IMAGE_EXT_REGEX.containsMatchIn(url) -> DownloadType.IMAGE
        else -> DownloadType.VIDEO
    }

    /** Instagram post permalinks: their image posts have no yt-dlp formats at all (wontfix
     *  upstream), so IMAGE/GALLERY downloads run through the thumbnail shim instead. */
    fun isInstagramPostUrl(url: String): Boolean = INSTAGRAM_POST_URL_REGEX.containsMatchIn(url.trim())

    /**
     * True when the item must go through the Instagram image shim: yt-dlp refuses image posts
     * ("There is no video in this post"; maintainer-ruled wontfix), the full-resolution image is
     * only exposed as the post thumbnail. Such runs ALWAYS exit non-zero even when every file
     * was written — DownloadWorker tolerates that for exactly this route.
     */
    fun usesImageShim(item: DownloadItemEntity): Boolean =
        isInstagramPostUrl(item.url) && (item.type == DownloadType.IMAGE || item.type == DownloadType.GALLERY)

    /**
     * Auto-resolves the download type from preview metadata. Galleries (playlist with entries)
     * become GALLERY; an Instagram post whose preview exposed no video formats is an image
     * post (the extractor refuses images as formats, wontfix upstream) and becomes IMAGE, so
     * it runs the thumbnail shim instead of a guaranteed-to-fail video format selector.
     */
    fun resolveAutoType(url: String, current: DownloadType, isGallery: Boolean, hasVideoFormats: Boolean): DownloadType = when {
        isGallery -> DownloadType.GALLERY
        current == DownloadType.VIDEO && isInstagramPostUrl(url) && !hasVideoFormats -> DownloadType.IMAGE
        else -> current
    }

    fun buildRequest(
        item: DownloadItemEntity,
        downloadDir: String,
        cookieFile: String?,
    ): YTDLRequest {
        val request = if (item.url.endsWith(".txt")) {
            // batch file support, same as YTDLnis
            YTDLRequest(emptyList()).apply { addOption("-a", item.url) }
        } else {
            YTDLRequest(item.url)
        }

        request.addOption("--newline")
        request.addOption("--no-mtime")
        request.addOption("--restrict-filenames")
        request.addOption("-P", downloadDir)
        request.addOption("--no-quiet")
        request.addOption("--no-simulate")
        // filepath of each finished file, printed after the move - the worker parses this
        request.addOption("--print", "after_move:'%(filepath,_filename)s'")
        // real title, printed before the download starts - the worker turns this into the row title
        request.addOption("--print", "before_dl:TITLE=%(title)s")

        if (!cookieFile.isNullOrBlank()) {
            request.addOption("--cookies", cookieFile)
        }

        when (item.type) {
            DownloadType.VIDEO -> buildVideo(request, item)
            DownloadType.AUDIO -> buildAudio(request, item)
            DownloadType.IMAGE -> buildImage(request, isInstagramPostUrl(item.url))
            DownloadType.GALLERY -> buildGallery(request, item, isInstagramPostUrl(item.url))
        }

        return request
    }

    private fun buildVideo(request: YTDLRequest, item: DownloadItemEntity) {
        val cap = item.quality.takeIf { it != "best" }?.toIntOrNull()
        val selector = if (cap != null) {
            "bv*[height<=$cap]+ba/bv*+ba/b"
        } else {
            "bv*+ba/bv*+ba/b"
        }
        request.addOption("-f", selector)
        request.addOption("-S", "res,ext:mp4:m4a")

        val container = item.container.ifBlank { "mp4" }
        request.addOption("--merge-output-format", container)
        request.addOption("--embed-metadata")
        if (container == "mp4" || container == "mkv") {
            request.addOption("--embed-thumbnail")
            request.addOption("--convert-thumbnails", "jpg")
        }
        request.addOption("-o", OUTPUT_TEMPLATE)
    }

    private fun buildAudio(request: YTDLRequest, item: DownloadItemEntity) {
        request.addOption("-f", "ba/b")
        request.addOption("-x")
        val format = item.container.ifBlank { "m4a" }
        request.addOption("--audio-format", format)
        if (item.bitrate.isNotBlank() && item.bitrate != "best") {
            request.addOption("--audio-quality", "${item.bitrate}K")
        }
        request.addOption("--embed-metadata")
        request.addOption("--embed-thumbnail")
        request.addOption("--convert-thumbnails", "jpg")
        request.addOption("-S", "abr")
        request.addOption("-o", OUTPUT_TEMPLATE)
    }

    private fun buildImage(request: YTDLRequest, isInstagramPost: Boolean) {
        // No format selection: the generic extractor exposes the image as the only format,
        // any -f bv/ba style selector would either miss it or degrade the fallback chain.
        // No metadata/thumbnail post-processing: images ARE the thumbnail.
        request.addOption("--no-playlist")
        if (isInstagramPost) addInstagramImageShimArgs(request)
        request.addOption("-o", OUTPUT_TEMPLATE)
    }

    private fun buildGallery(request: YTDLRequest, item: DownloadItemEntity, isInstagramPost: Boolean) {
        // playlists must be allowed, otherwise only the first image of a gallery is grabbed
        request.addOption("--yes-playlist")
        // per-item selection from the gallery picker (empty = every entry)
        playlistItemsSpec(item.selectedItems)?.let { request.addOption("--playlist-items", it) }
        if (isInstagramPost) addInstagramImageShimArgs(request)
        request.addOption("-o", GALLERY_OUTPUT_TEMPLATE)
    }

    /**
     * Compresses sorted 1-based gallery positions into a yt-dlp --playlist-items spec
     * ("1,3-5"). Returns null for an empty selection (= download everything) or when
     * nothing survives filtering.
     */
    fun playlistItemsSpec(selected: List<Int>): String? {
        val positions = selected.filter { it > 0 }.distinct().sorted()
        if (positions.isEmpty()) return null
        val parts = ArrayList<String>()
        var start = positions.first()
        var prev = start
        for (p in positions.drop(1)) {
            if (p == prev + 1) {
                prev = p
                continue
            }
            parts += if (start == prev) "$start" else "$start-$prev"
            start = p
            prev = p
        }
        parts += if (start == prev) "$start" else "$start-$prev"
        return parts.joinToString(",")
    }

    /**
     * The Instagram image shim: image posts/carousels expose their full-resolution images only
     * as thumbnails, so download them via --write-thumbnail and let the tolerated error exit
     * happen (see [usesImageShim]). jpg conversion only kicks in when Instagram serves webp.
     */
    private fun addInstagramImageShimArgs(request: YTDLRequest) {
        request.addOption("--ignore-no-formats-error")
        request.addOption("--write-thumbnail")
        request.addOption("--convert-thumbnails", "jpg")
    }

    /** Stable display title for an item before yt-dlp told us the real one. */
    fun guessTitle(url: String): String {
        val cleaned = url.substringBefore("#").substringBefore("?")
        val last = cleaned.substringAfterLast('/').ifBlank { cleaned }
        return last.ifBlank { url }.take(80)
    }

    /** Real title from a `TITLE=...` stdout line (printed via before_dl). Null for any other line. */
    fun parseTitleLine(line: String): String? =
        line.trim().takeIf { it.startsWith("TITLE=") }?.removePrefix("TITLE=")?.takeIf { it.isNotBlank() }

    private val SPEED_RE = Regex("""at\s+([\d.]+\s?\w+/s)""")
    private val SIZE_RE = Regex("""of\s+(?:~\s*)?([\d.]+\s?\w+)""")

    /** "1.20MiB/s · 0:31 left" from a yt-dlp progress line + parsed ETA; null when neither is present. */
    fun speedEtaText(line: String, etaSeconds: Long): String? {
        val speed = SPEED_RE.find(line)?.groupValues?.get(1)
        val eta = formatEta(etaSeconds).takeIf { it.isNotEmpty() }?.let { "$it left" }
        return listOfNotNull(speed, eta).joinToString(" · ").ifEmpty { null }
    }

    /** Total size from a yt-dlp progress line ("62.0% of ~ 4.51MiB at ..." -> "4.51MiB"). */
    fun sizeLabel(line: String): String? =
        SIZE_RE.find(line)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }

    fun etaSeconds(minutes: String?, seconds: String?): Int {
        if (seconds == null) return 0
        if (minutes == null) return seconds.toInt()
        return minutes.toInt() * 60 + seconds.toInt()
    }

    fun formatEta(etaSeconds: Long): String {
        if (etaSeconds <= 0) return ""
        val m = etaSeconds / 60
        val s = etaSeconds % 60
        return String.format(Locale.US, "%d:%02d", m, s)
    }
}
