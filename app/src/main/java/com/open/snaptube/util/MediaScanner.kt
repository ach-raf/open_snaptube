package com.open.snaptube.util

import android.content.Context
import android.media.MediaScannerConnection
import android.util.Log

object MediaScanner {
    /**
     * Makes a freshly written file visible to gallery/media apps.
     * Without this, downloaded images/videos may not show up until reboot.
     */
    fun scan(context: Context, path: String) {
        Log.d("MediaScanner", "scanning $path")
        MediaScannerConnection.scanFile(context, arrayOf(path), null) { p, uri ->
            Log.d("MediaScanner", "scanned $p -> $uri")
        }
    }
}
