package io.github.skeilson.captionkit.mobile

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Saves crash details to a private file on the device so they can be viewed
 * and shared from the Diagnostics screen. Nothing is uploaded anywhere.
 */
object CrashLog {

    private const val FILE_NAME = "crash.log"
    private const val MAX_BYTES = 200_000L

    fun install(context: Context) {
        val file = File(context.filesDir, FILE_NAME)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                record(file, thread, error)
            } catch (_: Exception) {
                // Never let logging hide the original crash.
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(context: Context): String {
        val file = File(context.filesDir, FILE_NAME)
        return if (file.exists()) file.readText() else ""
    }

    fun clear(context: Context) {
        File(context.filesDir, FILE_NAME).delete()
    }

    private fun record(file: File, thread: Thread, error: Throwable) {
        if (file.exists() && file.length() > MAX_BYTES) file.delete()
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        file.appendText(
            buildString {
                appendLine("=== Crash at $time ===")
                appendLine("App ${BuildConfig.VERSION_NAME} (${BuildConfig.FLAVOR}), " +
                    "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), ${Build.MODEL}")
                appendLine("Thread: ${thread.name}")
                appendLine(trace.toString())
            }
        )
    }
}
