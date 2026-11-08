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
)

object LinkMetaParser {
    fun parse(json: String): LinkMeta {
        val o = JSONObject(json)
        val entries = o.optJSONArray("entries")
        val isPlaylist = o.optString("_type") == "playlist" || entries != null
        return LinkMeta(
            title = o.optString("title").ifBlank { o.optString("id", "Untitled") },
            uploader = o.optString("uploader").ifBlank { o.optString("channel") }.ifBlank { null },
            thumbnail = o.optString("thumbnail").ifBlank { null }
                ?: entries?.optJSONObject(0)?.optString("thumbnail")?.ifBlank { null },
            durationSec = if (o.has("duration") && !o.isNull("duration")) o.optLong("duration") else null,
            site = o.optString("extractor_key").ifBlank { null },
            isGallery = isPlaylist && (entries?.length() ?: 0) > 1,
            entryCount = entries?.length() ?: 1,
            approxBytes = if (o.has("filesize_approx") && !o.isNull("filesize_approx")) o.optLong("filesize_approx") else null,
            availableHeights = parseHeights(o),
        )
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
}
