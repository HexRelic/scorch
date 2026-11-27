package io.github.hexrelic.scorch.util

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Persists uncaught exceptions to internal storage so a launch crash can be read on the device
 * without adb.
 *
 * Internal storage rather than getExternalFilesDir: on Android 11 and later /sdcard/Android/data
 * is not browsable by file managers, so a file written there would be unreachable. MainActivity
 * reads this back and renders it with plain Android views before touching Compose, DataStore or
 * biometric, so the report survives a crash in any of those.
 */
object CrashLogger {

    private const val FILE_NAME = "last-crash.txt"

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write(appContext, thread, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(context: Context): String? = runCatching {
        val file = File(context.filesDir, FILE_NAME)
        if (file.isFile && file.length() > 0) file.readText() else null
    }.getOrNull()

    fun clear(context: Context) {
        runCatching { File(context.filesDir, FILE_NAME).delete() }
    }

    private fun write(context: Context, thread: Thread, error: Throwable) {
        val stack = StringWriter().also { sw -> PrintWriter(sw).use(error::printStackTrace) }
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val report = buildString {
            appendLine("Scorch crash report")
            appendLine("time      : $stamp")
            appendLine("thread    : ${thread.name}")
            appendLine("device    : ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("android   : ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("abi       : ${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine()
            append(stack)
        }
        File(context.filesDir, FILE_NAME).writeText(report)
    }
}
