package com.open.snaptube.download

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.webkit.MimeTypeMap
import java.io.File

/**
 * Copies a finished file from the private staging dir into the user's folder inside the
 * public Downloads dir. [folderPath] is the relative path under Downloads (user setting,
 * optionally with a gallery subfolder appended). API 29+: MediaStore (no permission).
 * API 26-28: direct copy into the public Downloads dir (WRITE_EXTERNAL_STORAGE, maxSdk 32
 * in the manifest). Returns a string the UI can open: a content:// Uri (29+) or an
 * absolute path (<29).
 */
object MediaStorePublisher {
    private const val TAG = "MediaStorePublisher"

    fun publish(context: Context, file: File, folderPath: String): String {
        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
        val folder = folderPath.trim().trim('/').ifBlank {
            throw IllegalArgumentException("blank download folder for ${file.name}")
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                folder,
            ).apply { mkdirs() }
            val target = uniqueFile(dir, file.name)
            file.copyTo(target)
            Log.i(TAG, "published (legacy) ${target.absolutePath}")
            return target.absolutePath
        }

        val relative = listOfNotNull(Environment.DIRECTORY_DOWNLOADS, folder).joinToString("/")
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relative)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("MediaStore refused to create ${file.name}")
        try {
            resolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
            resolver.update(uri, ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)   // never leave a half-written pending entry
            throw e
        }
        Log.i(TAG, "published $relative/${file.name} -> $uri")
        return uri.toString()
    }

    private fun uniqueFile(dir: File, name: String): File {
        var f = File(dir, name)
        var n = 1
        while (f.exists()) {
            f = File(dir, "${name.substringBeforeLast('.')} ($n).${name.substringAfterLast('.', "")}")
            n++
        }
        return f
    }
}
