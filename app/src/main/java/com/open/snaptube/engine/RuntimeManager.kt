package com.open.snaptube.engine

import android.content.Context
import android.os.Build
import android.util.Log
import com.open.snaptube.R
import com.open.snaptube.engine.models.ExecuteException
import com.open.snaptube.engine.models.ExecuteResponse
import com.open.snaptube.engine.models.YTDLRequest
import com.open.snaptube.engine.packages.Deno
import com.open.snaptube.engine.packages.FFmpeg
import com.open.snaptube.engine.packages.PackageBase
import com.open.snaptube.engine.packages.Python
import com.open.snaptube.engine.stream.StreamGobbler
import com.open.snaptube.engine.stream.StreamProcessExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.Collections
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlin.concurrent.Volatile

/**
 * Owns the on-device yt-dlp runtime: extracts the bundled python/ffmpeg/deno packages,
 * keeps their paths, and runs yt-dlp processes with kill support.
 *
 * Ported from YTDLnis (GPL-3.0) - trimmed to the packages this app uses.
 */
object RuntimeManager {
    val idProcessMap = Collections.synchronizedMap(HashMap<String, Process>())
    lateinit var pythonLocation: PackageBase.PackageLocation
    lateinit var ffmpegLocation: PackageBase.PackageLocation
    lateinit var denoLocation: PackageBase.PackageLocation
    var ytdlpPath: File? = null

    @Volatile
    var initialized = false
        private set

    @Volatile
    var initError: Throwable? = null
        private set

    // first launch extracts every package, which can take well over 30 seconds on slow devices
    @Volatile
    private var initInProgress = false

    private var initLatch = CountDownLatch(1)
    private val initLock = Any()

    private var updateLatch = CountDownLatch(1)
    private val updateLock = Any()

    const val BASENAME = "opensnaptube"
    const val ytdlpDirName = "yt-dlp"
    const val ytdlpBin = "yt-dlp"

    private var ENV_LD_LIBRARY_PATH: String? = null
    private var PATH: String? = null
    private var ENV_SSL_CERT_FILE: String? = null
    private var ENV_PYTHONHOME: String? = null
    private var TMPDIR: String = ""

    private const val TAG = "RuntimeManager"

    fun init(appContext: Context) {
        if (initialized) return

        synchronized(initLock) {
            if (initialized) return

            initInProgress = true
            runBlocking(Dispatchers.IO) {
                try {
                    val baseDir = File(appContext.noBackupFilesDir, BASENAME).apply { if (!exists()) mkdir() }

                    val python = Python
                    val ffmpeg = FFmpeg
                    val deno = Deno

                    coroutineScope {
                        listOf(python, ffmpeg, deno).map { pkg ->
                            async {
                                pkg.init(appContext)
                            }
                        }.awaitAll()
                    }

                    pythonLocation = python.location
                    ffmpegLocation = ffmpeg.location
                    denoLocation = deno.location

                    val ytdlpDir = File(baseDir, ytdlpDirName)
                    ytdlpPath = File(ytdlpDir, ytdlpBin)
                    initYTDLP(appContext, ytdlpDir)

                    val locations = listOf(
                        pythonLocation,
                        ffmpegLocation,
                        denoLocation,
                    )

                    val ldPaths = mutableListOf<String>()
                    locations.forEach {
                        val usrLib = File(it.ldDir, "usr/lib")
                        if (usrLib.exists()) {
                            ldPaths.add(usrLib.absolutePath)
                        } else if (it.ldDir.exists()) {
                            ldPaths.add(it.ldDir.absolutePath)
                        }
                    }
                    ldPaths.add(appContext.applicationInfo.nativeLibraryDir)
                    ENV_LD_LIBRARY_PATH = ldPaths.distinct().joinToString(":")

                    val binPaths = locations.filter { it.binDir.exists() }.map { it.binDir.absolutePath }.toMutableList()
                    binPaths.add(System.getenv("PATH") ?: "/system/bin")
                    PATH = binPaths.distinct().joinToString(":")

                    ENV_SSL_CERT_FILE = File(pythonLocation.ldDir.absolutePath + "/usr/etc/tls/cert.pem").absolutePath
                    ENV_PYTHONHOME = pythonLocation.ldDir.absolutePath + "/usr"
                    TMPDIR = appContext.cacheDir.absolutePath

                    initError = null
                    initialized = true
                    Log.i(TAG, "runtime initialized: python=${pythonLocation.executable.name} ffmpeg=${ffmpegLocation.isBundled} deno=${denoLocation.isBundled} ytdlp=${ytdlpPath?.absolutePath}")
                } catch (e: Throwable) {
                    Log.e(TAG, "runtime init failed", e)
                    initError = e
                    initialized = false
                } finally {
                    initInProgress = false
                    initLatch.countDown()
                    updateLatch.countDown()
                }
            }
        }
    }

    fun reInit(context: Context) {
        synchronized(initLock) {
            initialized = false
            initLatch = CountDownLatch(1)
            init(context)
        }
    }

    fun assertInit() {
        var success = initLatch.await(30, TimeUnit.SECONDS)
        // still extracting, keep waiting instead of failing in the middle of it
        if (!success && initInProgress) {
            success = initLatch.await(5, TimeUnit.MINUTES)
        }
        if (!success) {
            val state = if (initInProgress) "still running after 5 minutes" else "it was never started"
            throw IllegalStateException("Instance not initialized: timed out waiting for initialization, $state")
        }
        if (!initialized) {
            val error = initError
            val reason = error?.let { "${it.javaClass.simpleName}: ${it.message}" } ?: "unknown error"
            throw IllegalStateException("Instance not initialized: $reason", error)
        }
    }

    fun assertNoUpdate() {
        val completed = updateLatch.await(2, TimeUnit.MINUTES)
        if (!completed) {
            throw IllegalStateException("Update timed out or failed to complete")
        }
    }

    @Throws(ExecuteException::class)
    fun initYTDLP(appContext: Context, ytdlpDir: File) {
        if (!ytdlpDir.exists()) ytdlpDir.mkdirs()
        val ytdlpBinary = File(ytdlpDir, ytdlpBin)
        if (!ytdlpBinary.exists()) {
            try {
                // res/raw/ytdlp comes from the ytdlnis_packages.python AAR
                val inputStream = appContext.resources.openRawResource(R.raw.ytdlp)
                inputStream.use { input ->
                    ytdlpBinary.outputStream().use { output -> input.copyTo(output) }
                }
            } catch (e: Exception) {
                ytdlpDir.deleteRecursively()
                throw ExecuteException("failed to initialize", e)
            }
        }
    }

    fun destroyProcessById(id: String): Boolean {
        if (idProcessMap.containsKey(id)) {
            val p = idProcessMap[id]
            var alive = true

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                alive = p!!.isAlive
            }
            if (alive) {
                // remove first so the executing thread treats the exit as a cancellation and not as a failure
                idProcessMap.remove(id)
                p?.let { destroyProcessTree(it) }
                Log.i(TAG, "destroyed process $id")
                return true
            }
        }
        return false
    }

    /**
     * Kills the process together with everything it spawned (ffmpeg, deno, etc.).
     * Process.destroy() alone only kills python and leaves its children running
     */
    private fun destroyProcessTree(process: Process) {
        val pid = process.pidOrNull()
        if (pid != null) {
            descendantPids(pid).forEach { child ->
                runCatching { android.os.Process.killProcess(child) }
            }
        }
        process.destroy()
    }

    private fun Process.pidOrNull() : Int? = runCatching {
        val field = javaClass.getDeclaredField("pid")
        field.isAccessible = true
        field.getInt(this)
    }.getOrNull() ?: runCatching {
        // android's process implementation prints itself as "Process[pid=123, hasExited=false]"
        Regex("""pid=(\d+)""").find(toString())?.groupValues?.get(1)?.toInt()
    }.getOrNull()

    private fun descendantPids(rootPid: Int) : List<Int> {
        val childrenByParent = mutableMapOf<Int, MutableList<Int>>()
        File("/proc").listFiles()?.forEach { dir ->
            val pid = dir.name.toIntOrNull() ?: return@forEach
            // format is "pid (comm) state ppid ...", comm can contain spaces so read after the last ')'
            val stat = runCatching { File(dir, "stat").readText() }.getOrNull() ?: return@forEach
            val ppid = stat.substringAfterLast(')').trim().split(' ').getOrNull(1)?.toIntOrNull() ?: return@forEach
            childrenByParent.getOrPut(ppid) { mutableListOf() }.add(pid)
        }

        val result = mutableListOf<Int>()
        val queue = ArrayDeque(listOf(rootPid))
        while (queue.isNotEmpty()) {
            childrenByParent[queue.removeFirst()]?.forEach {
                result.add(it)
                queue.add(it)
            }
        }
        return result
    }

    /**
     * Process ids that got cancelled before their process was registered
     */
    private val cancelledProcessIds = Collections.synchronizedSet(HashSet<String>())

    private fun registerProcess(processId: String?, process: Process) {
        if (processId == null) return
        idProcessMap[processId] = process
        if (cancelledProcessIds.contains(processId)) {
            idProcessMap.remove(processId)
            destroyProcessTree(process)
            throw CanceledException()
        }
    }

    /**
     * Runs a blocking call (like [execute]) so that cancelling the calling coroutine
     * also kills the process it started. The block has to pass the given processId to the execute call.
     * Without this, cancelling only stops the coroutine while yt-dlp keeps running in the background
     */
    suspend fun <T> runKillable(block: (processId: String) -> T): T {
        val processId = "killable_${UUID.randomUUID()}"
        return coroutineScope {
            val work = async(Dispatchers.IO) {
                try {
                    block(processId)
                } finally {
                    cancelledProcessIds.remove(processId)
                }
            }
            try {
                work.await()
            } catch (e: CancellationException) {
                if (!work.isCompleted) cancelledProcessIds.add(processId)
                destroyProcessById(processId)
                throw e
            }
        }
    }

    class CanceledException : Exception()

    private fun buildYTDLCommand(
        request: YTDLRequest,
        usingCacheDir: Boolean
    ): List<String> {
        assertInit()
        assertNoUpdate()

        if (ffmpegLocation.isAvailable) {
            request.addOption("--ffmpeg-location", ffmpegLocation.executable.absolutePath)
        }

        if (denoLocation.isAvailable) {
            request.addOption("--js-runtimes", "deno:${denoLocation.executable.absolutePath}")
        }

        if (!usingCacheDir) {
            request.addOption("--no-cache-dir")
        }

        return mutableListOf(pythonLocation.executable.absolutePath, ytdlpPath!!.absolutePath) + request.buildCommand()
    }

    fun execute(
        request: YTDLRequest,
        processId: String? = null,
        redirectErrorStream: Boolean = false,
        usingCacheDir: Boolean = false,
        callback: ((Float, Long, String) -> Unit)? = null
    ) : ExecuteResponse {
        val fullCommand = buildYTDLCommand(request, usingCacheDir)
        return executeImpl(fullCommand, processId, redirectErrorStream, callback = callback)
    }

    fun executeImpl(
        fullCommand: List<String>,
        processId: String? = null,
        redirectErrorStream: Boolean = false,
        executeDirectory: File? = null,
        extraEnv: Map<String, String> = emptyMap(),
        callback: ((Float, Long, String) -> Unit)? = null
    ) : ExecuteResponse {

        if (processId != null && idProcessMap.containsKey(processId)) {
            throw ExecuteException("Process ID already exists")
        }

        val startTime = System.currentTimeMillis()
        val processBuilder = ProcessBuilder(fullCommand).redirectErrorStream(redirectErrorStream)

        processBuilder.environment().putAll(getEnvironment())
        processBuilder.environment().putAll(extraEnv)

        val outBuffer = StringBuffer()
        val errBuffer = StringBuffer()

        if (executeDirectory != null) {
            processBuilder.directory(executeDirectory)
        }

        val process = try {
            processBuilder.start()
        } catch (e: IOException) {
            throw ExecuteException(e)
        }
        registerProcess(processId, process)

        return try {
            val stdOutProcessor = StreamProcessExtractor(outBuffer, process.inputStream, callback)
            val stdErrProcessor = StreamGobbler(errBuffer, process.errorStream)

            stdOutProcessor.join()
            stdErrProcessor.join()

            val exitCode = process.waitFor()
            val out = outBuffer.toString()
            val err = errBuffer.toString()

            val successCodes = listOf(
                0, //Everything is successful
            )

            if (!successCodes.contains(exitCode)) {
                // Check if process was manually killed (removed from map)
                if (processId != null && !idProcessMap.containsKey(processId)) throw CanceledException()
                Log.e(TAG, "yt-dlp exited with $exitCode: ${err.take(2000)}")
                throw ExecuteException(err)
            }

            ExecuteResponse(fullCommand, exitCode, System.currentTimeMillis() - startTime, out, err)
        } catch (e: InterruptedException) {
            process.destroy()
            throw e
        } finally {
            if (processId != null) idProcessMap.remove(processId)
        }
    }

    fun <T> executeStreaming(
        request: YTDLRequest,
        processId: String? = null,
        usingCacheDir: Boolean = false,
        outputHandler: (InputStream) -> T
    ): T {
        val fullCommand = buildYTDLCommand(request, usingCacheDir)
        return executeStreamingImpl(fullCommand, processId, outputHandler = outputHandler)
    }

    fun <T> executeStreamingImpl(
        fullCommand: List<String>,
        processId: String? = null,
        executeDirectory: File? = null,
        outputHandler: (InputStream) -> T
    ): T {
        val process = startProcess(fullCommand, processId, executeDirectory = executeDirectory)
        val errBuffer = StringBuffer()

        return try {
            val stdErrProcessor = StreamGobbler(errBuffer, process.errorStream)

            // Consume + fully drain stdout via the caller's handler BEFORE waitFor(),
            // to avoid deadlocking on a full stdout pipe while the process still runs.
            val result = process.inputStream.use { outputHandler(it) }

            stdErrProcessor.join()
            val exitCode = process.waitFor()
            val err = errBuffer.toString()

            if (exitCode != 0) {
                if (processId != null && !idProcessMap.containsKey(processId)) throw CanceledException()
                throw ExecuteException(err)
            }

            result
        } catch (e: InterruptedException) {
            process.destroy()
            throw e
        } finally {
            if (processId != null) idProcessMap.remove(processId)
        }
    }

    private fun startProcess(
        fullCommand: List<String>,
        processId: String?,
        executeDirectory: File?
    ): Process {
        if (processId != null && idProcessMap.containsKey(processId)) {
            throw ExecuteException("Process ID already exists")
        }

        val processBuilder = ProcessBuilder(fullCommand)
        processBuilder.environment().putAll(getEnvironment())
        if (executeDirectory != null) {
            processBuilder.directory(executeDirectory)
        }

        val process = try {
            processBuilder.start()
        } catch (e: IOException) {
            throw ExecuteException(e)
        }
        registerProcess(processId, process)
        return process
    }

    fun getEnvironment() : Map<String, String?> {
        val env = mutableMapOf<String, String?>()

        env["LD_LIBRARY_PATH"] = ENV_LD_LIBRARY_PATH
        env["SSL_CERT_FILE"] = ENV_SSL_CERT_FILE
        env["PATH"] = PATH
        env["PYTHONHOME"] = ENV_PYTHONHOME
        env["HOME"] = ENV_PYTHONHOME
        env["TMPDIR"] = TMPDIR
        env["TERM"] = "xterm-256color"

        return env
    }

    @Synchronized
    @Throws(ExecuteException::class)
    fun updateYTDL(
        appContext: Context,
        updateChannel: UpdateChannel = UpdateChannel.STABLE
    ): UpdateStatus? {
        assertInit()

        synchronized(updateLock) {
            if (updateLatch.count >= 0) {
                updateLatch = CountDownLatch(1)
            }
        }

        return try {
            YTDLUpdater.update(appContext, updateChannel)
        } catch (e: IOException) {
            throw ExecuteException("failed to update youtube-dl", e)
        } finally {
            synchronized(updateLock) {
                updateLatch.countDown()
            }
        }
    }

    fun version(appContext: Context?): String? {
        return YTDLUpdater.version(appContext)
    }

    fun versionName(appContext: Context?): String? {
        return YTDLUpdater.versionName(appContext)
    }

    /**
     * Runs `yt-dlp --version` once and stores the result. The stored version is only written by
     * updates otherwise, so Settings would show an empty label on installs that never updated.
     * Blocking (a fast local process); call from Dispatchers.IO after RuntimeManager.init.
     */
    fun refreshStoredVersion(appContext: Context) {
        try {
            val request = YTDLRequest(emptyList()).apply { addOption("--version") }
            val resp = executeImpl(buildYTDLCommand(request, usingCacheDir = false), processId = null)
            val v = resp.out.trim().lineSequence().firstOrNull { it.isNotBlank() } ?: return
            YTDLUpdater.storeVersion(appContext, v)
            Log.i(TAG, "yt-dlp version refreshed: $v")
        } catch (e: Exception) {
            Log.w(TAG, "yt-dlp version refresh failed", e)
        }
    }

    enum class UpdateStatus {
        DONE, ALREADY_UP_TO_DATE
    }

    open class UpdateChannel(val apiUrl: String) {
        object STABLE : UpdateChannel("https://api.github.com/repos/yt-dlp/yt-dlp/releases/latest")
        object NIGHTLY :
            UpdateChannel("https://api.github.com/repos/yt-dlp/yt-dlp-nightly-builds/releases/latest")
        object MASTER :
            UpdateChannel("https://api.github.com/repos/yt-dlp/yt-dlp-master-builds/releases/latest")

        companion object {
            @JvmField
            val _STABLE: STABLE = STABLE

            @JvmField
            val _NIGHTLY: NIGHTLY = NIGHTLY

            @JvmField
            val _MASTER: MASTER = MASTER
        }
    }

    @JvmStatic
    fun getInstance() = this
}
