package com.open.snaptube.download

import com.open.snaptube.engine.RuntimeManager
import com.open.snaptube.engine.models.YTDLRequest
import org.json.JSONObject

data class LinkMeta(
    val title: String,
    val uploader: String?,
    val thumbnail: String?,
    val durationSec: Long?,
    val site: String?,
    val isGallery: Boolean,
    val entryCount: Int,
    val approxBytes: Long?,
    /** Video heights this URL actually offers (desc, deduped, audio-only entries skipped). */
    val availableHeights: List<Int> = emptyList(),
    /** Per-item preview data for galleries/playlists, 1-based position matching %(playlist_index)s. */
    val entries: List<LinkEntry> = emptyList(),
) {
    /** True when the entries list exists but some tiles have no thumbnail (Instagram carousels). */
    fun needsEntryHydration(): Boolean =
        isGallery && entries.isNotEmpty() && entries.any { it.thumbnail.isNullOrBlank() }
}

/** One gallery/playlist item shown in the selection UI. thumbnail may be null until hydrated. */
data class LinkEntry(
    val index: Int,
    val title: String?,
    val thumbnail: String?,
)

object LinkMetaParser {
    /** UI safety cap - selection grids never need more than this; huge playlists stay parseable. */
    private const val MAX_ENTRIES = 200

    fun parse(json: String): LinkMeta {
        val o = JSONObject(json)
        val entries = o.optJSONArray("entries")
        val isPlaylist = o.optString("_type") == "playlist" || entries != null
        return LinkMeta(
            title = o.optString("title").ifBlank { o.optString("id", "Untitled") },
            uploader = o.optString("uploader").ifBlank { o.optString("channel") }.ifBlank { null },
            thumbnail = o.optString("thumbnail").ifBlank { null }
                ?: entries?.optJSONObject(0)?.let { entryThumbnail(it) },
            durationSec = if (o.has("duration") && !o.isNull("duration")) o.optLong("duration") else null,
            site = o.optString("extractor_key").ifBlank { null },
            isGallery = isPlaylist && (entries?.length() ?: 0) > 1,
            entryCount = entries?.length() ?: 1,
            approxBytes = if (o.has("filesize_approx") && !o.isNull("filesize_approx")) o.optLong("filesize_approx") else null,
            availableHeights = parseHeights(o),
            entries = parseEntries(entries),
        )
    }

    /** Flat "thumbnail" key first, else the first url of the "thumbnails" array. */
    private fun entryThumbnail(e: JSONObject): String? =
        e.optString("thumbnail").ifBlank { null }
            ?: e.optJSONArray("thumbnails")?.let { arr ->
                (0 until arr.length()).firstNotNullOfOrNull { k ->
                    arr.optJSONObject(k)?.optString("url")?.ifBlank { null }
                }
            }

    /**
     * Maps playlist entries to preview tiles. Instagram carousel image entries come back as JSON
     * nulls under --flat-playlist (only their count is reliable) - those become thumbnail-less
     * placeholders so the tile count matches the real carousel and the hydration fetch can fill
     * them in.
     */
    private fun parseEntries(entries: org.json.JSONArray?): List<LinkEntry> {
        if (entries == null) return emptyList()
        val list = ArrayList<LinkEntry>(entries.length().coerceAtMost(MAX_ENTRIES))
        for (i in 0 until entries.length().coerceAtMost(MAX_ENTRIES)) {
            val e = entries.optJSONObject(i)
            if (e == null) {
                list.add(LinkEntry(index = i + 1, title = null, thumbnail = null))
                continue
            }
            val thumb = entryThumbnail(e)
            val title = e.optString("title").ifBlank { null }
            list.add(LinkEntry(index = i + 1, title = title, thumbnail = thumb))
        }
        return list
    }

    /** Distinct video heights from the formats array, highest first (flat playlists have none). */
    private fun parseHeights(o: org.json.JSONObject): List<Int> {
        val formats = o.optJSONArray("formats") ?: return emptyList()
        val seen = linkedSetOf<Int>()
        for (i in 0 until formats.length()) {
            val f = formats.optJSONObject(i) ?: continue
            val vcodec = f.optString("vcodec", "")
            if (vcodec == "none") continue // audio-only
            val h = f.optInt("height", -1)
            if (h > 0) seen.add(h)
        }
        return seen.sortedDescending()
    }
}

object MetadataFetcher {
    /** Blocking; call from Dispatchers.IO inside RuntimeManager.runKillable so a URL change cancels it. */
    fun fetch(url: String, cookieFile: String?, processId: String): LinkMeta {
        val r = YTDLRequest(url).apply {
            addOption("--dump-single-json")
            addOption("--flat-playlist")
            addOption("--no-warnings")
            addOption("--skip-download")
            addOption("--socket-timeout", "15")
            // Instagram image entries raise "no video formats" and fail the whole run with
            // exit 1 even under --flat-playlist - without this flag the JSON is lost and
            // galleries can never be detected (isGallery) nor image posts auto-typed.
            addOption("--ignore-no-formats-error")
            if (!cookieFile.isNullOrBlank()) addOption("--cookies", cookieFile)
        }
        val resp = RuntimeManager.execute(r, processId = processId)
        return LinkMetaParser.parse(resp.out.trim().lineSequence().last { it.startsWith("{") })
    }

    /**
     * Blocking full-dump hydration pass for galleries whose flat-playlist entries carry no
     * thumbnails (Instagram carousels return null image entries there). Same flags as [fetch]
     * minus --flat-playlist, which forces the extractor to resolve every entry so the JSON
     * carries each item's real thumbnail. Call inside RuntimeManager.runKillable; returns null
     * when the run fails - the caller keeps the un-hydrated tiles instead of failing the preview.
     */
    fun fetchEntries(url: String, cookieFile: String?, processId: String): List<LinkEntry>? {
        val r = YTDLRequest(url).apply {
            addOption("--dump-single-json")
            addOption("--no-warnings")
            addOption("--skip-download")
            addOption("--socket-timeout", "15")
            addOption("--ignore-no-formats-error")
            if (!cookieFile.isNullOrBlank()) addOption("--cookies", cookieFile)
        }
        return try {
            val resp = RuntimeManager.execute(r, processId = processId)
            val json = resp.out.trim().lineSequence().lastOrNull { it.startsWith("{") } ?: return null
            LinkMetaParser.parse(json).entries.takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            // hydration is best-effort: the preview keeps its thumbnail-less tiles instead of failing
            android.util.Log.w(TAG, "entry hydration failed: ${e.message}")
            null
        }
    }

    private const val TAG = "MetadataFetcher"
}
