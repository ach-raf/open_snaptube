package com.open.snaptube.engine.packages

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.open.snaptube.engine.RuntimeManager
import com.open.snaptube.engine.ZipUtils
import java.io.File

/**
 * A runtime package (python/ffmpeg/deno) shipped inside the APK as a fake native library
 * (`lib<name>.zip.so` in jniLibs, plus optionally the raw executable as `lib<name>.so`).
 * On init the zip is extracted to noBackupFilesDir so its libs can be put on LD_LIBRARY_PATH.
 *
 * Ported from YTDLnis (GPL-3.0) - trimmed to bundled-only packages.
 */
abstract class PackageBase {
    protected abstract val executableName: String      // e.g., "ffmpeg"
    protected abstract val packageFolderName: String   // e.g., "ffmpeg"
    protected abstract val bundledZipName: String      // e.g., "libffmpeg.zip.so"
    abstract val bundledVersion: String?

    private val packagesRoot = "packages"
    private val bundledVerKey = "${executableName}_bundled_ver"

    lateinit var location: PackageLocation

    data class PackageLocation(
        val binDir: File,
        val ldDir: File,
        val executable: File,
        val isBundled: Boolean,
        val isAvailable: Boolean,
    )

    companion object {
        private const val TAG = "PackageBase"
    }

    fun init(context: Context) {
        val baseDir = File(context.noBackupFilesDir, RuntimeManager.BASENAME)
        val packageDir = File(baseDir, "$packagesRoot/$packageFolderName")
        val bundledZip = File(context.applicationInfo.nativeLibraryDir, bundledZipName)
        initBundled(context, bundledZip, packageDir)

        location = getLocation(context, baseDir)
        Log.d(TAG, "$packageFolderName init: available=${location.isAvailable} exe=${location.executable.absolutePath}")
    }

    private fun initBundled(context: Context, bundledZip: File, targetDir: File) {
        if (!bundledZip.exists()) return

        val currentSize = bundledZip.length().toString()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val bundleVerKey = prefs.getString(bundledVerKey, "")

        // the zip is only re-extracted when the packaged zip changed (size heuristic)
        val sizeMismatch = bundleVerKey != currentSize

        if (!targetDir.exists() || sizeMismatch) {
            Log.i(TAG, "extracting $bundledZipName to ${targetDir.absolutePath}")
            targetDir.deleteRecursively()
            targetDir.mkdirs()
            try {
                ZipUtils.unzip(bundledZip, targetDir)
                prefs.edit {
                    putString(bundledVerKey, currentSize)
                }
            } catch (e: Exception) {
                Log.e(TAG, "failed to extract $bundledZipName", e)
                targetDir.deleteRecursively()
            }
        }
    }

    fun getLocation(context: Context, baseDir: File): PackageLocation {
        val binDir = File(context.applicationInfo.nativeLibraryDir)
        val ldDir = File(File(baseDir, packagesRoot), packageFolderName)
        val executable = File(binDir, "lib$executableName.so")

        return PackageLocation(
            binDir = binDir,
            ldDir = ldDir,
            executable = executable,
            isBundled = executable.exists(),
            isAvailable = executable.exists(),
        )
    }

    fun getArchSuffix(): String {
        val abi = Build.SUPPORTED_ABIS[0]
        return when {
            abi.startsWith("arm64") -> "arm64-v8a"
            abi.startsWith("armeabi") -> "armeabi-v7a"
            abi.startsWith("x86_64") -> "x86_64"
            else -> "arm64-v8a"
        }
    }
}
