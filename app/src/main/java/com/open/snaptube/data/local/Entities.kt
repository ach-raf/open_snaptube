package com.open.snaptube.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.open.snaptube.domain.model.DownloadStatus
import com.open.snaptube.domain.model.DownloadType

/*
 * Room entities. Room stores enums by name.
 * Changing a column = bump AppDatabase.version AND add a Migration (never destructive:
 * download history is user data).
 */

@Entity(tableName = "downloads")
data class DownloadItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val type: DownloadType,
    /** target container: video -> mp4/mkv/webm, audio -> m4a/mp3/opus, images keep source ext */
    val container: String = "",
    /** video height cap: best|1080|720|480 */
    val quality: String = "best",
    /** audio bitrate: best|320|192|128 (kbit/s) */
    val bitrate: String = "best",
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val error: String? = null,
    /** final file (or first file of a gallery) after a successful download */
    val outputPath: String? = null,
    /** all written files after a successful download (galleries produce many) */
    val outputPaths: List<String> = emptyList(),
    /** 1-based gallery/playlist positions to download; empty = every entry */
    val selectedItems: List<Int> = emptyList(),
    val thumbnailUrl: String? = null,
    val uploader: String? = null,
    val durationSec: Long? = null,
    /** 0..100, -1 = unknown/indeterminate */
    val progress: Int = -1,
    /** last reported human text from yt-dlp, e.g. "1.2MiB/s · 0:31 left" */
    val speedEta: String? = null,
    /** total size label parsed from the yt-dlp progress line, e.g. "4.51MiB" */
    val sizeLabel: String? = null,
    val createdAt: Long,
    val finishedAt: Long? = null,
)

/** One imported Netscape cookies.txt blob for one site. */
@Entity(tableName = "cookies", indices = [Index("url")])
data class CookieItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    /** raw netscape cookie lines for this site */
    val content: String,
    val description: String = "",
    val enabled: Boolean = true,
)
