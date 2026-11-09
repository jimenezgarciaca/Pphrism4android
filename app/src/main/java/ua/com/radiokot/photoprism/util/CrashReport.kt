package ua.com.radiokot.photoprism.util

import android.content.Context
import android.os.Build
import ua.com.radiokot.photoprism.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps the stack trace of the last crash in the app files,
 * so it can be shared on the next start.
 * Without it, a crash leaves no trace reachable without a computer.
 */
object CrashReport {
    private const val FILE_NAME = "last_crash.txt"

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val report = buildString {
                    append("App: ")
                    append(BuildConfig.APPLICATION_ID)
                    append(' ')
                    append(BuildConfig.VERSION_NAME)
                    append('\n')
                    append("Android: ")
                    append(Build.VERSION.RELEASE)
                    append(" (API ")
                    append(Build.VERSION.SDK_INT)
                    append("), ")
                    append(Build.MANUFACTURER)
                    append(' ')
                    append(Build.MODEL)
                    append('\n')
                    append("Time: ")
                    append(
                        SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.ROOT)
                            .format(Date())
                    )
                    append('\n')
                    append("Thread: ")
                    append(thread.name)
                    append("\n\n")
                    append(throwable.stackTraceToString())
                }
                File(appContext.filesDir, FILE_NAME).writeText(report)
            } catch (_: Throwable) {
                // Nothing can be done here, the crash must go on.
            }

            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    /**
     * @return the last crash report, if any, deleting it.
     */
    fun consume(context: Context): String? {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) {
            return null
        }
        return try {
            file.readText()
        } catch (_: Throwable) {
            null
        } finally {
            file.delete()
        }
    }
}
