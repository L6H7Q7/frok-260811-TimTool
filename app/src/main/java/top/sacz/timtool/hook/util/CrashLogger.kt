package top.sacz.timtool.hook.util

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Process
import android.provider.MediaStore
import android.util.Log
import top.sacz.compatible.loader.xpcompat.XC_MethodHook
import top.sacz.compatible.loader.xpcompat.XposedBridge
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/** Debug-only crash/event logger. Files are written only while the switch is enabled. */
object CrashLogger {
    private val installed = AtomicBoolean(false)
    @Volatile private var appContext: Context? = null
    @Volatile private var enabledProvider: () -> Boolean = { false }

    private class CrashHandler(
        private val context: Context,
        private val previous: Thread.UncaughtExceptionHandler?
    ) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            val prev = previous
            if (!enabledProvider()) {
                if (prev != null) {
                    runCatching { prev.uncaughtException(thread, throwable) }
                } else {
                    Process.killProcess(Process.myPid())
                    System.exit(10)
                }
                return
            }
            try {
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
                val fileName = "qq_crash_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".txt"
                val events = readEvents(context)
                val text = buildString {
                    appendLine("time=$stamp")
                    appendLine("package=${context.packageName}")
                    appendLine("process=${currentProcessName()}")
                    appendLine("thread=${thread.name} (id=${thread.id})")
                    appendLine("exception=${throwable.javaClass.name}: ${throwable.message}")
                    appendLine(Log.getStackTraceString(throwable))
                    if (events.isNotBlank()) {
                        appendLine("----- debug events -----")
                        appendLine(events)
                    }
                }
                runCatching { writeToDownloads(context, fileName, text) }
                runCatching {
                    val dir = context.getExternalFilesDir(null) ?: context.filesDir
                    File(dir, "qq_crash.txt").writeText(text, Charsets.UTF_8)
                }
                runCatching { File("/sdcard/Download/qq_crash.txt").writeText(text, Charsets.UTF_8) }
            } catch (_: Throwable) {
            }
            if (prev != null) {
                runCatching { prev.uncaughtException(thread, throwable) }
            } else {
                runCatching {
                    Process.killProcess(Process.myPid())
                    System.exit(10)
                }
            }
        }
    }

    fun install(context: Context, enabled: () -> Boolean) {
        enabledProvider = enabled
        appContext = context.applicationContext ?: context
        if (!installed.compareAndSet(false, true)) return
        // QQ 可能在 Application.onCreate 里重新设置异常处理器，这里拦截并包一层。
        runCatching {
            XposedBridge.hookAllMethods(
                Thread::class.java,
                "setDefaultUncaughtExceptionHandler",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val handler = param.args.getOrNull(0) as? Thread.UncaughtExceptionHandler ?: return
                        if (handler !is CrashHandler) {
                            param.args[0] = CrashHandler(appContext ?: return, handler)
                        }
                    }
                }
            )
        }
        runCatching {
            val current = Thread.getDefaultUncaughtExceptionHandler()
            if (current !is CrashHandler) {
                Thread.setDefaultUncaughtExceptionHandler(CrashHandler(appContext ?: return, current))
            }
        }
        if (enabledProvider()) {
            writeStartupMarker()
        }
    }

    private fun writeStartupMarker() {
        val ctx = appContext ?: return
        runCatching {
            val text = "debug_enabled=${System.currentTimeMillis()}\nprocess=${currentProcessName()}\npackage=${ctx.packageName}\n"
            writeToDownloads(ctx, "qq_debug_started.txt", text)
            val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
            File(dir, "qq_debug_started.txt").writeText(text, Charsets.UTF_8)
        }
    }

    fun logEvent(message: String) {
        if (!enabledProvider()) return
        val ctx = appContext ?: return
        runCatching {
            val line = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date()) + " [" + currentProcessName() + "] " + message + "\n"
            val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
            File(dir, "qq_debug_events.log").appendText(line, Charsets.UTF_8)
        }
    }

    private fun readEvents(context: Context): String {
        return runCatching {
            val dir = context.getExternalFilesDir(null) ?: context.filesDir
            val file = File(dir, "qq_debug_events.log")
            if (file.exists()) file.readText(Charsets.UTF_8) else ""
        }.getOrDefault("")
    }

    private fun currentProcessName(): String {
        return try {
            if (Build.VERSION.SDK_INT >= 28) {
                android.app.Application.getProcessName()
            } else {
                val cmdline = File("/proc/self/cmdline").readText().trim { it <= ' ' }
                cmdline.ifEmpty { "unknown" }
            }
        } catch (_: Throwable) {
            "unknown"
        }
    }

    private fun writeToDownloads(context: Context, name: String, text: String) {
        if (Build.VERSION.SDK_INT < 29) return
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
        resolver.openOutputStream(uri)?.use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
            out.flush()
        }
        val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        resolver.update(uri, done, null, null)
    }
}
