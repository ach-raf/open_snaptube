package com.open.snaptube.domain.model

/** What kind of download to run; decides which yt-dlp options CommandBuilder applies. */
enum class DownloadType {
    VIDEO, AUDIO, IMAGE, GALLERY
}

enum class DownloadStatus {
    QUEUED, ACTIVE, DONE, ERROR, CANCELLED
}
